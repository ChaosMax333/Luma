package de.luma

import androidx.room.Room
import de.luma.data.*
import de.luma.domain.*
import de.luma.quest.*
import de.luma.quest.Target
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CelebrationTest {
    private fun open(name: String) = Room.databaseBuilder(RuntimeEnvironment.getApplication(),
        LumaDatabase::class.java,name).build()

    @Test fun deepSessionMultipleLevelsRecoveryAndConcurrentConsumption() = runBlocking {
        val db = open("promote.db")
        val threshold = JourneyLevel.threshold(10,1).toInt()
        val key = "deep-focus"
        try {
            val repo = Repository(db)
            val word = repo.initialize().words.first()
            repo.options { it.copy(quests = false) }
            val day = QuestStore(db).prepare().journey.day
            db.dao().finish(LearningHistory("seed","grammar",0,day,"UTC",1,1,threshold-4,true))
            val ledger = CelebrationStore(db)
            val q = Exercise(Kind.CHOICE,word,word.source,word.target)
            var round = Session("deep",true,List(65) { q },id = key,mode = Mode.DEEP)
            repeat(65) { index ->
                val results = q.evaluate(q.solution)
                repeat(2) { repo.answer(round,results) }
                assertNull(ledger.ready())
                assertEquals(threshold-4+(index+1)*5,db.dao().xp())
                val checked = round.graded(results)
                round = if (checked.last) checked else checked.next()
            }
            ledger.configure { it.copy(fewerParticles = true) }
        } finally { db.close() }

        val resumed = open("promote.db")
        try {
            val repo = Repository(resumed)
            val catalog = repo.initialize()
            val round = repo.observe().first().saved!!.restore(catalog)
            val ledger = CelebrationStore(resumed)
            assertTrue(ledger.options().fewerParticles)
            assertNull(ledger.ready())
            assertEquals(65,round.answered)
            ledger.finishDeep(round.id,Score(round.correct,round.answered))
        } finally { resumed.close() }

        val restarted = open("promote.db")
        try {
            val ledger = CelebrationStore(restarted)
            val summary = checkNotNull(ledger.ready())
            assertEquals(9,summary.firstLevel)
            assertEquals(12,summary.lastLevel)
            assertEquals(listOf(Rank.EXPLORER),summary.promotions)
            assertEquals(325,summary.base)
            assertEquals(15,summary.combo)
            assertEquals(65,summary.best)
            assertEquals(65,summary.score?.right)
            assertNull(ledger.take("another"))
            val results = coroutineScope { List(4) { async(Dispatchers.IO) { ledger.take(key) } }.awaitAll() }
            assertEquals(listOf(summary),results.filterNotNull())
            ledger.finishDeep(key,Score(65,65))
            assertNull(ledger.ready())
            assertEquals(threshold-4+325,restarted.dao().xp())
        } finally { restarted.close() }
        val again = open("promote.db")
        try { assertNull(CelebrationStore(again).take(key)) } finally { again.close() }
    }

    @Test fun onlyActualQuestBadgeAndOneLevelAreReported() = runBlocking {
        val db = open("one.db")
        try {
            val repo = Repository(db)
            val word = repo.initialize().words.first()
            val day = QuestStore(db).prepare().journey.day
            db.dao().finish(LearningHistory("seed","grammar",0,day,"UTC",1,1,99,true))
            val goals = QuestStore(db).prepare().goals
            db.quests().save(goals.mapIndexed { i,g -> g.copy(target = Target.RIGHT,goal = if (i == 0) 1 else 100) })
            val q = Exercise(Kind.CHOICE,word,word.source,word.target)
            val session = Session(word.lessonId,false,listOf(q))
            val correct = q.evaluate(q.solution)
            val ledger = CelebrationStore(db)
            val notice = repo.answer(session,correct).notice
            assertNotEquals(Cue.LEVEL,notice?.cue)
            assertNull(ledger.ready())
            val checked = session.graded(correct)
            repeat(2) { repo.finish(checked) }
            val result = checkNotNull(ledger.take(session.id))
            assertEquals(1,result.firstLevel)
            assertEquals(2,result.lastLevel)
            assertTrue(result.promotions.isEmpty())
            assertEquals(1,result.missions.size)
            assertEquals(goals.first().reward,result.quest)
            assertEquals(checked.xp,result.base)
            assertTrue(result.badges.contains("xp100"))
            assertEquals(1,result.streak)
            repo.finish(checked)
            assertNull(ledger.ready())
            assertEquals(99+checked.xp,db.dao().xp())
        } finally { db.close() }
    }

    @Test fun preferencesRankThresholdsAndAccessibility() {
        for (rank in Rank.entries) {
            val end = maxOf(2,rank.from)
            val r = RoundReport(RoundRef("r",RoundKind.COURSE),1,JourneyLevel.threshold(end,1).toInt(),
                base = 5,firstLevel = end-1,lastLevel = end,score = Score(1,1))
            val p = CelebrationOptions()
            val f = FocusSettings()
            fun show(opt: CelebrationOptions = p,options: FocusSettings = f,system: Boolean = true) =
                r.display(opt,options,QuestOptions(),system,false)
            assertNull(show(system = false))
            assertNull(show(options = f.copy(animate = false)))
            assertNull(show(p.copy(ranks = false,levels = false)))
            assertNull(show(p.copy(sounds = false))!!.cue)
            assertNull(show(options = f.copy(volume = 0))!!.cue)
            assertTrue(show(options = f.copy(focus = true))!!.quiet)
            assertTrue(show(p.copy(fewerParticles = true))!!.reduced)
            assertNull(r.copy(score = null).display(p,f,QuestOptions(),true,false))
            assertEquals(rank != Rank.NOVICE,show()!!.rank)
            assertEquals(Cue.LEVEL,show(p.copy(ranks = false))!!.cue)
            if (rank != Rank.NOVICE) {
                val rankOnly = show(p.copy(levels = false))!!
                assertFalse(rankOnly.levels)
                assertEquals(rank.name,rankOnly.cue!!.name)
            }
        }
    }
}
