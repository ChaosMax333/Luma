package de.luma.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import de.luma.domain.*

@Composable
fun GoalPicker(goal: Int, choose: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(15, 30, 60).forEach {
            Choice("$it XP", goal == it, Modifier.weight(1f)) { choose(it) }
        }
    }
}

@Composable
fun Welcome(s: LearningState, vm: LearningViewModel) {
    var goal by rememberSaveable { mutableIntStateOf(s.settings.goal) }
    PageColumn {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("luma", style = type.headlineLarge, fontWeight = FontWeight.Black,
                letterSpacing = (-1.5).sp, color = colors.primary, modifier = Modifier.weight(1f))
            TextButton(onClick = { vm.navigate(Page.LANGUAGE) }) { Text("${s.course.source.uppercase()}  →  ${s.course.target.uppercase()}   ▾") }
        }
        Landscape()
        Text("Dein ${s.language} hebt ab.", style = type.headlineLarge, fontWeight = FontWeight.ExtraBold,
            lineHeight = 38.sp, letterSpacing = (-1).sp)
        Text("Lerne in kurzen Etappen. Jede Lektion verbindet neue Wörter mit ganzen Sätzen und greift deine Fehler wieder auf.")
        Panel {
            Heading("Dein Tagesziel")
            val n = Mode.LESSON.count(s.options.focus,s.data.lessonSize)
            Hint("Mit einer Lektion sammelst du bis zu ${Rewards.xp(n,n)} Lern-XP.")
            GoalPicker(goal) { goal = it }
        }
        Action("${s.language} starten", !s.busy) { vm.welcome(goal) }
        Hint("Ohne Konto. Dein Lernstand bleibt auf diesem Gerät.", Modifier.align(Alignment.CenterHorizontally))
        Link("Luma Safe · Backup wiederherstellen", !s.busy) { vm.navigate(Page.SAFE) }
    }
}

@Composable
fun Languages(s: LearningState, vm: LearningViewModel) {
    PageColumn {
        Title("Sprachkurs", vm::back)
        s.catalog.courses.forEach { course ->
            val from = s.catalog.languages.first { it.code == course.source }.name
            val to = s.catalog.languages.first { it.code == course.target }.name
            Choice("$from   →   $to", course == s.course, Modifier.fillMaxWidth()) { vm.selectCourse(course.id) }
        }
        Hint("Beide Kurse sind offline verfügbar. Deine Übungen und Prüfungen bleiben je Sprache gespeichert. XP und Streak zählen gemeinsam.")
        CoursePreviews()
    }
}

