package de.luma.domain

import de.luma.course.wordKeys

import de.luma.course.Packs
import de.luma.course.json

object A1Courses {
    fun topics(target: String) = when (target) {
        "en" -> EnglishA1.topics
        "fr" -> FrenchA1.topics
        else -> emptyList()
    }
    fun load(t: A1Topic) = if (t.french) FrenchA1.load(t) else EnglishA1.load(t)
    fun story(id: String) = if (id.startsWith("fr-")) "fr-a1-"+id.removePrefix("fr-") else "a1-$id"
    fun total(target: String) = if (target == "fr") "1.200" else "1.000"
}

object FrenchA1 {
    const val WORD_COUNT = 1200
    private fun read(id: String) = requireNotNull(javaClass.getResourceAsStream("/fr-a1/$id-v1.json"))
        .bufferedReader().use { it.readText() }
    val topics by lazy {
        json.fromJson(read("index"),Array<A1Topic>::class.java).toList().also { all ->
            require(all.size * 40 == WORD_COUNT && all.distinctBy { it.id }.size == all.size)
            all.forEach { t ->
                require(t.french && t.rule.startsWith("fr-") && Packs.topic(t.rule).level == "A1")
                require(t.choices.distinct().size == 3 && t.answer in t.choices)
                require(t.answers.size >= 2 && t.distractors.none { it in t.answers })
            }
        }
    }

    private data class Row(val entry: A1Term,val part: String,val band: Int,val examples: List<Frame>)
    private val cache = LinkedHashMap<String,List<A1Word>>()
    @Synchronized fun load(topic: A1Topic): List<A1Word> {
        require(topic in topics)
        return cache.getOrPut(topic.id) {
            if (cache.size == 2) cache.remove(cache.keys.first())
            val items = json.fromJson(read(topic.id.removePrefix("fr-")),Array<Row>::class.java)
            items.map { r ->
                val w = r.entry
                require(r.band in 1..4 && r.examples.size == 2 && w.german.isNotBlank() && w.term.isNotBlank())
                val v = Vocabulary(wordKeys[topic.lesson+"/"+w.term.lowercase()],topic.lesson,w.german,w.term)
                A1Word(w,v,r.part,r.band,r.examples)
            }.also { require(it.size == 40 && it.distinctBy { row -> row.word.id }.size == 40) }
        }
    }
}
