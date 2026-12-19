package de.luma.grammar

import de.luma.data.English
import de.luma.domain.*
import de.luma.course.*

/** A negative rule check alone never certifies a generated sentence. The bilingual
 * pair must also be licensed for this exact word, topic, slot and task format. */
object EnglishQuality : CourseQuality(ORIGINAL)
object FrenchQuality : CourseQuality("de-fr")

object ExerciseQuality {
    fun forLesson(id: String) = if (id.startsWith("de-fr-")) FrenchQuality else EnglishQuality
    fun checked(q: Exercise) = forLesson(q.word.lessonId).checked(q)
    fun checkedGrammar(q: GrammarExercise) =
        if (q.ruleId.startsWith("fr-")) FrenchQuality.checkedGrammar(q) else EnglishQuality.checkedGrammar(q)
}

open class CourseQuality internal constructor(private val course: String) {
    private val pack by lazy { Packs[course] }
    private val french = course == "de-fr"
    private val prefix = "$course-"

    private val catalog by lazy { if (french) pack.trainer() else English.catalog() }
    private val words by lazy { catalog.words.associateBy { it.id } }
    private val templates by lazy { catalog.templates.associateBy { it.id } }
    private val frames by lazy { catalog.lessons.associate { it.id to catalog.frames(it,4) } }
    private val decisions = LinkedHashMap<String,Boolean>()

    // Only curriculum text is cached. User input is checked separately.
    @Synchronized fun sound(text: String): Boolean {
        if (text.isBlank() || text.length > 400 || text.any { it in "{}[]*" } || "___" in text) return false
        return decisions.getOrPut(text) {
            if (decisions.size >= 512) decisions.remove(decisions.keys.first())
            val issue = if (french) FrenchGrammar.inspect(text) else GrammarEngine.inspect(text)
            issue?.category != Category.GRAMMAR && issue?.category != Category.SPELLING
        }
    }

    fun trustedTemplate(t: ExerciseTemplate) = templates[t.id] == t
    fun trustedWord(w: Vocabulary) = words[w.id] == w
    fun trustedRule(r: GrammarRule) = r in catalog.rules

    private fun topicOf(w: Vocabulary) = if (w.lessonId.startsWith("$course-a1-"))
        A1Courses.topics(pack.target).find { it.lesson == w.lessonId } else null
    private fun term(t: A1Topic,w: Vocabulary) = A1Courses.load(t).find { it.word.id == w.id }
    private fun reference(w: Vocabulary): Vocabulary? {
        val topic = topicOf(w) ?: return words[w.id]
        return term(topic,w)?.word
    }

    /** The eight inflected lesson groups use either bare mass nouns or bare plurals.
     * Other groups carry their own articles, prepositions and inflected forms. */
    fun compatible(w: Vocabulary, f: Frame): Boolean {
        if (!trustedWord(w) || f !in frames[w.lessonId].orEmpty()) return false
        if (french) return true // Closed bilingual phrase groups from the installed package.
        val group = w.lessonId.removePrefix(prefix)
        if (group !in setOf("drinks","food","animals","city","fruit","veg","clothes","read")) return true
        val parts = f.target.split(' ')
        if (parts.size != 3 || !EnglishMorphology.verbFits(parts[0],parts[1])) return false
        val permitted = when (parts[1]) {
            "drink","drinks" -> group == "drinks"
            "eat","eats" -> group in setOf("food","fruit","veg")
            "wear","wears" -> group == "clothes"
            "read","reads" -> group == "read"
            "see","sees","count","counts" -> group in setOf("city","animals")
            "buy","buys" -> group in setOf("fruit","veg","clothes","read")
            "like","likes" -> true
            else -> false
        }
        return permitted && EnglishMorphology.bareObject(w.target)
    }

    // A block binds a semantic field and part of speech to a pair of permitted slots.
    // In particular, "can" and infinitival "to" require the base, never the third person.
    private fun fitsSlot(row: A1Word, index: Int): Boolean {
        if (french) return FrenchGrammar.compatible(row,index)
        val slot = row.examples[index].target
        if ("{w}" !in slot) return slot.contains(row.entry.term, ignoreCase = true)
        val noun = row.part == "Nomen"
        val plural = row.entry.forms == "Plural" || row.entry.term.endsWith("s") ||
            row.entry.term in setOf("children","grandchildren")
        return when {
            row.part == "Verb" -> row.word.lessonId.endsWith("-verbs") &&
                slot.substringBefore("{w}").trimEnd().substringAfterLast(' ') in setOf("can","you","we","to") &&
                row.entry.term != row.entry.forms
            slot.startsWith("These ") || "often come" in slot -> noun && plural
            "hurts" in slot || slot.startsWith("My {w} lives") -> noun && row.entry.forms != "Plural"
            slot.startsWith("The ball is") -> row.part == "Präposition"
            " tickets." in slot || " euros" in slot -> row.part == "Zahl"
            else -> true
        }
    }

