package de.luma

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.activity.compose.setContent
import androidx.room.Room
import de.luma.data.LumaDatabase
import de.luma.ui.LumaApp
import org.junit.After
import de.luma.ui.LearningViewModel
import de.luma.ui.Page
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class DialogueDeviceTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private val store = ViewModelStore()
    @After fun closeTestProfile() { ui.runOnIdle { store.clear() } }

    @Test fun freeTextClarificationAndSeparateGrammarWithoutMicrophone() {
        // An incorrect reply now schedules a grammar review, even in an unfinished dialogue.
        val app = ui.activity.application
        val db = Room.inMemoryDatabaseBuilder(app, LumaDatabase::class.java).build()
        val vm = ui.runOnIdle {
            ViewModelProvider(store, viewModelFactory { initializer { LearningViewModel(app, db) } })[LearningViewModel::class.java]
                .also { model -> ui.activity.setContent { LumaApp(model) } }
        }
        ui.waitUntil(15000) { vm.state.value != null || vm.loadFailure.value != null }
        ui.runOnIdle { vm.welcome(30) }
        ui.waitUntil(10000) { vm.state.value?.let { !it.busy && it.page == Page.HOME && it.settings.onboarded } == true }
        val s = checkNotNull(vm.state.value)
        fun tap(text: String) {
            ui.onNodeWithText(text).performScrollTo().performClick()
            ui.waitForIdle()
        }
        ui.onNodeWithText("Dialoge").performClick()
        tap("Schwer")
        tap("Im Café bestellen")
        ui.onNodeWithText("Bestelle Kaffee oder Tee.").assertDoesNotExist()
        ui.onNodeWithText("I would like a coffee, please.").assertDoesNotExist()
        tap("Übersetzen")
        ui.onNodeWithText("Guten Morgen! Was darf es sein?").assertExists()
        tap("Eigene Antwort tippen")
        fun send(text: String, retry: Boolean = false) {
            ui.onNode(hasSetTextAction()).performTextReplacement(text)
            tap(if (retry) "Erneut versuchen" else "Antwort senden")
            ui.waitUntil(8000) { !vm.state.value!!.busy }
            ui.waitForIdle()
        }
        send("I wants coffee")
        ui.onNodeWithText("ohne -s", substring = true).assertExists()
        ui.onNodeWithText("milk in your coffee", substring = true).assertExists()
        assertEquals(1, vm.state.value!!.conversation!!.exchanges.size)
        ui.onNodeWithContentDescription("Zurück").performScrollTo().performClick()
        ui.onNodeWithText("Pausieren").performClick()
        ui.waitForIdle()
        tap("Mittagessen bestellen")
        tap("Eigene Antwort tippen")
        send("I don't want soup")
        assertTrue(vm.state.value!!.conversation!!.exchanges.isEmpty())
        send("Soup or sandwich?", true)
        ui.onNodeWithText("Möchtest du Suppe oder ein Sandwich?", substring = true).assertExists()
        assertTrue(vm.state.value!!.conversation!!.exchanges.isEmpty())
        send("I would have to soup.", true)
        ui.onNodeWithText("Vorschlag · I would have the soup.").assertExists()
        ui.onNodeWithText("bread with that", substring = true).assertExists()
        assertEquals("soup", vm.state.value!!.conversation!!.interpretation!!.entities.item)
        assertEquals(1, vm.state.value!!.grammar.progress["article"]!!.errors)
        send("Just the soup")
        assertEquals(2, vm.state.value!!.conversation!!.exchanges.size)
        send("The check please")
        assertEquals(3, vm.state.value!!.conversation!!.exchanges.size)
        ui.onNodeWithContentDescription("Zurück").performScrollTo().performClick()
        ui.onNodeWithText("Pausieren").performClick()
        ui.waitForIdle()
        assertEquals(Page.DIALOGUES, vm.state.value?.page)
        assertEquals(1, vm.state.value!!.grammar.progress["present"]!!.errors)
        ui.waitUntil(8000) { vm.state.value!!.data.dialogs.size == 2 }
        val after = vm.state.value!!.data
        assertEquals(s.data.history,after.history)
        assertEquals(s.data.progress,after.progress)
        assertEquals(s.data.streak,after.streak)
        assertEquals(s.data.badges,after.badges)
        assertEquals(s.data.settings,after.settings)
        assertEquals(s.data.saved,after.saved)
        assertEquals(listOf(1,3),after.dialogs.values.map { it.choices.size }.sorted())
        tap("Im Café bestellen")
        ui.onNodeWithText("milk in your coffee", substring = true).assertExists()
        val resumed = checkNotNull(vm.state.value!!.conversation)
        assertEquals(1,resumed.exchanges.size)
        assertEquals(after.dialogs.getValue(resumed.scene.id).id,resumed.id)
        assertEquals(1,vm.state.value!!.grammar.progress["present"]!!.attempts)
    }
}
