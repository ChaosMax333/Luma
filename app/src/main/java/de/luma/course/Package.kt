package de.luma.course

import com.google.gson.Gson
import de.luma.data.dialogues
import de.luma.domain.Interest
import de.luma.grammar.Library
import de.luma.grammar.EnglishQuality

enum class Skill(val label: String) {
    READ("Lesen"), LISTEN("Hören"), SPEAK("Sprechen"), WRITE("Schreiben"), GRAMMAR("Grammatik"), VOCAB("Wortschatz");
    val personal get() = this == WRITE || this == SPEAK
}

enum class TaskKind(val label: String) {
    TEXT("Text verstehen"), AUDIO("Hören"), GAP("Lücke ergänzen"), FORMATION("Wortbildung"),
    SYNONYM("Synonym"), ANTONYM("Gegenteil"), REGISTER("Sprachregister"), CONTEXT("Wortwahl"),
    OPEN("Eigene Antwort"), DICTATION("Diktat"), WORD("Wort zuordnen")
}

data class Descriptor(val code: String, val title: String, val goals: List<String>)
data class Plans(val placement: Int, val final: Int, val practice: Int, val points: Int)
data class Content(val schema: Int, val revision: Int, val source: String, val target: String,
                   val credits: String, val license: String, val levels: List<Descriptor>,
                   val plans: Plans, val fields: List<Field>, val supplement: Supplement? = null)
data class Entry(val term: String, val translation: String, val pos: String, val example: String,
                 val forms: String? = null, val synonyms: List<String>? = null, val antonyms: List<String>? = null,
                 val variant: String? = null, val usage: String? = null, val collocation: String? = null,
                 val gender: String? = null, val article: String? = null, val plural: String? = null,
                 val conjugations: List<String>? = null)
data class Item(val skill: Skill, val kind: TaskKind, val prompt: String, val key: String,
                val context: String? = null, val choices: List<String>? = null, val reason: String? = null,
                val criteria: List<String>? = null)
data class Field(val id: String, val level: String, val chapter: String, val title: String,
                 val goal: String, val rule: String, val scene: String, val interest: String,
                 val tip: String, val words: List<Entry>, val tasks: List<Item>, val assessment: Item,
                 val alphabet: String? = null, val numbers: String? = null, val practice: PracticeSet? = null,
                 val path: FieldPlan? = null)

internal val json by lazy { Gson() }
internal fun String.folded() = java.text.Normalizer.normalize(trim(),java.text.Normalizer.Form.NFC).lowercase().replace('’', '\'')
    .replace(Regex("[.,!?]+"), " ").replace(Regex("\\s+"), " ").trim()

object ContentValidator {
    fun bundled(id: String = ORIGINAL): Content {
        val pack = Packs[id]
        return parse(Packs.resource("$id-v${pack.revision}")).also {
            require("${it.source}-${it.target}" == id && it.revision == pack.revision)
        }
    }

    fun parse(raw: String): Content = try {
        json.fromJson(raw, Content::class.java).also(::validate)
    } catch (e: Exception) {
        throw IllegalArgumentException("Ungültiges Kurspaket · ${e.message}", e)
    }

    private fun unique(values: List<String>) = values.isNotEmpty() &&
        values.map { it.folded() }.let { keys -> "" !in keys && keys.distinct().size == keys.size }

