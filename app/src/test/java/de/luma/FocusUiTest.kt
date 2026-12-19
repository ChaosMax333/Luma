package de.luma

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import de.luma.domain.*
import de.luma.ui.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import androidx.core.view.drawToBitmap
import android.graphics.Bitmap
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h850dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FocusUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun quickResumeFocusSettingsAndDeepCredits() {
        val vm = ui.runOnIdle { ViewModelProvider(ui.activity)[LearningViewModel::class.java] }
        fun await(condition: (LearningState) -> Boolean) {
            try {
                ui.waitUntil(15000) { ui.waitForIdle(); vm.state.value?.let { !it.busy && condition(it) } == true }
            } catch (e: ComposeTimeoutException) {
                val s = vm.state.value
                throw AssertionError("Page=${s?.page} busy=${s?.busy} error=${s?.error} proposed=${s?.proposed?.mode} current=${s?.session?.mode} index=${s?.session?.index} xp=${s?.xp}", e)
            }
            ui.waitForIdle()
        }
        fun tap(text: String) {
            ui.onNodeWithText(text).performScrollTo().performClick()
            ui.waitForIdle()
        }
        fun render(name: String) = ui.runOnIdle {
            val file = File("build/reports/screens/$name.png")
            file.parentFile?.mkdirs()
            file.outputStream().use { ui.activity.window.decorView.drawToBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        await { it.page == Page.WELCOME || it.page == Page.HOME }
        if (vm.state.value!!.page == Page.WELCOME) tap("Englisch starten")
        await { it.page == Page.HOME }
        ui.onNodeWithText("Profil").performClick()
        tap("Einstellungen")
        ui.onNodeWithText("Luma Focus").performScrollTo()
        ui.onAllNodes(isToggleable()).onLast().performClick()
        await { it.options.focus }
        tap("25")
        await { it.options.breakMinutes == 25 }
        ui.onNodeWithContentDescription("Zurück").performScrollTo().performClick()
        ui.onNodeWithText("Lernpfad").performClick()
        await { it.page == Page.HOME }
        // The native renderer may share an earlier test's paused lesson. Always exercise replacement.
        if (vm.state.value!!.data.saved == null) {
            tap("Quick Learn starten")
            await { it.session != null }
            tap("Pause")
            await { it.page == Page.HOME && it.data.saved != null }
        }
        val savedId = vm.state.value!!.data.saved!!.sessionId
        tap("Quick Learn starten")
        await { it.proposed?.mode == Mode.QUICK }
        assertEquals(savedId, vm.state.value!!.data.saved?.sessionId)
        ui.onNodeWithText("Neue Runde starten").performClick()
        await { it.session?.total == 3 }
        val original = checkNotNull(vm.state.value!!.session)
        render("focus")
        tap("Pause")
        await { it.page == Page.HOME && it.data.saved != null }
        render("resume")
        tap("Fortsetzen")
        await { it.session?.id == original.id }
        assertEquals(original.queue, vm.state.value!!.session!!.queue)
        ui.runOnIdle { vm.endRound() }
        await { it.page == Page.HOME && it.data.saved == null }
        tap("Deep")
        tap("Deep Focus starten")
        await { it.session?.deep == true }
        val start = vm.state.value!!.xp
        repeat(6) { i ->
            val q = vm.state.value!!.session!!.question
            ui.runOnIdle { vm.submit(q.solution, q.pairs.associate { it.id to it.target }) }
            await { it.xp == start + 5 * (i + 1) && it.session?.verdict == true }
            if (i < 5) {
                tap("Weiter")
                await { it.session?.verdict == null && it.session?.answered == i + 1 }
            }
        }
        tap("Deep Focus beenden")
        await { it.page == Page.RESULT && it.data.saved == null }
        assertEquals(start + 30, vm.state.value!!.xp)
        tap("Zum Lernpfad")
        ui.onNodeWithText("Statistik").performClick()
        ui.onNodeWithText("Deine Quests").performScrollTo().assertExists()
        ui.onNodeWithText("Dein Lernkalender").performScrollTo().assertExists()
    }
}
