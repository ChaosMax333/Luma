package de.luma.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.luma.course.*

@Composable
fun CoursePractice(s: LearningState, vm: LearningViewModel, speech: Speech?, rest: Boolean, dismiss: () -> Unit) {
    val run = s.ger?.active ?: return
    key(run.id,run.index) {
        val card = run.current
        val q = card.question
        val focus = LocalFocusManager.current
        var text by (if (q.skill == Skill.SPEAK) remember { mutableStateOf("") }
            else rememberSaveable { mutableStateOf(run.draft) })
        var spoken by rememberSaveable { mutableStateOf(false) }
        var compare by remember { mutableStateOf(false) }
        var heard by rememberSaveable { mutableStateOf(false) }
        var first by remember { mutableStateOf(false) }
        var second by remember { mutableStateOf(false) }
        val listening = q.skill == Skill.LISTEN
        val usable = !s.busy && !rest
        fun edit(value: String) {
            text = value.take(1500)
            if (q.skill != Skill.SPEAK) vm.courseDraft(run,text)
        }
        fun pause() {
            speech?.stop()
            vm.pauseCourse(if (q.skill == Skill.SPEAK) "" else text)
        }
        BackHandler { if (usable) pause() }
        DisposableEffect(speech) { onDispose { speech?.stop() } }
        LaunchedEffect(rest) { if (rest) speech?.stop() }
        if (rest) AlertDialog(onDismissRequest = { dismiss(); vm.postponeBreak() },
            title = { Text("Eine Pause einlegen?") },
            text = { Text("Deine Kursrunde lässt sich später fortsetzen.") },
            confirmButton = { TextButton(onClick = { dismiss(); pause() }) { Text("Pause machen") } },
            dismissButton = { TextButton(onClick = { dismiss(); vm.postponeBreak() }) { Text("Weiterlernen") } })
        key(run.showing,compare) {
            PageColumn {
                Row {
                    Text("${run.mode.label} · ${run.index+1} / ${run.cards.size}",style = type.titleMedium,
                        modifier = Modifier.weight(1f))
                    TextButton(onClick = ::pause,enabled = usable) { Text("Pause") }
                }
                Meter((run.index + if (run.showing) 1f else 0f)/run.cards.size,motion = s.options.animate)
                Label("${q.skill.label} · ${q.kind.label}")
                if (run.showing) {
                    val m = run.marks.last()
                    Panel(color = if (m.ok == true) colors.primaryContainer else colors.secondaryContainer) {
                        Heading(when {
                            q.skill.personal -> if (m.ok == true) "Beide Ziele erreicht" else "Weiter üben"
                            m.ok == true -> "Richtig!"
                            else -> "Schau noch einmal hin"
                        })
                        if (m.input.isNotBlank()) Hint("Deine Antwort · ${m.input}")
                        q.context?.let { Text(it) }
                        Text(q.key,style = type.titleLarge)
                        q.reason?.let { Hint(it) }
                        if (speech?.ready == true && q.skill.personal)
                            Link("Beispiel anhören") { speech.speak(q.key) }
                    }
                    if (!run.mode.test && !q.skill.personal && q.choices == null) {
                        AnswerHint(s.course.target, m.input)
                    }
                    Action(if (run.index == run.cards.lastIndex) "Zur Auswertung" else "Weiter",usable) {
                        speech?.stop()
                        vm.submitCourse(run,"")
                    }
                    return@PageColumn
                }
                if (!listening && q.context != null) Panel { Text(q.context,style = type.titleLarge) }
                Heading(q.prompt)
                if (listening) {
                    if (speech?.ready == true) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Anhören" to 1f,"Langsam" to .72f).forEach { (label,rate) ->
                                OutlinedButton(onClick = { speech.speak(q.context!!,rate); heard = true },
                                    modifier = Modifier.weight(1f), enabled = usable) { Text(label) }
                            }
                        }
                    } else Hint("Eine Offline-Stimme für ${s.language} ist gerade nicht verfügbar.")
                    TextButton(onClick = { speech?.stop(); vm.submitCourse(run,"",skip = true) },enabled = usable) {
                        Text("Ohne Wertung überspringen")
                    }
                }
                if (q.skill.personal) {
                    Hint("Du vergleichst deine Antwort selbst mit zwei Kriterien. Es gibt keine automatische Benotung.")
                    if (q.skill == Skill.SPEAK) Hint("Sprich laut. Die optionale Offline-Erkennung kann sich irren. Sie beurteilt deine Aussprache nicht. Du kannst auch selbst aufschreiben, was du gesagt hast. Sprechtexte werden beim Pausieren verworfen.")
                    if (compare) {
                        Panel {
                            Label("Deine Antwort")
                            Text(text)
                            Label("Eine mögliche Lösung")
                            Text(q.key,style = type.titleMedium)
                            if (q.skill == Skill.WRITE) {
                                Hint("${text.trim().split(Regex("\\s+")).size} Wörter")
                                if (!run.mode.test) AnswerHint(s.course.target, text)
                                WritingCheck(s,vm,text) { value ->
                                    edit(value)
                                    compare = false
                                    first = false
                                    second = false
                                }
                            }
                        }
                        q.criteria!!.forEachIndexed { i,criterion ->
                            Choice(criterion,if (i == 0) first else second,Modifier.fillMaxWidth(),usable) {
                                if (i == 0) first = !first else second = !second
                            }
                        }
                        Hint("Markiere alles, was gelungen ist. Offene Kriterien werden zum Üben vorgemerkt.")
                        Action("Selbstcheck speichern",usable) { vm.submitCourse(run,text,listOf(first,second)) }
                        Link("Antwort bearbeiten",usable) { compare = false; first = false; second = false }
                    } else if (spoken) {
                        VoiceInput(s.catalog,speech,usable,rest,text, { text = it }, { spoken = false },
                            replies = emptyList(),openVocabulary = true) {}
                        Hint("Tippe zum Vergleichen auf „Erkannten Text bearbeiten“.")
                    } else {
                        if (q.skill == Skill.SPEAK) Link("Mit Mikrofon sprechen",usable) { spoken = true }
                        OutlinedTextField(text,::edit,modifier = Modifier.fillMaxWidth(),minLines = 3,
                            label = { Text("Deine Antwort auf ${s.language}") },enabled = usable)
                        if (q.skill == Skill.WRITE && !run.mode.test) WritingCheck(s,vm,text,::edit)
                        Action("Mit Beispiel vergleichen",usable && text.any { it.isLetter() }) {
                            focus.clearFocus()
                            compare = true
                        }
                    }
                } else {
                    if (q.choices != null) q.choices.forEach { option ->
                        Choice(option,text == option, Modifier.fillMaxWidth(),usable && (!listening || heard)) { edit(option) }
                    } else OutlinedTextField(text,::edit,modifier = Modifier.fillMaxWidth(),
                        label = { Text("Diktat") },enabled = usable)
                    if (q.choices == null && !run.mode.test) WritingCheck(s,vm,text,::edit)
                    Action(if (run.mode.test) "Antwort abgeben" else "Prüfen",
                        usable && text.isNotBlank() && (!listening || heard)) {
                        focus.clearFocus()
                        speech?.stop()
                        vm.submitCourse(run,text)
                    }
                }
            }
        }
    }
}

