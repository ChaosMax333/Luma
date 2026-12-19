package de.luma.update

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.URI
import javax.net.ssl.HttpsURLConnection

internal enum class Channel { STABLE, BETA }

internal data class Release(
    val version: String, val code: Long, val beta: Boolean, val notes: String,
    val asset: Long, val bytes: Long, val sha256: String
)

internal class UpdateFailure(val detail: String) : IOException(detail)

internal fun repository(value: String): String? {
    val path = value.trim().removePrefix("https://github.com/").removeSuffix("/")
    return path.takeIf {
        it.matches(Regex("[A-Za-z0-9][A-Za-z0-9-]{0,38}/[A-Za-z0-9_.-]{1,100}")) &&
            it.substringAfter('/') !in setOf(".", "..")
    }
}

private const val PAGE_SIZE = 30
private const val MAX_PAGES = 5
private val apkName = Regex("""Luma-([1-9][0-9]{0,9})\.apk""")
private val digest = Regex("sha256:[a-f0-9]{64}")
private val versionTag = Regex("[vV]?[0-9][0-9a-zA-Z.+_-]{0,79}")

private fun JsonObject.string(key: String) =
    get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString

private fun JsonObject.number(key: String) =
    get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asString?.toLongOrNull()

private fun JsonObject.flag(key: String) =
    get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean }?.asBoolean

/** GitHub has no Android versionCode field. The universal asset carries it in its name. */
internal suspend fun latestRelease(channel: Channel, installed: Long, page: suspend (Int) -> String): Release? {
    var best: Release? = null
    var unsupported = false
    for (index in 1..MAX_PAGES) {
        val entries = JsonParser.parseString(page(index)).asJsonArray
        for (element in entries) {
            val item = element.asJsonObject
            if (item.flag("draft") != false) continue
            val beta = item.flag("prerelease") ?: continue
            if (beta && channel == Channel.STABLE) continue
            val tag = item.string("tag_name")
            for (file in item.getAsJsonArray("assets") ?: continue) {
                val asset = file.asJsonObject
                val name = asset.string("name") ?: continue
                if (!name.endsWith(".apk", true)) continue
                val code = apkName.matchEntire(name)?.groupValues?.get(1)?.toLongOrNull()
                val hash = asset.string("digest").orEmpty()
                val length = asset.number("size") ?: 0
                val id = asset.number("id") ?: 0
                if (code == null || code > 2_100_000_000L || id <= 0 || length !in 1..536_870_912L ||
                    asset.string("state") != "uploaded" || !digest.matches(hash) ||
                    tag == null || !versionTag.matches(tag)) {
                    unsupported = true
                    continue
                }
                if (code <= installed || code <= (best?.code ?: 0L)) continue
                best = Release(tag.removePrefix("v").removePrefix("V"), code, beta,
                    item.string("body").orEmpty().trim().take(12000), id, length, hash.substringAfter(':'))
            }
        }
        if (entries.size() < PAGE_SIZE) {
            if (best == null && unsupported) throw UpdateFailure("Keine passende Luma-APK mit gültigen Release-Daten gefunden.")
            return best
        }
    }
    throw UpdateFailure("Die Release-Liste ist zu lang, um sie vollständig zu prüfen.")
}

internal interface UpdateSource {
    suspend fun find(repo: String, channel: Channel, installed: Long): Release?
    suspend fun download(repo: String, release: Release, consume: suspend (InputStream) -> Unit)
}

internal class GitHub : UpdateSource {
    override suspend fun find(repo: String, channel: Channel, installed: Long) =
        latestRelease(channel, installed) { number ->
            get(repo, "?per_page=$PAGE_SIZE&page=$number", false) { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(16384)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val n = input.read(buffer)
                    if (n < 0) break
                    if (out.size() + n > 4 * 1024 * 1024) throw UpdateFailure("Die Release-Liste ist zu groß.")
                    out.write(buffer, 0, n)
                }
                out.toString("UTF-8")
            }
        }

    override suspend fun download(repo: String, release: Release, consume: suspend (InputStream) -> Unit) =
        get(repo, "/assets/${release.asset}", true, consume)

    private suspend fun <T> get(repo: String, suffix: String, binary: Boolean, read: suspend (InputStream) -> T): T {
        require(repository(repo) == repo)
        var url = URI("https://api.github.com/repos/$repo/releases$suffix")
        repeat(5) {
            currentCoroutineContext().ensureActive()
            if (!allowed(url, binary)) throw UpdateFailure("Unsichere Weiterleitung abgelehnt.")
            val http = url.toURL().openConnection() as HttpsURLConnection
            try {
                http.instanceFollowRedirects = false
                http.useCaches = false
                http.connectTimeout = 8000
                http.readTimeout = if (binary) 25000 else 10000
                http.setRequestProperty("User-Agent", "Luma-Android")
                http.setRequestProperty("Accept", if (binary) "application/octet-stream" else "application/vnd.github+json")
                http.setRequestProperty("Accept-Encoding", "identity")
                when (http.responseCode) {
                    200 -> return http.inputStream.use { read(it) }
                    301, 302, 303, 307, 308 -> url = url.resolve(http.getHeaderField("Location") ?: throw IOException())
                    403, 429 -> throw UpdateFailure("GitHub begrenzt die Anfragen. Versuche es später erneut.")
                    404 -> throw UpdateFailure("Quelle oder Datei nicht gefunden. Prüfe das öffentliche Repository.")
                    else -> throw IOException()
                }
            } finally { http.disconnect() }
        }
        throw UpdateFailure("Zu viele Weiterleitungen beim Update.")
    }

    companion object {
        private val hosts = setOf("release-assets.githubusercontent.com", "objects.githubusercontent.com",
            "github-releases.githubusercontent.com", "github.com")
        fun allowed(uri: URI, binary: Boolean) = uri.scheme == "https" && uri.rawUserInfo == null &&
            uri.port in listOf(-1, 443) && uri.rawFragment == null &&
            (uri.host == "api.github.com" || binary && uri.host in hosts)
    }
}
