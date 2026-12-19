package de.luma.ui

import android.app.Application
import android.os.Build
import android.os.SystemClock
import kotlin.random.Random
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.luma.BuildConfig
import de.luma.safe.safeSettings
import de.luma.data.*
import de.luma.domain.*
import de.luma.course.*
import de.luma.quest.*
import de.luma.grammar.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.time.Instant

enum class Page { STUDIO, SAFE, RECAP, A1, WELCOME, HOME, DIALOGUES, CONVERSATION, WORDS, STATS, PROFILE, SETTINGS, LANGUAGE, LESSON, PRACTICE, RESULT, GRAMMAR, TOPIC, NOTES, SETUP, EXAM, REVIEW, COURSE, FIELD, COURSE_RUN, COURSE_REPORT, DICTIONARY, QUEST }

enum class LoadPhase(val message: String) {
    DATABASE("Die lokale Datenbank konnte nicht eingerichtet werden."),
    CATALOG("Die Kursdaten konnten nicht gespeichert oder gelesen werden."),
    ENGINE("Die Lerninhalte konnten nicht für die Übungen vorbereitet werden."),
    PROGRESS("Der gespeicherte Lernstand konnte nicht gelesen werden."),
    CALENDAR("Der Lerntag konnte nicht berechnet werden.")
}

data class LearningState(
    val catalog: Catalog,
    val data: Snapshot,
    val today: Long,
    val page: Page,
    val incompleteUnits: Set<String> = emptySet(),
    val selected: String? = null,
    val session: Session? = null,
    val difficulty: Difficulty = Difficulty.NORMAL,
    val conversation: Conversation? = null,
    val proposed: Session? = null,
    val bonusOffered: Boolean = false,
    val celebrations: CelebrationOptions = CelebrationOptions(),
    val report: RoundReport? = null,
    val presenting: String? = null,
    val busy: Boolean = false,
    val quest: QuestState = QuestState(),
    val ger: CourseState? = null,
    val a1: A1Topic? = null,
    val bank: List<A1Word> = emptyList(),
    val understood: Boolean = false,
    val field: Field? = null,
    val grammar: GrammarState = GrammarState(),
    val issue: Pair<String, GrammarError>? = null,
    val uncertain: Boolean = false,
    val error: String? = null
) {
    val resultId get() = when (page) {
        Page.RESULT -> session?.id
        Page.COURSE_REPORT -> ger?.last?.id
        Page.REVIEW -> grammar.last?.id
        Page.CONVERSATION -> conversation?.takeIf { it.complete }?.id
        Page.RECAP -> report?.round?.id
        else -> null
    }
    val options get() = data.options
    val isFocus get() = options.focus || session?.deep == true
    val protected get() = Motivation.canProtect(data.streak, today, options.protection,
        data.days.filter { it.protectedDay }.maxOfOrNull { it.day })
    val activeStreak get() = if (protected) data.streak.count else data.streak.active(today)
    val settings get() = data.settings
    val course get() = catalog.courses.first { it.id == settings.courseId }
    val language get() = catalog.languages.first { it.code == course.target }.name
    val units get() = catalog.units.filter { it.courseId == course.id }
    val lessons get() = catalog.lessons.filter { catalog.courseFor(it) == course.id }
    val words get() = lessons.map { it.id }.toSet().let { ids -> catalog.words.filter { it.lessonId in ids } }
    val pack get() = Packs[course.id]
    val topics get() = pack.topics
    val byRule get() = topics.associateBy { it.id }
    val scenes get() = pack.scenes.filter { scene -> units.any { it.id == scene.unitId } }
        .sortedByDescending { scene -> favorite(scene) }
    fun favorite(scene: Dialogue) = Interest.selected(options.interests).any { it.fits(scene.unitId, scene.id) }
    val finishedScenes get() = data.history.filter { it.training }.map { it.lessonId }.toSet()
    val completed get() = data.history.filterNot { it.training }.map { it.lessonId }.toSet()
    val current get() = lessons.firstOrNull { it.id !in completed } ?: lessons.lastOrNull()
    val xp get() = data.history.sumOf { it.xp }
    val journey get() = quest.journey
    val game get() = journey.options
    val totalXp get() = xp + journey.bonus
    val level get() = JourneyLevel.at(totalXp,journey.anchor)
    val daily get() = data.history.filter { it.day == today }.sumOf { it.xp }
    val due get() = words.filter { (data.progress[it.id]?.dueDay ?: Long.MAX_VALUE) <= today }
    val mistakes get() = words.filter { (data.progress[it.id]?.errors ?: 0) > 0 }
}

