package de.luma.domain

import de.luma.domain.ActivityType.*
import de.luma.course.Skill
import java.security.MessageDigest
import java.text.Normalizer
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.random.Random

enum class LessonPhase(val label: String) {
    INTRO("Wörter kennenlernen"), UNDERSTAND("Verstehen"), CONTEXT("Sätze bilden"),
    STRUCTURE("Grammatik und Übersetzung"), APPLY("Selbst anwenden"), REVIEW("Abschlusswiederholung");

    companion object {
        fun at(index: Int, total: Int) = entries[(index * 6 / total).coerceIn(0,5)]
    }
}

private fun canonical(text: String) = Normalizer.normalize(text,Normalizer.Form.NFC)
    .lowercase().filter { it.isLetterOrDigit() }

// Reserve the written fallback too. Neither option order nor task format changes the question.
internal fun Exercise.contentKey(): String = when {
    kind == Kind.MATCH -> "pairs/" + pairs.map { canonical(it.source)+"="+canonical(it.target) }.sorted().joinToString("|")
    info?.repeatWord == false && word.id.endsWith("#text") -> "passage/" + word.id
    info?.rule != null -> canonical(prompt.substringAfterLast('\n'))
    info?.audio != null && info.repeatWord -> canonical(word.target)
    kind == Kind.LISTEN && prompt.isEmpty() -> canonical(word.source)
    else -> canonical(prompt.substringBefore("\n\n"))
}

private const val HEX = "0123456789abcdef"
private fun digest(key: String): String {
    val bytes = MessageDigest.getInstance("SHA-256").digest(key.toByteArray())
    return buildString(32) {
        for (i in 0 until 16) {
            val b = bytes[i].toInt()
            append(HEX[(b ushr 4) and 15]); append(HEX[b and 15])
        }
    }
}

val Exercise.fingerprint get() = digest(contentKey())
val Session.taskId get() = id + "/" + (prior + index) + "/" + question.fingerprint
internal fun Exercise.terms() = if (kind == Kind.MATCH) pairs.map { it.id } else listOf(word.id)
internal fun Exercise.pattern(): String? {
    if (kind !in listOf(Kind.GAP,Kind.SENTENCE,Kind.ORDER,Kind.SPEAK,Kind.LISTEN)) return null
    if (prompt.isEmpty() || prompt == word.source) return null
    return canonical(prompt.substringBefore("\n\n").replace(word.source,"",ignoreCase = true))
}

internal fun UserProgress?.weak(day: Long) = this != null && (stage == 0 || errors > 0 && dueDay <= day)

// Weighted draws without replacement. Missing categories yield their seats to the others.
internal fun selectTerms(
    pool: List<Vocabulary>, limit: Int, progress: Map<String,UserProgress>, day: Long, random: Random,
    priority: (Vocabulary) -> Int = { 0 }, interest: (Vocabulary) -> Boolean = { false }
): List<Vocabulary> {
    val n = minOf(limit,pool.size)
    val ranked = pool.distinctBy { it.id }.map { word ->
        val weight = Repetition.weight(progress[word.id],day) * if (interest(word)) 5 else 1
        word to -ln(1.0-random.nextDouble()) / weight
    }.sortedWith(compareBy({ priority(it.first) }, { it.second })).map { it.first }
    if (n <= 2) return ranked.take(n)
    val fresh = ranked.filter { it.id !in progress }
    val weak = ranked.filter { progress[it.id].weak(day) }
    val known = ranked.filter { it.id in progress && !progress[it.id].weak(day) }
    val struggling = weak.size >= n / 2 && weak.size > known.size
    val newCount = (n * if (struggling) .2 else .4).roundToInt()
    val weakCount = (n * if (struggling) .4 else .2).roundToInt()
    val picked = (fresh.take(newCount) + known.take(n-newCount-weakCount) + weak.take(weakCount) +
        weak + known + fresh).distinctBy { it.id }.take(n)
    return ranked.filter { it in picked }
}

// Preview and launch use the same selection. Keep the topic and prefer its neighbouring lessons.
fun Catalog.lessonWords(id: String, count: Int, progress: Map<String,UserProgress>, day: Long): List<Vocabulary> {
    val lesson = lessons.first { it.id == id }
    val nearby = lessons.filter { courseFor(it) == courseFor(lesson) }.sortedBy { kotlin.math.abs(it.position - lesson.position) }
    val groups = nearby.mapIndexed { i,l -> l.id to if (l.id == id) 0 else if (l.unitId == lesson.unitId) 1 else i+2 }.toMap()
    val local = words.filter { it.lessonId in groups }
    val seed = id.hashCode() + local.sumOf { progress[it.id]?.attempts ?: 0 }
    val n = LessonLength.target(count)
    val core = wordsFor(id)
    val chosen = selectTerms(local,n,progress,day,Random(seed),{ groups.getValue(it.lessonId) })
    val anchors = core.shuffled(Random(seed)).take(minOf(n,(core.size+1)/2))
    return (chosen.filter { it.lessonId == id } + anchors + chosen).distinctBy { it.id }.take(n)
}

data class TaskHistory(val excluded: Set<String> = emptySet(), val recent: Set<String> = emptySet(),
                       val previous: Exercise? = null)

