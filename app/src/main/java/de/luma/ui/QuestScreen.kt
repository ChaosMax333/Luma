package de.luma.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import de.luma.domain.Motivation
import de.luma.quest.*
import de.luma.quest.Target
import java.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.*

private val Rank.ink get() = when (this) {
    Rank.NOVICE -> Color(0xFF006958)
    Rank.EXPLORER -> Color(0xFF20568C)
    Rank.ADVENTURER -> Color(0xFF994621)
    Rank.SCHOLAR -> Color(0xFF583A92)
    Rank.MASTER -> Color(0xFF8A2856)
    Rank.LEGEND -> Color(0xFF5F450D)
}
private val Rank.glow get() = when (this) {
    Rank.NOVICE -> Mint
    Rank.EXPLORER -> Color(0xFFB4E5FF)
    Rank.ADVENTURER -> Color(0xFFFFD1A5)
    Rank.SCHOLAR -> Color(0xFFE0D4FF)
    Rank.MASTER -> Color(0xFFFFC2DD)
    Rank.LEGEND -> Sun
}

@Composable
internal fun Emblem(rank: Rank, modifier: Modifier) {
    Canvas(modifier) {
        val u = size.minDimension / 100f
        fun p(x: Int,y: Int) = Offset(x*u,y*u)
        fun polygon(vararg points: Int) = Path().apply {
            moveTo(points[0]*u,points[1]*u)
            for (i in 2 until points.size step 2) lineTo(points[i]*u,points[i+1]*u)
            close()
        }
        val outer = polygon(50,1,93,22,93,63,79,82,50,99,21,82,7,63,7,22)
        drawPath(outer,rank.ink)
        drawPath(polygon(50,9,86,26,86,60,74,76,50,90,26,76,14,60,14,26),rank.glow,style = Stroke(2.5f*u))
        val light = rank.glow
        when (rank) {
            Rank.NOVICE -> {
                drawLine(light,p(50,72),p(50,43),4*u)
                drawPath(Path().apply {
                    moveTo(50*u,58*u); quadraticTo(26*u,60*u,26*u,36*u); quadraticTo(50*u,37*u,50*u,58*u)
                    moveTo(49*u,49*u); quadraticTo(46*u,24*u,75*u,25*u); quadraticTo(72*u,48*u,49*u,49*u)
                },light)
            }
            Rank.EXPLORER -> {
                drawCircle(light,24*u,p(50,48),style = Stroke(3*u))
                drawPath(polygon(66,29,55,54,34,67,45,43),light)
                drawCircle(rank.ink,3*u,p(50,48))
            }
            Rank.ADVENTURER -> {
                drawPath(polygon(21,62,43,26,54,45,62,36,79,62),light)
                drawPath(polygon(33,62,43,47,51,62),rank.ink)
                drawCircle(light,5*u,p(65,26))
            }
            Rank.SCHOLAR -> {
                drawPath(polygon(24,30,47,38,47,69,24,61),light)
                drawPath(polygon(53,38,76,30,76,61,53,69),light)
            }
            Rank.MASTER -> {
                drawPath(polygon(23,43,35,28,65,28,77,43,50,74),light)
                drawPath(polygon(37,44,50,30,63,44,50,65),rank.ink)
            }
            Rank.LEGEND -> {
                drawPath(Path().apply {
                    repeat(10) { i ->
                        val angle = (i-2.5)*PI/5
                        val r = if (i%2 == 0) 30 else 14
                        val x = (50+r*cos(angle)).toFloat()*u
                        val y = (48+r*sin(angle)).toFloat()*u
                        if (i == 0) moveTo(x,y) else lineTo(x,y)
                    }
                    close()
                },light)
            }
        }
    }
}

@Composable
fun RankHeader(s: LearningState) {
    val level = s.level
    val current = level.rank
    val pin = Rank.entries.getOrNull(s.game.design) ?: current
    Row(verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Emblem(pin,Modifier.size(68.dp))
        Column {
            Label("Luma Journey · Level ${level.number}")
            Heading(current.title)
            Hint("${s.totalXp} XP insgesamt")
        }
    }
    Meter(level.progress.toFloat()/level.width,color = current.ink,track = current.glow,
        motion = s.options.animate && !s.isFocus)
    Text("Noch ${level.width-level.progress} XP bis Level ${level.number+1}")
    level.nextRank?.let { Hint("${it.title} ab Level ${it.from}") }
}