    fun approvedExample(row: A1Word,index: Int) = fitsSlot(row,index) && sound(row.sentence(index)) &&
        row.source(index).isNotBlank() && row.source(index).none { it in "{}*" }

    private fun GrammarExample.boundFor(translation: String): GrammarExample {
        fun find(values: List<String>) = values.firstOrNull { it in translation } ?: values.first()
        return bind(find(pack.names),find(pack.cities))
    }

    fun checkedGrammar(q: GrammarExercise): GrammarExercise {
        if (Packs.byField(q.ruleId) != pack) return q
        val rows = Packs.topic(q.ruleId).examples
        val e = q.example
        val clean = if (q.format == Format.TENSE) q.options.filterNot { it == e.wrong } else q.options
        val options = when (q.format) {
            Format.ORDER -> e.sentence.trimEnd('.', '?').replace(",", "").split(' ')
            Format.GAP -> listOf(e.target,e.mistake)
            Format.TENSE -> listOfNotNull(e.sentence,e.source)
            else -> emptyList()
        }
        if (rows.any { it.boundFor(e.german) == e } && sound(e.sentence) &&
            (e.source?.let(::sound) != false) && clean.sorted() == options.sorted() &&
            (q.format !in setOf(Format.TRANSFORM,Format.TENSE) || e.source != null))
            return if (clean == q.options) q else q.copy(options = clean)
        val safe = rows.map { it.bind(pack.names.first(),pack.cities.first()) }.first { sound(it.sentence) }
        return GrammarExercise(q.ruleId,safe,Format.FREE,emptyList())
    }

    private fun special(q: Exercise,t: A1Topic): Boolean {
        val info = q.info ?: return false
        if (info.repeatWord || info.topic != t.id || q.reverse || q.pairs.isNotEmpty()) return false
        if (!q.word.id.endsWith("#text") && info.audio != null) return false
        if (!q.word.id.endsWith("#reply") && info.alternatives.isNotEmpty()) return false
        return when (q.word.id) {
            t.lesson+"#grammar" -> {
                val rule = pack.topics.firstOrNull { it.id == info.rule } ?: return false
                if (!info.strict || rule.level != "A1" || q.options.size !in listOf(0,2)) return false
                rule.examples.any { e ->
                    val r = e.boundFor(q.prompt.substringAfterLast("\n"))
                    val fix = q.kind == Kind.SENTENCE && q.options.isEmpty() && info.title == "Korrigiere den ganzen Satz"
                    val gap = q.kind == Kind.GAP && q.options.toSet() == setOf(r.target,r.mistake)
                    (fix || gap) && q.solution == (if (fix) r.sentence else r.target) &&
                        q.prompt == (if (fix) r.wrong else r.render("___")) + "\n"+r.german && sound(r.sentence)
                }
            }
            t.lesson+"#reply" -> (q.kind == Kind.SENTENCE && q.options == t.distractors ||
                q.kind == Kind.CHOICE && q.options.sorted() == (t.distractors+q.solution).sorted()) &&
                q.prompt == t.prompt && q.solution in t.answers && sound(q.solution) &&
                info.alternatives.all { it in t.answers && sound(it) } && q.options.all { it in t.distractors || it == q.solution }
            t.lesson+"#text" -> q.kind == Kind.CHOICE && q.solution == t.answer && q.options.sorted() == t.choices.sorted() && sound(t.passage) &&
                (q.prompt in listOf(t.passage+"\n\n"+t.question,t.passage+"\n"+t.question) && info.audio == null ||
                    q.prompt == t.question && info.audio == t.passage)
            else -> false
        }
    }

