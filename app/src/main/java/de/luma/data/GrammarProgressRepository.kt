package de.luma.data

import de.luma.course.Packs
import de.luma.course.ORIGINAL

import androidx.room.*
import de.luma.domain.*
import de.luma.quest.*
import de.luma.grammar.*
import org.json.JSONArray
import org.json.JSONObject
import java.time.Clock

@Entity
data class GrammarPreferences(@PrimaryKey val id: Int = 1, val autoSave: Boolean = false)
@Entity
data class GrammarSlot(@PrimaryKey val id: Int, val payload: String)

@Dao
interface GrammarDao {
    @Query("SELECT * FROM GrammarNote") suspend fun notes(): List<GrammarNote>
    @Query("SELECT * FROM GrammarProgress") suspend fun progress(): List<GrammarProgress>
    @Query("SELECT * FROM GrammarPreferences WHERE id=1") suspend fun preferences(): GrammarPreferences?
    @Query("SELECT * FROM GrammarSlot WHERE id=:id") suspend fun slot(id: Int): GrammarSlot?
    @Upsert suspend fun save(note: GrammarNote)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun add(note: GrammarNote)
    @Upsert suspend fun save(row: GrammarProgress)
    @Upsert suspend fun save(row: GrammarPreferences)
    @Upsert suspend fun save(slot: GrammarSlot)
    @Query("DELETE FROM GrammarSlot WHERE id=:id") suspend fun discard(id: Int = 1)
}

data class GrammarState(
    val notes: Map<String, GrammarNote> = emptyMap(),
    val progress: Map<String, GrammarProgress> = emptyMap(),
    val autoSave: Boolean = false, val active: GrammarExam? = null, val last: GrammarExam? = null
)

// Store the actual generated tasks so a resumed test retains its order across generator changes.
private fun GrammarExam.slot(): GrammarSlot {
    val items = JSONArray()
    questions.forEach { q ->
        items.put(JSONObject().put("rule", q.ruleId).put("type", q.format.name)
            .put("en", q.example.english).put("de", q.example.german).put("source", q.example.source)
            .put("options", JSONArray(q.options)))
    }
    val attempts = JSONArray()
    answers.forEach { attempts.put(JSONObject().put("input", it.input).put("correct", it.correct)) }
    val json = JSONObject().put("id", id).put("training", training).put("show", showing)
        .put("draft", draft).put("items", items).put("answers", attempts)
    return GrammarSlot(if (finished) 2 else 1, json.toString())
}

internal fun GrammarSlot.restore(): GrammarExam {
    val json = JSONObject(payload)
    val items = json.getJSONArray("items")
    val questions = List(items.length()) { i ->
        val q = items.getJSONObject(i)
        val options = q.getJSONArray("options")
        GrammarExercise(q.getString("rule"), GrammarExample(q.getString("en"), q.getString("de"),
            if (q.has("source")) q.getString("source") else null), Format.valueOf(q.getString("type")),
            List(options.length()) { options.getString(it) })
    }.map(de.luma.grammar.ExerciseQuality::checkedGrammar)
    val attempts = json.getJSONArray("answers")
    val answers = List(attempts.length()) { i ->
        val row = attempts.getJSONObject(i)
        Attempt(row.getString("input"), if (row.has("correct")) row.getBoolean("correct") else null)
    }
    return GrammarExam(questions, json.getBoolean("training"), json.getString("id"), answers,
        json.getBoolean("show"), json.getString("draft"))
}

