package de.luma.studio

import de.luma.grammar.*
import kotlinx.coroutines.*

const val TEXT_LIMIT = 4000

data class GrammarCorrection(val replacement: String)
data class GrammarIssue(val start: Int, val end: Int, val category: Category, val explanation: String,
    val corrections: List<GrammarCorrection>, val rule: String? = null, val externalId: String? = null) {
    val optional get() = category == Category.STYLE
    fun overlaps(other: GrammarIssue) = start == other.start || start < other.end && other.start < end
}

data class GrammarCheckResult(val original: String, val issues: List<GrammarIssue>, val source: String,
                              val notice: String? = null) {
    fun apply(current: String, issue: GrammarIssue, correction: GrammarCorrection): String {
        require(current == original && issue in issues && correction in issue.corrections)
        return current.replaceRange(issue.start,issue.end,correction.replacement)
    }
}

fun interface GrammarCheckProvider {
    suspend fun check(language: String, text: String): GrammarCheckResult
}

internal fun validateInput(language: String, text: String) {
    require(language in setOf("en","fr") && text.isNotBlank() && text.length <= TEXT_LIMIT)
}

object OfflineGrammarProvider : GrammarCheckProvider {
    private val sentences = Regex("""[^.!?\n]+[.!?]*""")
    private val frenchWords = mapOf("bonjor" to "bonjour","merçi" to "merci","beacoup" to "beaucoup",
        "toujour" to "toujours","aujord'hui" to "aujourd’hui","apartement" to "appartement")
    private val englishWords = mapOf("recieve" to "receive","teh" to "the","seperate" to "separate","definately" to "definitely",
        "tommorow" to "tomorrow","alot" to "a lot")
    private val words = Regex("""[\p{L}’']+""")
    private val repeats = Regex("""[,!?]{2,}""")

    override suspend fun check(language: String, text: String) = withContext(Dispatchers.Default) {
        validateInput(language,text)
        val found = mutableListOf<GrammarIssue>()
        var partial = false
        fun add(issue: GrammarIssue) {
            if (found.size >= 60) partial = true
            else if (found.none { it.overlaps(issue) }) found.add(issue)
        }
        for (match in sentences.findAll(text)) {
            ensureActive()
            val sentence = match.value.trim()
            if (sentence.isEmpty()) continue
            val base = match.range.first + match.value.indexOf(sentence)
            if (sentence.length > 400) partial = true
            else {
                val error = inspectFor(language,sentence)
                if (error != null) {
                    // The older engines return a corrected sentence, sometimes with normalized
                    // casing and punctuation. Restrict changes to the differing word span.
                    val replacement = error.correction
                    val original = sentence.replace('’','\'')
                    val fixed = replacement.replace('’','\'')
                    val n = original.commonPrefixWith(fixed,ignoreCase = true).length
                    var start = n
                    var tail = original.drop(n).commonSuffixWith(fixed.drop(n),ignoreCase = true).length
                    if (n != original.length || fixed.length != original.length) {
                        while (start > 0 && original[start-1].isLetter() &&
                            (original.getOrNull(start)?.isLetter() == true || fixed.getOrNull(start)?.isLetter() == true)) start--
                        while (tail > 0 && original[original.length-tail].isLetter() &&
                            (original.getOrNull(original.length-tail-1)?.isLetter() == true ||
                             fixed.getOrNull(fixed.length-tail-1)?.isLetter() == true)) tail--
                        val end = original.length-tail
                        val value = replacement.substring(start,fixed.length-tail)
                        add(GrammarIssue(base+start,base+end,error.category,error.explanation,
                            listOf(GrammarCorrection(value)),error.ruleId))
                    }
                }
            }
            for (word in words.findAll(sentence)) {
                val key = word.value.lowercase()
                val good = (if (language == "fr") frenchWords else englishWords)[key] ?: continue
                val value = if (word.value.first().isUpperCase()) good.replaceFirstChar { it.uppercase() } else good
                add(GrammarIssue(base+word.range.first,base+word.range.last+1,Category.SPELLING,
                    "Die übliche Schreibweise ist „$value“.", listOf(GrammarCorrection(value))))
            }
            for (run in repeats.findAll(sentence)) {
                if (run.value.toSet().size == 1) add(GrammarIssue(base+run.range.first,base+run.range.last+1,
                    Category.PUNCTUATION,"Ein Satzzeichen genügt hier.",listOf(GrammarCorrection(run.value.take(1)))))
            }
            if (language == "fr" && sentence.startsWith("Je veux ",ignoreCase = true)) {
                add(GrammarIssue(base,base+7,Category.STYLE,"Als Bitte klingt der Konditional höflicher.",
                    listOf(GrammarCorrection("Je voudrais"))))
            }
        }
        GrammarCheckResult(text,found.sortedBy { it.start },"Luma offline",
            if (partial) "Teilprüfung · Bis 400 Zeichen pro Satz und maximal 60 Hinweise." else null)
    }
}

/** Advisory text analysis only. Does not grant credit or overwrite intent/semantic results. */
class GrammarChecker(private val offline: GrammarCheckProvider = OfflineGrammarProvider) {
    suspend fun check(language: String, text: String, selected: GrammarCheckProvider? = null,
                      preview: ((GrammarCheckResult) -> Unit)? = null): GrammarCheckResult {
        val local = offline.check(language,text)
        if (selected == null) return local
        if (local.issues.isNotEmpty()) preview?.invoke(local)
        return try {
            val extra = selected.check(language,text)
            require(extra.original == text)
            val combined = extra.issues.toMutableList()
            for (issue in local.issues) {
                val index = combined.indexOfFirst { it.overlaps(issue) }
                if (index < 0) combined += issue
                else if (issue.rule != null && combined[index].category == issue.category) {
                    val candidate = combined[index]
                    val direct = if (candidate.start == issue.start && candidate.end == issue.end) issue.corrections
                        else emptyList()
                    combined[index] = candidate.copy(rule = issue.rule,explanation = issue.explanation,
                        corrections = (direct + candidate.corrections).distinct())
                }
            }
            GrammarCheckResult(text,combined.sortedBy { it.start },"${extra.source} + Luma",extra.notice ?: local.notice)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            local.copy(notice = if (selected is RemoteGrammarProvider)
                "LanguageTool ist nicht verfügbar oder die Antwort war ungültig. Nur lokale Hinweise."
            else "Zusatzprüfung nicht verfügbar. Die lokalen Luma-Regeln bleiben aktiv.")
        }
    }
}
