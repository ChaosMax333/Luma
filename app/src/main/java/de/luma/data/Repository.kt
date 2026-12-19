package de.luma.data

import de.luma.course.*
import de.luma.course.ORIGINAL

import android.util.Log
import androidx.room.withTransaction
import de.luma.domain.*
import de.luma.quest.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.ZoneId

data class Snapshot(
    val settings: UserSettings,
    val progress: Map<String, UserProgress>,
    val history: List<LearningHistory>,
    val streak: Streak,
    val badges: Set<String>,
    val options: FocusSettings = FocusSettings(),
    val days: List<DayStats> = emptyList(),
    val saved: SavedRound? = null,
    val adaptive: Adaptation = Adaptation(),
    val lessonSize: Int = LessonLength.STANDARD.default,
    val recentTasks: Set<String> = emptySet(),
    val dialogs: Map<String, DialogCheckpoint> = emptyMap()
)

class Repository(private val db: LumaDatabase, private val clock: Clock = Clock.systemUTC()) {
    private val dao = db.dao()
    private val quest = QuestStore(db,clock)
    private val pack by lazy { English.catalog() }

    suspend fun initialize(): Catalog = db.withTransaction {
        if (dao.options() == null) dao.save(FocusSettings())
        Log.d("Luma", "Seeding course catalog")
        dao.languages(pack.languages)
        dao.courses(pack.courses)
        dao.units(pack.units)
        dao.lessons(pack.lessons)
        dao.words(pack.words)
        dao.rules(pack.rules)
        dao.templates(pack.templates)
        if (dao.settings() == null) {
            Log.d("Luma", "Creating initial settings")
            dao.save(UserSettings(zone = ZoneId.systemDefault().id))
        }
        quest.prepare()
        Log.d("Luma", "Reading persisted catalog")
        Catalog(dao.languages(), dao.courses(), dao.units(), dao.lessons(), dao.words(),
            dao.rules(), dao.templates())
    }

    private suspend fun adaptive(course: String) = db.course().part(Packs[course].key("a1/adaptive"))?.let {
        json.fromJson(it,Adaptation::class.java)
    } ?: Adaptation()

    private suspend fun saveAdaptive(course: String,data: Adaptation) =
        db.course().put(CoursePart(Packs[course].key("a1/adaptive"),json.toJson(data)))

    suspend fun difficulty(pace: Pace) = db.withTransaction {
        val course = checkNotNull(dao.settings()).courseId
        saveAdaptive(course,adaptive(course).copy(pace = pace))
    }

    suspend fun lessonSize(count: Int) {
        require(LessonLength.forCount(count) != null)
        db.course().put(CoursePart("trainer/size",count.toString()))
    }

    private suspend fun recent(course: String) = db.course().part("trainer/recent/$course")
        ?.split(',').orEmpty()

    fun observe(): Flow<Snapshot> = db.invalidationTracker.createFlow(
        "UserProgress", "UserSettings", "Streak", "LearningHistory", "Achievement", "FocusSettings", "StudyEvent", "SavedRound", "CoursePart"
    ).map {
        db.withTransaction {
            val settings = checkNotNull(dao.settings())
            val pack = Packs[settings.courseId]
            Snapshot(settings, dao.progress().filter { Packs.byLesson(it.wordId) == pack }.associateBy { it.wordId },
                dao.history(), dao.streak() ?: Streak(), dao.badges().map { it.id }.toSet(),
                dao.options() ?: FocusSettings(), dao.days(), dao.checkpoint(pack.slot),
                adaptive(pack.id),
                db.course().part("trainer/size")?.toIntOrNull()?.takeIf { LessonLength.forCount(it) != null }
                    ?: LessonLength.STANDARD.default, recent(pack.id).toSet(),
                db.course().reports(pack.key("dialog/*")).map {
                    json.fromJson(it, DialogCheckpoint::class.java)
                }.associateBy { it.sceneId })
        }
    }

    suspend fun settings(change: (UserSettings) -> UserSettings) = db.withTransaction {
        val before = checkNotNull(dao.settings())
        val after = change(before).copy(updatedAt = clock.millis())
        require(after.courseId in Packs.all.map { it.id })
        dao.save(after)
        if (after.courseId != before.courseId) quest.prepare()
        Unit
    }

    suspend fun options(change: (FocusSettings) -> FocusSettings): FocusSettings = db.withTransaction {
        val before = dao.options() ?: FocusSettings()
        val after = change(before)
        dao.save(after)
        if (before.focus != after.focus || before.weekly != after.weekly || before.quests != after.quests)
            quest.prepare(simplify = after.focus || before.weekly != after.weekly)
        after
    }

