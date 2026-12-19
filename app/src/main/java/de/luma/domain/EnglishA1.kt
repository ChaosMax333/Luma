package de.luma.domain

import de.luma.course.wordKeys

import de.luma.course.*
import de.luma.grammar.*
import kotlin.random.Random

data class A1Topic(
    val id: String, val title: String, val rule: String, val scene: String, val passage: String,
    val question: String, val answer: String, val choices: List<String>, val reason: String,
    val prompt: String,val hint: String,val answers: List<String>,val distractors: List<String>
) {
    val french get() = id.startsWith("fr-")
    val lesson get() = if (french) "de-fr-a1-$id" else "de-en-a1-$id"
    val story get() = A1Courses.story(id)
    fun stats(progress: Map<String,UserProgress>) = progress.values.filter { it.wordId.startsWith("$lesson/") }
    fun testCard(audio: Boolean) = Card(story,title,Item(if (audio) Skill.LISTEN else Skill.READ,
        if (audio) TaskKind.AUDIO else TaskKind.TEXT,question,answer,passage,choices,reason))
}

data class A1Term(val term: String,val german: String,val forms: String?,val synonyms: List<String>?,
                  val alternatives: List<String>?,val antonyms: List<String>?,val example: String?,
                  val translation: String?,val other: String?,
                  val lemma: String? = null,val gender: String? = null,val article: String? = null,
                  val plural: String? = null,val conjugations: List<String>? = null,val mass: Boolean = false,
                  val sentenceAlternatives: List<List<String>>? = null)
data class A1Block(val pos: String,val en: String,val de: String,val more: String,val other: String,val words: List<A1Term>)
data class A1Word(val entry: A1Term,val word: Vocabulary,val part: String,val band: Int,
                  val examples: List<Frame>) {
    // Word synonyms cannot safely be substituted into an arbitrary sentence.
    fun variants(context: Int) = entry.sentenceAlternatives?.getOrNull(context).orEmpty()
    fun sentence(context: Int) = examples[context].targetFor(word)
    // Use the surface form in the authored sentence, including its initial case.
    fun gap(context: Int): Pair<String,String>? {
        val template = examples[context].target
        if ("{w}" in template) return template.replace("{w}","____") to word.target
        val start = template.indexOf(word.target,ignoreCase = true)
        if (start < 0) return null
        val end = start + word.target.length
        if (template.getOrNull(start-1)?.isLetterOrDigit() == true ||
            template.getOrNull(end)?.isLetterOrDigit() == true) return null
        return template.replaceRange(start,end,"____") to template.substring(start,end)
    }
    fun source(context: Int) = examples[context].source.replace("{w}",word.source)
        .replaceFirstChar { it.uppercase() }
}

/** The index contains the short texts. Only the requested topic's word blocks are decoded. */
object EnglishA1 {
    const val WORD_COUNT = 1000
    private fun read(id: String) = requireNotNull(javaClass.getResourceAsStream("/a1/$id-v1.json"))
        .bufferedReader().use { it.readText() }
    val topics by lazy {
        json.fromJson(read("index"),Array<A1Topic>::class.java).toList().also { all ->
            require(all.distinctBy { it.id }.size == all.size)
            all.forEach { t ->
                require(Library.byId[t.rule]?.level == "A1" && t.choices.distinct().size == 3 && t.answer in t.choices)
                require(t.answers.size >= 2 && t.passage.isNotBlank())
                require(t.distractors.distinct().size == 2 && t.answers.none { it in t.distractors })
            }
        }
    }

    // Bound the trusted reference cache to two topics, including during resume.
    private val cache = LinkedHashMap<String,List<A1Word>>()
    @Synchronized fun load(topic: A1Topic): List<A1Word> {
        require(topic in topics)
        return cache.getOrPut(topic.id) {
            if (cache.size == 2) cache.remove(cache.keys.first())
            decode(topic)
        }
    }
    private fun decode(topic: A1Topic): List<A1Word> {
        require(topic in topics)
        val blocks = json.fromJson(read(topic.id),Array<A1Block>::class.java)
        return blocks.flatMapIndexed { index,g ->
            require(g.words.size >= 3 && listOf(g.en,g.more,g.de,g.other).all { it.count { c -> c == '*' } == 1 })
            g.words.map { w ->
                require(w.term.isNotBlank() && w.german.isNotBlank())
                val v = Vocabulary(wordKeys["${topic.lesson}/${w.term.lowercase()}"],topic.lesson,w.german,w.term)
                fun frame(de: String,en: String) = Frame(de.replace("*","{w}"),en.replace("*","{w}"))
                A1Word(w,v,g.pos,index+1,listOf(frame(w.translation ?: g.de,w.example ?: g.en),
                    frame(w.other ?: g.other,g.more)))
            }
        }.also { list -> require(list.distinctBy { it.word.id }.size == list.size) }
    }
}

