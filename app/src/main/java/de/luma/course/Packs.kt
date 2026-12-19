package de.luma.course

import de.luma.data.dialogues
import de.luma.domain.*
import de.luma.grammar.*

const val ORIGINAL = "de-en"

data class Pack(val id: String, val name: String, val locale: String, val slot: Int, val revision: Int) {
    val target get() = id.substringAfter('-')
    val prefix get() = if (id == ORIGINAL) "" else "$id/"
    fun key(value: String) = prefix + value
    fun history(value: String) = if (id == ORIGINAL) value else "$value:$id"
    val content by lazy { ContentValidator.bundled(id) }
    val names get() = if (id == ORIGINAL) Library.names else supplement.names
    val cities get() = if (id == ORIGINAL) Library.cities else supplement.cities
    val supplement get() = requireNotNull(content.supplement)
    val topics by lazy { if (id == ORIGINAL) Library.topics else supplement.topics() }
    val scenes by lazy { if (id == ORIGINAL) dialogues else supplement.scenes(id) }

    fun trainer(): Catalog {
        val fields = content.fields
        val units = fields.map { it.chapter }.distinct().mapIndexed { i,title -> CourseUnit("$id-u$i",id,i,title) }
        val lessons = fields.mapIndexed { i,f ->
            Lesson("$id-${f.id}",units.first { it.title == f.chapter }.id,i,f.title,1)
        }
        val words = lessons.zip(fields).flatMap { (lesson,f) ->
            f.practice!!.pairs.map { Vocabulary(wordKeys["${lesson.id}-${it[1]}"],lesson.id,it[0],it[1]) }
        }
        val patterns = lessons.zip(fields).flatMap { (lesson,f) ->
            listOfNotNull(Frame(f.practice!!.de,f.practice.target),frenchContexts[f.id]).mapIndexed { i,frame ->
                ExerciseTemplate(lesson.id + if (i == 0) "-frame" else "-extra",lesson.id,"phrase",frame.source,frame.target)
            }
        }
        return Catalog(Packs.languages,Packs.courses,units,lessons,words,
            listOf(GrammarRule("$id-phrase",id,1,"","","phrase")),patterns)
    }
}

// Every alternative fits all four expressions of its own French practice group.
private val frenchContexts = mapOf(
    "fr-salut" to Frame("Sie sagt „{w}“","Elle dit {w}"),
    "fr-nom" to Frame("Wir besuchen {w}","Nous visitons {w}"),
    "fr-famille" to Frame("Sie hat {w}","Elle a {w}"),
    "fr-heure" to Frame("Ich komme um {w} an","J’arrive à {w}"),
    "fr-matin" to Frame("Am Abend {w}","Le soir, je {w}"),
    "fr-pause" to Frame("Am Sonntag {w}","Le dimanche, je {w}"),
    "fr-marche" to Frame("Sie sucht {w}","Elle cherche {w}"),
    "fr-repas" to Frame("Wir kaufen {w}","Nous achetons {w}"),
    "fr-cafe" to Frame("Sie bestellt {w}","Elle commande {w}"),
    "fr-rue" to Frame("Wir sehen {w}","Nous voyons {w}"),
    "fr-hotel" to Frame("Wir möchten {w}","Nous voudrions {w}"),
    "fr-train" to Frame("Wir möchten {w}","Nous voulons {w}")
)

object Packs {
    internal fun resource(name: String) = checkNotNull(javaClass.getResourceAsStream("/courses/$name.json"))
        .bufferedReader().use { it.readText() }
    val all = json.fromJson(resource("index-v1"),Array<Pack>::class.java).map { it.copy() }.also { packs ->
        require(packs.map { it.slot }.distinct().size == packs.size && packs.first().id == ORIGINAL && packs.first().slot == 1)
        require(packs.all { it.id.matches(Regex("de-[a-z]{2}")) && it.slot > 0 && it.locale.substringBefore('-') == it.target })
        require(packs.distinctBy { it.id }.size == packs.size)
    }
    val languages = listOf(Language("de","Deutsch")) + all.map { Language(it.target,it.name) }
    val courses = all.map { Course(it.id,"de",it.target) }
    operator fun get(id: String) = all.first { it.id == id }
    fun byField(key: String) = all.firstOrNull { it.id != ORIGINAL && key.startsWith(it.target + "-") } ?: all.first()
    fun byLesson(key: String) = all.firstOrNull { key.startsWith(it.id + "-") } ?: all.first()
    fun topic(id: String) = byField(id).topics.first { it.id == id }
}

data class PracticeSet(val de: String, val target: String, val pairs: List<List<String>>)
data class RuleText(val id: String, val title: String, val usage: String, val rule: String,
                    val exception: String, val hint: String, val examples: List<List<String>>)
data class Step(val prompt: String,val translation: String,val goal: String,val replies: List<List<String>>) {
    fun turn() = Turn(prompt,goal,replies.map { Reply(listOf(it[0]),it[1],it[2],it[3]) },translation)
}
data class Scenario(val id: String,val unit: Int,val title: String,val partner: String,val steps: List<Step>)
data class Supplement(val names: List<String>,val cities: List<String>,
                      val rules: List<RuleText>,val conversations: List<Scenario>,
                      val phrases: Map<String,List<String>>) {
    fun topics() = rules.map { r ->
        GrammarTopic(r.id,"A1",r.title,r.usage,r.rule,r.exception,r.hint,
            r.examples.map {
                require(it.size in 2..3 && it[0].count { c -> c == '|' } == 1 &&
                    it[0].substringBefore('|').contains('[') && it[0].substringAfter('|').contains(']') &&
                    it[1].isNotBlank()) { "Beispiel in ${r.id}" }
                GrammarExample(it[0],it[1],it.getOrNull(2))
            })
    }
    fun scenes(course: String) = conversations.map { scene ->
        val turns = scene.steps.map { it.turn() }
        val n = turns.first().choices.size
        Dialogue("dialogue-$course-${scene.id}","$course-u${scene.unit}",scene.title,scene.partner,
            turns.first(),turns.drop(1).take(n),turns.drop(n+1))
    }
}
