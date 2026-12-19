package de.luma

import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import de.luma.data.LumaDatabase
import de.luma.grammar.*
import de.luma.ui.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Separate in-memory Room instance. No synthetic grammar attempts in the real learning history. */
class GrammarDeviceTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun grammarLibraryNoteTrainingAndExam() {
        val store = ViewModelStore()
        val app = ui.activity.application
        val db = Room.inMemoryDatabaseBuilder(app, LumaDatabase::class.java).build()
        val vm = ui.runOnIdle {
            ViewModelProvider(store, viewModelFactory { initializer { LearningViewModel(app, db) } })[LearningViewModel::class.java]
                .also { model -> ui.activity.setContent { LumaApp(model) } }
        }
        fun tap(text: String) {
            ui.onNodeWithText(text).performScrollTo().performClick()
            ui.waitForIdle()
        }
        fun await(page: Page, predicate: (LearningState) -> Boolean = { true }) {
            ui.waitUntil(15000) { vm.state.value?.let { !it.busy && it.page == page && predicate(it) } == true }
            ui.waitForIdle()
        }
        fun back() {
            ui.onNodeWithContentDescription("Zurück").performScrollTo().performClick()
            ui.waitForIdle()
        }
        try {
            await(Page.WELCOME)
            tap("Englisch starten")
            await(Page.HOME)
            tap("Grammatik")
            tap("Simple Present")
            tap("Mehr Beispiele und Ausnahmen")
            ui.onNodeWithText("Mia work in a restaurant.").assertExists()
            tap("Regel merken")
            await(Page.TOPIC) { it.grammar.notes.size == 1 }
            back()
            tap("Meine Merkzettel")
            tap("Notiz bearbeiten")
            ui.onNode(hasSetTextAction()).performTextInput("Test")
            tap("Notiz speichern")
            await(Page.NOTES) { it.grammar.notes["present"]?.text == "Test" }
            tap("☆ Favorit")
            await(Page.NOTES) { it.grammar.notes["present"]?.favorite == true }
            tap("Gelernt")
            await(Page.NOTES) { it.grammar.notes["present"]?.learned == true }
            tap("Regel üben")
            await(Page.EXAM)
            repeat(2) { index ->
                val exam = vm.state.value!!.grammar.active!!
                val q = exam.current
                val value = if (index == 0) q.example.wrong else q.solution
                ui.runOnIdle { vm.gradeGrammar(exam, value); vm.gradeGrammar(exam, value) }
                await(Page.EXAM) { it.grammar.active?.showing == true }
                assertEquals(index + 1, vm.state.value!!.grammar.active!!.answers.size)
                if (index == 0) ui.onNodeWithText("Wiederholungsaufgabe").assertExists()
                tap("Weiter")
                await(Page.EXAM) { it.grammar.active?.index == index + 1 }
            }
            tap("Pause")
            await(Page.GRAMMAR)
            tap("Fortsetzen")
            await(Page.EXAM) { it.grammar.active?.index == 2 }
            tap("Pause")
            await(Page.GRAMMAR)
            tap("Runde verwerfen")
            ui.onNodeWithText("Verwerfen").performClick()
            await(Page.GRAMMAR) { it.grammar.active == null }
            tap("Grammatikprüfung")
            tap("Prüfung starten")
            await(Page.EXAM)
            repeat(5) { index ->
                val exam = vm.state.value!!.grammar.active!!
                val q = exam.current
                when (q.format) {
                    Format.ORDER -> {
                        val words = q.solution.trimEnd('.', '?').replace(",", "").split(" ")
                        words.forEach { word ->
                            ui.onAllNodesWithText(word).onLast().performScrollTo().performClick()
                            ui.waitForIdle()
                        }
                    }
                    Format.GAP, Format.TENSE -> tap(q.solution)
                    else -> ui.onNode(hasSetTextAction()).performTextReplacement(q.solution)
                }
                tap("Antwort abgeben")
                if (index < 4) {
                    await(Page.EXAM) { it.grammar.active?.index == index + 1 }
                    ui.onNodeWithText("Richtig!").assertDoesNotExist()
                }
            }
            await(Page.REVIEW) { it.xp == 25 }
            ui.onNodeWithText("5 / 5 Punkte · 100 %").assertExists()
            assertEquals(1, vm.state.value!!.data.history.size)
        } finally {
            ui.runOnIdle { store.clear() }
            db.close()
        }
    }
}
