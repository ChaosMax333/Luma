package de.luma.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.luma.data.restore
import de.luma.domain.*
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun LearningModes(s: LearningState, vm: LearningViewModel, speech: Speech?) {
    val audio = speech?.ready == true
    val saved = s.data.saved
    var restart by remember { mutableStateOf(false) }
    if (saved != null) {
        val round = remember(saved) { runCatching { saved.restore(s.catalog) }.getOrNull() }
        Panel(color = colors.primaryContainer) {
            Label("Deine Pause")
            if (round != null) {
                val name = s.lessons.firstOrNull { it.id == round.lessonId }?.title
                    ?: round.question.info?.let { q -> A1Courses.topics(s.course.target).find { it.id == q.topic }?.title }
                    ?: round.mode.label
                Heading(name)
                Hint(if (round.deep) "${round.answered} Aufgaben · ${round.xp} XP gesichert"
                    else "${round.answers.size} von ${round.queue.size} beantwortet · ${round.pending} XP offen")
                Action("Fortsetzen", !s.busy) { vm.resumeRound(false, audio) }
                TextButton(onClick = { restart = true }) { Text("Neu beginnen") }
            } else {
                Hint("Der Inhalt hat sich geändert. Du kannst eine neue Runde starten.")
                TextButton(onClick = vm::endSaved) { Text("Alte Runde verwerfen") }
            }
        }
        if (restart) AlertDialog(onDismissRequest = { restart = false }, title = { Text("Neu beginnen?") },
            text = { Text("Du startest diese Runde von vorn. Offene Abschluss-XP verfallen. Deine bisherigen Wortstände und verbuchten XP bleiben erhalten.") },
            confirmButton = { TextButton(onClick = { restart = false; vm.resumeRound(true, audio) }) { Text("Neu starten") } },
            dismissButton = { TextButton(onClick = { restart = false }) { Text("Zurück") } })
    }
    if (saved == null && s.options.comeback && Motivation.comeback(s.today, s.data.history)) {
        Panel(color = colors.secondaryContainer) {
            Heading("Schön, dass du wieder da bist!")
            Hint("Drei kleine Aufgaben reichen für deinen Wiedereinstieg. Zum Abschluss gibt es 10 Extra-XP.")
            Action("Kurz auffrischen", !s.busy) { vm.flexible(Mode.RETURN, audio) }
        }
    }
    val modes = listOf(Mode.QUICK,Mode.STANDARD,Mode.INTENSIVE,Mode.DEEP)
    val default = if (s.options.focus) 0 else LessonLength.forCount(s.data.lessonSize)?.ordinal ?: 1
    var modeIndex by rememberSaveable(default) { mutableIntStateOf(default) }
    val mode = modes[modeIndex]
    Panel {
        Label(if (s.options.focus) "Luma Focus" else "Zeit für ${s.language}")
        listOf("Quick","Standard","Intensiv","Deep").chunked(2).forEachIndexed { row,pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                pair.forEachIndexed { i,text ->
                    val index = row * 2 + i
                    Choice(text,modeIndex == index,Modifier.weight(1f)) { modeIndex = index }
                }
            }
        }
        val count = mode.count(s.options.focus,s.data.lessonSize)
        Hint(when {
            mode == Mode.DEEP -> "Offen · 5 XP pro richtiger Antwort. Du kannst jederzeit aufhören."
            s.options.focus -> "$count Aufgaben im Focus-Modus · ohne Zeitdruck"
            else -> "${LessonLength.target(count)} Ausdrücke · $count Aufgaben"
        })
        if (mode == Mode.DEEP) BreakPicker(s, vm)
        Action("${mode.label} starten", !s.busy && s.words.isNotEmpty()) { vm.flexible(mode, audio) }
    }
}

@Composable
fun BreakPicker(s: LearningState, vm: LearningViewModel) {
    Hint("Pausenhinweis in Minuten")
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(0, 15, 25, 45).forEach { n ->
            Choice(if (n == 0) "Aus" else "$n", s.options.breakMinutes == n, Modifier.weight(1f), !s.busy) {
                vm.preferences { it.copy(breakMinutes = n) }
            }
        }
    }
}

@Composable
fun CalendarPanel(s: LearningState) {
    val today = LocalDate.ofEpochDay(s.today)
    var selected by rememberSaveable(s.today) { mutableLongStateOf(s.today) }
    val day = LocalDate.ofEpochDay(selected)
    val month = YearMonth.from(day)
    val activity = s.data.history.groupBy { it.day }
    val days = s.data.days.associateBy { it.day }
    Panel {
        Heading("Dein Lernkalender")
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { selected = day.minusMonths(1).toEpochDay() }) { Text("Zurück") }
            Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.GERMAN)), fontWeight = FontWeight.Bold)
            TextButton(onClick = { selected = minOf(day.plusMonths(1), today).toEpochDay() }, enabled = month < YearMonth.from(today)) { Text("Vor") }
        }
        Row {
            listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So").forEach {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Hint(it) }
            }
        }
        val offset = month.atDay(1).dayOfWeek.value - 1
        repeat((offset + month.lengthOfMonth() + 6) / 7) { row ->
            Row {
                repeat(7) { col ->
                    val n = 7 * row + col - offset + 1
                    if (n !in 1..month.lengthOfMonth()) Spacer(Modifier.weight(1f))
                    else {
                        val id = month.atDay(n).toEpochDay()
                        val mark = when {
                            id in activity -> "•"
                            days[id]?.protectedDay == true -> "◇"
                            id in days -> "·"
                            else -> ""
                        }
                        Surface(onClick = { selected = id }, enabled = id <= s.today, shape = round,
                            color = when {
                                id == selected -> colors.primary
                                id in activity -> colors.primaryContainer
                                else -> colors.surface
                            }, modifier = Modifier.weight(1f).heightIn(min = 40.dp)) {
                            Box(contentAlignment = Alignment.Center) { Text("$n$mark", style = type.labelMedium) }
                        }
                    }
                }
            }
        }
        Hint("• Abschluss    · Geübt    ◇ Geschützt")
        Label(day.format(DateTimeFormatter.ofPattern("dd.MM.yyyy")))
        val rows = activity[selected].orEmpty()
        if (rows.isEmpty()) Hint(when {
            days[selected]?.protectedDay == true -> "Streak geschützt. Kein zusätzlicher Lerntag."
            selected in days -> "Geübt, noch kein Abschluss."
            else -> "Keine Aktivität erfasst."
        })
        rows.groupBy { h ->
            Mode.entries.find { it.name == h.lessonId }?.label ?:
            s.lessons.find { it.id == h.lessonId }?.title ?:
            s.scenes.find { it.id == h.lessonId }?.title ?: "Worttraining"
        }.forEach { (name, entries) ->
            Text("$name · ${entries.sumOf { it.correct }} / ${entries.sumOf { it.total }} richtig · ${entries.sumOf { it.xp }} XP")
        }
        days[selected]?.let { if (it.millis > 0) Hint("${it.millis / 60000} min ${it.millis / 1000 % 60} s Lernzeit") }
    }
}
