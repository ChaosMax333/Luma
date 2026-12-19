package de.luma.domain

import java.util.UUID

/** One bounded retry per missed question. Only first attempts contribute to the score. */
data class Session(
    val lessonId: String,
    val training: Boolean,
    val queue: List<Exercise>,
    val id: String = UUID.randomUUID().toString(),
    val total: Int = queue.size,
    val index: Int = 0,
    val correct: Int = 0,
    val missedWords: Set<String> = emptySet(),
    val verdict: Boolean? = null,
    val fixed: Int = 0,
    val mode: Mode = if (training) Mode.TRAINING else Mode.LESSON,
    val seed: Int = 0,
    val poolIds: List<String> = queue.map { it.word.id }.distinct(),
    val answers: List<Boolean> = emptyList(),
    val prior: Int = 0,
    val priorCorrect: Int = 0,
    val bonusXp: Int = 0,
    val activeMillis: Long = 0,
    val speaking: Boolean = false,
    val completedKeys: Set<String> = emptySet(),
    val audioEnabled: Boolean = false,
    val reviewOnly: Boolean = false,
    val fieldStep: Int = 0
) {
    val question get() = queue[index]
    val last get() = index == queue.lastIndex
    val answered get() = prior + answers.size
    val deep get() = mode == Mode.DEEP
    val xp get() = if (deep) (priorCorrect + correct) * 5 else Rewards.xp(correct, total) + bonusXp
    val pending get() = if (deep) 0 else if (last && verdict != null) xp else correct * 5

    fun more(questions: List<Exercise>): Session {
        check(deep && last && verdict != null && questions.isNotEmpty())
        return copy(completedKeys = completedKeys + queue.map { it.fingerprint },queue = questions, total = questions.size, prior = answered, priorCorrect = priorCorrect + correct,
            answers = emptyList(), index = 0, correct = 0, verdict = null, missedWords = emptySet(), fixed = 0)
    }

    fun history(recent: Set<String>) = TaskHistory(completedKeys + queue.map { it.fingerprint },recent,queue.last())

    fun graded(results: Map<String, Boolean>): Session {
        check(verdict == null && results.isNotEmpty())
        val passed = results.values.all { it }
        val retry = question.correction
        return copy(
            queue = if (!passed && !retry && mode.corrections) queue + question.copy(correction = true) else queue,
            correct = correct + if (passed && !retry) 1 else 0,
            fixed = fixed + if (passed && retry) 1 else 0,
            missedWords = missedWords + results.filterValues { !it }.keys,
            answers = answers + passed, verdict = passed
        )
    }

    fun next(): Session {
        check(verdict != null && !last)
        return copy(index = index + 1, verdict = null)
    }

    fun withoutAudio() = copy(audioEnabled = false,queue = queue.mapIndexed { i,q -> if (i < index) q else q.silent() })
}
