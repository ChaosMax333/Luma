package de.luma

import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import de.luma.data.*
import de.luma.domain.*
import de.luma.ui.LearningViewModel
import de.luma.ui.LumaApp
import de.luma.ui.Page
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

// Tests asserting a first lesson or a first note need a fresh profile even on a reused application.
internal fun MainActivity.isolatedLearningModel(): LearningViewModel {
    val app = application
    val factory = viewModelFactory {
        initializer {
            LearningViewModel(app, Room.inMemoryDatabaseBuilder(app, LumaDatabase::class.java).build())
        }
    }
    val model = ViewModelProvider(this, factory)["isolated-learning", LearningViewModel::class.java]
    setContent { LumaApp(model) }
    return model
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AppTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun awaitStartup(vm: LearningViewModel) {
        ui.waitUntil(20000) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            vm.state.value != null || vm.loadFailure.value != null
        }
        assertNull(vm.loadFailure.value)
        assertTrue(vm.state.value?.page in setOf(Page.WELCOME, Page.HOME))
        ui.waitForIdle()
    }

    private fun tap(text: String) {
        ui.onNodeWithText(text).performScrollTo().performClick()
        ui.waitForIdle()
    }

    private fun render(name: String) {
        ui.waitForIdle()
        ui.runOnIdle {
            val bitmap = ui.activity.window.decorView.drawToBitmap()
            val output = File("build/reports/screens/$name.png")
            output.parentFile?.mkdirs()
            output.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w390dp-h844dp-mdpi")
    fun speakingLessonWaitsForVoiceAndCanBeSwitchedToWriting() {
        val vm = ui.runOnIdle { ViewModelProvider(ui.activity)[LearningViewModel::class.java] }
        awaitStartup(vm)
        val initial = checkNotNull(vm.state.value)
        if (vm.state.value?.page == Page.WELCOME) tap("Englisch starten")
        ui.waitUntil(10000) { ui.waitForIdle(); vm.state.value?.page == Page.HOME }
        tap("Getränke")
        tap("Sprechen üben")
        ui.waitUntil(15000) { ui.waitForIdle(); vm.state.value?.session != null && !vm.state.value!!.busy }
        render("speaking")
        val question = checkNotNull(vm.state.value?.session).question
        ui.onNodeWithText("Sprechen").assertExists()
        ui.onNodeWithText(question.solution).assertExists()
        ui.onNodeWithText("Prüfen").assertIsNotEnabled()
        ui.onNode(hasSetTextAction()).assertDoesNotExist()
        tap("Schriftlich weiterüben")
        ui.waitUntil(10000) { ui.waitForIdle(); vm.state.value?.busy == false }
        ui.onNode(hasSetTextAction()).assertExists()
        val session = checkNotNull(vm.state.value?.session)
        assertEquals(0, session.index)
        assertTrue(session.queue.none { it.kind == Kind.SPEAK })
        assertEquals(question.solution, session.question.solution)
        assertEquals(initial.data.progress, vm.state.value!!.data.progress)
    }

    @Test fun completesLessonThroughTheInterface() {
        val vm = ui.runOnIdle { ui.activity.isolatedLearningModel() }
        fun awaitState(check: (de.luma.ui.LearningState) -> Boolean) {
            try {
                ui.waitUntil(15000) {
                    ui.waitForIdle()
                    vm.state.value?.let { !it.busy && check(it) } == true
                }
            } catch (e: ComposeTimeoutException) {
                val s = vm.state.value
                throw AssertionError("Page=${s?.page}, busy=${s?.busy}, xp=${s?.xp}, step=${s?.session?.index}, error=${s?.error}", e)
            }
            ui.waitForIdle()
        }
        awaitStartup(vm)
        assertEquals(0, vm.state.value!!.xp)
        if (vm.state.value?.page == Page.WELCOME) tap("Englisch starten")
        awaitState { it.page == Page.HOME }
        tap("Getränke")
        tap("Lektion starten")
        awaitState { it.session != null }
        val round = checkNotNull(vm.state.value!!.session)
        assertEquals(18,round.total)
        assertEquals(10,round.queue.map { it.word.id }.distinct().size)
        for (index in round.queue.indices) {
            awaitState { it.session?.index == index }
            val q = checkNotNull(vm.state.value?.session).question
            when (q.kind) {
                Kind.CHOICE, Kind.GAP -> tap(q.solution)
                Kind.ORDER -> q.solution.trimEnd('?').split(' ').forEach { tap(it) }
                Kind.MATCH -> q.pairs.forEach { tap(it.target) }
                else -> ui.onNode(hasSetTextAction()).performTextInput(q.solution)
            }
            tap("Prüfen")
            awaitState { it.session?.verdict == true }
            tap(if (index == round.queue.lastIndex) "Runde abschließen" else "Weiter")
        }
        awaitState { it.page == Page.RESULT && it.xp == 100 && it.report != null }
        if (android.animation.ValueAnimator.areAnimatorsEnabled()) {
            ui.waitUntil(10000) { ui.waitForIdle(); vm.state.value?.presenting == round.id }
            ui.waitForIdle()
            ui.onNodeWithText("Level Up!").assertExists()
            ui.onNode(hasText("Fortfahren") or hasText("Überspringen")).performClick()
            ui.waitForIdle()
        }
        ui.onNodeWithText("Alles richtig!").assertExists()
        tap("Zum Lernpfad")
        awaitState { it.page == Page.HOME && it.data.streak.count == 1 }
        ui.onNodeWithText("1 Tag").assertExists()
    }


    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w390dp-h844dp-mdpi")
    fun courseAndSettingsAreReachable() {
        val vm = ui.runOnIdle { ViewModelProvider(ui.activity)[LearningViewModel::class.java] }
        awaitStartup(vm)
        // Native Robolectric can reuse an already onboarded application across render tests.
        if (vm.state.value?.page == Page.HOME) ui.runOnIdle { vm.navigate(Page.WELCOME) }
        val weekly = vm.state.value!!.data.history.filter { it.day in vm.state.value!!.today - 6..vm.state.value!!.today }.sumOf { it.xp }
        render("welcome")
        if (vm.state.value?.page == Page.WELCOME) tap("Englisch starten")
        ui.waitUntil(10000) { ui.waitForIdle(); vm.state.value?.page == Page.HOME }
        render("path")
        ui.onNodeWithText("Wörter").performClick()
        ui.onNodeWithText("Wortschatz").assertExists()
        ui.onNodeWithText("Statistik").performClick()
        ui.onNode(hasText("$weekly XP") and hasAnySibling(hasText("LETZTE 7 TAGE"))).assertExists()
        ui.onNodeWithText("Profil").performClick()
        tap("Einstellungen")
        tap("Dunkel")
        ui.waitUntil(10000) { ui.waitForIdle(); vm.state.value?.settings?.appearance == Appearance.DARK }
        render("settings")
    }

    @Test fun persistedResultsAreIdempotentAndSmallRoundsCountOnce() {
        val context = ui.activity.applicationContext
        val now = Instant.parse("2026-02-01T10:00:00Z")
        fun database() = Room.databaseBuilder(context, LumaDatabase::class.java, "rounds.db").build()
        runBlocking {
            val first = database()
            val repo = Repository(first, Clock.fixed(now, ZoneOffset.UTC))
            val pack = repo.initialize()
            repo.settings { it.copy(goal = 60, onboarded = true) }
            val word = pack.words.first()
            val q = Exercise(Kind.WORD, word, word.source, word.target)
            val s = Session(word.lessonId, false, listOf(q))
            val results = q.evaluate(word.target)
            repo.answer(s, results)
            assertTrue(repo.observe().first().history.isEmpty())
            val done = s.graded(results)
            repo.finish(done)
            repo.finish(done)
            first.close()

            val second = database()
            val after = Repository(second, Clock.fixed(now.plusSeconds(86400), ZoneOffset.UTC))
            after.initialize()
            after.finish(done.copy(id = "training", training = true))
            val saved = after.observe().first()
            assertEquals(2, saved.history.size)
            assertEquals(2, saved.streak.count)
            assertEquals(60, saved.settings.goal)
            assertEquals(1, saved.progress.getValue(word.id).stage)
            assertEquals(setOf("start", "perfect", "first/de-en"), saved.badges)
            second.close()
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w390dp-h844dp-mdpi")
    fun voiceDialogueReactsToTypedRepliesAndAwardsOnlyOnCompletion() {
        val vm = ui.runOnIdle { ViewModelProvider(ui.activity)[LearningViewModel::class.java] }
        awaitStartup(vm)
        val initial = checkNotNull(vm.state.value)
        if (vm.state.value?.page == Page.WELCOME) tap("Englisch starten")
        ui.waitUntil(10000) { ui.waitForIdle(); vm.state.value?.page == Page.HOME }
        ui.onNodeWithText("Dialoge").performClick()
        render("dialogues")
        tap("Im Café bestellen")
        ui.onNodeWithText("Sprechen").assertExists()
        tap("Übersetzen")
        ui.onNodeWithText("Guten Morgen! Was darf es sein?").assertExists()
        tap("Beispiele anzeigen")
        ui.onNodeWithText("I would like a coffee, please.").assertExists()
        render("cafe")
        tap("Eigene Antwort tippen")
        fun answer(text: String, retry: Boolean = false) {
            ui.onNode(hasSetTextAction()).performTextReplacement(text)
            tap(if (retry) "Erneut versuchen" else "Antwort senden")
            ui.waitUntil(10000) { ui.waitForIdle(); vm.state.value?.busy == false }
            ui.waitForIdle()
        }
        answer("I wants tea")
        ui.onNodeWithText("ohne -s", substring = true).assertExists()
        assertEquals(1,vm.state.value!!.conversation!!.exchanges.size)
        ui.onNodeWithText("green tea", substring = true).assertExists()
        answer("Green")
        answer("For here")
        assertEquals(initial.xp, vm.state.value!!.xp)
        answer("Cash")
        ui.waitUntil(10000) { ui.waitForIdle(); vm.state.value?.xp == initial.xp + 30 }
        ui.onNodeWithText("Dialog geschafft!").assertExists()
        assertEquals(initial.data.streak.complete(initial.today), vm.state.value!!.data.streak)
        tap("Alle Dialoge")
        assertNull(vm.state.value!!.conversation)
        ui.onNodeWithText("1 von 18 Rollenspielen geschafft", ignoreCase = true).assertExists()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w390dp-h844dp-mdpi")
    fun openLibraryAndReviewRuleInsideDialogue() {
        val vm = ui.runOnIdle { ViewModelProvider(ui.activity)[LearningViewModel::class.java] }
        awaitStartup(vm)
        if (vm.state.value?.page == Page.WELCOME) tap("Englisch starten")
        ui.waitUntil(10000) { ui.waitForIdle(); vm.state.value?.page == Page.HOME }
        tap("Grammatik")
        render("grammar")
        tap("Simple Present")
        render("present")
        ui.onNodeWithText("He, she, it – das s muss mit!").assertExists()
        ui.runOnIdle { vm.startDialogue(de.luma.data.dialogues.first()) }
        ui.waitForIdle()
        tap("Eigene Antwort tippen")
        ui.onNode(hasSetTextAction()).performTextReplacement("She work in a restaurant.")
        tap("Antwort senden")
        ui.waitUntil(10000) { ui.waitForIdle(); vm.state.value?.let { !it.busy && it.issue != null } == true }
        ui.waitForIdle()
        ui.onNodeWithText("Vorschlag · She works in a restaurant.").assertExists()
        render("correction")
        tap("Zur Regel · Simple Present")
        ui.onNodeWithText("Zurück zur Aufgabe").performClick()
        ui.waitForIdle()
        tap("Wiederholungsaufgabe")
        ui.onNodeWithText("___", substring = true).assertExists()
        assertTrue(vm.state.value!!.conversation!!.exchanges.isEmpty())
    }
}
