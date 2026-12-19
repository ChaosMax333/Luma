package de.luma.safe

import de.luma.course.*
import de.luma.data.*
import de.luma.domain.*
import de.luma.quest.*
import de.luma.quest.Target
import java.time.ZoneId

internal class BackupValidator {
    private var xp = 0L
    private var anchor = 0
    private var lessons = 0
    private var exams = 0
    private var passed = 0
    private var scored = 0
    private var active: String? = null
    private var options = false
    private var rows = 0
    private val open = mutableSetOf<String>()
    private val finished = mutableSetOf<String>()

    fun check(table: String, row: Map<String,Any?>) {
        require(++rows <= 250_000)
        fun n(key: String) = row.getValue(key) as Long
        fun s(key: String) = row.getValue(key) as String
        val id = row.values.first().toString()
        require(id.isNotBlank() && id.length <= 1024)
        for ((key,value) in row) if (value is Long) {
            when {
                key == "design" -> require(value in -1L..Rank.entries.lastIndex.toLong())
                key == "weekly" && table == "FocusSettings" -> require(value in 0..7)
                key in flags -> require(value in 0..1)
                key in dates -> require(value in -1000000..1000000)
                key in times -> require(value in 0..253402300799999L)
                else -> require(value in 0..Int.MAX_VALUE.toLong())
            }
        }
        if ("zone" in row) ZoneId.of(s("zone"))
        if ("attempts" in row) require(n("stage") in 0..6 && n("errors") <= n("attempts"))
        if (table in singletons) require(id == "1")
        when (table) {
            "UserSettings" -> {
                active = s("courseId")
                Appearance.valueOf(s("appearance"))
                require(n("goal") > 0)
            }
            "FocusSettings" -> {
                require(n("volume") <= 100 && n("weekdays") <= 127)
                for (key in listOf("minute","quietFrom","quietTo")) require(n(key) <= 1439)
                options = true
            }
            "Streak" -> require(n("count") <= n("record"))
            "LearningHistory" -> {
                require(n("total") > 0 && n("correct") <= n("total") && s("lessonId").isNotBlank())
                xp += n("xp")
                if (n("training") == 0L) lessons++
                finished.add(id)
            }
            "Journey" -> {
                anchor = n("anchor").toInt()
                require(anchor >= 1)
                xp += n("comboXp") + n("questXp")
            }
            "Mission" -> {
                Target.valueOf(s("target"))
                require(n("goal") > 0 && n("progress") <= n("goal"))
            }
            "Competence" -> Skill.valueOf(s("skill"))
            "SavedRound" -> {
                val pack = Packs.all.single { it.slot == id.toInt() }
                val catalog = if (pack.id == ORIGINAL) English.catalog() else pack.trainer()
                val session = SavedRound(pack.slot,s("sessionId"),s("payload")).restore(catalog)
                require(session.total in 1..session.queue.size && session.id.isNotBlank() && open.add(session.id))
                require(session.correct == session.answers.indices.count { session.answers[it] && !session.queue[it].correction })
                require(session.prior >= 0 && session.priorCorrect in 0..session.prior && session.fieldStep in 0..4)
                require(session.queue.all { Packs.byLesson(it.word.lessonId) == pack })
            }
            "GrammarSlot" -> {
                val slot = id.toInt()
                val pack = Packs.all.single { it.slot * 2 - slot in 0..1 }
                val exam = GrammarSlot(slot,s("payload")).restore()
                require(exam.questions.isNotEmpty() && exam.answers.size <= exam.questions.size && exam.index >= 0)
                require(exam.finished == (slot % 2 == 0) && exam.questions.all { Packs.byField(it.ruleId) == pack })
                if (!exam.finished) require(open.add(exam.id))
            }
            "CoursePart" -> part(id,s("payload"))
        }
    }

