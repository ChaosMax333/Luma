package de.luma

import androidx.room.Room
import de.luma.course.*
import de.luma.data.*
import de.luma.safe.*
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SafePolicyTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private fun isolated(test: suspend (LumaDatabase,BackupRepository) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context,LumaDatabase::class.java).build()
        val dir = File(context.cacheDir,UUID.randomUUID().toString())
        db.backupFolder = dir
        try {
            Repository(db).initialize()
            test(db,BackupRepository(db,dir))
        } finally { db.close(); dir.deleteRecursively() }
    }

    @Test fun encryptedExportRequiresCorrectPasswordAndAuthenticBytes() = isolated { _,safe ->
        val doc = MemoryDocument()
        val password = "sûr et privé 42".toCharArray()
        safe.export(doc,password)
        val first = doc.data
        assertFalse(first.decodeToString().contains("UserSettings"))
        assertTrue(runCatching { safe.prepare(doc) }.exceptionOrNull() is PasswordRequired)
        assertTrue(runCatching { safe.prepare(doc,"incorrect".toCharArray()) }.exceptionOrNull() is AuthenticationFailed)
        safe.restore(safe.prepare(doc,password))
        safe.export(doc,password)
        assertFalse(first.copyOfRange(6,34).contentEquals(doc.data.copyOfRange(6,34)))
        doc.data[35] = (doc.data[35].toInt() xor 1).toByte()
        assertTrue(runCatching { safe.prepare(doc,password) }.exceptionOrNull() is AuthenticationFailed)
    }

    @Test fun dailyWeeklyRetentionAndFailureKeepManualAndFiveValidGenerations() = isolated { db,safe ->
        val start = 1_800_000_000_000L
        fun day(d: Int) = start + 86400000L*d
        val manual = safe.create()
        assertFalse(db.automaticBackup(start))
        db.configureSafe(SafeSettings(Interval.DAILY,true))
        assertTrue(db.automaticBackup(start))
        assertFalse(db.automaticBackup(day(1)))
        for (i in 1..6) {
            Repository(db).settings { it.copy(goal = 50+i) }
            assertTrue(db.automaticBackup(day(i)))
            assertFalse(db.automaticBackup(day(i)))
        }
        db.configureSafe(SafeSettings(Interval.WEEKLY))
        assertFalse(db.automaticBackup(day(12)))
        assertTrue(db.automaticBackup(day(13)))
        assertTrue(db.automaticBackup(day(20)))
        val history = safe.entries()
        assertTrue(manual.file.exists())
        assertEquals(5,history.count { it.reason == Reason.AUTO })
        db.course().put(CoursePart("active","broken"))
        assertTrue(runCatching { db.automaticBackup(day(27)) }.isFailure)
        assertEquals(history,safe.entries())
        history.forEach { BackupFormat.read(Envelope.unpack(it.file.readBytes())) }
    }

    @Test fun revisionChangeBacksUpBeforeReplacingCourseIndexes() = isolated { db,safe ->
        val course = CourseRepository(db,courseId = "de-fr")
        val guide = course.open().guide
        assertTrue(safe.entries().isEmpty())
        db.course().put(CoursePart("de-fr/guide",json.toJson(guide.copy(revision = 1))))
        course.open()
        val entry = safe.entries().single()
        assertEquals(Reason.COURSE,entry.reason)
        val old = BackupFormat.read(Envelope.unpack(entry.file.readBytes()))
        assertEquals(1,old.courses.getValue("de-fr"))
        assertEquals(2,course.open().guide.revision)
    }

    @Test fun guardedMigrationCreatesOneRecoverableOriginal() = runBlocking {
        val name = "safe-" + UUID.randomUUID().toString()
        val dir = File(context.cacheDir,name)
        val tables = JSONObject(File("schemas/de.luma.data.LumaDatabase/1.json").readText())
            .getJSONObject("database").getJSONArray("entities")
        context.openOrCreateDatabase(name,0,null).use { sql ->
            repeat(tables.length()) {
                val row = tables.getJSONObject(it)
                sql.execSQL(row.getString("createSql").replace("\${TABLE_NAME}",row.getString("tableName")))
            }
            sql.execSQL("INSERT INTO UserSettings VALUES(1,'de-en',60,'DARK',1,1,'UTC',0)")
            sql.execSQL("INSERT INTO LearningHistory VALUES('abc','de-en-drinks',1,20000,'UTC',7,7,45,0)")
            sql.version = 1
        }
        val steps = listOf(MIGRATION_1_2,MIGRATION_2_3,MIGRATION_3_4,MIGRATION_4_5)
        val db = Room.databaseBuilder(context,LumaDatabase::class.java,name)
            .addMigrations(*steps.map { BackupMigrationManager.guard(it,dir) }.toTypedArray()).build()
        try {
            Repository(db).initialize()
            val safe = BackupRepository(db,dir)
            val backup = safe.entries().single()
            assertEquals(Reason.MIGRATION,backup.reason)
            val plan = safe.prepare(LocalBackupProvider(backup.file))
            assertEquals(1,plan.preview.schema)
            safe.restore(plan)
            assertEquals(45,db.dao().xp())
        } finally { db.close(); context.deleteDatabase(name); dir.deleteRecursively() }
    }
}
