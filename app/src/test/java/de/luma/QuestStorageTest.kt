package de.luma

import androidx.room.Room
import de.luma.course.*
import de.luma.data.*
import de.luma.domain.*
import de.luma.quest.*
import de.luma.quest.Target
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class QuestStorageTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private val monday = Instant.parse("2026-12-07T12:00:00Z")
    private fun at(offset: Long = 0) = Clock.fixed(monday.plusSeconds(offset*86400),ZoneOffset.UTC)
    private fun open(name: String) = Room.databaseBuilder(context,LumaDatabase::class.java,name)
        .addMigrations(MIGRATION_4_5).build()

    @Test fun v4UpgradeKeepsLevelCourseSettingsAndBadges() = runBlocking {
        val tables = JSONObject(File("schemas/de.luma.data.LumaDatabase/4.json").readText())
            .getJSONObject("database").getJSONArray("entities")
        context.openOrCreateDatabase("quest-upgrade.db",0,null).use { sql ->
            repeat(tables.length()) {
                val row = tables.getJSONObject(it)
                val table = row.getString("tableName")
                sql.execSQL(row.getString("createSql").replace("\${TABLE_NAME}",table))
                val indexes = row.optJSONArray("indices")
                if (indexes != null) repeat(indexes.length()) { i ->
                    sql.execSQL(indexes.getJSONObject(i).getString("createSql").replace("\${TABLE_NAME}",table))
                }
            }
            sql.execSQL("INSERT INTO UserSettings VALUES(1,'de-en',60,'DARK',1,1,'UTC',0)")
            sql.execSQL("INSERT INTO LearningHistory VALUES('abc','de-en-drinks',1,20000,'UTC',7,7,4825,0)")
            sql.execSQL("INSERT INTO Achievement VALUES('perfect',10)")
            sql.execSQL("INSERT INTO Competence VALUES('time/READ','time','READ',2,1,1,20000,42,'TEXT')")
            sql.execSQL("INSERT INTO CoursePart VALUES('active','unchanged')")
            sql.version = 4
        }
        val db = open("quest-upgrade.db")
        try {
            val repo = Repository(db,at())
            repo.initialize()
            val old = repo.observe().first()
            assertEquals(60,old.settings.goal)
            assertEquals(setOf("perfect"),old.badges)
            assertEquals(4825,db.dao().xp())
            assertEquals(49,db.quests().journey()!!.anchor)
            assertEquals("unchanged",db.course().part("active"))
            assertEquals(2,db.course().progress().single().attempts)
            val rewards = QuestStore(db,at())
            val j = db.quests().journey()!!
            assertTrue(runCatching { rewards.configure { it.copy(design = Rank.LEGEND.ordinal) } }.isFailure)
            rewards.configure { it.copy(design = Rank.EXPLORER.ordinal) }
            val notice = rewards.record(LearningEvent("level",j.day,1,baseXp = 0))
            assertNull(notice)
            assertEquals(1,db.quests().journey()!!.options.design)
            assertEquals(0,db.quests().journey()!!.bonus)
        } finally { db.close() }
    }

    @Test fun concurrentDuplicatesExchangeRestartAndWeekChange() = runBlocking {
        val name = "quest-restart.db"
        val first = open(name)
        val day: Long
        val initial: QuestState
        try {
            Repository(first,at()).initialize()
            val q = QuestStore(first,at())
            val state = q.observe().first()
            day = state.journey.day
            val daily = state.goals.filterNot { it.weekly }
            assertEquals(4,state.goals.size)
            assertTrue(q.exchange(daily.first().id))
            assertFalse(q.exchange(daily.last().id))
            val current = q.observe().first()
            first.quests().save(current.goals.mapIndexed { i,g ->
                if (i == 0) g.copy(target = Target.RIGHT,goal = 3) else g.copy(target = Target.GRAMMAR,goal = 5)
            })
            repeat(3) { step ->
                val event = LearningEvent("repeat/$step",day,step.toLong(),true)
                coroutineScope { List(5) { async(Dispatchers.IO) { q.record(event) } }.awaitAll() }
            }
            initial = q.observe().first()
            assertEquals(3,initial.journey.combo)
            assertEquals(3,initial.journey.solved)
            assertEquals(1,initial.journey.comboXp)
            assertEquals(8,initial.journey.questXp)
            assertEquals(1,initial.journey.wins)
            assertTrue(initial.goals.first().done)
        } finally { first.close() }
        val db = open(name)
        try {
            val q = QuestStore(db,at())
            assertEquals(initial,q.prepare())
            val tomorrow = QuestStore(db,at(1)).prepare()
            assertEquals(day+1,tomorrow.journey.day)
            assertEquals(0,tomorrow.journey.comboToday)
            assertEquals(9,tomorrow.journey.bonus)
            assertEquals(initial.goals.filter { it.weekly },tomorrow.goals.filter { it.weekly })
            assertTrue(tomorrow.goals.none { it.exchanged })
            val nextWeek = QuestStore(db,at(7)).prepare()
            assertTrue(nextWeek.goals.none { it.start == day })
            assertEquals(9,nextWeek.journey.bonus)
            assertEquals(initial,q.prepare())
        } finally { db.close() }
    }

    @Test fun examSkipsAndSettingsKeepComboAndXpSafe() = runBlocking {
        val db = open("quest-academy.db")
        try {
            val repo = Repository(db,at())
            repo.initialize()
            val q = QuestStore(db,at())
            val state = q.prepare()
            val day = state.journey.day
            repeat(3) { q.record(LearningEvent("start/$it",day,it.toLong(),true)) }
            val course = CourseRepository(db,at())
            val ger = course.open()
            val engine = CourseEngine(ger,day)
            val fields = course.fields(ger.guide.fields.map { it.id })
            for (skip in listOf(true,false)) {
                var run = engine.build(RunMode.FINAL,fields)
                course.start(run)
                while (!run.done) {
                    val card = run.current.question
                    val next = if (skip && card.skill == Skill.LISTEN) run.answer("",skip = true)
                        else run.answer(card.choices!!.first { it != card.key })
                    course.advance(run,next)
                    assertNull(course.advance(run,next))
                    run = next
                }
                assertEquals(3,q.observe().first().journey.combo)
                assertEquals(!skip,"quest-final" in repo.observe().first().badges)
            }
            val flags = q.prepare().journey.options
            q.configure { it.copy(enabled = false) }
            val previous = q.observe().first()
            assertNull(q.record(LearningEvent("off",day,5,true,lesson = true)))
            assertEquals(previous,q.observe().first())
            q.configure { flags }
            repeat(22) { q.record(LearningEvent("finish/$it",day,it.toLong(),true)) }
            assertTrue("quest-combo" in repo.observe().first().badges)
            val beforeError = q.prepare().journey
            q.record(LearningEvent("wrong",day,0,false))
            val end = q.prepare().journey
            assertEquals(25,end.best)
            assertEquals(0,end.combo)
            assertEquals(beforeError.bonus,end.bonus)
        } finally { db.close() }
    }

    @Test fun firstCorrectAfterAnErrorCountsOnce() = runBlocking {
        val db = open("quest-new.db")
        try {
            val repo = Repository(db,at())
            val word = repo.initialize().words.first()
            val quest = QuestStore(db,at())
            val template = quest.prepare().goals.first()
            db.quests().save(listOf(template.copy(target = Target.NEW,goal = 2)))
            val q = Exercise(Kind.WORD,word,word.source,word.target)
            val attempts = listOf(false,true,true)
            for ((i,ok) in attempts.withIndex()) {
                val session = Session(word.lessonId,true,listOf(q))
                repeat(2) { repo.answer(session,mapOf(word.id to ok)) }
                assertEquals(if (i == 0) 0 else 1,quest.prepare().goals.first().progress)
            }
            assertEquals(2,quest.prepare().journey.best)
        } finally { db.close() }
    }

    @Test fun rankChangeAndAwardsHaveStableEventIds() = runBlocking {
        val db = open("quest-rank.db")
        try {
            val repo = Repository(db,at())
            repo.initialize()
            repo.options { it.copy(quests = false) }
            val q = QuestStore(db,at())
            val day = q.prepare().journey.day
            val xp = JourneyLevel.threshold(10,1).toInt()
            db.dao().finish(LearningHistory("seed","grammar",0,day,"UTC",1,1,xp-1,true))
            repeat(2) { assertNull(q.record(LearningEvent("streak/$it",day,1,true))) }
            val third = LearningEvent("streak/2",day,2,true)
            val round = RoundRef("promotion",RoundKind.TRAINER)
            val notice = q.record(third,round)!!
            assertFalse(notice.text.contains("Level"))
            assertNull(CelebrationStore(db).ready())
            assertEquals(Cue.COMBO,notice.cue)
            assertNull(q.record(third))
            q.configure { it.copy(design = 1) }
            assertEquals(1,q.prepare().journey.options.design)
            repo.options { it.copy(focus = true) }
            q.record(LearningEvent("streak/3",day,3,true))
            val quiet = q.record(LearningEvent("streak/4",day,4,true))!!
            assertNull(quiet.cue)
            assertTrue(quiet.text.contains("Great Combo!"))
            val newDay = QuestStore(db,at(1)).prepare()
            assertNull(q.record(third))
            assertEquals(newDay,q.observe().first())
        } finally { db.close() }
    }
}
