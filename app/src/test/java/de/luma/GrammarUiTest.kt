package de.luma

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import de.luma.grammar.*
import de.luma.ui.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-mdpi")
class GrammarUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun editNotePauseExamAndReviewUncertainAnswer() {
        val vm = ui.runOnIdle { ui.activity.isolatedLearningModel() }
        fun tap(text: String) {
            ui.onNodeWithText(text).performScrollTo().performClick()
            ui.waitForIdle()
        }
        fun waitFor(predicate: (LearningState) -> Boolean) {
            ui.waitUntil(15000) { ui.waitForIdle(); vm.state.value?.let { !it.busy && predicate(it) } == true }
            ui.waitForIdle()
        }
        fun back() {
            ui.onNodeWithContentDescription("Zurück").performScrollTo().performClick()
            ui.waitForIdle()
        }
        ui.waitUntil(20000) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            vm.state.value != null || vm.loadFailure.value != null
        }
        assertNull(vm.loadFailure.value)
        ui.waitForIdle()
        if (vm.state.value!!.page == Page.WELCOME) tap("Englisch starten")
        waitFor { it.page == Page.HOME }
        tap("Grammatik")
        tap("Simple Present")
        tap("Regel merken")
        waitFor { it.grammar.notes.size == 1 }
        back()
        tap("Meine Merkzettel")
        tap("Notiz bearbeiten")
        ui.onNode(hasSetTextAction()).performTextInput("Merksatz")
        tap("Notiz speichern")
        waitFor { it.grammar.notes["present"]?.text == "Merksatz" }
        back()
        tap("Grammatikprüfung")
        tap("Prüfung starten")
        waitFor { it.page == Page.EXAM }
        var skipped = false
        for (i in 0..4) {
            val current = vm.state.value!!.grammar.active!!
            val q = current.current
            if (!skipped && q.format in listOf(Format.FREE, Format.FIX, Format.TRANSFORM)) {
                val input = "Perhaps we could try something different."
                ui.onNode(hasSetTextAction()).performTextReplacement(input)
                tap("Pause")
                waitFor { it.page == Page.GRAMMAR && it.grammar.active?.draft == input }
                tap("Fortsetzen")
                ui.onNode(hasSetTextAction()).assertTextContains(input)
                tap("Antwort abgeben")
                waitFor { it.uncertain }
                tap("Ohne Wertung weiter")
                skipped = true
            } else {
                ui.runOnIdle { vm.gradeGrammar(current,q.solution) }
            }
            if (i < 4) {
                waitFor { it.grammar.active?.index == i+1 }
                ui.onNodeWithText("Richtig!").assertDoesNotExist()
            }
        }
        waitFor { it.page == Page.REVIEW && it.data.history.isNotEmpty() }
        assertTrue(skipped)
        ui.onNodeWithText("4 / 4 Punkte · 100 %").assertExists()
        assertEquals(20, vm.state.value!!.grammar.last!!.result.xp)
        tap("Zur Grammatik")
        tap("Letztes Ergebnis")
        assertEquals(1, vm.state.value!!.data.history.count { it.lessonId == "grammar" })
    }
}
