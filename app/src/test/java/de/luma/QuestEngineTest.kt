package de.luma

import de.luma.domain.Rewards
import de.luma.domain.Motivation
import de.luma.quest.*
import de.luma.quest.Target
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class QuestEngineTest {
    private val day = LocalDate.of(2026,12,7).toEpochDay()
    private val base = Journey(anchor = 1,day = day)
    private val plan = PlanInput(day,false,12,30,25,Target.GRAMMAR,true,true,true,4)
    private fun answer(right: Boolean?) = LearningEvent("id",day,1,right)

    @Test fun curveKeepsEveryMigratedLevelAndProgress() {
        for (xp in 0..25001 step 7) {
            val anchor = Rewards.level(xp)
            val level = JourneyLevel.at(xp,anchor)
            assertEquals(anchor,level.number)
            assertEquals(xp%100,level.progress)
            assertEquals(100,level.width)
        }
        for (level in 2..250) {
            val threshold = JourneyLevel.threshold(level,1).toInt()
            val here = JourneyLevel.at(threshold,1)
            assertEquals(level,here.number)
            assertEquals(level-1,JourneyLevel.at(threshold-1,1).number)
            assertEquals(0,here.progress)
            assertTrue(here.width > JourneyLevel.at(threshold-1,1).width)
        }
    }

    @Test fun exactRankBoundariesAndDistinctPins() {
        assertEquals(listOf(1,10,25,50,75,100),Rank.entries.map { it.from })
        for (rank in Rank.entries) {
            val min = JourneyLevel.threshold(rank.from,1).toInt()
            assertEquals(rank,JourneyLevel.at(min,1).rank)
            if (min > 0) assertEquals(rank,JourneyLevel.at(min-1,1).nextRank)
        }
        assertEquals(6,Rank.entries.map { it.design }.distinct().size)
        assertEquals(Rank.LEGEND,JourneyLevel.at(100000,1).rank)
    }

    @Test fun boundedComboIgnoresTestsAndUnknownAnswers() {
        var j = base
        val milestones = mutableListOf<Int>()
        repeat(30) {
            val next = ComboManager.advance(j,answer(true))
            if (next.bonus > j.bonus) milestones += next.combo
            j = next
            assertEquals(j,ComboManager.advance(j,answer(null)))
            assertEquals(j,ComboManager.advance(j,answer(false).copy(exam = true)))
        }
        assertEquals(listOf(3,5,10,15,25),milestones)
        assertEquals(15,j.comboXp)
        j = ComboManager.advance(j,answer(false))
        assertEquals(0,j.combo)
        assertEquals(30,j.best)
        repeat(5) { j = ComboManager.advance(j,answer(true)) }
        assertEquals(15,j.comboXp)
        j = j.onDay(day+1)
        repeat(5) { j = ComboManager.advance(j,answer(true).copy(day = day+1)) }
        assertEquals(18,j.comboXp)
        assertEquals(30,j.best)
        val off = j.copy(options = QuestOptions(combos = false))
        assertEquals(off,ComboManager.advance(off,answer(false)))
    }

    @Test fun personalGoalsAndSingleExchange() {
        val daily = QuestGenerator.generate(plan,false)
        assertEquals(Target.GRAMMAR,daily.first().target)
        val small = QuestGenerator.generate(plan.copy(focus = true),false)
        assertTrue(small.first().goal < daily.first().goal)
        assertEquals(daily,QuestGenerator.generate(plan,false))
        val exchanged = QuestGenerator.exchange(plan,daily,daily.first().id)!!
        assertFalse(daily.any { it.target == exchanged.target })
        assertNull(QuestGenerator.exchange(plan,listOf(exchanged,daily.last()),daily.last().id))
        assertNull(QuestGenerator.exchange(plan,listOf(daily.first().copy(progress = 99)),daily.first().id))
        assertNull(QuestGenerator.exchange(plan.copy(day = day+1),daily,daily.last().id))
        assertTrue(daily.first().advance(answer(true).copy(grammar = 9)).done)
        assertEquals(daily.first(),daily.first().advance(answer(true).copy(day = day+1,grammar = 9)))
    }

    @Test fun availableTargetsStablePeriodsAndLocalMidnight() {
        repeat(100) {
            val limited = plan.copy(day = day + it,practiced = 0,remaining = 0,weak = null,
                hasDialogues = false,hasLessons = false)
            for (week in listOf(false,true)) {
                val goals = QuestGenerator.generate(limited,week)
                assertEquals(2,goals.map { g -> g.target }.distinct().size)
                assertTrue(goals.all { g -> g.target in setOf(Target.GRAMMAR,Target.READ,Target.RIGHT,Target.EXAM) })
                assertTrue(goals.all { g -> g.goal > 0 && g.start == if (week) Motivation.weekStart(limited.day) else limited.day })
            }
        }
        val zone = ZoneId.of("Europe/Berlin")
        val dst = LocalDate.of(2026,3,29)
        val goal = QuestGenerator.generate(plan.copy(day = dst.toEpochDay()),false).first()
        assertEquals(23*3600L,goal.remaining(dst.atStartOfDay(zone).toInstant(),zone.id))
        assertEquals(0L,goal.remaining(dst.plusDays(1).atStartOfDay(zone).toInstant(),zone.id))
    }

    @Test fun badgesCoverCategoriesAndRequireActualEvidence() {
        val badges = AchievementEngine.badges
        assertEquals(10,badges.map { it.category }.distinct().size)
        assertEquals(badges.size,badges.distinctBy { it.id }.size)
        assertTrue(badges.none { it.reaches(base.copy(questXp = 50000),0,0) })
        assertTrue(badges.single { it.id == "quest-combo" }.reaches(base.copy(best = 25),0,0))
        assertTrue(badges.single { it.id == "quest-expert" }.reaches(base,0,20))
        assertFalse(badges.single { it.id == "quest-expert" }.reaches(base,200,19))
    }
}
