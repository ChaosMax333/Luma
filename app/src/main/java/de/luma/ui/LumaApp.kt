package de.luma.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.luma.domain.Appearance
import de.luma.update.UpdateViewModel

private val tabs = listOf(
    Triple(Page.HOME, "Lernpfad", Icons.Default.Home),
    Triple(Page.DIALOGUES, "Dialoge", Icons.AutoMirrored.Filled.Send),
    Triple(Page.WORDS, "Wörter", Icons.AutoMirrored.Filled.List),
    Triple(Page.STATS, "Statistik", Icons.Default.DateRange),
    Triple(Page.PROFILE, "Profil", Icons.Default.Person)
)

@Composable
internal fun LumaApp(vm: LearningViewModel, updates: UpdateViewModel? = null) {
    val state by vm.state.collectAsStateWithLifecycle()
    val failure by vm.loadFailure.collectAsStateWithLifecycle()
    val phase = failure
    val s = state
    LumaTheme(s?.settings?.appearance ?: Appearance.SYSTEM) {
        Surface(Modifier.fillMaxSize(), color = colors.background) {
            when {
                phase != null -> PageColumn {
                    Spacer(Modifier.height(64.dp))
                    Heading("Laden fehlgeschlagen")
                    Hint("${phase.message} Deine Daten wurden nicht zurückgesetzt.")
                    Action("Erneut versuchen", click = vm::load)
                }
                s == null -> Box(contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                else -> CompositionLocalProvider(LocalUpdates provides updates) {
                    WithLocalCore(s) { Content(s, vm) }
                    if (updates != null && s.page in listOf(Page.HOME, Page.PROFILE, Page.SETTINGS, Page.WELCOME)) {
                        UpdateDialog(updates)
                    }
                }
            }
        }
    }
}

@Composable
private fun Content(s: LearningState, vm: LearningViewModel) {
    val view = LocalView.current
    val fx = remember(view) { Effects(view) }
    val speech = rememberSpeech(s.course.target, s.settings.audio, fx)
    val latestSpeech by rememberUpdatedState(speech)
    val latestOptions by rememberUpdatedState(s.options)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(fx) { onDispose { fx.release() } }
    LaunchedEffect(lifecycle, fx) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            try {
                vm.feedback.collect { fx.play(it, latestOptions, latestSpeech) }
            } finally { fx.stop() }
        }
    }
    var confirm by rememberSaveable(s.page) { mutableStateOf(false) }
    var rest by rememberSaveable(s.page) { mutableStateOf(false) }
    val studying = s.page == Page.COURSE_RUN || s.page == Page.PRACTICE || s.conversation?.complete == false
    LaunchedEffect(lifecycle, studying, confirm, rest) {
        if (studying && !confirm && !rest) lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            vm.clock(true)
            try {
                while (isActive) {
                    delay(1000)
                    if (vm.breakDue()) rest = true
                }
            } finally { vm.clock(false) }
        }
    }
    BackHandler(s.page != Page.COURSE_RUN && s.page != Page.EXAM && s.page != Page.HOME && s.page != Page.WELCOME) {
        if (s.page == Page.PRACTICE || s.conversation?.complete == false) confirm = true else vm.back()
    }
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            if (tabs.any { it.first == s.page }) NavigationBar(containerColor = colors.surface) {
                tabs.forEach { (page, label, icon) ->
                    NavigationBarItem(selected = s.page == page, onClick = { vm.navigate(page) },
                        icon = { Icon(icon, null) }, label = { Text(label, style = type.labelSmall, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(indicatorColor = colors.primaryContainer,
                            selectedIconColor = colors.onPrimaryContainer))
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding(),
            contentAlignment = Alignment.TopCenter) {
            AnimatedContent(targetState = s, contentKey = { it.page },
                transitionSpec = {
                    if (s.isFocus || !s.options.animate) EnterTransition.None togetherWith ExitTransition.None
                    else fadeIn(tween(190)) togetherWith fadeOut(tween(120))
                },
                modifier = Modifier.widthIn(max = 620.dp).fillMaxSize(), label = "Seite") { page ->
                // Keep one composition per screen, even during live data changes.
                when (page.page) {
                    Page.RECAP -> page.report?.let { result ->
                        PageColumn {
                            Title("Deine Auswertung")
                            RoundHighlights(page,result.round.id,result.earned)
                            Action("Zum Lernpfad",click = vm::back)
                        }
                    }
                    Page.A1 -> A1Screen(page,vm,speech)
                    Page.COURSE, Page.FIELD, Page.COURSE_REPORT, Page.DICTIONARY -> CourseScreen(page, vm, speech)
                    Page.COURSE_RUN -> CoursePractice(page, vm, speech, rest) { rest = false }
                    Page.GRAMMAR, Page.TOPIC, Page.NOTES, Page.SETUP, Page.EXAM, Page.REVIEW -> GrammarScreen(page, vm)
                    Page.WELCOME -> Welcome(page, vm)
                    Page.QUEST -> QuestScreen(page, vm)
                    Page.HOME -> Home(page, vm, speech)
                    Page.DIALOGUES -> DialogueList(page, vm)
                    Page.CONVERSATION -> DialogueScreen(page, vm, speech, confirm) { confirm = true }
                    Page.WORDS -> Trainer(page, vm, speech)
                    Page.STATS -> Statistics(page)
                    Page.PROFILE -> Profile(page, vm)
                    Page.STUDIO -> GrammarStudio(page,vm)
                    Page.SAFE -> SafeScreen(vm)
                    Page.SETTINGS -> Settings(page, vm, speech) { cue -> fx.play(Feedback(java.util.UUID.randomUUID().toString(), listOf(cue)), latestOptions, speech, true) }
                    Page.LANGUAGE -> Languages(page, vm)
                    Page.LESSON -> LessonOverview(page, vm, speech)
                    Page.PRACTICE -> Practice(page, vm, speech, confirm || rest) { confirm = true }
                    Page.RESULT -> Result(page, vm, speech)
                }
            }
            QuestCelebration(s,vm)
            CelebrationHost(s,vm,fx,speech)
        }
    }
    if (s.proposed != null) AlertDialog(
        onDismissRequest = vm::cancelReplacement,
        title = { Text("Gespeicherte Runde ersetzen?") },
        text = { Text("Diese Runde belegt deinen Speicherplatz fürs Fortsetzen. Bereits verbuchte XP und Wortstände bleiben erhalten. Offene Abschluss-XP verfallen.") },
        confirmButton = { TextButton(onClick = vm::confirmReplacement, enabled = !s.busy) { Text("Neue Runde starten") } },
        dismissButton = { TextButton(onClick = vm::cancelReplacement) { Text("Abbrechen") } }
    )
    if (rest && s.page != Page.COURSE_RUN) AlertDialog(
        onDismissRequest = { rest = false; vm.postponeBreak() },
        title = { Text("Lust auf eine Pause?") },
        text = { Text("Deine XP sind schon gesichert. Du kannst jederzeit weitermachen.") },
        confirmButton = { TextButton(onClick = { rest = false; vm.pauseRound() }) { Text("Pause machen") } },
        dismissButton = { TextButton(onClick = { rest = false; vm.postponeBreak() }) { Text("Weiterlernen") } }
    )
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text(if (s.page == Page.CONVERSATION) "Dialog pausieren?" else "Eine Pause machen?") },
        text = { Text(when {
            s.page == Page.CONVERSATION -> "Öffne denselben Dialog, um nach der letzten Bewertung weiterzumachen. XP gibt es nach dem letzten Satz."
            s.session?.deep == true -> "Deine XP sind bereits gesichert. Beim Pausieren kannst du hier weitermachen."
            else -> "Pausieren sichert deine Aufgabe und offene XP. Beim Beenden bleiben Wortstände erhalten, offene XP verfallen."
        }) },
        confirmButton = {
            if (s.page == Page.PRACTICE) TextButton(onClick = { confirm = false; vm.pauseRound() }, enabled = !s.busy) {
                Text("Speichern und pausieren")
            }
            TextButton(onClick = { confirm = false; if (s.page == Page.PRACTICE) vm.endRound() else vm.back() }, enabled = !s.busy) {
                Text(if (s.page == Page.CONVERSATION) "Pausieren" else "Beenden")
            }
        },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Weiterlernen") } }
    )
    s.error?.let { message ->
        AlertDialog(onDismissRequest = vm::dismissError, title = { Text("Übung unterbrochen") },
            text = { Text(message) }, confirmButton = {
                TextButton(onClick = vm::dismissError) { Text("Verstanden") }
            })
    }
}
