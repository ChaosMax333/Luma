package de.luma.domain

enum class DialogueIntent {
    ORDER_FOOD, ORDER_DRINK, ASK_PRICE, ACCEPT, DECLINE, GREETING, FAREWELL,
    ASK_QUESTION, REQUEST_HELP, REQUEST_BILL, ANSWER, UNKNOWN
}

data class Entities(val item: String? = null, val quantity: Int? = null,
                    val wishes: List<String> = emptyList(), val excluded: List<String> = emptyList())

/** Confidence is a rule weight, not a probability returned by a speech recognizer. */
data class Interpretation(
    val intent: DialogueIntent, val confidence: Double, val choice: Int? = null,
    val entities: Entities = Entities(), val clarification: String? = null,
    val speechRepair: Boolean = false, val spellingHint: String? = null
)

internal data class FrameContext(val scene: String, val menu: List<String>, val previous: String?,
                                 val yes: Int?, val no: Int?, val turn: Turn)

internal class ContextAnalyzer(private val db: DialogueLexicon) {
    fun analyze(context: DialogueContext): FrameContext {
        val scene = context.scene.id.substringAfterLast('-')
        val turn = context.turn
        val index = context.scene.turns.indexOf(turn)
        val menu = db.menus[scene]?.get(index.toString()).orEmpty()
        fun option(key: String) = turn.choices.indices.singleOrNull { key in turn.choices[it].accepted }
        val last = context.history.asReversed().firstNotNullOfOrNull { it.meaning?.entities?.item }
        return FrameContext(scene, menu, last, option("yes"), option("no"), turn)
    }

    fun followUp(frame: FrameContext, text: String): Int? {
        val last = frame.previous ?: return null
        val extra = when {
            last == "soup" && frame.turn.choices.any { "no bread" in it.accepted } -> "bread"
            last == "coffee" && frame.turn.choices.any { "without milk" in it.accepted } -> "milk"
            else -> return null
        }
        val value = text.removeSuffix(" with my $last").removeSuffix(" with the $last")
            .removePrefix("for my $last ").removeSuffix(" for my $last")
        return when (value) {
            "yes", "yes please", extra, "with $extra", "some $extra", "add $extra", "yes add $extra",
            "yes with $extra", "i want $extra", "i would like $extra", "with it", "include it" -> frame.yes
            "no", "no $extra", "without $extra", "without it", "no thank you", "skip the $extra",
            "i do not want $extra", "just the $last", "just $last", "$last only", "the $last alone",
            "no just the $last", "no just $last", "leave it out" -> frame.no
            else -> null
        }
    }
}

internal fun singleEdit(a: String, b: String): Boolean {
    if (a == b) return true
    if (minOf(a.length, b.length) < 4 || kotlin.math.abs(a.length - b.length) > 1) return false
    val i = a.commonPrefixWith(b).length
    return when {
        a.length > b.length -> a.drop(i + 1) == b.drop(i)
        b.length > a.length -> b.drop(i + 1) == a.drop(i)
        else -> a.drop(i + 1) == b.drop(i + 1) ||
            (i + 1 < a.length && a[i] == b[i + 1] && a[i + 1] == b[i] && a.drop(i + 2) == b.drop(i + 2))
    }
}

internal class EntityExtractor(private val db: DialogueLexicon, private val synonyms: SynonymRepository) {
    private val wishes = db.wishes.keys.sortedByDescending { it.length }
    private val units = db.units.sortedByDescending { it.length }
    private val negatives = setOf("no","not","never","cannot","neither","nor","nothing","none","without",
        "avoid","hate","dislike","allergic","refuse","except","anything","nobody","zero","0")

    fun negative(text: String) = text.split(' ').any { it in negatives || it.endsWith("n't") }

    fun mentions(text: String, menu: List<String>) = text.split(' ').map(synonyms::lemma).filter { it in menu }.distinct()

