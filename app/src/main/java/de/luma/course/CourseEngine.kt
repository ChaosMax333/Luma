package de.luma.course

import androidx.room.Entity
import androidx.room.PrimaryKey
import de.luma.domain.Interest
import de.luma.domain.Repetition
import de.luma.domain.UserProgress
import de.luma.grammar.GrammarProgress
import java.util.UUID
import kotlin.random.Random

@Entity
data class Competence(@PrimaryKey val id: String, val fieldId: String, val skill: Skill,
    val attempts: Int = 0, val errors: Int = 0, val stage: Int = 0, val dueDay: Long = 0,
    val updatedAt: Long = 0, val lastKind: String = "") {
    fun review(ok: Boolean, day: Long, millis: Long, kind: String): Competence {
        val result = Repetition.review(UserProgress(id, attempts, errors, stage, dueDay, updatedAt),
            ok, day, millis, false)
        return copy(attempts = result.attempts, errors = result.errors, stage = result.stage,
            dueDay = result.dueDay, updatedAt = millis, lastKind = kind)
    }
}

// Keep the bilingual prompt, key and context together, even across a paused round.
internal fun Field.reference(): Field = Packs.byField(id).content.fields.first { it.id == id }

internal fun Card.checked(): Card {
    val course = Packs.byField(fieldId)
    val topic = de.luma.domain.A1Courses.topics(course.target).find { it.story == fieldId }
    if (topic != null) {
        val expected = topic.testCard(question.skill == Skill.LISTEN)
        return if (copy(question = question.copy(choices = topic.choices)) == expected &&
            question.choices.orEmpty().sorted() == topic.choices.sorted()) this else expected
    }
    val f = course.content.fields.firstOrNull { it.id == fieldId } ?: return this
    val q = question
    val possible = when (q.kind) {
        TaskKind.DICTATION -> f.words.any { q.context == it.example && q.key == it.example }
        TaskKind.WORD -> f.path?.validWord(f,this) == true || f.words.any { it.term == word && it.translation == q.key && it.example == q.context &&
            q.key in q.choices.orEmpty() && q.choices.orEmpty().all { c -> f.words.any { it.translation == c } } }
        else -> (f.tasks+f.assessment).any { expected ->
            expected == q.copy(choices = expected.choices) && q.choices.orEmpty().sorted() == expected.choices.orEmpty().sorted()
        }
    }
    return if (possible) this else Card(f.id,f.title,f.tasks.first { it.skill == q.skill })
}

enum class RunMode(val label: String) {
    FIELD("Lernfeld"), MICRO("Mikrolektion"), REVIEW("Wiederholung"), AREA("Training"), DICTATION("Diktat"),
    PLACEMENT("A1-Einstiegstest"), FINAL("A1 · Übungsprüfung"), CHECK("Kompetenztest"), CHAPTER("Kapitelchallenge"), A1_REVIEW("A1.4 · Alltagstest"),
    FIELD_TEST("Lernfeldprüfung");
    val test get() = this == PLACEMENT || this == FINAL || this == CHECK || this == CHAPTER || this == A1_REVIEW || this == FIELD_TEST
}

data class Card(val fieldId: String, val title: String, val question: Item, val word: String? = null) {
    val progressKey get() = "$fieldId/${question.skill}" + (word?.let { "/$it" } ?: "")
    fun matches(text: String): Boolean {
        require(!question.skill.personal)
        return if (question.kind == TaskKind.DICTATION) question.key.folded() == text.folded()
            else text == question.key
    }
}

