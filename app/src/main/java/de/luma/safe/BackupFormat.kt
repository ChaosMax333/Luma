package de.luma.safe

import androidx.sqlite.db.SupportSQLiteDatabase
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import com.google.gson.stream.JsonWriter
import de.luma.BuildConfig
import de.luma.course.Packs
import java.io.*
import java.security.MessageDigest

internal const val CURRENT_SCHEMA = 5
internal const val LIMIT = 16 * 1024 * 1024
internal fun ByteArray.sha() = MessageDigest.getInstance("SHA-256").digest(this)

internal class LimitedBuffer(private val limit: Int = LIMIT) : ByteArrayOutputStream() {
    private fun checkSize(size: Int) {
        if (size > limit - count) throw IOException("Die Sicherung überschreitet das Größenlimit.")
    }
    override fun write(b: Int) { checkSize(1); super.write(b) }
    override fun write(b: ByteArray, off: Int, len: Int) { checkSize(len); super.write(b,off,len) }
}

internal fun InputStream.bounded() = use { input ->
    LimitedBuffer(LIMIT + 128).apply { input.copyTo(this) }.toByteArray()
}

internal data class Section(val name: String, val since: Int, val fields: String, val strings: String = "") {
    val columns = fields.split(" ")
    val text = strings.split(" ").toSet()
    private val predicate = if (name != "CoursePart") "" else
        " WHERE id != 'guide' AND id NOT GLOB 'field/*' AND id NOT GLOB 'de-??/guide' AND id NOT GLOB 'de-??/field/*'"
    val select = "SELECT " + columns.joinToString() + " FROM $name$predicate ORDER BY 1"
    val delete = "DELETE FROM $name$predicate"
    val insert = "INSERT INTO $name (" + columns.joinToString() + ") VALUES (" + columns.joinToString { "?" } + ")"
}

// The wire schema is fixed. Never interpolate table or column names from a file.
internal val sections = listOf(
    Section("UserProgress", 1, "wordId attempts errors stage dueDay updatedAt", "wordId"),
    Section("LearningHistory", 1, "id lessonId finishedAt day zone correct total xp training", "id lessonId zone"),
    Section("Streak", 1, "id lastDay count record"),
    Section("Achievement", 1, "id earnedAt", "id"),
    Section("UserSettings", 1, "id courseId goal appearance audio onboarded zone updatedAt", "courseId appearance zone"),
    Section("FocusSettings", 2, "id focus breakMinutes sounds volume badgeSound vibrateRight vibrateWrong animate quests bonus comeback weekly protection interests remind minute weekdays quiet quietFrom quietTo"),
    Section("SavedRound", 2, "id sessionId payload", "sessionId payload"),
    Section("StudyEvent", 2, "id day passed reviews millis shield", "id"),
    Section("GrammarNote", 3, "ruleId text favorite learned", "ruleId text"),
    Section("GrammarProgress", 3, "ruleId attempts errors stage dueDay", "ruleId"),
    Section("GrammarSlot", 3, "id payload", "payload"),
    Section("GrammarPreferences", 3, "id autoSave"),
    Section("CoursePart", 4, "id payload", "id payload"),
    Section("Competence", 4, "id fieldId skill attempts errors stage dueDay updatedAt lastKind", "id fieldId skill lastKind"),
    Section("Journey", 5, "id anchor day combo best comboToday comboXp questXp solved readings hearings rules talks exams finals returns topics millis wins enabled ranks combos achievements chimes design"),
    Section("Mission", 5, "id start weekly target goal reward progress exchanged", "id target"),
    Section("QuestReceipt", 5, "id day comboXp questXp", "id")
)

data class BackupPreview(val created: Long, val version: Int, val app: String, val schema: Int,
                         val courses: Map<String, Int>, val xp: Int, val level: Int, val rank: String,
                         val lessons: Int, val exams: Int, val passed: Int, val scored: Int)

