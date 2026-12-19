package de.luma.ui

import android.net.Uri
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.luma.course.Packs
import de.luma.safe.Interval
import java.text.DateFormat
import java.util.Date

private fun date(time: Long) = DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT).format(Date(time))

@Composable
fun SafeScreen(vm: LearningViewModel) {
    val safe = vm.safe
    val state by safe.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val options = state.settings
    var exportUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) {
            if (options.encrypt || state.busy) exportUri = uri else safe.export(uri,null)
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) safe.inspect(uri)
    }
    val enabled = !state.busy
    val latest = state.entries.firstOrNull()
    val last = maxOf(state.exportTime,latest?.time ?: 0L)
    PageColumn {
        Title("Luma Safe",vm::back)
        Panel(color = colors.primaryContainer) {
            Label("Letzte erfolgreiche Sicherung")
            Heading(if (last > 0) date(last) else "Noch keine Sicherung")
            if (last > 0) Hint(if (state.exportTime > (latest?.time ?: 0L))
                "Export · " + Formatter.formatFileSize(context,state.exportSize)
                else "Intern · " + Formatter.formatFileSize(context,latest?.size ?: 0L))
            Hint("Interne Kopien gehen bei einer Deinstallation oder einem Geräteverlust verloren. Exportiere deinen Lernstand regelmäßig an einen sicheren Ort.")
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Action("Backup jetzt erstellen",enabled,safe::create)
            Link("Backup exportieren",enabled) { create.launch("Luma-${System.currentTimeMillis()}.lumabackup") }
            Link("Backup wiederherstellen",enabled) { open.launch(arrayOf("*/*")) }
        }
        Panel {
            Heading("Verschlüsselung")
            Toggle("Export mit Passwort",options.encrypt,enabled) { safe.configure(options.copy(encrypt = it)) }
            Hint(if (options.encrypt) "AES-256-GCM · Das Passwort wird bei jedem Export abgefragt. Ohne Passwort ist die Sicherung nicht wiederherstellbar."
                else "Exporte sind im Klartext lesbar. Wähle nur vertrauenswürdige Dateien. Die Prüfsumme schützt vor Übertragungsfehlern.")
        }
        Panel {
            Heading("Automatische Sicherungen")
            Interval.entries.forEach { interval ->
                Choice(interval.label,options.interval == interval,Modifier.fillMaxWidth(),enabled) {
                    safe.configure(options.copy(interval = interval))
                }
            }
            Hint("Android bestimmt den genauen Zeitpunkt. Schutzkopien vor Wiederherstellungen und Daten- oder Kursupdates bleiben aktiv. Die fünf neuesten automatischen Kopien bleiben gespeichert.")
        }
        Panel {
            Heading("Backup-Verlauf")
            val total = state.entries.sumOf { it.size }
            Hint("Intern · ${state.entries.size} Dateien · " + Formatter.formatFileSize(context,total))
            if (state.exportTime > 0) Hint("Letzter Export · " + date(state.exportTime) + " · " +
                Formatter.formatFileSize(context,state.exportSize))
            state.entries.forEach { entry ->
                HorizontalDivider()
                Label(entry.reason.label + " · " + date(entry.time))
                Link("Vorschau · " + Formatter.formatFileSize(context,entry.size),enabled) { safe.inspect(entry) }
            }
        }
        Panel {
            Heading("Datensicherheit")
            Hint("Interne Sicherungen liegen ohne zusätzliches Passwort im privaten App-Speicher. Eigene Notizen und gespeicherte Entwürfe können enthalten sein. Luma sendet keine Backups automatisch an Server.")
            Hint("Nur der gewählte Dateianbieter erhält den Export. Für USB, Nextcloud oder andere Speicher wähle den Anbieter im Android-Dateidialog. Pro Datei sind bis zu 16 MiB Nutzdaten möglich.")
        }
    }
    val export = exportUri
    val input = state.passwordFor
    if (export != null || input != null) PasswordDialog(export != null,state.message,
        cancel = { exportUri = null; safe.dismiss() }) { password ->
        exportUri = null
        if (export != null) safe.export(export,password) else safe.inspect(checkNotNull(input),password)
    } else state.message?.let { message ->
        AlertDialog(onDismissRequest = safe::dismiss, title = { Text("Luma Safe") },text = { Text(message) },
            confirmButton = { TextButton(onClick = safe::dismiss) { Text("Schließen") } })
    }
    state.preview?.let { p ->
        AlertDialog(onDismissRequest = safe::dismiss,title = { Text("Lernstand ersetzen?") },text = {
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Label(date(p.created))
                Text(p.courses.keys.joinToString(" · ") { Packs[it].name })
                Text("Level ${p.level} · ${p.rank} · ${p.xp} XP")
                Text("${p.lessons} abgeschlossene Lektionen")
                Text("Academy · ${p.exams} Prüfungen · ${p.passed} von ${p.scored} Aufgaben richtig")
                Hint("Backup v${p.version} · Luma ${p.app} · Schema ${p.schema}")
                Text("Dein aktueller Stand wurde intern gesichert. Die Wiederherstellung ersetzt alle Lernstände und Einstellungen auf diesem Gerät.")
            }
        },confirmButton = {
            TextButton(onClick = safe::confirm,enabled = enabled) { Text("Lernstand ersetzen",color = colors.error) }
        },dismissButton = { TextButton(onClick = safe::dismiss) { Text("Abbrechen") } })
    }
}

@Composable
private fun PasswordDialog(export: Boolean, message: String?, cancel: () -> Unit, submit: (CharArray) -> Unit) {
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    val keyboard = KeyboardOptions(keyboardType = KeyboardType.Password)
    AlertDialog(onDismissRequest = cancel, title = { Text(if (export) "Export verschlüsseln" else "Backup entsperren") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement = Arrangement.spacedBy(8.dp)) {
                message?.let { Text(it,color = colors.error) }
                if (export) Hint("Mindestens 10 Zeichen. Bewahre das Passwort getrennt auf.")
                OutlinedTextField(password,{ if (it.length <= 256) password = it },singleLine = true,
                    label = { Text("Passwort") },visualTransformation = PasswordVisualTransformation(),keyboardOptions = keyboard)
                if (export) OutlinedTextField(repeat,{ if (it.length <= 256) repeat = it },singleLine = true,
                    label = { Text("Passwort wiederholen") },visualTransformation = PasswordVisualTransformation(),keyboardOptions = keyboard)
            }
        }, confirmButton = {
            TextButton(enabled = password.isNotEmpty() && (!export || password.length >= 10 && password == repeat),
                onClick = { submit(password.toCharArray()) }) { Text(if (export) "Exportieren" else "Prüfen") }
        }, dismissButton = { TextButton(onClick = cancel) { Text("Abbrechen") } })
}
