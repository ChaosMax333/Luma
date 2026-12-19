package de.luma.domain

import de.luma.course.Skill
import de.luma.grammar.GrammarProgress

enum class Pace(val title: String) {
    AUTO("Automatisch"), START("Sehr einfach"), BASIC("Einfach"), MIDDLE("Mittel"), STRONG("Anspruchsvoll")
}

data class Evidence(val recent: String = "", val skills: Map<Skill,String> = emptyMap()) {
    // Each topic retains only the last twelve outcomes. No timestamps enter placement.
    fun add(skill: Skill, right: Boolean, help: Boolean): Evidence {
        val result = when { !right -> 'x'; help -> '?'; else -> '+' }
        return Evidence((recent+result).takeLast(12),skills + (skill to (skills[skill].orEmpty()+result).takeLast(12)))
    }
    fun need(skill: Skill): Int = skills[skill].orEmpty().takeLast(5).sumOf { c ->
        when (c) { 'x' -> 3L; '?' -> 1L; else -> 0L }
    }.toInt()
}

data class Adaptation(val pace: Pace = Pace.AUTO,val topics: Map<String,Evidence> = emptyMap()) {
    fun record(id: String,skill: Skill,right: Boolean,help: Boolean) =
        copy(topics = topics + (id to (topics[id] ?: Evidence()).add(skill,right,help)))

    fun level(id: String, words: List<UserProgress>, rule: GrammarProgress?): Int {
        if (pace != Pace.AUTO) return pace.ordinal
        val recent = topics[id]?.recent.orEmpty()
        if (recent.length < 4 || recent.takeLast(4).count { it == 'x' } >= 3) return 1
        val ratio = recent.count { it != 'x' }.toDouble() / recent.length
        val help = recent.count { it == '?' }.toDouble() / recent.length
        val mistakes = words.count { it.errors >= 2 && it.stage == 0 }
        val strong = words.count { it.stage >= 2 }
        val known = words.count { it.stage >= 1 }
        val weakRule = rule != null && rule.errors >= 2 && rule.stage < 2
        val score = ratio - help * .45 - minOf(.3, mistakes * .08) - if (weakRule) .15 else 0.0
        return when {
            score >= .84 && recent.length >= 10 && known >= 8 && (strong >= 3 || (rule?.stage ?: 0) >= 2) -> 4
            score >= .72 && recent.length >= 7 && known >= 5 -> 3
            score >= .50 && known >= 2 -> 2
            else -> 1
        }
    }
}

data class TaskInfo(
    val topic: String, val level: Int, val title: String, val hint: String,
    val skill: Skill = Skill.VOCAB, val alternatives: List<String> = emptyList(),
    val rule: String? = null, val audio: String? = null, val strict: Boolean = false,
    val helped: Boolean = false, val repeatWord: Boolean = true, val dialogue: String? = null
)