data class Mark(val ok: Boolean?, val input: String, val criteria: List<Boolean> = emptyList())
data class CourseRun(val mode: RunMode, val cards: List<Card>, val points: Int,
                     val id: String = UUID.randomUUID().toString(), val marks: List<Mark> = emptyList(),
                     val showing: Boolean = false, val draft: String = "") {
    val index get() = marks.size - if (showing) 1 else 0
    val current get() = cards[index]
    val done get() = index == cards.size
    val scored get() = marks.filterIndexed { i,m -> m.ok != null && !cards[i].question.skill.personal }
    val right get() = scored.count { it.ok == true }
    val percent get() = if (scored.isEmpty()) null else right * 100 / scored.size
    val xp get() = if (mode == RunMode.PLACEMENT) 0 else right * points
    val mistakes get() = marks.indices.filter { marks[it].ok == false }.map { cards[it].title }
        .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }

    fun answer(input: String, checks: List<Boolean> = emptyList(), skip: Boolean = false): CourseRun {
        require(!done && !showing)
        val q = current.question
        val ok = when {
            skip -> { require(q.skill == Skill.LISTEN); null }
            q.skill.personal -> {
                require(input.any { it.isLetter() } && checks.size == q.criteria!!.size)
                checks.all { it }
            }
            else -> {
                require(input.isNotBlank() && q.choices?.contains(input) != false)
                current.matches(input)
            }
        }
        // Completed free responses and microphone transcripts stay out of the history.
        return copy(marks = marks + Mark(ok, if (q.skill.personal || skip) "" else input, checks),
            showing = !mode.test && !skip, draft = "")
    }

    fun placement(): String = when {
        scored.size != cards.size -> "Zu wenig Antworten für eine Empfehlung."
        right == cards.size -> "Die Stichprobe sitzt. Probiere die A1-Übungsprüfung."
        right * 2 >= cards.size -> "Steige mit den empfohlenen A1-Wiederholungen ein."
        else -> "Starte in A1 mit den ersten Kontakten."
    }
}

data class Outline(val id: String, val level: String, val chapter: String, val title: String, val goal: String,
                   val rule: String, val scene: String, val interest: String)
data class Guide(val revision: Int, val levels: List<Descriptor>, val plans: Plans, val fields: List<Outline>)
data class Report(val time: Long,val mode: RunMode,val right: Int,val scored: Int,val total: Int,val skill: Skill?)
data class CourseState(val guide: Guide, val profile: List<Competence>, val active: CourseRun?, val last: CourseRun?,
                       val reports: List<Report> = emptyList(),
                       val fieldRecords: Map<String,FieldRecord> = emptyMap()) {
    fun forField(id: String) = profile.filter { it.fieldId == id }
    fun skillRows(id: String): List<Competence> {
        val path = if (id.startsWith("fr-")) Packs.byField(id).content.fields.find { it.id == id }?.path else null
        return if (path == null) forField(id) else forField(id) + forField(de.luma.domain.A1Courses.story(path.topic))
    }
    fun covered(id: String) = skillRows(id).filter { it.stage > 0 }.map { it.skill }.distinct().size
}

