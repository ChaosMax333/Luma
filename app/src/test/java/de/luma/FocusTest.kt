package de.luma

import de.luma.data.*
import de.luma.domain.*
import java.time.LocalDate
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class FocusTest {
    private val catalog = English.catalog()
    private val day = LocalDate.of(2026, 12, 12).toEpochDay()

    @Test fun shortRoundsAndDeepBlocksAreBoundedAndDeterministic() {
        assertEquals(18, Mode.LESSON.count(false))
        assertEquals(5, Mode.LESSON.count(true))
        assertEquals(18, Mode.STANDARD.count(false))
        fun questions(mode: Mode) = ExerciseEngine(catalog, Random(45)).generate(
            catalog.words, emptyMap(), day, false, count = mode.size)
        val quick = questions(Mode.QUICK)
        assertTrue(quick.distinctBy { it.kind }.size >= 3)
        assertEquals(quick, questions(Mode.QUICK))
        var s = Session("DEEP", true, questions(Mode.DEEP), mode = Mode.DEEP)
        repeat(30) {
            s = s.graded(mapOf(s.question.word.id to (it % 2 == 0)))
            s = if (s.last) s.more(questions(Mode.DEEP)) else s.next()
        }
        assertEquals(75, s.xp)
        assertEquals(30, s.answered)
        assertEquals(5, s.queue.size)
    }

    @Test fun protectionIsLimitedAndDoesNotInventStudyDays() {
        val streak = Streak(lastDay = day - 2, count = 4, record = 8)
        assertFalse(Motivation.canProtect(streak, day, false, null))
        assertTrue(Motivation.canProtect(streak, day, true, null))
        assertFalse(Motivation.canProtect(streak, day, true, day - 7))
        assertTrue(Motivation.canProtect(streak, day, true, day - 8))
        val kept = Motivation.streak(streak, day, true)
        assertEquals(5, kept.count)
        assertEquals(8, kept.record)
        assertEquals(kept, Motivation.streak(kept, day, true))
        assertEquals(1, Motivation.streak(streak, day, false).count)
    }

    @Test fun calendarQuestsAndComebackAreBounded() {
        fun row(d: Long, id: String = "dialogue-a") = LearningHistory("id", id, 100, d, "UTC", 5, 5, 35, true)
        val days = listOf(DayStats(day, 5, 8, 850000, false), DayStats(day - 1, 3, 2, 50000, false),
            DayStats(day - 6, 9, 15, 800000, false))
        val history = listOf(row(day), row(day), row(day - 1))
        assertTrue(Motivation.daily(day, days, history).all { it.done })
        assertEquals(listOf(10,15,2), Motivation.weekly(day, days, history, 3).map { it.value })
        assertFalse(Motivation.comeback(day, emptyList()))
        assertFalse(Motivation.comeback(day, listOf(row(day - 2))))
        assertTrue(Motivation.comeback(day, listOf(row(day - 3))))
        assertFalse(Motivation.comeback(day, listOf(row(day - 4, "RETURN"))))
    }

    @Test fun sameSoundEventOnlyPlaysOnce() {
        val gate = CueGate()
        assertTrue(gate.accept("a-1"))
        assertFalse(gate.accept("a-1"))
        assertTrue(gate.accept("a-2"))
        assertFalse(gate.accept("a-1"))
    }

    @Test fun interestsWeightExercisesAndCoverDialogs() {
        for (area in Interest.entries) {
            val ids = catalog.lessons.filter { area.fits(it.unitId, it.id) }.map { it.id }
            assertTrue(ids.isNotEmpty())
            assertTrue(dialogues.any { area.fits(it.unitId, it.id) })
            fun hits(mask: Int): Int {
                val engine = ExerciseEngine(catalog, Random(42), mask)
                return List(200) { engine.generate(catalog.words, emptyMap(), day, false, count = 1).first() }
                    .count { it.word.lessonId in ids }
            }
            assertTrue(area.title, hits(area.bit) > hits(0))
        }
    }

    @Test fun remindersRespectWeekdayQuietHoursAndLateDelivery() {
        val friday = java.time.ZonedDateTime.parse("2026-12-11T19:00:00+01:00[Europe/Berlin]")
        val p = FocusSettings(remind = true, weekdays = 1, minute = 18 * 60)
        assertEquals(friday.plusDays(3).minusHours(1), ReminderPlan.next(p, friday))
        assertFalse(ReminderPlan.allowed(p, friday.plusDays(3).plusHours(3)))
        assertNull(ReminderPlan.next(p.copy(remind = false), friday))
        assertNull(ReminderPlan.next(p.copy(minute = 7 * 60), friday))
        assertNull(ReminderPlan.next(p.copy(weekdays = 0), friday))
        assertTrue(ReminderPlan.allowed(p, friday.plusDays(3)))
    }
}
