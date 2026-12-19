package de.luma.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.luma.BuildConfig
import de.luma.domain.*
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun Trainer(s: LearningState, vm: LearningViewModel, speech: Speech?) {
    var filter by rememberSaveable { mutableIntStateOf(0) }
    val words = when (filter) {
        1 -> s.due
        2 -> s.mistakes
        else -> s.words
    }
    val groups = words.groupBy { it.lessonId }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { Title("Wortschatz") }
        item {
            val due = s.data.progress.values.count { it.wordId.startsWith("${s.course.id}-a1-") && it.dueDay <= s.today }
            Link("A1-Wortschatz · $due fällig") { vm.openA1() }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Panel(color = colors.primaryContainer) {
                    Heading("${s.due.size} heute fällig")
                    Hint("Übe mit deiner Auswahl. Fehler und fällige Wörter haben Vorrang.")
                    Action("Auswahl üben", words.isNotEmpty()) { vm.start(words, true, speech?.ready == true) }
                }
                SpeakingButton(words.isNotEmpty()) { vm.start(words, true, speech?.ready == true, speaking = true) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Alle", "Fällig", "Fehler").forEachIndexed { index, text ->
                        Choice(text, filter == index, Modifier.weight(1f)) { filter = index }
                    }
                }
                if (words.isEmpty()) Hint(if (filter == 1) "Im Moment ist nichts fällig." else "Hier erscheinen Wörter mit bisherigen Fehlern.")
            }
        }
        items(s.lessons.filter { it.id in groups }, key = { it.id }) { lesson ->
            val group = groups.getValue(lesson.id)
            Panel {
                Label(lesson.title)
                group.forEach { word ->
                    val p = s.data.progress[word.id]
                    val note = when {
                        p == null -> "Neu"
                        filter == 2 -> "${p.errors} Fehler"
                        p.dueDay <= s.today -> "Heute fällig"
                        p.dueDay == s.today + 1 -> "Morgen"
                        else -> "In ${p.dueDay - s.today} Tagen"
                    }
                    WordRow(word, speech, "$note · " + if (p?.stage == 6) "Gemeistert" else "Stufe ${p?.stage ?: 0}/6")
                }
            }
        }
    }
}

@Composable
private fun Metric(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Hint(label, Modifier.weight(1f))
        Text(value, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun Statistics(s: LearningState) {
    val history = s.data.history
    val local = history.filter { row ->
        val id = row.lessonId.removePrefix("dialogue-").removePrefix("practice-")
        val owner = de.luma.course.Packs.all.firstOrNull {
            id.startsWith(it.id + "-") || id.endsWith(":" + it.id) || id == it.id
        } ?: de.luma.course.Packs.all.first()
        owner == s.pack
    }
    val total = local.sumOf { it.total }
    val correct = local.sumOf { it.correct }
    val days = (6 downTo 0).map { offset -> s.today - offset }
    val values = days.map { day -> history.filter { it.day == day }.sumOf { it.xp } }
    val peak = maxOf(s.settings.goal, values.max())
    PageColumn {
        Title("Statistik")
        Panel {
            Label("Letzte 7 Tage")
            Heading("${values.sum()} XP")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                days.forEachIndexed { i, day ->
                    val value = values[i]
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("$value", style = type.labelSmall)
                        Box(Modifier.width(20.dp).height(90.dp).clip(round).background(colors.surfaceVariant),
                            contentAlignment = Alignment.BottomCenter) {
                            Box(Modifier.fillMaxWidth().fillMaxHeight(value.toFloat() / peak)
                                .background(if (i == 6) colors.primary else colors.primary.copy(alpha = .65f), round))
                        }
                        Hint(LocalDate.ofEpochDay(day).dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.GERMAN).trimEnd('.'))
                    }
                }
            }
            Metric("Tagesziel", "${s.daily} / ${s.settings.goal} XP")
            Meter(s.daily.toFloat() / s.settings.goal)
        }
        Panel {
            Label("Deine Bilanz")
            Metric("Tagesrekord", "${history.groupBy { it.day }.values.maxOfOrNull { rows -> rows.sumOf { it.xp } } ?: 0} XP")
            Metric("XP insgesamt", s.totalXp.toString())
            if (s.game.enabled && s.journey.bonus > 0) Metric("Davon Bonus-XP",s.journey.bonus.toString())
            Label(s.language)
            Metric("Gemeisterte Wörter", s.data.progress.values.count { it.stage == 6 }.toString())
            Metric("Lektionen abgeschlossen", local.count { !it.training }.toString())
            val dialogueCount = local.count { it.training && it.lessonId.startsWith("dialogue-") }
            Metric("Training und Kurzrunden", (local.count { it.training } - dialogueCount).toString())
            Metric("Dialoge abgeschlossen", dialogueCount.toString())
            Metric("Beim ersten Versuch richtig", if (total == 0) "–" else "${100 * correct / total} %")
            Label("Sprachübergreifend")
            Metric("Aktueller Streak in Tagen", s.activeStreak.toString())
            Metric("Rekord in Tagen", s.data.streak.record.toString())
        }
        if (s.game.enabled && s.options.quests) QuestPanel(s)
        if (s.options.weekly > 0) {
            val goal = Motivation.weekly(s.today, s.data.days, history, s.options.weekly).last()
            Hint("Wochenziel · ${goal.value} von ${goal.goal} Tagen")
        }
        CalendarPanel(s)
        Hint("Für den Streak zählt ein Abschluss pro Tag. In Deep Focus zählt schon die erste geprüfte Aufgabe. Dein Lerntag beginnt um Mitternacht in der Zeitzone ${s.settings.zone}.")
    }
}

