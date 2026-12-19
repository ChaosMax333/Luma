package de.luma.data

import de.luma.course.wordKeys

import de.luma.domain.*

/** Each verb is paired only with objects that fit both languages without an article. */
object English {
    private val units = listOf(
        "Essen und Trinken", "Unterwegs in der Stadt", "Auf dem Markt", "Zeit für dich",
        "Leute kennenlernen", "Auf Reisen", "Lernen und Arbeiten", "Pläne und Meinungen",
        "Digitaler Alltag"
    )
        .mapIndexed { i, name -> CourseUnit("de-en-u$i", "de-en", i, name) }

    private val rules = listOf(
        GrammarRule("de-en-i", "de-en", 1, "Ich", "I", "first"),
        GrammarRule("de-en-we", "de-en", 1, "Wir", "We", "plural"),
        GrammarRule("de-en-he", "de-en", 2, "Er", "He", "third"),
        GrammarRule("de-en-mia", "de-en", 2, "Mia", "Mia", "third")
    )

    private data class Verb(val first: String, val plural: String, val third: String, val base: String, val s: String)
    private val like = Verb("mag", "mögen", "mag", "like", "likes")
    private val buy = Verb("kaufe", "kaufen", "kauft", "buy", "buys")
    private val see = Verb("sehe", "sehen", "sieht", "see", "sees")
    private val eat = Verb("esse", "essen", "isst", "eat", "eats")

    fun catalog(): Catalog {
        val lessons = mutableListOf<Lesson>()
        val words = mutableListOf<Vocabulary>()
        val templates = mutableListOf<ExerciseTemplate>()

        fun lesson(unit: Int, id: String, title: String, verbs: List<Verb>, vararg pairs: Pair<String, String>) {
            val position = unit * 6 + lessons.count { it.unitId == units[unit].id }
            val key = "de-en-$id"
            lessons += Lesson(key, units[unit].id, position, title, if (lessons.size < 3) 1 else 2)
            pairs.forEach { (de, en) -> words += Vocabulary(wordKeys["$key-$en"], key, de, en) }
            verbs.forEach { v ->
                fun pattern(form: String, de: String, en: String) {
                    templates += ExerciseTemplate(
                        "$key-${v.base}-$form", key, form, "{s} $de {w}", "{s} $en {w}"
                    )
                }
                pattern("first", v.first, v.base)
                pattern("plural", v.plural, v.base)
                pattern("third", v.third, v.s)
            }
        }

        lesson(0, "drinks", "Getränke", listOf(Verb("trinke", "trinken", "trinkt", "drink", "drinks"), like),
            "Wasser" to "water", "Tee" to "tea", "Kaffee" to "coffee", "Milch" to "milk", "Saft" to "juice")
        lesson(0, "food", "Frühstück", listOf(eat, like),
            "Brot" to "bread", "Eier" to "eggs", "Käse" to "cheese", "Müsli" to "muesli", "Honig" to "honey")
        lesson(1, "animals", "Tiere im Park", listOf(see, like),
            "Hunde" to "dogs", "Katzen" to "cats", "Vögel" to "birds", "Enten" to "ducks", "Füchse" to "foxes")
        lesson(1, "city", "In der Stadt", listOf(see, Verb("zähle", "zählen", "zählt", "count", "counts")),
            "Autos" to "cars", "Busse" to "buses", "Brücken" to "bridges", "Häuser" to "houses", "Züge" to "trains")
        lesson(2, "fruit", "Frisches Obst", listOf(eat, buy),
            "Äpfel" to "apples", "Birnen" to "pears", "Erdbeeren" to "strawberries", "Bananen" to "bananas", "Kirschen" to "cherries")
        lesson(2, "veg", "Gemüse", listOf(eat, buy),
            "Kartoffeln" to "potatoes", "Tomaten" to "tomatoes", "Zwiebeln" to "onions", "Karotten" to "carrots", "Gurken" to "cucumbers")
        lesson(3, "clothes", "Kleidung", listOf(buy, Verb("trage", "tragen", "trägt", "wear", "wears")),
            "Schuhe" to "shoes", "Socken" to "socks", "Hüte" to "hats", "Kleider" to "dresses", "Jacken" to "jackets")
        lesson(3, "read", "Lesestoff", listOf(buy, Verb("lese", "lesen", "liest", "read", "reads")),
            "Bücher" to "books", "Zeitungen" to "newspapers", "Zeitschriften" to "magazines", "Romane" to "novels", "Comics" to "comics")

        conversationTopics.forEach { topic ->
            val unit = units[topic.unit]
            val key = "de-en-${topic.id}"
            val position = topic.unit * 6 + lessons.count { it.unitId == unit.id }
            lessons += Lesson(key, unit.id, position, topic.title, 2 + topic.unit / 3)
            topic.words.forEach { (de, en) -> words += Vocabulary(wordKeys["$key-$en"], key, de, en) }
            topic.frames.forEachIndexed { index, (de, en) ->
                templates += ExerciseTemplate("$key-frame-$index", key, "phrase", de, en)
            }
        }
        lessons.sortBy { it.position }
        return Catalog(
            de.luma.course.Packs.languages, de.luma.course.Packs.courses, units, lessons, words, rules, templates
        )
    }
}