@Composable
fun QuestOptionsPanel(s: LearningState, vm: LearningViewModel) {
    val flags = s.game
    Toggle("Luma Quest",flags.enabled,!s.busy) { v -> vm.configureQuest { it.copy(enabled = v) } }
    if (flags.enabled) {
        Toggle("Tages- und Wochenquests",s.options.quests,!s.busy) { v -> vm.preferences { it.copy(quests = v) } }
        Toggle("Ränge und Abzeichen für Level",flags.ranks,!s.busy) { v -> vm.configureQuest { it.copy(ranks = v) } }
        Toggle("Combos",flags.combos,!s.busy) { v -> vm.configureQuest { it.copy(combos = v) } }
        Toggle("Erfolge sammeln",flags.achievements,!s.busy) { v -> vm.configureQuest { it.copy(achievements = v) } }
        Toggle("Zusätzliche Quest-Töne",flags.chimes,!s.busy) { v -> vm.configureQuest { it.copy(chimes = v) } }
        Hint("Im Focus-Modus entfallen Aufstiegsanimationen und zusätzliche Quest-Töne.")
    } else Hint("Deine Sammlung und Bonus-XP bleiben erhalten. Lernen und Prüfungen sind weiter verfügbar.")
}

@Composable
fun QuestScreen(s: LearningState, vm: LearningViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val j = s.journey
    PageColumn {
        Title("Luma Quest",vm::back)
        if (s.game.ranks) Panel(color = colors.primaryContainer) {
            RankHeader(s)
            Hint("Spielrang für Lernaktivität. Deine Sprachkompetenzen findest du im ${s.language}kurs unter Profil.")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Quests","Rekorde","Ränge").forEachIndexed { index,name ->
                Choice(name,index == tab,Modifier.weight(1f)) { tab = index }
            }
        }
        when (tab) {
            0 -> {
                if (s.game.combos) Panel {
                    Label("Combo · Bestwert ${j.best}")
                    Heading("${j.combo} richtige Antworten in Folge")
                    val next = ComboManager.steps.entries.firstOrNull { it.key > j.combo }
                    if (next != null) {
                        Meter(j.combo.toFloat()/next.key,motion = s.options.animate && !s.isFocus)
                        Hint("${next.value} ab ${next.key} · Heute ${j.comboToday} / ${ComboManager.CAP} Bonus-XP")
                    } else Hint("Alle fünf Meilensteine dieser Serie erreicht.")
                }
                if (s.options.quests) QuestPanel(s,vm) else Hint("Die Tages- und Wochenquests sind ausgeschaltet.")
            }
            1 -> {
                Panel {
                    Label("Deine Bilanz")
                    if (s.game.combos) Heading("Beste Combo · ${j.best}")
                    Text("${j.wins} Quests geschafft")
                    Text("${s.xp} Lern-XP · ${j.questXp} Quest-XP · ${j.comboXp} Combo-XP")
                    Hint("Für Tagesziele zählen weiterhin die Lern-XP. Bonus-XP erhöhen deinen Spielrang.")
                }
                if (s.game.achievements) {
                    val badges = AchievementEngine.badges
                    val legacy = Motivation.badges(s.catalog)
                    Heading("Passport · ${s.language}")
                    listOf("first" to "Erste richtige Antwort in einer abgeschlossenen Runde",
                        "talk" to "Erstes Gespräch", "perfect" to "Fehlerfreie Abschlussübung").forEach { (key,title) ->
                        Text((if ("$key/${s.course.id}" in s.data.badges) "✓ " else "Offen · ") + title)
                    }
                    s.pack.content.fields.groupBy { it.chapter }.filterValues { it.size == 3 }.keys.forEach { chapter ->
                        Text((if ("stamp/${s.course.id}/$chapter" in s.data.badges) "✓ " else "Offen · ") + chapter)
                    }
                    val visible = badges.map { it.id } + legacy.keys
                    Heading("Erfolge · ${visible.count { it in s.data.badges }} / ${visible.size}")
                    Hint("Die Abzeichen dokumentieren Aktivitäten. Prüfungsabzeichen stehen für die Teilnahme.")
                    badges.groupBy { it.category }.forEach { (category,entries) ->
                        Panel {
                            Label(category)
                            entries.forEach { badge ->
                                val earned = badge.id in s.data.badges
                                Text((if (earned) "✓ " else "") + badge.name,style = type.titleMedium)
                                Hint((if (earned) "Erreicht" else "Offen") + " · " + badge.detail)
                            }
                        }
                    }
                    Panel {
                        Label("Lernpfad und bisherige Erfolge")
                        legacy.forEach { (id,name) -> Text((if (id in s.data.badges) "✓ " else "Offen · ") + name) }
                    }
                } else Hint("Die Erfolge sind ausgeschaltet.")
            }
            2 -> if (s.game.ranks) {
                val level = s.level
                val next = level.nextRank
                if (next != null) {
                    val floor = JourneyLevel.threshold(level.rank.from,j.anchor)
                    val target = JourneyLevel.threshold(next.from,j.anchor)
                    Heading("Dein Weg zum nächsten Rang")
                    Meter((s.totalXp - floor).toFloat()/(target-floor),motion = !s.isFocus && s.options.animate)
                    Hint("Noch ${target - s.totalXp} XP bis ${next.title}")
                } else Hint("Du hast den höchsten Rang erreicht. Deine Level steigen weiter.")
                Heading("Dein Profilabzeichen")
                Hint("Mit jedem Rang kommt ein neues Motiv hinzu. Du kannst früher verdiente Motive weiter tragen.")
                Choice("Aktuellen Rang tragen",s.game.design == -1,Modifier.fillMaxWidth(),!s.busy) {
                    vm.configureQuest { it.copy(design = -1) }
                }
                Rank.entries.forEach { rank ->
                    val ready = rank.ordinal <= s.level.rank.ordinal
                    val selected = s.game.design == rank.ordinal
                    Panel {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp),verticalAlignment = Alignment.CenterVertically) {
                            Emblem(rank,Modifier.size(58.dp))
                            Column {
                                Text(rank.title,style = type.titleMedium,fontWeight = FontWeight.Bold)
                                Hint("${rank.design} · ab Level ${rank.from}")
                            }
                        }
                        if (ready) Choice(if (selected) "Ausgewählt" else "${rank.design} tragen",
                            selected,Modifier.fillMaxWidth(),!s.busy) {
                            vm.configureQuest { it.copy(design = rank.ordinal) }
                        }
                    }
                }
            } else Hint("Die Ränge sind ausgeschaltet.")
        }
        Link("Motivation anpassen") { vm.navigate(Page.SETTINGS,"quest") }
    }
}

