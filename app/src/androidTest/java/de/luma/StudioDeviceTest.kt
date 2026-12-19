package de.luma

import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import de.luma.data.LumaDatabase
import de.luma.studio.*
import de.luma.ui.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class StudioDeviceTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun offlineCorrectionAndConsent() {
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
        fun waitFor(label: String) = ui.waitUntil(20000) {
            ui.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty()
        }
        try {
            waitFor("Englisch starten")
            tap("Englisch starten")
            waitFor("Grammar Studio")
            tap("Grammar Studio")
            ui.onNode(hasSetTextAction()).performTextReplacement("She work in a restaurant.")
            tap("Offline prüfen")
            waitFor("Übernehmen · „works“")
            tap("Fehler bestätigen und Regel merken")
            ui.waitUntil(10000) { vm.state.value?.grammar?.notes?.containsKey("present") == true }
            tap("Übernehmen · „works“")
            assertEquals("She works in a restaurant.",vm.studioText)
            tap("Erneut prüfen")
            waitFor("Luma offline")
            tap("Französisch")
            ui.onNode(hasSetTextAction()).performTextReplacement("Elle est content.")
            tap("Erneut prüfen")
            waitFor("Übernehmen · „contente“")
            tap("Mit LanguageTool prüfen")
            ui.onNodeWithText("Abbrechen").performClick()
            assertEquals("",vm.studioOrigin)
            assertEquals("de-en",vm.state.value!!.course.id)
            assertEquals(0,vm.state.value!!.xp)
        } finally { ui.runOnIdle { store.clear() } }
    }

    @Test fun explicitLoopbackProbe() {
        org.junit.Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("studioUsb") == "yes")
        runBlocking {
            for ((code,text) in listOf("en" to "She go to school.", "fr" to "Elle sont ici.")) {
                val start = System.nanoTime()
                val report = LanguageToolProvider(USB_SERVER).check(code,text)
                assertTrue(report.issues.any { it.corrections.isNotEmpty() })
                android.util.Log.i("Luma","Studio USB $code issues=${report.issues.size} ms=${(System.nanoTime()-start)/1000000}")
            }
        }
    }
}
