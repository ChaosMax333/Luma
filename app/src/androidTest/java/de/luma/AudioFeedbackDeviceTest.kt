package de.luma

import android.os.SystemClock
import android.util.Log
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import de.luma.ui.*
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class AudioFeedbackDeviceTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun previewBothCuesAndKeepProfile() {
        val vm = ui.runOnIdle { ViewModelProvider(ui.activity)[LearningViewModel::class.java] }
        ui.waitUntil(15000) { vm.state.value != null || vm.loadFailure.value != null }
        val s = checkNotNull(vm.state.value)
        assumeTrue(s.page == Page.HOME)
        val enable = InstrumentationRegistry.getArguments().getString("enableLumaSounds") == "true"
        if (enable && !s.options.sounds) {
            ui.runOnIdle { vm.preferences { it.copy(sounds = true) } }
            ui.waitUntil(5000) { vm.state.value!!.options.sounds && !vm.state.value!!.busy }
        }
        val expected = if (enable) s.options.copy(sounds = true) else s.options
        ui.onNodeWithText("Profil").performClick()
        ui.onNodeWithText("Einstellungen").performScrollTo().performClick()
        ui.onNodeWithText("Töne und Feedback", substring = true).performScrollTo().performClick()
        for (label in listOf("Erfolgston abspielen", "Fehlerton abspielen")) {
            val node = ui.onNodeWithText(label).performScrollTo()
            if (expected.volume > 0) {
                node.assertIsEnabled().performClick()
                SystemClock.sleep(750)
            } else node.assertIsNotEnabled()
        }
        assertEquals(s.data.copy(options = expected), vm.state.value!!.data)
        Log.i("LumaAudio","Preview complete, enabled=${expected.sounds}, volume=${expected.volume}, profile preserved")
    }
}
