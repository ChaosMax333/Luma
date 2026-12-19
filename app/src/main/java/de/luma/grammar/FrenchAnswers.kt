package de.luma.grammar

import de.luma.domain.*

/** Only expand an entire polite order when the task itself asks for that item. */
object FrenchAnswers {
    private val request = Regex("^(?:bonjour )?(?:(?:je voudrais(?: commander)?|je désire|j'aimerais(?: avoir)?|je prendrai|je prends|je souhaite|pour moi|(?:est-ce que )?je (?:peux|pourrais) avoir|(?:puis-je|pourrais-je) avoir|donnez-moi) )?(un café|un expresso|un espresso|un thé|une pomme|une poire|une baguette|un croissant|un chocolat chaud)(?: (s'il vous pla[iî]t|svp|merci))?$")
    private val negation = Regex("\\b(?:pas|sans|jamais|plus|aucun|aucune|rien)\\b")
    private val accentContrast = setOf("ou","où","a","à","la","là","sur","sûr","du","dû")
    private fun key(value: String) = FrenchGrammar.canonical(value)
        .replace("est ce que ","est-ce que ").replace("puis je ","puis-je ")
    private fun product(m: MatchResult) = when (val item = m.groupValues[1]) {
        "un expresso","un espresso" -> "un café"
        else -> item
    }
    fun assess(q: Exercise,input: String): Assessment {
        val raw = input.trim()
        if (raw.isBlank() || raw.length > 400 || !FrenchQuality.sound(q.solution)) return Assessment(null)
        val info = q.info
        val valid = (listOf(q.solution)+info?.alternatives.orEmpty()).filter(FrenchQuality::sound)
        val expected = valid.map(::key)
        val value = key(raw)
        val issue = FrenchGrammar.inspect(raw)
        if (info?.strict == true) return Assessment(issue == null && value in expected,issue)
        if (value !in expected && q.options.any { key(it) == value }) return Assessment(false)
        val order = if (q.kind == Kind.SENTENCE) request.matchEntire(expected.first()) else null
        fun equivalent(candidate: String): Boolean {
            if (candidate in expected) return true
            if (order != null) {
                val m = request.matchEntire(candidate) ?: return false
                val polite = m.groupValues[2].isNotEmpty() ||
                    listOf("je voudrais ","je désire ","j'aimerais ","pourrais-je ","puis-je ","est-ce que je pourrais ").any(candidate::startsWith)
                return product(m) == product(order) && polite
            }
            return expected.any { it.startsWith("est-ce que ") && it.removePrefix("est-ce que ") == candidate ||
                q.solution.endsWith('?') && "est-ce que $it" == candidate }
        }
        if (issue != null && equivalent(key(issue.correction)) && FrenchGrammar.inspect(issue.correction) == null)
            return Assessment(true,issue,understood = true)
        if (issue == null && equivalent(value)) return Assessment(true)
        if (order != null && (request.matches(value) || negation.containsMatchIn(value))) return Assessment(false)
        val accent = valid.firstOrNull { FrenchGrammar.loose(it) == FrenchGrammar.loose(raw) }
        if (accent != null) {
            val changed = key(accent).split(" ").zip(value.split(" ")).filter { it.first != it.second }
            val ambiguous = changed.any { it.first in accentContrast && it.second in accentContrast }
            return Assessment(!ambiguous,GrammarError(Category.SPELLING,0,raw.length,accent,
                "Prüfe die Akzente. Zum Beispiel fragt où nach dem Ort und ou bedeutet oder.","fr-accents"),!ambiguous)
        }
        if (q.kind == Kind.WORD || expected.any { negation.containsMatchIn(it) != negation.containsMatchIn(value) &&
                it.split(' ').last() == value.split(' ').last() }) return Assessment(false,issue)
        return Assessment(null,issue)
    }
}
