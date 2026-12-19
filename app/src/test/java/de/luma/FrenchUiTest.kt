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
class FrenchUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun frenchOnboardingGrammarAndPlacement() {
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
            tap("DE  →  EN   ▾")
            await(Page.LANGUAGE)
            tap("Deutsch   →   Französisch")
            await(Page.WELCOME) { it.language == "Französisch" }
            tap("Französisch starten")
            await(Page.HOME)
            tap("Grammatik")
            await(Page.GRAMMAR)
            tap("Être · sein")
            await(Page.TOPIC)
            ui.onNodeWithText("Je suis à Paris.").assertExists()
            ui.runOnIdle { vm.navigate(Page.HOME) }
            await(Page.HOME)
            tap("Französischkurs · A1 bis C1")
            await(Page.COURSE)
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
            assertEquals(6,vm.state.value!!.ger!!.reports.single().right)
            assertEquals(0,vm.state.value!!.xp)
        } finally { ui.runOnIdle { store.clear() } }
    }
}
