package de.luma

import android.os.Looper
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import de.luma.data.*
import de.luma.domain.*
import de.luma.ui.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AnswerSoundTest {
    @Test fun eachGradedAnswerEmitsOneCueIncludingClearIntentAndSpeech() {
        val app = RuntimeEnvironment.getApplication()
        val db = Room.inMemoryDatabaseBuilder(app, LumaDatabase::class.java).build()
        val store = ViewModelStore()
        val vm = ViewModelProvider(store, viewModelFactory { initializer { LearningViewModel(app, db) } })[LearningViewModel::class.java]
        val events = mutableListOf<Feedback>()
        val observer = CoroutineScope(Dispatchers.Main.immediate).launch {
            vm.feedback.collect { if (it.cues.first() in listOf(Cue.RIGHT, Cue.WRONG)) events.add(it) }
        }
        fun await(predicate: (LearningState) -> Boolean) {
            val end = System.nanoTime() + 15_000_000_000L
            while (System.nanoTime() < end) {
                shadowOf(Looper.getMainLooper()).idle()
                if (vm.state.value?.let { !it.busy && predicate(it) } == true) return
                Thread.sleep(5)
            }
            fail("Timed out, page=${vm.state.value?.page}, error=${vm.state.value?.error}")
        }
        try {
            await { true }
            val pool = vm.state.value!!.catalog.wordsFor("de-en-drinks")
            val covered = mutableSetOf<Kind>()
            for (speak in listOf(false, true)) for (right in listOf(false,true)) {
                vm.start(pool,false,true,speak)
                await { it.session != null }
                val attempts = if (speak) 1 else vm.state.value!!.session!!.total
                repeat(attempts) { i ->
                    val q = vm.state.value!!.session!!.question
                    covered += q.kind
                    val count = events.size
                    val answer = if (right) q.solution else if (q.kind == Kind.SENTENCE) "She work in a restaurant." else "wrong"
                    val pairs = if (right) q.pairs.associate { it.id to it.target } else emptyMap()
                    repeat(2) { vm.submit(answer,pairs) }
                    await { it.session?.verdict == right }
                    assertEquals(count + 1, events.size)
                    assertEquals(if (right) Cue.RIGHT else Cue.WRONG, events.last().cues.single())
                    if (i < attempts - 1) {
                        vm.next()
                        await { it.session?.index == i + 1 }
                    }
                }
                vm.endRound()
                await { it.session == null && it.data.saved == null }
            }
            assertEquals(Kind.entries.toSet(), covered)
            val count = events.size
            vm.startDialogue(dialogues.first())
            vm.respond("coffee or tea")
            await { it.uncertain }
            assertEquals(count, events.size)
            vm.respond("I wants tea")
            await { it.conversation?.exchanges?.size == 1 }
            assertNotNull(vm.state.value!!.issue)
            vm.respond("green or black")
            await { it.uncertain }
            vm.respond("Green please")
            await { it.conversation?.exchanges?.size == 2 }
            assertEquals(listOf(Cue.RIGHT, Cue.RIGHT), events.drop(count).flatMap { it.cues })
            assertEquals(events.size, events.distinctBy { it.id }.size)
        } finally {
            observer.cancel()
            store.clear()
        }
    }
}
