package de.luma.data

import android.content.Context
import de.luma.safe.*
import android.util.Log
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import de.luma.domain.*
import de.luma.course.*
import de.luma.grammar.*
import de.luma.quest.*

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""CREATE TABLE FocusSettings (id INTEGER NOT NULL, focus INTEGER NOT NULL, breakMinutes INTEGER NOT NULL, sounds INTEGER NOT NULL, volume INTEGER NOT NULL, badgeSound INTEGER NOT NULL, vibrateRight INTEGER NOT NULL, vibrateWrong INTEGER NOT NULL, animate INTEGER NOT NULL, quests INTEGER NOT NULL, bonus INTEGER NOT NULL, comeback INTEGER NOT NULL, weekly INTEGER NOT NULL, protection INTEGER NOT NULL, interests INTEGER NOT NULL, remind INTEGER NOT NULL, minute INTEGER NOT NULL, weekdays INTEGER NOT NULL, quiet INTEGER NOT NULL, quietFrom INTEGER NOT NULL, quietTo INTEGER NOT NULL, PRIMARY KEY(id))""")
        db.execSQL("CREATE TABLE SavedRound (id INTEGER NOT NULL, sessionId TEXT NOT NULL, payload TEXT NOT NULL, PRIMARY KEY(id))")
        db.execSQL("""CREATE TABLE StudyEvent (id TEXT NOT NULL, day INTEGER NOT NULL, passed INTEGER NOT NULL,
            reviews INTEGER NOT NULL, millis INTEGER NOT NULL, shield INTEGER NOT NULL, PRIMARY KEY(id))""")
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE GrammarNote (ruleId TEXT NOT NULL PRIMARY KEY, text TEXT NOT NULL, favorite INTEGER NOT NULL, learned INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE GrammarProgress (ruleId TEXT NOT NULL PRIMARY KEY, attempts INTEGER NOT NULL, errors INTEGER NOT NULL, stage INTEGER NOT NULL, dueDay INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE GrammarSlot (id INTEGER NOT NULL PRIMARY KEY, payload TEXT NOT NULL)")
        db.execSQL("CREATE TABLE GrammarPreferences (id INTEGER NOT NULL PRIMARY KEY, autoSave INTEGER NOT NULL)")
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE CoursePart (id TEXT NOT NULL PRIMARY KEY, payload TEXT NOT NULL)")
        db.execSQL("CREATE TABLE DictionaryRow (id TEXT NOT NULL PRIMARY KEY, fieldId TEXT NOT NULL, head TEXT NOT NULL, meaning TEXT NOT NULL, payload TEXT NOT NULL)")
        db.execSQL("CREATE INDEX index_DictionaryRow_head ON DictionaryRow(head)")
        db.execSQL("CREATE INDEX index_DictionaryRow_meaning ON DictionaryRow(meaning)")
        db.execSQL("""CREATE TABLE Competence (id TEXT NOT NULL PRIMARY KEY, fieldId TEXT NOT NULL,
            skill TEXT NOT NULL, attempts INTEGER NOT NULL, errors INTEGER NOT NULL, stage INTEGER NOT NULL,
            dueDay INTEGER NOT NULL, updatedAt INTEGER NOT NULL, lastKind TEXT NOT NULL)""")
    }
}

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""CREATE TABLE Journey (id INTEGER NOT NULL PRIMARY KEY, anchor INTEGER NOT NULL,
            day INTEGER NOT NULL, enabled INTEGER NOT NULL, ranks INTEGER NOT NULL, combos INTEGER NOT NULL,
            achievements INTEGER NOT NULL, chimes INTEGER NOT NULL, design INTEGER NOT NULL,
            combo INTEGER NOT NULL, best INTEGER NOT NULL, comboToday INTEGER NOT NULL,
            comboXp INTEGER NOT NULL, questXp INTEGER NOT NULL, solved INTEGER NOT NULL,
            readings INTEGER NOT NULL, hearings INTEGER NOT NULL, rules INTEGER NOT NULL, talks INTEGER NOT NULL,
            exams INTEGER NOT NULL, finals INTEGER NOT NULL, returns INTEGER NOT NULL, topics INTEGER NOT NULL,
            millis INTEGER NOT NULL, wins INTEGER NOT NULL)""")
        db.execSQL("""CREATE TABLE Mission (id TEXT NOT NULL PRIMARY KEY, start INTEGER NOT NULL,
            weekly INTEGER NOT NULL, target TEXT NOT NULL, goal INTEGER NOT NULL, reward INTEGER NOT NULL,
            progress INTEGER NOT NULL, exchanged INTEGER NOT NULL)""")
        db.execSQL("CREATE INDEX index_Mission_start ON Mission(start)")
        db.execSQL("""CREATE TABLE QuestReceipt (id TEXT NOT NULL PRIMARY KEY, day INTEGER NOT NULL,
            comboXp INTEGER NOT NULL, questXp INTEGER NOT NULL)""")
        db.execSQL("CREATE INDEX index_QuestReceipt_day ON QuestReceipt(day)")
    }
}

