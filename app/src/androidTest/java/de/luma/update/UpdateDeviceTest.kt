package de.luma.update

import android.content.Intent
import androidx.test.platform.app.InstrumentationRegistry
import de.luma.BuildConfig
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

class UpdateDeviceTest {
    @Test fun installedApkCannotReinstallItselfAndUriIsReadOnly() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assumeTrue(context.packageName == "de.luma")
        val apk = File(context.applicationInfo.sourceDir)
        val same = Release("same",BuildConfig.VERSION_CODE.toLong(),false,"",1,apk.length(),"")
        val failure = runCatching { verifyArchive(context,apk,same) }.exceptionOrNull()
        assertTrue(failure is UpdateFailure && failure.detail.contains("Versionscode"))
        val folder = File(context.cacheDir,"updates/verified").apply { mkdirs() }
        val file = File.createTempFile("test-", ".apk",folder)
        try {
            val intent = installerIntent(context,file)
            assertEquals("content",intent.data?.scheme)
            assertEquals("de.luma.updates",intent.data?.authority)
            assertEquals(Intent.FLAG_GRANT_READ_URI_PERMISSION,intent.flags)
            assertTrue(runCatching { installerIntent(context,File(context.cacheDir,"other.apk")) }.isFailure)
        } finally { file.delete() }
    }
}
