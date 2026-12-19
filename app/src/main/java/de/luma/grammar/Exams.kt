package de.luma.grammar

import de.luma.course.Packs
import de.luma.course.ORIGINAL

import androidx.room.Entity
import androidx.room.PrimaryKey
import de.luma.domain.Repetition
import de.luma.domain.UserProgress
import kotlin.random.Random
import java.util.UUID

@Entity
data class GrammarNote(@PrimaryKey val ruleId: String, val text: String = "",
                       val favorite: Boolean = false, val learned: Boolean = false)
@Entity
data class GrammarProgress(@PrimaryKey val ruleId: String, val attempts: Int = 0, val errors: Int = 0,
                           val stage: Int = 0, val dueDay: Long = 0) {
    fun review(correct: Boolean, day: Long): GrammarProgress {
        val old = UserProgress(ruleId, attempts, errors, stage, dueDay)
        val next = Repetition.review(old, correct, day, 0, false)
        return copy(attempts = next.attempts, errors = next.errors, stage = next.stage, dueDay = next.dueDay)
    }
    fun status(day: Long) = when {
        attempts == 0 -> "Noch nicht gelernt"
        day >= dueDay -> "Wiederholung empfohlen"
        stage <= 1 -> "Anfänger"
        stage <= 3 -> "In Arbeit"
        stage < 6 -> "Fortgeschritten"
        else -> "Sicher beherrscht"
    }
}

enum class Format(val label: String) {
    GAP("Ergänze die Lücke"), FIX("Korrigiere den ganzen Satz"), ORDER("Ordne die Wörter"),
    FREE("Übersetze den Satz"), TENSE("Wähle die passende Zeitform"),
    TRANSFORM("Ändere die Zeitform")
}

data class GrammarExercise(val ruleId: String, val example: GrammarExample, val format: Format, val options: List<String>) {
    val topic get() = Packs.topic(ruleId)
    val prompt get() = when (format) {
        Format.GAP -> example.render("___")
        Format.FIX -> example.wrong
        Format.TRANSFORM -> example.source!!
        else -> example.german
    }
    val short get() = format == Format.GAP
    val solution get() = if (short) example.target else example.sentence

    fun grade(input: String, validator: GrammarValidator = GrammarEngine): Assessment {
        val answer = input.trim()
        val pack = Packs.byField(ruleId)
        if (!(if (pack.id == ORIGINAL) EnglishQuality else FrenchQuality).sound(example.sentence)) return Assessment(null)
        val rules = validatorFor(pack.target,validator)
        fun canonical(text: String) = if (pack.id == ORIGINAL) GrammarEngine.canonical(text) else FrenchGrammar.canonical(text)
        val check = rules.assess(answer, listOf(solution, example.sentence))
        if (check.correct == true) return check
        val entire = canonical(answer) == canonical(example.wrong)
        val knownMistake = entire || (short && canonical(answer) == canonical(example.mistake))
        if (knownMistake) {
            val start = if (entire) answer.indexOf(example.mistake, ignoreCase = true) else 0
            val end = if (start < 0 || !entire) answer.length else (start + example.mistake.length).coerceAtMost(answer.length)
            return Assessment(false, GrammarError(Category.GRAMMAR, start.coerceAtLeast(0), end,
                example.sentence, topic.rule, ruleId))
        }
        if (check.correct == false) return check
        if (format == Format.TRANSFORM && canonical(answer) == canonical(example.source!!))
            return Assessment(false, GrammarError(Category.GRAMMAR, 0, answer.length,
                example.sentence, "Der Satz steht noch in der Ausgangszeit. " + topic.rule, ruleId))
        if (format == Format.ORDER || format == Format.TENSE || format == Format.GAP) {
            return Assessment(false, GrammarError(Category.GRAMMAR, 0, answer.length,
                example.sentence, topic.rule, ruleId))
        }
        return check
    }
}

