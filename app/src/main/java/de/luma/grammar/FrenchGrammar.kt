package de.luma.grammar

import de.luma.course.Packs
import de.luma.domain.*
import java.text.Normalizer

fun validatorFor(target: String, english: GrammarValidator = GrammarEngine): GrammarValidator = when (target) {
    "en" -> english
    "fr" -> FrenchGrammar
    else -> GrammarValidator { input, choices -> Assessment(if (input in choices) true else null) }
}

fun inspectFor(target: String, input: String) = when (target) {
    "fr" -> FrenchGrammar.inspect(input)
    "en" -> GrammarEngine.inspect(input)
    else -> null
}

/** Preserve accents for writing. Only the dialogue layer uses the loose comparison. */
object FrenchGrammar : GrammarValidator {
    private val spaces = Regex("\\s+")
    private val apostrophe = Regex("\\s*'\\s*")
    private val punctuation = Regex("[,!.?;:…«»„“”\"]+")
    private val diacritics = Regex("\\p{M}+")
    fun canonical(text: String) = Normalizer.normalize(text,Normalizer.Form.NFC).lowercase()
        .replace('’','\'').replace('‘','\'').replace('ʼ','\'').replace('\u00a0',' ').replace('\u202f',' ').replace(apostrophe,"'")
        .replace(punctuation," ").replace(spaces," ").trim()
    fun loose(text: String) = Normalizer.normalize(canonical(text),Normalizer.Form.NFD)
        .replace(diacritics,"").replace("œ","oe")

    private val subject = listOf("je","tu","il","elle","on","nous","vous","ils","elles")
    private val person = listOf(0,1,2,2,2,3,4,5,5)
    private fun elide(word: String) = word.firstOrNull() in "aeiouéèêœî".toList() ||
        word.startsWith("habit") || word in setOf("hôtel","hôpital","herbe","heure","huile")

    fun compatible(row: A1Word,index: Int): Boolean {
        val w = row.entry
        if (row.gap(index) == null || row.word.target != w.term) return false
        if (row.part in setOf("Nomen","Beruf")) {
            val lemma = w.lemma ?: return false
            if (w.gender !in setOf("m","f") || w.plural.isNullOrBlank()) return false
            val art = if (elide(lemma)) "l’" else if (w.gender == "m") "le" else "la"
            if (w.article != art) return false
            if (row.part == "Nomen" && w.term != art + (if (art == "l’") "" else " ") + lemma) return false
            if (row.part == "Beruf" && (w.term != lemma || w.gender != if (row.band == 1) "m" else "f")) return false
        }
        if (row.part == "Verb" && (w.lemma != w.term || w.conjugations?.size != 6)) return false
        return true
    }

    private val corrections by lazy {
        val fields = Packs["de-fr"].content.fields
        buildMap<String,Pair<String,String>> {
            fun fix(wrong: String, right: String, topic: String) {
                val key = canonical(wrong)
                if (key != canonical(right)) put(key,right to "fr-$topic")
            }
            fun noun(term: String,article: String,plural: String,feminine: Boolean) {
                // Un livre is a book. Une livre can denote weight or currency.
                if (term == "livre") return
                fix((if (feminine) "un " else "une ")+term,(if (feminine) "une " else "un ")+term,"genre")
                if (article == "l’") {
                    for (a in listOf("le","la")) fix("$a $term","l’$term","elision")
                } else fix((if (feminine) "le " else "la ")+term,"$article $term","genre")
                fix("les $term","les $plural","pluriel")
            }
            fun verb(term: String,forms: List<String>) {
                val rule = when (term) { "être" -> "etre"; "avoir" -> "avoir"; else -> "present" }
                subject.forEachIndexed { index,pronoun ->
                    val form = forms[person[index]]
                    val cut = pronoun == "je" && elide(form)
                    val good = if (cut) "j’$form" else "$pronoun $form"
                    if (cut) fix("je $form",good,"elision")
                    for (bad in forms + term) if (bad != form) {
                        fix("$pronoun $bad",good,rule)
                        if (pronoun == "je" && elide(bad)) fix("j’$bad",good,rule)
                    }
                }
            }
            fields.flatMap { it.words }.forEach { w ->
                if (w.pos == "Nomen") noun(w.term,w.article!!,w.plural!!,w.gender == "feminin")
                w.conjugations?.let { verb(w.term,it) }
            }
            // Compact morphology index, independent of the two-topic example cache.
            for (line in checkNotNull(javaClass.getResourceAsStream("/fr-a1/forms-v1.tsv")).bufferedReader().use { it.readLines() }) {
                val f = line.split('\t')
                if (f.size == 4) noun(f[0],f[1],f[2],f[3] == "f") else verb(f[0],f.drop(1))
            }
            fix("je ai","j’ai","elision")
            fix("je aime","j’aime","elision")
            fix("je habite","j’habite","elision")
            fix("de le pain","du pain","partitif")
            fix("de la eau","de l’eau","partitif")
            fix("une soupe chaud","une soupe chaude","accord")
            fix("je vais prends","je vais prendre","futur")
            fix("nous allons prenons","nous allons prendre","futur")
            fix("je vois les ici","je les vois ici","ordre")
            fix("je ne veux pas de la soupe","je ne veux pas de soupe","negation")
            fix("je vois le ici","je le vois ici","ordre")
            fix("à le marché","au marché","prepositions")
            fix("ma amie","mon amie","possessif")
            fix("mon sœur","ma sœur","possessif")
            fix("elle est content","elle est contente","accord")
            fix("il est contente","il est content","accord")
            fix("elles sont content","elles sont contentes","accord")
            fix("ils sont content","ils sont contents","accord")
            fix("je ne aime pas","je n’aime pas","elision")
            fix("un café chaude","un café chaud","accord")
            fix("une pomme vert","une pomme verte","accord")
            fix("le pommes","les pommes","pluriel")
            for (v in listOf("mange","suis","veux","vais","parle","travaille","peux")) fix("je $v pas","je ne $v pas","negation")
        }
    }

