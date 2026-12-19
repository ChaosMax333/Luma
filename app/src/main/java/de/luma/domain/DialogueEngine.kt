package de.luma.domain

import de.luma.grammar.Category
import de.luma.grammar.GrammarEngine
import de.luma.grammar.GrammarError

enum class Difficulty(val title: String) { EASY("Leicht"), NORMAL("Mittel"), HARD("Schwer") }

data class DialogueContext(
    val scene: Dialogue, val turn: Turn, val history: List<Exchange>, val difficulty: Difficulty, val spoken: Boolean = false
)

/** A choice is an intent local to the current turn. Without one we stay on the same turn. */
data class DialogueResponse(
    val choice: Int? = null, val feedback: String? = null,
    val reaction: String? = null, val translation: String? = null,
    val meaning: Interpretation? = null, val issue: GrammarError? = null, val unrated: Boolean = false
)

fun interface DialogueEngine {
    suspend fun respond(context: DialogueContext, input: String): DialogueResponse
}

/** Future inference adapter. No model, network connection or background service is started here. */
fun interface LanguageModelProvider {
    suspend fun generate(context: DialogueContext, input: String): DialogueResponse
}

/** A model can supply feedback and dialogue lines, but may only select an existing branch. */
class ModelDialogueEngine(
    private val provider: LanguageModelProvider,
    private val fallback: DialogueEngine = RuleBasedDialogueEngine
) : DialogueEngine {
    override suspend fun respond(context: DialogueContext, input: String): DialogueResponse {
        val result = provider.generate(context, input)
        return when {
            result.choice == null && !result.feedback.isNullOrBlank() -> result
            result.choice !in context.turn.choices.indices -> fallback.respond(context, input)
            result.reaction != null && result.translation.isNullOrBlank() -> result.copy(reaction = null)
            else -> result
        }
    }
}

object RuleBasedDialogueEngine : DialogueEngine {
    private val recognizer by lazy { IntentRecognizer("en") }
    private val sizes = setOf("small","medium","large","big")
    private val temperature = setOf("extra hot","hot","cold","iced")
    private val food = setOf("chicken","tomato","vegetable","mushroom","vegan","vegetarian","spicy",
        "without onions","no onions","with chicken","with cheese","extra cheese")
    private val drinks = setOf("iced","black","decaf","with sugar","without sugar","no sugar",
        "with milk","without milk","with cream","without cream","no cream")
    private fun compatible(item: String,wishes: List<String>): Boolean {
        val allowed = when (item) {
            "soup" -> food + setOf("hot and sour","with bread","no bread","without bread")
            "sandwich" -> food
            "coffee" -> drinks
            "tea" -> drinks + "green"
            "water" -> setOf("iced")
            else -> return false
        } + sizes + (temperature - "iced") + setOf("to go","for here","on the side")
        if (wishes.any { it !in allowed }) return false
        if ("black" in wishes && item == "coffee" && wishes.any { it in setOf("with cream","with milk") }) return false
        if (wishes.any { it in setOf("vegan","vegetarian") } && wishes.any { "chicken" in it }) return false
        if ("vegan" in wishes && wishes.any { "cheese" in it }) return false
        return listOf(sizes,temperature,setOf("green","black"),setOf("to go","for here"),
            setOf("vegan","vegetarian"),setOf("vegetable","tomato","mushroom","chicken","hot and sour"),
            setOf("with sugar","without sugar","no sugar"),setOf("with bread","without bread","no bread"),
            setOf("with milk","without milk"),setOf("with cream","without cream","no cream"))
            .none { group -> wishes.count { it in group } > 1 }
    }
    private const val MIN_CONFIDENCE = .80

    override suspend fun respond(context: DialogueContext, input: String) = evaluate(context, input)

