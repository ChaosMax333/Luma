package de.luma

import android.os.SystemClock
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import de.luma.core.GrammarPackManager
import de.luma.ui.LocalCoreProvider
import de.luma.studio.GrammarChecker
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class CoreLabTest {
    @Test fun integratedOfflineCheck() = runBlocking {
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("de.luma.corelab",ctx.packageName)
        val packs=GrammarPackManager(ctx)
        assertEquals(setOf("en","fr"),packs.available())
        val provider=withContext(Dispatchers.Main) { LocalCoreProvider(ctx) }
        try {
            for ((code,text,id) in listOf(Triple("en","I have a apple.","EN_A_VS_AN"),Triple("fr","Elle sont ici.","ACCORD_R_PERS_VERBE"))) {
                val existed=packs.installed(code)
                try {
                    if (!existed) packs.installBundled(code)
                    val start = SystemClock.elapsedRealtime()
                    provider.prepare(code)
                    val ready = SystemClock.elapsedRealtime()
                    val result=GrammarChecker().check(code,text,provider)
                    val first = SystemClock.elapsedRealtime()
                    val repeated = provider.check(code, if (code=="en") "She go to school." else "Le pomme.")
                    val end = SystemClock.elapsedRealtime()
                    val expected = if (code=="en") "HE_VERB_AGR" else "D_N_E_OU_E"
                    assertTrue(repeated.issues.any { it.externalId == expected })
                    Log.i("LumaCoreTiming","$code loadMs=${ready-start} firstMs=${first-ready} nextMs=${end-first}")
                    assertTrue("Unexpected repeated cold load",end-ready < ready-start)
                    assertTrue(result.source.contains("Grammar Core"))
                    val issue=result.issues.first { it.externalId==id }
                    assertNotEquals(text,result.apply(text,issue,issue.corrections.first()))
                    // Enter the Binder call and skip on the same main-loop turn, before its reply.
                    withContext(Dispatchers.Main.immediate) {
                        val old = launch(start=CoroutineStart.UNDISPATCHED) {
                            provider.checkAnswer(code, "Luma. ".repeat(200))
                        }
                        assertTrue(old.isActive)
                        old.cancelAndJoin()
                    }
                    val skipped = SystemClock.elapsedRealtime()
                    val current = withTimeout(10000) { provider.checkAnswer(code,text) }
                    assertTrue(current.issues.any { it.externalId == id })
                    Log.i("LumaCoreTiming","$code afterSkipMs=${SystemClock.elapsedRealtime()-skipped}")
                } finally {
                    if (!existed) packs.remove(code)
                }
            }
        } finally { withContext(Dispatchers.Main) { provider.close() } }
    }
}
