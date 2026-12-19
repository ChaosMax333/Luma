package de.luma.domain

import kotlin.random.Random
import de.luma.grammar.*

enum class Kind { CHOICE, WORD, SENTENCE, GAP, ORDER, MATCH, LISTEN, SPEAK }

data class Exercise(
    val kind: Kind,
    val word: Vocabulary,
    val prompt: String,
    val solution: String,
    val options: List<String> = emptyList(),
    val pairs: List<Vocabulary> = emptyList(),
    val correction: Boolean = false,
    val reverse: Boolean = false,
    val info: TaskInfo? = null
) {
    private val grammar get() = validatorFor(de.luma.course.Packs.byLesson(word.lessonId).target)

    fun assessment(input: String): Assessment? = if (grammar === FrenchGrammar &&
        (kind == Kind.SENTENCE || kind == Kind.WORD)) FrenchAnswers.assess(this,input)
    else if (grammar === GrammarEngine &&
        (kind == Kind.SENTENCE || kind == Kind.WORD)) EnglishAnswers.assess(this,input) else when (kind) {
        Kind.SENTENCE -> grammar.assess(input.trim(), listOf(solution))
        Kind.WORD -> {
            val result = grammar.assess(input.trim(), listOf(solution))
            if (result.correct == null && !input.trim().contains(' ')) result.copy(correct = false) else result
        }
        else -> null
    }

    fun evaluate(input: String, matches: Map<String, String> = emptyMap()): Map<String, Boolean> =
        if (kind == Kind.MATCH) pairs.associate { it.id to (matches[it.id] == it.target) }
        else if (kind in setOf(Kind.SENTENCE,Kind.WORD))
            mapOf(word.id to (assessment(input)?.correct == true))
        else mapOf(word.id to (assessment(input)?.correct ?: if (grammar === FrenchGrammar)
            FrenchGrammar.canonical(input) == FrenchGrammar.canonical(solution) else normalize(input) == normalize(solution)))

    fun silent() = when {
        kind == Kind.LISTEN && info != null && info.title == "Diktat · Schreibe den Satz auf" -> copy(kind = Kind.SENTENCE, prompt = prompt.ifEmpty { word.source },
            info = info.copy(title = "Übersetze den Satz", skill = de.luma.course.Skill.WRITE, strict = false))
        kind == Kind.LISTEN -> copy(kind = Kind.WORD, prompt = word.source)
        info?.audio != null && info.repeatWord -> copy(prompt = word.target,info = info.copy(
            title = "Was bedeutet das auf Deutsch?",skill = de.luma.course.Skill.VOCAB,audio = null))
        info?.audio != null -> copy(prompt = info.audio + "\n" + prompt,
            info = info.copy(audio = null,skill = de.luma.course.Skill.READ,title = "Lesen"))
        else -> this
    }

    fun written() = if (kind == Kind.SPEAK)
        copy(kind = if (solution == word.target) Kind.WORD else Kind.SENTENCE,
            info = info?.copy(skill = de.luma.course.Skill.WRITE,title = "Übersetze den Ausdruck",
                hint = "Der Ausdruck beginnt mit „${solution.first()}“."))
    else this
}

internal fun normalize(text: String) = text.trim().trimEnd('.', '!', '?').trim()
    .lowercase().replace(Regex("\\s+"), " ")

class ExerciseEngine(private val catalog: Catalog, private val random: Random = Random.Default, interests: Int = 0) {
    private val preferred = catalog.lessons.filter { lesson ->
        Interest.selected(interests).any { it.fits(lesson.unitId, lesson.id) }
    }.map { it.id }.toSet()

    init {
        catalog.lessons.forEach { lesson ->
            val group = catalog.wordsFor(lesson.id)
            require(group.size >= 4 && group.map { normalize(it.source) }.distinct().size == group.size)
            require(group.map { normalize(it.target) }.distinct().size == group.size)
            require(group.all { it.source.isNotBlank() && it.target.isNotBlank() })
            require(catalog.frames(lesson, lesson.difficulty).isNotEmpty())
            val rules = catalog.rules.filter { it.courseId == catalog.courseFor(lesson) }
            require(rules.any { it.difficulty == 1 })
            val patterns = catalog.templates.filter { it.lessonId == lesson.id }
            require(patterns.isNotEmpty())
            if (patterns.none { it.form == "phrase" }) {
                rules.forEach { rule -> require(patterns.any { it.form == rule.form }) }
            }
            patterns.forEach { template ->
                require(template.validSlots()) { "Invalid template ${template.id}" }
            }
        }
    }

