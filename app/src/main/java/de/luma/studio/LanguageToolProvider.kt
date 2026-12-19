package de.luma.studio

import com.google.gson.JsonParser
import de.luma.course.Packs
import de.luma.grammar.Category
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder

const val USB_SERVER = "http://127.0.0.1:18081"

private val british = setOf("centre","colour","favourite","grey","recognise","harbour","maths",
    "neighbour","pyjamas","theatre","yoghurt","travelling","metre","kilometre","organise","analyse")

interface RemoteGrammarProvider : GrammarCheckProvider {
    val origin: String
}

class LanguageToolProvider(address: String) : RemoteGrammarProvider {
    override val origin = address.trim().removeSuffix("/")
    init {
        val uri = URI(origin)
        val host = requireNotNull(uri.host).lowercase().trimEnd('.')
        require(origin == USB_SERVER || uri.scheme == "https" && uri.rawUserInfo == null &&
            uri.rawQuery == null && uri.rawFragment == null && uri.path.isEmpty() &&
            uri.port in -1..65535 && host.isNotBlank() &&
            listOf("languagetool.org","languagetoolplus.com","languagetool.com").none {
                host == it || host.endsWith(".$it")
            })
    }

    override suspend fun check(language: String, text: String): GrammarCheckResult = withContext(Dispatchers.IO) {
        validateInput(language,text)
        ensureActive()
        val code = if (language == "en") "en-US" else "fr"
        val body = ("language=$code&text=" + URLEncoder.encode(text,"UTF-8")).toByteArray()
        val connection = URI("$origin/v2/check").toURL().openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.connectTimeout = 5000
            connection.readTimeout = 15000
            connection.doOutput = true
            connection.setFixedLengthStreamingMode(body.size)
            connection.setRequestProperty("Content-Type","application/x-www-form-urlencoded; charset=UTF-8")
            connection.setRequestProperty("X-Luma-Client","Luma")
            connection.setRequestProperty("Cache-Control","no-store")
            connection.outputStream.use { it.write(body) }
            require(connection.responseCode == 200)
            val bytes = ByteArrayOutputStream()
            connection.inputStream.use { source ->
                val buffer = ByteArray(8192)
                while (true) {
                    ensureActive()
                    val count = source.read(buffer)
                    if (count < 0) break
                    require(bytes.size()+count <= 1024*1024)
                    bytes.write(buffer,0,count)
                }
            }
            decode(language,text,bytes.toString("UTF-8"))
        } finally { connection.disconnect() }
    }

    internal fun decode(language: String, text: String, json: String) = decodeMatches(language,text,json)
}

internal fun decodeMatches(language: String, text: String, json: String): GrammarCheckResult {
    val root = JsonParser.parseString(json).asJsonObject
    val matches = root.getAsJsonArray("matches")
    val pack = Packs["de-$language"]
    val issues = matches.take(60).mapNotNull { raw ->
        val item = raw.asJsonObject
        val start = item.get("offset").asString.toInt()
        val length = item.get("length").asString.toInt()
        require(start in 0..text.length && length in 0..text.length-start)
        val end = start+length
        require(text.getOrNull(start)?.isLowSurrogate() != true && text.getOrNull(end)?.isLowSurrogate() != true)
        val rule = item.getAsJsonObject("rule")
        val id = rule.get("id").asString.take(120)
        val kind = rule.get("issueType")?.asString.orEmpty()
        val group = rule.getAsJsonObject("category")?.get("id")?.asString.orEmpty()
        val token = text.substring(start,end).lowercase()
        if (id == "AGREEMENT_POSTPONED_ADJ" && token == "écrit" &&
            text.substring(end).trimStart().startsWith("«")) return@mapNotNull null
        val regional = id == "MORFOLOGIK_RULE_EN_US" && token in british
        val category = when {
            regional || id in setOf("CAFE_DIACRITIC","AT_THE_WEEKEND","HAVE_A_SHOWER","THAN_I",
                "EXTREME_ADJECTIVES","OUTSIDE_OF","POSER_UNE_QUESTION") -> Category.STYLE
            "A_VS_AN" in id -> Category.GRAMMAR
            kind in listOf("style","register","redundancy","locale-violation","non-conformance") ||
                group in listOf("STYLE","REDUNDANCY","COLLOQUIALISMS","REGIONALISMS") -> Category.STYLE
            kind == "misspelling" || "SPELL" in id || "MORFOLOGIK" in id || "CASING" in group -> Category.SPELLING
            kind == "typographical" || "PUNCT" in group || "WHITESPACE" in id -> Category.PUNCTUATION
            else -> Category.GRAMMAR
        }
        val key = when (language) {
            "en" -> when {
                id.contains("AGREEMENT") || id.startsWith("HE_VERB") || "THIRD_PERSON" in id -> "present"
                "A_VS_AN" in id || "ARTICLE" in id -> "article"
                "PAST" in id -> "past"
                "PLURAL" in id -> "plural"
                "PREPOSITION" in id -> "preposition"
                else -> null
            }
            else -> when {
                "ACCORD" in id && "VERB" !in id -> "fr-accord"
                "GENRE" in id || id == "D_N_E_OU_E" -> "fr-genre"
                "CONJUG" in id || "VERB" in id -> "fr-present"
                "PLURIEL" in id -> "fr-pluriel"
                "ACCENT" in id -> "fr-accents"
                else -> null
            }
        }
        val topic = pack.topics.find { it.id == key }
        val explanation = topic?.rule ?: when {
            regional -> "Die britische Schreibweise ist korrekt. Der Vorschlag verwendet amerikanisches Englisch."
            id == "CAFE_DIACRITIC" -> "Im Englischen sind cafe und café gebräuchlich."
            id == "THAN_I" -> "Im Alltag ist than me üblich. Formeller kannst du einen ganzen Vergleichssatz verwenden."
            id == "POSER_UNE_QUESTION" -> "Fragen mit umgestelltem Verb wirken im Französischen oft förmlicher."
            id == "UPPERCASE_SENTENCE_START" -> "Beginne einen vollständigen Satz mit einem Großbuchstaben."
            id == "WHITESPACE_RULE" -> "Prüfe, ob hier ein Leerzeichen zu viel steht."
            "REPEAT" in id -> "Prüfe, ob die Wiederholung beabsichtigt ist."
            category == Category.GRAMMAR -> "Prüfe die Wortform und den Satzbau im markierten Abschnitt."
            category == Category.PUNCTUATION -> "Prüfe Satzzeichen und Abstände an dieser Stelle."
            category == Category.SPELLING -> "Prüfe die Schreibweise. Eigennamen und regionale Varianten können richtig sein."
            else -> "Optionale Formulierung für einen anderen Stil. Prüfe, ob sie zu deiner Absicht passt."
        }
        val replacements = item.getAsJsonArray("replacements").take(5).map {
            val value = it.asJsonObject.get("value").asString
            require(value.length <= 512)
            GrammarCorrection(value)
        }.distinct()
        GrammarIssue(start,end,category,explanation,replacements,topic?.id,id)
    }
    val partial = matches.size() > 60 || root.getAsJsonObject("warnings")?.get("incompleteResults")?.asBoolean == true
    return GrammarCheckResult(text,issues,"LanguageTool",if (partial) "LanguageTool liefert nur einen Teil der Hinweise." else null)
}
