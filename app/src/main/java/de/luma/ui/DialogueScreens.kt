package de.luma.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.Lifecycle
import de.luma.domain.Conversation
import de.luma.domain.Difficulty

@Composable
fun DialogueList(s: LearningState, vm: LearningViewModel) {
    val scenes = s.scenes
    val finished = s.finishedScenes
    PageColumn {
        Title("Dialoge")
        Panel(color = colors.primaryContainer) {
            Heading("Du bist am Zug")
            Hint("Sprich oder tippe auf ${s.language}. Die Offline-Regeln erkennen typische Absichten und einige Grammatikfehler. Manche passenden Antworten bleiben unerkannt.")
            val count = scenes.count { it.id in finished }
            Meter(count.toFloat() / scenes.size.coerceAtLeast(1))
            Label("$count von ${scenes.size} Rollenspielen geschafft")
        }
        Label("Schwierigkeit")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Difficulty.entries.forEach { level ->
                Choice(level.title, s.difficulty == level, Modifier.weight(1f)) { vm.level(level) }
            }
        }
        Hint(when (s.difficulty) {
            Difficulty.EASY -> if (s.course.target == "fr") "Mit Übersetzung und deutschem Hinweis."
                else "Mit Übersetzung, deutschem Hinweis und mehr Tippfehlertoleranz."
            Difficulty.NORMAL -> "Mit deutschem Hinweis. Die Übersetzung kannst du einblenden."
            Difficulty.HARD -> "Zunächst nur ${s.language}. Du kannst jederzeit Hilfe einblenden."
        })
        val orderedUnits = s.units.sortedByDescending { unit -> scenes.any { it.unitId == unit.id && s.favorite(it) } }
        orderedUnits.forEach { unit ->
            Label("${unit.position + 1}  ·  ${unit.title}")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                scenes.filter { it.unitId == unit.id }.forEach { scene ->
                    Surface(onClick = { vm.startDialogue(scene) }, shape = round, color = colors.surface) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(scene.title, style = type.titleMedium, fontWeight = FontWeight.Bold)
                                val saved = s.data.dialogs[scene.id]
                                Hint(if (saved == null) "${scene.partner}  ·  ${scene.total} Antworten"
                                    else "Fortsetzen · ${saved.choices.size} von ${scene.total}")
                            }
                            if (s.favorite(scene)) Icon(Icons.Default.Star, "Dein Interesse", tint = colors.primary)
                            if (scene.id in finished) Icon(Icons.Default.Check, "Geschafft", tint = colors.primary)
                            Icon(Icons.Default.PlayArrow, "Dialog starten", tint = colors.primary)
                        }
                    }
                }
            }
        }
        Hint("Die Beispiele sind freiwillig. In der Lernhistorie steht das Ergebnis. Regelversuche werden bei Texteingaben separat gespeichert.")
    }
}

