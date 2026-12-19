package de.luma.grammar

enum class Category(val label: String) {
    GRAMMAR("Grammatik"), SPELLING("Rechtschreibung"), PUNCTUATION("Zeichensetzung"), STYLE("Stil")
}

data class GrammarError(val category: Category, val start: Int, val end: Int, val correction: String,
                        val explanation: String, val ruleId: String? = null)
data class Assessment(val correct: Boolean?, val issue: GrammarError? = null, val understood: Boolean = false) {
    val verdict get() = when {
        correct == null -> Verdict.UNKNOWN
        !correct -> Verdict.INCORRECT
        understood -> Verdict.UNDERSTOOD
        else -> Verdict.CORRECT
    }
}

/** A local model adapter can implement this contract. Null means abstain, never a failed attempt. */
fun interface GrammarValidator {
    fun assess(input: String, alternatives: List<String>): Assessment
}

object GrammarEngine : GrammarValidator {
    private val spaces = Regex("\\s+")
    private val contractions = mapOf(
        "i'm" to "i am", "we're" to "we are", "they're" to "they are", "you're" to "you are",
        "he's" to "he is", "she's" to "she is", "it's" to "it is", "i'd" to "i would",
        "i've" to "i have", "we've" to "we have", "they've" to "they have",
        "i'll" to "i will", "we'll" to "we will", "he'll" to "he will", "she'll" to "she will",
        "don't" to "do not", "doesn't" to "does not", "didn't" to "did not", "won't" to "will not",
        "isn't" to "is not", "aren't" to "are not", "can't" to "cannot", "can not" to "cannot",
        "colour" to "color", "favourite" to "favorite", "centre" to "center", "theatre" to "theater",
        "neighbour" to "neighbor", "travelling" to "traveling", "maths" to "math", "yoghurt" to "yogurt",
        "recognise" to "recognize", "a flat" to "an apartment", "flat" to "apartment", "at the weekend" to "on the weekend",
        "bicycle" to "bike", "café" to "cafe", "movie theater" to "cinema", "film" to "movie",
        "railway station" to "station", "train station" to "station", "a train station" to "a station",
        "have got" to "have", "has got" to "has", "than i am" to "than me",
        "works at a restaurant" to "works in a restaurant", "work at a restaurant" to "work in a restaurant",
        "i would love" to "i would like", "could i have" to "can i have", "may i have" to "can i have",
        "could you" to "can you", "i'd like" to "i would like", "every monday" to "on mondays"
    )
    private val time = Regex("^(yesterday|tomorrow|last week|every day|every week|on sundays|on mondays|at six|at noon|tonight) (.+)$")
    private val namedSubject = "(?:he|she|it|" + Library.names.joinToString("|") { it.lowercase() } + ")"
    private val contractedSubject = Regex("^($namedSubject)'s (.+)$")
    private val contractedWill = Regex("^($namedSubject|they|you)'ll (.+)$")
    private val perfectForms = setOf("got", "finished", "written", "seen", "eaten", "gone", "bought")
    private val progressiveTime = Regex(" (?:right now|at the moment|now)$")
    private val progressive = Regex("^(?:i am|we are|they are|you are|$namedSubject is) [a-z]+ing\\b")
    fun canonical(text: String): String {
        var key = text.lowercase().replace('’', '\'').replace(Regex("[,!.?]+"), " ")
            .replace(spaces, " ").trim().removePrefix("please ").removeSuffix(" please")
        contractedSubject.matchEntire(key)?.let { match ->
            val (subject, rest) = match.destructured
            val auxiliary = if (rest.substringBefore(" ") in perfectForms) "has" else "is"
            key = "$subject $auxiliary $rest"
        }
        contractedWill.matchEntire(key)?.let { key = it.groupValues[1] + " will " + it.groupValues[2] }
        for ((a,b) in contractions) key = " $key ".replace(" $a ", " $b ").trim()
        if (progressive.containsMatchIn(key)) key = key.replace(progressiveTime, "")
        return time.matchEntire(key)?.let { it.groupValues[2] + " " + it.groupValues[1] } ?: key
    }