    suspend fun checkpoint(round: Session) = db.withTransaction { dao.save(round.checkpoint()) }
    suspend fun discard(id: String) = dao.clearRound(id)

    data class Credit(val cues: List<Cue> = emptyList(), val bonus: Int = 0, val notice: RewardNotice? = null,
                      val unlocked: List<String> = emptyList(), val record: Int = 0)

    /** Update streak and milestones only in the same transaction as the first credit. */
    internal suspend fun credit(row: LearningHistory, lesson: Boolean, bonus: Int = 0): Credit {
        val old = dao.streak() ?: Streak()
        val shield = Motivation.canProtect(old, row.day, dao.options()?.protection == true, dao.lastShield())
        if (shield) dao.record(StudyEvent("shield-${row.day}", row.day - 1, 0, 0, 0, true))
        val streak = Motivation.streak(old, row.day, shield)
        if (streak != old) dao.save(streak)
        val flags = db.quests().journey()?.options ?: QuestOptions()
        val record = streak.record.takeIf { it > old.record } ?: 0
        if (!flags.enabled || !flags.achievements) return Credit(bonus = bonus,record = record)
        val xp = dao.xp()
        val course = Packs[checkNotNull(dao.settings()).courseId]
        val unlocked = buildSet {
            if (row.correct > 0) add("first/${course.id}")
            if (row.lessonId.startsWith("dialogue-")) add("talk/${course.id}")
            if (row.lessonId.startsWith("course-FINAL") && row.correct == row.total && row.total == course.content.plans.final) add("perfect/${course.id}")
            if (lesson) {
                addAll(Rewards.earned(dao.lessonCount(), row.correct == row.total, streak.record))
                val completed = dao.completed().toSet()
                val active = if (course.id == ORIGINAL) pack else course.trainer()
                for (unit in active.units) {
                    val lessons = active.lessons.filter { it.unitId == unit.id }
                    if (lessons.isNotEmpty() && lessons.all { it.id in completed }) add(unit.id)
                }
            }
            if (streak.record >= 3) add("three")
            if (streak.record >= 7) add("week")
            if (xp >= 100) add("xp100")
            if (xp >= 500) add("xp500")
            if (row.lessonId.startsWith("dialogue-")) add("talk")
            if (dao.mastered() > 0) add("master")
        } - dao.badges().map { it.id }.toSet()
        if (unlocked.isNotEmpty()) dao.unlock(unlocked.map { Achievement(it, row.finishedAt) })
        return Credit(buildList {
            if (unlocked.isNotEmpty()) add(Cue.BADGE)
        }, bonus,unlocked = unlocked.toList(),record = record)
    }

    suspend fun answer(session: Session, results: Map<String, Boolean>, elapsed: Long = 0, issueRule: String? = null): Credit = db.withTransaction {
        val now = clock.instant()
        val zone = checkNotNull(dao.settings()).zone
        val day = learningDay(now, zone)
        val meta = session.question.info
        val tracked = if (meta?.repeatWord == false) emptyMap() else results
        val old = tracked.keys.associateWith { dao.progress(it) }
        val passed = results.values.all { it }
        val event = StudyEvent("${session.id}-${session.prior + session.index}", day,
            if (passed && !session.question.correction) 1 else 0, old.values.count { it != null }, elapsed)
        if (dao.record(event) == -1L) return@withTransaction Credit()
        val grammar = GrammarProgressRepository(db, clock)
        val rule = meta?.rule
        if (rule != null) {
            if (!passed || !meta.helped) grammar.practice(rule, passed)
        } else if (issueRule != null) grammar.practice(issueRule, false)
        if (!session.question.correction) {
            val course = Packs.byLesson(session.question.word.lessonId).id
            val key = session.question.fingerprint
            val history = (recent(course) - key + key).takeLast(64)
            db.course().put(CoursePart("trainer/recent/$course",history.joinToString(",")))
        }
        if (meta != null && !session.question.correction) {
            val language = Packs.byLesson(session.lessonId).id
            saveAdaptive(language,adaptive(language).record(meta.topic,meta.skill,passed,meta.helped))
            if (session.lessonId.startsWith("$language-a1-")) {
                val field = A1Courses.story(meta.topic)
                val key = "$field/${meta.skill}"
                val previous = db.course().competence(key) ?: Competence(key,field,meta.skill)
                db.course().save(listOf(previous.review(passed,day,now.toEpochMilli(),meta.title)))
            }
        }
        for ((id, correct) in tracked) {
            dao.save(Repetition.review(old[id] ?: UserProgress(id), correct, day, now.toEpochMilli(),
                session.question.correction || id in session.missedWords || meta?.helped == true))
        }
        dao.save(session.graded(results).checkpoint())
        val signal = LearningEvent("word/${event.id}",day,now.toEpochMilli(),passed,
            listen = if (passed && (session.question.kind == Kind.LISTEN || meta?.skill == Skill.LISTEN)) 1 else 0,
            read = if (passed && meta?.skill == Skill.READ) 1 else 0,
            grammar = if (meta?.skill == Skill.GRAMMAR) 1 else 0,
            newWords = tracked.count { (key,ok) ->
                val prior = old[key]
                ok && (prior == null || prior.attempts == prior.errors)
            },
            reviews = event.reviews, millis = elapsed)
        val ref = RoundRef(session.id,RoundKind.TRAINER)
        if (!session.deep) return@withTransaction Credit(notice = quest.record(signal,ref))
        val id = "${session.id}/$day"
        val previous = dao.entry(id)
        val delta = if (passed) 5 else 0
        val row = LearningHistory(id, Packs.byLesson(session.question.word.lessonId).history(Mode.DEEP.name), now.toEpochMilli(), day, zone,
            (previous?.correct ?: 0) + event.passed, (previous?.total ?: 0) + 1,
            (previous?.xp ?: 0) + delta, true)
        dao.updateHistory(row)
        val earned = credit(row.copy(xp = delta), false)
        earned.copy(notice = quest.record(signal.copy(baseXp = delta),ref,credit = earned))
    }

