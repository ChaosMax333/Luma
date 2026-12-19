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
import de.luma.ui.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35],qualifiers = "w390dp-h844dp-mdpi")
class CurriculumUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun coursePathFeedbackResumeAndPlacement() {
        val store = ViewModelStore()
        val app = ui.activity.application
        val db = Room.inMemoryDatabaseBuilder(app,LumaDatabase::class.java).build()
        val vm = ui.runOnIdle {
            ViewModelProvider(store,viewModelFactory { initializer { LearningViewModel(app,db) } })[LearningViewModel::class.java]
                .also { model -> ui.activity.setContent { LumaApp(model) } }
        }
        fun tap(label: String) {
            ui.onNodeWithText(label).performScrollTo().performClick()
            ui.waitForIdle()
        }
        fun await(page: Page, predicate: (LearningState) -> Boolean = { true }) {
            ui.waitUntil(20000) { ui.waitForIdle(); vm.state.value?.let { it.page == page && !it.busy && predicate(it) } == true }
            ui.waitForIdle()
        }
        try {
            await(Page.WELCOME)
            tap("Englisch starten")
            await(Page.HOME)
            tap("Englischkurs · A1 bis C1")
            await(Page.COURSE)
            tap("C1")
            ui.onNodeWithText("In Planung",substring = true).assertExists()
            tap("A1")
            tap("Lernfeld öffnen")
            await(Page.FIELD)
            tap("Lernfeld starten")
            await(Page.COURSE_RUN)
            tap("E")
            tap("Prüfen")
            await(Page.COURSE_RUN) { it.ger?.active?.showing == true }
            ui.onNodeWithText("Richtig!").assertExists()
            tap("Pause")
            await(Page.COURSE)
            tap("Kurs fortsetzen")
            await(Page.COURSE_RUN)
            tap("Weiter")
            await(Page.COURSE_RUN) { it.ger?.active?.index == 1 }
            tap("Pause")
            await(Page.COURSE)
            tap("Kursrunde verwerfen")
            ui.onNodeWithText("Verwerfen").performClick()
            await(Page.COURSE) { it.ger?.active == null }
            tap("Tests")
            tap("A1-Einstiegstest")
            await(Page.COURSE_RUN)
            repeat(6) { i ->
                val key = vm.state.value!!.ger!!.active!!.current.question.key
                tap(key)
                tap("Antwort abgeben")
                if (i < 5) await(Page.COURSE_RUN) { it.ger?.active?.index == i+1 }
            }
            await(Page.COURSE_REPORT)
            ui.onNodeWithText("6 / 6 Punkte · 100 %").assertExists()
            assertEquals(6,vm.state.value!!.ger!!.profile.size)
            assertEquals(0,vm.state.value!!.xp)
            tap("Zum Kurspfad")
            tap("Profil")
            ui.onNodeWithText("Schreiben üben").assertExists()
        } finally { ui.runOnIdle { store.clear() } }
    }
}
