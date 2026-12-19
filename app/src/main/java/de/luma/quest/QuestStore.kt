package de.luma.quest

import de.luma.course.Packs
import de.luma.course.ORIGINAL

import androidx.room.*
import de.luma.data.*
import de.luma.domain.*
import de.luma.course.Skill
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.Clock

@Entity(indices = [Index("day")])
data class QuestReceipt(@PrimaryKey val id: String, val day: Long, val comboXp: Int, val questXp: Int)

@Dao
interface QuestDao {
    @Query("SELECT * FROM Journey WHERE id = 1") suspend fun journey(): Journey?
    @Upsert suspend fun save(row: Journey)
    @Query("SELECT * FROM Mission WHERE start IN (:day,:week) AND ((weekly=0 AND start=:day) OR (weekly=1 AND start=:week)) ORDER BY id")
    suspend fun active(day: Long, week: Long): List<Mission>
    @Upsert suspend fun save(goals: List<Mission>)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun claim(row: QuestReceipt): Long
    @Update suspend fun update(receipt: QuestReceipt)
    @Query("SELECT COALESCE(SUM(comboXp),0) FROM QuestReceipt WHERE day=:day") suspend fun comboPaid(day: Long): Int
    @Query("SELECT COUNT(*) FROM UserProgress WHERE stage >= 1") suspend fun learnedWords(): Int
    @Query("SELECT COUNT(*) FROM GrammarProgress WHERE stage >= 6") suspend fun masteredRules(): Int
    @Query("SELECT COUNT(DISTINCT lessonId) FROM LearningHistory WHERE training=0") suspend fun topics(): Int
    @Query("SELECT COUNT(*) FROM LearningHistory WHERE day >= :start AND day < :end")
    suspend fun activity(start: Long,end: Long): Int
    @Query("SELECT COUNT(*) FROM Vocabulary") suspend fun vocabularyCount(): Int
    @Query("SELECT EXISTS(SELECT 1 FROM Lesson)") suspend fun hasLessons(): Boolean
    @Query("SELECT COALESCE(SUM(millis),0) FROM StudyEvent") suspend fun studiedMillis(): Long
    @Query("SELECT COUNT(*) FROM LearningHistory WHERE lessonId LIKE 'dialogue-%'") suspend fun dialogues(): Int
}

/** One store per Room database, no network identity and no replay of UI effects. */
class QuestStore(private val db: LumaDatabase,private val clock: Clock = Clock.systemUTC()) {
    private val dao = db.quests()
    private val learning = db.dao()

    private suspend fun pack() = Packs[checkNotNull(learning.settings()).courseId]
    private suspend fun active(day: Long): List<Mission> {
        val course = pack()
        return dao.active(day,Motivation.weekStart(day)).filter { mission ->
            if (course.id == ORIGINAL) Packs.all.none { it.id != ORIGINAL && mission.id.startsWith(it.prefix) }
            else mission.id.startsWith(course.prefix)
        }
    }
    fun observe() = db.invalidationTracker.createFlow("Journey","Mission","UserSettings").map {
        db.withTransaction {
            val row = checkNotNull(dao.journey())
            QuestState(row,active(row.day))
        }
    }.distinctUntilChanged()

    private suspend fun inputs(day: Long, opts: FocusSettings): PlanInput {
        val course = pack()
        val words = learning.progress().filter { Packs.byLesson(it.wordId) == course }
        val rules = db.grammar().progress().filter { Packs.byField(it.ruleId) == course }
        val knowledge = db.course().progress().filter { Packs.byField(it.fieldId) == course }
        val practiced = words.filter { it.attempts > 0 }
        val candidates = buildMap {
            put(Target.GRAMMAR,rules.sumOf { it.errors } + knowledge.filter { it.skill == Skill.GRAMMAR }.sumOf { it.errors })
            put(Target.REVIEW,practiced.sumOf { it.errors })
            put(Target.READ,knowledge.filter { it.skill == Skill.READ }.sumOf { it.errors })
        }
        val weak = candidates.maxByOrNull { it.value }?.takeIf { it.value > 0 }?.key
        val advanced = rules.count { it.stage >= 2 } >= 3 || practiced.count { it.stage >= 2 } >= 20 ||
            knowledge.count { it.stage >= 2 } >= 6
        val count = if (course.id == ORIGINAL) dao.vocabularyCount() + EnglishA1.WORD_COUNT else course.content.fields.sumOf { it.practice!!.pairs.size } + FrenchA1.WORD_COUNT
        return PlanInput(day,opts.focus,dao.activity(day-7,day),practiced.size,
            (count-practiced.count { it.attempts > it.errors }).coerceAtLeast(0),weak,course.scenes.isNotEmpty(),
            count > 0,advanced,opts.weekly)
    }

    private suspend fun today() = learningDay(clock.instant(),checkNotNull(learning.settings()).zone)

    suspend fun prepare(simplify: Boolean = false) = db.withTransaction {
        prepareDay(today(),checkNotNull(learning.options()),simplify)
    }

