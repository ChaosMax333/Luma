package de.luma.ui

import android.content.Context
import android.net.Uri
import android.text.format.Formatter
import android.widget.Toast
import de.luma.data.LumaDatabase
import de.luma.reminder.Reminders
import de.luma.safe.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.IOException

data class SafeState(
    val entries: List<BackupEntry> = emptyList(),
    val settings: SafeSettings = SafeSettings(),
    val exportTime: Long = 0,
    val exportSize: Long = 0,
    val message: String? = null,
    val preview: BackupPreview? = null,
    val passwordFor: Uri? = null,
    val busy: Boolean = false
)

class SafeActions(private val context: Context, private val db: LumaDatabase, private val scope: CoroutineScope,
                  private val reload: suspend () -> Unit) {
    private val directory by lazy { db.backupFolder ?: File(context.cacheDir,"test-safe-" + System.identityHashCode(db)) }
    private val repository by lazy { BackupRepository(db,directory) }
    private val mutable = MutableStateFlow(SafeState())
    val state = mutable.asStateFlow()
    private var prepared: PreparedRestore? = null

    private suspend fun refresh(): SafeState = withContext(Dispatchers.IO) {
        val export = runCatching { File(directory,"last-export").readText().split(" ") }.getOrNull()
        SafeState(repository.entries(),db.safeSettings(),export?.getOrNull(0)?.toLongOrNull() ?: 0L,
            export?.getOrNull(1)?.toLongOrNull() ?: 0L)
    }

    private fun run(uri: Uri? = null, block: suspend () -> String?) {
        if (state.value.busy) return
        mutable.value = state.value.copy(busy = true,message = null,passwordFor = null,preview = null)
        scope.launch {
            try {
                val message = block()
                mutable.value = refresh().copy(message = message,preview = prepared?.preview)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                prepared = null
                val message = when (e) {
                    is PasswordRequired -> null
                    is AuthenticationFailed -> "Passwort falsch oder Sicherung beschädigt."
                    is IncompatibleBackup -> "Dateiformat, Kurs oder Version ist mit dieser Luma-Version nicht kompatibel."
                    is SecurityException -> "Kein Zugriff auf die Datei. Wähle sie erneut aus."
                    is IOException -> "Sicherung nicht lesbar oder nicht vollständig geschrieben. Prüfe Speicherplatz, Dateianbieter und Größenlimit."
                    is IllegalStateException -> "Der Stand konnte nicht sicher übernommen werden. Öffne die Vorschau erneut."
                    else -> "Sicherung beschädigt oder Daten ungültig. Der Vorgang wurde abgebrochen."
                }
                mutable.value = state.value.copy(busy = false,message = message,
                    passwordFor = if (e is PasswordRequired || e is AuthenticationFailed) uri else null)
            }
        }
    }

    fun open() { prepared = null; run { null } }
    fun dismiss() {
        if (state.value.busy) return
        prepared = null
        mutable.value = state.value.copy(preview = null,passwordFor = null,message = null)
    }

    fun configure(options: SafeSettings) = run {
        withContext(Dispatchers.IO) {
            db.configureSafe(options)
            if (db.backupFolder == context.safeFolder()) SafeJob.schedule(context,options.interval)
        }
        null
    }

    fun create() = run {
        val entry = repository.create()
        "Interne Sicherung geprüft · " + Formatter.formatFileSize(context,entry.size)
    }

    fun export(uri: Uri, password: CharArray?) = run {
        try {
            val size = repository.export(DocumentBackupProvider(context.contentResolver,uri),password)
            "Export geprüft · " + Formatter.formatFileSize(context,size.toLong())
        } finally { password?.fill('\u0000') }
    }

    fun inspect(uri: Uri, password: CharArray? = null) = run(uri) {
        try {
            prepared = repository.prepare(DocumentBackupProvider(context.contentResolver,uri),password)
            null
        } finally { password?.fill('\u0000') }
    }

    fun inspect(entry: BackupEntry) = run {
        require(entry in state.value.entries)
        prepared = repository.prepare(LocalBackupProvider(entry.file))
        null
    }

    fun confirm() {
        val plan = prepared ?: return
        if (state.value.busy) return
        prepared = null
        run {
            repository.restore(plan)
            val scheduled = runCatching {
                withContext(Dispatchers.IO) {
                    if (db.backupFolder == context.safeFolder()) {
                        SafeJob.schedule(context,db.safeSettings().interval)
                        db.dao().options()?.let { Reminders.schedule(context,it) }
                    }
                }
            }.isSuccess
            Toast.makeText(context,if (scheduled) "Lernstand wiederhergestellt."
                else "Lernstand wiederhergestellt. Bitte überprüfe deine Zeitpläne.", Toast.LENGTH_LONG).show()
            reload()
            null
        }
    }
}
