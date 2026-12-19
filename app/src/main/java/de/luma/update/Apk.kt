package de.luma.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.FileProvider
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest

class UpdateFileProvider : FileProvider()

internal data class Identity(val name: String, val code: Long, val signers: Set<String>, val minSdk: Int)

private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }

private fun PackageInfo.identity() = Identity(packageName, longVersionCode,
    signingInfo?.apkContentsSigners?.map {
        MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).hex()
    }?.toSet().orEmpty(), applicationInfo?.minSdkVersion ?: Int.MAX_VALUE)

internal fun verifyIdentity(current: Identity, candidate: Identity, expectedCode: Long, sdk: Int) {
    when {
        candidate.name != current.name -> throw UpdateFailure("Das Paket gehört zu einer anderen App.")
        candidate.code != expectedCode || candidate.code <= current.code ->
            throw UpdateFailure("Der Versionscode passt nicht zum Update.")
        candidate.signers.isEmpty() || candidate.signers != current.signers ->
            throw UpdateFailure("Die Signatur passt nicht zur installierten App. Bitte Luma installiert lassen.")
        candidate.minSdk > sdk -> throw UpdateFailure("Dieses Update erfordert eine neuere Android-Version.")
    }
}

@Suppress("DEPRECATION")
internal fun verifyArchive(context: Context, apk: File, release: Release) {
    val pm = context.packageManager
    val current = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
    val archive = pm.getPackageArchiveInfo(apk.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
        ?: throw UpdateFailure("Android konnte die signierte APK nicht lesen.")
    verifyIdentity(current.identity(), archive.identity(), release.code, Build.VERSION.SDK_INT)
}

internal suspend fun checkBytes(input: InputStream, release: Release, output: OutputStream? = null,
                                progress: (Int) -> Unit = {}) {
    val digest = MessageDigest.getInstance("SHA-256")
    var bytes = 0L
    var last = -1
    val buffer = ByteArray(65536)
    while (true) {
        currentCoroutineContext().ensureActive()
        val n = input.read(buffer)
        if (n < 0) break
        bytes += n
        if (bytes > release.bytes) throw UpdateFailure("Der Download ist größer als angekündigt.")
        digest.update(buffer, 0, n)
        output?.write(buffer, 0, n)
        val percent = (bytes * 100 / release.bytes).toInt()
        if (percent != last) {
            progress(percent)
            last = percent
        }
    }
    if (bytes != release.bytes || digest.digest().hex() != release.sha256)
        throw UpdateFailure("Die Datei ist unvollständig oder ihre Prüfsumme stimmt nicht.")
}

/** Only verified files are exposed by the private, read-only URI grant. */
internal class ApkStore(private val cache: File, private val inspect: (File, Release) -> Unit) {
    private val directory = File(cache, "updates")
    private val verified = File(directory, "verified")
    private fun target(release: Release) = File(verified, "${release.code}-${release.sha256}.apk")

    fun clean(installed: Long) {
        directory.listFiles()?.filter { it.name.endsWith(".apk") }?.forEach { it.delete() }
        verified.listFiles()?.forEach {
            val old = (it.name.substringBefore('-').toLongOrNull() ?: 0) <= installed
            if (old || System.currentTimeMillis() - it.lastModified() > 86400000L) it.delete()
        }
    }

    suspend fun verifiedFile(release: Release): File {
        val file = target(release)
        if (!file.isFile) throw UpdateFailure("Die Datei fehlt. Lade das Update erneut herunter.")
        file.inputStream().use { checkBytes(it, release) }
        inspect(file, release)
        return file
    }

    suspend fun fetch(source: UpdateSource, repo: String, release: Release, progress: (Int) -> Unit) {
        val file = target(release)
        if (file.isFile) {
            try {
                verifiedFile(release)
                return
            } catch (_: IOException) { file.delete() }
        }
        verified.mkdirs()
        if (directory.usableSpace < release.bytes + 8L * 1024 * 1024)
            throw UpdateFailure("Zu wenig Speicherplatz für die APK.")
        val part = File.createTempFile("update-", ".apk", directory)
        try {
            source.download(repo, release) { input ->
                part.outputStream().use { checkBytes(input, release, it, progress) }
            }
            currentCoroutineContext().ensureActive()
            inspect(part, release)
            currentCoroutineContext().ensureActive()
            if (!part.renameTo(file)) throw IOException()
        } finally { part.delete() }
    }
}

internal fun installerIntent(context: Context, file: File): Intent {
    val uri = FileProvider.getUriForFile(context, context.packageName + ".updates", file)
    return Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}
