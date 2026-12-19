package de.luma.course

import androidx.room.*
import de.luma.data.LumaDatabase
import de.luma.data.Repository
import de.luma.domain.*
import de.luma.quest.*
import java.time.Clock

@Entity
data class CoursePart(@PrimaryKey val id: String, val payload: String)

@Entity(indices = [Index("head"), Index("meaning")])
data class DictionaryRow(@PrimaryKey val id: String, val fieldId: String, val head: String,
                         val meaning: String, val payload: String)

@Dao
interface CourseDao {
    @Query("SELECT payload FROM CoursePart WHERE id=:id") suspend fun part(id: String): String?
    @Upsert suspend fun put(row: CoursePart)
    @Query("DELETE FROM CoursePart WHERE id=:key") suspend fun discard(key: String)
    @Query("DELETE FROM CoursePart WHERE id GLOB :pattern") suspend fun removeFields(pattern: String)
    @Query("SELECT payload FROM CoursePart WHERE id IN (:ids)") suspend fun fields(ids: List<String>): List<String>
    @Query("DELETE FROM DictionaryRow WHERE id GLOB :pattern AND id NOT GLOB :exclude") suspend fun clearWords(pattern: String,exclude: String)
    @Query("SELECT payload FROM CoursePart WHERE id GLOB :pattern") suspend fun reports(pattern: String): List<String>
    @Insert suspend fun insert(rows: List<DictionaryRow>)
    @Query("""SELECT * FROM DictionaryRow WHERE id GLOB :pattern AND id NOT GLOB :exclude AND ((head >= :prefix AND head < :end)
        OR (meaning >= :prefix AND meaning < :end)) ORDER BY head LIMIT 40""")
    suspend fun find(prefix: String, end: String, pattern: String, exclude: String): List<DictionaryRow>
    @Query("SELECT * FROM Competence") suspend fun progress(): List<Competence>
    @Query("SELECT * FROM Competence WHERE id=:key") suspend fun competence(key: String): Competence?
    @Upsert suspend fun save(records: List<Competence>)
}

class CourseRepository(private val db: LumaDatabase, private val clock: Clock = Clock.systemUTC(), courseId: String = ORIGINAL) {
    private val pack = Packs[courseId]
    private val pattern = pack.key("*")
    private val exclude = if (courseId == ORIGINAL) "de-??/*" else ""
    private val dao = db.course()
    private val learning = db.dao()
    private val rewards = Repository(db,clock)
    private val quest = QuestStore(db,clock)
    private fun slot(id: String, value: Any) = CoursePart(pack.key(id),json.toJson(value))

    // Run on a worker on first access. Only the small outline is needed to show the path.
    suspend fun open(): CourseState {
        val existing = dao.part(pack.key("guide"))?.let { json.fromJson(it,Guide::class.java) }
        val guide = existing?.takeIf { it.revision == pack.revision } ?: install(pack.content)
        return state(guide)
    }

    internal suspend fun install(content: Content): Guide {
        ContentValidator.validate(content)
        require("${content.source}-${content.target}" == pack.id)
        val guide = Guide(content.revision,content.levels,content.plans,content.fields.map {
            Outline(it.id,it.level,it.chapter,it.title,it.goal,it.rule,it.scene,it.interest)
        })
        val parts = content.fields.map { slot("field/${it.id}",it) }
        val rows = content.fields.flatMap { f ->
            f.words.map { DictionaryRow(pack.key("${f.id}/${it.term}"),f.id,it.term.folded(),it.translation.folded(),json.toJson(it)) }
        }
        db.withTransaction {
            val previous = dao.part(pack.key("guide"))?.let { json.fromJson(it,Guide::class.java) }
            if (previous != null && previous.revision != guide.revision)
                de.luma.safe.BackupMigrationManager.beforeCourseChange(db)
            dao.removeFields(pack.key("field/*"))
            dao.clearWords(pattern,exclude)
            parts.forEach { dao.put(it) }
            dao.insert(rows)
            dao.put(slot("guide",guide))
        }
        return guide
    }

    suspend fun search(term: String): List<Pair<String,Entry>> {
        val prefix = term.folded()
        return dao.find(prefix,prefix + '\uffff',pattern,exclude).map { it.fieldId to json.fromJson(it.payload,Entry::class.java) }
    }

    suspend fun fields(ids: List<String>) = dao.fields(ids.map { pack.key("field/$it") }).map {
        json.fromJson(it,Field::class.java).reference()
    }.also { require(it.size == ids.size) }

    private suspend fun run(id: String) = dao.part(pack.key(id))?.let {
        val run = json.fromJson(it,CourseRun::class.java)
        run.copy(cards = run.cards.map { card -> card.checked() })
    }

    suspend fun state(guide: Guide) = db.withTransaction {
        val ids = guide.fields.map { it.id }.toSet() +
            de.luma.domain.A1Courses.topics(pack.target).map { it.story }
        val reports = dao.reports(pack.key("report/*")).map { json.fromJson(it,Report::class.java) }
        CourseState(guide,dao.progress().filter { it.fieldId in ids },run("active"),run("last"),reports.sortedByDescending { it.time },
            dao.reports(pack.key("progress/field/*")).map { json.fromJson(it,FieldRecord::class.java) }.associateBy { it.id })
    }

