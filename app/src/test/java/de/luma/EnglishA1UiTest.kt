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
class EnglishA1UiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun newRoundHintResumeAndAcademy() {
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
            tap("A1-Training · 25 Themen")
            await(Page.A1)
            ui.onNodeWithText("Thema öffnen").performClick()
            await(Page.A1) { it.bank.size == 40 }
            ui.onNodeWithText("Training starten").performClick()
            await(Page.PRACTICE)
            val round = vm.state.value!!.session!!
            assertEquals(1,round.question.info!!.level)
            tap("Hinweis anzeigen")
            await(Page.PRACTICE) { it.session?.question?.info?.helped == true }
            tap(round.question.solution)
            tap("Prüfen")
            await(Page.PRACTICE) { it.session?.verdict == true }
            tap("Pause")
            await(Page.HOME) { it.data.saved != null }
            tap("Fortsetzen")
            await(Page.PRACTICE)
            assertEquals(true,vm.state.value!!.session!!.verdict)
            tap("Weiter")
            await(Page.PRACTICE) { it.session!!.index == 1 }
            tap("Pause")
            await(Page.HOME)
            tap("Englischkurs · A1 bis C1")
            await(Page.COURSE)
            tap("Tests")
            tap("A1.4 · Alltagstest")
            await(Page.COURSE_RUN)
            val cards = vm.state.value!!.ger!!.active!!.cards
            assertEquals(12,cards.distinctBy { it.fieldId }.size)
            assertTrue(cards.all { it.fieldId.startsWith("a1-") })
            for ((i,card) in cards.withIndex()) {
                val run = vm.state.value!!.ger!!.active!!
                val answer = if (i == 0) card.question.choices!!.first { it != card.question.key }
                    else card.question.key
                ui.runOnIdle { vm.submitCourse(run,answer) }
                if (i < 11) await(Page.COURSE_RUN) { it.ger?.active?.index == i+1 }
            }
            await(Page.COURSE_REPORT)
            assertEquals(11,vm.state.value!!.ger!!.last!!.right)
            tap("${cards.first().title} · 1×")
            await(Page.A1) { it.a1?.story == cards.first().fieldId }
            ui.runOnIdle { vm.difficulty(de.luma.domain.Pace.STRONG) }
            await(Page.A1) { it.data.adaptive.pace == de.luma.domain.Pace.STRONG }
            ui.runOnIdle { vm.startA1("food",false,mode = de.luma.domain.Mode.DEEP,replace = true) }
            await(Page.PRACTICE)
            val before = vm.state.value!!
            assertEquals(4,before.session!!.question.info!!.level)
            ui.runOnIdle { vm.submit("An unusual explanation about the moon.",emptyMap()) }
            await(Page.PRACTICE) { it.uncertain }
            assertEquals(before.data.progress,vm.state.value!!.data.progress)
            assertEquals(before.xp,vm.state.value!!.xp)
            assertNull(vm.state.value!!.session!!.verdict)
            repeat(5) { i ->
                val q = vm.state.value!!.session!!.question
                ui.runOnIdle { vm.submit(q.solution,q.pairs.associate { it.id to it.target }) }
                await(Page.PRACTICE) { it.session?.verdict == true }
                ui.runOnIdle { vm.next() }
                await(Page.PRACTICE) { it.session?.answered == i+1 && it.session?.verdict == null }
            }
            val fresh = vm.state.value!!.session!!
            assertEquals(5,fresh.prior)
            assertEquals(25,fresh.xp)
            assertTrue(fresh.queue.all { it.info?.topic == "food" })
            ui.runOnIdle { vm.pauseRound() }
            await(Page.HOME) { it.data.saved?.sessionId == fresh.id }
            tap("Fortsetzen")
            await(Page.PRACTICE)
            assertEquals(5,vm.state.value!!.session!!.prior)
        } finally { ui.runOnIdle { store.clear() } }
    }
}
