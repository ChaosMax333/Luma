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
import de.luma.course.*
import de.luma.domain.A1Courses
import kotlinx.coroutines.delay

@Composable
fun CourseScreen(s: LearningState, vm: LearningViewModel, speech: Speech?) {
    val course = s.ger ?: return
    when (s.page) {
        Page.FIELD -> s.field?.let { FieldPage(s,vm,speech,it,course) }
        Page.DICTIONARY -> Dictionary(course,vm,speech,s.language)
        Page.COURSE_REPORT -> course.last?.let { CourseReport(s,it,vm) }
        else -> CoursePath(s,course,vm,speech?.ready == true)
    }
}

@Composable
private fun CoursePath(s: LearningState, course: CourseState, vm: LearningViewModel, audio: Boolean) {
    var band by rememberSaveable { mutableStateOf("A1") }
    var section by rememberSaveable { mutableIntStateOf(0) }
    var discard by rememberSaveable { mutableStateOf(false) }
    var goals by rememberSaveable { mutableStateOf(false) }
    val guide = course.guide
    val current = guide.levels.first { it.code == band }
    val fields = guide.fields.filter { it.level == band }
    val ready = course.active == null && !s.busy
    val due = course.profile.count { row -> row.dueDay <= s.today && (audio || row.skill != Skill.LISTEN) &&
        fields.any { it.id == row.fieldId } }
    val next = remember(course,s.today,s.grammar.progress,s.options.interests,band,audio) {
        CourseEngine(course,s.today,s.grammar.progress,s.options.interests).recommend(band,audio)
    }
    PageColumn {
        Title("${s.language}kurs", vm::back)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            guide.levels.forEach { level ->
                Choice(level.code, level == current, Modifier.weight(1f)) { band = level.code }
            }
        }
        Heading(current.title)
        if (fields.isEmpty()) {
            Hint("In Planung · Die Lernziele sind verfügbar. Für $band gibt es noch keinen spielbaren Kursabschnitt und keine Abschlussprüfung.")
            if (s.topics.any { it.level == band }) Link("Zur bisherigen Grammatikbibliothek") { vm.navigate(Page.GRAMMAR) }
        } else {
            val covered = fields.count { course.covered(it.id) == Skill.entries.size }
            Meter(covered.toFloat()/fields.size, motion = s.options.animate)
            Hint("$covered von ${fields.size} Lernzielen erreicht · Erster A1-Abschnitt")
            TextButton(onClick = { goals = !goals }) { Text(if (goals) "Ziele ausblenden" else "Kompetenzziele ansehen") }
        }
        if (goals || fields.isEmpty()) Panel {
            Label("Ziele für $band")
            Skill.entries.forEachIndexed { index, skill ->
                Text(skill.label, fontWeight = FontWeight.Bold)
                Hint(current.goals[index])
            }
        }
        if (fields.isEmpty()) return@PageColumn
        course.active?.let { run ->
            Panel(color = colors.primaryContainer) {
                Label("Gespeichert · ${run.mode.label}")
                Heading(run.current.title)
                Hint("${run.marks.size} von ${run.cards.size} bearbeitet")
                Action("Kurs fortsetzen",!s.busy,vm::resumeCourse)
                TextButton(onClick = { discard = true }) { Text("Kursrunde verwerfen") }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Pfad","Profil","Tests").forEachIndexed { i,label ->
                Choice(label,section == i,Modifier.weight(1f)) { section = i }
            }
        }
        if (!audio) Hint("Für Hörübungen brauchst du eine installierte Offline-Stimme für ${s.language} und aktivierte Sprachausgabe. Du kannst alle anderen Bereiche üben.")
        when (section) {
            0 -> {
                if (ready && next != null) Panel(color = colors.primaryContainer) {
                    Label(if (due > 0) "Fällig · $due Lernkarten" else "Nächste Etappe")
                    Heading(next.title)
                    Hint(next.goal)
                    if (due > 0) Action("Fälliges wiederholen") { vm.startCourse(RunMode.REVIEW,audio) }
                    else Action("Lernfeld öffnen") { vm.openField(next.id) }
                }
                Link("A1-Training · ${A1Courses.topics(s.course.target).size} Themen") { vm.openA1() }
                Link("Wörter nachschlagen") { vm.navigate(Page.DICTIONARY) }
                fields.groupBy { it.chapter }.entries.forEachIndexed { index, (chapter, list) ->
                    Label("Kapitel ${index+1} · $chapter")
                    list.forEach { f ->
                        val n = course.covered(f.id)
                        Surface(onClick = { vm.openField(f.id) },shape = round,enabled = !s.busy) {
                            Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(f.title,style = type.titleMedium,fontWeight = FontWeight.Bold)
                                Hint(f.goal)
                                s.pack.content.fields.firstOrNull { it.id == f.id }?.path?.let { plan ->
                                    val state = course.fieldRecords[f.id]
                                    val done = state?.completed?.size ?: 0
                                    Label("A1.${plan.band} · $done / 4 Lektionen")
                                    Meter(done / 4f,motion = s.options.animate)
                                }
                                Label(when(n) { 0 -> "Offen"; 6 -> "Ziel erreicht"; else -> "$n / 6 Bereiche" })
                            }
                        }
                    }
                    if (list.size == 3 && s.game.enabled) {
                        val earned = "stamp/${s.course.id}/$chapter" in s.data.badges
                        Link(if (earned) "✓ Kapitelchallenge wiederholen" else "Kapitelchallenge · 6 Aufgaben",ready) {
                            vm.startCourse(RunMode.CHAPTER,audio,chapter = chapter)
                        }
                        if (s.game.achievements) Hint(if (earned) "Passport · $chapter ✓" else "Ab vier richtigen Antworten erhältst du den Stempel.")
                    }
                }
                Hint("Ein Ziel zählt, wenn alle sechs Bereiche im Lernfeld zuletzt gelungen sind. Sprechen und Schreiben beruhen auf deiner Selbstkontrolle. Ohne Hörübung bleibt das Ziel offen.")
            }
            1 -> {
                Column {
                    val expanded = course.profile.filter { it.fieldId.startsWith(if (s.course.target == "fr") "fr-a1-" else "a1-") }
                    Heading("A1-Training")
                    Hint("${s.data.progress.count { it.key.startsWith("${s.course.id}-a1-") }} / ${A1Courses.total(s.course.target)} Ausdrücke geübt")
                    expanded.groupBy { it.skill }.forEach { (skill,rows) ->
                        val total = rows.sumOf { it.attempts }
                        Hint("${skill.label} · ${total-rows.sumOf { it.errors }} / $total gelungen")
                    }
                    Link("Schwerpunkte üben") { vm.openA1() }
                }
                Heading("Skilltree · ${s.language}")
                Skill.entries.forEach { skill ->
                    val branch = fields.groupBy { it.chapter }.map { (_,nodes) ->
                        nodes.count { node -> course.skillRows(node.id).any { it.skill == skill && it.stage > 0 } } to nodes.size
                    }
                    Label(skill.label)
                    Hint(branch.mapIndexed { i,(n,total) -> "K${i+1} · $n/$total" }.joinToString("  →  "))
                    val todo = fields.firstOrNull { f -> course.skillRows(f.id).none { it.skill == skill && it.stage > 0 } }
                    if (todo != null) Link("Nächstes Ziel · ${todo.title}") { vm.openField(todo.id) }
                }
                Heading("Deine Kompetenzen")
                Hint("Ergebnisse der abgeschlossenen Kursrunden. Eine Stärke zählt ab drei Versuchen und mindestens 80 % Erfolg. Fällige Karten kannst du erneut üben.")
                Skill.entries.forEach { skill ->
                    val rows = course.profile.filter { it.skill == skill }
                    val n = rows.sumOf { it.attempts }
                    val misses = rows.sumOf { it.errors }
                    val percent = (n-misses)*100 / n.coerceAtLeast(1)
                    val repeat = rows.count { it.dueDay <= s.today }
                    Panel {
                        Label(if (skill.personal) "${skill.label} · Selbstcheck" else skill.label)
                        Heading(when {
                            n == 0 -> "Noch offen"
                            n < 3 -> "Erste Versuche"
                            percent >= 80 -> "Stärke"
                            else -> "Weiter üben"
                        })
                        if (n > 0) {
                            Meter(percent/100f,motion = s.options.animate)
                            Hint("${n-misses} von $n gelungen · $repeat fällig")
                            rows.filter { it.errors > 0 }.maxByOrNull { it.errors }?.let { row ->
                                val name = guide.fields.find { it.id == row.fieldId }?.title
                                    ?: A1Courses.topics(s.course.target).find { it.story == row.fieldId }?.title.orEmpty()
                                Hint("Übungsschwerpunkt · $name (${row.errors}×)")
                            }
                        }
                        Action("${skill.label} üben",ready && (audio || skill != Skill.LISTEN)) {
                            vm.startCourse(RunMode.AREA,audio,skill)
                        }
                        if (skill == Skill.LISTEN) Link("Kurzdiktat", ready && audio) {
                            vm.startCourse(RunMode.DICTATION,true)
                        }
                    }
                }
                val rules = s.grammar.progress.values.filter { it.stage >= 6 }.mapNotNull { s.byRule[it.ruleId]?.title }
                Heading("Langfristig gefestigt")
                Hint("Regeln aus dem Grammatiktraining · " + rules.joinToString().ifEmpty { "noch keine" })
                Hint("Wörter im Training · ${s.data.progress.values.count { it.stage >= 6 }}")
                Hint("Kurswörter · " + course.profile.filter { it.skill == Skill.VOCAB && it.stage >= 6 && it.id.count { c -> c == '/' } == 2 }
                    .joinToString { it.id.substringAfterLast('/') }.ifEmpty { "noch keine" })
            }
            else -> {
                Heading("Interne Übungsprüfungen")
                if (course.active != null) Hint("Bitte schließe zuerst die gespeicherte Runde ab oder verwirf sie.")
                Hint("Zur Orientierung im ersten Abschnitt. Kein Zertifikat und kein Nachweis eines GER-Niveaus. Der Einstieg prüft Lesen, Grammatik und Wortschatz.")
                Action("A1-Einstiegstest",ready) { vm.startCourse(RunMode.PLACEMENT,false) }
                Link("A1-Abschnitt abschließen",ready && audio) { vm.startCourse(RunMode.FINAL,true) }
                Hint("Die Abschlussübung enthält ${guide.plans.final} Aufgaben in vier Bereichen mit Hörverständnis. Sprechen und Schreiben prüfst du separat selbst.")
                if (course.last != null) Link("Letzte Auswertung") { vm.navigate(Page.COURSE_REPORT) }
                if (s.course.target == "fr") Hint("Eigene Aufgaben zur Vorbereitung auf DELF A1. Die weiteren DELF-Stufen und DALF C1 sind in Planung.")
                Column {
                    Link("A1.4 · Alltagstest",ready) { vm.startEverydayTest(audio) }
                    Hint(if (audio) "Zwölf Fragen zu sechs Lese- und sechs Hörtexten."
                        else "Zwölf Lesetexte. Mit eingeschalteter Offline-Stimme kommen Hörtexte dazu.")
                }
                Label("Prüfungsverlauf · ${s.language}")
                if (course.reports.isEmpty()) Hint("Noch keine neuen Ergebnisse.")
                course.reports.take(12).forEach { r ->
                    val date = java.text.DateFormat.getDateInstance().format(java.util.Date(r.time))
                    val area = r.skill?.let { " · ${it.label}" + if (it.personal) " (Selbstcheck)" else "" }.orEmpty()
                    Text("$date · ${r.mode.label}$area · ${r.right}/${r.scored} gewertet" +
                        if (r.scored < r.total) " · ${r.total-r.scored} offen" else "")
                }
                Label("Einzelne Bereiche")
                Skill.entries.forEach { skill ->
                    Link(skill.label + if (skill.personal) " · Selbstcheck" else " · Test", ready && (audio || skill != Skill.LISTEN)) {
                        vm.startCourse(RunMode.CHECK,audio,skill)
                    }
                }
            }
        }
    }
    if (discard) AlertDialog(onDismissRequest = { discard = false },title = { Text("Kursrunde verwerfen?") },
        text = { Text("Nur die offene Kursrunde und ihr Entwurf gehen verloren.") },
        confirmButton = { TextButton(onClick = { discard = false; vm.discardCourse() }) { Text("Verwerfen") } },
        dismissButton = { TextButton(onClick = { discard = false }) { Text("Behalten") } })
}

