package de.luma

import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import de.luma.data.*
import de.luma.domain.*
import de.luma.safe.*
import de.luma.ui.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.util.UUID

class SafeDeviceTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun localPreviewCancelConfirmAndEncryptedFileOnIsolatedDatabase() {
        val app = ui.activity.application
        val dir = File(app.cacheDir,"test-" + UUID.randomUUID())
        val db = Room.inMemoryDatabaseBuilder(app,LumaDatabase::class.java).build()
        db.backupFolder = dir
        val store = ViewModelStore()
        val vm = ui.runOnIdle {
            ViewModelProvider(store,viewModelFactory { initializer { LearningViewModel(app,db) } })[LearningViewModel::class.java]
                .also { model -> ui.activity.setContent { LumaApp(model) } }
        }
        fun tap(label: String) {
            ui.onNodeWithText(label).performScrollTo().performClick()
            ui.waitForIdle()
        }
        fun waitPage(page: Page) = ui.waitUntil(20000) {
            vm.state.value?.let { it.page == page && !it.busy } == true && !vm.safe.state.value.busy
        }
        try {
            waitPage(Page.WELCOME)
            tap("Englisch starten")
            waitPage(Page.HOME)
            ui.runOnIdle { vm.navigate(Page.SETTINGS) }
            waitPage(Page.SETTINGS)
            tap("Luma Safe")
            waitPage(Page.SAFE)
            tap("Backup jetzt erstellen")
            ui.waitUntil(20000) { vm.safe.state.value.entries.size == 1 }
            ui.onNodeWithText("Schließen").performClick()
            val entry = vm.safe.state.value.entries.single()
            val old = vm.state.value!!.settings.goal
            runBlocking { Repository(db).settings { it.copy(goal = 99) } }
            repeat(2) { i ->
                ui.runOnIdle { vm.safe.inspect(entry) }
                ui.waitUntil(20000) { vm.safe.state.value.preview != null }
                ui.onNodeWithText(if (i == 0) "Abbrechen" else "Lernstand ersetzen").performClick()
                if (i == 0) assertEquals(99,runBlocking { db.dao().settings()!!.goal })
            }
            waitPage(Page.HOME)
            assertEquals(old,vm.state.value!!.settings.goal)
            runBlocking {
                val safe = BackupRepository(db,dir)
                val file = File(dir,"encrypted.lumabackup")
                val provider = object : BackupProvider {
                    override fun read() = file.inputStream()
                    override fun write(bytes: ByteArray) = file.writeBytes(bytes)
                }
                db.dao().save(UserProgress("de-en-drinks-water",3,1,1))
                db.dao().save(UserProgress("de-fr-fr-test",4,1,2))
                val before = safe.capture(42)
                val pass = "Essai privé 2026".toCharArray()
                safe.export(provider,pass)
                Repository(db).settings { it.copy(goal = 80) }
                safe.restore(safe.prepare(provider,pass))
                assertArrayEquals(before,safe.capture(42))
            }
        } finally { ui.runOnIdle { store.clear() }; dir.deleteRecursively() }
    }
}