@Composable
fun DialogueScreen(s: LearningState, vm: LearningViewModel, speech: Speech?, paused: Boolean, exit: () -> Unit) {
    val round = checkNotNull(s.conversation)
    val scene = round.scene
    val turn = round.turn
    val index = round.exchanges.size
    var submittedText by remember(round.id) { mutableStateOf<String?>(null) }
    var typing by rememberSaveable(round.id) { mutableStateOf(false) }
    var hints by rememberSaveable(round.id) { mutableStateOf(round.difficulty != Difficulty.HARD) }
    val focus = LocalFocusManager.current
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { speech?.stop() }
    DisposableEffect(speech) { onDispose { speech?.stop() } }
    LaunchedEffect(paused) { if (paused) speech?.stop() }
    key(round.id, index) {
        var answer by remember { mutableStateOf("") }
        var transcript by remember { mutableStateOf<String?>(null) }
        var examples by remember { mutableStateOf(false) }
        var translated by remember { mutableStateOf(round.difficulty == Difficulty.EASY) }
        val translation: @Composable () -> Unit = {
            if (translated) Hint(round.translation)
            TextButton(onClick = { translated = !translated }) {
                Text(if (translated) "Übersetzung ausblenden" else "Übersetzen")
            }
        }
        val tip = round.exchanges.lastOrNull()?.feedback
        var history by remember { mutableStateOf(false) }
        val scroll = rememberScrollState()
        LaunchedEffect(speech?.ready) {
            if (!paused && speech?.ready == true) speech.speak(round.line)
        }
        LaunchedEffect(round.feedback) { if (round.retry) scroll.scrollTo(0) }
        PageColumn(scroll) {
            Title(scene.title, if (turn == null) vm::back else exit)
            if (s.uncertain) Hint("Die Frage bleibt offen. Der Versuch zählt nicht als Fehler.")
            if (s.issue != null && !round.retry) Label("Antwort verstanden")
            s.issue?.let { GrammarFeedback(s, vm, it.first, it.second) }
            if (s.issue == null && !s.busy && !round.retry) {
                submittedText?.takeIf { it == round.exchanges.lastOrNull()?.answer }?.let {
                    AnswerHint(s.course.target, it)
                }
            }
            if (turn == null) {
                RoundHighlights(s,round.id,round.xp)
                Panel(color = colors.primaryContainer) {
                    Heading("Dialog geschafft!")
                    Text(round.line, style = type.titleLarge)
                    translation()
                    if (tip != null) Hint(tip)
                    Hint("Die XP bewerten, ob du dich verständlich gemacht hast. Grammatikhinweise zählen separat.")
                    Hint("${round.firstTry} von ${scene.total} Antworten auf Anhieb. Der Dialog zählt als Lerntag.")
                }
                Action("Noch einmal spielen", !s.busy) { vm.startDialogue(scene) }
                OutlinedButton(onClick = vm::back, modifier = Modifier.fillMaxWidth()) { Text("Alle Dialoge") }
                Heading("Euer Gespräch")
                Transcript(round)
                Hint("Wenn du diese Seite verlässt, wird der Gesprächsverlauf verworfen.")
            } else {
                Label("Antwort ${index + 1} von ${scene.total}")
                Meter(index.toFloat() / scene.total)
                val prompt: @Composable (Boolean) -> Unit = { active ->
                    Panel(color = colors.primaryContainer) {
                        Label(scene.partner)
                        Text(round.line, style = type.titleLarge, fontWeight = FontWeight.SemiBold)
                        translation()
                        if (speech?.ready == true) TextButton(onClick = { speech.speak(round.line) }, enabled = !active) {
                            Icon(Icons.Default.PlayArrow, null)
                            Text("Noch einmal hören")
                        }
                    }
                    if (s.settings.audio && speech?.ready != true) Hint("Für die Sprachausgabe brauchst du eine Offline-Stimme für ${s.language}.")
                    if (tip != null) Hint(tip)
                    round.feedback?.let { Text(it, color = if (s.uncertain) colors.primary else colors.error) }
                    if (hints) Text(turn.goal, style = type.titleMedium)
                    Row {
                        TextButton(onClick = { examples = !examples }) { Text(if (examples) "Beispiele aus" else "Beispiele anzeigen") }
                        TextButton(onClick = { hints = !hints }) { Text(if (hints) "Hilfe aus" else "Hilfe an") }
                    }
                    if (examples) Panel {
                        turn.choices.forEach { reply ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(reply.example, Modifier.weight(1f))
                                if (speech?.ready == true) IconButton(enabled = !active, onClick = { speech.speak(reply.example) }) {
                                    Icon(Icons.Default.PlayArrow, "${reply.example} anhören")
                                }
                            }
                        }
                    }
                }
                if (typing) {
                    prompt(false)
                    OutlinedTextField(answer, { answer = it }, label = { Text("Deine Antwort auf ${s.language}") },
                        modifier = Modifier.fillMaxWidth(), enabled = !s.busy, singleLine = true)
                    TextButton(onClick = { typing = false; answer = ""; transcript = null }) { Text("Zum Mikrofon") }
                } else {
                    VoiceInput(s.catalog, speech, !s.busy, paused, answer, { answer = it; transcript = it },
                        { typing = true }, scene.vocabulary, header = prompt)
                }
                if (typing || answer.isNotBlank()) WritingCheck(s,vm,answer) {
                    typing = true
                    answer = it
                    transcript = null
                }
                if (typing || answer.isNotBlank()) Action(if (round.retry) "Erneut versuchen" else "Antwort senden", answer.isNotBlank() && !s.busy && !paused) {
                    focus.clearFocus()
                    speech?.stop()
                    submittedText = answer.trim().takeIf { typing && transcript == null }
                    vm.respond(answer, spoken = transcript != null && answer == transcript)
                }
                if (index > 0) {
                    TextButton(onClick = { history = !history }) {
                        Text(if (history) "Verlauf ausblenden" else "Bisheriges Gespräch")
                    }
                    if (history) Transcript(round)
                }
            }
        }
    }
}

@Composable
private fun Transcript(round: Conversation) {
    round.exchanges.forEach { exchange ->
        Panel {
            Label(round.scene.partner)
            Text(exchange.prompt)
            Label(if (exchange.firstTry) "Du" else "Du · nach Wiederholung")
            Text(exchange.answer, color = colors.primary)
        }
    }
    if (round.complete) Text(round.line, style = type.titleMedium)
}
