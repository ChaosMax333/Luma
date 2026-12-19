package de.luma.course

/** A corrected spelling keeps its original storage key. No fuzzy matches or data merges. */
class WordKeys(private val aliases: Map<String, String>) {
    init {
        require(aliases.values.distinct().size == aliases.size)
        aliases.forEach { (current, original) ->
            require(current.isNotBlank() && original.isNotBlank() && original !in aliases)
            require(current.take(5) == original.take(5))
        }
    }

    operator fun get(current: String) = aliases[current] ?: current
}

internal val wordKeys by lazy {
    val aliases = Packs.resource("word-keys-v1")
    WordKeys(json.fromJson(aliases, com.google.gson.JsonObject::class.java)
        .entrySet().associate { it.key to it.value.asString })
}
