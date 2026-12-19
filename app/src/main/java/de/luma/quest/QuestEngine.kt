package de.luma.quest

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import de.luma.domain.Cue
import de.luma.domain.Motivation
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class Rank(val from: Int, val title: String, val design: String) {
    NOVICE(1,"Novice","Keimling"), EXPLORER(10,"Explorer","Kompass"),
    ADVENTURER(25,"Adventurer","Gipfel"), SCHOLAR(50,"Scholar","Buch"),
    MASTER(75,"Master","Kristall"), LEGEND(100,"Language Legend","Stern")
}

/** The first interval keeps the former level and its exact fractional progress. */
data class JourneyLevel(val number: Int, val progress: Int, val width: Int) {
    val rank get() = Rank.entries.last { number >= it.from }
    val nextRank get() = Rank.entries.firstOrNull { it.from > number }
    companion object {
        fun threshold(level: Int, anchor: Int): Long {
            val steps = (level - anchor).coerceAtLeast(0).toLong()
            return (level - 1L) * 100 + 2 * steps * (steps - 1)
        }
        fun at(xp: Int, anchor: Int): JourneyLevel {
            require(xp >= 0 && anchor >= 1)
            var lo = 1
            var hi = xp / 100 + 2
            while (lo + 1 < hi) {
                val mid = (lo + hi) / 2
                if (threshold(mid,anchor) <= xp) lo = mid else hi = mid
            }
            val floor = threshold(lo,anchor)
            return JourneyLevel(lo,(xp-floor).toInt(),(threshold(lo+1,anchor)-floor).toInt())
        }
    }
}

data class QuestOptions(val enabled: Boolean = true, val ranks: Boolean = true, val combos: Boolean = true,
                        val achievements: Boolean = true, val chimes: Boolean = true, val design: Int = -1)

@Entity
data class Journey(
    @PrimaryKey val id: Int = 1, val anchor: Int, val day: Long, @Embedded val options: QuestOptions = QuestOptions(),
    val combo: Int = 0, val best: Int = 0, val comboToday: Int = 0, val comboXp: Int = 0,
    val questXp: Int = 0, val solved: Int = 0, val readings: Int = 0, val hearings: Int = 0,
    val rules: Int = 0, val talks: Int = 0, val exams: Int = 0, val finals: Int = 0,
    val returns: Int = 0, val topics: Int = 0, val millis: Long = 0, val wins: Int = 0
) {
    val bonus get() = comboXp + questXp
    fun onDay(today: Long) = if (today == day) this else copy(day = today,comboToday = 0)
}

enum class Target(val label: String, val hint: String) {
    RIGHT("Aufgaben richtig lösen","In Übungen, Dialogen und gewerteten Tests"),
    LESSON("Lektionen abschließen","Im Lernpfad oder als ganzes A1-Lernfeld"),
    REVIEW("Wörter wiederholen","Bereits geübte Wörter im Worttrainer"),
    NEW("Wörter erstmals richtig lösen","Im Lernpfad oder Worttrainer. Frühere Fehler sind kein Hindernis."),
    GRAMMAR("Grammatikaufgaben bearbeiten","In Grammatik oder im Sprachkurs"),
    DIALOGUE("Dialoge abschließen","Eine geführte Szene bis zum Ende spielen"),
    READ("Lesefragen richtig lösen","Im Sprachkurs unter Profil → Lesen"),
    TIME("Minuten lernen","Aktive Zeit in Wortübungen und abgeschlossenen Dialogen"),
    EXAM("Übungsprüfungen abschließen","Eine gewertete Grammatikprüfung oder einen Kurstest beenden")
}

@Entity(indices = [Index("start")])
data class Mission(@PrimaryKey val id: String, val start: Long, val weekly: Boolean, val target: Target,
                   val goal: Int, val reward: Int, val progress: Int = 0, val exchanged: Boolean = false) {
    val done get() = progress >= goal
    val expires get() = start + if (weekly) 7 else 1
    fun remaining(now: Instant, zone: String): Long {
        val end = LocalDate.ofEpochDay(expires).atStartOfDay(ZoneId.of(zone)).toInstant()
        return (end.epochSecond - now.epochSecond).coerceAtLeast(0)
    }
    fun advance(event: LearningEvent): Mission {
        val add = event.count(target)
        if (done || add <= 0 || event.day !in start until expires) return this
        return copy(progress = (progress.toLong() + add).coerceAtMost(goal.toLong()).toInt())
    }
}