    private class Pattern(val id: String?, expression: String, val replacement: String,
                          val reason: String, val category: Category) {
        val regex = Regex(expression, RegexOption.IGNORE_CASE)
        fun check(text: String): GrammarError? {
            val result = regex.find(text) ?: return null
            val span = result.groups[1]!!
            var fixed = replacement
            result.groupValues.forEachIndexed { index, value -> fixed = fixed.replace("%$index", value) }
            if (span.value.first().isUpperCase()) fixed = fixed.replaceFirstChar { it.uppercase() }
            val corrected = text.replaceRange(span.range, fixed)
            return GrammarError(category, span.range.first, span.range.last + 1, corrected,
                reason.ifBlank { Library.byId.getValue(checkNotNull(id)).rule }, id)
        }
    }

    private val checks = buildList {
        fun rule(id: String, regex: String, correction: String, reason: String = "") {
            add(Pattern(id, regex, correction, reason, Category.GRAMMAR))
        }
        val singular = "(?:he|she|it|" + Library.names.joinToString("|") + ")"
        rule("preposition","\\b(?:go|goes|went|going|come|came) (to home)\\b","home")
        rule("preposition","\\b(?:listen|listens|listened) (music)\\b","to music")
        rule("preposition","\\b(?:arrive|arrives|arrived) (to) the (?:station|airport)\\b","at")
        rule("preposition","\\b(?:go|goes|went) (school)\\b","to school")
        rule("present","^i (am (go|work|play|cook|help|eat|drink|study))\\b","%2","Im Simple Present brauchst du hier nur das Verb.")
        rule("be", "^(?:hi[,!]?[ ]+|hello[,!]?[ ]+)?i (from) (?=germany|canada)", "am from", "Zur Herkunft sagst du I am from oder I come from.")
        val verbs = "work|play|like|want|need|know|eat|drink|live|visit|run|read|help|call|buy|see|swim|speak|love|walk|travel|wait|drive|write|cook|agree|count|arrive|wear|take|make|give|come|get"
        rule("negative","\\b(?:does not|doesn['’]t|did not|didn['’]t) (goes|went)\\b","go")
        rule("negative","\\b(?:does not|doesn['’]t|did not|didn['’]t) (has)\\b","have")
        rule("negative", "\\b$singular (do not|don['’]t)\\b", "does not")
        rule("negative", "\\b(?:we|i|you|they) (does not|doesn['’]t)\\b", "do not")
        rule("negative", "\\b$singular (not) (?=(?:$verbs)\\b)", "does not")
        rule("negative", "\\b(?:i|we|you|they) (not) (?=(?:$verbs)\\b)", "do not")
        rule("negative", "\\b(?:does|do|did)(?: not|n['’]t| $singular)? (($verbs)s)\\b","%2",
            "Nach do, does oder did folgt die Grundform.")
        rule("negative", "\\b(?:did|did not|didn['’]t) (went)\\b","go","Nach did steht die Grundform go.")
        rule("modal", "\\b(?:can|must|should|could|would|will|may)(?: i| you| $singular)? ((?:to )?($verbs)s|to ($verbs|go|be|have))\\b","%2%3",
            "Nach dem Modalverb steht die Grundform ohne to.")
        rule("modal", "\\b(?:can|could) i (has)\\b","have")
        rule("modal", "\\bwould (liking)\\b","like")
        rule("pronoun","^(me) (?=like|want|need|work|am|have|play)\\b","I")
        rule("pronoun","^(him) (?=(?:works|likes|is|has|plays|wants)\\b)","He")
        rule("pronoun","^(her) (?=(?:is|has|wants)\\b)","She")
        rule("pronoun","^(us) (?=(?:like|are|have|play)\\b)","We")
        rule("pronoun","^(them) (?=(?:like|are|have|play)\\b)","They")
        for ((bad, good) in mapOf("he" to "him","she" to "her","they" to "them","i" to "me","we" to "us"))
            rule("pronoun","\\b(?:help|know|visit|see|like|call)s? ($bad)(?=[.!?]*$)",good)
        rule("article","\\b(a) (?=(?:apple|egg|orange|hour|umbrella|interesting|old|airport|elephant|ice cream)\\b)","an")
        rule("article","\\b(an) (?=(?:coffee|tea|book|banana|car|ticket|university|restaurant|dog|hotel|house|bike|sandwich|door)\\b)","a")
        rule("article","\\b(?:is|am|was|works as) (teacher|doctor|student|waiter|nurse|driver)\\b","a %1")
        rule("article","\\b(?:have|has|want|needs?|like|buy|bought|in) (book|car|ticket|bike|restaurant|sandwich|dog)(?=[.!?]*$)","a %1")
        rule("article","\\b(?:have|has|want|needs?|like|buy|bought) (apple|orange|egg)(?=[.!?]*$)","an %1")
        for ((bad, good) in mapOf("childs" to "children","childrens" to "children","mans" to "men","womans" to "women","mouses" to "mice","foots" to "feet","boxs" to "boxes","citys" to "cities"))
            rule("plural","\\b($bad)\\b",good)
        rule("plural","\\b(?:two|three|four|five|many|[2-9]) (book|dog|car|apple|ticket|cat|friend)\\b(?! (?:drivers|tickets|shops|stores|owners|trees|parks)\\b)","%1s")
        rule("plural","\\b(?:two|three|four|five|many|[2-9]) (child)\\b","children")
        rule("order","\\b((i|we|they|you) (coffee|tea|music|apples|tennis|water) (like|drink|play|want|love))\\b",
            "%2 %4 %3","Im Aussagesatz steht das Verb vor dem Objekt.")
        rule("order","^(where (you|they|we) live)(?=[?!.]*$)","Where do %2 live")
        rule("order","^(where (the station|the hotel|the museum) is)(?=[?!.]*$)","Where is %2")
        rule("order","\\b((he|she|it) (music|tennis|coffee) (likes|plays|drinks))\\b","%2 %4 %3")
        rule("continuous","^$singular (working|reading|playing|cooking|running|writing|going)\\b","is %1",
            "Hier fehlt is vor der Verlaufsform.")
        rule("continuous","^(?:we|they|you) (working|reading|playing|cooking|running|writing|going)\\b","are %1")
        rule("continuous","^I (working|reading|playing|cooking|running|writing|going)\\b","am %1")
        rule("present","\\bi (am (want|agree))\\b","%2","Bei want und agree brauchst du kein zusätzliches am.")
        rule("be","\\bi (is|are)\\b","am","Zu I gehört am.")
        rule("be","\\b$singular (are)\\b","is","Zu einem einzelnen Subjekt gehört hier is.")
        rule("be","\\b(?:we|they|you) (is)\\b","are","Hier brauchst du are.")
        rule("present","\\b(?:we|they|you|i) (has)\\b","have","Hier brauchst du have.")
        rule("have","\\b(?:does|did|can|could|will) $singular (has)\\b","have")
        rule("present","^$singular (have)\\b","has","Bei he, she oder it wird have zu has.")
        rule("pastcontinuous","\\b(?:we|they|you) (was) (?=\\w+ing\\b)","were")
        rule("pastcontinuous","^$singular (were) (?=\\w+ing\\b)","was")
        for ((bad, good) in mapOf("goed" to "went","buyed" to "bought","eated" to "ate","writed" to "wrote"))
            rule("irregular","\\b($bad)\\b",good)
        for ((bad, good) in mapOf("went" to "gone","saw" to "seen","wrote" to "written","ate" to "eaten","did" to "done"))
            rule("perfect","\\b(?:have|has|had) ($bad)\\b",good)
        rule("past","\\b((?:have|has) (?:gone|went))(?= [^.!?]*yesterday\\b)","went","Mit yesterday steht hier das Simple Past.")
        rule("past","\\b(?:i|we|they|you|$singular) (go|goes)(?= [^.!?]*yesterday\\b)","went")
        rule("past","\\b(?:i|we|they|you|$singular) ((work|play|visit|walk)s?)(?= [^.!?]*yesterday\\b)","%2ed")
        rule("present","^(?:i|you|we|they) (($verbs)s)\\b","%2","Bei I, you, we und they steht das Verb ohne -s.")
        rule("order","^(where (he|she|it) live)(?=[?!.]*$)","Where does %2 live")
        rule("order","^(where (he|she|it) lives)(?=[?!.]*$)","Where does %2 live")
        rule("plural","\\b(tooths)\\b","teeth")
        rule("plural","\\b(gooses)\\b","geese")
        rule("irregular","\\b(drinked)\\b","drank")
        rule("irregular","\\b(taked)\\b","took")
        rule("irregular","\\b(seed)(?= (?:him|her|them|it) yesterday)","saw")
        rule("order","\\b(i have no idea (his|her) name)(?=[?!.]*$)","I have no idea what %2 name is")
        rule("present","^$singular (go|do|watch|teach)\\b","%1es")
        rule("present","^$singular (study)\\b","studies")
        rule("present","^$singular ($verbs)\\b","%1s")
        for ((bad, good) in mapOf("teh" to "the","restarant" to "restaurant","restaraunt" to "restaurant",
            "coffe" to "coffee","recieve" to "receive","becouse" to "because","freind" to "friend","englih" to "English",
            "tommorow" to "tomorrow","alot" to "a lot","writting" to "writing","adress" to "address")) {
            add(Pattern(null,"\\b($bad)\\b",good,"So schreibt man „$good“.", Category.SPELLING))
        }
        add(Pattern(null,"^((?:where is|do you|does \\w+|can i|could you|would you) [^?!.]+)[.]?$","%1?",
            "Eine direkte Frage endet mit einem Fragezeichen.", Category.PUNCTUATION))
        add(Pattern(null,"(!!+)","!","Ein Ausrufezeichen genügt.", Category.PUNCTUATION))
        add(Pattern(null,"^(i want) ","I would like","Mit „I would like“ klingt eine Bitte höflicher.", Category.STYLE))
    }
    // Also cover the curated mistakes outside their own exercise, including named subjects.
    private val knownErrors by lazy {
        buildMap {
            for (topic in Library.topics) for (template in topic.examples) for (i in Library.names.indices) {
                val row = template.bind(Library.names[i], Library.cities[i])
                val start = row.english.indexOf('[')
                put(row.wrong.lowercase().trimEnd('.', '?'), GrammarError(Category.GRAMMAR, start,
                    start + row.mistake.length, row.sentence, topic.rule, topic.id))
            }
        }
    }

    fun inspect(input: String): GrammarError? {
        if (input.length !in 1..400) return null
        knownErrors[input.lowercase().trimEnd('.', '?', '!')]?.let { return it }
        val finding = checks.firstNotNullOfOrNull { it.check(input) }
        if (finding?.category == Category.GRAMMAR || finding?.category == Category.SPELLING) return finding
        return EnglishMorphology.inspect(input) ?: finding
    }

    override fun assess(input: String, alternatives: List<String>): Assessment {
        if (input.isBlank() || input.length > 400) return Assessment(null)
        val key = canonical(input)
        val issue = inspect(input)
        if (issue?.category == Category.GRAMMAR || issue?.category == Category.SPELLING) return Assessment(false,issue)
        if (key.isNotEmpty() && alternatives.any { canonical(it) == key && EnglishQuality.sound(it) })
            return Assessment(true, issue?.takeIf { it.category in listOf(Category.STYLE, Category.PUNCTUATION) })
        return Assessment(null, issue)
    }
}