internal class LessonPlanner(
    private val count: Int, private val level: Int, private val audio: Boolean, private val random: Random,
    private val progress: Map<String,UserProgress>, private val day: Long, private val history: TaskHistory,
    private val speaking: Boolean = false, private val a1: Boolean = false,
    private val reviewOnly: Boolean = false, private val evidence: Evidence = Evidence()
) {
    private fun formats(i: Int): List<ActivityType> {
        val phase = LessonPhase.at(i,count)
        val primary = when {
            speaking -> if (i * 3 < count) WORD else WRITE
            count <= 8 && i == 0 && a1 && level >= 3 -> WRITE
            count <= 8 -> listOf(PICK,PAIR,GAP,WORD,ORDER,if (audio) LISTEN else REVERSE,WRITE,GAP)[i]
            else -> {
                val slot = i - (phase.ordinal * count + 5) / 6
                val choices = when (phase) {
                    LessonPhase.INTRO -> listOf(PICK,PAIR,REVERSE,GAP)
                    LessonPhase.UNDERSTAND -> listOf(if (audio) LISTEN else PAIR,REVERSE,GAP,SYNONYM)
                    LessonPhase.CONTEXT -> listOf(ORDER,GAP,if (a1) READ else if (level >= 3) WRITE else REVERSE)
                    LessonPhase.STRUCTURE -> listOf(FORM,ORDER,if (level == 1) GAP else WORD,FIX)
                    LessonPhase.APPLY -> listOf(WRITE,if (audio && a1) DICTATE else ORDER,
                        if (!a1) WORD else if (level >= 3) REPLY else GUIDED,WORD)
                    LessonPhase.REVIEW -> listOf(PAIR,WORD,GAP,REVERSE)
                }
                choices[slot % choices.size]
            }
        }
        if (speaking) return listOf(primary,if (primary == WRITE) WORD else WRITE)
        val fallback = if (count > 8 && phase == LessonPhase.INTRO)
            listOf(REVERSE,PICK,PAIR,GAP,LISTEN) else listOf(GAP,ORDER,REVERSE,PICK,WORD,PAIR,WRITE,LISTEN)
        return (listOf(primary) + fallback.shuffled(random)).distinct().filter { t ->
            when (t) {
                DICTATE -> a1 && audio && level >= 3
                LISTEN -> audio
                READ,FIX,REPLY -> a1 && level >= 3 && !reviewOnly
                GUIDED -> a1 && level >= 2 && !reviewOnly
                FORM -> !a1 || level >= 2 && !reviewOnly
                SYNONYM -> a1 && level >= 2
                WRITE -> !a1 || level >= 3
                WORD -> !a1 || level >= 2
                else -> true
            }
        }.map { if (it == READ && audio &&
            (evidence.need(Skill.LISTEN) > evidence.need(Skill.READ) || random.nextBoolean())) HEAR else it }
    }

    // Finite candidates only. Hard exclusions survive Deep Focus block boundaries.
    fun build(words: List<Vocabulary>, make: (ActivityType,Vocabulary) -> Sequence<Exercise>): List<Exercise> {
        val used = mutableSetOf<String>()
        val hashes = mutableMapOf<String,String>()
        val results = mutableListOf<Exercise>()
        val seen = mutableMapOf<String,Int>()
        for (i in 0 until count) {
            val prior = results.lastOrNull() ?: history.previous
            val avoid = prior?.terms().orEmpty()
            val oldPattern = prior?.pattern()
            val review = LessonPhase.at(i,count) == LessonPhase.REVIEW && count > 8
            val mustCover = history.previous == null && count-i <= words.count { it.id !in seen }
            val ordered = words.filter { it.id !in avoid || words.size == 1 }
                .sortedBy { if (review && progress[it.id].weak(day)) -1 else seen[it.id] ?: 0 }
            var best: Exercise? = null
            var cost = Int.MAX_VALUE
            search@ for ((priority,type) in formats(i).withIndex()) {
                if (priority >= cost) break
                for (word in ordered) {
                    for (q in make(type,word)) {
                        if (q.word.id in avoid && words.size > 1) continue
                        if (q.kind == Kind.MATCH && (words.size <= 3 && i < count-1 || q.pairs.size < 3 || q.terms().any { it in avoid })) continue
                        if (q.kind in listOf(Kind.CHOICE,Kind.GAP) && q.options.distinct().size < 2) continue
                        if (q.kind == Kind.ORDER && q.options.size < 2) continue
                        if (oldPattern != null && oldPattern == q.pattern()) continue
                        if (words.size == 1 && prior != null && oldPattern == null && q.pattern() == null) continue
                        val k = q.contentKey()
                        if (k.isEmpty() || k in used) continue
                        val hash = if (history.excluded.isEmpty() && history.recent.isEmpty()) ""
                            else hashes.getOrPut(k) { digest(k) }
                        if (hash in history.excluded) continue
                        val penalty = priority + (if (hash in history.recent) 30 else 0) +
                            (if (!speaking && q.kind == prior?.kind) 50 else 0) +
                            (if (mustCover && (q.word.id in seen || q.info?.repeatWord == false)) 100 else 0)
                        if (penalty < cost) { cost = penalty; best = q }
                        if (penalty == priority) continue@search
                    }
                }
            }
            val next = best ?: break
            used.add(next.contentKey())
            results.add(next)
            if (next.info?.repeatWord != false) seen[next.word.id] = (seen[next.word.id] ?: 0)+1
        }
        return results
    }
}
