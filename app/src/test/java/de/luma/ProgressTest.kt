package de.luma

import de.luma.domain.*
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class ProgressTest {
    @Test fun experienceAndLevelBoundaries() {
        assertEquals(5, Rewards.xp(0, 7))
        assertEquals(35, Rewards.xp(6, 7))
        assertEquals(45, Rewards.xp(7, 7))
        assertEquals(1, Rewards.level(99))
        assertEquals(2, Rewards.level(100))
        assertEquals(4, Rewards.level(301))
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidScoreCannotEarnXp() { Rewards.xp(8, 7) }

    @Test fun milestones() {
        assertEquals(listOf("start"), Rewards.earned(1, false, 1))
        assertEquals(Rewards.badges.keys, Rewards.earned(10, true, 7).toSet())
    }

    @Test fun streakCountsCalendarDaysOnceAndKeepsRecord() {
        val first = Streak().complete(100)
        assertEquals(first, first.complete(100))
        val next = first.complete(101).complete(102)
        assertEquals(3, next.active(103))
        assertEquals(0, next.active(104))
        assertEquals(next, next.complete(99))
        val resumed = next.complete(104)
        assertEquals(1, resumed.count)
        assertEquals(3, resumed.record)
    }

    @Test fun homeZoneIsIndependentOfDeviceZone() {
        val instant = Instant.parse("2026-03-28T23:10:00Z")
        val zone = "Europe/Berlin"
        val day = learningDay(instant, zone)
        val abroad = instant.atZone(ZoneId.of("America/New_York"))
        assertEquals(day, learningDay(abroad.toInstant(), zone))
        assertNotEquals(day, abroad.toLocalDate().toEpochDay())
        assertEquals(day - 1, learningDay(instant.minusSeconds(601), zone))
        assertEquals(day + 1, learningDay(instant.plusSeconds(23 * 3600), zone))
    }

    @Test fun repeatedHourDoesNotCreateAnotherDay() {
        val zone = "Europe/Berlin"
        val a = learningDay(Instant.parse("2026-10-25T00:30:00Z"), zone)
        val b = learningDay(Instant.parse("2026-10-25T01:30:00Z"), zone)
        assertEquals(a, b)
        assertEquals(1, Streak().complete(a).complete(b).count)
    }

    @Test fun intervalsGrowOnlyWhenDueAndAreCapped() {
        var p = UserProgress("tea")
        var day = 20000L
        for (gap in listOf(1, 3, 7, 14, 30, 60, 60)) {
            p = Repetition.review(p, true, day, 0, false)
            assertEquals(day + gap, p.dueDay)
            val early = Repetition.review(p, true, day, 1, false)
            assertEquals(p.stage, early.stage)
            assertEquals(p.dueDay, early.dueDay)
            day = p.dueDay
        }
    }

    @Test fun mistakeIsDueImmediatelyEvenAfterCorrection() {
        val old = UserProgress("tea", attempts = 4, stage = 4, dueDay = 500)
        val miss = Repetition.review(old, false, 490, 0, false)
        val retry = Repetition.review(miss, true, 490, 1, true)
        assertEquals(0, retry.stage)
        assertEquals(490L, retry.dueDay)
        assertEquals(1, retry.errors)
        assertTrue(Repetition.weight(retry, 490) > Repetition.weight(old, 490))
    }
}
