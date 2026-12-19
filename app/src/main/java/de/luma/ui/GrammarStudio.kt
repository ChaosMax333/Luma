package de.luma.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.luma.course.Packs
import de.luma.data.GrammarState
import de.luma.grammar.*
import de.luma.studio.*
import java.util.UUID
import kotlinx.coroutines.*

@Composable
internal fun GrammarStudio(s: LearningState, vm: LearningViewModel) {
    var language by remember { mutableStateOf(vm.studioTarget ?: s.course.target) }
    var text by remember { mutableStateOf(vm.studioText) }
    val pack = Packs["de-$language"]
    val records by remember(language) { vm.studioRecords(language) }.collectAsStateWithLifecycle(GrammarState())
    PageColumn {
        Title("Grammar Studio",vm::back)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (p in Packs.all) Choice(p.name,p.target == language,Modifier.weight(1f),!s.busy) {
                language = p.target
                vm.studioTarget = language
            }
        }
        Panel {
            Label("Dein Text · ${text.length} / $TEXT_LIMIT")
            OutlinedTextField(text, { if (it.length <= TEXT_LIMIT) { text = it; vm.studioText = it } },
                label = { Text("Text auf ${pack.name}") },modifier = Modifier.fillMaxWidth(),minLines = 4,maxLines = 10)
            Hint("Der Entwurf bleibt nur während dieser App-Sitzung erhalten.")
            if (text.isNotEmpty()) TextButton(onClick = { text = ""; vm.studioText = "" }) { Text("Text löschen") }
        }
        CheckArea(s,vm,language,text,records) { text = it; vm.studioText = it }
        key(language) { StudioTraining(s,vm,language,records) }
    }
}

@Composable
private fun StudioTraining(s: LearningState, vm: LearningViewModel, code: String, records: GrammarState) {
    val pack = Packs["de-$code"]
    val progress = records.progress.values.sortedByDescending { it.errors }
    val attempts = progress.sumOf { it.attempts }
    val errors = progress.sumOf { it.errors }
    var selected by remember { mutableStateOf<String?>(null) }
    var all by remember { mutableStateOf(false) }
    Panel {
        Heading("Mein Grammatiktraining")
        Hint("${pack.name} · ${attempts-errors} von $attempts richtig · $errors Fehler · ${progress.count { it.stage >= 6 }} Regeln gemeistert")
        Hint("Gezählt werden bewertete Übungen und von dir bestätigte Fehler. Stilvorschläge bleiben ohne Wertung.")
        if (progress.isEmpty()) Hint("Merke dir einen erkannten Fehler oder bearbeite eine Grammatikübung.")
        for (row in progress.take(if (all) progress.size else 4)) {
            val topic = pack.topics.find { it.id == row.ruleId } ?: continue
            Link("${topic.title} · ${row.errors} Fehler / ${row.attempts}",!s.busy) { selected = topic.id }
            if (selected == topic.id) {
                Label(row.status(s.today))
                Text(topic.rule)
                StudioDrill(s,vm,topic)
            }
        }
        if (progress.size > 4) TextButton(onClick = { all = !all }) { Text(if (all) "Weniger" else "Alle Regeln mit Versuchen") }
    }
}

@Composable
private fun StudioDrill(s: LearningState, vm: LearningViewModel, topic: GrammarTopic) {
    var step by remember(topic.id) { mutableIntStateOf(0) }
    key(topic.id,step) {
        val example = remember {
            val pack = Packs.byField(topic.id)
            topic.examples[step % topic.examples.size].bind(pack.names.random(),pack.cities.random())
        }
        val choices = remember { listOf(example.target,example.mistake).shuffled() }
        val event = remember { UUID.randomUUID().toString() }
        var result by remember { mutableStateOf<Boolean?>(null) }
        Text(example.render("___"),style = type.titleMedium)
        if (result == null) for (choice in choices) Link(choice,!s.busy) {
            val right = choice == example.target
            result = right
            vm.studioReview(topic.id,right,event)
        } else {
            Label(if (result == true) "Richtig" else "Noch einmal üben")
            Text(example.sentence)
            Hint(topic.hint)
            Link("Nächstes Beispiel",!s.busy) { step++ }
        }
    }
}

