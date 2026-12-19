package de.luma.domain

import de.luma.grammar.ExerciseQuality

/** One aligned pair of sentences after choosing the subject, before inserting the vocabulary. */
data class Frame(val source: String, val target: String) {
    fun sourceFor(word: Vocabulary): String {
        val text = source.replace("{w}", word.source)
        return if (text.endsWith('?')) text else "$text."
    }

    fun targetFor(word: Vocabulary) = target.replace("{w}", word.target)
}

fun Catalog.frames(lesson: Lesson, level: Int): List<Frame> {
    val course = courseFor(lesson)
    return templates.filter { it.lessonId == lesson.id }.flatMap { template ->
        if (template.form == "phrase") listOf(Frame(template.sourcePattern, template.targetPattern))
        else rules.filter { it.courseId == course && it.form == template.form && it.difficulty <= level }
            .map { rule ->
                Frame(template.sourcePattern.replace("{s}", rule.sourceSubject),
                    template.targetPattern.replace("{s}", rule.targetSubject))
            }
    }
}

fun String.spokenForm() = lowercase().replace('’', '\'').filter {
    it.isLetterOrDigit() || it.isWhitespace() || it == '\''
}.trim().replace(Regex("\\s+"), " ")

// Literal tokens avoid differences between Android ICU and the JVM regex parser.
internal fun ExerciseTemplate.validSlots(): Boolean {
    fun valid(pattern: String): Boolean {
        val rest = pattern.replaceFirst("{s}", "").replaceFirst("{w}", "")
        return ("{s}" in pattern) == (form != "phrase") && "{w}" in pattern &&
            '{' !in rest && '}' !in rest && (form != "phrase" || rest.any { it.isLetter() })
    }
    return valid(sourcePattern) && valid(targetPattern)
}

/** Prepare an in-memory training pool without changing persisted vocabulary or history. */
fun Catalog.playable(): Catalog {
    val valid = lessons.filter { lesson ->
        val quality = ExerciseQuality.forLesson(lesson.id)
        val unit = units.firstOrNull { it.id == lesson.unitId }
        val group = wordsFor(lesson.id)
        val patterns = templates.filter { it.lessonId == lesson.id }
        val forms = rules.filter { it.courseId == unit?.courseId }
        unit != null && courses.any { it.id == unit.courseId } &&
            group.size >= 4 && group.distinctBy { it.id }.size == group.size &&
            group.all { it.source.isNotBlank() && it.target.isNotBlank() } &&
            group.distinctBy { normalize(it.source) }.size == group.size &&
            group.distinctBy { normalize(it.target) }.size == group.size &&
            forms.any { it.difficulty == 1 } && patterns.isNotEmpty() && patterns.all { it.validSlots() } &&
            (patterns.all { it.form == "phrase" } || forms.all { rule -> patterns.any { it.form == rule.form } }) &&
            (group.all(quality::trustedWord) &&
                patterns.all(quality::trustedTemplate) && forms.all(quality::trustedRule)) &&
            frames(lesson, lesson.difficulty).isNotEmpty()
    }
    val ids = valid.map { it.id }.toSet()
    return copy(lessons = valid, words = words.filter { it.lessonId in ids },
        templates = templates.filter { it.lessonId in ids })
}