@Composable
fun Profile(s: LearningState, vm: LearningViewModel) {
    PageColumn {
        Title("Mein Profil")
        Panel(color = colors.primaryContainer) {
            Label(s.language)
            if (s.game.enabled && s.game.ranks) RankHeader(s)
            else Heading("Dein Lernstand")
            Metric("Geübte Wörter", "${s.words.count { it.id in s.data.progress }} / ${s.words.size}")
            Metric("A1-Training",
                "${s.data.progress.keys.count { it.startsWith("${s.course.id}-a1-") }} / ${A1Courses.total(s.course.target)}")
        }
        Action("Einstellungen") { vm.navigate(Page.SETTINGS) }
        OutlinedButton(onClick = { vm.navigate(Page.LANGUAGE) }, modifier = Modifier.fillMaxWidth()) {
            Text("Sprachkurs wählen")
        }
        if (!s.game.enabled || !s.game.achievements) return@PageColumn
        Heading("Abzeichen")
        Panel {
            Motivation.badges(s.catalog).forEach { (id, name) ->
                val earned = id in s.data.badges
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(44.dp).background(if (earned) colors.secondaryContainer else colors.surfaceVariant,
                        CircleShape), contentAlignment = Alignment.Center) {
                        Icon(if (earned) Icons.Default.Star else Icons.Default.Lock,
                            if (earned) "Erreicht" else "Offen",
                            tint = if (earned) colors.onSecondaryContainer else colors.onSurfaceVariant)
                    }
                    Text(name, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun Settings(s: LearningState, vm: LearningViewModel, speech: Speech?, preview: (Cue) -> Unit) {
    PageColumn {
        Title("Einstellungen", vm::back)
        Link("Luma Safe", !s.busy) { vm.navigate(Page.SAFE) }
        LocalUpdates.current?.let { UpdateSettings(it) }
        Panel {
            Label("Schwierigkeit · ${s.language} A1")
            Hint("Die vier internen Stufen gelten für das A1-Training. Die Automatik passt sich pro Thema an. Tests behalten ihre Vorgaben.")
            Pace.entries.forEach { pace ->
                Choice(pace.title,pace == s.data.adaptive.pace,Modifier.fillMaxWidth(),!s.busy) { vm.difficulty(pace) }
            }
        }
        Panel {
            Label("Tagesziel")
            GoalPicker(s.settings.goal) { goal -> vm.configure { it.copy(goal = goal) } }
        }
        Panel {
            Label("Darstellung")
            listOf(Appearance.SYSTEM to "Wie das Gerät", Appearance.LIGHT to "Hell", Appearance.DARK to "Dunkel")
                .forEach { (mode, name) ->
                    Choice(name, s.settings.appearance == mode, Modifier.fillMaxWidth()) {
                        vm.configure { it.copy(appearance = mode) }
                    }
                }
        }
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Hörübungen", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                Switch(checked = s.settings.audio, onCheckedChange = { enabled ->
                    vm.configure { it.copy(audio = enabled) }
                })
            }
            Hint(when {
                !s.settings.audio -> "Du übst ohne Ton."
                speech?.ready == true -> "Eine Offline-Stimme für ${s.language} ist verfügbar."
                else -> "Keine Offline-Stimme für ${s.language} bereit. Du kannst in der Android-Sprachausgabe Stimmdaten für ${s.language} installieren und die Hörübungen erneut einschalten."
            })
        }
        FocusControls(s, vm, preview)
        Hint("Luma ${BuildConfig.VERSION_NAME}  ·  Deine Daten liegen lokal auf diesem Gerät. Bei einer Deinstallation gehen sie verloren.")
    }
}
