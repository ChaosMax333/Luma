package de.luma

import androidx.room.Room
import de.luma.course.*
import de.luma.data.*
import de.luma.domain.*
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
class CourseStorageTest {
    @Test fun v3MigrationDraftRecoverySearchAndAtomicCredit() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val name = "curriculum.db"
        val tables = JSONObject(File("schemas/de.luma.data.LumaDatabase/3.json").readText())
            .getJSONObject("database").getJSONArray("entities")
        context.openOrCreateDatabase(name,0,null).use { sql ->
            repeat(tables.length()) {
                val row = tables.getJSONObject(it)
                sql.execSQL(row.getString("createSql").replace("\${TABLE_NAME}",row.getString("tableName")))
            }
            sql.execSQL("INSERT INTO UserSettings VALUES(1,'de-en',60,'DARK',1,1,'UTC',0)")
            sql.execSQL("INSERT INTO GrammarNote VALUES('article','Hello',1,1)")
            sql.execSQL("INSERT INTO SavedRound VALUES(1,'old','untouched')")
            sql.execSQL("INSERT INTO LearningHistory VALUES('abc','de-en-drinks',1,20000,'UTC',7,7,45,0)")
            sql.version = 3
        }
        fun open() = Room.databaseBuilder(context,LumaDatabase::class.java,name).addMigrations(MIGRATION_3_4, MIGRATION_4_5).build()
        val db = open()
        val repo = CourseRepository(db)
        Repository(db).initialize()
        val state = repo.open()
        assertTrue(state.profile.isEmpty())
        assertEquals(60,db.dao().settings()!!.goal)
        assertEquals("bread",repo.search("BRO").first { it.second.translation == "Brot" }.second.term)
        assertEquals("Brot",repo.search("bread").single().second.translation)
        val run = CourseEngine(state,1).build(RunMode.FIELD,repo.fields(listOf("letters")))
        repo.start(run)
        val graded = run.answer(run.current.question.key)
        repo.advance(run,graded)
        assertNull(repo.advance(run,graded))
        val next = graded.copy(showing = false)
        repo.advance(graded,next)
        repo.draft(next,"Sam")
        db.close()
        val again = open()
        try {
            val store = CourseRepository(again)
            var round = store.open().active!!
            assertEquals(next.copy(draft = "Sam"),round)
            while (!round.done) {
                val step = if (round.showing) round.copy(showing = false) else
                    round.answer(round.current.question.key,listOf(true,true))
                assertNotNull(store.advance(round,step))
                assertNull(store.advance(round,step))
                round = step
            }
            val saved = store.open()
            assertEquals(6,saved.covered("letters"))
            assertNull(saved.active)
            assertEquals(20,saved.last!!.xp)
            assertEquals(65,again.dao().xp())
            assertEquals(1,again.dao().streak()!!.count)
            assertEquals("Hello",GrammarProgressRepository(again).read().notes["article"]!!.text)
            assertEquals("untouched",again.dao().checkpoint()!!.payload)
            assertEquals(6,saved.profile.size)
            val bad = ContentValidator.bundled().copy(schema = 99)
            assertTrue(runCatching { store.install(bad) }.isFailure)
            assertEquals(saved,store.open())
        } finally { again.close() }
    }
}
