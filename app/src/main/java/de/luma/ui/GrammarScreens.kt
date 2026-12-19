package de.luma.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import de.luma.grammar.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun GrammarScreen(s: LearningState, vm: LearningViewModel) {
    when (s.page) {
        Page.GRAMMAR -> LibraryPage(s, vm)
        Page.TOPIC -> TopicPage(s, vm, s.byRule.getValue(checkNotNull(s.selected)))
        Page.NOTES -> NotesPage(s, vm)
        Page.SETUP -> SetupPage(s, vm)
        Page.EXAM -> s.grammar.active?.let { ExamPage(s, vm, it) }
        Page.REVIEW -> s.grammar.last?.let { ReviewPage(s, vm, it) }
        else -> Unit
    }
}

@Composable
internal fun Link(label: String, enabled: Boolean = true, click: () -> Unit) {
    OutlinedButton(onClick = click, enabled = enabled, modifier = Modifier.fillMaxWidth()) { Text(label) }
}

@Composable
private fun LibraryPage(s: LearningState, vm: LearningViewModel) {
    val g = s.grammar
    var discard by rememberSaveable { mutableStateOf(false) }
    var level by rememberSaveable { mutableStateOf("A1") }
    val due = g.progress.values.count { it.dueDay <= s.today }
    PageColumn {
        Title("Grammatik", vm::back)
        Link("Grammar Studio",!s.busy) { vm.navigate(Page.STUDIO) }
        if (g.active != null) {
            Panel(color = colors.secondaryContainer) {
                Heading(if (g.active.training) "Offenes Training" else "Offene Prüfung")
                Text("${g.active.answers.size} von ${g.active.questions.size} bearbeitet")
                Action("Fortsetzen", !s.busy) { vm.navigate(Page.EXAM) }
                TextButton(onClick = { discard = true }) { Text("Runde verwerfen") }
            }
        } else {
            Panel(color = colors.primaryContainer) {
                Heading(when (due) {
                    0 -> "Deine nächste Etappe"
                    1 -> "Eine Regel zum Wiederholen"
                    else -> "$due Regeln zum Wiederholen"
                })
                Hint("Drei kurze Aufgaben mit direktem Feedback. Fällige Regeln kommen zuerst.")
                Action("Mikrotraining starten", !s.busy) { vm.startGrammar(3, true, null) }
            }
            Link("Grammatikprüfung") { vm.navigate(Page.SETUP) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Choice("Meine Merkzettel", false, Modifier.weight(1f)) { vm.navigate(Page.NOTES) }
            if (g.last != null) Choice("Letztes Ergebnis", false, Modifier.weight(1f)) { vm.navigate(Page.REVIEW) }
        }
        Heading("Bibliothek")
        Hint("Die Stufen dienen zur Orientierung. Jedes Thema behandelt eine Kernregel.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            s.topics.map { it.level }.distinct().forEach { band ->
                Choice(band, level == band, Modifier.weight(1f)) { level = band }
            }
        }
        s.topics.filter { it.level == level }.forEach { topic ->
            Surface(onClick = { vm.navigate(Page.TOPIC, topic.id) }, shape = round) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(topic.title, style = type.titleMedium, fontWeight = FontWeight.Bold)
                    Hint((g.progress[topic.id] ?: GrammarProgress(topic.id)).status(s.today))
                }
            }
        }
    }
    if (discard) AlertDialog(onDismissRequest = { discard = false }, title = { Text("Runde verwerfen?") },
        text = { Text("Offene XP verfallen. Bewertete Regelversuche bleiben gespeichert.") },
        confirmButton = { TextButton(onClick = { discard = false; vm.discardGrammar() }) { Text("Verwerfen") } },
        dismissButton = { TextButton(onClick = { discard = false }) { Text("Abbrechen") } })
}

@Composable
private fun RuleDetails(topic: GrammarTopic) {
    var expanded by rememberSaveable(topic.id) { mutableStateOf(false) }
    Text(topic.usage)
    Text(topic.rule, fontWeight = FontWeight.Bold)
    Label("Merksatz")
    Text(topic.hint, style = type.titleMedium)
    val pack = de.luma.course.Packs.byField(topic.id)
    val rows = remember(topic) { topic.examples.mapIndexed { i, e -> e.bind(pack.names[i], pack.cities[i]) } }
    Text(rows.first().sentence, style = type.titleLarge)
    Hint(rows.first().german)
    TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Weniger anzeigen" else "Mehr Beispiele und Ausnahmen") }
    if (expanded) {
        rows.drop(1).forEach {
            Text(it.sentence, fontWeight = FontWeight.SemiBold)
            Hint(it.german)
        }
        Label(if (pack.target == "en") "Fehlerkorrektur · Falsches Beispiel" else "Typischer Fehler")
        Text(rows.first().wrong, color = colors.error)
        Text("So geht es richtig ✦ ${rows.first().sentence}")
        Label("Besonderheiten")
        Text(topic.exception)
    }
}

