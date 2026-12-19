package de.luma.ui

import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import de.luma.domain.*
import de.luma.reminder.Reminders
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun Toggle(name: String, on: Boolean, enabled: Boolean, update: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f))
        Switch(checked = on, onCheckedChange = update, enabled = enabled)
    }
}

@Composable
private fun TimeButton(label: String, minutes: Int, update: (Int) -> Unit) {
    val context = LocalContext.current
    TextButton(onClick = {
        TimePickerDialog(context, { _, h, m -> update(h * 60 + m) }, minutes / 60, minutes % 60, true).show()
    }) { Text("$label  %02d:%02d".format(minutes / 60, minutes % 60)) }
}

@Composable
private fun Remind(s: LearningState, vm: LearningViewModel) {
    val p = s.options
    val context = LocalContext.current
    var denied by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        denied = !allowed
        if (allowed) vm.preferences { it.copy(remind = true) }
    }
    Toggle("Lernerinnerung", p.remind, !s.busy) { enabled ->
        if (enabled && Build.VERSION.SDK_INT >= 33 && !Reminders.permitted(context)) {
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else vm.preferences { it.copy(remind = enabled) }
    }
    if (denied || (p.remind && !Reminders.permitted(context))) Hint("Android blockiert Benachrichtigungen. Du kannst sie in den App-Einstellungen erlauben.")
    if (p.remind) {
        TimeButton("Uhrzeit", p.minute) { time -> vm.preferences { it.copy(minute = time) } }
        listOf("Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag")
            .chunked(2).forEachIndexed { row, labels ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    labels.forEachIndexed { col, label ->
                        val bit = 1 shl (2 * row + col)
                        Choice(label, p.weekdays and bit != 0, Modifier.weight(1f), !s.busy) {
                            vm.preferences { it.copy(weekdays = it.weekdays xor bit) }
                        }
                    }
                }
            }
        Toggle("Ruhezeit", p.quiet, !s.busy) { value -> vm.preferences { it.copy(quiet = value) } }
        if (p.quiet) Row {
            TimeButton("Von", p.quietFrom) { time -> vm.preferences { it.copy(quietFrom = time) } }
            TimeButton("Bis", p.quietTo) { time -> vm.preferences { it.copy(quietTo = time) } }
        }
        val next = ReminderPlan.next(p, ZonedDateTime.now())
        if (next == null) Hint("Es ist keine Zeit aktiv. Prüfe Wochentage und Ruhezeit.")
        else Hint("Nächste Erinnerung ungefähr am " + next.format(DateTimeFormatter.ofPattern("EEEE, dd.MM. 'um' HH:mm", Locale.GERMAN)) +
            " Uhr. Android kann sie später zustellen.")
    }
}

