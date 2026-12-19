package de.luma.ui

import android.animation.ValueAnimator
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import de.luma.domain.Motivation
import de.luma.quest.*
import kotlin.math.roundToInt

private fun badgeName(s: LearningState,id: String) = when {
    id.startsWith("first/") -> "Erste richtige Antwort · ${s.language}"
    id.startsWith("talk/") -> "Erstes Gespräch · ${s.language}"
    id.startsWith("perfect/") -> "Fehlerfreie Abschlussübung · ${s.language}"
    id.startsWith("stamp/") -> "Passport · ${id.substringAfterLast('/')}"
    else -> AchievementEngine.badges.find { it.id == id }?.name ?: Motivation.badges(s.catalog)[id]
}

@Composable
internal fun RoundHighlights(s: LearningState,id: String,fallback: Int) {
    val r = s.report?.takeIf { it.round.id == id }
    if (r == null) {
        if (fallback > 0) Label("+$fallback XP")
        return
    }
    val motion = s.options.animate && !s.isFocus && !r.deep && ValueAnimator.areAnimatorsEnabled()
    Panel(color = colors.primaryContainer) {
        val level = r.level
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (r.earned > 0) CountXp(id,r.earned,motion)
                r.score?.takeIf { it.total > 0 }?.let {
                    Text("${(it.right * 100f / it.total).roundToInt()} % Genauigkeit",
                        style = type.titleMedium,fontWeight = FontWeight.SemiBold)
                }
            }
            if (s.game.enabled && s.game.ranks) Emblem(level.rank,Modifier.size(68.dp))
        }
        if (r.combo + r.quest > 0) {
            Text(listOfNotNull("${r.base} Lern-XP".takeIf { r.base > 0 },
                "${r.combo} Combo-XP".takeIf { r.combo > 0 },
                "${r.quest} Quest-XP".takeIf { r.quest > 0 }).joinToString(" · "),style = type.bodyMedium)
        }
        if (s.game.enabled && s.game.ranks) {
            Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Level ${level.number} · ${level.rank.title}",Modifier.weight(1f),fontWeight = FontWeight.Bold)
                Text("${level.progress} / ${level.width} XP")
            }
            Meter(level.progress.toFloat()/level.width,track = colors.onPrimaryContainer.copy(alpha = .14f),motion = motion)
            if (r.advanced) Text("Level ${r.firstLevel} → ${r.lastLevel}",fontWeight = FontWeight.Bold)
            r.promotions.forEach { Text("Neuer Rang · ${it.title}",fontWeight = FontWeight.Bold) }
        }
    }
    val prizes = remember(r,s.course.id) { r.badges.mapNotNull { badgeName(s,it) }.distinct() }
    if (r.missions.isNotEmpty() || prizes.isNotEmpty() || r.best > 0 || r.streak > 0) Panel {
        if (r.missions.isNotEmpty()) {
            Label("Geschaffte Quests")
            r.missions.forEach { Text("✓   $it") }
        }
        if (prizes.isNotEmpty()) {
            Label("Neue Erfolge")
            prizes.forEach { Text("★   $it") }
        }
        if (r.best > 0 || r.streak > 0) {
            Label("Persönliche Rekorde")
            if (r.best > 0) Text("Beste Combo · ${r.best} richtig in Folge")
            if (r.streak > 0) Text("Längste Serie · ${r.streak} " + if (r.streak == 1) "Lerntag" else "Lerntage")
        }
    }
}

@Composable
private fun CountXp(id: String,xp: Int,motion: Boolean) {
    var started by rememberSaveable(id) { mutableStateOf(false) }
    val n = remember(id) { Animatable(if (motion && !started) 0f else xp.toFloat()) }
    LaunchedEffect(id) {
        if (motion && !started) {
            started = true
            n.animateTo(xp.toFloat(),tween(720,easing = FastOutSlowInEasing))
        }
    }
    Text("+${n.value.roundToInt()} XP",style = type.headlineLarge,fontWeight = FontWeight.ExtraBold,
        modifier = Modifier.clearAndSetSemantics { contentDescription = "$xp XP verdient" })
}

