package de.luma.domain

import java.time.Instant
import java.time.ZoneId
import kotlin.math.max

// The learning calendar stays in the original zone when the device travels.
fun learningDay(instant: Instant, zone: String): Long =
    instant.atZone(ZoneId.of(zone)).toLocalDate().toEpochDay()

fun Streak.complete(day: Long): Streak {
    if (lastDay != null && day <= lastDay) return this
    val next = if (lastDay == day - 1) count + 1 else 1
    return copy(lastDay = day, count = next, record = max(record, next))
}

fun Streak.active(today: Long) = if (lastDay != null && today <= lastDay + 1) count else 0

object Rewards {
    const val LEVEL_SIZE = 100
    fun level(xp: Int) = xp / LEVEL_SIZE + 1
    fun xp(correct: Int, total: Int): Int {
        require(total > 0 && correct in 0..total)
        return 5 + correct * 5 + if (total == correct) 5 else 0
    }

    val badges = linkedMapOf(
        "start" to "Erste Lektion",
        "perfect" to "Fehlerfreie Lektion",
        "three" to "Drei Tage in Folge",
        "ten" to "Zehn Lektionen",
        "week" to "Sieben Tage in Folge"
    )

    fun earned(lessons: Int, perfect: Boolean, record: Int) = buildList {
        if (lessons >= 1) add("start")
        if (perfect) add("perfect")
        if (record >= 3) add("three")
        if (lessons >= 10) add("ten")
        if (record >= 7) add("week")
    }
}

object Repetition {
    private val intervals = listOf(0, 1, 3, 7, 14, 30, 60)

    // Early repetitions and corrections cannot advance the card a second time.
    fun review(old: UserProgress, correct: Boolean, day: Long, now: Long, correction: Boolean): UserProgress {
        val stage = when {
            !correct -> 0
            correction || old.dueDay > day -> old.stage
            else -> (old.stage + 1).coerceAtMost(intervals.lastIndex)
        }
        val due = when {
            !correct -> day
            correction || old.dueDay > day -> old.dueDay
            else -> day + intervals[stage]
        }
        return old.copy(
            attempts = old.attempts + 1, errors = old.errors + if (correct) 0 else 1,
            stage = stage, dueDay = due, updatedAt = now
        )
    }

    fun weight(progress: UserProgress?, day: Long): Double {
        if (progress == null) return 4.0
        val due = if (progress.dueDay <= day) 6.0 else 1.0
        val errorRate = progress.errors.toDouble() / max(1, progress.attempts)
        return due * (1 + 3 * errorRate) / (1 + progress.stage * 0.25)
    }
}
