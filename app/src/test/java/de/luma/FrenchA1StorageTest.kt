package de.luma

import androidx.room.Room
import de.luma.course.*
import de.luma.data.*
import de.luma.domain.*
import de.luma.grammar.*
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
class FrenchA1StorageTest {
    @Test fun independentAdaptiveStateRoundAndAcademy() = runBlocking {
        val ctx = RuntimeEnvironment.getApplication()
        fun open() = Room.databaseBuilder(ctx,LumaDatabase::class.java,"a1-fr.db").build()
        val db = open()
        val repo = Repository(db)
        val catalog = repo.initialize()
        repo.difficulty(Pace.STRONG)
        val en = EnglishA1.topics.first()
        val enWords = EnglishA1.load(en)
        val enRound = Session(en.lesson,false,A1Generator(en,enWords).generate(4,emptyMap(),Evidence(),1,true,18))
        repo.checkpoint(enRound)
        repo.settings { it.copy(courseId = "de-fr") }
        assertEquals(Pace.AUTO,repo.observe().first().adaptive.pace)
        repo.difficulty(Pace.BASIC)
        val t = FrenchA1.topics.first()
        val rows = FrenchA1.load(t)
        val gen = A1Generator(t,rows)
        val q = gen.make(ActivityType.WORD,rows.first(),2,0)
        val frRound = Session(t.lesson,false,listOf(q,gen.make(ActivityType.ORDER,rows[2],2,1)))
        repo.checkpoint(frRound)
        val result = q.evaluate(q.solution)
        repo.answer(frRound,result)
        val academy = CourseRepository(db,courseId="de-fr")
        val state = academy.open()
        assertTrue(state.profile.any { it.fieldId == t.story && it.attempts == 1 })
        val exam = CourseRun(RunMode.A1_REVIEW,FrenchA1.topics.take(12).mapIndexed { i,topic ->
            topic.testCard(i%2==1)
        },state.guide.plans.points)
        academy.start(exam)
        GrammarProgressRepository(db,courseId="de-fr").note(GrammarNote("fr-possessif","ma sœur"))
        db.close()
        val reopened = open()
        try {
            val r = Repository(reopened)
            r.initialize()
            val snap = r.observe().first()
            assertEquals(frRound.graded(result),snap.saved!!.restore(Packs["de-fr"].trainer()))
            assertEquals(Pace.BASIC,snap.adaptive.pace)
            assertEquals(1,snap.adaptive.topics.getValue(t.id).recent.length)
            assertEquals(1,snap.progress.getValue(q.word.id).attempts)
            val course = CourseRepository(reopened,courseId="de-fr")
            var run = course.open().active!!
            assertEquals(exam,run)
            while (!run.done) {
                val next = run.answer(run.current.question.key)
                assertNotNull(course.advance(run,next))
                run = next
            }
            assertEquals(100,run.percent)
            assertTrue(GrammarProgressRepository(reopened,courseId="de-fr").read().notes.containsKey("fr-possessif"))
            r.settings { it.copy(courseId = ORIGINAL) }
            val english = r.observe().first()
            assertEquals(enRound,english.saved!!.restore(catalog))
            assertEquals(Pace.STRONG,english.adaptive.pace)
            assertTrue(english.adaptive.topics.isEmpty() && english.progress.isEmpty())
            assertTrue(CourseRepository(reopened).open().profile.isEmpty())
        } finally { reopened.close() }
    }

    @Test fun upgradeAndKeepFieldResults() = runBlocking {
        val ctx = RuntimeEnvironment.getApplication()
        fun open() = Room.databaseBuilder(ctx,LumaDatabase::class.java,"field-upgrade.db").build()
        val db = open()
        val repo = Repository(db)
        repo.initialize()
        repo.settings { it.copy(courseId = "de-fr") }
        val academy = CourseRepository(db,courseId = "de-fr")
        val old = ContentValidator.parse(Packs.resource("de-fr-v1"))
        val guide = academy.install(old)
        val oldRound = CourseEngine(academy.state(guide),1).build(RunMode.MICRO,old.fields.take(1),audio=false)
        academy.start(oldRound)
        val progress = UserProgress("de-fr-a1-fr-repas/le café",4,1,2,3)
        db.dao().save(progress)
        val current = academy.open()
        assertEquals(27,current.guide.fields.size)
        assertEquals(oldRound,current.active)
        assertEquals(progress,db.dao().progress(progress.wordId))
        academy.discard()
        val fields = academy.fields(current.guide.fields.map { it.id })
        assertEquals(27,fields.size)
        val field = fields.single { it.id=="fr-numerique" }
        val plan = field.path!!
        val deck = plan.practice(2,5,kotlin.random.Random(1),emptyMap(),1,Adaptation(),null,false,TaskHistory())
        var session = Session(plan.bank().lesson,false,deck,fieldStep=2)
        repo.checkpoint(session)
        session = repo.observe().first().saved!!.restore(Packs["de-fr"].trainer())
        assertEquals(2,session.fieldStep)
        while (true) {
            val q = session.question
            val result = q.evaluate(q.solution,q.pairs.associate { it.id to it.target })
            repo.answer(session,result)
            session = session.graded(result)
            if (session.last) break
            session = session.next()
        }
        assertFalse(academy.open().fieldRecords.containsKey(field.id))
        repo.finish(session)
        val xp = db.dao().xp()
        repo.finish(session)
        assertEquals(xp,db.dao().xp())
        assertTrue(xp>0)
        val run = CourseEngine(current,1).build(RunMode.FIELD_TEST,listOf(field),audio=false)
        academy.start(run)
        val second = run.answer(run.current.question.choices!!.first { it != run.current.question.key })
        assertNotNull(academy.advance(run,second))
        assertNull(academy.advance(run,second))
        db.close()
        val fresh = open()
        try {
            val fr = CourseRepository(fresh,courseId="de-fr")
            var test = fr.open().active!!
            assertEquals(second,test)
            while (!test.done) {
                val next = test.answer(test.current.question.key)
                assertNotNull(fr.advance(test,next))
                test = next
            }
            val result = fr.open().fieldRecords.getValue(field.id)
            assertEquals(setOf(2),result.completed)
            assertEquals(6,result.right)
            assertEquals(7,result.scored)
            assertEquals(7,result.total)
            assertTrue(CourseRepository(fresh).open().fieldRecords.isEmpty())
            assertEquals(progress,fresh.dao().progress(progress.wordId))
        } finally { fresh.close() }
    }
}