@Composable
private fun FieldPage(s: LearningState, vm: LearningViewModel, speech: Speech?, f: Field, course: CourseState) {
    val audio = speech?.ready == true
    val ready = !s.busy && course.active == null
    DisposableEffect(speech) { onDispose { speech?.stop() } }
    PageColumn {
        Title(f.title,vm::back)
        Label("${f.level} · ${f.chapter}")
        Heading(f.goal)
        Panel(color = colors.primaryContainer) {
            Text(f.tip)
            listOfNotNull(f.alphabet, f.numbers).forEach { series ->
                if (f.alphabet != null) Text(series)
                if (audio) Link("Langsam anhören") { speech?.speak(series,.7f) }
            }
            Hint("Erledigt · " + course.skillRows(f.id).filter { it.stage > 0 }.map { it.skill.label }.distinct()
                .joinToString().ifEmpty { "noch kein Bereich" })
        }
        if (course.active != null) Hint("Deine gespeicherte Kursrunde kannst du im Kurspfad fortsetzen oder verwerfen.")
        if (!audio) Hint("Ohne lokale Stimme bleibt Hören offen.")
        Action("Lernfeld starten",ready) { vm.startCourse(RunMode.FIELD,audio,fieldId = f.id) }
        Link("Mikrolektion · 3 Aufgaben",ready) { vm.startCourse(RunMode.MICRO,audio,fieldId = f.id) }
        f.path?.let { FieldSteps(s,vm,f,it,course,audio) }
        Heading(if (f.path == null) "Wortschatz" else "Wörter aus der Einführung")
        f.words.forEach { WordPanel(it,speech) }
        if (f.path != null) return@PageColumn
        Heading("Vertiefen")
        Link(s.byRule.getValue(f.rule).title) { vm.navigate(Page.TOPIC,f.rule) }
        s.scenes.find { it.id == "dialogue-${s.course.id}-${f.scene}" }?.let { scene ->
            Link("Dialog · ${scene.title}") { vm.startDialogue(scene) }
            Hint("Die Rollenspiele verstehen bekannte Absichten in vorgegebenen Situationen. Ungewöhnliche Formulierungen können Rückfragen auslösen.")
        }
    }
}

