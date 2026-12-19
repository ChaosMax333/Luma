package de.luma.safe

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.room.migration.Migration
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import de.luma.course.CoursePart
import de.luma.data.LumaDatabase
import kotlinx.coroutines.*
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit

enum class Interval(val label: String, val days: Int) {
    OFF("Aus",0), DAILY("Täglich bei Änderungen",1), WEEKLY("Wöchentlich",7)
}

data class SafeSettings(val interval: Interval = Interval.OFF, val encrypt: Boolean = false)

internal suspend fun LumaDatabase.safeSettings() = withTransaction {
    SafeSettings(course().part("safe/interval")?.let(Interval::valueOf) ?: Interval.OFF,
        course().part("safe/encrypt") == "true")
}

internal suspend fun LumaDatabase.configureSafe(settings: SafeSettings) = withTransaction {
    course().put(CoursePart("safe/interval",settings.interval.name))
    course().put(CoursePart("safe/encrypt",settings.encrypt.toString()))
}

internal fun Context.safeFolder() = File(noBackupFilesDir,"safe")

internal object BackupMigrationManager {
    fun guard(step: Migration, folder: File) = object : Migration(step.startVersion,step.endVersion) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // SQLite keeps user_version unchanged until the entire upgrade commits.
            if (db.version == startVersion && db.query("SELECT 1 FROM UserSettings LIMIT 1").use { it.moveToFirst() }) {
                LocalHistory(folder).save(BackupFormat.capture(db,System.currentTimeMillis(),startVersion),Reason.MIGRATION)
            }
            step.migrate(db)
            checkDatabase(db)
        }
    }

    fun beforeCourseChange(db: LumaDatabase) {
        val folder = db.backupFolder ?: return
        LocalHistory(folder).save(BackupFormat.capture(db.openHelper.writableDatabase,System.currentTimeMillis()),Reason.COURSE)
    }
}

internal suspend fun LumaDatabase.automaticBackup(now: Long = System.currentTimeMillis()) = withTransaction {
    val directory = backupFolder ?: return@withTransaction false
    val interval = safeSettings().interval
    if (interval == Interval.OFF) return@withTransaction false
    val history = LocalHistory(directory)
    val last = history.entries().firstOrNull { it.reason == Reason.AUTO }
    if (last != null) {
        val zone = ZoneId.systemDefault()
        fun day(time: Long) = Instant.ofEpochMilli(time).atZone(zone).toLocalDate().toEpochDay()
        if (now >= last.time && day(now)-day(last.time) < interval.days) return@withTransaction false
        if (interval == Interval.DAILY) {
            val previous = runCatching { Envelope.unpack(last.file.inputStream().bounded()).sha() }.getOrNull()
            if (previous != null && previous.contentEquals(BackupFormat.capture(openHelper.writableDatabase,last.time).sha()))
                return@withTransaction false
        }
    }
    history.save(BackupFormat.capture(openHelper.writableDatabase,now),Reason.AUTO)
    true
}

/** Android batches this optional periodic job. No process or wake lock is held between runs. */
class SafeJob : JobService() {
    private var running: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        running = CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = LumaDatabase.open(applicationContext)
                try { db.automaticBackup() } finally { db.close() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Luma","Automatic backup failed: " + e.javaClass.simpleName)
            } finally { if (isActive) jobFinished(params,false) }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        running?.cancel()
        return true
    }

    companion object {
        private const val JOB = 1616
        fun schedule(context: Context, interval: Interval) {
            val scheduler = context.getSystemService(JobScheduler::class.java)
            val old = scheduler.getPendingJob(JOB)
            if (interval == Interval.OFF) {
                if (old != null) scheduler.cancel(JOB)
                return
            }
            val millis = TimeUnit.DAYS.toMillis(interval.days.toLong())
            if (old?.intervalMillis == millis) return
            val job = JobInfo.Builder(JOB,ComponentName(context,SafeJob::class.java))
                .setPeriodic(millis).setPersisted(true).setRequiresStorageNotLow(true).build()
            check(scheduler.schedule(job) == JobScheduler.RESULT_SUCCESS)
        }
    }
}
