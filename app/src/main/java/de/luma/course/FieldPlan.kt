package de.luma.course

import de.luma.domain.*
import de.luma.grammar.GrammarProgress
import kotlin.random.Random

/** Stable topic and step keys let the course use the same word histories as A1 training. */
data class FieldPlan(val topic: String, val band: Int, val steps: List<String>, val scenes: List<String>) {
    fun bank() = FrenchA1.topics.single { it.id == topic }

    // A separate word from each step. The stored question is checked against the same
    // bilingual example on resume. No substitutions across gender or inflection groups.
    fun wordTest(field: Field, random: Random): List<Card> {
        val groups = FrenchA1.load(bank()).groupBy { it.band }
        return groups.values.map { rows ->
            val w = rows.filterNot { it.sentence(0) in field.tasks.map { task -> task.context } }.random(random)
            val options = rows.filterNot { it == w || it.word.target in w.entry.synonyms.orEmpty() ||
                w.word.target in it.entry.synonyms.orEmpty() }.map { it.word.source }
                .filterNot { it == w.word.source }.distinct().shuffled(random).take(2)
            card(field,w,(options+w.word.source).shuffled(random))
        }
    }

    private fun card(field: Field, w: A1Word, options: List<String>) = Card(field.id,field.title,
        Item(Skill.VOCAB,TaskKind.WORD,"Was bedeutet „${w.word.target}“?",
            w.word.source,w.sentence(0),options,w.source(0)),w.word.target)

    fun validWord(field: Field, q: Card): Boolean {
        val options = q.question.choices ?: return false
        val rows = FrenchA1.load(bank())
        val w = rows.singleOrNull { it.word.target == q.word } ?: return false
        return options.distinct().size == 3 && options.size == 3 && w.word.source in options &&
            options.all { value -> rows.any { it.band == w.band && it.word.source == value } } &&
            card(field,w,options) == q
    }

    fun practice(step: Int, count: Int, random: Random, progress: Map<String,UserProgress>,
                 day: Long, adaptive: Adaptation, grammar: GrammarProgress?, audio: Boolean,
                 history: TaskHistory): List<Exercise> {
        require(step in 1..steps.size)
        val t = bank()
        val level = adaptive.level(topic,t.stats(progress),grammar)
        val all = FrenchA1.load(t)
        // Ten core expressions per step. Longer rounds add known expressions first.
        val core = all.filter { it.band == step }
        val extra = all.filter { it.band != step }.shuffled(random).sortedWith(
            compareBy<A1Word>({ if (it.word.id in progress) 0 else 1 }, { it.band }))
        val pool = core + extra.take((LessonLength.target(count)-core.size).coerceAtLeast(0))
        val difficulty = if (adaptive.pace == Pace.AUTO) level.coerceAtMost(step+1) else level
        return A1Generator(t,pool,random).generate(difficulty,progress,adaptive.topics[topic] ?: Evidence(),
            day,audio,count,history = history)
    }
}

data class FieldRecord(val id: String, val completed: Set<Int> = emptySet(),
                       val right: Int = 0, val scored: Int = 0, val total: Int = 0)

internal suspend fun CourseDao.updateRecord(fieldId: String, change: (FieldRecord) -> FieldRecord) {
    val key = Packs.byField(fieldId).key("progress/field/$fieldId")
    val old = part(key)?.let { json.fromJson(it,FieldRecord::class.java) } ?: FieldRecord(fieldId)
    put(CoursePart(key,json.toJson(change(old))))
}

data class FieldProgress(val learned: Int, val due: Int, val weak: List<String>,
                         val mastered: Int, val rules: List<String>, val attempted: Int)

fun Field.progress(words: Map<String,UserProgress>, grammar: Map<String,GrammarProgress>,
                   today: Long): FieldProgress {
    val topic = requireNotNull(path).bank()
    val stats = topic.stats(words)
    val rules = listOf(rule,topic.rule).distinct()
    return FieldProgress(stats.count { it.stage > 0 },stats.count { it.dueDay <= today },
        stats.filter { it.errors > 0 && it.stage < 3 }.sortedByDescending { it.errors }
            .take(3).map { it.wordId.substringAfter('/') },
        rules.count { (grammar[it]?.stage ?: 0) >= 3 },rules,stats.size)
}