class GrammarExerciseGenerator(private val random: Random = Random.Default) {
    fun generate(ids: List<String>): List<GrammarExercise> {
        val decks = ids.distinct().associateWith { id ->
            val rows = Packs.topic(id).examples.shuffled(random)
            val pack = Packs.byField(id)
            val names = pack.names.shuffled(random)
            val cities = pack.cities.shuffled(random)
            names.indices.flatMap { index -> rows.map { it.bind(names[index], cities[index]) } }.toMutableList()
        }
        val kinds = Format.entries.shuffled(random).toMutableList()
        return ids.map { id ->
            val deck = decks.getValue(id)
            val format = kinds.first { kind ->
                when (kind) {
                    Format.TENSE, Format.TRANSFORM -> deck.any { it.source != null }
                    else -> true
                }
            }
            kinds.remove(format)
            kinds.add(format)
            val timed = format == Format.TENSE || format == Format.TRANSFORM
            val row = deck.removeAt(if (timed) deck.indexOfFirst { it.source != null } else 0)
            val options = when (format) {
                Format.ORDER -> {
                    val words = row.sentence.trimEnd('.', '?').replace(",", "").split(' ')
                    words.shuffled(random).let { if (it == words) words.reversed() else it }
                }
                Format.TENSE -> listOf(row.sentence, checkNotNull(row.source)).shuffled(random)
                Format.GAP -> listOf(row.target, row.mistake).shuffled(random)
                else -> emptyList()
            }
            ExerciseQuality.checkedGrammar(GrammarExercise(id, row, format, options))
        }
    }
}

data class Attempt(val input: String, val correct: Boolean?)
data class GrammarExam(
    val questions: List<GrammarExercise>, val training: Boolean, val id: String = "grammar-" + UUID.randomUUID(),
    val answers: List<Attempt> = emptyList(), val showing: Boolean = false, val draft: String = ""
) {
    val finished get() = answers.size == questions.size && !showing
    val index get() = answers.size - if (showing) 1 else 0
    val current get() = questions[index]
    val result get() = GrammarExamResult(this)
}

class GrammarExamResult(exam: GrammarExam) {
    private val rows = exam.questions.zip(exam.answers)
    val right = rows.count { it.second.correct == true }
    val wrong = rows.count { it.second.correct == false }
    val counted = right + wrong
    val skipped = rows.size - counted
    val percent = if (counted == 0) null else (right * 100.0 / counted + 0.5).toInt()
    val xp = right * 5
    val mistakes = rows.filter { it.second.correct == false }.groupingBy { it.first.ruleId }
        .eachCount().toList().sortedByDescending { it.second }
    val strengths = rows.filter { it.second.correct == true }.map { it.first.ruleId }.distinct() - mistakes.map { it.first }.toSet()
}

object GrammarExamEngine {
    fun create(count: Int, training: Boolean, topic: String?, errorsOnly: Boolean,
               progress: Map<String, GrammarProgress>, day: Long, random: Random = Random.Default, courseId: String = ORIGINAL): GrammarExam {
        require(count in listOf(3,5,10,20))
        val rules = Packs[courseId].topics.map { it.id }.filter {
            (topic == null || topic == it) && (!errorsOnly || (progress[it]?.errors ?: 0) > 0)
        }.shuffled(random).sortedByDescending {
            val p = progress[it]
            if (p == null) 1.0 else (if (p.dueDay <= day) 5.0 else 0.0) +
                p.errors.toDouble() / p.attempts.coerceAtLeast(1) * 3 + p.errors.coerceAtMost(5) * 0.1
        }
        require(rules.isNotEmpty())
        val ids = List(count) { rules[it % rules.size] }
        return GrammarExam(GrammarExerciseGenerator(random).generate(ids), training)
    }

    fun answer(exam: GrammarExam, input: String, assessment: Assessment): GrammarExam {
        require(!exam.finished && !exam.showing)
        return exam.copy(answers = exam.answers + Attempt(input.trim(), assessment.correct),
            showing = exam.training, draft = "")
    }
}