class LearningViewModel @JvmOverloads constructor(app: Application, provided: LumaDatabase? = null) : AndroidViewModel(app) {
    private val production = provided == null
    private val database = lazy { provided ?: LumaDatabase.open(app) }
    val safe by lazy {
        SafeActions(app,database.value,viewModelScope) {
            observer?.cancelAndJoin()
            draftJob?.cancelAndJoin()
            studioText = ""
            studioOrigin = ""
            studioTarget = null
            mutable.value = null
            load()
        }
    }
    private val awards by lazy { CelebrationStore(database.value) }
    private val questStore by lazy { QuestStore(database.value) }
    private val courseRepo get() = CourseRepository(database.value,courseId = checkNotNull(state.value).course.id)
    private val grammarRepo get() = GrammarProgressRepository(database.value,courseId = checkNotNull(state.value).course.id)
    private val repository by lazy { Repository(database.value) }
    private val dialogueEngine: DialogueEngine = RuleBasedDialogueEngine
    private val mutable = MutableStateFlow<LearningState?>(null)
    val state = mutable.asStateFlow()
    private val failure = MutableStateFlow<LoadPhase?>(null)
    val loadFailure = failure.asStateFlow()
    private var observer: Job? = null
    private var previous = Page.HOME

    init {
        load()
        viewModelScope.launch {
            while (isActive) {
                delay(15_000)
                refreshDay()
            }
        }
    }