class GrammarProgressRepository(private val db: LumaDatabase, private val clock: Clock = Clock.systemUTC(),
                                courseId: String = ORIGINAL) {
    private val pack = Packs[courseId]
    private val active = 2 * pack.slot - 1
    private val dao = db.grammar()
    private val learning = db.dao()
    private val quest = QuestStore(db,clock)

    suspend fun read() = db.withTransaction {
        GrammarState(dao.notes().filter { Packs.byField(it.ruleId) == pack }.associateBy { it.ruleId }, dao.progress().filter { Packs.byField(it.ruleId) == pack }.associateBy { it.ruleId },
            dao.preferences()?.autoSave == true, dao.slot(active)?.restore(), dao.slot(active+1)?.restore())
    }

    suspend fun note(note: GrammarNote) = dao.save(note)
    suspend fun automatic(enabled: Boolean) = dao.save(GrammarPreferences(autoSave = enabled))
    suspend fun discard() = dao.discard(active)

    suspend fun start(exam: GrammarExam) = db.withTransaction {
        check(dao.slot(active) == null && learning.entry(exam.id) == null && exam.answers.isEmpty())
        require(exam.questions.all { Packs.byField(it.ruleId) == pack })
        dao.save(exam.slot().copy(id = active))
    }

    private suspend fun review(id: String, right: Boolean, day: Long) {
        val old = dao.progress().firstOrNull { it.ruleId == id } ?: GrammarProgress(id)
        val updated = old.review(right, day)
        dao.save(updated)
        if (!right && updated.errors >= 2 && dao.preferences()?.autoSave == true)
            dao.add(GrammarNote(id))
    }

    // A confirmed finding or a studio drill is evidence, never a graded quest event.
    suspend fun studioReview(rule: String, right: Boolean, event: String, remember: Boolean) = db.withTransaction {
        require(pack.topics.any { it.id == rule })
        val day = learningDay(clock.instant(),checkNotNull(learning.settings()).zone)
        if (learning.record(StudyEvent("studio/$event",day,0,0,0)) != -1L) {
            if (remember) dao.add(GrammarNote(rule))
            review(rule,right,day)
        }
    }

    suspend fun practice(id: String, right: Boolean, eventId: String? = null, parent: RoundRef? = null) = db.withTransaction {
        val day = learningDay(clock.instant(), checkNotNull(learning.settings()).zone)
        if (eventId != null && learning.record(StudyEvent("micro/$eventId", day, 0, 0, 0)) == -1L)
            return@withTransaction null
        review(id, right, day)
        // Incidental grammar hints are not a second answer.
        eventId?.let { quest.record(LearningEvent(it,day,clock.millis(),right,grammar = 1),
            parent ?: RoundRef(it,RoundKind.MINI),if (parent == null) Score(if (right) 1 else 0,1) else null) }
    }

    /** Compare with the last persisted step before touching either progress or XP. */
    suspend fun advance(previous: GrammarExam, next: GrammarExam): Repository.Credit = db.withTransaction {
        if (previous.id != next.id || dao.slot(active)?.restore() != previous) return@withTransaction Repository.Credit()
        val now = clock.instant()
        val zone = checkNotNull(learning.settings()).zone
        val day = learningDay(now, zone)
        var notice: RewardNotice? = null
        if (next.answers.size == previous.answers.size + 1) {
            next.answers.last().correct?.let { right ->
                review(previous.current.ruleId, right, day)
                if (next.training) notice = quest.record(LearningEvent("grammar/${next.id}/${previous.index}",
                    day,now.toEpochMilli(),right,grammar = 1),RoundRef(next.id,RoundKind.GRAMMAR))
            }
        }
        dao.save(next.slot().copy(id = if (next.finished) active+1 else active))
        if (!next.finished) return@withTransaction Repository.Credit(notice = notice)
        dao.discard(active)
        val result = next.result
        if (result.counted == 0) return@withTransaction Repository.Credit()
        val row = LearningHistory(next.id, pack.history("grammar"), now.toEpochMilli(), day, zone,
            result.right, result.counted, result.xp, true)
        if (learning.finish(row) == -1L) return@withTransaction Repository.Credit()
        learning.record(StudyEvent(next.id, day, result.right, 0, 0))
        val credit = Repository(db, clock).credit(row, false)
        val reward = quest.record(LearningEvent("grammar-finish/${row.id}",day,row.finishedAt,
            exam = !next.training,completedExam = !next.training,baseXp = row.xp,
            correct = if (next.training) 0 else row.correct,grammar = if (next.training) 0 else row.total),
            RoundRef(next.id,RoundKind.GRAMMAR),Score(row.correct,row.total),credit)
        credit.copy(cues = listOf(Cue.COMPLETE) + credit.cues,notice = reward)
    }
}