@Composable
internal fun CelebrationHost(s: LearningState,vm: LearningViewModel,fx: Effects,speech: Speech?) {
    val id = s.resultId ?: return
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(id,owner,vm) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { vm.presentResult(id) }
    }
    if (s.presenting != id) return
    val r = s.report?.takeIf { it.round.id == id } ?: return
    val show = r.display(s.celebrations,s.options,s.game,ValueAnimator.areAnimatorsEnabled(),s.session?.deep == true)
    if (show == null) {
        LaunchedEffect(id) { vm.dismissShow(id) }
        return
    }
    val event = "promotion/$id"
    PromotionDialog(r,show,onSound = {
        show.cue?.let { fx.play(Feedback(event,listOf(it)),s.options,speech) }
    },onDone = {
        fx.skipShow(event)
        vm.dismissShow(id)
    })
}

@Composable
internal fun PromotionDialog(r: RoundReport,show: Show,onSound: () -> Unit,onDone: () -> Unit) {
    val id = r.round.id
    var started by rememberSaveable(id) { mutableStateOf(false) }
    val phase = remember(id) { Animatable(if (started) 1f else 0f) }
    val rank = if (show.rank) r.promotions.last() else r.level.rank
    LaunchedEffect(id) {
        if (!started) {
            started = true
            onSound()
            phase.animateTo(1f,tween(if (show.quiet) 820 else if (show.rank) 3300 else 2650,easing = LinearEasing))
        }
    }
    Dialog(onDismissRequest = onDone) {
        Surface(shape = round,color = Navy,contentColor = Color.White) {
            Column(horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth().padding(18.dp)) {
                Column(Modifier.weight(1f,fill = false).verticalScroll(rememberScrollState()).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (show.levels) "Level Up!" else "Neuer Rang!",color = rank.light(),
                        style = type.headlineLarge,fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.semantics { heading() })
                    CelebrationArt(rank,show,Modifier.fillMaxWidth().height(if (show.quiet) 96.dp else 166.dp)) { phase.value }
                    if (show.rank) Text(rank.title,style = type.headlineSmall,fontWeight = FontWeight.Bold,
                        color = rank.light(),textAlign = TextAlign.Center)
                    if (show.levels) ProgressTransition(r,rank.light(),phase)
                    Text("+${r.earned} XP",style = type.titleLarge,fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 12.dp))
                }
                val done by remember { derivedStateOf { phase.value >= 1f } }
                Button(onClick = onDone, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = rank.light(),contentColor = Navy)) {
                    Text(if (done) "Fortfahren" else "Überspringen",fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ProgressTransition(r: RoundReport,ink: Color,phase: Animatable<Float,AnimationVector1D>) {
    val start = checkNotNull(r.firstLevel)
    val end = checkNotNull(r.lastLevel)
    val first = JourneyLevel.threshold(start,r.anchor).toInt()
    val from = maxOf(first,r.endXp-r.earned).coerceAtMost(JourneyLevel.threshold(start+1,r.anchor).toInt()-1)
    val current by remember(r) { derivedStateOf {
        val t = ((phase.value-.06f)/.82f).coerceIn(0f,1f)
        // Let the first bar reach the edge before the next level rolls over.
        val boundary = JourneyLevel.threshold(start+1,r.anchor).toInt()
        if (t < .43f) {
            val width = boundary-first
            val progress = from-first + ((boundary-from)*FastOutSlowInEasing.transform((t/.35f).coerceAtMost(1f))).roundToInt()
            JourneyLevel(start,progress,width)
        } else {
            val next = FastOutSlowInEasing.transform((t-.43f)/.57f)
            JourneyLevel.at(boundary+((r.endXp-boundary)*next).roundToInt(),r.anchor)
        }
    } }
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp),verticalAlignment = Alignment.CenterVertically) {
        Text("Level $start",Modifier.weight(1f),color = Color.White.copy(alpha = .78f))
        Text("→",color = ink)
        Text("Level $end",Modifier.weight(1f),textAlign = TextAlign.End,color = ink,fontWeight = FontWeight.Bold)
    }
    Box(Modifier.fillMaxWidth().height(10.dp).clip(round).background(Color.White.copy(alpha = .16f))
        .semantics { progressBarRangeInfo = ProgressBarRangeInfo(r.level.progress.toFloat()/r.level.width,0f..1f) }) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.horizontalGradient(listOf(ink,Color.White)),size = size.copy(width = size.width*current.progress/current.width))
        }
    }
    Text("Level ${current.number}  ·  ${current.progress} / ${current.width} XP",
        modifier = Modifier.padding(top = 8.dp).clearAndSetSemantics { contentDescription = "Level $end erreicht" },
        style = type.labelLarge)
}
