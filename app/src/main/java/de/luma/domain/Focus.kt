package de.luma.domain

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate

enum class LessonLength(val label: String, val tasks: IntRange, val default: Int, val words: IntRange) {
    QUICK("Quick Learn",5..8,6,3..5),
    STANDARD("Standard",15..20,18,8..12),
    INTENSIVE("Intensiv",25..35,30,15..20);

    fun wordCount(n: Int): Int {
        val span = tasks.last - tasks.first
        return words.first + ((n - tasks.first) * (words.last - words.first) + span / 2) / span
    }

    companion object {
        fun forCount(n: Int) = entries.firstOrNull { n in it.tasks }
        fun target(n: Int) = forCount(n)?.wordCount(n) ?: n
    }
}

enum class Mode(val label: String, val size: Int) {
    LESSON("Lektion", 18), TRAINING("Worttraining", 18), QUICK("Quick Learn", 6),
    STANDARD("Standard", 18), INTENSIVE("Intensiv",30), DEEP("Deep Focus", 5),
    RETURN("Wiedereinstieg", 3), BONUS("Bonusaufgabe", 1);

    fun count(focus: Boolean, preferred: Int = LessonLength.STANDARD.default): Int = when {
        focus && this == QUICK -> 3
        focus -> minOf(size,5)
        this == LESSON || this == TRAINING -> preferred
        this in listOf(QUICK,STANDARD,INTENSIVE) && LessonLength.forCount(preferred) == LessonLength.forCount(size) -> preferred
        else -> size
    }
    val finite get() = this != DEEP
    val corrections get() = this in listOf(LESSON, TRAINING, STANDARD, INTENSIVE)
}

enum class Interest(val title: String, private val units: Set<Int>, private vararg val tags: String) {
    FOOD("Kochen und Gastronomie", setOf(0, 2)),
    IT("IT und Linux", emptySet(), "linux", "files", "setup"),
    GAME("Gaming", emptySet(), "games", "coop", "play"),
    TRAVEL("Reisen", setOf(5), "trip", "ride"),
    RAIL("Eisenbahn und Verkehr", setOf(1), "rail", "ticket"),
    DAILY("Alltag", setOf(3, 4)),
    WORK("Beruf", setOf(6), "job"),
    TECH("Technik", emptySet(), "hardware", "devices", "setup");

    val bit get() = 1 shl ordinal
    fun fits(unitId: String, id: String): Boolean {
        val pack = de.luma.course.Packs.byLesson(unitId)
        if (pack.id != de.luma.course.ORIGINAL) return pack.content.fields.any {
            it.interest == name && (id == "${pack.id}-${it.id}" || id == "dialogue-${pack.id}-${it.scene}" ||
                it.path?.scenes?.any { scene -> id == "dialogue-${pack.id}-$scene" } == true)
        }
        return units.any { unitId == "de-en-u$it" } || tags.any { id.endsWith("-$it") }
    }
    companion object {
        fun selected(mask: Int) = entries.filter { mask and it.bit != 0 }
    }
}

@Entity
data class FocusSettings(
    @PrimaryKey val id: Int = 1,
    val focus: Boolean = false, val breakMinutes: Int = 0,
    val sounds: Boolean = true, val volume: Int = 40, val badgeSound: Boolean = true,
    val vibrateRight: Boolean = false, val vibrateWrong: Boolean = false,
    val animate: Boolean = true, val quests: Boolean = true, val bonus: Boolean = true,
    val comeback: Boolean = true, val weekly: Int = 0, val protection: Boolean = false,
    val interests: Int = 0, val remind: Boolean = false, val minute: Int = 1080,
    val weekdays: Int = 127, val quiet: Boolean = true, val quietFrom: Int = 1260, val quietTo: Int = 480
)

@Entity
data class SavedRound(@PrimaryKey val id: Int = 1, val sessionId: String, val payload: String)

@Entity
data class StudyEvent(@PrimaryKey val id: String, val day: Long, val passed: Int, val reviews: Int,
                      val millis: Long, val shield: Boolean = false)

data class DayStats(val day: Long, val rightCount: Int, val reviews: Int, val millis: Long, val protectedDay: Boolean)
data class Quest(val name: String, val value: Int, val goal: Int) {
    val done get() = value >= goal
}

object Motivation {
    const val COMEBACK_XP = 10
    fun weekStart(day: Long) = day - LocalDate.ofEpochDay(day).dayOfWeek.value + 1
    fun comeback(today: Long, history: List<LearningHistory>): Boolean {
        val last = history.maxOfOrNull { it.day } ?: return false
        return today - last >= 3 && history.none { it.lessonId.substringBefore(':') == Mode.RETURN.name && today - it.day < 7 }
    }
    fun canProtect(streak: Streak, day: Long, enabled: Boolean, lastShield: Long?) =
        enabled && streak.count > 0 && streak.lastDay == day - 2 && (lastShield == null || day - 1 - lastShield >= 7)

    fun streak(streak: Streak, day: Long, protected: Boolean): Streak =
        if (protected && streak.lastDay == day - 2) streak.copy(lastDay = day - 1).complete(day)
        else streak.complete(day)

    fun daily(today: Long, days: List<DayStats>, history: List<LearningHistory>): List<Quest> {
        val stats = days.firstOrNull { it.day == today }
        return listOf(Quest("Aufgaben richtig lösen", stats?.rightCount ?: 0, 5),
            Quest("Einen Dialog führen", history.count { it.day == today && it.lessonId.startsWith("dialogue-") }, 1))
    }

    fun weekly(today: Long, days: List<DayStats>, history: List<LearningHistory>, goal: Int): List<Quest> {
        val range = weekStart(today)..today
        val stats = days.filter { it.day in range }
        return buildList {
            add(Quest("Vokabeln wiederholen", stats.sumOf { it.reviews }, 10))
            add(Quest("Minuten lernen", (stats.sumOf { it.millis } / 60000).toInt(), 15))
            if (goal > 0) add(Quest("Tage mit Abschluss", history.map { it.day }.distinct().count { it in range }, goal))
        }
    }

    fun badges(catalog: Catalog) = Rewards.badges + mapOf("xp100" to "100 XP gesammelt",
        "xp500" to "500 XP gesammelt", "talk" to "Erster Dialog", "master" to "Erste Vokabel gemeistert") +
        catalog.units.associate { it.id to "Alle Lektionen · ${it.title}" }
}

enum class Cue(val title: String) {
    RIGHT("Richtig"), WRONG("Fehler"), COMPLETE("Abschluss"), LEVEL("Levelaufstieg"), BADGE("Erfolg"),
    COMBO("Combo"), QUEST("Quest-Abschluss"),
    EXPLORER("Explorer"), ADVENTURER("Adventurer"), SCHOLAR("Scholar"),
    MASTER("Master"), LEGEND("Language Legend")
}

class CueGate {
    private val recent = LinkedHashSet<String>()
    fun accept(id: String): Boolean {
        if (!recent.add(id)) return false
        if (recent.size > 64) recent.remove(recent.first())
        return true
    }
}
