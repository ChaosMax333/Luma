package de.luma

import androidx.room.Room
import de.luma.course.*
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
class EnglishA1StorageTest {
    @Test fun resumeAfterReopeningAndSwitchingCourse() = runBlocking {
        fun open() = Room.databaseBuilder(RuntimeEnvironment.getApplication(),LumaDatabase::class.java,"english-a1.db").build()
        val topic = EnglishA1.topics.first()
        val bank = EnglishA1.load(topic)
        val q = A1Generator(topic,bank).make(ActivityType.PICK,bank.first(),1,0)
        val round = Session(topic.lesson,false,listOf(q.copy(info = q.info!!.copy(helped = true)),q))
        val results = q.evaluate(q.solution)
        val db = open()
        try {
            val repo = Repository(db)
            repo.initialize()
            assertEquals(Pace.AUTO,repo.observe().first().adaptive.pace)
            repo.difficulty(Pace.STRONG)
            repo.checkpoint(round)
            repeat(2) { repo.answer(round,results,2000) }
            repo.settings { it.copy(courseId = "de-fr") }
            val fr = repo.observe().first()
            assertNull(fr.saved)
            assertEquals(Adaptation(),fr.adaptive)
            assertTrue(fr.progress.isEmpty())
            assertTrue(CourseRepository(db,courseId = "de-fr").open().profile.isEmpty())
        } finally { db.close() }
        val again = open()
        try {
            val repo = Repository(again)
            val catalog = repo.initialize()
            repo.settings { it.copy(courseId = ORIGINAL) }
            val saved = repo.observe().first()
            assertEquals(Pace.STRONG,saved.adaptive.pace)
            assertEquals("?",saved.adaptive.topics.getValue(topic.id).recent)
            assertEquals(1,saved.progress.getValue(q.word.id).attempts)
            assertEquals(0,saved.progress.getValue(q.word.id).stage)
            val restored = saved.saved!!.restore(catalog)
            assertEquals(round.graded(results),restored)
            val next = restored.next()
            repo.answer(next,results)
            repo.finish(next.graded(results))
            val final = repo.observe().first()
            assertNull(final.saved)
            assertTrue(final.history.any { it.xp > 0 })
            assertEquals("?+",final.adaptive.topics.getValue(topic.id).recent)
            assertEquals(topic.story,CourseRepository(again).open().profile.single().fieldId)
        } finally { again.close() }
    }
}