@Composable
fun FocusControls(s: LearningState, vm: LearningViewModel, preview: (Cue) -> Unit) {
    val p = s.options
    var section by rememberSaveable { mutableIntStateOf(if (s.selected == "quest") 1 else -1) }
    Panel {
        Toggle("Luma Focus", p.focus, !s.busy) { value -> vm.preferences { it.copy(focus = value) } }
        Hint("Kürzere Runden, kleine Etappen und weniger Bewegung. Kein Zeitlimit.")
        BreakPicker(s, vm)
        Hint("Der Pausenhinweis gilt für Deep Focus.")
    }
    Panel {
        Label("Lektionslänge")
        val n = s.data.lessonSize
        val current = LessonLength.forCount(n) ?: LessonLength.STANDARD
        LessonLength.entries.forEach { length ->
            Choice("${length.label} · ${length.tasks.first}–${length.tasks.last} Aufgaben",
                current == length,Modifier.fillMaxWidth(),!s.busy) { vm.lessonSize(length.default) }
        }
        Row(Modifier.fillMaxWidth(),verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            OutlinedButton(onClick = { vm.lessonSize(n-1) },enabled = !s.busy && n > current.tasks.first) { Text("−") }
            Text("$n Aufgaben",style = type.titleMedium)
            OutlinedButton(onClick = { vm.lessonSize(n+1) },enabled = !s.busy && n < current.tasks.last) { Text("+") }
        }
        Hint("${current.wordCount(n)} Wörter und Ausdrücke pro neuer Lektion. Bei kleiner Auswahl kann die Runde kürzer sein.")
        if (p.focus) Hint("Luma Focus ist aktiv. Die kurze Runde mit 3 bis 5 Aufgaben hat Vorrang.")
    }
    listOf("Töne und Feedback", "Motivation und Streak", "Interessen", "Erinnerungen").forEachIndexed { i, label ->
        key(label) {
            Panel {
                OutlinedButton(onClick = { section = if (section == i) -1 else i }, modifier = Modifier.fillMaxWidth()) {
                    Text(label + if (section == i) "  −" else "  +")
                }
                if (section == i) when (i) {
                    0 -> {
                        Toggle("Soundeffekte", p.sounds, !s.busy) { value -> vm.preferences { it.copy(sounds = value) } }
                        var volume by remember(p.volume) { mutableFloatStateOf(p.volume.toFloat()) }
                        Text("Lautstärke · ${volume.toInt()} %")
                        Slider(value = volume, onValueChange = { volume = it }, valueRange = 0f..100f,
                            onValueChangeFinished = { vm.preferences { it.copy(volume = volume.toInt()) } })
                        Toggle("Ton für neue Erfolge", p.badgeSound, !s.busy) { v -> vm.preferences { it.copy(badgeSound = v) } }
                        Toggle("Vibration bei richtig", p.vibrateRight, !s.busy) { v -> vm.preferences { it.copy(vibrateRight = v) } }
                        Toggle("Vibration bei falsch", p.vibrateWrong, !s.busy) { v -> vm.preferences { it.copy(vibrateWrong = v) } }
                        Toggle("Erfolgsanimationen", p.animate, !s.busy) { v -> vm.preferences { it.copy(animate = v) } }
                        val display = s.celebrations
                        Label("Rundenabschluss")
                        Toggle("Level-Up-Animationen",display.levels,!s.busy) { v -> vm.configureCelebrations { it.copy(levels = v) } }
                        Toggle("Rangaufstiegsanimationen",display.ranks,!s.busy) { v -> vm.configureCelebrations { it.copy(ranks = v) } }
                        Toggle("Partikeleffekte reduzieren",display.fewerParticles,!s.busy) { v -> vm.configureCelebrations { it.copy(fewerParticles = v) } }
                        Toggle("Erfolgssounds",display.sounds,!s.busy) { v -> vm.configureCelebrations { it.copy(sounds = v) } }
                        Hint("Antworttöne bleiben separat aktiv. Focus zeigt eine ruhige Variante. Bei ausgeschalteten Animationen bleibt die Auswertung sichtbar.")
                        Label("Vorschau")
                        Hint(if (volume < 1f) "Die Lautstärke ist auf 0 %. Erhöhe sie für die Vorschau."
                            else "Die Vorschau nutzt die Medienlautstärke des Geräts. Du kannst sie auch bei ausgeschalteten Effekten anhören.")
                        Cue.entries.forEach { cue ->
                            val title = when (cue) {
                                Cue.RIGHT -> "Erfolgston abspielen"
                                Cue.WRONG -> "Fehlerton abspielen"
                                else -> "${cue.title} anhören"
                            }
                            OutlinedButton(onClick = { preview(cue) }, enabled = volume >= 1f && !s.busy,
                                modifier = Modifier.fillMaxWidth()) { Text(title) }
                        }
                    }
                    1 -> {
                        QuestOptionsPanel(s,vm)
                        Toggle("Bonusaufgaben anbieten", p.bonus, !s.busy) { v -> vm.preferences { it.copy(bonus = v) } }
                        Toggle("Wiedereinstieg anbieten", p.comeback, !s.busy) { v -> vm.preferences { it.copy(comeback = v) } }
                        Toggle("Streak-Schutz", p.protection, !s.busy) { v -> vm.preferences { it.copy(protection = v) } }
                        Hint("Ein ausgelassener Tag kann einmal in sieben Tagen überbrückt werden. Dabei bekommst du keine zusätzlichen Lerntage oder XP.")
                        Label("Wochenziel")
                        Text(if (p.weekly == 0) "Kein Wochenziel" else "${p.weekly} Tage pro Woche")
                        var days by remember(p.weekly) { mutableFloatStateOf(p.weekly.toFloat()) }
                        Slider(value = days, onValueChange = { days = it }, valueRange = 0f..7f, steps = 6,
                            onValueChangeFinished = { vm.preferences { it.copy(weekly = kotlin.math.round(days).toInt()) } })
                    }
                    2 -> {
                        Hint("Deine Themen kommen in gemischten Übungen häufiger vor. Passende Dialoge stehen weiter oben.")
                        Interest.entries.forEach { area ->
                            Choice(area.title, p.interests and area.bit != 0, Modifier.fillMaxWidth(), !s.busy) {
                                vm.preferences { it.copy(interests = it.interests xor area.bit) }
                            }
                        }
                    }
                    3 -> Remind(s, vm)
                }
            }
        }
    }
}