    private val agreement = Regex("^les (pomme[s]?|tomate[s]?|fraise[s]?|voiture[s]?|banane[s]?|robe[s]?) (est|sont) (rouge|jaune|rose|verte?|bleue?|noire?|petite?|grande?)s?$")
    private val adjectives = setOf("vert","bleu","noir","petit","grand")
    private val known by lazy {
        buildMap {
            val pack = Packs["de-fr"]
            for (topic in pack.topics) for (example in topic.examples) for (i in pack.names.indices) {
                val e = example.bind(pack.names[i],pack.cities[i])
                put(canonical(e.wrong),e.sentence to topic.id)
            }
        }
    }

    fun inspect(input: String): GrammarError? {
        if (input.length !in 1..400) return null
        val text = canonical(input)
        fun error(replacement: String,rule: String): GrammarError {
            val cap = if (input.trimStart().firstOrNull()?.isUpperCase() == true)
                replacement.replaceFirstChar { it.uppercase() } else replacement
            val punctuation = input.takeLast(1).takeIf { it in listOf(".","!","?") && cap.lastOrNull() !in ".!?".toList() }.orEmpty()
            return GrammarError(Category.GRAMMAR,0,input.length,cap+punctuation,Packs.topic(rule).rule,rule)
        }
        known[text]?.let { return error(it.first,it.second) }
        agreement.matchEntire(text)?.let {
            val (noun,_,adj) = it.destructured
            val end = if (adj in adjectives) "es" else "s"
            val plural = "les "+noun.removeSuffix("s")+"s sont "+adj+end
            if (plural != text) return error(plural,"fr-accord")
        }
        val parts = text.split(' ')
        for (i in parts.indices) {
            // After a subject, nous/vous may be object pronouns ("Le pantalon vous va").
            if (i > 0 && parts[i] in listOf("vous","nous") &&
                parts[i-1] !in listOf("et","mais","que","si","quand","donc","puis")) continue
            for (n in minOf(7,parts.size-i) downTo 1) {
                val key = parts.subList(i,i+n).joinToString(" ")
                val (good,id) = corrections[key] ?: continue
                val fixed = parts.take(i) + good + parts.drop(i+n)
                return error(fixed.joinToString(" "),id)
            }
        }
        return null
    }

    override fun assess(input: String, alternatives: List<String>): Assessment {
        if (input.isBlank() || input.length > 400) return Assessment(null)
        val valid = alternatives.filter(FrenchQuality::sound)
        if (valid.isEmpty()) return Assessment(null)
        inspect(input)?.let { return Assessment(false,it) }
        if (valid.any { canonical(it) == canonical(input) }) return Assessment(true)
        val accent = valid.firstOrNull { loose(it) == loose(input) }
        if (accent != null) return Assessment(false,GrammarError(Category.SPELLING,0,input.length,accent,
            "Achte auf Akzente und Sonderzeichen. Sie können die Bedeutung ändern.","fr-accents"))
        return Assessment(null)
    }
}
