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
import de.luma.domain.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class LessonDeviceTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun lengthAndLessonCompletion() {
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
            assertEquals(18,vm.state.value!!.data.lessonSize)
            ui.onNodeWithText("Profil").performClick()
            tap("Einstellungen")
            tap("Intensiv · 25–35 Aufgaben")
            await(Page.SETTINGS) { it.data.lessonSize == 30 }
            tap("+")
            await(Page.SETTINGS) { it.data.lessonSize == 31 }
            ui.runOnIdle { vm.navigate(Page.HOME) }
            await(Page.HOME)
            tap("Getränke")
            tap("Lektion starten")
            await(Page.PRACTICE)
            val lesson = vm.state.value!!.session!!
            assertEquals(31,lesson.total)
            assertEquals(18,lesson.queue.map { it.word.id }.distinct().size)
            assertEquals(31,lesson.queue.map { it.fingerprint }.distinct().size)
            for (i in lesson.queue.indices) {
                val q = lesson.queue[i]
                ui.runOnIdle { vm.submit(q.solution,q.pairs.associate { it.id to it.target }) }
                await(Page.PRACTICE) { it.session?.verdict == true && it.journey.combo == i+1 }
                assertNull(vm.state.value!!.presenting)
                ui.runOnIdle { vm.next() }
                if (i < lesson.queue.lastIndex) await(Page.PRACTICE) { it.session?.index == i+1 }
            }
            await(Page.RESULT) { it.xp == 165 && it.report?.base == 165 && it.data.streak.count == 1 }
            assertEquals(15,vm.state.value!!.report!!.combo)
            if (android.animation.ValueAnimator.areAnimatorsEnabled()) {
                await(Page.RESULT) { it.presenting == lesson.id }
                ui.onNodeWithText("Level Up!").assertExists()
                ui.onNode(hasText("Fortfahren") or hasText("Überspringen")).performClick()
                ui.waitForIdle()
            }
            tap("Zum Lernpfad")
            await(Page.HOME)
            ui.runOnIdle { vm.selectCourse("de-fr") }
            await(Page.HOME) { it.course.id == "de-fr" }
            val fr = vm.state.value!!.catalog
            ui.runOnIdle { vm.start(fr.wordsFor(fr.lessons.first().id),false,false) }
            await(Page.PRACTICE)
            val french = vm.state.value!!.session!!
            assertEquals(31,french.total)
            assertTrue(french.queue.all { it.word.lessonId.startsWith("de-fr-") })
            assertEquals(31,french.queue.map { it.fingerprint }.distinct().size)
            assertEquals(165,vm.state.value!!.xp)
        } finally { ui.runOnIdle { store.clear() } }
    }
}
