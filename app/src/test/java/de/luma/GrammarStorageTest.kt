package de.luma

import androidx.room.Room
import de.luma.data.*
import de.luma.domain.*
import de.luma.grammar.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GrammarStorageTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private fun open(name: String) = Room.databaseBuilder(context, LumaDatabase::class.java, name)
        .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5).build()

    @Test fun v2PreservesSettingsAndSeparatePausedSessions() = runBlocking {
        val tables = JSONObject(File("schemas/de.luma.data.LumaDatabase/2.json").readText())
            .getJSONObject("database").getJSONArray("entities")
        context.openOrCreateDatabase("old-focus.db", 0, null).use { sql ->
            repeat(tables.length()) {
                val row = tables.getJSONObject(it)
                sql.execSQL(row.getString("createSql").replace("\${TABLE_NAME}", row.getString("tableName")))
            }
            sql.execSQL("INSERT INTO UserSettings VALUES(1,'de-en',60,'DARK',1,1,'UTC',0)")
            sql.execSQL("INSERT INTO FocusSettings VALUES(1,1,25,0,71,0,0,0,1,1,1,1,0,0,3,0,1080,127,1,1260,480)")
            sql.execSQL("INSERT INTO SavedRound VALUES(1,'saved','intact')")
            sql.execSQL("INSERT INTO LearningHistory VALUES('abc','de-en-drinks',1,20000,'UTC',7,7,45,0)")
            sql.version = 2
        }
        val db = open("old-focus.db")
        val repo = Repository(db)
        repo.initialize()
        val before = repo.observe().first()
        assertFalse(before.options.sounds)
        assertEquals(71, before.options.volume)
        assertEquals(45, before.history.single().xp)
        val g = GrammarProgressRepository(db)
        val note = GrammarNote("present","Merke das s.",true,true)
        g.note(GrammarNote("present"))
        g.note(note)
        g.automatic(true)
        repeat(2) { g.practice("present",false); g.practice("article",false) }
        val exam = GrammarExamEngine.create(5,false,"present",false,emptyMap(),1)
        g.start(exam)
        val paused = exam.copy(draft = "My draft")
        g.advance(exam,paused)
        db.close()
        val second = open("old-focus.db")
        try {
            val store = GrammarProgressRepository(second)
            val state = store.read()
            assertEquals(2, state.notes.size)
            assertEquals(note, state.notes["present"])
            assertTrue(state.autoSave)
            assertEquals(paused, state.active)
            assertEquals(before, Repository(second).observe().first())
            var current = paused
            for (i in 0..4) {
                val next = GrammarExamEngine.answer(current,current.current.solution,Assessment(true))
                repeat(2) { store.advance(current,next) }
                current = next
            }
            val result = store.read()
            assertNull(result.active)
            assertEquals(current,result.last)
            assertEquals(7,result.progress["present"]!!.attempts)
            assertEquals(70, second.dao().xp())
            assertEquals("intact",second.dao().checkpoint()!!.payload)
        } finally { second.close() }
    }

    @Test fun freshDefaultsAndPausedTraining() = runBlocking {
        val db = open("fresh-grammar.db")
        try {
            val repo = Repository(db)
            repo.initialize()
            assertTrue(db.dao().options()!!.sounds)
            repo.options { it.copy(sounds = false, volume = 0) }
            val store = GrammarProgressRepository(db)
            var round = GrammarExamEngine.create(3,true,"present",false,emptyMap(),1)
            store.start(round)
            for (i in 0..2) {
                val showing = GrammarExamEngine.answer(round, "text", Assessment(if (i == 1) null else false))
                store.advance(round, showing)
                assertEquals(showing, store.read().active)
                round = showing.copy(showing = false)
                store.advance(showing, round)
            }
            assertTrue(store.read().notes.isEmpty())
            assertEquals(1, store.read().last!!.result.skipped)
            assertEquals(2, store.read().progress["present"]!!.attempts)
        } finally { db.close() }
        val reopened = open("fresh-grammar.db")
        try {
            assertFalse(reopened.dao().options()!!.sounds)
            assertEquals(0, reopened.dao().options()!!.volume)
        } finally { reopened.close() }
    }
}