data class PlanInput(val day: Long, val focus: Boolean, val activity: Int, val practiced: Int,
                     val remaining: Int, val weak: Target?, val hasDialogues: Boolean,
                     val hasLessons: Boolean, val advanced: Boolean, val weeklyDays: Int)

object QuestGenerator {
    private fun pool(p: PlanInput, weekly: Boolean) = buildList {
        add(Target.RIGHT)
        add(Target.GRAMMAR)
        add(Target.READ)
        if (p.hasDialogues) add(Target.DIALOGUE)
        if (p.hasLessons) {
            add(Target.LESSON)
            if (p.practiced > 0) add(Target.REVIEW)
            if (p.remaining > 0) add(Target.NEW)
            if (weekly) add(Target.TIME)
        }
        if (weekly) add(Target.EXAM)
    }

    private fun mission(p: PlanInput, weekly: Boolean, slot: Int, target: Target): Mission {
        val start = if (weekly) Motivation.weekStart(p.day) else p.day
        val scale = when {
            p.focus -> 1
            p.activity < 3 -> 2
            p.advanced && p.activity >= 8 -> 4
            else -> 3
        }
        val days = (start + 7 - p.day).toInt().coerceIn(1, if (p.weeklyDays > 0) p.weeklyDays else 4)
        val factor = if (weekly) days else 1
        val goal = when (target) {
            Target.RIGHT -> 3 * scale * factor
            Target.REVIEW -> (2 * scale * factor).coerceAtMost(p.practiced.coerceAtLeast(1))
            Target.NEW -> (scale * factor).coerceAtMost(p.remaining.coerceAtLeast(1))
            Target.GRAMMAR, Target.READ -> scale * factor
            Target.LESSON -> (if (scale >= 3) 2 else 1) * factor
            Target.DIALOGUE -> if (weekly && !p.focus) minOf(factor,2) else 1
            Target.TIME -> (scale * factor * 2) * 60000
            Target.EXAM -> 1
        }
        val prefix = if (weekly) "week" else "day"
        return Mission("$prefix/$start/$slot",start,weekly,target,goal,if (weekly) 20 else 8)
    }

    fun generate(p: PlanInput, weekly: Boolean, avoid: Set<Target> = emptySet()): List<Mission> {
        val pool = pool(p,weekly)
        val date = if (weekly) Motivation.weekStart(p.day) / 7 else p.day
        val offset = Math.floorMod(date,pool.size.toLong()).toInt()
        val rotating = (pool.drop(offset) + pool.take(offset)).sortedBy { it in avoid }
        val preferred = if (weekly) null else p.weak?.takeIf { it in pool }
        val picks = (listOfNotNull(preferred) + rotating).distinct().take(2)
        return picks.mapIndexed { i,t -> mission(p,weekly,i,t) }
    }

    fun exchange(p: PlanInput, goals: List<Mission>, id: String): Mission? {
        val daily = goals.filter { !it.weekly && it.start == p.day }
        val old = daily.singleOrNull { it.id == id } ?: return null
        if (old.done || daily.any { it.exchanged }) return null
        val other = pool(p,false).filter { t -> daily.none { it.target == t } }
        if (other.isEmpty()) return null
        val target = other[Math.floorMod(p.day,other.size.toLong()).toInt()]
        return mission(p,false,0,target).copy(id = old.id,exchanged = true)
    }

    fun simplify(p: PlanInput, old: Mission): Mission {
        if (old.done) return old
        val lower = mission(p,old.weekly,0,old.target).goal
        return old.copy(goal = minOf(old.goal,maxOf(old.progress + 1,lower)))
    }
}