@Composable
fun Home(s: LearningState, vm: LearningViewModel, speech: Speech?) {
    val completed = s.completed
    val current = s.current
    val count = s.lessons.count { it.id in completed }
    var expanded by rememberSaveable(current?.unitId) { mutableStateOf<String?>(current?.unitId) }
    val streak = s.activeStreak
    PageColumn {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(s.language, style = type.headlineMedium, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.clickable { vm.navigate(Page.LANGUAGE) })
            IconButton(onClick = { vm.navigate(Page.LANGUAGE) }) {
                Icon(Icons.Default.ArrowDropDown, "Sprachkurs wählen")
            }
            Spacer(Modifier.weight(1f))
            Surface(color = colors.secondaryContainer, shape = round) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Star, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("$streak " + if (streak == 1) "Tag" else "Tage", fontWeight = FontWeight.Bold)
                }
            }
        }
        Action("${s.language}kurs · A1 bis C1", !s.busy, vm::openCourse)
        if (s.course.target == "fr") Hint("${s.pack.content.fields.size} Lernfelder mit Lektionen, Dialogen und Prüfungen")
        Link("A1-Training · ${A1Courses.topics(s.course.target).size} Themen",!s.busy) { vm.openA1() }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = { vm.navigate(Page.GRAMMAR) }, modifier = Modifier.weight(1f)) {
                Text("Grammatik", style = type.titleMedium)
            }
            if (s.game.enabled) FilledTonalButton(onClick = { vm.navigate(Page.QUEST) },modifier = Modifier.weight(1f)) {
                Text("Luma Quest",style = type.titleMedium)
            }
        }
        Link("Grammar Studio",!s.busy) { vm.navigate(Page.STUDIO) }
        LearningModes(s, vm, speech)
        Surface(color = Navy, shape = round) {
            Column {
                if (!s.options.focus) Landscape(96.dp)
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Label(if (s.daily >= s.settings.goal) "Ziel erreicht" else "Tagesziel", Mint)
                        Spacer(Modifier.weight(1f))
                        Text("${s.daily} / ${s.settings.goal} XP", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Meter(s.daily.toFloat() / s.settings.goal, Sun, Color(0xFF365267))
                    if (current == null) Text("Im Moment sind keine vollständigen Lektionen verfügbar.", color = Color.White)
                    else Button(onClick = { vm.navigate(Page.LESSON, current.id) },
                        colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Navy),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
                        Text(if (count == s.lessons.size) "Kurs wiederholen" else "Weiter mit „${current.title}“",
                            fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Heading("Dein Lernpfad")
            Spacer(Modifier.weight(1f))
            Hint("$count / ${s.lessons.size} fertig")
        }
        s.units.forEach { unit ->
            // Keep each heading and its changing children in one stable layout node.
            key(unit.id) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val lessons = s.lessons.filter { it.unitId == unit.id }
                    val open = expanded == unit.id
                    Row(Modifier.fillMaxWidth().clickable { expanded = if (open) null else unit.id }
                        .heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { Label("${unit.position + 1}  ·  ${unit.title}") }
                        Hint("${lessons.count { it.id in completed }} / ${lessons.size}")
                        Icon(if (open) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            if (open) "Einklappen" else "Themen anzeigen")
                    }
                    if (open) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (lessons.isEmpty() || unit.id in s.incompleteUnits) {
                            Hint("Für einige Übungen in diesem Lernfeld fehlen Inhalte. Wähle eine verfügbare Lektion oder ein anderes Lernfeld.")
                        }
                        lessons.forEach { lesson ->
                            val done = lesson.id in completed
                            val next = lesson == current && !done
                            Surface(onClick = { vm.navigate(Page.LESSON, lesson.id) }, shape = round,
                                color = if (next) colors.primaryContainer else colors.surface) {
                                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    Box(Modifier.size(46.dp).background(if (done || next) colors.primary else colors.surfaceVariant,
                                        CircleShape), contentAlignment = Alignment.Center) {
                                        if (done) Icon(Icons.Default.Check, "Fertig", tint = colors.onPrimary)
                                        else Text("${lesson.position + 1}", color = if (next) colors.onPrimary else colors.onSurface,
                                            fontWeight = FontWeight.Bold)
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text(lesson.title, style = type.titleMedium, fontWeight = FontWeight.Bold)
                                        Hint(if (done) "Wiederholen" else if (next) "Als Nächstes" else "${LessonLength.target(Mode.LESSON.count(s.options.focus,s.data.lessonSize))} Ausdrücke  ·  ${Mode.LESSON.count(s.options.focus,s.data.lessonSize)} Aufgaben")
                                    }
                                    Icon(Icons.Default.PlayArrow, "Lektion öffnen", tint = colors.primary)
                                }
                            }
                        }
                        s.scenes.filter { it.unitId == unit.id }.forEach { scene ->
                            OutlinedButton(onClick = { vm.startDialogue(scene) }, modifier = Modifier.fillMaxWidth()) {
                                Text("Dialog · ${scene.title}")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LessonOverview(s: LearningState, vm: LearningViewModel, speech: Speech?) {
    val lesson = s.lessons.firstOrNull { it.id == s.selected }
    if (lesson == null) {
        PageColumn {
            Title("Lektion nicht verfügbar", vm::back)
            Hint("Für diese Lektion fehlen Lerninhalte. Wähle eine andere Lektion im Lernpfad.")
        }
        return
    }
    val size = Mode.LESSON.count(s.options.focus,s.data.lessonSize)
    val words = remember(s.catalog,lesson.id,size,s.data.progress,s.today) {
        s.catalog.lessonWords(lesson.id,size,s.data.progress,s.today)
    }
    PageColumn {
        Title("Lektion ${lesson.position + 1}", vm::back)
        Label(s.units.first { it.id == lesson.unitId }.title)
        Heading(lesson.title)
        Hint("${words.size} Ausdrücke  ·  $size Aufgaben  ·  Stufe ${lesson.difficulty}  ·  bis zu ${Rewards.xp(size, size)} XP")
        SpeakingButton { vm.start(words, false, speech?.ready == true, speaking = true) }
        Panel {
            Label("Deine Wörter")
            words.filter { it.lessonId == lesson.id }.forEach { WordRow(it, speech) }
            val extra = words.filter { it.lessonId != lesson.id }
            if (extra.isNotEmpty()) {
                Label("Ergänzung und Wiederholung")
                extra.forEach { WordRow(it,speech) }
            }
        }
        Panel(color = colors.primaryContainer) {
            Label("Satzbausteine")
            val advanced = lesson.difficulty > 1 || words.any { (s.data.progress[it.id]?.stage ?: 0) >= 2 }
            val patterns = s.catalog.templates.filter { it.lessonId == lesson.id }
            if (patterns.all { it.form == "phrase" }) {
                s.catalog.frames(lesson, lesson.difficulty).forEach { frame ->
                    Text(frame.source.replace("{w}", "…"), fontWeight = FontWeight.SemiBold)
                    Text(frame.target.replace("{w}", "…"), color = colors.primary)
                }
                Hint("Setze einen Ausdruck aus dem Hauptthema für die Punkte ein. Sprich den ganzen Satz laut aus.")
            } else {
                val subject = s.catalog.rules.first {
                    it.courseId == s.course.id && it.difficulty == if (advanced) 2 else 1
                }
                s.catalog.templates.filter { it.lessonId == lesson.id && it.form == subject.form }.forEach { template ->
                    val from = template.sourcePattern.replace("{s}", subject.sourceSubject).replace("{w}", "…")
                    val to = template.targetPattern.replace("{s}", subject.targetSubject).replace("{w}", "…")
                    Text("$from   →   $to", fontWeight = FontWeight.SemiBold)
                }
                Text(if (advanced) "Nach „he“, „she“ oder einem einzelnen Namen bekommt das Verb im Simple Present meist ein -s."
                    else "Nach „I“ und „we“ steht die Grundform des Verbs.")
            }
        }
        if (s.settings.audio && speech?.ready != true) Hint("Das Vorlesen benötigt eine Offline-Stimme für ${s.language}. Du kannst trotzdem selbst sprechen.")
        Action("Lektion starten") { vm.start(words, false, speech?.ready == true) }
    }
}

@Composable
fun WordRow(word: Vocabulary, speech: Speech?, note: String? = null) {
    Row(Modifier.fillMaxWidth().heightIn(min = 42.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(word.source, fontWeight = FontWeight.SemiBold)
            if (note != null) Hint(note)
        }
        Text(word.target, Modifier.weight(1f), color = colors.primary)
        if (speech?.ready == true) IconButton(onClick = { speech.speak(word.target) }) {
            Icon(Icons.Default.PlayArrow, "${word.target} anhören")
        }
    }
}

@Composable
fun Result(s: LearningState, vm: LearningViewModel, speech: Speech?) {
    val session = checkNotNull(s.session)
    val total = if (session.deep) session.answered else session.total
    val correct = session.correct + session.priorCorrect
    PageColumn {
        Label(if (session.training) session.mode.label else "Lektion geschafft")
        Title(if (correct == total) "Alles richtig!" else "Runde geschafft!")
        RoundHighlights(s,session.id,session.xp)
        Panel {
            Text("$correct / $total richtig")
            if (session.bonusXp > 0) Hint("Davon ${session.bonusXp} XP für deinen Wiedereinstieg.")
            if (session.deep) Hint("Alle Punkte wurden bereits während der Runde gesichert.")
            else if (correct == total) Hint("5 Bonus-XP für die fehlerfreie Runde sind enthalten.")
            else if (session.mode.corrections) Hint("In der Wiederholung gelöst · ${session.fixed} von ${total - correct}")
            else Hint("Deine Fehler kommen im Worttraining wieder vor.")
        }
        if (session.missedWords.isNotEmpty()) Panel {
            Label("Zum Nachlesen")
            (s.words + session.queue.flatMap { it.pairs + it.word }).distinctBy { it.id }
                .filter { it.id in session.missedWords && '#' !in it.id }.forEach { WordRow(it, null) }
        }
        Action(if (session.fieldStep != 0) "Zum Lernfeld" else if (session.lessonId.contains("-a1-")) "Zum Thema" else if (session.mode == Mode.TRAINING) "Zum Wortschatz" else "Zum Lernpfad", click = vm::back)
        if (s.bonusOffered && !s.isFocus) Panel {
            Heading("Noch eine kleine Aufgabe?")
            Hint("Eine freiwillige Bonusfrage. Dein Ergebnis ist schon gespeichert.")
            OutlinedButton(onClick = { vm.flexible(Mode.BONUS, speech?.ready == true) }) { Text("Bonusaufgabe starten") }
        }
    }
}