@Composable
private fun WordPanel(entry: de.luma.course.Entry, speech: Speech?) {
    Panel {
        Label(entry.pos)
        Heading(entry.term)
        Text(entry.translation)
        entry.gender?.let { Hint("$it · Artikel ${entry.article} · Plural ${entry.plural}") }
        entry.conjugations?.let { forms ->
            Hint("Präsens · " + listOf("je","tu","il","nous","vous","ils").zip(forms).joinToString(" · ") { (p,v) ->
                if (p == "je" && (v.first() in "aeioué" || v.startsWith("habit"))) "j’$v" else "$p $v"
            })
        }
        listOfNotNull(entry.forms,entry.variant,entry.usage,entry.collocation,
            entry.synonyms?.let { "Ähnlich · " + it.joinToString() },
            entry.antonyms?.let { "Gegenteil · " + it.joinToString() }).forEach { Hint(it) }
        Text(entry.example)
        if (speech?.ready == true) Row {
            TextButton(onClick = { speech.speak(entry.term) }) { Text("Wort hören") }
            TextButton(onClick = { speech.speak(entry.example) }) { Text("Satz hören") }
        }
    }
}

@Composable
private fun Dictionary(course: CourseState, vm: LearningViewModel, speech: Speech?, language: String) {
    var term by rememberSaveable { mutableStateOf("") }
    val rows by produceState(emptyList<Pair<String,de.luma.course.Entry>>(),term) {
        delay(150)
        value = vm.dictionary(term)
    }
    DisposableEffect(speech) { onDispose { speech?.stop() } }
    Column(Modifier.fillMaxSize().padding(18.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Title("Kurswörter",vm::back)
        OutlinedTextField(term,{ term = it },singleLine = true,label = { Text("Wortanfang · Deutsch oder $language") },modifier = Modifier.fillMaxWidth())
        Hint(if (rows.isEmpty()) "Keine Treffer" else "Bis zu 40 Treffer · A1")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(rows) { (id,entry) ->
                Hint(course.guide.fields.first { it.id == id }.title)
                WordPanel(entry,speech)
            }
        }
    }
}

