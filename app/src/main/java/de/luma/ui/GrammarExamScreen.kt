package de.luma.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import de.luma.grammar.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExamPage(s: LearningState, vm: LearningViewModel, exam: GrammarExam) {
    key(exam.id, exam.index, exam.showing) {
        val q = exam.current
        var draft by rememberSaveable { mutableStateOf(exam.draft) }
        var uncertainInput by rememberSaveable { mutableStateOf("") }
        val ordered = q.format == Format.ORDER
        val order = if (ordered) draft.split(",").mapNotNull { it.toIntOrNull() } else emptyList()
        val answer = if (ordered) order.joinToString(" ") { q.options[it] } else draft
        val focus = LocalFocusManager.current
        fun pause() { if (!s.busy) vm.pauseGrammar(draft) }
        BackHandler { pause() }
        PageColumn {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Label(if (exam.training) "Training" else "Prüfung") }
                Text("${exam.index + 1} / ${exam.questions.size}")
                TextButton(onClick = ::pause, enabled = !s.busy) { Text("Pause") }
            }
            Meter(exam.answers.size.toFloat() / exam.questions.size, motion = !s.isFocus && s.options.animate)
            Heading(q.format.label)
            Panel {
                Label(q.topic.title)
                Text(q.prompt, style = type.titleLarge)
                if (q.format == Format.TRANSFORM || q.format == Format.GAP || q.format == Format.FIX) Hint(q.example.german)
            }
            if (exam.showing) {
                val last = exam.answers.last()
                Action(if (exam.answers.size == exam.questions.size) "Auswerten" else "Weiter", !s.busy) {
                    vm.continueGrammar(exam)
                }
                Solution(s, vm, q, last)
                if (exam.training && !ordered && q.options.isEmpty() && !q.short) {
                    AnswerHint(s.course.target, last.input)
                }
            } else {
                if (ordered) {
                    Panel(color = colors.primaryContainer) {
                        if (order.isEmpty()) Hint("Tippe die Wörter in der richtigen Reihenfolge an.")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            order.forEach { index ->
                                Choice(q.options[index], true, enabled = !s.busy) { draft = (order - index).joinToString(",") }
                            }
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        q.options.forEachIndexed { index, text ->
                            if (index !in order) Choice(text, false, enabled = !s.busy) { draft = (order + index).joinToString(",") }
                        }
                    }
                    Hint("Zum Zurücklegen ein Wort oben antippen.")
                } else if (q.options.isNotEmpty()) {
                    q.options.forEach { Choice(it, it == draft, Modifier.fillMaxWidth(), !s.busy) { draft = it } }
                } else {
                    OutlinedTextField(draft, { draft = it.take(400) }, modifier = Modifier.fillMaxWidth(),
                        enabled = !s.busy, label = { Text("Dein Satz auf ${s.language}") },
                        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false))
                    if (exam.training && !q.short) WritingCheck(s,vm,draft) { draft = it.take(400) }
                }
                val ready = !s.busy && answer.isNotBlank() && (!ordered || order.size == q.options.size)
                Action(if (exam.training) "Prüfen" else "Antwort abgeben", ready) {
                    focus.clearFocus()
                    uncertainInput = answer
                    vm.gradeGrammar(exam, answer)
                }
                if (s.uncertain && uncertainInput == answer) {
                    Hint("Diese Antwort kann ich offline nicht sicher bewerten. Formuliere sie anders oder lass die Aufgabe ohne Wertung.")
                    OutlinedButton(onClick = { vm.gradeGrammar(exam, answer, true) }, enabled = ready) { Text("Ohne Wertung weiter") }
                }
            }
        }
    }
}

@Composable
private fun Solution(s: LearningState, vm: LearningViewModel, q: GrammarExercise, a: Attempt) {
    Panel(color = when (a.correct) {
        true -> colors.primaryContainer
        false -> colors.errorContainer
        null -> colors.secondaryContainer
    }) {
        Heading(when (a.correct) { true -> "Richtig!"; false -> "Noch einmal üben"; null -> "Ohne Wertung" })
        Text("Deine Antwort · ${a.input}")
        Text("Beispiel · ${q.example.sentence}")
        if (a.correct != true) Hint(q.topic.hint)
    }
    if (!q.short) WritingCheck(s,vm,a.input)
    val issue by produceState<GrammarError?>(null,q,a) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { q.grade(a.input).issue }
    }
    issue?.let { GrammarFeedback(s,vm,a.input,it) }
    if (a.correct != true && issue?.ruleId != q.ruleId) {
        Panel {
            Text(q.topic.rule)
            SaveRule(s, vm, q.topic)
            MiniTask(s, vm, q.topic)
        }
    }
}

@Composable
internal fun ReviewPage(s: LearningState, vm: LearningViewModel, exam: GrammarExam) {
    val result = exam.result
    PageColumn {
        Title("Auswertung", vm::back)
        RoundHighlights(s,exam.id,result.xp)
        Panel(color = colors.primaryContainer) {
            Heading(result.percent?.let { "${result.right} / ${result.counted} Punkte · $it %" } ?: "Keine bewerteten Aufgaben")
            Text("${result.right} richtig · ${result.wrong} falsch · ${result.skipped} ohne Wertung")
        }
        Heading("Stärken")
        Hint(result.strengths.joinToString { s.byRule.getValue(it).title }.ifBlank { "Noch keine durchgehend richtige Regel." })
        Heading("Schwächen und häufige Fehler")
        if (result.mistakes.isEmpty()) Hint("Keine bewerteten Fehler.")
        else {
            Hint("Empfohlene Wiederholungslektionen, nach Fehlerzahl sortiert")
            result.mistakes.forEach { (id, count) ->
                Link("${s.byRule.getValue(id).title} · $count ×") { vm.navigate(Page.TOPIC, id) }
            }
        }
        Action("Zur Grammatik") { vm.navigate(Page.GRAMMAR) }
        Heading("Lösungen")
        exam.questions.forEachIndexed { i, q ->
            var open by rememberSaveable(exam.id, i) { mutableStateOf(false) }
            val a = exam.answers[i]
            val mark = when (a.correct) { true -> "✓"; false -> "×"; null -> "–" }
            Link("$mark  ${i+1} · ${q.topic.title}") { open = !open }
            if (open) {
                Text(q.prompt)
                Solution(s, vm, q, a)
            }
        }
    }
}