    fun accepts(q: Exercise): Boolean {
        val w = q.word
        if (!w.lessonId.startsWith(prefix)) return false
        val t = topicOf(w)
        if (t != null && '#' in w.id) return special(q,t)
        val row = t?.let { term(it,w) }
        if (row != null) {
            if (w != row.word || q.info?.topic != t.id || row.entry.term != w.target) return false
        } else if (!trustedWord(w) || q.info != null) return false
        if (q.kind != Kind.CHOICE && (q.reverse || q.info?.audio != null)) return false
        if (q.kind !in listOf(Kind.WORD,Kind.SENTENCE) && !q.info?.alternatives.isNullOrEmpty()) return false
        if (q.kind == Kind.MATCH) return q.prompt.isEmpty() && w in q.pairs && q.options.size == 3 && q.pairs.size == 3 && q.pairs.all { it == reference(it) && it.lessonId.startsWith(prefix) } &&
            q.pairs.map { it.target }.toSet() == q.options.toSet() &&
            q.solution == q.pairs.joinToString("\n") { it.source+" – "+it.target }
        if (q.pairs.isNotEmpty()) return false
        if (q.kind in setOf(Kind.GAP,Kind.CHOICE) && (q.solution !in q.options ||
                q.options.size !in 2..4 || q.options.distinct().size != q.options.size)) return false
        if (q.kind in setOf(Kind.CHOICE,Kind.GAP,Kind.WORD) && q.options.isNotEmpty()) {
            val permitted = if (t == null) catalog.wordsFor(w.lessonId) else A1Courses.load(t).map { it.word }
            val subjectGap = q.kind == Kind.GAP && row == null && q.solution != w.target
            if (subjectGap) {
                val subjects = if (french) listOf("Je","Nous","Vous","J’ai","Nous avons","Tu as",
                    "J’habite","Nous habitons","Tu habites","J’achète","Nous achetons","Tu achètes")
                    else listOf("I","We","He","She","They","You")
                if (q.options.any { it !in subjects }) return false
            } else if (q.options.any { option -> option != q.solution && permitted.none {
                    option.equals(if (q.reverse) it.source else it.target,ignoreCase = q.kind == Kind.GAP) } }) return false
        }
        if (q.kind == Kind.CHOICE) return when {
            q.reverse -> q.solution == w.source && (q.prompt == w.target && q.info?.audio == null || q.prompt.isEmpty() && q.info?.audio == w.target)
            q.prompt == w.target && q.solution != w.target && row != null -> q.solution in row.entry.synonyms.orEmpty()
            else -> q.info?.audio == null && q.prompt == w.source && q.solution == w.target
        }
        if (q.kind == Kind.WORD || q.kind == Kind.SPEAK && q.solution == w.target)
            return q.prompt == w.source && q.solution == w.target &&
                q.info?.alternatives.orEmpty().all { it in row?.entry?.synonyms.orEmpty() }
        if (q.kind == Kind.LISTEN && row == null) return q.prompt.isEmpty() && q.solution == w.target
        if (q.kind != Kind.GAP && "\n\n" in q.prompt) return false
        val source = q.prompt.substringBefore("\n\n")
        val sentence = if (q.kind == Kind.GAP) {
            val text = q.prompt.substringAfter("\n\n","")
            if (text.split("____").size != 2) return false
            text.replace("____",q.solution)
        } else q.solution
        if (q.kind == Kind.ORDER && q.options.sorted() !=
            (if (row == null) sentence.trimEnd('?') else sentence).split(' ').sorted()) return false
        if (row != null) {
            val index = row.examples.indices.firstOrNull {
                row.source(it) == source && row.sentence(it) == sentence
            } ?: return false
            if (q.kind == Kind.GAP && row.gap(index) != (q.prompt.substringAfter("\n\n") to q.solution)) return false
            if (!q.info?.alternatives.orEmpty().all { it in row.variants(index) && sound(it) }) return false
            return approvedExample(row,index)
        }
        return frames[w.lessonId].orEmpty().any { frame -> compatible(w,frame) &&
            frame.sourceFor(w) == source && frame.targetFor(w) == sentence && sound(sentence) }
    }

    /** A stale or damaged exercise becomes a fixed bilingual word task. No user
     * history, lesson ID, XP, answer position or correction status changes. */
    fun checked(q: Exercise): Exercise {
        if (!q.word.lessonId.startsWith(prefix) || accepts(q)) return q
        val topic = topicOf(q.word)
        val word = reference(q.word) ?: topic?.let { A1Courses.load(it).first().word } ?: catalog.words.first()
        val info = topic?.let { TaskInfo(it.id,q.info?.level ?: 1,"Übersetze den Ausdruck",
            "Der Ausdruck beginnt mit „"+word.target.first()+"“.") }
        return Exercise(if (q.kind == Kind.SPEAK) Kind.SPEAK else Kind.WORD,word,word.source,word.target,
            correction = q.correction,info = info)
    }
}