enum class ActivityType {
    PICK, REVERSE, PAIR, WORD, GAP, ORDER, WRITE, LISTEN, DICTATE, READ, HEAR, GUIDED, REPLY, FIX, FORM, SYNONYM
}

/** A second exercise generator using the same Exercise, Session, tracking and audio contracts. */
class A1Generator(val topic: A1Topic,val rows: List<A1Word>,private val random: Random = Random.Default) {
    private val id = topic.lesson
    private val pack = Packs.byLesson(id)
    private val rule = Packs.topic(topic.rule)

    fun make(type: ActivityType,row: A1Word,band: Int,context: Int, pool: List<A1Word> = rows): Exercise {
        val w = row.word
        val approved = A1Courses.load(topic)
        if (row !in approved || context !in row.examples.indices)
            return ExerciseQuality.checked(Exercise(Kind.WORD,approved.first().word,"",""))
        val sentence = row.sentence(context)
        val source = row.source(context)
        val alternatives = row.entry.synonyms.orEmpty()
        val others = (if (type == ActivityType.GAP) approved else pool).filter { it.word.id != w.id && it.word.source != w.source && it.word.target !in alternatives &&
            (type != ActivityType.GAP || it.band == row.band && it.part == row.part) && it in approved }
            .shuffled(random).sortedBy { it.band != row.band }.distinctBy { it.word.source }.take(3)
        val words = (others.map { it.word } + w).shuffled(random)
        val options = words.map { it.target }
        fun info(title: String,hint: String,skill: Skill = Skill.VOCAB) = TaskInfo(topic.id,band,title,hint,skill)
        val clue = "${row.part} · Das erste Zeichen ist „${w.target.first()}“. Thema: ${topic.title}."
        fun special(key: String) = Vocabulary("$id#$key",id,topic.title,key)
        val generated = when (type) {
            ActivityType.PICK -> Exercise(Kind.CHOICE,w,w.source,w.target,options,
                info = info(if (topic.french) "Wähle den französischen Ausdruck" else "Wähle den englischen Ausdruck",clue))
            ActivityType.REVERSE -> Exercise(Kind.CHOICE,w,w.target,w.source,words.map { it.source },reverse = true,
                info = info("Was bedeutet das auf Deutsch?","${row.part} · Achte auf „${w.source.first()}…“."))
            ActivityType.PAIR -> {
                val set = (others.take(2).map { it.word } + w).shuffled(random)
                Exercise(Kind.MATCH,w,"",set.joinToString("\n") { "${it.source} – ${it.target}" },
                    set.map { it.target }.shuffled(random),set,info = info("Finde die Paare",
                        "Beginne mit „${w.source}“. Der Ausdruck beginnt mit ${w.target.first()}."))
            }
            ActivityType.WORD -> Exercise(Kind.WORD,w,w.source,w.target,options,
                info = info("Übersetze den Ausdruck",clue).copy(alternatives = alternatives))
            ActivityType.GAP -> {
                val (masked,key) = row.gap(context)
                    ?: return make(ActivityType.WORD,row,band,context,pool)
                val choices = options.map { option ->
                    when {
                        option == w.target -> key
                        masked.startsWith("____") -> option.replaceFirstChar { it.uppercase() }
                        key != w.target && !option.startsWith("I ") && !option.startsWith("I'") ->
                            option.replaceFirstChar { it.lowercase() }
                        else -> option
                    }
                }
                Exercise(Kind.GAP,w,source+"\n\n"+masked,key,choices,
                    info = info("Vervollständige den Satz",clue))
            }
            ActivityType.ORDER -> {
                val parts = sentence.split(' ')
                val mixed = parts.shuffled(random)
                Exercise(Kind.ORDER,w,source,sentence,if (mixed == parts) parts.reversed() else mixed,
                    info = info("Ordne die Satzteile","Beginne mit „${parts.first()}“. " + rule.hint, Skill.WRITE))
            }
            ActivityType.WRITE -> Exercise(Kind.SENTENCE,w,source,sentence,
                info = info("Schreibe den Satz auf "+pack.name,rule.hint,Skill.WRITE).copy(
                    alternatives = row.variants(context)))
            ActivityType.LISTEN -> Exercise(Kind.CHOICE,w,"",w.source,words.map { it.source },reverse = true,
                info = info("Was hörst du?","Höre noch einmal langsam zu. Achte auf den Anfang.",Skill.LISTEN)
                    .copy(audio = w.target))
            ActivityType.DICTATE -> Exercise(Kind.LISTEN,w,source,sentence,
                info = info("Diktat · Schreibe den Satz auf","Höre in Abschnitten. Der Satz beginnt mit „${sentence.substringBefore(' ')}“.",Skill.LISTEN))
            ActivityType.READ, ActivityType.HEAR -> {
                val listen = type == ActivityType.HEAR
                Exercise(Kind.CHOICE,special("text"),if (listen) topic.question else topic.passage+"\n\n"+topic.question,
                    topic.answer,topic.choices.shuffled(random),info = info(if (listen) "Hörverständnis" else "Leseverständnis",
                        "Suche die Information zur Frage. Achte auf Orts- und Zeitangaben sowie Verneinungen.",
                        if (listen) Skill.LISTEN else Skill.READ).copy(audio = topic.passage.takeIf { listen },repeatWord = false))
            }
            ActivityType.GUIDED -> {
                val answer = topic.answers.random(random)
                Exercise(Kind.CHOICE,special("reply"),topic.prompt,answer,(topic.distractors+answer).shuffled(random),
                    info = info("Wie antwortest du?",topic.hint,Skill.READ)
                        .copy(dialogue = topic.scene,repeatWord = false))
            }
            ActivityType.REPLY -> Exercise(Kind.SENTENCE,special("reply"),topic.prompt,topic.answers.first(),topic.distractors,
                info = info("Deine Antwort",topic.hint,Skill.WRITE).copy(alternatives = topic.answers.drop(1),
                    dialogue = topic.scene,repeatWord = false))
            ActivityType.FIX, ActivityType.FORM -> {
                val targetRule = if (band == 4 && type == ActivityType.FORM)
                    pack.topics.filter { it.level == "A1" && it != rule }.random(random) else rule
                val r = targetRule.examples.random(random).bind(pack.names.random(random),pack.cities.random(random))
                val fix = type == ActivityType.FIX
                val prompt = if (fix) r.wrong else r.render("___")
                Exercise(if (fix) Kind.SENTENCE else Kind.GAP,special("grammar"),prompt+"\n"+r.german,
                    if (fix) r.sentence else r.target,if (fix) emptyList() else listOf(r.target,r.mistake).shuffled(random),
                    info = info(if (fix) "Korrigiere den ganzen Satz" else "Wähle die passende Form",targetRule.hint,Skill.GRAMMAR)
                        .copy(strict = true,rule = targetRule.id,repeatWord = false))
            }
            ActivityType.SYNONYM -> {
                val key = alternatives.random(random)
                Exercise(Kind.CHOICE,w,w.target,key,(others.map { it.word.target }+key).shuffled(random),
                    info = info("Welcher Ausdruck bedeutet hier dasselbe?",w.source))
            }
        }
        return ExerciseQuality.checked(generated)
    }