    private fun part(id: String, payload: String) {
        val pack = Packs.all.firstOrNull { it.id != ORIGINAL && id.startsWith(it.prefix) } ?: Packs[ORIGINAL]
        val key = id.removePrefix(pack.prefix)
        fun <T> parse(type: Class<T>): T = requireNotNull(json.fromJson(payload,type))
        when {
            key == "active" || key == "last" -> {
                val run = parse(CourseRun::class.java)
                require(run.cards.isNotEmpty() && run.marks.size <= run.cards.size && run.index >= 0)
                require(run.done == (key == "last") && run.points in 0..100 && run.id.isNotBlank())
                require(run.mode.name.isNotEmpty() && run.draft.length <= 1_000_000)
                run.cards.forEach {
                    require(Packs.byField(it.fieldId) == pack && it.question.prompt.isNotBlank())
                    it.checked()
                }
                run.marks.forEach { require(it.input.length <= 1_000_000) }
                if (!run.done) require(open.add(run.id))
            }
            key.startsWith("report/") -> {
                val result = parse(Report::class.java)
                require(result.mode.test && result.total in 1..10000 && result.scored in 0..result.total &&
                    result.right in 0..result.scored && result.time in 1..253402300799999L)
                exams++
                passed += result.right
                scored += result.scored
            }
            key.startsWith("progress/field/") -> {
                val record = parse(FieldRecord::class.java)
                require(key == "progress/field/" + record.id && record.completed.all { it in 1..4 })
                require(record.right in 0..record.scored && record.scored in 0..record.total)
            }
            key == "a1/adaptive" -> {
                val data = parse(Adaptation::class.java)
                require(data.pace.name.isNotEmpty() && data.topics.values.all {
                    it.recent.length <= 12 && it.skills.all { (skill,value) -> skill.name.isNotBlank() && value.length <= 12 }
                })
            }
            key.startsWith("dialog/") -> {
                val state = parse(DialogCheckpoint::class.java)
                require(open.add(state.id) && key == "dialog/" + state.sceneId)
                state.resume(pack.scenes.single { it.id == state.sceneId })
            }
            key == "trainer/size" -> require(LessonLength.forCount(payload.toInt()) != null)
            key.startsWith("trainer/recent/") -> require(payload.length <= 8192)
            key == "celebration/options" -> parse(CelebrationOptions::class.java)
            key.startsWith("celebration/") -> {
                val result = parse(RoundReport::class.java)
                require(result.round.id.isNotBlank() && result.round.kind.name.isNotEmpty())
                require(result.level.number >= 1 && result.promotions.all { it.from >= 1 })
                require(result.missions.all { it.isNotBlank() } && result.badges.all { it.isNotBlank() })
                if (key == "celebration/ready") require(result.score != null)
            }
            key == "safe/encrypt" -> require(payload in listOf("true","false"))
            key == "safe/interval" -> require(payload in listOf("OFF","DAILY","WEEKLY"))
            else -> throw IncompatibleBackup()
        }
    }

    fun finish(created: Long, app: String, schema: Int, courses: Map<String,Int>): BackupPreview {
        require(active in courses && (schema < 2 || options) && (schema < 5 || anchor > 0))
        require(xp in 0..Int.MAX_VALUE.toLong() && open.none { it in finished })
        val level = JourneyLevel.at(xp.toInt(), if (anchor > 0) anchor else Rewards.level(xp.toInt()))
        return BackupPreview(created,1,app,schema,courses,xp.toInt(),level.number,level.rank.title,
            lessons,exams,passed,scored)
    }

    private companion object {
        val flags = "training audio onboarded focus sounds badgeSound vibrateRight vibrateWrong animate quests bonus comeback protection remind quiet shield favorite learned autoSave enabled ranks combos achievements chimes weekly exchanged".split(' ').toSet()
        val dates = setOf("day","dueDay","lastDay","start")
        val times = setOf("millis","earnedAt","finishedAt","updatedAt")
        val singletons = setOf("UserSettings","Streak","FocusSettings","GrammarPreferences","Journey")
    }
}