@Composable
internal fun SaveRule(s: LearningState, vm: LearningViewModel, topic: GrammarTopic) {
    if (topic.id in s.grammar.notes) Hint("Auf deinem Merkzettel gespeichert")
    else Link("Regel merken", !s.busy) { vm.saveNote(GrammarNote(topic.id)) }
}

@Composable
private fun TopicPage(s: LearningState, vm: LearningViewModel, topic: GrammarTopic) {
    val p = s.grammar.progress[topic.id] ?: GrammarProgress(topic.id)
    PageColumn {
        Title(topic.title, vm::back)
        Label("${topic.level} · ${p.status(s.today)}")
        Panel(color = colors.primaryContainer) { RuleDetails(topic) }
        SaveRule(s, vm, topic)
        if (p.attempts > 0) {
            val date = LocalDate.ofEpochDay(p.dueDay).format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
            Hint("${p.attempts - p.errors} von ${p.attempts} richtig · Wiederholung ab $date")
        }
        PracticeRule(s, vm, topic)
        if (s.grammar.active == null) Link("Themenprüfung") { vm.navigate(Page.SETUP, topic.id) }
    }
}

@Composable
private fun PracticeRule(s: LearningState, vm: LearningViewModel, topic: GrammarTopic) {
    if (s.grammar.active == null) Action("Regel üben", !s.busy) { vm.startGrammar(3, true, topic.id) }
    else {
        Hint("Du hast noch eine Runde offen. Hier kannst du die Regel einzeln wiederholen.")
        MiniTask(s, vm, topic)
    }
}

@Composable
internal fun MiniTask(s: LearningState, vm: LearningViewModel, topic: GrammarTopic) {
    var open by rememberSaveable(topic.id) { mutableStateOf(false) }
    if (!open) Link("Wiederholungsaufgabe") { open = true }
    else {
        val row = remember(topic) { topic.examples.random().bind(s.pack.names.random(), s.pack.cities.random()) }
        val event = remember(row) { "micro/" + java.util.UUID.randomUUID() }
        val choices = remember(row) { listOf(row.target, row.mistake).shuffled() }
        var choice by remember(row) { mutableStateOf<String?>(null) }
        Text(row.render("___"), style = type.titleMedium)
        Hint(row.german)
        choices.forEach { option ->
            Choice(option, choice == option, Modifier.fillMaxWidth(), !s.busy && choice == null) {
                choice = option
                vm.microAnswer(topic.id, option == row.target,event)
            }
        }
        if (choice != null) Text((if (choice == row.target) "Richtig! " else "So geht’s. ") + row.sentence)
    }
}

@Composable
fun GrammarFeedback(s: LearningState, vm: LearningViewModel, input: String, issue: GrammarError) {
    var show by rememberSaveable(input, issue.ruleId) { mutableStateOf(false) }
    val topic = s.byRule[issue.ruleId]
    val ink = if (issue.category == Category.GRAMMAR || issue.category == Category.SPELLING) colors.error else colors.primary
    Panel {
        Label(issue.category.label, ink)
        Text(buildAnnotatedString {
            append(input)
            addStyle(SpanStyle(color = ink, fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline),
                issue.start, issue.end)
        })
        Text("Vorschlag · ${issue.correction}", fontWeight = FontWeight.Bold)
        Hint(issue.explanation)
        if (topic != null) {
            Text(topic.hint)
            Link("Zur Regel · ${topic.title}") { show = true }
            SaveRule(s, vm, topic)
            MiniTask(s, vm, topic)
        }
    }
    if (show && topic != null) AlertDialog(onDismissRequest = { show = false },
        title = { Text(topic.title) }, text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                RuleDetails(topic)
            }
        }, confirmButton = { TextButton(onClick = { show = false }) { Text("Zurück zur Aufgabe") } })
}