    fun validate(data: Content) {
        require(data.schema == 1 && data.revision > 0) { "Format oder Revision" }
        require(data.source.matches(Regex("[a-z]{2}")) && data.target.matches(Regex("[a-z]{2}")) &&
            data.source != data.target && data.credits.isNotBlank() && data.license.isNotBlank()) { "Herkunft" }
        require(data.levels.map { it.code } == listOf("A1","A2","B1","B2","C1"))
        require(data.levels.all { it.title.isNotBlank() && it.goals.size == Skill.entries.size && unique(it.goals) })
        require(unique(data.fields.map { it.id })) { "Doppelte Lernfelder" }
        with(data.plans) {
            require(points in 1..10 && practice in 1..6 && placement in 1..final && final <= 60)
            data.fields.groupBy { it.level }.values.forEach { group ->
                require(group.size >= final && group.count { it.assessment.skill != Skill.LISTEN } >= placement)
                require(group.map { it.assessment.skill }.toSet().containsAll(Skill.entries.filterNot { it.personal }))
            }
        }
        val course = "${data.source}-${data.target}"
        val topics = if (course == ORIGINAL) Library.topics else requireNotNull(data.supplement).topics()
        val scenes = if (course == ORIGINAL) dialogues else requireNotNull(data.supplement).scenes(course)
        if (course != ORIGINAL) {
            require(unique(topics.map { it.id }) && unique(scenes.map { it.id }))
            require(topics.all { it.id.startsWith(data.target + "-") && it.examples.size >= 3 &&
                it.examples.all { row -> row.sentence != row.wrong } })
            val unitCount = data.fields.distinctBy { it.chapter }.size
            val extra = requireNotNull(data.supplement)
            require(extra.names.size >= 7 && extra.cities.size == extra.names.size &&
                unique(extra.names) && unique(extra.cities))
            require(extra.conversations.all { it.unit in 0 until unitCount })
            require(scenes.all { scene -> scene.turns.all { t -> t.choices.all {
                !extra.phrases[it.intent].isNullOrEmpty()
            } } })
        }
        if (course == "de-fr" && data.revision >= 2) {
            val paths = data.fields.map { requireNotNull(it.path) }
            require(unique(paths.map { it.topic }))
            for (p in paths) {
                require(p.band in 1..4 && p.steps.size == 4 && unique(p.steps))
                require(p.scenes.size >= 2 && unique(p.scenes) &&
                    p.scenes.all { name -> scenes.any { it.id == "dialogue-$course-$name" } })
            }
        }
        data.fields.forEach { f ->
            if (course != ORIGINAL) {
                require(f.id.startsWith(data.target + "-"))
                val set = requireNotNull(f.practice)
                require(listOf(set.de,set.target).all { it.split("{w}").size == 2 && it.replace("{w}","").any(Char::isLetter) })
                require(set.pairs.size >= 4 && unique(set.pairs.map { it[0] }) && unique(set.pairs.map { it[1] }))
                require(f.words.all { (it.pos != "Nomen" || (!it.gender.isNullOrBlank() &&
                    !it.article.isNullOrBlank() && !it.plural.isNullOrBlank())) &&
                    (it.pos != "Verb" || (it.conjugations?.size == 6 && it.conjugations.all(String::isNotBlank))) })
            }
            require(f.id.matches(Regex("[a-z0-9-]+")) && data.levels.any { it.code == f.level })
            require(listOf(f.chapter,f.title,f.tip,f.goal).all { it.isNotBlank() }) { f.id }
            require(topics.any { it.id == f.rule && it.level == f.level } && scenes.any { it.id == "dialogue-${data.source}-${data.target}-${f.scene}" })
            Interest.valueOf(f.interest)
            require(f.words.size >= 3 && unique(f.words.map { it.term }) && unique(f.words.map { it.translation }))
            require(unique(f.words.map { it.example }))
            require(f.words.all { it.example.isNotBlank() && it.pos.isNotBlank() &&
                unique(listOf(it.term) + it.synonyms.orEmpty() + it.antonyms.orEmpty()) })
            if (course == ORIGINAL) require(f.words.all { EnglishQuality.sound(it.example) }) { f.id }
            require(f.tasks.all { it.skill != Skill.LISTEN || !it.context.isNullOrBlank() })
            require(f.tasks.map { it.skill }.toSet() == Skill.entries.toSet() && f.tasks.size == Skill.entries.size)
            require(!f.assessment.skill.personal && f.tasks.none { it.context == f.assessment.context })
            for (q in f.tasks + f.assessment) {
                require(q.prompt.isNotBlank() && q.key.folded().isNotBlank()) { f.id }
                if (course == ORIGINAL) require(EnglishQuality.sound(q.key) &&
                    EnglishQuality.sound(q.context?.replace("___",q.key) ?: q.key)) { f.id }
                val allowed = when (q.skill) {
                    Skill.SPEAK, Skill.WRITE -> listOf(TaskKind.OPEN)
                    Skill.LISTEN -> listOf(TaskKind.AUDIO)
                    Skill.READ -> listOf(TaskKind.TEXT)
                    Skill.GRAMMAR -> listOf(TaskKind.GAP)
                    Skill.VOCAB -> listOf(TaskKind.FORMATION,TaskKind.SYNONYM,TaskKind.ANTONYM,TaskKind.REGISTER,TaskKind.CONTEXT)
                }
                require(q.kind in allowed)
                if (q.skill.personal) {
                    require(q.criteria?.size == 2 && unique(q.criteria) && q.choices == null)
                } else {
                    require(!q.context.isNullOrBlank() && !q.reason.isNullOrBlank())
                    require(q.choices?.size == 3 && q.key in q.choices && unique(q.choices)) { "Optionen in ${f.id}" }
                    if (q.kind == TaskKind.GAP) require(q.context.split("___").size == 2)
                }
            }
        }
    }
}