/** One bounded candidate pool per level. Rewards are deliberately absent from the model. */
class CourseEngine(private val state: CourseState, private val today: Long,
                   private val grammar: Map<String, GrammarProgress> = emptyMap(),
                   private val interests: Int = 0, private val seed: Int = 0,
                   private val vocabulary: Map<String,UserProgress> = emptyMap()) {
    private val random = Random(seed)
    private val byKey = state.profile.associateBy { it.id }
    private val fields = state.guide.fields.associateBy { it.id }
    private val fav = Interest.selected(interests).map { it.name }
    private val recent = state.last?.cards.orEmpty().map { it.progressKey }.toSet()

    private fun priority(field: Outline, skill: Skill, record: Competence?): Double {
        val rule = if (skill == Skill.GRAMMAR) grammar[field.rule] else null
        val need = when {
            record == null -> 5.0
            record.dueDay <= today -> 8.0 + record.errors * 2.0 / record.attempts
            else -> 1.0 / (1 + record.stage)
        }
        return need + (if (field.interest in fav) .35 else 0.0) +
            (if (rule == null) 0.0 else if (rule.dueDay <= today) 1.0 else -.25) -
            (if (record?.id in recent) .5 else 0.0)
    }

    fun recommend(level: String, audio: Boolean = true): Outline? = fields.values.filter { it.level == level }.maxByOrNull { f ->
        val records = state.forField(f.id)
        val skills = Skill.entries.filter { audio || it != Skill.LISTEN }
        val open = skills.any { skill -> records.none { it.skill == skill && it.stage > 0 } }
        skills.maxOf { s -> priority(f,s,records.filter { it.skill == s }.minByOrNull { it.dueDay }) } +
            if (records.isNotEmpty() && open) .6 else 0.0
    }

    fun build(mode: RunMode, pool: List<Field>, skill: Skill? = null, audio: Boolean = true): CourseRun {
        require(pool.isNotEmpty() && pool.all { it.level == pool.first().level && it.id in fields })
        require((mode == RunMode.AREA || mode == RunMode.CHECK) == (skill != null))
        require(mode !in setOf(RunMode.FIELD,RunMode.MICRO,RunMode.FIELD_TEST) || pool.size == 1)
        require(audio || mode !in setOf(RunMode.DICTATION,RunMode.FINAL))
        if (mode == RunMode.CHAPTER) require(pool.size == 3 && pool.distinctBy { it.chapter }.size == 1)
        val plan = state.guide.plans
        val candidates = pool.map { it.reference() }.flatMap { f ->
            fun card(q: Item, word: String? = null) = Card(f.id, f.title,
                q.copy(choices = q.choices?.shuffled(random)), word)
            fun dictation(): Card {
                val previous = state.last?.cards?.find { it.fieldId == f.id }?.question?.context
                val sentence = f.words.filterNot { it.example == previous }.ifEmpty { f.words }.random(random).example
                return card(Item(Skill.LISTEN,TaskKind.DICTATION,"Schreibe den Satz genau auf.",
                    sentence,sentence,reason = "Großschreibung und Satzzeichen spielen hier keine Rolle."))
            }
            val authored = f.tasks.filter { skill == null || it.skill == skill }.map { card(it) }
            val exam = card(f.assessment)
            when (mode) {
                RunMode.PLACEMENT, RunMode.FINAL -> listOf(exam)
                RunMode.CHAPTER -> authored.filter { it.question.skill == Skill.GRAMMAR || it.question.skill == Skill.READ }
                RunMode.DICTATION -> listOf(dictation())
                RunMode.FIELD_TEST -> {
                    require(f.path != null)
                    val base = authored.filterNot { it.question.skill.personal || it.question.skill == exam.question.skill }
                    base + exam + f.path.wordTest(f,random)
                }
                RunMode.CHECK -> if (exam.question.skill == skill) listOf(exam) else authored
                else -> {
                    val extras = mutableListOf<Card>()
                    if (mode == RunMode.AREA && skill == Skill.VOCAB || mode == RunMode.REVIEW) {
                        f.words.forEach { w ->
                            val wrong = f.words.filterNot { it == w }.shuffled(random).take(2)
                            extras += card(Item(Skill.VOCAB, TaskKind.WORD,"Was bedeutet „${w.term}“?",
                                w.translation, w.example, listOf(w.translation) + wrong.map { it.translation },
                                "${w.term} · ${w.translation}"), w.term)
                        }
                    }
                    val listening = byKey["${f.id}/LISTEN"]
                    val advanced = (listening?.stage ?: 0) >= 1 && listening?.lastKind != "DICTATION"
                    if (skill == Skill.LISTEN || advanced && mode == RunMode.REVIEW) {
                        extras += dictation()
                    }
                    authored + extras
                }
            }
        }.filter { (audio || it.question.skill != Skill.LISTEN) &&
            (mode != RunMode.REVIEW || (byKey[it.progressKey]?.dueDay ?: Long.MAX_VALUE) <= today) }
        val ordered = when (mode) {
            RunMode.FIELD_TEST -> candidates.shuffled(random)
            RunMode.FIELD -> candidates
            RunMode.PLACEMENT, RunMode.FINAL -> {
                val shuffled = candidates.shuffled(random).sortedBy { it.progressKey in recent }
                val first = shuffled.distinctBy { it.question.skill }
                first + shuffled.filterNot { it in first }
            }
            RunMode.CHECK -> candidates.shuffled(random).sortedBy { it.progressKey in recent }
            else -> candidates.shuffled(random).sortedByDescending {
                val record = byKey[it.progressKey]
                val dictation = if (it.question.kind != TaskKind.DICTATION) 0.0
                    else if ((record?.stage ?: 0) > 0 && record?.lastKind != "DICTATION") .7 else -.4
                val word = it.word?.let { term -> vocabulary[term.lowercase()] }
                val wordNeed = if (word == null) 0.0 else if (word.dueDay <= today) .6 else -.3
                priority(fields.getValue(it.fieldId), it.question.skill,record) + dictation + wordNeed
            }.distinctBy { it.progressKey }
        }
        val limit = when (mode) {
            RunMode.FIELD_TEST -> candidates.size
            RunMode.FIELD -> 6
            RunMode.PLACEMENT -> plan.placement
            RunMode.FINAL -> plan.final
            RunMode.CHECK, RunMode.CHAPTER -> 6
            else -> plan.practice
        }
        require(ordered.isNotEmpty())
        if (mode == RunMode.FINAL || mode == RunMode.PLACEMENT) require(ordered.size >= limit)
        return CourseRun(mode,ordered.take(limit),plan.points)
    }
}