    fun generate(
        pool: List<Vocabulary>, progress: Map<String, UserProgress>, today: Long, audio: Boolean,
        speaking: Boolean = false, count: Int = LessonLength.STANDARD.default,
        history: TaskHistory = TaskHistory(), level: Int = 0, expand: Boolean = true
    ): List<Exercise> {
        require(count > 0)
        if (pool.isEmpty()) return emptyList()
        val key = pool.first().lessonId
        val target = LessonLength.target(count)
        fun approved(w: Vocabulary) = ExerciseQuality.forLesson(w.lessonId).trustedWord(w)
        val candidates = (if (expand && pool.size < target && pool == catalog.wordsFor(key))
            catalog.lessonWords(key,count,progress,today) else pool).filter(::approved)
        val selected = selectTerms(candidates,target,progress,today,random,interest = { it.lessonId in preferred })
        val words = if (history.previous == null) selected else selected + (candidates - selected.toSet()).shuffled(random)
        val band = if (level in 1..4) level else when {
            selected.count { (progress[it.id]?.stage ?: 0) >= 2 } >= 3 -> 3
            selected.any { (progress[it.id]?.stage ?: 0) > 0 } -> 2
            else -> 1
        }
        val frames = mutableMapOf<String,List<Frame>>()
        fun contextsFor(w: Vocabulary) = frames.getOrPut(w.id) {
            val lesson = catalog.lessons.first { it.id == w.lessonId }
            val difficulty = when {
                band == 1 -> 1
                band >= 3 && (level >= 3 || (progress[w.id]?.stage ?: 0) >= 2) -> maxOf(2,lesson.difficulty)
                else -> lesson.difficulty
            }
            catalog.frames(lesson,difficulty).filter {
                ExerciseQuality.forLesson(w.lessonId).compatible(w,it)
            }.shuffled(random)
        }
        val planner = LessonPlanner(count,band,audio,random,progress,today,history,speaking)
        return planner.build(words) { type,w ->
            val same = catalog.wordsFor(w.lessonId).filter { it.id != w.id && approved(it) }
            val contexts = contextsFor(w)
            fun options() = (same.shuffled(random).take(3).map { it.target } + w.target).shuffled(random)
            when (type) {
                ActivityType.PICK -> sequenceOf(Exercise(Kind.CHOICE,w,w.source,w.target,options()))
                ActivityType.REVERSE -> sequenceOf(Exercise(Kind.CHOICE,w,w.target,w.source,
                    (same.shuffled(random).take(3).map { it.source } + w.source).shuffled(random),reverse = true))
                ActivityType.WORD -> sequenceOf(Exercise(if (speaking) Kind.SPEAK else Kind.WORD,w,w.source,w.target))
                ActivityType.LISTEN -> sequenceOf(Exercise(Kind.LISTEN,w,"",w.target))
                ActivityType.PAIR -> {
                    val others = words.asSequence().filter { it.id != w.id && it.source != w.source && it.target != w.target }
                        .take(12).toList()
                        .distinctBy { it.source }.distinctBy { it.target }.shuffled(random)
                    others.asSequence().flatMapIndexed { i,a -> others.drop(i+1).asSequence().map { b ->
                        val pairs = listOf(w,a,b).shuffled(random)
                        Exercise(Kind.MATCH,w,"",pairs.joinToString("\n") { it.source+" – "+it.target },
                            shuffled(pairs.map { it.target }),pairs)
                    } }
                }
                else -> contexts.asSequence().mapNotNull { frame ->
                    val source = frame.sourceFor(w)
                    val targetText = frame.targetFor(w)
                    when (type) {
                        ActivityType.GAP -> Exercise(Kind.GAP,w,source+"\n\n"+frame.target.replace("{w}","____"),w.target,options())
                        ActivityType.ORDER -> Exercise(Kind.ORDER,w,source,targetText,shuffled(targetText.trimEnd('?').split(' ')))
                        ActivityType.WRITE -> Exercise(if (speaking) Kind.SPEAK else Kind.SENTENCE,w,source,targetText)
                        ActivityType.FORM -> grammarGap(w,source,frame)
                        else -> null
                    }
                }
            }.map(ExerciseQuality::checked)
        }
    }

    private fun grammarGap(word: Vocabulary, source: String, frame: Frame): Exercise? {
        val sentence = frame.targetFor(word)
        val first = sentence.substringBefore(' ')
        val choices = when (first) {
            "I","We","He","She","You","They" -> listOf(first,"We","He","I").distinct()
            "Je","Nous" -> listOf("Je","Nous","Vous")
            "J’ai","J’habite","J’achète" -> when (first) {
                "J’ai" -> listOf(first,"Nous avons","Tu as")
                "J’habite" -> listOf(first,"Nous habitons","Tu habites")
                else -> listOf(first,"Nous achetons","Tu achètes")
            }
            else -> return null
        }
        return Exercise(Kind.GAP,word,source+"\n\n____ "+sentence.substringAfter(' '),first,choices.shuffled(random))
    }

    private fun shuffled(parts: List<String>): List<String> =
        parts.shuffled(random).takeUnless { it == parts } ?: (parts.drop(1) + parts.first())
}
