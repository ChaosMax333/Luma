package de.luma.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.luma.domain.*

@Composable
fun A1Screen(s: LearningState,vm: LearningViewModel,speech: Speech?) {
    val topic = s.a1
    val adaptive = s.data.adaptive
    val progress = s.data.progress
    val audio = speech?.ready == true
    if (topic == null) {
        val topics = A1Courses.topics(s.course.target)
        val stats = remember(progress) { topics.associateWith { it.stats(progress) } }
        val next = topics.maxByOrNull { t -> stats.getValue(t).count { it.dueDay <= s.today } }
            ?.takeIf { stats.getValue(it).any { p -> p.dueDay <= s.today } }
            ?: topics.firstOrNull { stats.getValue(it).count { p -> p.stage > 0 } < 8 }
            ?: topics.minByOrNull { stats.getValue(it).size }?.takeIf { stats.getValue(it).size < 40 }
        LazyColumn(Modifier.fillMaxSize(),contentPadding = PaddingValues(18.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Title("${s.language} · A1-Training",vm::back)
                Hint("${topics.size} Themen · ${stats.values.sumOf { it.size }} von ${A1Courses.total(s.course.target)} Ausdrücken geübt. A1.1 bis A1.4 sind interne Übungsstufen.")
            }
            if (s.course.target == "fr") item {
                Panel {
                    Label("Aussprache · Zuhören und nachsprechen")
                    Hint("Nasalvokale · Bei bon, pain und an strömt Luft durch die Nase. Das n klingt dabei nicht einzeln.")
                    Hint("Liaison · In les amis klingt das s wie ein stimmhaftes s. Nach et gibt es keine Liaison.")
                    Hint("Stumme Buchstaben · Das t in petit hörst du am Wortende meist nicht. In petite hörst du es.")
                    if (audio) {
                        Link("Langsam anhören") { speech?.speak("Bon. Pain. An. Les amis. Petit. Petite.",.68f) }
                        Link("Normal anhören") { speech?.speak("Bon. Pain. An. Les amis. Petit. Petite.") }
                    } else Hint("Für Hörübungen brauchst du eine installierte französische Offline-Stimme für Frankreich.")
                }
            }
            if (next != null) item {
                Panel(color = colors.primaryContainer) {
                    Label("Empfehlung · ${adaptive.pace.title}")
                    Heading(next.title)
                    Hint("Starte mit einer kleinen Auswahl. Fällige Wörter und unsichere Bereiche kommen wieder.")
                    Action("Thema öffnen",!s.busy) { vm.openA1(next.id) }
                }
            }
            items(topics,key = { it.id }) { t ->
                val rows = stats.getValue(t)
                val n = rows.count { it.stage > 0 }
                val level = adaptive.level(t.id,rows,s.grammar.progress[t.rule])
                Surface(onClick = { vm.openA1(t.id) },shape = round,enabled = !s.busy) {
                    Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(t.title,style = type.titleMedium,fontWeight = FontWeight.Bold)
                        Hint("A1.$level · $n / 40 richtig geübt · ${rows.count { it.dueDay <= s.today }} fällig")
                        Meter(n/40f,motion = s.options.animate)
                    }
                }
            }
        }
        return
    }
    val rows = s.bank
    val tried = topic.stats(progress)
    val level = adaptive.level(topic.id,tried,s.grammar.progress[topic.rule])
    val evidence = adaptive.topics[topic.id] ?: Evidence()
    val rate = if (level == 1) .72f else .92f
    var search by rememberSaveable(topic.id) { mutableStateOf("") }
    val displayed = rows.filter { r -> search.isBlank() || listOf(r.word.target,r.word.source).plus(
        r.entry.synonyms.orEmpty()).plus(r.entry.alternatives.orEmpty()).any { it.contains(search.trim(),true) } }
    DisposableEffect(speech) { onDispose { speech?.stop() } }
    LazyColumn(Modifier.fillMaxSize(),contentPadding = PaddingValues(18.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Title(topic.title,vm::back) }
        item {
            Panel(color = colors.primaryContainer) {
                Label("A1.$level · ${Pace.entries[level].title}")
                Hint(when (level) {
                    1 -> "Erkenne Wörter, höre langsam zu und ordne Paare zu. Du kannst jederzeit einen Hinweis öffnen."
                    2 -> "Setze Wörter ein, bilde einfache Sätze und übe passende Verbformen."
                    3 -> "Schreibe selbst, löse Fragen und achte auf die Wortstellung."
                    else -> "Übe freie Antworten, zusammenhängende Texte und die Korrektur von Sätzen."
                })
                if (evidence.recent.isNotEmpty()) {
                    Hint("Zuletzt ${evidence.recent.count { it == '+' }} selbstständig richtig · ${evidence.recent.count { it == '?' }} mit Hilfe oder Korrektur · ${evidence.recent.count { it == 'x' }} Fehler")
                    evidence.skills.maxByOrNull { evidence.need(it.key) }?.takeIf { evidence.need(it.key) > 0 }?.let {
                        Label("Schwerpunkt · ${it.key.label}")
                    }
                }
                Hint("${adaptive.pace.title} · Änderbar unter Profil → Einstellungen. Dein Tempo zählt nicht für die Bewertung.")
                val size = Mode.LESSON.count(s.options.focus,s.data.lessonSize)
                Hint("${LessonLength.target(size)} Ausdrücke · $size Aufgaben")
                Action("Training starten",!s.busy) { vm.startA1(topic.id,audio) }
                Link("Kurz üben · ${Mode.QUICK.count(s.options.focus,s.data.lessonSize)} Aufgaben",!s.busy) { vm.startA1(topic.id,audio,mode = Mode.QUICK) }
                if (topic.french) Link("Nachsprechen üben",!s.busy) {
                    vm.startA1(topic.id,audio,mode = Mode.QUICK,speaking = true)
                }
                Link("Deep Focus · ohne Zeitdruck",!s.busy) { vm.startA1(topic.id,audio,mode = Mode.DEEP) }
                if (tried.size >= 3) Link("Bekannte Wörter wiederholen",!s.busy) { vm.startA1(topic.id,audio,review = true) }
            }
        }
        item {
            val rule = s.byRule.getValue(topic.rule)
            Label("Grammatik")
            Hint(rule.rule)
            Link(rule.title) { vm.navigate(Page.TOPIC,rule.id) }
            s.scenes.firstOrNull { it.id == "dialogue-${s.course.id}-${topic.scene}" }?.let { scene ->
                Link("Rollenspiel · ${scene.title}") { vm.startDialogue(scene) }
            }
            if (topic.french) s.pack.content.fields.find { it.path?.topic == topic.id }?.let { field ->
                Link("Lernfeld · ${field.title}", !s.busy) { vm.openField(field.id) }
            }
            Heading("Wortschatz")
            OutlinedTextField(search,{ search = it },label = { Text("In diesem Thema suchen") },singleLine = true,
                modifier = Modifier.fillMaxWidth())
            if (displayed.isEmpty()) Hint("Keine Treffer.")
        }
        items(displayed,key = { it.word.id }) { r ->
            Panel {
                Label("A1.${r.band} · ${r.part}")
                Heading(r.word.target)
                if (topic.french && audio) Row {
                    TextButton(onClick = { speech?.speak(r.word.target,.68f) }) { Text("Langsam") }
                    TextButton(onClick = { speech?.speak(r.word.target,1f) }) { Text("Normal") }
                }
                progress[r.word.id]?.let { p ->
                    val due = if (p.dueDay <= s.today) "heute fällig" else "in ${p.dueDay - s.today} Tagen fällig"
                    Hint("${p.attempts} Versuche · ${p.errors} Fehler · $due")
                }
                Text((listOf(r.word.source)+r.entry.alternatives.orEmpty()).joinToString(" · "))
                r.entry.forms?.let { Hint("Formen · $it") }
                r.entry.synonyms?.let { Hint("Auch möglich · ${it.joinToString()}") }
                r.entry.antonyms?.let { Hint("Gegenteil · ${it.joinToString()}") }
                for (i in 0..1) {
                    if (!de.luma.grammar.ExerciseQuality.forLesson(topic.lesson).approvedExample(r,i)) continue
                    Text(r.sentence(i))
                    Hint(r.source(i))
                    if (audio) Row {
                        TextButton(onClick = { speech?.speak(r.sentence(i),if (topic.french) 1f else rate) }) { Text("Beispiel ${i+1} hören") }
                        if (topic.french) TextButton(onClick = { speech?.speak(r.sentence(i),.68f) }) { Text("Langsam") }
                    }
                }
            }
        }
    }
}
