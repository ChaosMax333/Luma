package de.luma

import androidx.room.Room
import de.luma.data.*
import de.luma.domain.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ProgressProtectionTest {
    @Test fun gradedDialogueSurvivesProcessRestartWithoutTranscriptOrDuplicatePractice() = runBlocking {
        fun open() = Room.databaseBuilder(RuntimeEnvironment.getApplication(), LumaDatabase::class.java,"dialog-test.db").build()
        val scene = dialogues.first()
        val turn = Conversation(scene).respond("I would like some tea please")
        assertEquals(1, turn.exchanges.size)
        val db = open()
        val repo = Repository(db)
        repo.initialize()
        repeat(2) { repo.dialogueAnswer(turn,true,42,"present") }
        val slot = db.course().reports("dialog/*").single()
        assertFalse(slot.contains("I would like"))
        db.close()
        val restored = open()
        try {
            val state = Repository(restored).observe().first().dialogs.getValue(scene.id).resume(scene)
            assertEquals(turn.turn, state.turn)
            assertEquals(turn.firstTry, state.firstTry)
            assertEquals(turn.id, state.id)
            assertEquals(1, restored.grammar().progress().single().attempts)
            repeat(2) { GrammarProgressRepository(restored).practice("present", true,"same") }
            assertEquals(2,restored.grammar().progress().single().attempts)
        } finally { restored.close() }
    }
}
