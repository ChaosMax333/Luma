package de.luma.domain

import com.google.gson.Gson

/** Versioned APK resource, also used without Android in JVM tests. */
internal data class DialogueLexicon(
    val language: String, val version: Int,
    val synonyms: Map<String, String>, val forms: Map<String, String>, val typos: Map<String, String>,
    val speech: Map<String, String>, val repairs: Map<String, String>,
    val contexts: Map<String, Map<String, String>>,
    val requests: List<String>, val greetings: List<String>, val endings: List<String>,
    val quantities: Map<String, Int>, val units: List<String>, val wishes: Map<String, String>,
    val menus: Map<String, Map<String, List<String>>>, val signals: Map<String, List<String>>
) {
    companion object {
        fun load(language: String, version: Int = 1): DialogueLexicon {
            require(language.matches(Regex("[a-z]{2}")))
            val file = "/dialogue/$language-v$version.json"
            val stream = requireNotNull(DialogueLexicon::class.java.getResourceAsStream(file)) { "Missing $file" }
            return stream.bufferedReader().use { Gson().fromJson(it, DialogueLexicon::class.java) }.also {
                require(it.language == language && it.version == version && it.requests.isNotEmpty())
                require(it.menus.values.all { menu -> menu.values.all { pair -> pair.size == 2 && pair.distinct().size == 2 } })
            }
        }
    }
}

internal data class Wording(val text: String, val typos: Int, val misheard: Boolean)

internal class SynonymRepository(private val db: DialogueLexicon) {
    private val phrases = db.synonyms.entries.sortedByDescending { it.key.length }
    private val voice = db.speech.entries.sortedByDescending { it.key.length }
    private val repairs = db.repairs.entries.sortedByDescending { it.key.length }
    private val scenes = db.contexts.mapValues { it.value.entries.sortedByDescending { e -> e.key.length } }

    // Only whole expressions, longest first. Never stem a past-tense report into an order.
    private fun replace(text: String, entries: List<Map.Entry<String, String>>): String {
        var padded = " $text "
        for ((a,b) in entries) if (" $a " in padded) padded = padded.replace(" $a ", " $b ")
        return padded.trim()
    }

    fun lemma(word: String) = db.forms[word] ?: word

    fun normalize(input: String, scene: String, ordering: Boolean): Wording {
        var edits = 0
        val tokens = input.normalizedReply().split(' ').joinToString(" ") { word ->
            db.typos[word]?.also { edits++ } ?: word
        }
        val text = replace(tokens, phrases)
        // Past-tense reports may share a verb lemma. Keep these out of the ordering grammar.
        if (scene == "past") {
            val statement = if (text.startsWith("i have ")) "i " + text.removePrefix("i have ") else text
            val report = replace(statement, scenes[scene].orEmpty())
            return Wording(report.split(' ').joinToString(" ", transform = ::lemma), edits, false)
        }
        val heard = if (ordering) replace(text, voice) else text
        val fixed = if (ordering) replace(heard, repairs) else heard
        return Wording(replace(fixed, scenes[scene].orEmpty()), edits, heard != text)
    }
}

internal class PhraseRepository(private val db: DialogueLexicon) {
    private val greetings = db.greetings.sortedByDescending { it.length }
    private val requests = db.requests.sortedByDescending { it.length }
    private val endings = db.endings.sortedByDescending { it.length }

    fun core(input: String): String {
        var text = input.replace(" please ", " ")
        for (pass in 1..5) {
            val before = text
            greetings.firstOrNull { text.startsWith("$it ") }?.let { text = text.drop(it.length + 1) }
            endings.firstOrNull { text.endsWith(" $it") }?.let { text = text.dropLast(it.length + 1) }
            if (before == text) break
        }
        val prefix = requests.firstOrNull { text.startsWith("$it ") }
        if (prefix != null) text = text.drop(prefix.length + 1)
        return text.removePrefix("just ").removePrefix("please ").removePrefix("some ").removePrefix("the ")
    }

    fun signal(text: String): DialogueIntent {
        for ((name, phrases) in db.signals) {
            if (text in phrases || (name == "ASK_PRICE" || name == "REQUEST_HELP") &&
                phrases.any { text.startsWith("$it ") }) return DialogueIntent.valueOf(name)
        }
        if (text.endsWith(" cost") || text.endsWith(" price")) return DialogueIntent.ASK_PRICE
        if (text.substringBefore(' ') in setOf("why","where","when","what","how","who","can","does","is","do","will"))
            return DialogueIntent.ASK_QUESTION
        return DialogueIntent.UNKNOWN
    }

    fun vocabulary(scene: String, phrases: List<String>) = buildSet {
        addAll(db.greetings)
        addAll(db.endings)
        addAll(db.signals.values.flatten())
        addAll(listOf("not", "do not", "don't", "i don't want", "no", "never", "neither", "or", "and", "but", "instead", "without"))
        addAll(db.requests)
        addAll(db.contexts[scene].orEmpty().keys)
        if (scene in db.menus) {
            addAll(db.quantities.keys)
            addAll(db.units)
            addAll(db.wishes.keys)
            addAll(db.speech.keys)
            addAll(db.repairs.keys)
            db.menus.getValue(scene).values.flatten().forEach { item ->
                add("i would like the $item")
                add("i will have the $item")
                add("i do not want $item")
                add("the $item sounds good")
            }
        }
        for ((variant, meaning) in db.synonyms) if (phrases.any { meaning in it }) add(variant)
    }
}
