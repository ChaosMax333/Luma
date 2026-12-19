package de.luma.safe

import android.content.ContentResolver
import android.net.Uri
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import de.luma.data.LumaDatabase
import de.luma.data.Repository
import java.io.*
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Providers transport complete envelopes, never SQL or credentials. */
interface BackupProvider {
    fun read(): InputStream
    fun write(bytes: ByteArray)
}

class DocumentBackupProvider(private val resolver: ContentResolver, private val uri: Uri) : BackupProvider {
    init { require(uri.scheme == ContentResolver.SCHEME_CONTENT) }
    override fun read() = resolver.openInputStream(uri) ?: throw IOException()
    override fun write(bytes: ByteArray) {
        val stream = resolver.openOutputStream(uri,"w") ?: throw IOException()
        stream.use { it.write(bytes) }
    }
}

class LocalBackupProvider internal constructor(internal val file: File) : BackupProvider {
    override fun read() = file.inputStream()
    override fun write(bytes: ByteArray) {
        val dir = checkNotNull(file.parentFile)
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException()
        val tmp = File.createTempFile("safe-", ".part", dir)
        try {
            tmp.outputStream().use { it.write(bytes); it.fd.sync() }
            require(tmp.inputStream().bounded().contentEquals(bytes))
            BackupFormat.read(Envelope.unpack(bytes))
            if (file.exists() || !tmp.renameTo(file)) throw IOException()
        } finally { if (tmp.exists()) tmp.delete() }
    }
}

enum class Reason(val label: String) {
    MANUAL("Manuell"), RESTORE("Vor Wiederherstellung"), MIGRATION("Vor Datenbankupdate"),
    COURSE("Vor Kursupdate"), AUTO("Automatisch")
}

data class BackupEntry(val file: File, val time: Long, val reason: Reason, val size: Long)

internal class LocalHistory(private val directory: File) {
    fun entries() = directory.listFiles().orEmpty().mapNotNull { file ->
        if (!file.isFile || file.extension != "lumabackup") return@mapNotNull null
        val parts = file.nameWithoutExtension.split('_')
        val time = parts.first().toLongOrNull() ?: return@mapNotNull null
        val reason = Reason.entries.find { it.name == parts.getOrNull(1) } ?: return@mapNotNull null
        BackupEntry(file,time,reason,file.length())
    }.sortedByDescending { it.time }

    fun save(body: ByteArray, reason: Reason): BackupEntry {
        val preview = BackupFormat.read(body)
        val file = File(directory,"${preview.created}_${reason.name}_${UUID.randomUUID()}.lumabackup")
        val provider = LocalBackupProvider(file)
        val bytes = Envelope.pack(body)
        provider.write(bytes)
        require(provider.read().bounded().contentEquals(bytes))
        if (reason != Reason.MANUAL) {
            entries().filter { it.reason != Reason.MANUAL && it.file != file }.drop(4).forEach { it.file.delete() }
        }
        return BackupEntry(file,preview.created,reason,file.length())
    }
}

class PreparedRestore internal constructor(
    val preview: BackupPreview, internal val body: ByteArray, internal val safety: BackupEntry
)

class BackupRepository(private val db: LumaDatabase, private val directory: File) {
    private val history = LocalHistory(directory)
    private val sql get() = db.openHelper.writableDatabase

    suspend fun entries() = withContext(Dispatchers.IO) { history.entries() }

    internal suspend fun capture(time: Long = System.currentTimeMillis()) = db.withTransaction {
        BackupFormat.capture(sql,time)
    }

    suspend fun create() = withContext(Dispatchers.IO) { history.save(capture(),Reason.MANUAL) }

    suspend fun export(provider: BackupProvider, password: CharArray? = null) = withContext(Dispatchers.IO) {
        val body = capture()
        BackupFormat.read(body)
        val bytes = Envelope.pack(body,password)
        provider.write(bytes)
        if (!provider.read().bounded().contentEquals(bytes)) throw IOException()
        runCatching { File(directory,"last-export").apply {
            directory.mkdirs()
            writeText(System.currentTimeMillis().toString() + " " + bytes.size)
        } }
        bytes.size
    }

    suspend fun prepare(provider: BackupProvider, password: CharArray? = null) = withContext(Dispatchers.IO) {
        val body = Envelope.unpack(provider.read().bounded(),password)
        val preview = BackupFormat.read(body)
        val safety = history.save(capture(),Reason.RESTORE)
        PreparedRestore(preview,body,safety)
    }

    /** Preview and commit use the same private snapshot, even if a provider replaces its file. */
    suspend fun restore(plan: PreparedRestore) = db.withTransaction {
        val before = BackupFormat.capture(sql,plan.safety.time)
        val safety = Envelope.unpack(plan.safety.file.inputStream().bounded())
        check(before.contentEquals(safety)) { "Der Lernstand hat sich geändert." }
        val wanted = BackupFormat.read(plan.body)
        require(wanted == plan.preview)
        sections.forEach { sql.execSQL(it.delete) }
        BackupFormat.read(plan.body,sql)
        if (wanted.schema < CURRENT_SCHEMA) Repository(db).initialize()
        checkDatabase(sql)
        val restored = BackupFormat.read(BackupFormat.capture(sql,wanted.created))
        check(restored.xp == wanted.xp && restored.lessons == wanted.lessons && restored.exams == wanted.exams)
    }
}

internal fun checkDatabase(sql: SupportSQLiteDatabase) {
    sql.query("PRAGMA quick_check").use { check(it.moveToFirst() && it.getString(0) == "ok" && !it.moveToNext()) }
    sql.query("PRAGMA foreign_key_check").use { check(!it.moveToFirst()) }
}