    /** Parse the entire remaining noun phrase. A bare keyword inside an unrelated story is insufficient. */
    fun extract(core: String, menu: List<String>): Pair<Entities, Boolean>? {
        var rest = core
        val modifiers = mutableListOf<String>()
        val countToken = rest.substringBefore(' ')
        val count = db.quantities[countToken] ?: countToken.toIntOrNull()?.takeIf { it in 1..99 }
        if (count != null) rest = rest.substringAfter(' ', "")
        for (pass in 1..5) {
            val prefix = wishes.firstOrNull { rest.startsWith("$it ") }
            val suffix = wishes.firstOrNull { rest.endsWith(" $it") }
            val unit = units.firstOrNull { rest.startsWith("$it ") }
            when {
                unit != null -> rest = rest.drop(unit.length + 1)
                prefix != null -> { rest = rest.drop(prefix.length + 1); modifiers += prefix }
                suffix != null -> { rest = rest.dropLast(suffix.length + 1); modifiers += suffix }
                else -> break
            }
        }
        if (' ' in rest || rest.isEmpty()) return null
        val noun = synonyms.lemma(rest)
        val match = menu.firstOrNull { it == noun } ?: menu.singleOrNull {
            // Short nouns easily collide with real words (soup, soap, sour, soul).
            it.length >= 5 && it.first() == noun.first() && singleEdit(noun, it)
        } ?: return null
        val selected = modifiers.distinct()
        if (selected.any { it.startsWith("with ") &&
                ("without " + it.removePrefix("with ") in selected || "no " + it.removePrefix("with ") in selected) }) return null
        if ("to go" in selected && "for here" in selected) return null
        return Entities(match, count, selected) to (noun != match)
    }
}

class IntentRecognizer(language: String = "en") {
    private val db = DialogueLexicon.load(language)
    private val words = SynonymRepository(db)
    private val phrases = PhraseRepository(db)
    private val contexts = ContextAnalyzer(db)
    private val entities = EntityExtractor(db, words)

    internal fun translateWish(wish: String) = db.wishes.getValue(wish)

    internal fun speechPatterns(scene: String, turns: List<Turn>) =
        phrases.vocabulary(scene, turns.flatMap { it.choices }.flatMap { it.accepted })

    private fun classify(item: String) = when (item) {
        "coffee","tea","water" -> DialogueIntent.ORDER_DRINK
        "bill" -> DialogueIntent.REQUEST_BILL
        "station","museum" -> DialogueIntent.ASK_QUESTION
        else -> DialogueIntent.ORDER_FOOD
    }

    private fun menu(frame: FrameContext, wording: Wording, tolerance: Int): Interpretation? {
        val menu = frame.menu
        val text = wording.text
        val mentions = entities.mentions(text, menu)
        val clarification = when (menu.first()) {
            "soup" -> "Möchtest du Suppe oder ein Sandwich?"
            "coffee" -> "Möchtest du Kaffee oder Tee?"
            "water" -> "Möchtest du Wasser oder die Rechnung?"
            else -> frame.turn.goal
        }
        val price = phrases.signal(text) == DialogueIntent.ASK_PRICE
        if (price) return Interpretation(DialogueIntent.ASK_PRICE, .96, entities = Entities(mentions.singleOrNull() ?: frame.previous))
        var request = text
        var omitted = emptyList<String>()
        // Accept an explicit contrast only if exactly one offered item is excluded.
        if (" but " in text) {
            val left = text.substringBefore(" but ")
            val right = text.substringAfter(" but ")
            if (entities.negative(left) && !entities.negative(right)) {
                omitted = entities.mentions(left, menu)
                if (omitted.size == 1) request = right
            } else if (!entities.negative(left) && right.startsWith("not ")) {
                omitted = entities.mentions(right, menu)
                if (omitted.size == 1) request = left
            }
        }
        val target = if (frame.scene == "way") request.removePrefix("where is ").removePrefix("how do i get to ") else request
        val parsed = entities.extract(phrases.core(target), menu)
        if (parsed != null && parsed.first.item !in omitted) {
            val (slots, fuzzy) = parsed
            val item = checkNotNull(slots.item)
            val edits = wording.typos + if (fuzzy) 1 else 0
            if (edits > tolerance) return Interpretation(DialogueIntent.UNKNOWN, .45, clarification = clarification)
            val score = when {
                wording.misheard -> .84
                edits > 0 -> .89 - .06 * (edits - 1)
                request == item -> .96
                else -> .94
            }
            return Interpretation(classify(item), score, menu.indexOf(item), slots.copy(excluded = omitted),
                speechRepair = wording.misheard, spellingHint = if (edits > 0) item else null)
        }
        if (mentions.size > 1 || " or " in text || " and " in text)
            return Interpretation(DialogueIntent.UNKNOWN, .4, clarification = "Ich habe mehrere Möglichkeiten gehört. $clarification")
        if (entities.negative(text) && mentions.isNotEmpty())
            return Interpretation(DialogueIntent.DECLINE, .91, entities = Entities(excluded = mentions),
                clarification = "Ich lasse das weg. $clarification")
        if (mentions.isNotEmpty() && phrases.signal(text) == DialogueIntent.UNKNOWN)
            return Interpretation(DialogueIntent.UNKNOWN, .35, clarification = "Meinst du eine Bestellung? $clarification")
        return null
    }