@Composable
private fun NotesPage(s: LearningState, vm: LearningViewModel) {
    val g = s.grammar
    var sort by rememberSaveable { mutableStateOf(0) }
    val notes = g.notes.values.filter { it.ruleId in s.byRule }.sortedWith(
        compareBy<GrammarNote> {
            when (sort) {
                1 -> s.byRule.getValue(it.ruleId).level
                2 -> if (it.favorite) "0" else "1"
                else -> ""
            }
        }.thenBy { s.byRule.getValue(it.ruleId).title })
    PageColumn {
        Title("Meine Merkzettel", vm::back)
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Häufige Fehler automatisch merken", Modifier.weight(1f))
                Switch(g.autoSave, vm::autoNotes, enabled = !s.busy)
            }
            Hint("Ab dem zweiten Fehler pro Regel. Eigene Notizen bleiben erhalten.")
        }
        if (notes.isEmpty()) Hint("Öffne eine Regel in der Bibliothek und tippe auf „Regel merken“.")
        else Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Thema","Stufe","Favoriten").forEachIndexed { index, label ->
                Choice(label, sort == index, Modifier.weight(1f)) { sort = index }
            }
        }
        notes.forEach { note -> key(note.ruleId) {
            val topic = s.byRule.getValue(note.ruleId)
            var edit by rememberSaveable { mutableStateOf(false) }
            var draft by rememberSaveable { mutableStateOf(note.text) }
            Panel {
                Label(topic.level + if (note.learned) " · Gelernt" else "")
                Heading(topic.title)
                Text(topic.rule)
                Hint(topic.hint)
                if (edit) {
                    OutlinedTextField(draft, { draft = it }, label = { Text("Eigene Notiz") }, modifier = Modifier.fillMaxWidth())
                    Link("Notiz speichern", !s.busy) { vm.saveNote(note.copy(text = draft.trim())); edit = false }
                } else {
                    if (note.text.isNotBlank()) Text(note.text)
                    TextButton(onClick = { draft = note.text; edit = true }) { Text("Notiz bearbeiten") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Choice(if (note.favorite) "★ Favorit" else "☆ Favorit", note.favorite, Modifier.weight(1f), !s.busy) {
                        vm.saveNote(note.copy(favorite = !note.favorite))
                    }
                    Choice(if (note.learned) "✓ Gelernt" else "Gelernt", note.learned, Modifier.weight(1f), !s.busy) {
                        vm.saveNote(note.copy(learned = !note.learned))
                    }
                }
                PracticeRule(s, vm, topic)
            }
        } }
    }
}

@Composable
private fun SetupPage(s: LearningState, vm: LearningViewModel) {
    var count by rememberSaveable { mutableIntStateOf(5) }
    var topic by rememberSaveable { mutableStateOf(s.selected) }
    var errors by rememberSaveable { mutableStateOf(false) }
    var pick by rememberSaveable { mutableStateOf(false) }
    val hasErrors = s.grammar.progress.values.any { it.errors > 0 }
    PageColumn {
        Title("Grammatikprüfung", vm::back)
        Panel {
            Heading("Wie viele Aufgaben?")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 10, 20).forEach { n -> Choice("$n", n == count, Modifier.weight(1f)) { count = n } }
            }
            Hint("Ohne Zeitlimit. Lösungen und Auswertung erscheinen am Schluss. Du kannst jederzeit pausieren.")
        }
        Choice("Gemischt", topic == null && !errors, Modifier.fillMaxWidth()) { topic = null; errors = false; pick = false }
        Choice("Persönliches Fehlertraining", errors, Modifier.fillMaxWidth(), hasErrors) { errors = true; topic = null; pick = false }
        if (!hasErrors) Hint("Fehlertraining wird nach dem ersten Regelfehler verfügbar.")
        Choice(topic?.let { s.byRule.getValue(it).title } ?: "Ein Thema auswählen", topic != null,
            Modifier.fillMaxWidth()) { pick = !pick }
        if (pick) s.topics.forEach { t ->
            TextButton(onClick = { topic = t.id; errors = false; pick = false }) { Text("${t.level} · ${t.title}") }
        }
        Action("Prüfung starten", !s.busy) { vm.startGrammar(count, false, topic, errors) }
        if (errors) Link("Fehler mit Sofortfeedback üben", !s.busy) { vm.startGrammar(count, true, null, true) }
        Hint("Entwürfe beim Pausieren und Antworten der aktuellen und letzten Grammatikrunde bleiben lokal auf diesem Gerät.")
    }
}
