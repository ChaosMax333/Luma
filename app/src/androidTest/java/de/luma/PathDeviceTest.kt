package de.luma

import android.util.Log
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import de.luma.ui.LearningViewModel
import de.luma.ui.Page
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.Assume.assumeTrue
import java.security.MessageDigest

/** Read-only navigation on an onboarded installation. Never submit answers to the real database. */
class PathDeviceTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun expandAndOpenEveryUnit() {
        val vm = ui.runOnIdle { ViewModelProvider(ui.activity)[LearningViewModel::class.java] }
        ui.waitUntil(15000) { vm.state.value != null || vm.loadFailure.value != null }
        val s = checkNotNull(vm.state.value)
        assumeTrue(s.page == Page.HOME)
        val fingerprint = MessageDigest.getInstance("SHA-256").digest(
            listOf(s.data.progress.toSortedMap(), s.data.history, s.data.streak, s.data.badges.sorted(), s.xp)
                .toString().toByteArray()).joinToString("") { "%02x".format(it) }
        Log.i("LumaTest", "Progress digest $fingerprint")
        val current = checkNotNull(s.current)
        val ordered = s.units.sortedBy { it.id == current.unitId }
        for (unit in ordered) {
            val label = "${unit.position + 1}  ·  ${unit.title}".uppercase()
            val lessons = s.lessons.filter { it.unitId == unit.id }
            Log.i("LumaTest", "Opening ${unit.id}")
            val first = ui.onNode(hasText(lessons.first().title) and hasContentDescription("Lektion öffnen"))
            val heading = ui.onNodeWithText(label)
            if (unit.id == current.unitId) heading.performScrollTo().performClick()
            heading.performScrollTo().performClick()
            for (lesson in lessons) ui.onNode(hasText(lesson.title) and hasContentDescription("Lektion öffnen")).assertExists()
            first.performScrollTo().performClick()
            ui.waitForIdle()
            ui.onNodeWithText("Lektion starten").assertExists()
            assertEquals(lessons.first().id, vm.state.value?.selected)
            ui.onNodeWithContentDescription("Zurück").performClick()
            ui.waitForIdle()
            assertEquals(Page.HOME, vm.state.value?.page)
        }
        assertEquals(s.data, vm.state.value?.data)
    }
}
