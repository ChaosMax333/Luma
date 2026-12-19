package de.luma

import androidx.room.Room
import de.luma.course.*
import de.luma.data.*
import de.luma.domain.*
import de.luma.grammar.*
import de.luma.quest.*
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
class FrenchStorageTest {
    @Test fun switchReopenAndRestoreBothLanguages() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        fun open() = Room.databaseBuilder(context,LumaDatabase::class.java,"international.db").build()
        val db = open()
        val repo = Repository(db)
        val english = repo.initialize()
        val quests = QuestStore(db)
        val en = CourseRepository(db)
        val state = en.open()
        val old = CourseEngine(state,1).build(RunMode.MICRO,en.fields(listOf("letters")))
        en.start(old)
        val englishGrammar = GrammarProgressRepository(db)
        englishGrammar.note(GrammarNote("be","Hello"))
        val exam = GrammarExamEngine.create(3,false,"be",false,emptyMap(),1)
        englishGrammar.start(exam)
        fun round(c: Catalog) = Session(c.lessons.first().id,false,ExerciseEngine(c).generate(c.words,emptyMap(),1,true))
        val session = round(english)
        repo.checkpoint(session)
        repo.answer(session,session.question.evaluate(session.question.solution))
        val goals = quests.prepare().goals
        val before = repo.observe().first()
        repo.settings { it.copy(courseId = "de-fr") }
        assertNull(repo.observe().first().saved)
        assertTrue(repo.observe().first().progress.isEmpty())
        val missions = quests.prepare().goals
        assertEquals(4,missions.size)
        assertTrue(missions.all { it.id.startsWith("de-fr/") })
        val fr = CourseRepository(db,courseId = "de-fr")
        val guide = fr.open()
        assertNull(guide.active)
        assertTrue(fr.search("bread").isEmpty())
        assertEquals("Bahnhof",fr.search("gare").single().second.translation)
        val grammar = GrammarProgressRepository(db,courseId = "de-fr")
        assertTrue(grammar.read().notes.isEmpty())
        grammar.note(GrammarNote("fr-etre","Bonjour"))
        grammar.start(GrammarExamEngine.create(3,true,"fr-etre",false,emptyMap(),1,courseId = "de-fr"))
        val french = round(Packs["de-fr"].trainer())
        repo.checkpoint(french)
        val fields = fr.fields(guide.guide.fields.map { it.id })
        for (mode in listOf(RunMode.CHAPTER,RunMode.PLACEMENT)) {
            val chapter = fields.first().chapter
            val selected = if (mode == RunMode.CHAPTER) fields.filter { it.chapter == chapter } else fields
            var run = CourseEngine(guide,1).build(mode,selected,audio = false)
            fr.start(run)
            while (!run.done) {
                val step = run.answer(run.current.question.key)
                assertNotNull(fr.advance(run,step))
                run = step
            }
        }
        assertTrue(repo.observe().first().badges.any { it.startsWith("stamp/de-fr/") })
        assertEquals(2,fr.open().reports.size)
        assertEquals(30,db.dao().xp())
        db.close()
        val db2 = open()
        try {
            val reopened = Repository(db2)
            reopened.initialize()
            assertEquals(french,reopened.observe().first().saved!!.restore(Packs["de-fr"].trainer()))
            assertEquals("fr-etre",GrammarProgressRepository(db2,courseId = "de-fr").read().active!!.current.ruleId)
            reopened.settings { it.copy(courseId = ORIGINAL) }
            val after = reopened.observe().first()
            assertEquals(before.saved,after.saved)
            assertEquals(before.progress,after.progress)
            assertEquals(exam,GrammarProgressRepository(db2).read().active)
            assertEquals(goals.map { it.id to it.progress }.sortedBy { it.first },
                QuestStore(db2).prepare().goals.map { it.id to it.progress }.sortedBy { it.first })
            val back = CourseRepository(db2)
            assertEquals(old,back.open().active)
            assertTrue(back.open().reports.isEmpty() && back.open().profile.isEmpty())
            assertEquals("Brot",back.search("bread").single().second.translation)
            assertTrue(back.search("gare").isEmpty())
            assertEquals(30,db2.dao().xp())
        } finally { db2.close() }
    }
}