@Composable
fun QuestPanel(s: LearningState, vm: LearningViewModel? = null) {
    var exchange by rememberSaveable(s.today) { mutableStateOf<String?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val now by produceState(Instant.now(),lifecycle,s.today) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                value = Instant.now()
                delay(60000)
            }
        }
    }
    Panel {
        Heading("Deine Quests")
        Label(s.language)
        for (weekly in listOf(false,true)) {
            val goals = s.quest.goals.filter { it.weekly == weekly }
            val first = goals.firstOrNull() ?: continue
            val minutes = (first.remaining(now,s.settings.zone)+59)/60
            val left = when {
                minutes >= 1440 -> "${minutes/1440} T ${minutes/60%24} Std"
                minutes >= 60 -> "${minutes/60} Std ${minutes%60} Min"
                else -> "$minutes Min"
            }
            Label((if (weekly) "Woche" else "Heute") + " · noch " + left)
            goals.forEach { q ->
                val unit = if (q.target == Target.TIME) 60000 else 1
                Text(q.target.label,style = type.titleMedium)
                val count = if (q.done) "Geschafft" else "${q.progress/unit} / ${q.goal/unit}"
                Text("$count · +${q.reward} XP",color = colors.primary,fontWeight = FontWeight.Bold)
                Meter(q.progress.toFloat()/q.goal,motion = s.options.animate && !s.isFocus)
                if (vm != null && !q.done) {
                    Hint(q.target.hint)
                    if (!weekly && goals.none { it.exchanged }) TextButton(onClick = { exchange = q.id },enabled = !s.busy) {
                        Text("Tagesquest tauschen")
                    }
                }
            }
        }
        Hint("Freiwillig und ohne Abzüge. Jede abgeschlossene Quest wird einmal belohnt.")
    }
    val id = exchange
    if (id != null && vm != null) AlertDialog(onDismissRequest = { exchange = null },
        title = { Text("Tagesquest tauschen?") },
        text = { Text("Einmal täglich kannst du eine offene Quest ersetzen. Die neue Aufgabe beginnt bei null. Alle verdienten XP bleiben erhalten.") },
        confirmButton = { TextButton(onClick = { exchange = null; vm.exchangeQuest(id) }) { Text("Tauschen") } },
        dismissButton = { TextButton(onClick = { exchange = null }) { Text("Behalten") } })
}

@Composable
fun BoxScope.QuestCelebration(s: LearningState, vm: LearningViewModel) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var notice by remember { mutableStateOf<RewardNotice?>(null) }
    val effect = remember { Animatable(1f) }
    val motion = s.options.animate && !s.isFocus && android.animation.ValueAnimator.areAnimatorsEnabled()
    LaunchedEffect(lifecycle,vm,motion,s.game.enabled) {
        if (s.game.enabled) lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            try {
                vm.celebrations.collectLatest { reward ->
                    effect.snapTo(if (motion) 0f else 1f)
                    notice = reward
                    if (motion) effect.animateTo(1f,tween(230))
                    delay(1550L)
                    notice = null
                }
            } finally { notice = null }
        }
    }
    if (s.resultId != null) return
    val banner = notice ?: return
    Surface(Modifier.align(Alignment.TopCenter).padding(10.dp).graphicsLayer {
        val t = effect.value
        alpha = t
        scaleX = .85f + t * .15f
        scaleY = scaleX
    },shape = round, color = colors.secondaryContainer,
        contentColor = colors.onSecondaryContainer) {
        Row(Modifier.padding(14.dp),verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(banner.text,style = type.titleMedium,fontWeight = FontWeight.Bold)
        }
    }
}
