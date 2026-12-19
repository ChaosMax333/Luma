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

class FrenchDeviceTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun openAllFieldsAndCompleteTest() {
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
        }
        try {
            await(Page.WELCOME)
            tap("Englisch starten")
            await(Page.HOME)
            ui.onNodeWithContentDescription("Sprachkurs wählen").performScrollTo().performClick()
            await(Page.LANGUAGE)
            tap("Deutsch   →   Französisch")
            await(Page.HOME) { it.language == "Französisch" }
            tap("Französischkurs · A1 bis C1")
            await(Page.COURSE)
            val fields = vm.state.value!!.ger!!.guide.fields
            assertEquals(27,fields.size)
            for (field in fields) {
                ui.runOnIdle { vm.openField(field.id) }
                await(Page.FIELD) { it.field?.id == field.id }
                ui.onNodeWithText("Lernfeldprüfung").assertExists()
                ui.onNodeWithText("Alle 40 Ausdrücke und Hörbeispiele").assertExists()
            }
            ui.runOnIdle { vm.openField("fr-couleurs") }
            await(Page.FIELD) { it.field?.id == "fr-couleurs" }
            tap("1 · Grundfarben")
            await(Page.PRACTICE)
            val round = vm.state.value!!.session!!
            assertEquals(1,round.fieldStep)
            assertEquals(18,round.total)
            for ((i,q) in round.queue.withIndex()) {
                ui.runOnIdle { vm.submit(q.solution,q.pairs.associate { it.id to it.target }) }
                await(Page.PRACTICE) { it.session?.verdict == true }
                ui.runOnIdle { vm.next() }
                if (i < round.queue.lastIndex) await(Page.PRACTICE) { it.session?.index == i+1 }
            }
            await(Page.RESULT)
            ui.runOnIdle { vm.back() }
            await(Page.FIELD)
            ui.onNodeWithText("✓ 1 · Grundfarben").assertExists()
            tap("Lernfeldprüfung")
            await(Page.COURSE_RUN)
            val test = vm.state.value!!.ger!!.active!!
            for ((index,card) in test.cards.withIndex()) {
                val current = vm.state.value!!.ger!!.active!!
                ui.runOnIdle { vm.submitCourse(current,card.question.key) }
                if (index < test.cards.lastIndex) await(Page.COURSE_RUN) { it.ger?.active?.index == index+1 }
            }
            await(Page.COURSE_REPORT)
            assertEquals(100,vm.state.value!!.ger!!.last!!.percent)
            ui.runOnIdle { vm.back() }
            await(Page.FIELD)
            val record = vm.state.value!!.ger!!.fieldRecords.getValue("fr-couleurs")
            assertEquals(test.cards.size,record.right)
            assertEquals(setOf(1),record.completed)
        } finally { ui.runOnIdle { store.clear() } }
    }

    @Test fun frenchAdaptiveLessonWithoutRecording() {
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
        }
        try {
            await(Page.WELCOME)
            tap("Englisch starten")
            await(Page.HOME)
            ui.onNodeWithContentDescription("Sprachkurs wählen").performScrollTo().performClick()
            await(Page.LANGUAGE)
            tap("Deutsch   →   Französisch")
            await(Page.HOME) { it.language == "Französisch" }
            tap("A1-Training · 30 Themen")
            await(Page.A1)
            ui.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(hasText("Thema öffnen"))
            tap("Thema öffnen")
            await(Page.A1) { it.bank.size == 40 }
            tap("Training starten")
            await(Page.PRACTICE)
            val lesson = vm.state.value!!.session!!
            assertEquals(18,lesson.total)
            assertTrue(lesson.lessonId.startsWith("de-fr-a1-"))
            for ((i,q) in lesson.queue.withIndex()) {
                assertTrue(de.luma.grammar.FrenchQuality.accepts(q))
                ui.runOnIdle { vm.submit(q.solution,q.pairs.associate { it.id to it.target }) }
                await(Page.PRACTICE) { it.session?.verdict == true }
                ui.runOnIdle { vm.next() }
                if (i < lesson.queue.lastIndex) await(Page.PRACTICE) { it.session?.index == i+1 }
            }
            await(Page.RESULT) { it.data.adaptive.topics.isNotEmpty() }
            ui.runOnIdle { vm.back() }
            await(Page.A1) { it.bank.size == 40 }
            assertTrue(vm.state.value!!.data.progress.keys.all { it.startsWith("de-fr-a1-") })
            ui.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(hasText("Nachsprechen üben"))
            tap("Nachsprechen üben")
            await(Page.PRACTICE) { it.session?.speaking == true }
            tap("Schriftlich weiterüben")
            await(Page.PRACTICE) { it.session?.speaking == false }
            assertTrue(vm.state.value!!.session!!.queue.all { it.info?.skill == de.luma.course.Skill.WRITE })
        } finally { ui.runOnIdle { store.clear() } }
    }

    @Test fun queryOnDeviceSupportWithoutRecording() {
        if (android.os.Build.VERSION.SDK_INT < 33) return
        val context = ui.activity.application
        val supported = kotlinx.coroutines.runBlocking {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                if (!android.speech.SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) false
                else {
                    val r = android.speech.SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                    try { de.luma.audio.DeviceRecognition.installed(context,r,"fr-FR") }
                    finally { r.destroy() }
                }
            }
        }
        android.util.Log.i("Luma","French on-device language reported installed = "+supported)
    }

    @Test fun switchCourseResumeAndOrderInFrench() {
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
            fun select(name: String) {
                ui.onNodeWithContentDescription("Sprachkurs wählen").performScrollTo().performClick()
                await(Page.LANGUAGE)
                tap("Deutsch   →   $name")
                await(Page.HOME) { it.language == name }
            }
            select("Französisch")
            tap("Französischkurs · A1 bis C1")
            await(Page.COURSE)
            tap("Lernfeld öffnen")
            await(Page.FIELD)
            tap("Mikrolektion · 3 Aufgaben")
            await(Page.COURSE_RUN)
            val id = vm.state.value!!.ger!!.active!!.id
            tap("Pause")
            await(Page.COURSE)
            ui.runOnIdle { vm.back() }
            await(Page.HOME)
            select("Englisch")
            tap("Englischkurs · A1 bis C1")
            await(Page.COURSE)
            assertNull(vm.state.value!!.ger!!.active)
            ui.runOnIdle { vm.back() }
            await(Page.HOME)
            select("Französisch")
            tap("Französischkurs · A1 bis C1")
            await(Page.COURSE)
            tap("Kurs fortsetzen")
            await(Page.COURSE_RUN)
            assertEquals(id,vm.state.value!!.ger!!.active!!.id)
            tap("Pause")
            await(Page.COURSE)
            ui.runOnIdle { vm.back() }
            await(Page.HOME)
            ui.onNodeWithText("Dialoge").performClick()
            await(Page.DIALOGUES)
            tap("Mittagessen bestellen")
            await(Page.CONVERSATION)
            tap("Eigene Antwort tippen")
            fun send(text: String, retry: Boolean = false) {
                val before = requireNotNull(vm.state.value?.conversation)
                val entry = ui.onNode(hasSetTextAction())
                entry.performTextReplacement(text)
                entry.assertTextContains(text)
                val submit = ui.onNodeWithText(if (retry) "Erneut versuchen" else "Antwort senden")
                submit.performScrollTo().assertIsEnabled()
                    .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
                // Page.CONVERSATION is already visible before submission. Wait for a new turn or feedback.
                await(Page.CONVERSATION) { it.conversation !== before || it.error != null }
                assertNull(vm.state.value!!.error)
            }
            send("Je ne veux pas de soupe")
            val declined = requireNotNull(vm.state.value!!.conversation)
            assertTrue("Negated order was rated",declined.unrated)
            assertTrue("Unexpected order after negation",declined.exchanges.isEmpty())
            assertTrue(declined.retry)
            send("Je voudrais un potage, merci",true)
            assertEquals(0,vm.state.value!!.conversation!!.exchanges.first().choice)
            send("Non merci")
            send("Un verre d’eau")
            ui.onNodeWithText("Dialog geschafft!").assertExists()
        } finally { ui.runOnIdle { store.clear() } }
    }

    @Test fun frenchVoiceOrOfflineFallback() {
        val fx = ui.runOnIdle { Effects(ui.activity.window.decorView) }
        val speech = ui.runOnIdle { Speech(ui.activity,"fr",fx) }
        try {
            val deadline = android.os.SystemClock.elapsedRealtime() + 7000
            ui.waitUntil(10000) { speech.ready || android.os.SystemClock.elapsedRealtime() > deadline }
            if (speech.ready) {
                ui.runOnIdle { speech.speak("Bonjour ! Je voudrais de la soupe, s’il vous plaît.") }
                ui.waitUntil(15000) { speech.completed > 0 || !speech.ready }
                assertTrue(speech.completed > 0)
                android.util.Log.i("Luma","TTS fr-FR offline onDone")
            } else {
                android.util.Log.i("Luma","TTS fr-FR unavailable")
                assertFalse(speech.ready)
            }
        } finally { ui.runOnIdle { speech.close(); fx.release() } }
    }
}