internal object BackupFormat {
    fun capture(db: SupportSQLiteDatabase, created: Long, schema: Int = db.version): ByteArray {
        require(schema in 1..CURRENT_SCHEMA)
        val buffer = LimitedBuffer()
        JsonWriter(buffer.writer(Charsets.UTF_8)).use { out ->
            out.beginObject().name("format").value(1L).name("app").value(BuildConfig.VERSION_NAME)
                .name("created").value(created).name("schema").value(schema.toLong()).name("courses").beginObject()
            for (p in Packs.all) {
                val revision = if (schema < 4) null else db.query("SELECT payload FROM CoursePart WHERE id=?",
                    arrayOf(p.key("guide"))).use { c ->
                    if (c.moveToFirst()) org.json.JSONObject(c.getString(0)).getInt("revision") else null
                }
                out.name(p.id).value((revision ?: p.revision).toLong())
            }
            out.endObject().name("data").beginObject()
            for (section in sections.filter { it.since <= schema }) {
                out.name(section.name).beginArray()
                db.query(section.select).use { c ->
                    while (c.moveToNext()) {
                        out.beginArray()
                        section.columns.forEachIndexed { i, col ->
                            when {
                                c.isNull(i) -> out.nullValue()
                                col in section.text -> out.value(c.getString(i))
                                else -> out.value(c.getLong(i))
                            }
                        }
                        out.endArray()
                    }
                }
                out.endArray()
            }
            out.endObject().endObject()
        }
        return buffer.toByteArray()
    }

    private fun JsonReader.field(key: String) = apply { require(nextName() == key) }
    private fun JsonReader.string() = nextStringChecked(JsonToken.STRING)
    private fun JsonReader.number() = nextStringChecked(JsonToken.NUMBER).toLong()
    private fun JsonReader.nextStringChecked(type: JsonToken): String {
        require(peek() == type)
        return nextString()
    }

    fun read(body: ByteArray, target: SupportSQLiteDatabase? = null): BackupPreview {
        require(body.size <= LIMIT)
        val validator = BackupValidator()
        JsonReader(InputStreamReader(body.inputStream(), Charsets.UTF_8.newDecoder())).use { input ->
            input.beginObject()
            if (input.field("format").number() != 1L) throw IncompatibleBackup()
            val app = input.field("app").string()
            require(app.length in 1..80)
            val created = input.field("created").number()
            require(created in 1..253402300799999L)
            val version = input.field("schema").number()
            if (version !in 1L..CURRENT_SCHEMA.toLong()) throw IncompatibleBackup()
            input.field("courses").beginObject()
            val courses = linkedMapOf<String,Int>()
            while (input.hasNext()) {
                val id = input.nextName()
                val pack = Packs.all.find { it.id == id } ?: throw IncompatibleBackup()
                val rev = input.number()
                if (rev !in 1L..pack.revision.toLong()) throw IncompatibleBackup()
                require(courses.put(id,rev.toInt()) == null)
            }
            require(courses.isNotEmpty())
            input.endObject()
            input.field("data").beginObject()
            for (section in sections.filter { it.since <= version }) {
                input.field(section.name).beginArray()
                var previous: Any? = null
                val statement = target?.compileStatement(section.insert)
                try {
                    while (input.hasNext()) {
                        input.beginArray()
                        val row = linkedMapOf<String,Any?>()
                        section.columns.forEachIndexed { i, col ->
                            when {
                                col == "lastDay" && input.peek() == JsonToken.NULL -> {
                                    input.nextNull()
                                    row[col] = null
                                    statement?.bindNull(i+1)
                                }
                                col in section.text -> {
                                    val value = input.string()
                                    require(value.length <= 1_000_000 && '\u0000' !in value)
                                    row[col] = value
                                    statement?.bindString(i+1,value)
                                }
                                else -> {
                                    val value = input.number()
                                    row[col] = value
                                    statement?.bindLong(i+1,value)
                                }
                            }
                        }
                        input.endArray()
                        val key = checkNotNull(row.values.first())
                        require(previous == null || ordered(previous,key))
                        previous = key
                        validator.check(section.name,row)
                        statement?.executeInsert()
                    }
                } finally { statement?.close() }
                input.endArray()
            }
            input.endObject()
            input.endObject()
            require(input.peek() == JsonToken.END_DOCUMENT)
            return validator.finish(created,app,version.toInt(),courses)
        }
    }

    // SQLite BINARY sorts by unsigned UTF-8 bytes, including supplementary characters.
    private fun ordered(a: Any, b: Any): Boolean {
        if (a is Long) return a < b as Long
        val left = (a as String).toByteArray()
        val right = (b as String).toByteArray()
        for (i in 0 until minOf(left.size,right.size)) {
            if (left[i] != right[i]) return (left[i].toInt() and 255) < (right[i].toInt() and 255)
        }
        return left.size < right.size
    }
}

class IncompatibleBackup : IOException()
