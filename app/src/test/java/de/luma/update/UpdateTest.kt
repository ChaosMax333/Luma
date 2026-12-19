package de.luma.update

import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.URI
import java.security.MessageDigest

internal val sample = ByteArray(210000) { it.toByte() }
internal val hash = MessageDigest.getInstance("SHA-256").digest(sample).joinToString("") { "%02x".format(it) }
internal val candidate = Release("1.2.3", 99, false, "Bessere Übungen", 77, sample.size.toLong(), hash)

internal open class FakeGitHub : UpdateSource {
    var searches = 0
    var transfers = 0
    override suspend fun find(repo: String, channel: Channel, installed: Long): Release? {
        searches++
        return candidate
    }
    override suspend fun download(repo: String, release: Release, consume: suspend (InputStream) -> Unit) {
        transfers++
        sample.inputStream().use { consume(it) }
    }
}

class UpdateTest {
    @get:Rule val folder = TemporaryFolder()

    private fun entry(code: Int, beta: Boolean = false, draft: Boolean = false) = """
        {"draft":$draft,"prerelease":$beta,"tag_name":"v1.2.3","body":"Bessere Übungen",
         "assets":[{"state":"uploaded","name":"Luma-$code.apk","id":77,"size":210000,"digest":"sha256:$hash"}]}
    """.trimIndent()

    @Test fun highestBuildWinsAcrossChannelsEvenForIdenticalTags() = runBlocking {
        val page = "[${entry(99)},${entry(105,true)},${entry(80)},${entry(150,draft=true)}]"
        assertEquals(candidate, latestRelease(Channel.STABLE, 21) { page })
        assertEquals(candidate.copy(code=105,beta=true), latestRelease(Channel.BETA,99) { page })
        assertNull(latestRelease(Channel.STABLE,99) { page })
        assertNull(latestRelease(Channel.BETA,105) { page })
        assertEquals(110L,latestRelease(Channel.BETA,21) { "[${entry(110)},${entry(105,true)}]" }?.code)
    }

    @Test fun secondPageCanContainTheNewestStableBuild() = runBlocking {
        val pre = List(30) { entry(120+it,true) }.joinToString(",", "[", "]")
        assertEquals(candidate, latestRelease(Channel.STABLE,20) { if (it==1) pre else "[${entry(99)}]" })
    }

    @Test fun metadataMustIdentifyASingleValidAsset() = runBlocking {
        val valid = entry(99)
        for (invalid in listOf(valid.replace(hash,"ab"), valid.replace("210000","-1"),
            valid.replace("210000","9999999999"), valid.replace("Luma-99","Luma-99-debug"),
            valid.replace("uploaded","new"), valid.replace("77","0"), entry(0))) {
            assertTrue(runCatching { latestRelease(Channel.STABLE,1) { "[$invalid]" } }.exceptionOrNull() is UpdateFailure)
        }
        assertNull(latestRelease(Channel.STABLE,1) { "[]" })
        assertNull(latestRelease(Channel.STABLE,1) { "[${valid.replace("\"prerelease\":false","\"prerelease\":null")}]" })
    }

    @Test fun repositoryAndRedirectBoundaries() {
        assertEquals("team/luma", repository(" https://github.com/team/luma/ "))
        for (bad in listOf("", "team/..", "../evil", "http://github.com/org/app", "team/app?token=abc",
            "https://github.com.evil/org/app", "org/name/releases", "me@host/app", "a/%2F"))
            assertNull(bad,repository(bad))
        assertTrue(GitHub.allowed(URI("https://api.github.com/repos/a/b/releases"),false))
        val download = URI("https://release-assets.githubusercontent.com/file?signature=123")
        assertTrue(GitHub.allowed(download,true))
        assertFalse(GitHub.allowed(download,false))
        for (uri in listOf("http://github.com/file","https://github.com@evil.org/file",
            "https://github.com.evil/file","https://api.github.com:8080/a","file:///test"))
            assertFalse(GitHub.allowed(URI(uri),true))
    }

    @Test fun rejectWrongPackageSignersCodeDowngradeAndPlatform() {
        val current = Identity("de.luma",21,setOf("a","b"),29)
        val apk = current.copy(code=99)
        verifyIdentity(current,apk,99,35)
        for (bad in listOf(apk.copy(name="de.luma.corelab"),apk.copy(signers=setOf("a")),
            apk.copy(signers=emptySet()),apk.copy(signers=setOf("a","b","c")),
            apk.copy(code=100),apk.copy(minSdk=36))) {
            assertThrows(UpdateFailure::class.java) { verifyIdentity(current,bad,99,35) }
        }
        for (code in listOf(20L,21L)) assertThrows(UpdateFailure::class.java) {
            verifyIdentity(current,apk.copy(code=code),code,35)
        }
    }

    @Test fun streamingChecksProgressSizeAndHash() = runBlocking {
        val output = ByteArrayOutputStream()
        val progress = mutableListOf<Int>()
        checkBytes(sample.inputStream(),candidate,output) { progress.add(it) }
        assertArrayEquals(sample,output.toByteArray())
        assertEquals(100,progress.last())
        assertTrue(progress.size > 1 && progress.zipWithNext().all { it.first < it.second })
        for (bad in listOf(sample.copyOf(100),sample + 1.toByte(),sample.copyOf().apply { this[42]++ })) {
            assertTrue(runCatching { checkBytes(bad.inputStream(),candidate) }.exceptionOrNull() is UpdateFailure)
        }
    }

    @Test fun verifiedCacheRechecksBeforeHandoffAndRemovesConsumedApk() = runBlocking {
        var inspected = 0
        val source = FakeGitHub()
        val cache = ApkStore(folder.root) { file, _ -> assertArrayEquals(sample,file.readBytes()); inspected++ }
        cache.fetch(source,"a/b",candidate) {}
        cache.fetch(source,"a/b",candidate) {}
        assertEquals(1,source.transfers)
        val apk = cache.verifiedFile(candidate)
        assertEquals(3,inspected)
        apk.writeText("modified")
        assertTrue(runCatching { cache.verifiedFile(candidate) }.exceptionOrNull() is UpdateFailure)
        cache.fetch(source,"a/b",candidate) {}
        assertEquals(2,source.transfers)
        cache.clean(99)
        assertFalse(apk.exists())
    }

    @Test fun cancellationAndRejectedSignatureLeaveNoApk() = runBlocking {
        val cache = ApkStore(folder.root) { _,_ -> throw UpdateFailure("signature") }
        val error = runCatching { cache.fetch(FakeGitHub(),"a/b",candidate) {} }
        assertEquals("signature",error.exceptionOrNull()?.message)
        val job = launch { cache.fetch(FakeGitHub(),"a/b",candidate) { cancel() } }
        job.join()
        assertTrue(job.isCancelled)
        assertFalse(folder.root.walk().any { it.isFile })
    }
}