@Database(
    entities = [Language::class, Course::class, CourseUnit::class, Lesson::class, Vocabulary::class,
        GrammarRule::class, ExerciseTemplate::class, UserProgress::class, LearningHistory::class,
        Streak::class, Achievement::class, UserSettings::class, FocusSettings::class, SavedRound::class, StudyEvent::class,
        GrammarNote::class, GrammarProgress::class, GrammarSlot::class, GrammarPreferences::class,
        CoursePart::class, DictionaryRow::class, Competence::class,
        Journey::class, Mission::class, QuestReceipt::class],
    version = 5, exportSchema = true
)
abstract class LumaDatabase : RoomDatabase() {
    internal var backupFolder: java.io.File? = null
    abstract fun quests(): QuestDao
    abstract fun course(): CourseDao
    abstract fun grammar(): GrammarDao
    abstract fun dao(): LearningDao

    companion object {
        fun open(context: Context): LumaDatabase =
            Room.databaseBuilder(context.applicationContext, LumaDatabase::class.java, "luma.db")
                .addMigrations(*listOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .map { BackupMigrationManager.guard(it,context.safeFolder()) }.toTypedArray())
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        Log.i("Luma", "Room created luma.db")
                    }

                    override fun onOpen(db: SupportSQLiteDatabase) {
                        Log.i("Luma", "Room opened luma.db schema=${db.version}")
                    }
                })
                .build().also { it.backupFolder = context.safeFolder() }
    }
}

@Dao
interface LearningDao {
    @Query("SELECT * FROM FocusSettings WHERE id = 1") suspend fun options(): FocusSettings?
    @Upsert suspend fun save(settings: FocusSettings)
    @Query("SELECT * FROM SavedRound WHERE id = :id") suspend fun checkpoint(id: Int = 1): SavedRound?
    @Upsert suspend fun save(round: SavedRound)
    @Query("DELETE FROM SavedRound WHERE sessionId = :id") suspend fun clearRound(id: String)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun record(event: StudyEvent): Long
    @Query("""SELECT day, SUM(passed) AS rightCount, SUM(reviews) AS reviews,
        SUM(millis) AS millis, MAX(shield) AS protectedDay FROM StudyEvent GROUP BY day""")
    suspend fun days(): List<DayStats>
    @Query("SELECT MAX(day) FROM StudyEvent WHERE shield = 1") suspend fun lastShield(): Long?
    @Query("SELECT * FROM LearningHistory WHERE id = :id") suspend fun entry(id: String): LearningHistory?
    @Upsert suspend fun updateHistory(row: LearningHistory)
    @Query("SELECT COALESCE(SUM(xp), 0) FROM LearningHistory") suspend fun xp(): Int
    @Query("SELECT COALESCE(SUM(xp), 0) FROM LearningHistory WHERE id >= :round || '/' AND id < :round || '0'")
    suspend fun deepXp(round: String): Int
    @Query("SELECT DISTINCT lessonId FROM LearningHistory WHERE training = 0") suspend fun completed(): List<String>
    @Query("SELECT COUNT(*) FROM UserProgress WHERE stage >= 6") suspend fun mastered(): Int

    @Upsert suspend fun languages(rows: List<Language>)
    @Upsert suspend fun courses(rows: List<Course>)
    @Upsert suspend fun units(rows: List<CourseUnit>)
    @Upsert suspend fun lessons(rows: List<Lesson>)
    @Upsert suspend fun words(rows: List<Vocabulary>)
    @Upsert suspend fun rules(rows: List<GrammarRule>)
    @Upsert suspend fun templates(rows: List<ExerciseTemplate>)
    @Query("SELECT * FROM Language") suspend fun languages(): List<Language>
    @Query("SELECT * FROM Course") suspend fun courses(): List<Course>
    @Query("SELECT * FROM CourseUnit ORDER BY position") suspend fun units(): List<CourseUnit>
    @Query("SELECT * FROM Lesson ORDER BY position") suspend fun lessons(): List<Lesson>
    @Query("SELECT * FROM Vocabulary") suspend fun words(): List<Vocabulary>
    @Query("SELECT * FROM GrammarRule") suspend fun rules(): List<GrammarRule>
    @Query("SELECT * FROM ExerciseTemplate") suspend fun templates(): List<ExerciseTemplate>

    @Query("SELECT * FROM UserProgress") suspend fun progress(): List<UserProgress>
    @Query("SELECT * FROM UserProgress WHERE wordId = :id") suspend fun progress(id: String): UserProgress?
    @Upsert suspend fun save(row: UserProgress)
    @Query("SELECT * FROM UserSettings WHERE id = 1") suspend fun settings(): UserSettings?
    @Upsert suspend fun save(row: UserSettings)
    @Query("SELECT * FROM Streak WHERE id = 1") suspend fun streak(): Streak?
    @Upsert suspend fun save(row: Streak)
    @Query("SELECT * FROM LearningHistory ORDER BY finishedAt DESC") suspend fun history(): List<LearningHistory>
    @Query("SELECT COUNT(*) FROM LearningHistory WHERE training = 0") suspend fun lessonCount(): Int
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun finish(row: LearningHistory): Long
    @Query("SELECT * FROM Achievement") suspend fun badges(): List<Achievement>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun unlock(rows: List<Achievement>)
}