    suspend fun start(round: CourseRun) = db.withTransaction {
        require(round.cards.all { Packs.byField(it.fieldId) == pack })
        check(dao.part(pack.key("active")) == null && round.cards.isNotEmpty() && round.marks.isEmpty())
        dao.put(slot("active",round))
    }

    suspend fun discard() = dao.discard(pack.key("active"))

    suspend fun draft(expected: CourseRun, text: String) = db.withTransaction {
        val current = run("active") ?: return@withTransaction
        if (current.id == expected.id && current.index == expected.index && !current.showing) {
            dao.put(slot("active",current.copy(draft = text)))
        }
    }

    // One transaction writes the checkpoint, evidence and any credit. An old callback cannot
    // submit the same answer a second time, even if a draft was saved in the meantime.
    suspend fun advance(old: CourseRun, next: CourseRun): Repository.Credit? = db.withTransaction {
        val saved = run("active") ?: return@withTransaction null
        if (saved.id != old.id || saved.index != old.index || saved.showing != old.showing)
            return@withTransaction null
        require(old.id == next.id && old.cards == next.cards)
        if (!next.done) {
            dao.put(slot("active",next))
            if (next.mode.test || next.marks.size == old.marks.size || old.current.question.skill.personal)
                return@withTransaction Repository.Credit()
            val correct = next.marks.last().ok ?: return@withTransaction Repository.Credit()
            val day = learningDay(clock.instant(),checkNotNull(learning.settings()).zone)
            val skill = old.current.question.skill
            val event = LearningEvent("course/${old.id}/${old.index}",day,clock.millis(),correct,
                read = if (correct && skill == Skill.READ) 1 else 0,
                listen = if (correct && skill == Skill.LISTEN) 1 else 0,
                grammar = if (skill == Skill.GRAMMAR) 1 else 0)
            return@withTransaction Repository.Credit(notice = quest.record(event,RoundRef(old.id,RoundKind.COURSE)))
        }
        dao.discard(pack.key("active"))
        dao.put(slot("last",next))
        val now = clock.instant()
        val zone = checkNotNull(learning.settings()).zone
        val day = learningDay(now,zone)
        val previous = dao.progress().associateBy { it.id }
        val records = next.marks.mapIndexedNotNull { i, m ->
            val card = next.cards[i]
            val ok = m.ok ?: return@mapIndexedNotNull null
            val record = previous[card.progressKey] ?: Competence(card.progressKey,card.fieldId,card.question.skill)
            record.review(ok,day,now.toEpochMilli(),card.question.kind.name)
        }
        dao.save(records)
        if (next.mode == RunMode.FIELD_TEST) {
            dao.updateRecord(next.cards.first().fieldId) {
                it.copy(right = next.right, scored = next.scored.size, total = next.cards.size)
            }
        }
        if (next.mode.test) {
            val marked = next.marks.filter { it.ok != null }
            dao.put(slot("report/${next.id}",Report(now.toEpochMilli(),next.mode,marked.count { it.ok == true },
                marked.size,next.cards.size,next.cards.first().question.skill.takeIf { next.mode == RunMode.CHECK })))
        }
        var stamp: String? = null
        if (next.mode == RunMode.CHAPTER && next.right >= 4 && next.scored.size == 6) {
            val first = fields(listOf(next.cards.first().fieldId)).single()
            val flags = db.quests().journey()?.options ?: QuestOptions()
            val id = "stamp/${pack.id}/${first.chapter}"
            if (flags.enabled && flags.achievements && learning.badges().none { it.id == id }) {
                learning.unlock(listOf(Achievement(id,now.toEpochMilli())))
                stamp = id
            }
        }
        if (next.mode == RunMode.PLACEMENT || next.scored.isEmpty()) return@withTransaction Repository.Credit()
        val row = LearningHistory(next.id,pack.history("course-${next.mode}"),now.toEpochMilli(),day,zone,
            next.right,next.scored.size,next.xp,true)
        check(learning.finish(row) != -1L)
        learning.record(StudyEvent(next.id,day,next.right,records.count { it.id in previous },0))
        val isTest = next.mode.test
        fun counted(skill: Skill) = if (!isTest) 0 else next.cards.indices.count {
            next.cards[it].question.skill == skill && next.marks[it].ok != null &&
                (skill == Skill.GRAMMAR || next.marks[it].ok == true)
        }
        val completed = isTest && next.marks.none { it.ok == null }
        val event = LearningEvent("course-finish/${row.id}",day,row.finishedAt,
            exam = isTest,lesson = next.mode == RunMode.FIELD,completedExam = completed,
            finalExam = completed && next.mode == RunMode.FINAL,baseXp = row.xp,
            read = counted(Skill.READ),listen = counted(Skill.LISTEN),grammar = counted(Skill.GRAMMAR),
            correct = if (isTest) next.right else 0)
        val credit = rewards.credit(row,false)
        credit.copy(notice = quest.record(event,RoundRef(next.id,RoundKind.COURSE),Score(row.correct,row.total),
            credit.copy(unlocked = credit.unlocked + listOfNotNull(stamp))))
    }
}
