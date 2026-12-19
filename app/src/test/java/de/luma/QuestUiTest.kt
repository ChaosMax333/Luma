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

import androidx.core.view.drawToBitmap

@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35],qualifiers = "w390dp-h844dp-mdpi")
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class QuestUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun swapEquipAndEarnOneComboThroughAnswers() {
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
            tap("Luma Quest")
            await(Page.QUEST) { it.quest.goals.size == 4 }
            ui.onNodeWithText("Novice").assertExists()
            ui.runOnIdle {
                val file = java.io.File("build/reports/screens/quest.png")
                file.parentFile?.mkdirs()
                file.outputStream().use { ui.activity.window.decorView.drawToBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG,100,it) }
            }
            ui.onAllNodesWithText("Tagesquest tauschen").onFirst().performScrollTo().performClick()
            ui.onNodeWithText("Tauschen").performClick()
            await(Page.QUEST) { it.quest.goals.count { goal -> goal.exchanged } == 1 }
            ui.onNodeWithText("Tagesquest tauschen").assertDoesNotExist()
            tap("Ränge")
            tap("Keimling tragen")
            await(Page.QUEST) { it.game.design == 0 }
            ui.onNodeWithContentDescription("Zurück").performScrollTo().performClick()
            await(Page.HOME)
            tap("Quick")
            tap("Quick Learn starten")
            await(Page.PRACTICE)
            val total = vm.state.value!!.session!!.total
            assertEquals(6,total)
            repeat(total) { i ->
                val question = vm.state.value!!.session!!.question
                ui.runOnIdle {
                    repeat(2) { vm.submit(question.solution,question.pairs.associate { it.id to it.target }) }
                }
                await(Page.PRACTICE) { it.session?.verdict == true && it.journey.combo == i + 1 }
                if (i < total-1) {
                    tap("Weiter")
                    await(Page.PRACTICE) { it.session?.index == i + 1 }
                }
            }
            assertEquals(3,vm.state.value!!.journey.comboXp)
            ui.runOnIdle { vm.next() }
            await(Page.RESULT) { it.xp > 0 }
            ui.runOnIdle { vm.navigate(Page.QUEST) }
            await(Page.QUEST)
            tap("Rekorde")
            ui.onNodeWithText("Beste Combo · 6").assertExists()
            ui.onNodeWithText("Combo Champion").assertExists()
            ui.runOnIdle { vm.configureQuest { it.copy(enabled = false) } }
            await(Page.QUEST) { !it.game.enabled }
            ui.runOnIdle { vm.back() }
            await(Page.HOME)
            ui.onNodeWithText("Luma Quest").assertDoesNotExist()
            ui.onNodeWithText("Englischkurs · A1 bis C1").assertExists()
        } finally { ui.runOnIdle { store.clear() } }
    }
}