/** A new draft or language disposes the pending job and invalidates every old offset. */
@Composable
private fun CheckArea(s: LearningState, vm: LearningViewModel, language: String, text: String,
                      records: GrammarState? = null, edit: (String) -> Unit) {
    var serverDialog by remember { mutableStateOf(false) }
    var address by remember { mutableStateOf(vm.studioOrigin) }
    var recheck by remember { mutableStateOf(false) }
    val core = rememberLocalCore(language, records != null)
    key(language,text,core) {
        val scope = rememberCoroutineScope()
        var job by remember { mutableStateOf<Job?>(null) }
        var pending by remember { mutableStateOf(false) }
        var result by remember { mutableStateOf<GrammarCheckResult?>(null) }
        var failed by remember { mutableStateOf(false) }
        val enabled = !pending && !s.busy && text.isNotBlank() && text.length <= TEXT_LIMIT
        fun check(server: LanguageToolProvider? = null) {
            if (!enabled) return
            pending = true
            failed = false
            result = null
            job = scope.launch {
                try {
                    result = GrammarChecker().check(language,text,server ?: core) { early ->
                        if (server == null && core != null) result = early
                    }
                }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { failed = true }
                finally { pending = false }
            }
        }
        Action(if (recheck || result != null) "Erneut prüfen" else "Offline prüfen",enabled) { check() }
        Link("Mit LanguageTool prüfen",enabled) { serverDialog = true }
        Hint(if (core == null) "Die lokale Prüfung deckt ausgewählte Regeln ab. Für die Serverprüfung brauchst du eine eigene Instanz."
            else if (pending) "Erste Hinweise kannst du schon übernehmen. Die weitere Prüfung läuft."
            else "Grammar Core prüft auf diesem Gerät. Die Serverprüfung bleibt freiwillig.")
        if (pending) TextButton(onClick = { job?.cancel() }) { Text("Prüfung abbrechen") }
        if (pending) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (failed) Hint("Prüfung fehlgeschlagen. Versuche es mit einem kürzeren Abschnitt.")
        if (serverDialog) {
            val provider = remember(address) { runCatching { LanguageToolProvider(address) }.getOrNull() }
            AlertDialog(onDismissRequest = { serverDialog = false },title = { Text("Einmalig senden?") },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Der aktuelle Text und die Sprache werden einmal an die angegebene Instanz gesendet. Nutze nur deinen eigenen Server ohne Textprotokollierung.")
                        OutlinedTextField(address,{ address = it.take(250) },singleLine = true,
                            label = { Text("Eigener HTTPS-Server") },placeholder = { Text("https://mein-server.de") })
                        TextButton(onClick = { address = USB_SERVER }) { Text("Lokale USB-Verbindung") }
                        if (provider == null) Hint("Gib nur die HTTPS-Adresse mit optionalem Port ein. Keine Zugangsdaten, Pfade oder öffentliche LanguageTool-API.")
                        else Label("Ziel · ${provider.origin}/v2/check")
                        Hint("Bei Ausfall wird nur lokal geprüft. Der Server könnte den Text bereits erhalten haben.")
                    }
                },confirmButton = {
                    TextButton(onClick = {
                        if (provider != null) {
                            serverDialog = false
                            vm.studioOrigin = provider.origin
                            check(provider)
                        }
                    },enabled = provider != null && enabled) { Text("Text einmal senden") }
                }, dismissButton = { TextButton(onClick = { serverDialog = false }) { Text("Abbrechen") } })
        }
        result?.let { report ->
            MarkedText(report)
            for (issue in report.issues) {
                val topic = issue.rule?.let { id -> Packs["de-$language"].topics.find { it.id == id } }
                Panel {
                    Label(if (issue.optional) "Stil · freiwillig" else issue.category.label,
                        if (issue.optional) colors.primary else colors.error)
                    Text(text.substring(issue.start,issue.end).ifEmpty { "Einfügen an Position ${issue.start+1}" },
                        fontWeight = FontWeight.Bold)
                    Text(issue.explanation)
                    for (correction in issue.corrections) {
                        val corrected = report.apply(text,issue,correction)
                        val replacement = correction.replacement
                        val label = when {
                            replacement.isEmpty() -> "Markierung entfernen"
                            replacement.isBlank() -> "Leerzeichen einsetzen"
                            else -> "Übernehmen · „$replacement“"
                        }
                        Link(label,!s.busy && corrected.length <= TEXT_LIMIT) { recheck = true; edit(corrected) }
                    }
                    if (topic != null && !issue.optional) {
                        Label(topic.title)
                        Hint(topic.hint)
                        if (records != null) {
                            var saved by remember(issue) { mutableStateOf(false) }
                            val event = remember(issue) { UUID.randomUUID().toString() }
                            if (topic.id in records.notes) Hint("Auf deinem Merkzettel gespeichert")
                            if (!saved) Link("Fehler bestätigen und Regel merken",!s.busy) {
                                vm.studioReview(topic.id,false,event,true)
                                saved = true
                            } else Hint("Für dein Training vorgemerkt")
                        } else SaveRule(s,vm,topic)
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkedText(report: GrammarCheckResult) {
    val palette = colors
    Panel {
        Heading(report.source)
        report.notice?.let { Hint(it) }
        val marked = buildAnnotatedString {
            append(report.original)
            for (issue in report.issues) {
                val color = if (issue.optional) palette.primary else palette.error
                val start = issue.start.coerceAtMost(report.original.lastIndex)
                addStyle(SpanStyle(color = color,background = color.copy(alpha = .1f),
                    textDecoration = TextDecoration.Underline),start,maxOf(issue.end,start+1))
            }
        }
        Text(marked,style = type.bodyLarge)
        if (report.issues.isEmpty()) Hint("Keine Hinweise gefunden. Das ist keine Garantie für einen fehlerfreien Text.")
        else Hint("${report.issues.count { !it.optional }} mögliche Fehler · ${report.issues.count { it.optional }} Stilhinweise")
    }
}

@Composable
internal fun WritingCheck(s: LearningState, vm: LearningViewModel, original: String,
                          change: ((String) -> Unit)? = null) {
    if (original.isBlank() || original.length > TEXT_LIMIT) return
    var open by remember(original) { mutableStateOf(false) }
    TextButton(onClick = { open = true },enabled = !s.busy) { Text("Sprachcheck") }
    if (open) {
        var draft by remember { mutableStateOf(original) }
        AlertDialog(onDismissRequest = { open = false },title = { Text("Sprachcheck") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Hint("Der Sprachcheck bewertet Form und Stil. Über Inhalt, Gesprächsabsicht und Aufgabenziel entscheidet die Übung separat.")
                    Text(draft)
                    CheckArea(s,vm,s.course.target,draft) { draft = it }
                }
            },confirmButton = {
                if (change != null) TextButton(onClick = { change(draft); open = false },
                    enabled = !s.busy && draft != original) { Text("Als Entwurf übernehmen") }
            },dismissButton = { TextButton(onClick = { open = false }) { Text("Schließen") } })
    }
}
