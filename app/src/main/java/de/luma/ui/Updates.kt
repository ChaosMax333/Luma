package de.luma.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.luma.BuildConfig
import de.luma.update.*
import java.util.Locale

internal val LocalUpdates = staticCompositionLocalOf<UpdateViewModel?> { null }

@Composable
internal fun UpdateSettings(model: UpdateViewModel) {
    val state by model.state.collectAsStateWithLifecycle()
    if (state.stage == Stage.START) return
    var source by rememberSaveable(state.repo) { mutableStateOf(state.repo) }
    val repo = repository(source)
    val changed = source.trim() != state.repo
    Panel {
        Label("App-Updates · ${BuildConfig.VERSION_NAME}")
        Hint("Luma prüft öffentliche GitHub-Releases. Dabei werden keine Lerndaten gesendet.")
        if (BuildConfig.UPDATE_REPO.isBlank()) {
            OutlinedTextField(source, { source = it.take(180) }, Modifier.fillMaxWidth(),
                singleLine=true, label={ Text("GitHub-Repository") },
                placeholder={ Text("Besitzer/Repository") },
                isError=source.isNotBlank() && repo == null)
            if (changed) Link(if (source.isBlank()) "Quelle entfernen" else "Quelle speichern",
                source.isBlank() || repo != null) { model.configure(repo=repo.orEmpty()) }
            if (state.repo.isBlank()) Hint("Ohne Quelle bleibt die Suche aus. Trage nur ein vertrauenswürdiges Repository ein.")
        } else Hint("Quelle · ${state.repo}")
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("Beim Start suchen", Modifier.weight(1f))
            Switch(state.automatic, { model.configure(automatic=it) })
        }
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Choice("Stable",state.channel == Channel.STABLE,Modifier.weight(1f)) { model.configure(channel=Channel.STABLE) }
            Choice("Beta",state.channel == Channel.BETA,Modifier.weight(1f)) { model.configure(channel=Channel.BETA) }
        }
        Hint(if (state.channel == Channel.STABLE) "Nur reguläre Versionen."
            else "Auch Vorabversionen. Der Wechsel zurück zu Stable installiert keine ältere Version.")
        Action(if (state.stage == Stage.SEARCH) "Suche läuft …" else "Nach Updates suchen",
            state.repo.isNotBlank() && !changed && state.stage == Stage.IDLE,model::check)
        if (state.stage == Stage.IDLE && state.message.isNotEmpty()) Hint(state.message)
    }
}

@Composable
internal fun UpdateDialog(model: UpdateViewModel) {
    val state by model.state.collectAsStateWithLifecycle()
    val release = state.release ?: return
    val context = LocalContext.current
    fun allowed() = context.packageManager.canRequestPackageInstalls()
    var permitted by remember(release) { mutableStateOf(allowed()) }
    val settings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        permitted = allowed()
    }
    LaunchedEffect(state.file) {
        val file = state.file ?: return@LaunchedEffect
        if (!allowed()) {
            permitted = false
            model.installerFailed()
        } else try {
            context.startActivity(installerIntent(context,file))
            model.dismiss()
        } catch (_: RuntimeException) { model.installerFailed() }
    }
    val active = state.stage == Stage.DOWNLOAD || state.stage == Stage.VERIFY
    AlertDialog(onDismissRequest=model::dismiss, title={ Text("Luma ${release.version}") },
        text={
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                val size = String.format(Locale.GERMANY,"%.1f MB",release.bytes / 1_000_000.0)
                Text((if (release.beta) "Beta" else "Stable") + " · $size · Build ${release.code}")
                Hint("GitHub · ${state.repo}")
                if (active) {
                    if (state.stage == Stage.DOWNLOAD && state.percent < 100) {
                        LinearProgressIndicator(progress={ state.percent / 100f },modifier=Modifier.fillMaxWidth())
                        Text("Download · ${state.percent} %")
                    } else {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text("APK wird geprüft …")
                    }
                }
                if (state.stage == Stage.READY) {
                    Hint(if (permitted) "Paket und Signatur geprüft. Android fragt vor der Installation nach."
                        else "Erlaube Luma in Android das Installieren aus dieser Quelle. Die Installation bestätigst du danach separat.")
                }
                if (state.message.isNotEmpty()) Text(state.message,color=MaterialTheme.colorScheme.error)
                Text("Änderungen",style=MaterialTheme.typography.titleMedium)
                Text(release.notes.ifBlank { "Keine Versionshinweise hinterlegt." })
            }
        },
        confirmButton={
            when (state.stage) {
                Stage.OFFER -> TextButton(onClick=model::download) { Text("Herunterladen") }
                Stage.READY -> TextButton(onClick={
                    if (allowed()) model.install()
                    else try {
                        settings.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:" + context.packageName)))
                    } catch (_: RuntimeException) { model.installerFailed() }
                }) { Text(if (permitted) "Installieren" else "Freigabe öffnen") }
                else -> Unit
            }
        },
        dismissButton={ TextButton(onClick=model::dismiss) { Text(if (active) "Abbrechen" else "Später") } })
}
