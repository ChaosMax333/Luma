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
import de.luma.domain.*
import de.luma.quest.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.Dispatchers
import org.junit.Rule
import org.junit.Test

class CelebrationDeviceTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun pendingResultAtLaunchAndOnlyOnce() {
        val store = ViewModelStore()
        val app = ui.activity.application
        val db = Room.inMemoryDatabaseBuilder(app,LumaDatabase::class.java).build()
        val expected = runBlocking(Dispatchers.IO) {
            val repo = de.luma.data.Repository(db)
            val word = repo.initialize().words.first()
            repo.settings { it.copy(onboarded = true) }
            repo.options { it.copy(quests = false,focus = false,animate = true) }
            val day = QuestStore(db).prepare().journey.day
            val seed = JourneyLevel.threshold(25,1).toInt()-7
            db.dao().finish(LearningHistory("before","grammar",0,day,"UTC",1,1,seed,true))
            val q = Exercise(Kind.CHOICE,word,word.source,word.target)
            val result = Session(word.lessonId,false,listOf(q)).graded(q.evaluate(q.solution))
            repo.finish(result)
            assertEquals(listOf(Rank.ADVENTURER),CelebrationStore(db).ready()!!.promotions)
            seed + result.xp
        }
        val vm = ui.runOnIdle {
            ViewModelProvider(store,viewModelFactory { initializer { LearningViewModel(app,db) } })[LearningViewModel::class.java]
                .also { model -> ui.activity.setContent { LumaApp(model) } }
        }
        try {
            ui.waitUntil(20000) {
                ui.waitForIdle()
                vm.state.value?.page == Page.RECAP && runBlocking(Dispatchers.IO) { CelebrationStore(db).ready() == null }
            }
            ui.waitForIdle()
            if (android.animation.ValueAnimator.areAnimatorsEnabled()) {
                ui.onNodeWithText("Adventurer").assertExists()
                ui.onNode(hasText("Fortfahren") or hasText("Überspringen")).performClick()
            }
            ui.onNodeWithText("Zum Lernpfad").performScrollTo().performClick()
            ui.waitForIdle()
            assertEquals(expected,vm.state.value!!.xp)
            assertNull(runBlocking(Dispatchers.IO) { CelebrationStore(db).ready() })
        } finally { ui.runOnIdle { store.clear() } }
    }

    @Test fun previewsAndRankOnlyOnResult() {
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
            tap("DE  →  EN   ▾")
            await(Page.LANGUAGE)
            assertEquals(setOf("de-en","de-fr"),vm.state.value!!.catalog.courses.map { it.id }.toSet())
            ui.onAllNodesWithText("In Planung").assertCountEquals(2)
            for ((german,native) in listOf("Vietnamesisch" to "Tiếng Việt","Polnisch" to "Polski")) {
                ui.onNodeWithText(native).assertExists()
                tap(german)
                ui.onNodeWithText("Diese Sprache ist bereits für Luma geplant. Der Sprachkurs befindet sich noch nicht in der aktiven Entwicklung.").assertExists()
                ui.onNodeWithText("Verstanden").performClick()
                ui.waitForIdle()
                assertEquals("de-en",vm.state.value!!.course.id)
            }
            ui.onNodeWithContentDescription("Zurück").performClick()
            await(Page.WELCOME)
            tap("Englisch starten")
            await(Page.HOME)
            val initial = JourneyLevel.threshold(10,1).toInt()-4
            val day = vm.state.value!!.today
            runBlocking(Dispatchers.IO) {
                db.dao().finish(LearningHistory("seed","grammar",0,day,"UTC",1,1,initial,true))
            }
            await(Page.HOME) { it.xp == initial }
            ui.runOnIdle { vm.flexible(Mode.DEEP,false) }
            await(Page.PRACTICE)
            val q = vm.state.value!!.session!!.question
            ui.runOnIdle { vm.submit(q.solution,q.pairs.associate { it.id to it.target }) }
            await(Page.PRACTICE) { it.session?.verdict == true && it.level.number == 10 }
            ui.onNodeWithText("Level Up!").assertDoesNotExist()
            assertNull(vm.state.value!!.presenting)
            assertNull(runBlocking(Dispatchers.IO) { CelebrationStore(db).ready() })
            ui.runOnIdle { vm.endRound() }
            await(Page.RESULT) { it.report?.lastLevel == 10 }
            ui.waitUntil(15000) { ui.waitForIdle(); runBlocking(Dispatchers.IO) { CelebrationStore(db).ready() == null } }
            ui.waitForIdle()
            if (android.animation.ValueAnimator.areAnimatorsEnabled()) {
                ui.onNodeWithText("Level Up!").assertExists()
                ui.onNodeWithText("Explorer").assertExists()
                ui.onNode(hasText("Fortfahren") or hasText("Überspringen")).performClick()
            }
            ui.waitForIdle()
            ui.onNodeWithText("Level Up!").assertDoesNotExist()
            ui.onNodeWithText("Neuer Rang · Explorer").assertExists()
            val id = vm.state.value!!.session!!.id
            assertNull(runBlocking(Dispatchers.IO) { CelebrationStore(db).take(id) })
            assertEquals(initial+5,vm.state.value!!.xp)
        } finally { ui.runOnIdle { store.clear() } }
    }
}
