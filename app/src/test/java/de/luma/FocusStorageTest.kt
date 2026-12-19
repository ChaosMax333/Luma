package de.luma

import androidx.room.Room
import de.luma.data.*
import de.luma.domain.*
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
import java.time.*
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FocusStorageTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private inline fun LumaDatabase.withDb(test: (LumaDatabase) -> Unit) { try { test(this) } finally { close() } }
    private fun open(name: String) = Room.databaseBuilder(context, LumaDatabase::class.java, name)
        .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5).build()

    @Test fun archivedV1MigratesWithoutLosingProgress() = runBlocking {
        val schema = JSONObject(File("schemas/de.luma.data.LumaDatabase/1.json").readText()).getJSONObject("database")
        val tables = schema.getJSONArray("entities")
        context.openOrCreateDatabase("legacy.db", 0, null).use { sql ->
            repeat(tables.length()) {
                val t = tables.getJSONObject(it)
                sql.execSQL(t.getString("createSql").replace("\${TABLE_NAME}", t.getString("tableName")))
            }
            sql.execSQL("INSERT INTO UserSettings VALUES(1,'de-en',60,'DARK',1,1,'UTC',0)")
            sql.execSQL("INSERT INTO Streak VALUES(1,20000,4,9)")
            sql.execSQL("INSERT INTO UserProgress VALUES('de-en-drinks-water',5,1,3,20001,100)")
            sql.execSQL("INSERT INTO LearningHistory VALUES('abc','de-en-drinks',1,20000,'UTC',7,7,45,0)")
            sql.execSQL("INSERT INTO Achievement VALUES('start',1)")
            sql.version = 1
        }
        open("legacy.db").withDb { db ->
            val repo = Repository(db)
            repo.initialize()
            val s = repo.observe().first()
            assertEquals(45, s.history.single().xp)
            assertEquals(60, s.settings.goal)
            assertEquals(9, s.streak.record)
            assertEquals(3, s.progress.values.single().stage)
            assertEquals(setOf("start"), s.badges)
            assertEquals(FocusSettings(), s.options)
        }
    }

    @Test fun resumeAfterCrashKeepsSeedOrderRetriesAndAwardsOnce() = runBlocking {
        val first = open("resume.db")
        val repo = Repository(first)
        val pack = repo.initialize()
        repo.options { it.copy(focus = true, interests = 3) }
        val round = Session("de-en-drinks", false, ExerciseEngine(pack, Random(42))
            .generate(pack.wordsFor("de-en-drinks"), emptyMap(), 1, false), seed = 42)
        repo.checkpoint(round)
        val wrong = round.question.evaluate("wrong")
        repo.answer(round, wrong, 3000)
        first.close()
        open("resume.db").withDb { db ->
            val after = Repository(db)
            val snapshot = after.observe().first()
            assertTrue(snapshot.options.focus)
            val restored = snapshot.saved!!.restore(after.initialize())
            assertEquals(round.graded(wrong), restored)
            after.answer(round, wrong, 3000)
            assertEquals(1, db.dao().progress().single().attempts)
            var current = restored
            while (!current.last) {
                val q = current.next()
                val a = q.question.evaluate(q.question.solution, q.question.pairs.associate { it.id to it.target })
                after.answer(q, a)
                current = q.graded(a)
            }
            after.finish(current)
            after.finish(current)
            val s = after.observe().first()
            assertEquals(90, s.history.single().xp)
            assertNull(s.saved)
            assertEquals(3000, s.days.single().millis)
        }
    }

    @Test fun immediateDeepCreditsAndReturnBonusSurviveRestart() = runBlocking {
        open("credit.db").withDb { db ->
            val start = Instant.parse("2026-03-01T10:00:00Z")
            fun at(days: Long) = Repository(db, Clock.fixed(start.plusSeconds(86400 * days), ZoneOffset.UTC))
            val pack = at(0).initialize()
            val queue = ExerciseEngine(pack).generate(pack.words, emptyMap(), 1, false, count = 1)
            val answer = queue.single().evaluate(queue.single().solution)
            val deep = Session("DEEP", true, queue, mode = Mode.DEEP)
            repeat(2) { at(0).answer(deep, answer) }
            assertEquals(5, db.dao().history().single().xp)
            val comeback = Session("RETURN", true, queue, mode = Mode.RETURN).graded(answer)
            assertEquals(10, at(3).finish(comeback).bonus)
            assertEquals(0, at(3).finish(comeback).bonus)
            assertEquals(30, db.dao().xp())
            at(3).options { it.copy(protection = true) }
            at(5).finish(comeback.copy(id = "again"))
            assertEquals(2, db.dao().streak()!!.count)
            assertEquals(1, db.dao().days().count { it.protectedDay })
        }
    }

    @Test fun lengthHistoryAndDeepBlocksSurviveRestart() = runBlocking {
        val saved = open("lesson-history.db")
        try {
            val repo = Repository(saved)
            val pack = repo.initialize()
            assertEquals(18,repo.observe().first().lessonSize)
            repo.lessonSize(31)
            val engine = ExerciseEngine(pack, Random(21))
            val block = engine.generate(pack.words,emptyMap(),1,true,count = 5)
            var round = Session("DEEP",true,block,mode = Mode.DEEP,audioEnabled = true)
            repeat(5) {
                val q = round.question
                val result = q.evaluate(q.solution,q.pairs.associate { it.id to it.target })
                repo.answer(round,result)
                round = round.graded(result)
                if (!round.last) round = round.next()
            }
            val snap = repo.observe().first()
            assertEquals(block.map { it.fingerprint }.toSet(),snap.recentTasks)
            val next = engine.generate(pack.words,snap.progress,1,true,count = 5,history = round.history(snap.recentTasks))
            repo.checkpoint(round.more(next))
        } finally { saved.close() }
        open("lesson-history.db").withDb { db ->
            val repo = Repository(db)
            val pack = repo.initialize()
            val snap = repo.observe().first()
            assertEquals(31,snap.lessonSize)
            val checkpoint = checkNotNull(snap.saved)
            val restored = checkpoint.restore(pack)
            assertEquals(5,restored.prior)
            assertTrue(restored.audioEnabled)
            assertEquals(25,snap.history.single().xp)
            assertEquals(snap.recentTasks,restored.completedKeys)
            assertTrue(restored.queue.none { it.fingerprint in restored.completedKeys })
            val old = JSONObject(checkpoint.payload)
            listOf("completed","audio","reviewOnly").forEach { old.remove(it) }
            val legacy = checkpoint.copy(payload = old.toString()).restore(pack)
            assertEquals(restored.queue,legacy.queue)
            assertTrue(legacy.completedKeys.isEmpty())
            repo.settings { it.copy(courseId = "de-fr") }
            val french = repo.observe().first()
            assertEquals(31,french.lessonSize)
            assertTrue(french.recentTasks.isEmpty())
        }
    }
}