    private suspend fun prepareDay(day: Long, opts: FocusSettings, simplify: Boolean): QuestState {
        val previous = dao.journey()
        val j = when {
            previous == null -> Journey(anchor = Rewards.level(learning.xp()),day = day,
                millis = dao.studiedMillis(),topics = dao.topics(),talks = dao.dialogues())
            previous.day == day -> previous
            else -> previous.onDay(day).copy(comboToday = dao.comboPaid(day))
        }
        if (previous != j) dao.save(j)
        val current = active(day)
        if (!j.options.enabled || !opts.quests || (current.size == 4 && !simplify)) return QuestState(j,current)
        val p = inputs(day,opts)
        val week = current.filter { it.weekly }
        val daily = current.filterNot { it.weekly }.ifEmpty {
            QuestGenerator.generate(p,false,week.map { it.target }.toSet())
        }
        val goals = daily + week.ifEmpty { QuestGenerator.generate(p,true,daily.map { it.target }.toSet()) }
        val course = pack()
        val updated = goals.map { goal ->
            val g = if (simplify) QuestGenerator.simplify(p,goal) else goal
            if (g.id.startsWith(course.prefix)) g else g.copy(id = course.key(g.id))
        }
        if (updated != current) dao.save(updated)
        return QuestState(j,updated)
    }

    suspend fun configure(change: (QuestOptions) -> QuestOptions) = db.withTransaction {
        val j = checkNotNull(dao.journey())
        val prefs = change(j.options)
        val current = JourneyLevel.at(learning.xp()+j.bonus,j.anchor)
        require(prefs.design in -1..current.rank.ordinal)
        dao.save(j.copy(options = prefs))
        prepare()
        Unit
    }

    suspend fun exchange(id: String): Boolean = db.withTransaction {
        val day = today()
        val opts = checkNotNull(learning.options())
        val state = prepareDay(day,opts,false)
        if (!state.journey.options.enabled || !opts.quests) return@withTransaction false
        val replacement = QuestGenerator.exchange(inputs(day,opts),state.goals,id) ?: return@withTransaction false
        dao.save(listOf(replacement))
        true
    }

    /** Called within the same transaction as the answer or final credit. The primary key of
     * the receipt is the last line of defence against callbacks delivered more than once. */
    suspend fun record(event: LearningEvent, round: RoundRef? = null, score: Score? = null,
                       credit: Repository.Credit = Repository.Credit()): RewardNotice? = db.withTransaction {
        val current = checkNotNull(dao.journey())
        val flags = current.options
        if (!flags.enabled) {
            if (round != null) CelebrationStore(db).add(round,current,current,event.baseXp,
                emptyList(),emptyList(),credit.record,score)
            return@withTransaction null
        }
        val receipt = QuestReceipt(event.id,event.day,0,0)
        if (dao.claim(receipt) == -1L) return@withTransaction null
        val opts = checkNotNull(learning.options())
        val state = if (current.day == event.day)
            QuestState(current,if (opts.quests) active(event.day) else emptyList())
        else prepareDay(event.day,opts,false)
        val old = state.journey
        val combo = ComboManager.advance(old,event)
        val comboBonus = combo.comboXp - old.comboXp
        val changes = if (opts.quests) state.goals.mapNotNull { goal ->
            goal.advance(event).takeIf { it != goal }
        } else emptyList()
        val wins = changes.filter { it.done }
        val prize = wins.sumOf { it.reward }
        if (comboBonus + prize > 0) dao.update(receipt.copy(comboXp = comboBonus,questXp = prize))
        if (changes.isNotEmpty()) dao.save(changes)
        val paid = combo.copy(questXp = old.questXp + prize, wins = old.wins + wins.size)
        val next = if (!flags.achievements) paid else paid.copy(
            solved = old.solved + event.correct, readings = old.readings + event.read,
            hearings = old.hearings + event.listen, rules = old.rules + event.grammar,
            millis = old.millis + event.millis, talks = old.talks + event.count(Target.DIALOGUE),
            exams = old.exams + event.count(Target.EXAM), finals = old.finals + if (event.finalExam) 1 else 0,
            returns = old.returns + if (event.comeback) 1 else 0,
            topics = if (event.lesson) dao.topics() else old.topics)
        if (old != next) dao.save(next)

        val badges = if (flags.achievements) {
            val vocabulary = if (event.newWords + event.reviews > 0) dao.learnedWords() else 0
            val grammar = if (event.grammar > 0) dao.masteredRules() else 0
            val eligible = AchievementEngine.badges.filter { it.reaches(next,vocabulary,grammar) }
            if (eligible.isEmpty()) emptyList() else {
                val owned = learning.badges().map { it.id }.toSet()
                eligible.filterNot { it.id in owned }
            }
        } else emptyList()
        if (badges.isNotEmpty()) learning.unlock(badges.map { Achievement(it.id,event.time) })

        if (round != null) CelebrationStore(db).add(round,old,next,event.baseXp,wins,
            credit.unlocked + badges.map { it.id },credit.record,score)
        // Level and rank changes are presented only on a completed result page.
        val milestone = ComboManager.steps[next.combo]?.takeIf { old.combo != next.combo }
        val parts = buildList {
            if (milestone != null) add("$milestone ×${next.combo}" + if (comboBonus > 0) " +$comboBonus XP" else "")
            if (prize > 0) add("Quest geschafft · +$prize XP")
            if (badges.isNotEmpty()) add(badges.joinToString { it.name })
        }
        if (parts.isEmpty()) return@withTransaction null
        val cue = when {
            !flags.chimes || opts.focus || event.exam -> null
            milestone != null -> Cue.COMBO
            prize > 0 -> Cue.QUEST
            else -> Cue.BADGE
        }
        RewardNotice(event.id,parts.joinToString("\n"),cue)
    }
}
