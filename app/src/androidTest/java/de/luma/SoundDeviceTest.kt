package de.luma

import android.media.SoundPool
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class SoundDeviceTest {
    @Test fun preloadAllCuesAndRequestSilentPlayback() {
        val pool = SoundPool.Builder().setMaxStreams(1).build()
        try {
            val resources = listOf(R.raw.cue_right, R.raw.cue_wrong, R.raw.cue_complete, R.raw.cue_level, R.raw.cue_badge, R.raw.cue_combo, R.raw.cue_quest,
                R.raw.cue_explorer,R.raw.cue_adventurer,R.raw.cue_scholar,R.raw.cue_master,R.raw.cue_legend)
            val latch = CountDownLatch(resources.size)
            pool.setOnLoadCompleteListener { _, _, status -> if (status == 0) latch.countDown() }
            val ids = resources.map { pool.load(InstrumentationRegistry.getInstrumentation().targetContext, it, 1) }
            assertTrue(latch.await(10, TimeUnit.SECONDS))
            ids.forEach {
                val stream = pool.play(it, 0f, 0f, 1, 0, 1f)
                assertTrue(stream > 0)
                pool.stop(stream)
            }
        } finally {
            pool.release()
        }
    }
}