    suspend fun dialogueAnswer(round: Conversation, accepted: Boolean, millis: Long, issueRule: String? = null): Credit = db.withTransaction {
        val now = clock.instant()
        val day = learningDay(now,checkNotNull(dao.settings()).zone)
        val key = "turn/${round.id}/${round.attempts}"
        if (dao.entry(round.id) != null || dao.record(StudyEvent(key, day, 0, 0, 0)) == -1L)
            return@withTransaction Credit()
        if (issueRule != null) GrammarProgressRepository(db,clock).practice(issueRule,false)
        val slot = Packs.byLesson(round.scene.unitId).key("dialog/${round.scene.id}")
        if (round.complete) {
            db.course().discard(slot)
            finishDialogue(round,millis,accepted)
        } else {
            db.course().put(CoursePart(slot,json.toJson(round.progress())))
            Credit(notice = quest.record(LearningEvent(key,day,now.toEpochMilli(),accepted),
                RoundRef(round.id,RoundKind.DIALOGUE)))
        }
    }

    suspend fun finishDialogue(round: Conversation, millis: Long = 0, lastVerdict: Boolean? = null): Credit = db.withTransaction {
        check(round.complete)
        val now = clock.instant()
        val zone = checkNotNull(dao.settings()).zone
        val row = LearningHistory(round.id, round.scene.id, now.toEpochMilli(), learningDay(now, zone),
            zone, round.firstTry, round.scene.total, round.xp, training = true)
        if (dao.finish(row) == -1L) return@withTransaction Credit()
        dao.record(StudyEvent(round.id, row.day, round.firstTry, 0, millis))
        val earned = credit(row,false)
        earned.copy(notice = quest.record(LearningEvent("dialogue/${row.id}",row.day,
            row.finishedAt,lastVerdict,dialogue = true,millis = millis,baseXp = row.xp),
            RoundRef(round.id,RoundKind.DIALOGUE),Score(row.correct,row.total),earned))
    }

    suspend fun finish(session: Session): Credit = db.withTransaction {
        check(!session.deep && session.last && session.verdict != null)
        val now = clock.instant()
        val zone = checkNotNull(dao.settings()).zone
        val day = learningDay(now, zone)
        val bonus = if (session.mode == Mode.RETURN && Motivation.comeback(day, dao.history()))
            Motivation.COMEBACK_XP else 0
        val row = LearningHistory(session.id, session.lessonId, now.toEpochMilli(), day, zone,
            session.correct, session.total, session.copy(bonusXp = 0).xp + bonus, session.training)
        dao.clearRound(session.id)
        if (dao.finish(row) == -1L) return@withTransaction Credit()
        if (session.fieldStep in 1..4) {
            val field = Packs.byLesson(session.lessonId).content.fields.single {
                it.path?.topic == session.lessonId.substringAfter("-a1-")
            }
            db.course().updateRecord(field.id) { it.copy(completed = it.completed + session.fieldStep) }
        }
        val earned = credit(row,!session.training,bonus)
        earned.copy(notice = quest.record(LearningEvent(
            "finish/${row.id}",day,row.finishedAt,lesson = !session.training,
            comeback = bonus > 0,baseXp = row.xp),
            RoundRef(session.id,RoundKind.TRAINER),Score(row.correct,row.total),earned))
    }
}
