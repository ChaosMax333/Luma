package de.luma

import androidx.activity.compose.setContent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import de.luma.core.GrammarPackManager
import de.luma.data.LumaDatabase
import de.luma.ui.LearningViewModel
import de.luma.ui.LumaApp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class CoreStudioUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun bundledPackCorrectionAndFallback() {
        val app = ui.activity.application
        assertEquals("de.luma.corelab", app.packageName)
        val store = ViewModelStore()
        val db = Room.inMemoryDatabaseBuilder(app, LumaDatabase::class.java).build()
        val packs = GrammarPackManager(app)
        val existed = packs.installed("en")
        val vm = ui.runOnIdle {
            ui.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            ViewModelProvider(store, viewModelFactory { initializer { LearningViewModel(app, db) } })[LearningViewModel::class.java]
                .also { model -> ui.activity.setContent { LumaApp(model) } }
        }
        fun await(label: String) = ui.waitUntil(95000) {
            ui.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty()
        }
        fun tap(label: String) {
            await(label)
            // A moving scroll viewport or an IME inset can intercept injected coordinates.
            // Activate the enabled button through its actual Compose accessibility action.
            val button = ui.onNodeWithText(label).performScrollTo()
            ui.waitForIdle()
            button.assertIsDisplayed().assertIsEnabled().performSemanticsAction(SemanticsActions.OnClick)
            ui.waitForIdle()
        }
        try {
            tap("Englisch starten")
            tap("Grammar Studio")
            if (!existed) tap("Grammar Core offline installieren")
            await("Offline-Paket entfernen")
            ui.onNode(hasSetTextAction()).performTextReplacement("I have a apple.")
            tap("Offline prüfen")
            await("Grammar Core offline + Luma")
            tap("Übernehmen · „an“")
            ui.waitUntil(5000) {
                ui.onAllNodes(hasSetTextAction() and hasText("I have an apple.")).fetchSemanticsNodes().size == 1
            }
            ui.runOnIdle { assertEquals("I have an apple.", vm.studioText) }
            if (!existed) {
                tap("Offline-Paket entfernen")
                await("Grammar Core offline installieren")
                assertFalse(packs.installed("en"))
                tap("Erneut prüfen")
                await("Luma offline")
            }
            assertEquals("", vm.studioOrigin)
            assertEquals(0, vm.state.value!!.xp)
        } finally {
            ui.runOnIdle {
                ui.activity.window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                store.clear()
            }
            if (!existed) packs.remove("en")
            db.close()
        }
    }
}
