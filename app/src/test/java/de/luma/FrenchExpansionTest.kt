package de.luma

import de.luma.course.*
import de.luma.domain.*
import de.luma.grammar.*
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class FrenchExpansionTest {
    private val pack = Packs["de-fr"]
    private val topics = FrenchA1.topics
    @Test fun independentFrenchPairs() {
        assertEquals(FrenchGrammar.canonical("Lina répond « Peut-être »."),
            FrenchGrammar.canonical("Lina répond peut-être"))
        assertNull(FrenchGrammar.inspect("Je voudrais une livre de fraises."))
        assertNull(FrenchGrammar.inspect("Je voudrais un livre."))
        for ((bad,good) in listOf(
            "Je suis un femme." to "Je suis une femme.",
            "Elle être contente." to "Elle est contente.",
            "Les pomme sont rouge." to "Les pommes sont rouges.",
            "Je aime le café." to "J’aime le café.",
            "Elle est content." to "Elle est contente.",
            "Nous prends le bus." to "Nous prenons le bus.",
            "Tu parle français." to "Tu parles français.",
            "Je mange pas." to "Je ne mange pas.",
            "Il a une chien." to "Il a un chien.",
            "Les robes sont vert." to "Les robes sont vertes.",
            "Je vois le ici." to "Je le vois ici.",
            "Ma amie est ici." to "Mon amie est ici.",
            "Je vais prends le bus." to "Je vais prendre le bus.",
            "Je vois les cheval." to "Je vois les chevaux."
        )) {
            assertEquals(bad,FrenchGrammar.canonical(good),FrenchGrammar.inspect(bad)?.correction?.let(FrenchGrammar::canonical))
            assertNull(good,FrenchGrammar.inspect(good))
            assertNotEquals(true,FrenchGrammar.assess(bad,listOf(bad)).correct)
        }
    }

    @Test fun fallbackAndDeepFocus() {
        val t = topics.first { it.id == "fr-marche" }
        val rows = FrenchA1.load(t)
        val gen = A1Generator(t,rows,Random(55))
        val q = gen.make(ActivityType.WRITE,rows.first(),3,0)
        for (invalid in listOf(q.copy(prompt="Ich esse einen Kuchen."),q.copy(solution="Je lave le pomme."),
            q.copy(solution="Je lave la voiture."),q.copy(info=q.info!!.copy(alternatives=listOf("Je suis un femme."))))) {
            assertFalse(FrenchQuality.accepts(invalid))
            val safe = ExerciseQuality.checked(invalid)
            assertEquals(Kind.WORD,safe.kind)
            assertEquals(q.word.target,safe.solution)
            assertTrue(FrenchQuality.accepts(safe))
        }
        val seen = mutableSetOf<String>()
        var history = TaskHistory()
        repeat(12) {
            val block = gen.generate(3,emptyMap(),Evidence(),1,true,5,history=history)
            assertEquals(5,block.size)
            block.forEach { assertTrue(seen.add(it.fingerprint)) }
            history = TaskHistory(seen.toSet(),emptySet(),block.last())
        }
        assertEquals(60,seen.size)
    }

    @Test fun freeResponsesAndConversation() {
        val t = topics.first { it.id=="fr-repas" }
        val rows = FrenchA1.load(t)
        val q = A1Generator(t,rows).make(ActivityType.REPLY,rows.first(),4,0)
        val scene = pack.scenes.single { it.id.endsWith("-cafe") }
        val context = DialogueContext(scene,scene.opening,emptyList(),Difficulty.NORMAL)
        for (text in listOf("Je voudrais un café, s'il vous plaît.","Un café, s’il vous plaît.",
            "Est-ce que je peux avoir un café, s'il vous plaît ?","Puis-je avoir un café, s'il vous plaît ?",
            "Jʼaimerais un café, merci !","Un expresso, svp.")) {
            assertEquals(text,Verdict.CORRECT,q.assessment(text)?.verdict)
            assertEquals(text,0,RuleBasedDialogueEngine.evaluate(context,text).choice)
        }
        assertEquals(Verdict.UNDERSTOOD,q.assessment("Une café, s’il vous plaît.")?.verdict)
        assertEquals(Verdict.UNDERSTOOD,q.assessment("Un cafe, s'il vous plaît.")?.verdict)
        assertEquals(Verdict.INCORRECT,q.assessment("Un thé, s’il vous plaît.")?.verdict)
        assertEquals(Verdict.INCORRECT,q.assessment("Je ne veux pas de café.")?.verdict)
        assertEquals(Verdict.UNKNOWN,q.assessment("Il neige.")?.verdict)
        assertFalse(FrenchGrammar.assess("ou",listOf("où")).correct == true)
        for (no in listOf("Je ne veux pas de café","du café ou du thé","sans café","pas de café","il pleut"))
            assertNull(no,RuleBasedDialogueEngine.evaluate(context,no).choice)
    }

    @Test fun morphologyMatchesVocabulary() {
        val entries = topics.flatMap { FrenchA1.load(it) }.map { it.entry }
        assertEquals(1200,entries.map { FrenchGrammar.canonical(it.lemma ?: it.term) }.distinct().size)
        val expected = entries.filter { it.lemma != null }.map { e ->
            (listOf(e.lemma) + (e.conjugations ?: listOf(e.article,e.plural,e.gender))).joinToString("\t")
        }
        val index = requireNotNull(javaClass.getResourceAsStream("/fr-a1/forms-v1.tsv"))
            .bufferedReader().use { it.readLines() }
        assertEquals(expected.sorted(),index.sorted())
    }

    @Test fun auditFrenchBankAndExport() {
        val words = mutableSetOf<String>()
        val sentences = mutableSetOf<String>()
        val issues = mutableSetOf<String>()
        val file = File("build/reports/grammar/french-review.tsv")
        file.parentFile?.mkdirs()
        fun inspect(s: String) {
            val issue = FrenchGrammar.inspect(s)
            if (issue != null) issues.add(s+" -> "+issue.correction)
        }
        file.bufferedWriter().use { out ->
            out.appendLine("Thema\tStufe\tWortart\tDeutsch\tFranzösisch\tGrundform\tArtikel\tGenus\tPlural\tFormen\tAlternativen\tBeispiel 1\tDeutsch 1\tBeispiel 2\tDeutsch 2\tFachprüfung")
            for (topic in topics) {
                val rows = FrenchA1.load(topic)
                assertEquals(40,rows.size)
                assertTrue(pack.scenes.any { it.id == "dialogue-de-fr-"+topic.scene })
                val generator = A1Generator(topic,rows,Random(9))
                for (w in rows) {
                    val e = w.entry
                    assertTrue(e.term,words.add(FrenchGrammar.canonical(e.term)))
                    assertEquals(2,w.examples.size)
                    assertTrue(w.band in 1..4)
                    assertTrue(w.part.isNotBlank())
                    if (w.part=="Verb") assertEquals(6,e.conjugations?.size)
                    if (w.part=="Nomen") assertFalse(e.plural.isNullOrBlank() || e.article.isNullOrBlank() || e.gender.isNullOrBlank())
                    out.appendLine(listOf(topic.title,"A1."+w.band,w.part,e.german,e.term,e.lemma ?: e.term,
                        e.article.orEmpty(),e.gender.orEmpty(),e.plural.orEmpty(),e.forms.orEmpty(),e.synonyms.orEmpty().joinToString(),
                        w.sentence(0),w.source(0),w.sentence(1),w.source(1),"offen").joinToString("\t"))
                    inspect(e.term)
                    for (i in 0..1) {
                        val full = w.sentence(i)
                        sentences.add(full)
                        inspect(full)
                        w.variants(i).forEach(::inspect)
                        if (!FrenchGrammar.compatible(w,i)) issues += "slot: $full"
                        if (w.source(i).any { it in "+#%*{}" }) issues += w.source(i)
                        for ((type,kind) in listOf(ActivityType.GAP to Kind.GAP,ActivityType.WRITE to Kind.SENTENCE,
                            ActivityType.ORDER to Kind.ORDER,ActivityType.DICTATE to Kind.LISTEN)) {
                            val q = generator.make(type,w,w.band,i)
                            if (q.kind != kind || !FrenchQuality.accepts(q)) issues += "fallback: $full"
                            if (kind == Kind.GAP && q.prompt.substringAfter("\n\n").replace("____",q.solution)!=full) issues += "gap: $full"
                            if (kind == Kind.SENTENCE) for (a in w.variants(i)+full)
                                if (q.assessment(a)?.verdict != Verdict.CORRECT) issues += "answer: $a"
                        }
                    }
                }
                (topic.answers+topic.distractors+topic.choices+topic.passage).forEach(::inspect)
                for (type in listOf(ActivityType.REPLY,ActivityType.GUIDED,ActivityType.READ,ActivityType.HEAR,ActivityType.FORM,ActivityType.FIX)) {
                    val q = generator.make(type,rows.first(),4,0)
                    if (q.kind == Kind.WORD || !FrenchQuality.accepts(q)) issues += "special "+topic.id+" "+type
                    if (type==ActivityType.REPLY) topic.answers.forEach {
                        if (q.assessment(it)?.verdict != Verdict.CORRECT) issues += "reply: $it"
                    }
                }
            }
        }
        for (d in pack.scenes) for (t in d.turns) {
            inspect(t.prompt)
            t.choices.forEach { inspect(it.example);inspect(it.reaction) }
        }
        for (f in pack.content.fields) for (q in f.tasks+f.assessment) {
            inspect(q.context?.replace("___",q.key) ?: q.key)
        }
        for (l in pack.trainer().lessons) {
            val catalog = pack.trainer()
            for (w in catalog.wordsFor(l.id)) for (frame in catalog.frames(l,4)) inspect(frame.targetFor(w))
        }
        println("French inventory = "+words.size+" unique terms, "+sentences.size+" distinct contexts")
        assertEquals(1200,words.size)
        assertEquals(2400,sentences.size)
        assertTrue(issues.take(80).joinToString("\n"),issues.isEmpty())
    }

    @Test fun speakingRoundsAndWrittenFallback() {
        for ((i,topic) in topics.withIndex()) {
            val rows = FrenchA1.load(topic)
            for (level in 1..4) {
                val qs = A1Generator(topic,rows,Random(4*i+level)).generate(level,emptyMap(),
                    Evidence(),1,false,6,speaking = true)
                assertEquals(topic.id,6,qs.distinctBy { it.fingerprint }.size)
                assertTrue(qs.any { it.solution == it.word.target })
                assertTrue(qs.any { it.solution != it.word.target })
                for (q in qs) {
                    assertTrue(FrenchQuality.accepts(q))
                    assertEquals(Kind.SPEAK,q.kind)
                    assertEquals(Skill.SPEAK,q.info?.skill)
                    val written = q.written()
                    assertEquals(Skill.WRITE,written.info?.skill)
                    assertTrue(FrenchQuality.accepts(written))
                    assertTrue(written.evaluate(q.solution).values.all { it })
                }
            }
        }
    }

    @Test fun generatedLessons() {
        var count = 0
        val formats = mutableSetOf<Kind>()
        for ((i,topic) in topics.withIndex()) {
            val rows = FrenchA1.load(topic)
            repeat(48) { n ->
                val seed=i*48+n
                val size=listOf(5,8,15,20,25,35)[n/8]
                val level=n%4+1
                val audio=n%8<4
                val qs=A1Generator(topic,rows,Random(seed)).generate(level,emptyMap(),Evidence(),1,audio,size)
                val label = topic.id+" seed="+seed
                assertEquals(label,size,qs.size)
                assertEquals(label,size,qs.distinctBy { it.fingerprint }.size)
                assertTrue(label,qs.all { it.info?.level == level && it.word.lessonId == topic.lesson })
                assertTrue(label,audio || qs.none { it.kind==Kind.LISTEN || it.info?.audio!=null })
                for (q in qs) {
                    assertTrue(label+q,FrenchQuality.accepts(q))
                    assertTrue(label+q,q.evaluate(q.solution,q.pairs.associate { it.id to it.target }).values.all { it })
                    formats.add(q.kind)
                }
                count+=qs.size
            }
        }
        println("French lessons = "+topics.size*48+", tasks = "+count+", formats = "+formats)
        assertTrue(count>=10000)
    }
}
