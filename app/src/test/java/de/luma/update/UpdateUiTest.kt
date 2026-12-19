package de.luma.update

import android.content.Context
import android.os.Looper
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import de.luma.BuildConfig
import de.luma.MainActivity
import de.luma.ui.UpdateDialog
import de.luma.ui.UpdateSettings
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.net.UnknownHostException

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class UpdateUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private fun await(predicate: () -> Boolean) {
        ui.waitUntil(15000) {
            shadowOf(Looper.getMainLooper()).idle()
            predicate()
        }
        ui.waitForIdle()
    }

    @Test fun startupDoesNotBlockManualCheckShowsDialogAndCanDismiss() {
        val app = ui.activity.application
        val gate = CompletableDeferred<Unit>()
        val source = object : FakeGitHub() {
            override suspend fun find(repo: String, channel: Channel, installed: Long): Release {
                searches++
                gate.await()
                return candidate
            }
        }
        val model = ui.runOnIdle {
            app.getSharedPreferences("github-updates",Context.MODE_PRIVATE).edit()
                .putString("repo","demo/luma").putBoolean("auto",true).apply()
            UpdateViewModel(app,source,ApkStore(app.cacheDir) { _,_ -> }).also {
                ui.activity.setContent { MaterialTheme { UpdateSettings(it); UpdateDialog(it) } }
            }
        }
        await { model.state.value.stage == Stage.SEARCH }
        ui.onNodeWithText("Suche läuft …").assertIsNotEnabled()
        gate.complete(Unit)
        await { model.state.value.stage == Stage.OFFER }
        ui.onNodeWithText("Luma 1.2.3").assertExists()
        ui.onNodeWithText("Bessere Übungen").assertExists()
        ui.onNodeWithText("0,2 MB",substring=true).assertExists()
        assertEquals(0,source.transfers)
        ui.onNodeWithText("Später").performClick()
        ui.onNodeWithText("Nach Updates suchen").performClick()
        await { model.state.value.stage == Stage.OFFER }
        assertEquals(2,source.searches)
        ui.onNodeWithText("Herunterladen").performClick()
        await { model.state.value.stage == Stage.READY }
        assertEquals(1,source.transfers)
        ui.onNodeWithText("Später").performClick()
        assertEquals(Stage.IDLE,model.state.value.stage)
    }

    @Test fun offlineErrorsStayInSettingsAndChannelPersists() {
        val app = ui.activity.application
        val source = object : FakeGitHub() {
            override suspend fun find(repo: String, channel: Channel, installed: Long): Release? {
                searches++
                throw UnknownHostException()
            }
        }
        val model = ui.runOnIdle { UpdateViewModel(app,source) }
        await { model.state.value.stage == Stage.IDLE }
        if (BuildConfig.UPDATE_REPO.isEmpty()) assertEquals(0,source.searches)
        ui.runOnIdle {
            model.configure(repo=BuildConfig.UPDATE_REPO.ifBlank { "demo/luma" },channel=Channel.BETA,automatic=false)
            model.check()
        }
        await { model.state.value.message.contains("offline") }
        assertNull(model.state.value.release)
        val count = source.searches
        val again = ui.runOnIdle { UpdateViewModel(app,source) }
        await { again.state.value.stage == Stage.IDLE }
        assertEquals(Channel.BETA,again.state.value.channel)
        assertFalse(again.state.value.automatic)
        assertEquals(count,source.searches)
    }
}
