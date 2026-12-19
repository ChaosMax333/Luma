package de.luma.domain

import java.util.UUID

internal fun String.normalizedReply() = replace(Regex("[^\\p{L}\\p{N}'’]+"), " ").spokenForm()
    .replace("i'm ", "i am ").replace("i'd ", "i would ").replace("i'll ", "i will ")
    .replace("let's ", "let us ").replace("that's ", "that is ").replace("it's ", "it is ")
    .replace("don't ", "do not ").replace("can't ", "cannot ").replace("we're ", "we are ")
    .replace("what time is check out","what time is checkout").replace("i've ", "i have ").replace("where's ", "where is ").replace("what's ", "what is ")
    .replace(Regex("\\bid like "), "i would like ").replace(Regex("\\bill have "), "i will have ")
    .removeSuffix(" please").removePrefix("please ").removeSuffix(" thank you").removeSuffix(" thanks")

data class Reply(val phrases: List<String>, val reaction: String, val translation: String, val intent: String? = null) {
    val accepted = phrases.map { if (intent == null) it.normalizedReply() else it.spokenForm() }.toSet()
    val example get() = phrases.first()
}

data class Turn(val prompt: String, val goal: String, val choices: List<Reply>, val translation: String) {
    fun match(input: String): Int? {
        val key = if (choices.firstOrNull()?.intent == null) input.normalizedReply() else input.spokenForm()
        return choices.indices.firstOrNull { key.isNotEmpty() && key in choices[it].accepted }
    }
}

/** The first decision opens a different follow-up. Later responses also have individual reactions. */
data class Dialogue(
    val id: String, val unitId: String, val title: String, val partner: String,
    val opening: Turn, val branches: List<Turn>, val ending: List<Turn>
) {
    val total = 2 + ending.size
    val turns = listOf(opening) + branches + ending
    val vocabulary by lazy { if (!id.startsWith("dialogue-de-en-")) turns.flatMap { it.choices }.flatMap { it.phrases } else turns.flatMap { it.choices }.flatMap { reply ->
        reply.phrases.map { it.spokenForm() } + reply.accepted
    }.plus(RuleBasedDialogueEngine.speechPatterns(id.substringAfterLast('-'), turns)).plus(listOf("please", "thank you", "thanks", "yes", "no", "sorry", "i do not know")).distinct() }

    init {
        require(branches.size == opening.choices.size)
        turns.forEach { turn ->
            val groups = turn.choices.flatMap { it.accepted }
            require(groups.none { it.isBlank() } && groups.size == groups.distinct().size) { id }
        }
    }
}

data class Exchange(val prompt: String, val answer: String, val choice: Int, val reaction: String, val firstTry: Boolean,
                    val translatedReaction: String, val feedback: String?, val meaning: Interpretation? = null)

data class Conversation(
    val scene: Dialogue, val id: String = UUID.randomUUID().toString(),
    val exchanges: List<Exchange> = emptyList(), val feedback: String? = null,
    val difficulty: Difficulty = Difficulty.NORMAL, val unrated: Boolean = false,
    val issue: de.luma.grammar.GrammarError? = null, val interpretation: Interpretation? = null,
    val attempts: Int = 0
) {
    val retry get() = feedback != null
    val translation get() = listOfNotNull(exchanges.lastOrNull()?.translatedReaction, turn?.translation).joinToString(" ")
    val complete get() = exchanges.size == scene.total
    val firstTry get() = exchanges.count { it.firstTry }
    val xp get() = Rewards.xp(firstTry, scene.total)
    val turn: Turn? get() = when (exchanges.size) {
        0 -> scene.opening
        1 -> scene.branches[exchanges.first().choice]
        else -> scene.ending.getOrNull(exchanges.size - 2)
    }
    val line get() = listOfNotNull(exchanges.lastOrNull()?.reaction, turn?.prompt).joinToString(" ")

    private fun context() = DialogueContext(scene, checkNotNull(turn), exchanges, difficulty)

    fun respond(input: String) = applyResponse(input, RuleBasedDialogueEngine.evaluate(context(), input))

    suspend fun respond(input: String, engine: DialogueEngine, spoken: Boolean = false) =
        applyResponse(input, engine.respond(context().copy(spoken = spoken), input))

    private fun applyResponse(input: String, response: DialogueResponse): Conversation {
        val current = checkNotNull(turn)
        if (input.isBlank()) return this
        val choice = response.choice ?: return copy(attempts = attempts + if (response.unrated) 0 else 1, unrated = response.unrated, issue = response.issue, interpretation = response.meaning,
            feedback = response.feedback ?: "Versuche es noch einmal.")
        val reply = current.choices[choice]
        val entry = Exchange(line, input.trim(), choice, response.reaction ?: reply.reaction, !retry || unrated,
            response.translation ?: reply.translation, response.feedback, response.meaning)
        return copy(attempts = attempts + 1, exchanges = exchanges + entry, feedback = null, unrated = false,
            issue = response.issue, interpretation = response.meaning)
    }
}