    fun generate(level: Int,progress: Map<String,UserProgress>,evidence: Evidence,day: Long,
                 audio: Boolean,count: Int,reviewOnly: Boolean = false,
                 history: TaskHistory = TaskHistory(), speaking: Boolean = false): List<Exercise> {
        require(level in 1..4 && count > 0)
        val byId = rows.associateBy { it.word.id }
        val eligible = rows.filter { !reviewOnly || it.word.id in progress }
        val selected = selectTerms(eligible.map { it.word },LessonLength.target(count),progress,day,random,
            priority = { if (it.id in progress) 0 else (byId.getValue(it.id).band-level).coerceAtLeast(0) })
        val words = if (history.previous == null) selected else selected + eligible
            .filter { it.band <= level || it.word.id in progress }.map { it.word }.filterNot { it in selected }.shuffled(random)
        val pool = words.take(10.coerceAtLeast(selected.size)).map { byId.getValue(it.id) }
        val planner = LessonPlanner(count,level,audio,random,progress,day,history,
            speaking = speaking,a1 = true,reviewOnly = reviewOnly,evidence = evidence)
        return planner.build(words) { type,w ->
            val row = byId.getValue(w.id)
            val first = progress[w.id]?.attempts?.rem(2) ?: if (level >= 3) 1 else 0
            if (speaking) {
                val contexts = if (type == ActivityType.WRITE) sequenceOf(first,1-first) else sequenceOf(first)
                return@build contexts.map { i ->
                    val base = make(type,row,level,i,pool)
                    val info = requireNotNull(base.info)
                    ExerciseQuality.checked(base.copy(kind = Kind.SPEAK,options = emptyList(),
                        info = info.copy(title = "Sprich den Ausdruck nach",skill = Skill.SPEAK,alternatives = emptyList(),
                            hint = "Höre das Beispiel an und wiederhole es in deinem Tempo.")))
                }
            }
            when {
                type == ActivityType.SYNONYM && row.entry.synonyms.isNullOrEmpty() -> emptySequence()
                type in listOf(ActivityType.GAP,ActivityType.WRITE,ActivityType.ORDER,ActivityType.DICTATE) ->
                    sequenceOf(first,1-first).map { make(type,row,level,it,pool) }
                else -> sequenceOf(make(type,row,level,first,pool))
            }
        }
    }
}
