package de.luma

import android.os.SystemClock
import android.util.Log
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import de.luma.core.GrammarPackManager
import de.luma.data.LumaDatabase
import de.luma.domain.Exercise
import de.luma.domain.Kind
import de.luma.domain.Session
import de.luma.ui.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class CorePracticeTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun gradedQuestionCanAdvanceWhileLoadingAndNextHintBelongsToCurrentAnswer() {
        val app = ui.activity.application
        assertEquals("de.luma.corelab", app.packageName)
        val store = ViewModelStore()
        val db = Room.inMemoryDatabaseBuilder(app, LumaDatabase::class.java).build()
        val packs = GrammarPackManager(app)
        val existed = packs.installed("en")
        val vm = ui.runOnIdle {
            ui.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            ViewModelProvider(store, viewModelFactory { initializer { LearningViewModel(app, db) } })[LearningViewModel::class.java]
        }
        try {
            if (!existed) packs.installBundled("en")
            ui.waitUntil(20000) { vm.state.value != null }
            val base = checkNotNull(vm.state.value)
            val word = base.words.first()
            val queue = listOf("I have an apple.", "This is a mistake.", "She goes to school.").map {
                Exercise(Kind.SENTENCE, word, "Übersetze", it)
            }
            val session = mutableStateOf(Session(word.lessonId, false, queue))
            ui.runOnIdle {
                ui.activity.setContent {
                    val state = base.copy(page=Page.PRACTICE, session=session.value)
                    LumaTheme(state.settings.appearance) {
                        WithLocalCore(state) { Practice(state,vm,null,false) {} }
                    }
                }
            }
            fun showGrade(text: String): Long {
                ui.onNode(hasSetTextAction()).performTextReplacement(text)
                val start = SystemClock.elapsedRealtime()
                ui.runOnIdle { session.value = session.value.copy(verdict=false) }
                return start
            }
            fun next() {
                ui.runOnIdle { session.value = session.value.next() }
                ui.waitForIdle()
            }
            val first = showGrade("I have a apple.")
            ui.onNodeWithText("Weiter").assertIsEnabled()
            val advance = SystemClock.elapsedRealtime() - first
            next()
            showGrade("This is a mistakke.")
            ui.waitUntil(95000) {
                ui.onAllNodesWithText("„mistakke“ → „mistake“", substring=true).fetchSemanticsNodes().isNotEmpty()
            }
            ui.onNodeWithText("„a“ → „an“", substring=true).assertDoesNotExist()
            next()
            ui.onNodeWithText("„mistakke“ → „mistake“", substring=true).assertDoesNotExist()
            val last = showGrade("She go to school.")
            ui.waitUntil(10000) {
                ui.onAllNodesWithText("„go“ → „goes“", substring=true).fetchSemanticsNodes().isNotEmpty()
            }
            Log.i("LumaCoreTiming","practice advanceMs=$advance warmUiMs=${SystemClock.elapsedRealtime()-last}")
            assertEquals(false, session.value.verdict)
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
