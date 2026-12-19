package de.luma

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import de.luma.domain.Mode
import de.luma.ui.LearningViewModel
import de.luma.ui.Page
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class FocusDeviceTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun startPauseResumeAndDiscardOnlyOurUnansweredQuickRound() {
        val vm = ui.runOnIdle { ViewModelProvider(ui.activity)[LearningViewModel::class.java] }
        ui.waitUntil(15000) { vm.state.value != null || vm.loadFailure.value != null }
        val s = checkNotNull(vm.state.value)
        assumeTrue(s.page == Page.HOME && s.data.saved == null)
        fun tap(text: String) {
            ui.onNodeWithText(text).performScrollTo().performClick()
            ui.waitForIdle()
        }
        fun await(page: Page) {
            ui.waitUntil(10000) { vm.state.value?.let { !it.busy && it.page == page } == true }
            ui.waitForIdle()
        }
        tap("Quick")
        tap("Quick Learn starten")
        await(Page.PRACTICE)
        val quick = checkNotNull(vm.state.value?.session)
        assertEquals(Mode.QUICK, quick.mode)
        assertEquals(Mode.QUICK.count(s.options.focus,s.data.lessonSize),quick.total)
        tap("Pause")
        await(Page.HOME)
        ui.waitUntil(10000) { vm.state.value!!.data.saved?.sessionId == quick.id }
        tap("Fortsetzen")
        await(Page.PRACTICE)
        val restored = checkNotNull(vm.state.value!!.session)
        assertEquals(quick.queue, restored.queue)
        assertEquals(quick.id, restored.id)
        ui.onNodeWithContentDescription("Runde verlassen").performScrollTo().performClick()
        ui.onNodeWithText("Beenden").performClick()
        await(Page.HOME)
        ui.waitUntil(10000) { vm.state.value!!.data.saved == null }
        assertEquals(s.data, vm.state.value!!.data)
    }
}
