package de.luma.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import de.luma.R
import de.luma.audio.OfflineRecognition
import de.luma.domain.Catalog
import de.luma.domain.Exercise
import kotlinx.coroutines.*

@Composable
fun SpeakingButton(enabled: Boolean = true, start: () -> Unit) {
    FilledTonalButton(
        onClick = start, enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer
        )
    ) {
        Icon(painterResource(R.drawable.microphone), null)
        Spacer(Modifier.width(10.dp))
        Text("Sprechen üben", fontWeight = FontWeight.Bold)
    }
}

private enum class MicState { IDLE, PREPARING, LISTENING, PROCESSING, DENIED, EMPTY, ERROR }

@Composable
fun SpeakingExercise(
    catalog: Catalog, question: Exercise, speech: Speech?, editable: Boolean, paused: Boolean,
    answer: String, onAnswer: (String) -> Unit, switchToWriting: () -> Unit
) {
    VoiceInput(catalog, speech, editable, paused, answer, onAnswer, switchToWriting) { active ->
        Panel {
            Text(question.solution, style = type.headlineMedium, fontWeight = FontWeight.Bold)
            Hint(question.prompt)
            if (speech?.ready == true) {
                TextButton(onClick = { speech.speak(question.solution) }, enabled = !active) {
                    Icon(Icons.Default.PlayArrow, null)
                    Text("Beispiel anhören")
                }
                if (question.info != null) TextButton(
                    onClick = { speech.speak(question.solution,.68f) },enabled = !active
                ) { Text("Langsam anhören") }
            }
        }
    }
}

@Composable
fun VoiceInput(
    catalog: Catalog, speech: Speech?, editable: Boolean, paused: Boolean,
    answer: String, onAnswer: (String) -> Unit, switchToWriting: () -> Unit,
    replies: List<String>? = null, openVocabulary: Boolean = false, header: @Composable (Boolean) -> Unit
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val pack = de.luma.course.Packs[catalog.units.first().courseId]
    val decoder = remember(catalog, replies, openVocabulary) {
        if (pack.target == "en") OfflineRecognition(context.applicationContext,catalog,replies,openVocabulary) else null
    }
    var alternatives by remember { mutableStateOf(emptyList<String>()) }
    var state by remember { mutableStateOf(MicState.IDLE) }
    var level by remember { mutableFloatStateOf(0f) }
    var job by remember { mutableStateOf<Job?>(null) }
    var finish by remember { mutableStateOf(false) }
    val active = job != null

    fun cancel() {
        job?.cancel()
        job = null
        state = MicState.IDLE
        speech?.stop()
    }

    fun record() {
        if (job != null || !editable || paused || !owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return
        speech?.stop()
        alternatives = emptyList()
        onAnswer("")
        finish = false
        state = MicState.PREPARING
        job = scope.launch {
            try {
                val meter: (Float) -> Unit = { peak ->
                    if (isActive && !finish) {
                        state = MicState.LISTENING
                        level = peak
                    }
                }
                val text = if (decoder != null) decoder.listen({ finish },meter)
                    else if (android.os.Build.VERSION.SDK_INT >= 31)
                        de.luma.audio.DeviceRecognition.listen(context,pack.locale,{ finish },meter)
                    else error("On-device recognition unavailable")
                ensureActive()
                alternatives = text
                state = if (text.isEmpty()) MicState.EMPTY else MicState.IDLE
                onAnswer(text.firstOrNull().orEmpty())
            } catch (e: CancellationException) {
                throw e
            } catch (_: SecurityException) {
                state = MicState.DENIED
            } catch (_: Exception) {
                state = MicState.ERROR
            } catch (_: LinkageError) {
                state = MicState.ERROR
            } finally {
                if (isActive) job = null
            }
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (allowed) record() else state = MicState.DENIED
    }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) cancel()
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            cancel()
        }
    }
    LaunchedEffect(paused) { if (paused) cancel() }

    header(active)
    if (decoder == null) {
        Hint("Die Erkennung vergleicht Wörter. Sie bewertet deine Aussprache nicht phonetisch.")
        val available = remember(context) { android.os.Build.VERSION.SDK_INT >= 31 && runCatching {
                android.speech.SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
            }.getOrDefault(false) }
        if (!available) {
            Hint("Auf diesem Gerät ist keine lokale Spracherkennung verfügbar.")
            if (editable) TextButton(onClick = switchToWriting) { Text(if (replies == null) "Schriftlich weiterüben" else "Eigene Antwort tippen") }
            return
        }
    }
    if (editable) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val listening = state == MicState.LISTENING
            val label = when {
                listening -> "Fertig"
                active -> "Abbrechen"
                answer.isNotBlank() -> "Noch einmal sprechen"
                else -> "Sprechen"
            }
            Button(onClick = {
                when {
                    listening -> { finish = true; state = MicState.PROCESSING }
                    active -> cancel()
                    context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED ->
                        record()
                    else -> permission.launch(Manifest.permission.RECORD_AUDIO)
                }
            }, shape = CircleShape, modifier = Modifier.heightIn(min = 60.dp)) {
                if (active && !listening) CircularProgressIndicator(Modifier.size(20.dp), color = colors.onPrimary)
                else Icon(painterResource(R.drawable.microphone), null)
                Spacer(Modifier.width(10.dp))
                Text(label, style = type.titleMedium)
            }
            if (listening) Box(Modifier.width(160.dp)) { Meter(level) }
            val hint = when (state) {
                MicState.IDLE -> if (answer.isBlank()) "Tippe auf „Sprechen“. Deine Stimme wird nur auf diesem Gerät ausgewertet."
                    else "Stimmt der erkannte Text? Du kannst ihn prüfen oder noch einmal sprechen."
                MicState.PREPARING -> "Spracherkennung wird vorbereitet …"
                MicState.LISTENING -> "Sprich jetzt auf ${pack.name}. Bei einer Pause stoppt das Mikrofon automatisch."
                MicState.PROCESSING -> "Wird ausgewertet …"
                MicState.DENIED -> "Zum Sprechen braucht Luma Zugriff auf das Mikrofon."
                MicState.EMPTY -> "Nicht sicher verstanden. Sprich noch einmal deutlich und in Ruhe."
                MicState.ERROR -> if (decoder == null) "Lokale Erkennung für ${pack.locale} nicht bereit. Prüfe die installierten Sprachdaten oder tippe deine Antwort."
                    else "Die Aufnahme konnte nicht verarbeitet werden. Prüfe Mikrofon und freien Speicher."
            }
            Hint(hint, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            if (state == MicState.DENIED) TextButton(onClick = {
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${context.packageName}")))
            }) { Text("App-Berechtigungen öffnen") }
        }
    }
    if (answer.isNotBlank()) Panel(color = colors.primaryContainer) {
        Label("So habe ich dich verstanden")
        Text(answer, style = type.titleLarge)
        if (replies != null && editable && alternatives.size > 1) {
            Hint("Andere Erkennungen · Zum Auswählen antippen")
            alternatives.filter { it != answer }.forEach { option ->
                OutlinedButton(onClick = { onAnswer(option) }) { Text(option) }
            }
        }
    }
    if (editable && !active) TextButton(onClick = switchToWriting) { Text(if (replies == null) "Schriftlich weiterüben" else if (answer.isBlank()) "Eigene Antwort tippen" else "Erkannten Text bearbeiten") }
}