@Composable
private fun FieldSteps(s: LearningState, vm: LearningViewModel, field: Field, plan: FieldPlan,
                       course: CourseState, audio: Boolean) {
    val progress = remember(field,s.data.progress,s.grammar.progress,s.today) {
        field.progress(s.data.progress,s.grammar.progress,s.today)
    }
    val record = course.fieldRecords[field.id] ?: FieldRecord(field.id)
    val weak = s.data.adaptive.topics[plan.topic]?.let { stats ->
        Skill.entries.filter { stats.need(it) > 0 }.sortedByDescending { stats.need(it) }.map { it.label }
    }.orEmpty()
    val scenes = remember(s.pack,plan) { plan.scenes.map { id ->
        s.pack.scenes.first { it.id == "dialogue-${s.pack.id}-$id" }
    } }
    Panel {
        Label("A1.${plan.band} · ${record.completed.size} von 4 Lektionen")
        Meter(record.completed.size / 4f,motion = s.options.animate)
        Text("${progress.learned} / 40 Ausdrücke gelernt · ${progress.due} fällig")
        Hint("${progress.mastered} / ${progress.rules.size} Grammatikregeln gefestigt")
        val needs = weak + progress.weak
        Hint(if (needs.isEmpty()) "Noch keine bekannten Schwächen" else "Weiter üben · " + needs.joinToString())
        if (record.total == 0) Hint("Lernfeldprüfung noch offen") else {
            Label("Letzte Prüfung · ${record.right} / ${record.scored} richtig")
            if (record.total > record.scored) Hint("${record.total-record.scored} übersprungen")
        }
    }
    Heading("Schritt für Schritt")
    Hint("Je zehn Kernausdrücke. Die Länge richtet sich nach deinen Einstellungen. Für kurze Runden kannst du jede Lektion mehrmals aufrufen.")
    plan.steps.forEachIndexed { index, name ->
        val step = index + 1
        val label = (if (step in record.completed) "✓ " else "") + "$step · $name"
        Link(label,!s.busy) { vm.startA1(plan.topic,audio,fieldStep = step) }
    }
    Link("Alle 40 Ausdrücke und Hörbeispiele",!s.busy) { vm.openA1(plan.topic) }
    Link("Wiederholungslektion",!s.busy && progress.attempted >= 3) {
        vm.startA1(plan.topic,audio,review = true)
    }
    if (progress.attempted < 3) Hint("Die Wiederholung beginnt nach drei geübten Ausdrücken.")
    Label("Grammatik und Merkzettel")
    progress.rules.forEach { id ->
        Link(s.byRule.getValue(id).title) { vm.navigate(Page.TOPIC,id) }
    }
    Heading("Im Gespräch")
    scenes.forEach { scene ->
        val done = if (scene.id in s.finishedScenes) "✓ " else ""
        Link(done+scene.title,!s.busy) { vm.startDialogue(scene) }
    }
    Hint("Sprich oder schreibe frei. Bei unklarer Absicht fragt Luma nach.")
    Action("Lernfeldprüfung",!s.busy && course.active == null) {
        vm.startCourse(RunMode.FIELD_TEST,audio,fieldId = field.id)
    }
}