    fun load() {
        observer?.cancel()
        failure.value = null
        observer = viewModelScope.launch {
            var phase = LoadPhase.DATABASE
            try {
                Log.i("Luma", "Starting v${BuildConfig.VERSION_NAME} API=${Build.VERSION.SDK_INT}")
                val repo = withContext(Dispatchers.IO) { repository }
                phase = LoadPhase.CATALOG
                val raw = repo.initialize()
                if (production) viewModelScope.launch(Dispatchers.IO) {
                    runCatching {
                        de.luma.safe.SafeJob.schedule(getApplication(),database.value.safeSettings().interval)
                    }.onFailure { Log.w("Luma","Backup schedule unavailable") }
                }
                val catalog = withContext(Dispatchers.Default) { raw.playable() }
                val unavailable = raw.lessons - catalog.lessons.toSet()
                val incomplete = unavailable.map { it.unitId }.toSet()
                unavailable.forEach { lesson ->
                    val invalid = raw.templates.filter { it.lessonId == lesson.id && !it.validSlots() }.map { it.id }
                    Log.w("Luma", "Skipped lesson=${lesson.id} invalidTemplates=$invalid words=${raw.wordsFor(lesson.id).size}")
                }
                Log.i("Luma", "Catalog committed: lessons=${catalog.lessons.size}, " +
                    "words=${catalog.words.size}, templates=${catalog.templates.size}")
                phase = LoadPhase.ENGINE
                withContext(Dispatchers.Default) { ExerciseEngine(catalog) }
                Log.d("Luma", "Exercise engine ready")
                phase = LoadPhase.PROGRESS
                var active = catalog
                var first = true
                repo.observe().combine(questStore.observe()) { data, quest -> data to quest }.collect { (data,quest) ->
                    phase = LoadPhase.CALENDAR
                    val day = learningDay(Instant.now(), data.settings.zone)
                    val initial = if (data.settings.onboarded) Page.HOME else Page.WELCOME
                    val id = data.settings.courseId
                    if (state.value?.course?.id != id || first) {
                        active = withContext(Dispatchers.IO) {
                            if (id == ORIGINAL) catalog else Packs[id].trainer().playable().also { ExerciseEngine(it) }
                        }
                        val grammar = GrammarProgressRepository(database.value,courseId = id).read()
                        val goals = questStore.prepare()
                        val preferences = awards.options()
                        val recovered = if (first) awards.ready() else null
                        mutable.update { old ->
                            LearningState(active,data,day,if (recovered != null) Page.RECAP
                                else if (old?.page == Page.LANGUAGE) previous else initial,
                                if (id == ORIGINAL) incomplete else emptySet(),grammar = grammar,quest = goals,busy = old?.busy == true,
                                celebrations = preferences, report = recovered)
                        }
                    } else {
                        mutable.update { it?.copy(catalog = active,data = data,today = day,quest = quest) }
                    }
                    if (first) {
                        Log.i("Luma", "First learning state ready")
                        first = false
                    }
                    phase = LoadPhase.PROGRESS
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("Luma", "Load failed phase=$phase type=${e.javaClass.name}", e)
                failure.value = phase
            }
        }
    }

    fun refreshDay() {
        val s = state.value ?: return
        val day = learningDay(Instant.now(),s.settings.zone)
        if (day != s.today || day != s.journey.day) {
            viewModelScope.launch {
                try {
                    val updated = questStore.prepare()
                    change { copy(today = day,quest = updated) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("Luma","Quest calendar refresh failed",e)
                }
            }
        }
    }

    fun configureCelebrations(edit: (CelebrationOptions) -> CelebrationOptions) = save {
        val updated = awards.configure(edit)
        change { copy(celebrations = updated) }
    }

    // Only the foreground result page may consume the durable report.
    suspend fun presentResult(id: String) {
        if (state.value?.resultId != id) return
        val summary = awards.take(id) ?: return
        change {
            if (resultId == id) copy(report = summary,presenting = id) else this
        }
    }

    fun dismissShow(id: String) = change {
        if (presenting == id) copy(presenting = null) else this
    }

    private suspend fun completion(id: String, cues: List<Cue>) {
        val summary = awards.ready()?.takeIf { it.round.id == id }
        change { copy(report = summary,presenting = null) }
        if (summary?.advanced != true) emit(id,cues)
    }

    fun configureQuest(edit: (QuestOptions) -> QuestOptions) = save { questStore.configure(edit) }
    fun exchangeQuest(id: String) = save { questStore.exchange(id) }
    private val notices = MutableSharedFlow<RewardNotice>(extraBufferCapacity = 8)
    val celebrations = notices.asSharedFlow()
    private fun announce(notice: RewardNotice?) {
        if (notice == null || state.value?.resultId != null) return
        notices.tryEmit(notice)
        if (notice.cue != null && state.value?.isFocus != true)
            emit("quest/" + notice.id,listOf(notice.cue))
    }

    private fun change(transform: LearningState.() -> LearningState) {
        mutable.update { it?.transform() }
    }

    private fun save(message: String = "Speichern fehlgeschlagen. Prüfe den freien Speicher und versuche es erneut.", action: suspend () -> Unit) {
        if (state.value?.busy != false) return
        change { copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("Luma", "Schreibfehler", e)
                change { copy(error = message) }
            } finally {
                change { copy(busy = false) }
            }
        }
    }

    fun dismissError() = change { copy(error = null) }

    fun navigate(page: Page, lesson: String? = null) {
        val old = state.value ?: return
        if (old.busy) return
        if (old.page == Page.SAFE) {
            if (safe.state.value.busy) return
            safe.dismiss()
        }
        if (page == Page.SAFE) safe.open()
        if (page == Page.LANGUAGE) previous = old.page
        change { copy(page = page, presenting = null, selected = lesson, session = null, conversation = null, issue = null, uncertain = false) }
    }

    fun back() {
        val old = state.value ?: return
        when (old.page) {
            Page.A1 -> if (old.a1 != null) change { copy(a1 = null,bank = emptyList()) } else navigate(Page.HOME)
            Page.COURSE_REPORT -> if (old.ger?.last?.mode == RunMode.FIELD_TEST)
                openField(old.ger.last.cards.first().fieldId) else navigate(Page.COURSE)
            Page.FIELD, Page.DICTIONARY -> navigate(Page.COURSE)
            Page.TOPIC, Page.NOTES, Page.SETUP, Page.REVIEW -> navigate(Page.GRAMMAR)
            Page.EXAM -> return // The exercise screen saves its draft on back.
            Page.LANGUAGE -> navigate(previous)
            Page.STUDIO -> navigate(Page.HOME)
            Page.SAFE -> navigate(if (old.settings.onboarded) Page.SETTINGS else Page.WELCOME)
            Page.SETTINGS -> navigate(Page.PROFILE)
            Page.PRACTICE -> if (old.session?.lessonId?.contains("-a1-") == true)
                openA1(old.session.lessonId.substringAfter("-a1-"))
            else if (old.session?.training == true) navigate(Page.WORDS)
                else navigate(Page.LESSON, old.selected)
            Page.CONVERSATION -> navigate(Page.DIALOGUES)
            Page.RESULT -> if (old.session != null && old.session.fieldStep != 0) {
                val id = old.session.lessonId.substringAfter("-a1-")
                openField(old.pack.content.fields.single { it.path?.topic == id }.id)
            } else if (old.session?.lessonId?.contains("-a1-") == true)
                openA1(old.session.lessonId.substringAfter("-a1-"))
            else navigate(if (old.session?.mode == Mode.TRAINING) Page.WORDS else Page.HOME)
            else -> navigate(Page.HOME)
        }
    }

    fun configure(transform: (UserSettings) -> UserSettings) = save { repository.settings(transform) }

    fun welcome(goal: Int) = save {
        repository.settings { it.copy(goal = goal, onboarded = true) }
        change { copy(page = Page.HOME) }
    }

    fun selectCourse(id: String) = save {
        if (id != ORIGINAL) withContext(Dispatchers.IO) { ExerciseEngine(Packs[id].trainer()) }
        repository.settings { it.copy(courseId = id) }
        state.filterNotNull().first { it.course.id == id }
        change { copy(page = previous) }
    }

    fun preferences(change: (FocusSettings) -> FocusSettings) = save {
        val wasActive = state.value?.options?.remind == true
        val updated = repository.options(change)
        if (wasActive || updated.remind) {
            de.luma.reminder.Reminders.schedule(getApplication(), updated)
        }
    }

    fun lessonSize(count: Int) = save { repository.lessonSize(count) }

    fun difficulty(pace: Pace) = save { repository.difficulty(pace) }

    fun openA1(id: String? = null) = save {
        val language = state.value?.course?.target ?: return@save
        val topic = withContext(Dispatchers.IO) { A1Courses.topics(language).firstOrNull { it.id == id } }
        val rows = withContext(Dispatchers.IO) { topic?.let(A1Courses::load).orEmpty() }
        change { copy(page = Page.A1,a1 = topic,bank = rows,session = null,selected = null) }
    }

    private suspend fun a1Questions(s: LearningState,id: String,mode: Mode,seed: Int,audio: Boolean,
                                    review: Boolean = false, previous: Session? = null, speaking: Boolean = false,
                                    fieldStep: Int = 0) = withContext(Dispatchers.IO) {
        val topic = A1Courses.topics(s.course.target).first { it.id == id }
        if (fieldStep != 0) {
            val plan = requireNotNull(s.pack.content.fields.single { it.path?.topic == id }.path)
            return@withContext plan.practice(fieldStep,mode.count(s.options.focus,s.data.lessonSize),
                Random(seed),s.data.progress,s.today,s.data.adaptive,s.grammar.progress[topic.rule],
                audio && s.settings.audio,TaskHistory(recent = s.data.recentTasks))
        }
        val rows = if (s.a1 == topic) s.bank else A1Courses.load(topic)
        val level = s.data.adaptive.level(id,topic.stats(s.data.progress),s.grammar.progress[topic.rule])
        A1Generator(topic,rows,Random(seed)).generate(level,s.data.progress,
            s.data.adaptive.topics[id] ?: Evidence(),s.today,audio && s.settings.audio,mode.count(s.options.focus,s.data.lessonSize),review,
            previous?.history(s.data.recentTasks) ?: TaskHistory(recent = s.data.recentTasks), speaking = speaking)
    }

    fun startA1(id: String, audio: Boolean, mode: Mode = Mode.LESSON, review: Boolean = false,
                replace: Boolean = false, speaking: Boolean = false, fieldStep: Int = 0) {
        val s = state.value ?: return
        if (A1Courses.topics(s.course.target).none { it.id == id }) return
        save {
            val seed = Random.nextInt()
            val queue = a1Questions(s,id,mode,seed,audio,review,speaking = speaking,fieldStep = fieldStep)
            if (queue.isEmpty()) {
                change { copy(error = "Für diese Auswahl gibt es noch keine passenden Aufgaben.") }
                return@save
            }
            val round = Session(queue.first().word.lessonId,mode != Mode.LESSON,queue,seed = seed,mode = mode,
                reviewOnly = review,audioEnabled = audio && s.settings.audio,speaking = speaking,fieldStep = fieldStep)
            if (!replace && s.data.saved != null) change { copy(proposed = round) }
            else launchRound(round)
        }
    }

    fun startEverydayTest(audio: Boolean) {
        val s = state.value ?: return
        val course = s.ger ?: return
        if (course.active != null) return
        save {
            val topics = A1Courses.topics(s.course.target).shuffled().sortedByDescending {
                val stats = s.data.adaptive.topics[it.id] ?: Evidence()
                stats.need(Skill.READ) + stats.need(Skill.LISTEN)
            }.take(12)
            val cards = topics.mapIndexed { i,t ->
                val card = t.testCard(audio && i % 2 == 1)
                card.copy(question = card.question.copy(choices = card.question.choices!!.shuffled()))
            }
            val run = CourseRun(RunMode.A1_REVIEW,cards,course.guide.plans.points)
            courseRepo.start(run)
            resetClock()
            change { copy(ger = course.copy(active = run),page = Page.COURSE_RUN) }
        }
    }

    fun openCourse() = save("Das Kurspaket konnte nicht geladen werden. Die bisherigen Lektionen bleiben verfügbar.") {
        val course = withContext(Dispatchers.IO) { courseRepo.open() }
        change { copy(ger = course, page = Page.COURSE, field = null) }
    }

    fun openField(id: String) = save {
        val (course,field) = withContext(Dispatchers.IO) {
            courseRepo.open() to courseRepo.fields(listOf(id)).single()
        }
        change { copy(ger = course,field = field,page = Page.FIELD,session = null) }
    }

    suspend fun dictionary(prefix: String) = withContext(Dispatchers.IO) { courseRepo.search(prefix) }

    fun startCourse(mode: RunMode, audio: Boolean, skill: Skill? = null, fieldId: String? = null, chapter: String? = null) {
        val s = state.value ?: return
        val course = s.ger ?: return
        if (course.active != null) return
        save {
            val run = withContext(Dispatchers.IO) {
                val ids = course.guide.fields.filter { it.level == "A1" && (chapter == null || it.chapter == chapter) && (fieldId == null || it.id == fieldId) }
                val fields = courseRepo.fields(ids.map { it.id })
                val words = s.words.mapNotNull { word ->
                    s.data.progress[word.id]?.let { word.target.lowercase() to it }
                }.toMap()
                CourseEngine(course,s.today,s.grammar.progress,s.options.interests,Random.nextInt(),words)
                    .build(mode,fields,skill,audio)
            }
            courseRepo.start(run)
            resetClock()
            change { copy(ger = course.copy(active = run), page = Page.COURSE_RUN) }
        }
    }

    fun resumeCourse() {
        resetClock()
        navigate(Page.COURSE_RUN)
    }

    fun discardCourse() = save {
        courseRepo.discard()
        change { copy(ger = ger?.copy(active = null)) }
    }

    private var draftJob: Job? = null
    fun courseDraft(expected: CourseRun, text: String) {
        draftJob?.cancel()
        draftJob = viewModelScope.launch {
            delay(450)
            try {
                courseRepo.draft(expected,text)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("Luma","Course draft failed",e)
                change { copy(error = "Der Entwurf konnte nicht gesichert werden.") }
            }
        }
    }

    fun pauseCourse(text: String) {
        draftJob?.cancel()
        val course = state.value?.ger ?: return
        val run = course.active ?: return
        save {
            if (!run.showing) courseRepo.draft(run,text)
            change { copy(page = Page.COURSE,ger = course.copy(active = run.copy(draft = text))) }
        }
    }

    fun submitCourse(expected: CourseRun, input: String, checks: List<Boolean> = emptyList(), skip: Boolean = false) {
        val s = state.value ?: return
        val course = s.ger ?: return
        if (s.page != Page.COURSE_RUN || course.active != expected || s.busy) return
        draftJob?.cancel()
        save {
            val next = if (expected.showing) expected.copy(showing = false)
                else expected.answer(input,checks,skip)
            val credit = courseRepo.advance(expected,next) ?: return@save
            if (next.showing && !next.current.question.skill.personal) {
                emit("${next.id}-${next.index}",listOf(if (next.marks.last().ok == true) Cue.RIGHT else Cue.WRONG))
            }
            if (next.done) {
                val updated = withContext(Dispatchers.IO) { courseRepo.state(course.guide) }
                completion(next.id,if (next.mode.test) emptyList() else listOf(Cue.COMPLETE) + credit.cues)
                change { copy(ger = updated,page = Page.COURSE_REPORT) }
            } else change { copy(ger = course.copy(active = next)) }
            announce(credit.notice)
        }
    }

    private suspend fun refreshGrammar(page: Page? = null) {
        val updated = grammarRepo.read()
        change { copy(grammar = updated, page = page ?: this.page, uncertain = false) }
    }

    // Volatile only. A backup cannot silently configure a recipient for future text.
    var studioOrigin = ""
    var studioText = ""
    var studioTarget: String? = null

    fun studioRecords(code: String) = database.value.invalidationTracker
        .createFlow("GrammarNote","GrammarProgress")
        .map { GrammarProgressRepository(database.value,courseId = "de-$code").read() }

    fun studioReview(rule: String, right: Boolean, event: String, remember: Boolean = false) = save {
        val pack = Packs.byField(rule)
        GrammarProgressRepository(database.value,courseId = pack.id).studioReview(rule,right,event,remember)
        if (pack.id == state.value?.course?.id) refreshGrammar()
    }

    fun saveNote(note: GrammarNote) = save {
        grammarRepo.note(note)
        refreshGrammar()
    }

    fun autoNotes(enable: Boolean) = save {
        grammarRepo.automatic(enable)
        refreshGrammar()
    }

    fun startGrammar(count: Int, training: Boolean, topic: String?, errors: Boolean = false) {
        val s = state.value ?: return
        if (s.grammar.active != null) return
        save {
            val exam = GrammarExamEngine.create(count, training, topic, errors, s.grammar.progress, s.today, courseId = s.course.id)
            grammarRepo.start(exam)
            refreshGrammar(Page.EXAM)
        }
    }

    fun discardGrammar() = save {
        grammarRepo.discard()
        refreshGrammar(Page.GRAMMAR)
    }

    fun pauseGrammar(draft: String) = save {
        val exam = checkNotNull(state.value?.grammar?.active)
        grammarRepo.advance(exam, exam.copy(draft = draft))
        refreshGrammar(Page.GRAMMAR)
    }

    private suspend fun step(old: GrammarExam, next: GrammarExam) {
        val credit = grammarRepo.advance(old, next)
        if (next.finished) completion(old.id,credit.cues)
        refreshGrammar(if (next.finished) Page.REVIEW else Page.EXAM)
        announce(credit.notice)
    }

    fun gradeGrammar(expected: GrammarExam, input: String, skip: Boolean = false) {
        val s = state.value ?: return
        if (s.page != Page.EXAM || s.grammar.active != expected || expected.showing || input.isBlank()) return
        save {
            val result = withContext(Dispatchers.Default) { expected.current.grade(input) }
            if (result.correct == null && !skip) {
                change { copy(uncertain = true) }
                return@save
            }
            if (expected.training && result.correct != null)
                emit("${expected.id}-${expected.index}", listOf(if (result.correct) Cue.RIGHT else Cue.WRONG))
            step(expected, GrammarExamEngine.answer(expected, input, result))
        }
    }

    fun continueGrammar(expected: GrammarExam) {
        if (state.value?.grammar?.active == expected && expected.showing)
            save { step(expected, expected.copy(showing = false)) }
    }

    fun microAnswer(id: String, right: Boolean, event: String) = save {
        emit(event, listOf(if (right) Cue.RIGHT else Cue.WRONG))
        val s = checkNotNull(state.value)
        val parent = when (s.page) {
            Page.PRACTICE -> s.session?.let { RoundRef(it.id,RoundKind.TRAINER) }
            Page.EXAM -> s.grammar.active?.let { RoundRef(it.id,RoundKind.GRAMMAR) }
            Page.CONVERSATION -> s.conversation?.takeUnless { it.complete }?.let { RoundRef(it.id,RoundKind.DIALOGUE) }
            else -> null
        }
        announce(grammarRepo.practice(id,right,event,parent))
        refreshGrammar()
        if (parent == null) {
            val result = awards.ready()?.takeIf { it.round.id == event }
            if (result?.advanced == true) change { copy(report = result,page = Page.RECAP) }
            else awards.take(event)
        }
    }

    private var attemptNumber = 0L
    private val effects = MutableSharedFlow<Feedback>(extraBufferCapacity = 8)
    val feedback = effects.asSharedFlow()
    private fun emit(id: String, cues: List<Cue>) {
        val allowed = if (state.value?.celebrations?.sounds == false)
            cues.filter { it == Cue.RIGHT || it == Cue.WRONG } else cues
        if (allowed.isNotEmpty()) effects.tryEmit(Feedback(id,allowed))
    }

    // Only the resumed, visible exercise owns the clock. A pause is never a deadline.
    private var runningSince: Long? = null
    private var accumulated = 0L
    private var breakBase = 0L
    private fun elapsed() = accumulated + (runningSince?.let { SystemClock.elapsedRealtime() - it } ?: 0L)
    fun clock(running: Boolean) {
        if (running && runningSince == null) runningSince = SystemClock.elapsedRealtime()
        if (!running && runningSince != null) {
            accumulated = elapsed()
            runningSince = null
        }
    }

    private fun resetClock(base: Long = 0) {
        accumulated = 0
        breakBase = base
        if (runningSince != null) runningSince = SystemClock.elapsedRealtime()
    }

    fun breakDue(): Boolean {
        val s = state.value ?: return false
        val minutes = s.options.breakMinutes
        if (s.page == Page.COURSE_RUN) return minutes > 0 && !s.busy && elapsed() - breakBase >= minutes * 60000L
        val round = s.session ?: return false
        return round.deep && minutes > 0 && !s.busy && round.activeMillis + elapsed() - breakBase >= minutes * 60000L
    }

    fun postponeBreak() {
        breakBase = (state.value?.session?.activeMillis ?: 0L) + elapsed()
    }

    fun start(pool: List<Vocabulary>, training: Boolean, audioReady: Boolean, speaking: Boolean = false) =
        prepare(pool, if (training) Mode.TRAINING else Mode.LESSON, audioReady, speaking)

    fun flexible(mode: Mode, audioReady: Boolean) {
        val s = state.value ?: return
        val known = s.words.filter { it.id in s.data.progress }
        prepare(if (mode == Mode.RETURN && known.isNotEmpty()) known else s.words, mode, audioReady, false)
    }

    private fun questions(s: LearningState, pool: List<Vocabulary>, mode: Mode, seed: Int,
                          audioReady: Boolean, speaking: Boolean, previous: Session? = null): List<Exercise> {
        val short = s.options.focus
        return ExerciseEngine(s.catalog, Random(seed), s.options.interests).generate(
            pool, s.data.progress, s.today, audioReady && s.settings.audio, speaking,mode.count(short,s.data.lessonSize),
            history = previous?.history(s.data.recentTasks) ?: TaskHistory(recent = s.data.recentTasks),
            level = s.data.adaptive.pace.ordinal, expand = mode == Mode.LESSON)
    }

    private fun prepare(pool: List<Vocabulary>, mode: Mode, audioReady: Boolean, speaking: Boolean, replace: Boolean = false) {
        val s = state.value ?: return
        if (s.busy) return
        if (pool.isEmpty() || !s.words.containsAll(pool)) {
            change { copy(error = "Für diese Übung fehlen noch Lerninhalte. Wähle eine andere Lektion.") }
            return
        }
        val seed = Random.nextInt()
        val key = when (mode) {
            Mode.LESSON -> pool.first().lessonId
            Mode.TRAINING -> "practice-${s.course.id}"
            else -> s.pack.history(mode.name)
        }
        save {
            val queue = withContext(Dispatchers.Default) { questions(s, pool, mode, seed, audioReady, speaking) }
            if (queue.isEmpty()) {
                change { copy(error = "Für diese Auswahl gibt es noch keine passenden Aufgaben.") }
                return@save
            }
            val round = Session(key, mode != Mode.LESSON, queue, seed = seed, poolIds = pool.map { it.id },
                audioEnabled = audioReady && s.settings.audio,
                mode = mode, speaking = speaking)
            if (!replace && s.data.saved != null) change { copy(proposed = round) }
            else launchRound(round)
        }
    }

    private suspend fun launchRound(round: Session) {
        repository.checkpoint(round)
        resetClock(round.activeMillis)
        change { copy(page = Page.PRACTICE, issue = null, uncertain = false, session = round, proposed = null, bonusOffered = false, understood = false,
            selected = if (round.training) null else round.lessonId) }
    }

    fun confirmReplacement() {
        val round = state.value?.proposed ?: return
        save { launchRound(round) }
    }
    fun cancelReplacement() = change { copy(proposed = null) }

    fun resumeRound(restart: Boolean, audio: Boolean) {
        val s = state.value ?: return
        val saved = s.data.saved ?: return
        val round = runCatching { saved.restore(s.catalog) }.getOrNull()
        if (round == null) {
            change { copy(error = "Diese Aufgabe ist nicht mehr verfügbar. Du kannst eine neue Runde beginnen.") }
        } else if (restart && round.lessonId.contains("-a1-")) {
            startA1(round.lessonId.substringAfter("-a1-"),audio,mode = round.mode,review = round.reviewOnly,replace = true,speaking = round.speaking,fieldStep = round.fieldStep)
        } else if (restart) {
            val words = s.words.associateBy { it.id }
            val pool = if (round.mode == Mode.LESSON) s.catalog.wordsFor(round.lessonId) else round.poolIds.map(words::getValue)
            prepare(pool, round.mode, audio, round.speaking, replace = true)
        } else save { launchRound(round) }
    }

    fun endSaved() {
        val saved = state.value?.data?.saved ?: return
        save { repository.discard(saved.sessionId) }
    }

    fun pauseRound() {
        val s = state.value?.session ?: return
        save {
            repository.checkpoint(s.copy(activeMillis = s.activeMillis + elapsed()))
            change { copy(page = Page.HOME, session = null, selected = null) }
        }
    }

    fun endRound() {
        val round = state.value?.session ?: return
        save {
            if (round.deep && round.answered > 0) {
                finishDeep(round)
            } else {
                repository.discard(round.id)
                change { copy(page = Page.HOME,session = null,selected = null) }
            }
        }
    }

    private suspend fun finishDeep(round: Session) {
        awards.finishDeep(round.id,Score(round.priorCorrect + round.correct,round.answered))
        completion(round.id,listOf(Cue.COMPLETE))
        change { copy(page = Page.RESULT) }
    }

    fun level(level: Difficulty) = change { copy(difficulty = level) }

    fun startDialogue(scene: Dialogue) {
        if (state.value?.busy != false) return
        resetClock()
        change {
            if (scene !in scenes) this
            else copy(page = Page.CONVERSATION, issue = null, uncertain = false, conversation = data.dialogs[scene.id]?.resume(scene) ?: Conversation(scene, difficulty = difficulty))
        }
    }

    fun respond(text: String, spoken: Boolean = false) {
        val old = state.value ?: return
        val current = old.conversation ?: return
        if (old.busy || current.complete || text.isBlank()) return
        save {
            val next = withContext(Dispatchers.Default) { current.respond(text, dialogueEngine, spoken) }
            val accepted = next.exchanges.size > current.exchanges.size
            if (!next.unrated)
                emit("dialogue-${current.id}-${++attemptNumber}", listOf(if (accepted) Cue.RIGHT else Cue.WRONG))
            if (!next.unrated) {
                val reward = repository.dialogueAnswer(next,accepted,elapsed(),next.issue?.ruleId?.takeUnless { spoken })
                if (next.complete) completion(next.id, listOf(Cue.COMPLETE) + reward.cues)
                else announce(reward.notice)
            }
            if (!spoken && !next.unrated && next.issue?.ruleId != null) refreshGrammar()
            change { copy(conversation = next, issue = next.issue?.let { text.trim() to it }, uncertain = next.unrated) }
        }
    }

    private fun editRound(edit: (Session) -> Session) {
        val round = state.value?.session ?: return
        if (round.verdict != null) return
        save {
            val next = edit(round)
            repository.checkpoint(next)
            change { copy(session = next, issue = null, uncertain = false,understood = false) }
        }
    }

    fun hint() = editRound { round ->
        val queue = round.queue.toMutableList()
        val q = round.question
        queue[round.index] = q.copy(info = q.info?.copy(helped = true))
        round.copy(queue = queue)
    }

    fun skipAudio() = editRound { it.withoutAudio() }
    fun switchToWriting() = editRound { round ->
        round.copy(queue = round.queue.map { it.written() }, speaking = false)
    }

    fun submit(input: String, matches: Map<String, String>) {
        val active = state.value?.session ?: return
        if (active.verdict != null) return
        save {
            val question = active.question
            val check = withContext(Dispatchers.Default) { question.assessment(input) }
            if (check != null && check.correct == null) {
                change { copy(uncertain = true, issue = check.issue?.let { input.trim() to it }) }
                return@save
            }
            val results = if (check != null) mapOf(question.word.id to (check.correct == true))
                else question.evaluate(input, matches)
            val delta = elapsed()
            val round = active.copy(activeMillis = active.activeMillis + delta)
            val effective = if (check?.understood == true && question.info != null)
                round.copy(queue = round.queue.toMutableList().apply {
                    set(round.index,question.copy(info = question.info.copy(helped = true)))
                }) else round
            val checked = effective.graded(results)
            val eventId = round.taskId
            emit(eventId, listOf(if (checked.verdict == true) Cue.RIGHT else Cue.WRONG))
            val credit = repository.answer(effective, results, delta, check?.issue?.ruleId)
            resetClock(breakBase)
            if (question.info?.rule != null || check?.issue?.ruleId != null) refreshGrammar()
            change { copy(session = checked, uncertain = false,understood = check?.understood == true,
                issue = check?.issue?.let { input.trim() to it }) }
            emit("$eventId-reward", credit.cues)
            announce(credit.notice)
        }
    }

    fun next() {
        val s = state.value ?: return
        val round = s.session ?: return
        if (round.verdict == null || s.busy) return
        save {
            if (round.last && !round.deep) {
                val reward = repository.finish(round)
                completion(round.id,listOf(Cue.COMPLETE) + reward.cues)
                val offer = !round.lessonId.contains("-a1-") && s.options.bonus && round.mode != Mode.BONUS && Random(round.seed).nextInt(3) == 0
                change { copy(page = Page.RESULT, session = round.copy(bonusXp = reward.bonus), bonusOffered = offer) }
                announce(reward.notice)
            } else {
                val next = if (!round.last) round.next() else {
                    val seed = round.seed + round.answered
                    val queue = if (round.lessonId.contains("-a1-")) {
                        a1Questions(s,round.lessonId.substringAfter("-a1-"),Mode.DEEP,seed,
                            round.audioEnabled,round.reviewOnly,round)
                    } else withContext(Dispatchers.Default) {
                        questions(s,s.words,Mode.DEEP,seed,round.audioEnabled,false,round)
                    }
                    if (queue.isEmpty()) {
                        finishDeep(round)
                        return@save
                    }
                    round.more(queue).copy(poolIds = queue.map { it.word.id }.distinct())
                }
                repository.checkpoint(next)
                change { copy(session = next, issue = null, uncertain = false,understood = false) }
            }
        }
    }

    override fun onCleared() {
        if (database.isInitialized()) database.value.close()
    }
}
