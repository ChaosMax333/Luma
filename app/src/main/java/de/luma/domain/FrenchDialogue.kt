package de.luma.domain

import de.luma.course.Packs
import de.luma.grammar.FrenchGrammar

/** Match an entire request, not just a noun embedded in an unrelated sentence. */
internal object FrenchDialogue {
    private fun key(text: String) = FrenchGrammar.canonical(text).replace("-"," ")
    private val lexicon by lazy {
        Packs["de-fr"].supplement.phrases.mapValues { (_,values) -> values.map(::key).toSet() }
    }
    private val polite = Regex(" (s'il (vous|te) pla[iî]t|svp|stp|merci|je vous prie)$")
    private val prefix = Regex("^(bonjour |bonsoir |merci |alors |oui |pour moi |moi |ce sera |je (voudrais|veux|prends|souhaite|préfère|vais prendre|choisis|cherche|réserve|désire|peux avoir) |est ce que je (peux|pourrais) (avoir|prendre) |puis je (avoir|prendre) |donnez moi |j'aimerais (avoir |prendre |réserver )?|il me faut |on (prend|voudrait) |un |une |le |la |du |de la |de l'|l')")
    fun evaluate(context: DialogueContext,input: String): DialogueResponse {
        val text = key(input)
        val variants = mutableSetOf(text)
        var core = text
        repeat(6) {
            core = core.replace(polite,"").replaceFirst(prefix,"").trim()
            variants.add(core)
        }
        val choices = context.turn.choices
        val matches = choices.indices.filter { i ->
            val reply = choices[i]
            key(reply.example) == text || lexicon[reply.intent].orEmpty().any { it in variants }
        }
        // An omitted accent can still convey a menu item. Never conflate où/ou or a/à.
        val accent = if (matches.isEmpty()) variants.firstNotNullOfOrNull { candidate ->
            mapOf("cafe" to "café","the" to "thé")[candidate]
        } else null
        val resolved = if (accent == null) matches else choices.indices.filter {
            accent in lexicon[choices[it].intent].orEmpty()
        }
        val issue = if (context.spoken) null else FrenchGrammar.inspect(input.trim()) ?:
            accent?.let { de.luma.grammar.GrammarError(de.luma.grammar.Category.SPELLING,0,input.length,
                input.replace(if (it == "café") "cafe" else "the",it,ignoreCase = true),
                "Achte auf den Akzent in „$it“.","fr-accents") }
        val choice = resolved.singleOrNull() ?: return DialogueResponse(
            feedback = "Welche Möglichkeit meinst du? " + context.turn.goal,issue = issue,unrated = true,
            meaning = Interpretation(DialogueIntent.UNKNOWN,0.0))
        val concept = choices[choice].intent
        val intent = when (concept) {
            "soup","salad","croissant","baguette","cheese" -> DialogueIntent.ORDER_FOOD
            "water","coffee","tea","milk" -> DialogueIntent.ORDER_DRINK
            "hello","casual" -> DialogueIntent.GREETING
            "yes" -> DialogueIntent.ACCEPT
            "no" -> DialogueIntent.DECLINE
            "bye" -> DialogueIntent.FAREWELL
            else -> DialogueIntent.ANSWER
        }
        return DialogueResponse(choice,issue = issue,meaning = Interpretation(intent,
            if (text == key(choices[choice].example)) 1.0 else .9,choice,Entities(concept)))
    }
}
