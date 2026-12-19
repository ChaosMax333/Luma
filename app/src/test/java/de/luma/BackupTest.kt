package de.luma

import androidx.room.Room
import androidx.room.withTransaction
import de.luma.course.*
import de.luma.data.*
import de.luma.domain.*
import de.luma.grammar.*
import de.luma.safe.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

internal class MemoryDocument : BackupProvider {
    var data = byteArrayOf()
    override fun read() = data.inputStream()
    override fun write(bytes: ByteArray) { data = bytes }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BackupTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private fun isolated(test: suspend (LumaDatabase,BackupRepository) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context,LumaDatabase::class.java).build()
        val dir = File(context.cacheDir,UUID.randomUUID().toString())
        try {
            Repository(db).initialize()
            test(db,BackupRepository(db,dir))
        } finally { db.close(); dir.deleteRecursively() }
    }

    @Test fun allPersonalRowsRoundTripWithoutCatalogOrDoubleAwards() = isolated { db,safe ->
        val repo = Repository(db)
        val catalog = repo.initialize()
        repo.options { it.copy(volume = 78) }
        repo.lessonSize(15)
        repo.difficulty(Pace.BASIC)
        for (pack in Packs.all) {
            repo.settings { it.copy(courseId = pack.id) }
            val course = CourseRepository(db,courseId = pack.id)
            val state = course.open()
            val fields = course.fields(state.guide.fields.map { it.id })
            for (mode in listOf(RunMode.PLACEMENT, RunMode.CHAPTER)) {
                val pool = if (mode == RunMode.CHAPTER) fields.filter { it.chapter == fields.first().chapter } else fields
                var exam = CourseEngine(state,1).build(mode,pool,audio = false)
                course.start(exam)
                while (!exam.done) {
                    val step = exam.answer(exam.current.question.key)
                    assertNotNull(course.advance(exam,step))
                    exam = step
                }
            }
            course.start(CourseEngine(state,1).build(RunMode.MICRO,fields.take(1)))
            val g = GrammarProgressRepository(db,courseId = pack.id)
            val rule = pack.topics.first().id
            g.note(GrammarNote(rule,"Grüße · déjà vu",true,true))
            g.automatic(true)
            g.practice(rule,false)
            g.start(GrammarExamEngine.create(3,false,rule,false,emptyMap(),1,courseId = pack.id))
            val c = if (pack.id == ORIGINAL) catalog else pack.trainer()
            val round = Session(c.lessons.first().id,false,ExerciseEngine(c).generate(c.words,emptyMap(),1,false))
            repo.checkpoint(round)
            repo.answer(round, round.question.evaluate("wrong"))
        }
        val doc = MemoryDocument()
        safe.export(doc)
        val expected = safe.capture(42)
        val data = expected.decodeToString()
        assertFalse(data.contains("DictionaryRow"))
        assertFalse(data.contains("de-fr/guide"))
        assertFalse(data.contains("field/letters"))
        assertTrue(db.dao().badges().isNotEmpty())
        assertNotNull(db.dao().streak())
        assertTrue(db.dao().xp() > 0)
        val plan = safe.prepare(doc)
        assertEquals(4,plan.preview.exams)
        assertEquals(2,plan.preview.courses.size)
        repo.settings { it.copy(goal = 101) }
        assertTrue(runCatching { safe.restore(plan) }.isFailure)
        assertEquals(101, db.dao().settings()!!.goal)
        db.withTransaction { sections.forEach { db.openHelper.writableDatabase.execSQL(it.delete) } }
        repo.initialize()
        repeat(2) {
            safe.restore(safe.prepare(doc))
            assertArrayEquals(expected,safe.capture(42))
        }
        for (pack in Packs.all) assertEquals(2,CourseRepository(db,courseId = pack.id).open().reports.size)
    }

    @Test fun invalidIncompatibleAndEditedFilesAreRejectedBeforeSafetyCopy() = isolated { _,safe ->
        val doc = MemoryDocument()
        val original = safe.capture(42)
        val raw = original.decodeToString()
        for (broken in listOf(
            Envelope.pack(original).also { it[it.lastIndex] = 0 },
            Envelope.pack(original).copyOf(100),
            Envelope.pack(raw.replace("\"format\":1","\"format\":9").toByteArray()),
            Envelope.pack(raw.replace("\"schema\":5","\"schema\":6").toByteArray()),
            Envelope.pack(raw.replace("\"de-fr\":2","\"de-fr\":9").toByteArray()),
            Envelope.pack(raw.replace("\"SYSTEM\"","\"BAD\"").toByteArray()),
            Envelope.pack(raw.replace("\"UserProgress\":[]","\"UserProgress\":[[\"w\",0,2,9,0,0]]").toByteArray())
        )) {
            doc.data = broken
            assertTrue(runCatching { safe.prepare(doc) }.isFailure)
            assertArrayEquals(original,safe.capture(42))
        }
        assertTrue(safe.entries().isEmpty())
    }

    @Test fun interruptionInsideReplaceRollsBackAndSafetyCopyIsReadable() = isolated { db,safe ->
        val doc = MemoryDocument()
        safe.export(doc)
        Repository(db).settings { it.copy(goal = 88) }
        val before = safe.capture(42)
        val plan = safe.prepare(doc)
        db.withTransaction {
            db.openHelper.writableDatabase.execSQL("CREATE TRIGGER interrupt BEFORE INSERT ON Journey BEGIN SELECT RAISE(ABORT,'interrupt'); END")
        }
        assertTrue(runCatching { safe.restore(plan) }.isFailure)
        assertArrayEquals(before,safe.capture(42))
        val copy = safe.entries().single()
        assertEquals(Reason.RESTORE,copy.reason)
        assertArrayEquals(safe.capture(copy.time),Envelope.unpack(copy.file.readBytes()))
    }

    @Test fun olderSchemaGetsOnlyMissingDefaults() = isolated { db,safe ->
        db.dao().save(UserProgress("de-en-drinks-water",3,1,1,123,100))
        val doc = MemoryDocument()
        doc.data = Envelope.pack(db.withTransaction { BackupFormat.capture(db.openHelper.writableDatabase,42,1) })
        db.dao().save(UserProgress("de-en-drinks-water",6,1,4,125,200))
        val plan = safe.prepare(doc)
        assertEquals(1,plan.preview.schema)
        safe.restore(plan)
        assertEquals(3,db.dao().progress().single().attempts)
        assertNotNull(db.quests().journey())
        assertNotNull(db.dao().options())
    }
}