    private fun branch(frame: FrameContext, text: String, index: Int, score: Double, hint: String? = null): Interpretation {
        val signal = phrases.signal(text)
        val intent = when {
            signal == DialogueIntent.FAREWELL || signal == DialogueIntent.REQUEST_HELP -> signal
            index == frame.no -> DialogueIntent.DECLINE
            index == frame.yes -> DialogueIntent.ACCEPT
            signal != DialogueIntent.UNKNOWN -> signal
            else -> DialogueIntent.ANSWER
        }
        return Interpretation(intent, score, index, spellingHint = hint)
    }

    private fun distance(a: String, b: String): Int {
        val input = a.split(' ')
        val target = b.split(' ')
        if (input.size != target.size) return Int.MAX_VALUE
        var changes = 0
        for (i in input.indices) if (input[i] != target[i]) {
            if (!singleEdit(input[i], target[i])) return Int.MAX_VALUE
            changes++
        }
        return changes
    }

    fun recognize(context: DialogueContext, input: String): Interpretation {
        if (input.isBlank() || input.length > 300)
            return Interpretation(DialogueIntent.UNKNOWN, 0.0, clarification = "Bitte antworte mit einem kurzen englischen Satz.")
        val frame = contexts.analyze(context)
        val tolerance = if (context.difficulty == Difficulty.EASY) 2 else 1
        val normalized = words.normalize(input, frame.scene, frame.menu.isNotEmpty())
        val text = normalized.text
        if (frame.menu.isNotEmpty()) menu(frame, normalized, tolerance)?.let { return it }
        frame.turn.match(input)?.let { return branch(frame,text,it,1.0) }
        contexts.followUp(frame,text)?.let { return branch(frame,text,it,.96) }
        if (frame.scene == "hello" && context.history.isEmpty()) {
            val origin = Regex("(?:(?:hi|hello|hey) )?(?:i am|i come|i originally come|i am originally|i m|im|i) from (germany|canada)(?: originally)?")
                .matchEntire(text)?.groupValues?.get(1)
            if (origin != null) {
                val index = frame.turn.choices.indices.singleOrNull { origin in frame.turn.choices[it].accepted }
                if (index != null) return branch(frame,text,index,.93)
            }
        }
        val signal = phrases.signal(text)
        val consent = when (signal) {
            DialogueIntent.ACCEPT -> frame.yes
            DialogueIntent.DECLINE -> frame.no
            else -> null
        }
        if (consent != null) return branch(frame,text,consent,.94)
        // Free orders never fall back to fuzzy matching against examples.
        if (frame.menu.isEmpty() && text.isNotBlank()) {
            val key = phrases.core(text)
            val matches = frame.turn.choices.mapIndexedNotNull { i, reply ->
                val candidates = reply.accepted.map { words.normalize(it, frame.scene, false).text }
                val best = candidates.minBy { distance(key, phrases.core(it)) }
                val diff = distance(key, phrases.core(best)).toLong() + normalized.typos
                val safe = text == best || (!entities.negative(text) && !entities.negative(best))
                if (safe && diff <= tolerance) Triple(i, diff, best) else null
            }
            val top = matches.minByOrNull { it.second }
            if (top != null && matches.count { it.second == top.second } == 1)
                return branch(frame, text, top.first, if (top.second == 0L) .95 else .82,
                    top.third.takeIf { top.second > 0 })
        }
        val intent = when {
            signal != DialogueIntent.UNKNOWN -> signal
            input.trimEnd().endsWith('?') -> DialogueIntent.ASK_QUESTION
            else -> DialogueIntent.UNKNOWN
        }
        return Interpretation(intent, if (intent == DialogueIntent.UNKNOWN) .1 else .9,
            entities = Entities(if (intent == DialogueIntent.ASK_PRICE) frame.previous else null))
    }
}
