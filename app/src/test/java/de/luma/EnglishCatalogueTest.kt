package de.luma

import de.luma.course.*
import de.luma.data.*
import de.luma.domain.*
import de.luma.grammar.*
import java.io.File
import org.junit.Test
import org.junit.Assert.*

/** Source catalogue for bilingual review. Intentional errors have their own column. */
class EnglishCatalogueTest {
    @Test fun exportEnglish() {
        val file = File("build/reports/grammar/english-review.tsv")
        checkNotNull(file.parentFile).mkdirs()
        val counts = sortedMapOf<String,Int>()
        val suspect = mutableSetOf<String>()
        file.bufferedWriter().use { out ->
            out.appendLine("Bereich\tQuelle\tDeutsch / Aufgabe\tEnglisch\tLösung / Varianten\tFehlerbeispiel (nur Korrektur)\tFachprüfung\tKommentar\tWortart / Formen\tWeitere Auswahloptionen\tZusatz / Übersetzungsvarianten\tLückentext\tLückenlösung")
            fun row(area:String, id:String, de:String, en:String, key:String="", bad:String="", forms:String="", choices:List<String>?=null, extra:String="", gap:Pair<String,String>?=null) {
                val fields = listOf(area,id,de,en,key,bad,"offen","",forms,choices.orEmpty().joinToString(" | "),extra,
                    gap?.first.orEmpty(),gap?.second.orEmpty())
                out.appendLine(fields.joinToString("\t") { it.replace('\t',' ').replace('\n',' ') })
                counts[area] = counts.getOrDefault(area,0)+1
                for (line in listOf(en)+key.split(" | ")) {
                    if (line.isBlank()) continue
                    val issue = GrammarEngine.inspect(line) ?: continue
                    if (issue.category in setOf(Category.GRAMMAR,Category.SPELLING))
                        suspect.add("$area $id $line => "+issue.correction)
                }
            }
            val catalog = English.catalog()
            for (l in catalog.lessons) for (w in catalog.wordsFor(l.id)) {
                row("Lernpfad",w.id,w.source,w.target)
                for (f in catalog.frames(l,4)) {
                    assertTrue(f.toString(),EnglishQuality.compatible(w,f))
                    row("Satz",w.id,f.sourceFor(w),f.targetFor(w),gap=f.target.replace("{w}","____") to w.target)
                }
            }
            for (t in EnglishA1.topics) {
                val words = EnglishA1.load(t)
                val gen = A1Generator(t,words)
                for (w in words) {
                    row("A1-Wort",w.word.id,w.word.source,w.word.target,w.entry.synonyms.orEmpty().joinToString(" | "),
                        forms=listOfNotNull(w.part,w.entry.forms).joinToString(" · "),
                        extra=w.entry.alternatives.orEmpty().joinToString(" | "))
                    for (i in 0..1) {
                        val q = gen.make(ActivityType.WRITE,w,4,i)
                        if (q.kind != Kind.SENTENCE) suspect.add("Rejected " + w.sentence(i))
                        row("A1-Satz",w.word.id+"/$i",q.prompt,q.solution,q.info!!.alternatives.joinToString(" | "),
                            gap=checkNotNull(w.gap(i)))
                    }
                }
                row("A1-Text",t.id,t.question,t.passage,t.answer,choices=t.choices-t.answer,extra=t.reason)
                row("A1-Antwort",t.id,t.prompt,t.answers.first(),t.answers.drop(1).joinToString(" | "),choices=t.distractors)
            }
            for (t in Library.topics) for ((j,e) in t.examples.withIndex()) {
                val names = if ('@' in e.english) Library.names else listOf("")
                val cities = if ('#' in e.english) Library.cities else listOf("")
                for (name in names) for (city in cities) {
                    val r = e.bind(name,city)
                    val q = GrammarExercise(t.id,r,Format.FREE,emptyList())
                    assertEquals(q,EnglishQuality.checkedGrammar(q))
                    row("Grammatik",t.id+"/$j",r.german,r.sentence,r.source.orEmpty(),r.wrong,gap=r.render("___") to r.target)
                }
            }
            for (f in ContentValidator.bundled().fields) {
                for (w in f.words) row("Academy-Wort",f.id,w.translation,w.example,w.term,forms=listOfNotNull(w.pos,w.forms).joinToString(" · "))
                for (q in f.tasks+f.assessment) row("Academy",f.id+"/"+q.skill,q.prompt,
                    q.context?.replace("___",q.key) ?: q.key,q.key,choices=q.choices?.minus(q.key),extra=q.reason.orEmpty(),
                    gap=if (q.kind == TaskKind.GAP) checkNotNull(q.context) to q.key else null)
            }
            for (d in dialogues) for ((i,t) in d.turns.withIndex()) {
                val ref = d.id+"/$i"
                row("Dialogfrage",ref,t.translation,t.prompt)
                for (c in t.choices) {
                    row("Dialogbeispiel",ref,t.goal,c.example,c.phrases.drop(1).joinToString(" | "))
                    row("Dialogreaktion",ref,c.translation,c.reaction)
                }
            }
        }
        println("English inventory = $counts total="+counts.values.sum())
        assertTrue(suspect.take(40).joinToString("\n"),suspect.isEmpty())
    }
}