/** Contains no answer text, recordings, device IDs or personal information. */
data class LearningEvent(val id: String, val day: Long, val time: Long, val verdict: Boolean? = null,
    val exam: Boolean = false, val lesson: Boolean = false, val dialogue: Boolean = false,
    val grammar: Int = 0, val read: Int = 0, val listen: Int = 0,
    val newWords: Int = 0, val reviews: Int = 0, val millis: Long = 0,
    val completedExam: Boolean = false, val finalExam: Boolean = false, val comeback: Boolean = false,
    val baseXp: Int = 0, val correct: Int = if (verdict == true) 1 else 0
) {
    fun count(target: Target) = when (target) {
        Target.RIGHT -> correct
        Target.LESSON -> if (lesson) 1 else 0
        Target.DIALOGUE -> if (dialogue) 1 else 0
        Target.EXAM -> if (completedExam) 1 else 0
        Target.TIME -> millis.coerceIn(0,Int.MAX_VALUE.toLong()).toInt()
        Target.GRAMMAR -> grammar
        Target.READ -> read
        Target.REVIEW -> reviews
        Target.NEW -> newWords
    }
}

object ComboManager {
    const val CAP = 15
    val steps = mapOf(3 to "Nice!",5 to "Great Combo!",10 to "Amazing!",15 to "Outstanding!",25 to "Legendary Combo!")
    fun advance(j: Journey, event: LearningEvent): Journey {
        if (!j.options.enabled || !j.options.combos || event.exam || event.verdict == null) return j
        val value = if (event.verdict) j.combo + 1 else 0
        val bonus = if (value in steps) minOf(CAP - j.comboToday, steps.keys.indexOf(value) + 1) else 0
        return j.copy(combo = value,best = maxOf(j.best,value),comboToday = j.comboToday + bonus,
            comboXp = j.comboXp + bonus)
    }
}

data class RewardNotice(val id: String, val text: String, val cue: Cue?)
data class QuestState(val journey: Journey = Journey(anchor = 1,day = 0),val goals: List<Mission> = emptyList())

data class Badge(val id: String, val category: String, val name: String, val detail: String,
                 val reaches: (Journey,Int,Int) -> Boolean)

object AchievementEngine {
    val badges = listOf(
        Badge("quest-ten","Aktivität","Quest Scout","10 Quests abschließen") { j,_,_ -> j.wins >= 10 },
        Badge("quest-right","Aktivität","Hundert Treffer","100 Aufgaben richtig lösen") { j,_,_ -> j.solved >= 100 },
        Badge("quest-rule","Grammatik","Rule Finder","25 Grammatikaufgaben bearbeiten") { j,_,_ -> j.rules >= 25 },
        Badge("quest-expert","Grammatik","Grammar Expert","20 Regeln auf Wiederholungsstufe 6 bringen") { _,_,r -> r >= 20 },
        Badge("quest-lexicon","Wortschatz","Word Collector","100 Wörter auf mindestens Stufe 1 bringen") { _,w,_ -> w >= 100 },
        Badge("quest-talk","Dialoge","Conversation Club","5 Dialoge abschließen") { j,_,_ -> j.talks >= 5 },
        Badge("quest-listen","Hören","Open Ears","10 Höraufgaben richtig lösen") { j,_,_ -> j.hearings >= 10 },
        Badge("quest-read","Lesen","Story Reader","10 Lesefragen richtig lösen") { j,_,_ -> j.readings >= 10 },
        Badge("quest-test","Prüfungen","Test Pilot","3 Übungsprüfungen abschließen") { j,_,_ -> j.exams >= 3 },
        Badge("quest-final","Prüfungen","Academy Graduate","Eine vollständige interne A1-Abschnittsprüfung abgeben") { j,_,_ -> j.finals >= 1 },
        Badge("quest-marathon","Ausdauer","Marathon Learner","10 Stunden aktive Übungszeit sammeln") { j,_,_ -> j.millis >= 36000000L },
        Badge("quest-back","Ausdauer","Comeback Hero","Eine Wiedereinstiegsrunde mit Bonus beenden") { j,_,_ -> j.returns >= 1 },
        Badge("quest-combo","Rekorde","Combo Champion","25 richtige Antworten in Folge") { j,_,_ -> j.best >= 25 },
        Badge("quest-map","Entdecken","Trail Finder","5 verschiedene Lernpfadlektionen abschließen") { j,_,_ -> j.topics >= 5 }
    )
}