@Composable
fun CourseReport(s: LearningState,run: CourseRun, vm: LearningViewModel) {
    PageColumn {
        Title("Auswertung",vm::back)
        Label(run.mode.label)
        RoundHighlights(s,run.id,run.xp)
        Panel(color = colors.primaryContainer) {
            val percent = run.percent
            if (percent == null) Heading("Keine automatisch bewerteten Antworten")
            else Heading("${run.right} / ${run.scored.size} Punkte · $percent %")
            if (run.mode == RunMode.PLACEMENT) Text(run.placement())
            val skipped = run.marks.count { it.ok == null }
            if (skipped > 0) Hint("Unvollständig · $skipped übersprungen. Nur bewertete Antworten zählen.")
            if (run.mode.test) Hint("Interne Übung · keine Zertifizierung oder Aussage zur Prüfungsreife.")
        }
        Skill.entries.forEach { skill ->
            val marks = run.marks.filterIndexed { i,_ -> run.cards[i].question.skill == skill }
            if (marks.isNotEmpty()) {
                val n = marks.count { it.ok != null }
                val hits = marks.count { it.ok == true }
                val result = when {
                    n == 0 -> "ohne Wertung"
                    hits == n -> "gelungen"
                    else -> "weiter üben"
                }
                Text("${skill.label} · $hits / $n · $result" + if (skill.personal) " (Selbstcheck)" else "")
            }
        }
        if (run.mistakes.isNotEmpty()) {
            Heading("Empfohlene Wiederholung")
            run.mistakes.forEach { row ->
                val field = run.cards.first { it.title == row.key }
                Link("${row.key} · ${row.value}×") {
                    if (run.mode == RunMode.A1_REVIEW) vm.openA1(field.fieldId.replaceFirst("a1-",""))
                    else vm.openField(field.fieldId)
                }
            }
        }
        Action(if (run.mode == RunMode.FIELD_TEST) "Zum Lernfeld" else "Zum Kurspfad",click = vm::back)
        Heading("Aufgaben im Detail")
        run.cards.forEachIndexed { i,card ->
            val q = card.question
            val mark = run.marks[i]
            Panel {
                Label(card.title)
                q.context?.let { Text(it) }
                Text(q.prompt,fontWeight = FontWeight.Bold)
                if (mark.ok == null) Hint("Übersprungen")
                if (mark.input.isNotBlank()) Text("Deine Antwort · ${mark.input}")
                Text("Beispiel · ${q.key}")
                q.reason?.let { Hint(it) }
                q.criteria?.forEachIndexed { j,criterion -> Hint((if (mark.criteria[j]) "✓ " else "Offen · ") + criterion) }
            }
        }
    }
}
