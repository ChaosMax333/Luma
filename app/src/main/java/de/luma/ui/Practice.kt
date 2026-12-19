package de.luma.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import de.luma.domain.*

private fun Kind.instruction(language: String) = when (this) {
    Kind.CHOICE -> "Was heißt das auf $language?"
    Kind.GAP -> "Ergänze das fehlende Wort."
    Kind.WORD -> "Übersetze das Wort."
    Kind.SENTENCE -> "Übersetze den Satz."
    Kind.ORDER -> "Bilde den Satz auf $language."
    Kind.MATCH -> "Verbinde die Wortpaare."
    Kind.LISTEN -> "Was hörst du?"
    Kind.SPEAK -> "Sprich auf $language nach."
}

@Composable
fun Practice(s: LearningState, vm: LearningViewModel, speech: Speech?, paused: Boolean, exit: () -> Unit) {
    val session = checkNotNull(s.session)
    val q = session.question
    key(session.id, session.prior + session.index, q.kind) {
        var input by if (q.kind == Kind.SPEAK) remember { mutableStateOf("") }
            else rememberSaveable { mutableStateOf("") }
        var order by rememberSaveable { mutableStateOf(intArrayOf()) }
        var assigned by rememberSaveable { mutableStateOf(IntArray(q.pairs.size) { -1 }) }
        val checked = session.verdict != null
        val info = q.info
        var hint by rememberSaveable { mutableStateOf(info?.helped == true) }
        var reveal by rememberSaveable { mutableStateOf(false) }
        val rate = if (info?.level == 1) .72f else 1f
        val editable = !checked && !s.busy
        val focus = LocalFocusManager.current
        val answer = if (q.kind == Kind.ORDER) order.joinToString(" ") { q.options[it] } else input
        val complete = when (q.kind) {
            Kind.MATCH -> assigned.all { it >= 0 }
            Kind.ORDER -> order.size == q.options.size
            else -> input.isNotBlank()
        }
        fun checkAnswer() {
            if (!editable || !complete) return
            focus.clearFocus()
            val matches = q.pairs.indices.associate { q.pairs[it].id to q.options[assigned[it]] }
            vm.submit(answer, matches)
        }

        val scroll = rememberScrollState()
        LaunchedEffect(checked, scroll.maxValue) {
            if (checked && scroll.maxValue != Int.MAX_VALUE) scroll.scrollTo(scroll.maxValue)
        }
        PageColumn(scroll) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = exit, enabled = !s.busy) { Icon(Icons.Default.Close, "Runde verlassen") }
                Box(Modifier.weight(1f)) {
                    Meter((session.index + if (checked) 1f else 0f) / session.queue.size, motion = !s.isFocus && s.options.animate)
                }
                Text("   ${session.index + 1} / ${session.queue.size}", style = type.labelLarge)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    Label(when {
                        session.deep -> "${session.answered} gelöst · ${session.xp} XP"
                        q.correction -> "Wiederholung · Noch einmal"
                        s.isFocus -> "Etappe ${session.index / 3 + 1} von ${(session.queue.size + 2) / 3}"
                        session.total >= 15 -> LessonPhase.at(session.index,session.total).label
                        else -> session.mode.label
                    })
                }
                TextButton(onClick = vm::pauseRound, enabled = !s.busy && !paused) { Text("Pause") }
            }
            if (info != null) Label("A1.${info.level}")
            if (!checked && !q.correction && !session.speaking && session.total >= 15) {
                val batch = remember(session.id,session.index) {
                    val phase = LessonPhase.at(session.index,session.total)
                    session.queue.subList(session.index,((phase.ordinal+1)*session.total+5)/6)
                        .filter { it.info?.repeatWord != false }.flatMap { it.pairs.ifEmpty { listOf(it.word) } }
                        .distinctBy { it.id }.filter { it.id !in s.data.progress }.take(3)
                }
                if (batch.isNotEmpty()) {
                    var expanded by rememberSaveable { mutableStateOf(false) }
                    TextButton(onClick = {
                        expanded = !expanded
                        if (expanded && info != null && !info.helped) vm.hint()
                    },enabled = editable) { Text(if (expanded) "Wortliste schließen" else "Neue Wörter ansehen") }
                    if (expanded) Panel {
                        batch.forEach { w -> Text(w.source+"  →  "+w.target) }
                    }
                }
            }
            Heading(info?.title ?: if (q.reverse) "Was heißt das auf Deutsch?" else q.kind.instruction(s.language))
            if (q.kind != Kind.SPEAK && q.prompt.isNotEmpty()) Panel {
                Text(q.prompt, style = type.headlineSmall, fontWeight = FontWeight.SemiBold)
            }
            if (!checked && info?.audio != null) {
                if (speech?.ready == true) {
                    Action("Anhören",editable) { speech.speak(info.audio,rate) }
                    TextButton(onClick = { speech.speak(info.audio,.68f) }) { Text("Langsam hören") }
                }
                TextButton(onClick = vm::skipAudio,enabled = editable) { Text("Ohne Ton weiter") }
            }
            when (q.kind) {
                Kind.CHOICE, Kind.GAP -> Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    q.options.forEach { option ->
                        Choice(option, input == option, Modifier.fillMaxWidth(), editable) { input = option }
                    }
                }
                Kind.SPEAK -> SpeakingExercise(s.catalog, q, speech, editable, paused, input,
                    { input = it }, vm::switchToWriting)
                Kind.ORDER -> Ordering(q, order, editable) { order = it }
                Kind.MATCH -> Matching(q, assigned, editable) { assigned = it }
                else -> {
                    if (q.kind == Kind.LISTEN) {
                        if (speech?.ready == true) {
                            OutlinedButton(onClick = { speech.speak(q.solution,rate) }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.PlayArrow, null)
                                Text(if (info == null) "Wort anhören" else "Satz anhören")
                            }
                        } else Hint("Die Offline-Stimme ist nicht verfügbar.")
                        if (editable) TextButton(onClick = vm::skipAudio) { Text("Ohne Ton weiter") }
                    }
                    OutlinedTextField(
                        value = input, onValueChange = { input = it }, readOnly = !editable,
                        label = { Text("Deine Antwort auf ${s.language}") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { checkAnswer() }),
                        shape = round, modifier = Modifier.fillMaxWidth()
                    )
                    if (!checked && q.kind in setOf(Kind.SENTENCE,Kind.WORD)) WritingCheck(s,vm,input) {
                        input = it
                        if (info != null && !hint) { hint = true; vm.hint() }
                    }
                }
            }
            val motion = s.options.animate && !s.isFocus
            AnimatedVisibility(visible = checked,
                enter = if (motion) fadeIn(tween(160)) + scaleIn(initialScale = 0.97f) else EnterTransition.None,
                exit = ExitTransition.None) {
                val passed = session.verdict == true
                Panel(Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = if (passed) colors.primaryContainer else colors.errorContainer) {
                    Heading(when {
                        s.understood -> "Inhalt richtig · Form verbessern"
                        !passed -> "So geht’s"
                        s.isFocus && ((session.index + 1) % 3 == 0 || session.last) -> "Richtig! Etappe geschafft."
                        else -> "Richtig!"
                    })
                    Text(q.solution)
                    if (!passed && info?.rule != null) Hint(s.byRule.getValue(info.rule).rule)
                    else if (!passed && info != null && !info.repeatWord) Hint(info.hint)
                    else if (!passed) Hint(when {
                        q.kind == Kind.MATCH -> "Die Paare stehen jeweils in einer Zeile."
                        q.kind == Kind.LISTEN || q.kind == Kind.SPEAK -> "Achte auf alle Wörter und ihre Reihenfolge."
                        s.course.target == "en" && (q.solution.startsWith("He ") || q.solution.startsWith("Mia ")) -> "Bei he, she oder einem Namen bekommt das Verb im Simple Present meist ein -s."
                        q.solution.endsWith("?") -> "Vergleiche bei der Frage besonders das erste Wort und die Stellung des Subjekts."
                        else -> "Merke dir „${q.word.source}“ als „${q.word.target}“."
                    })
                    if (info?.dialogue != null && passed) Hint("Mit dem Rollenspiel im Thema kannst du das Gespräch weiterüben.")
                    if (session.deep && session.last) Hint("Etappe beendet. Du kannst direkt weitermachen oder hier aufhören.")
                }
            }
            if (checked && !q.reverse && s.issue == null && q.kind in setOf(Kind.WORD, Kind.SENTENCE, Kind.LISTEN)) {
                AnswerHint(s.course.target, input, q.kind == Kind.WORD || !q.solution.contains(' '))
            }
            if (s.uncertain) Hint("Diese Formulierung kann ich offline nicht sicher bewerten. Kein Punktabzug. Versuche eine andere Formulierung.")
            if (!checked && (info != null || s.uncertain || session.total >= 15 && q.kind != Kind.MATCH && q.kind != Kind.SPEAK)) {
                if (!hint) TextButton(onClick = { hint = true; if (info != null) vm.hint() },enabled = editable) {
                    Text("Hinweis anzeigen")
                } else {
                    Hint(info?.hint ?: "Achte auf die Reihenfolge. Die Lösung beginnt mit „${q.solution.first()}“.")
                    if (reveal) Text("Mögliche Lösung · ${q.solution}")
                    else TextButton(onClick = { reveal = true }) { Text("Beispiel anzeigen") }
                }
            }
            s.issue?.let { GrammarFeedback(s, vm, it.first, it.second) }
            if (checked) Action(if (session.last && !session.deep) "Runde abschließen" else "Weiter", !s.busy, vm::next)
            else Action("Prüfen", complete && editable, ::checkAnswer)
            if (session.deep) OutlinedButton(onClick = vm::endRound, enabled = !s.busy, modifier = Modifier.fillMaxWidth()) {
                Text("Deep Focus beenden")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Ordering(q: Exercise, order: IntArray, editable: Boolean, update: (IntArray) -> Unit) {
    Panel {
        if (order.isEmpty()) Hint("Tippe die Wörter der Reihe nach an.")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            order.forEach { i ->
                Choice(q.options[i], true, enabled = editable) { update(order.filter { it != i }.toIntArray()) }
            }
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        q.options.forEachIndexed { i, part ->
            if (i !in order) Choice(part, false, enabled = editable) { update(order + i) }
        }
    }
    Hint("Tippe ein eingesetztes Wort an, um es zurückzulegen.")
}

@Composable
private fun Matching(q: Exercise, assigned: IntArray, editable: Boolean, update: (IntArray) -> Unit) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    Hint("Wähle links ein Wort und rechts die Übersetzung. Gleiche Zahlen gehören zusammen.")
    q.pairs.forEachIndexed { i, word ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Choice("${i + 1}  ${word.source}", selected == i, Modifier.weight(1f), editable) { selected = i }
            val partner = assigned.indexOf(i)
            val prefix = if (partner < 0) "" else "${partner + 1}  "
            Choice(prefix + q.options[i], partner >= 0, Modifier.weight(1f), editable) {
                val next = assigned.copyOf()
                if (partner >= 0) next[partner] = -1
                next[selected] = i
                selected = next.indexOf(-1).takeIf { it >= 0 } ?: selected
                update(next)
            }
        }
    }
}