    fun evaluate(context: DialogueContext, input: String): DialogueResponse {
        if (context.scene.id.startsWith("dialogue-de-fr-")) return FrenchDialogue.evaluate(context,input)
        if (!context.scene.id.startsWith("dialogue-de-en-")) return DialogueResponse(context.turn.match(input),unrated = true)
        val meaning = recognizer.recognize(context, input)
        val choice = meaning.choice?.takeIf { meaning.confidence >= MIN_CONFIDENCE }
        val typed = input.trim()
        val issue = if (context.spoken) null else GrammarEngine.inspect(typed) ?: orderCorrection(typed, meaning)
        if (choice == null) {
            val guidance = meaning.clarification ?: when (meaning.intent) {
                DialogueIntent.ASK_PRICE -> when (meaning.entities.item) {
                    "soup" -> "The soup is £5."
                    "sandwich" -> "The sandwich is £6."
                    "coffee" -> "Coffee is £3."
                    "tea" -> "Tea is £2."
                    else -> "Für welches Angebot möchtest du den Preis wissen?"
                }
                DialogueIntent.GREETING -> "Hello! ${context.turn.goal}"
                DialogueIntent.FAREWELL -> "Möchtest du das Gespräch beenden? Über den Zurück-Pfeil kannst du es verlassen."
                DialogueIntent.REQUEST_HELP -> "Gerne. ${context.turn.goal}"
                DialogueIntent.ASK_QUESTION -> "Das kann ich hier nicht sicher beantworten. ${context.turn.goal}"
                DialogueIntent.ACCEPT, DialogueIntent.DECLINE -> "Welche Möglichkeit meinst du? ${context.turn.goal}"
                else -> "Ich konnte deine Absicht nicht sicher erkennen. ${context.turn.goal}"
            }
            return DialogueResponse(feedback = guidance, meaning = meaning, issue = issue, unrated = true)
        }

        val suggestion = when {
            context.spoken && (meaning.speechRepair || meaning.spellingHint != null) ->
                "Möglicher Hörfehler. Ich habe „${meaning.entities.item ?: meaning.spellingHint}“ verstanden. " +
                    "Du kannst zum Beispiel sagen „${context.turn.choices[choice].example}“."
            context.spoken && GrammarEngine.inspect(typed)?.category == Category.GRAMMAR ->
                "Die Spracherkennung könnte abweichen. Eine mögliche Formulierung ist „${context.turn.choices[choice].example}“."
            meaning.spellingHint != null && issue == null -> "Ich habe „${meaning.spellingHint}“ verstanden."
            else -> null
        }
        val slots = meaning.entities
        val quantity = slots.quantity
        val item = slots.item
        val confirmation = if (item != null && (quantity != null && quantity > 1 || slots.wishes.isNotEmpty())) {
            val count = quantity ?: 1
            val (extras, attributes) = slots.wishes.partition {
                it.startsWith("with") || it.startsWith("no ") || it in listOf("to go", "for here", "on the side", "extra cheese")
            }
            if (!compatible(item,slots.wishes)) return DialogueResponse(
                feedback = "Welche Variante möchtest du bestellen? Nenne bitte das Produkt und einen Wunsch.",
                meaning = meaning,unrated = true)
            val named = (attributes.sortedBy {
                when (it) {
                    in sizes -> 0
                    in temperature -> 1
                    "vegan","vegetarian","spicy","decaf" -> 2
                    else -> 3
                }
            } + item).joinToString(" ")
            val order = when (item) {
                "soup" -> if (count == 1) "one bowl of $named" else "$count bowls of $named"
                "sandwich" -> if (count == 1) "one $named" else "$count ${named}es"
                "coffee","tea" -> if (count == 1) "one $named" else "$count ${named}s"
                "water" -> if (count == 1) "one glass of $named" else "$count glasses of $named"
                else -> null
            }
            order?.let { (listOf(it) + extras).joinToString(", ").replaceFirstChar { c -> c.uppercase() } + "." }
        } else null
        return DialogueResponse(choice, suggestion, confirmation, confirmation?.let { translateOrder(slots) },
            meaning, issue)
    }

    private fun translateOrder(slots: Entities): String {
        val item = when (slots.item) {
            "soup" -> "Suppe"
            "sandwich" -> "Sandwich"
            "coffee" -> "Kaffee"
            "tea" -> "Tee"
            else -> "Wasser"
        }
        val extra = slots.wishes.map { recognizer.translateWish(it) }
        return (listOf("${slots.quantity ?: 1} × $item") + extra).joinToString(", ") + "."
    }

    private fun orderCorrection(input: String, result: Interpretation): GrammarError? {
        val item = result.entities.item ?: return null
        if (!result.speechRepair || result.choice == null) return null
        val match = Regex("\\bto (?=" + Regex.escape(item) + "\\b)", RegexOption.IGNORE_CASE).find(input) ?: return null
        val start = match.range.first
        return GrammarError(Category.GRAMMAR, start, start + 2, input.replaceRange(start, start + 2, "the"),
            "Vor dem Gericht passt hier der Artikel „the“. Auf „have to“ folgt normalerweise ein Verb. Bei einer Bestellung kannst du auch „I’d like the $item“ sagen.", "article")
    }

    fun speechPatterns(scene: String, turns: List<Turn>) = recognizer.speechPatterns(scene, turns)
}
