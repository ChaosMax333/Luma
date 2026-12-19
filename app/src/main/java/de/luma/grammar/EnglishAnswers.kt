package de.luma.grammar

import de.luma.domain.*

enum class Verdict { CORRECT, UNDERSTOOD, INCORRECT, UNKNOWN }

/** Intent-based variants are only valid for a conversation or a translation, never for a form drill. */
object EnglishAnswers {
    private val oppositeGroups = listOf(setOf("coffee","tea","water","juice","milk"),
        setOf("he","she","i","you","we","they"),setOf("yes","no"),setOf("red","green","blue","yellow","black","white"),
        setOf("one","two","three","four","five","six","seven","eight","nine","ten"),
        setOf("apples","oranges","pears","bananas"),setOf("dog","cat","horse"))
    private val request = Regex("^(?:i would like(?: to order| to have)? |can i please have |can i (?:get|have|order) |could i (?:get|order) |may i get |i will have )(.+)$")
    private val politeItem = Regex("^(?:a |an |some |the )?(?:cup of |glass of )?(coffee|tea|water|soup|salad|sandwich|hot chocolate|orange juice)$")
    private val negative = Regex("\\b(no|not|never|cannot|nothing|neither|without)\\b")
    private val variants = listOf("favorite" to "favourite","color" to "colour","gray" to "grey",
        "center" to "centre","theater" to "theatre","mom" to "mum","vacation" to "holiday",
        "airplane" to "aeroplane","elevator" to "lift","apartment" to "flat",
        "restroom" to "toilet","cell phone" to "mobile phone","post code" to "postcode",
        "soccer" to "football","sneakers" to "trainers","neighbor" to "neighbour",
        "pajamas" to "pyjamas","fries" to "chips","kilometer" to "kilometre")
    private fun standard(text: String): String {
        var key = " " + GrammarEngine.canonical(text) + " "
        for ((us,uk) in variants) key = key.replace(" $us "," $uk ")
        return key.trim()
    }
    private fun order(key: String) = politeItem.matchEntire(request.matchEntire(key)?.groupValues?.get(1) ?: key)
        ?.groupValues?.get(1)

    fun assess(q: Exercise, input: String): Assessment {
        val raw = input.trim()
        if (raw.isEmpty() || raw.length > 400) return Assessment(null)
        val info = q.info
        if (!EnglishQuality.sound(q.solution)) return Assessment(null)
        val answers = listOf(q.solution) + info?.alternatives.orEmpty().filter(EnglishQuality::sound)
        val key = standard(raw)
        val targets = answers.map(::standard)
        if (info?.strict == true) {
            val match = GrammarEngine.assess(raw,listOf(q.solution))
            return if (match.correct == true) match else Assessment(false,match.issue)
        }
        if (info?.dialogue != null && q.options.any { standard(it) == key }) return Assessment(false)
        val requestItem = targets.firstOrNull { request.matches(it) }?.let(::order)
        val please = Regex("\\bplease\\b", RegexOption.IGNORE_CASE).containsMatchIn(raw)
        fun accepts(value: String): Boolean {
            if (value in targets) return requestItem == null || request.matches(value) || please
            if (q.kind != Kind.SENTENCE || requestItem == null || requestItem != order(value)) return false
            return request.matches(value) || please
        }
        val issue = GrammarEngine.inspect(raw)
        if (accepts(key) && issue?.category !in setOf(Category.GRAMMAR,Category.SPELLING)) return Assessment(true,issue?.takeIf {
            it.category == Category.PUNCTUATION || it.category == Category.STYLE
        })
        if (issue != null && issue.category in listOf(Category.GRAMMAR,Category.SPELLING) &&
            GrammarEngine.inspect(issue.correction)?.category !in setOf(Category.GRAMMAR,Category.SPELLING) && accepts(standard(issue.correction))) return Assessment(true,issue,understood = true)
        if (requestItem != null && (order(key)?.let { it != requestItem } == true ||
                (negative.containsMatchIn(key) && key.contains(requestItem)))) return Assessment(false)
        if (info?.dialogue == "cafe" && requestItem == "coffee" && please && !negative.containsMatchIn(key)) {
            val cafe = de.luma.data.dialogues.first { it.id == "dialogue-de-en-cafe" }
            val result = RuleBasedDialogueEngine.evaluate(
                DialogueContext(cafe,cafe.opening,emptyList(),Difficulty.NORMAL),raw)
            val meaning = result.meaning
            if (result.choice != null && meaning?.intent == DialogueIntent.ORDER_DRINK &&
                meaning.entities.excluded.isEmpty() && !meaning.speechRepair && meaning.spellingHint == null) {
                val ok = meaning.entities.item == "coffee" && (meaning.entities.quantity ?: 1) == 1
                return Assessment(ok,result.issue,ok && result.issue?.category == Category.GRAMMAR)
            }
        }
        if (q.kind == Kind.SENTENCE && targets.any { expected ->
                val expectedWords = expected.split(' ')
                val actual = key.split(' ')
                val different = expectedWords.zip(actual).filter { it.first != it.second }
                expectedWords.size == actual.size && different.size == 1 &&
                    different.single().let { (a,b) -> oppositeGroups.any { a in it && b in it } }
            }) return Assessment(false)
        if (targets.any { it.replace(" not "," ") == key && it != key ||
                key.replace(" not "," ") == it && key != it }) return Assessment(false)
        if (issue?.category == Category.GRAMMAR || issue?.category == Category.SPELLING)
            return Assessment(if (info == null) false else null,issue)
        if (q.kind == Kind.WORD && (q.options.any { standard(it) == key } ||
                info == null && !key.contains(' '))) return Assessment(false)
        return Assessment(null)
    }
}
