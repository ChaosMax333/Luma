package de.luma.data

import de.luma.domain.*

// Rebuild the branch from the installed scene. Never persist free text or speech.
data class DialogChoice(val index: Int, val first: Boolean, val item: String?)
data class DialogCheckpoint(val sceneId: String, val id: String, val level: Difficulty,
                            val attempts: Int, val retry: Boolean, val choices: List<DialogChoice>) {
    fun resume(scene: Dialogue): Conversation {
        require(scene.id == sceneId && id.isNotBlank() && choices.size < scene.total && attempts >= choices.size)
        var result = Conversation(scene, id, difficulty = level, attempts = attempts)
        for (choice in choices) {
            val reply = checkNotNull(result.turn).choices[choice.index]
            val meaning = choice.item?.let { Interpretation(DialogueIntent.UNKNOWN, 0.0, entities = Entities(item = it)) }
            val exchange = Exchange(result.line, "Antwort gespeichert", choice.index, reply.reaction,
                choice.first, reply.translation, null, meaning)
            result = result.copy(exchanges = result.exchanges + exchange)
        }
        return if (retry) result.copy(feedback = "Versuche es noch einmal.") else result
    }
}

fun Conversation.progress() = DialogCheckpoint(scene.id, id, difficulty, attempts, retry,
    exchanges.map { DialogChoice(it.choice, it.firstTry, it.meaning?.entities?.item) })
