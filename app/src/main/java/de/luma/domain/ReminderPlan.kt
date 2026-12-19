package de.luma.domain

import java.time.ZonedDateTime

object ReminderPlan {
    fun quiet(p: FocusSettings, minute: Int): Boolean = p.quiet && when {
        p.quietFrom == p.quietTo -> true
        p.quietFrom < p.quietTo -> minute in p.quietFrom until p.quietTo
        else -> minute >= p.quietFrom || minute < p.quietTo
    }

    /** Recheck a delayed inexact alarm at delivery, including weekday and quiet time. */
    fun allowed(p: FocusSettings, time: ZonedDateTime): Boolean {
        val minute = time.hour * 60 + time.minute
        return p.remind && (p.weekdays and (1 shl (time.dayOfWeek.value - 1))) != 0 &&
            minute >= p.minute && !quiet(p, minute)
    }

    fun next(p: FocusSettings, now: ZonedDateTime): ZonedDateTime? {
        if (!p.remind || p.weekdays == 0 || quiet(p, p.minute)) return null
        for (i in 0L..14L) {
            val t = now.toLocalDate().plusDays(i).atTime(p.minute / 60, p.minute % 60).atZone(now.zone)
            if (t > now && allowed(p, t)) return t
        }
        return null
    }
}
