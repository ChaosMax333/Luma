package de.luma

import de.luma.course.*
import de.luma.data.English
import de.luma.data.dialogues
import de.luma.domain.*
import de.luma.grammar.*
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class GrammarQualityTest {
    private val reference = checkNotNull(javaClass.getResourceAsStream("/english-grammar-reference.tsv"))
        .bufferedReader().useLines { lines -> lines.map { it.split('\t') }.toList() }
    private val catalog = English.catalog()
    private fun task(solution: String) = Exercise(Kind.SENTENCE,catalog.words.first(),"Übersetze",solution)

    @Test fun independentMinimalPairsAndPoisonedKeys() {
        assertEquals(48,reference.distinct().size)
        val failures = mutableListOf<String>()
        for ((category,bad,good) in reference) {
            val finding = GrammarEngine.inspect(bad)
            if (finding?.category != Category.GRAMMAR || finding.correction != good ||
                !EnglishQuality.sound(good) || task(bad).assessment(bad)?.correct != null ||
                task(bad).evaluate(bad).values.single() || GrammarEngine.assess(bad,listOf(bad)).correct == true ||
                task(good).assessment(good)?.correct != true)
                failures += "$category $bad -> "+finding?.correction+" expected $good"
        }
        assertTrue(failures.joinToString("\n"),failures.isEmpty())
    }

    @Test fun variantsAndVerdicts() {
        for ((a,b) in listOf(
            "She does not drink tea." to "She doesn't drink tea.",
            "My favourite colour is blue." to "My favorite color is blue.",
            "I live in a flat." to "I live in an apartment.",
            "We play football at the weekend." to "We play soccer on the weekend.",
            "Yesterday I visited Mia." to "I visited Mia yesterday.",
            "I would like coffee." to "Could I have some coffee, please?",
            "He has a bike." to "He's got a bicycle."
        )) assertEquals(b,Verdict.CORRECT,task(a).assessment(b)!!.verdict)
        val q = task("She likes apples.")
        assertEquals(Verdict.UNDERSTOOD,q.assessment("She like apples.")!!.verdict)
        assertEquals(Verdict.INCORRECT,q.assessment("She likes pears.")!!.verdict)
        assertEquals(Verdict.UNKNOWN,q.assessment("What about tomorrow?")!!.verdict)
        assertTrue(EnglishQuality.sound("I am like you."))
        assertTrue(EnglishQuality.sound("Take the number five bus."))
        assertTrue(EnglishQuality.sound("I have a water bottle."))
        assertTrue(EnglishQuality.sound("She has a university degree."))
    }

    @Test fun mismatchedBilingualPairsAndUnknownSlotsCannotPass() {
        val w = catalog.words.first { it.target == "water" }
        val template = Frame("Sie trinken {w}","She drink {w}")
        assertFalse(EnglishQuality.compatible(w,template))
        val real = Exercise(Kind.SENTENCE,w,"Ich trinke Wasser.","I drink water")
        assertTrue(EnglishQuality.accepts(real))
        for (q in listOf(real.copy(solution="She like apples."),real.copy(solution="I eat water"),
            real.copy(prompt="Ich esse Brot."),real.copy(solution="I drink coffee"),
            real.copy(word=w.copy(target="bread")),real.copy(kind=Kind.ORDER,options=listOf("I","water")),
            real.copy(kind=Kind.GAP,prompt="Ich trinke Wasser.\n\nShe drink ____",solution="water",options=listOf("water","tea")))) {
            assertFalse(EnglishQuality.accepts(q))
            val safe = EnglishQuality.checked(q.copy(correction=true))
            assertTrue(safe.correction)
            assertEquals("water",safe.solution)
            assertTrue(EnglishQuality.accepts(safe))
        }
        val t = EnglishA1.topics.first { it.id == "verbs" }
        val rows = EnglishA1.load(t)
        val row = rows.first()
        val fake = row.copy(examples=listOf(Frame("Ich mag Brot","She like bread.")))
        assertEquals(Kind.WORD,A1Generator(t,rows).make(ActivityType.WRITE,fake,1,0).kind)
        val f = Packs[ORIGINAL].content.fields.first()
        val bad = f.tasks.first().copy(key="He have a dog.")
        assertEquals(f.tasks.first(),Card(f.id,f.title,bad).checked().question)
        assertThrows(IllegalArgumentException::class.java) {
            val pack = Packs[ORIGINAL].content
            ContentValidator.validate(pack.copy(fields=listOf(f.copy(tasks=listOf(bad)+f.tasks.drop(1)))+pack.fields.drop(1)))
        }
    }

    @Test fun onlyExplicitCorrectionMayShowAnIncorrectSentence() {
        for (topic in Library.topics) for (example in topic.examples) {
            val e = example.bind("Ben","London")
            if (e.source == null) continue
            val legacy = GrammarExercise(topic.id,e,Format.TENSE,listOf(e.sentence,e.wrong,e.source!!))
            val safe = EnglishQuality.checkedGrammar(legacy)
            assertEquals(listOf(e.sentence,e.source),safe.options)
            assertEquals(e.wrong,EnglishQuality.checkedGrammar(legacy.copy(format=Format.FIX,options=emptyList())).prompt)
        }
    }

    @Test fun orderConfirmationDoesNotMixIncompatibleAttributes() {
        val cafe = dialogues.first { it.id.endsWith("-cafe") }
        val context = DialogueContext(cafe,cafe.opening,emptyList(),Difficulty.NORMAL)
        for (input in listOf("A green coffee, please.","I'd like hot iced tea.","A small large tea, please.")) {
            val response = RuleBasedDialogueEngine.evaluate(context,input)
            assertNull(input,response.reaction)
            assertNull(input,response.choice)
        }
        assertEquals("One large iced green tea.",RuleBasedDialogueEngine.evaluate(context,"A large iced green tea, please.").reaction)
    }

    @Test fun everyA1ContextAndFormatHasItsOwnKey() {
        val keys = mutableSetOf<Triple<Kind,String,String>>()
        var seed = 10000
        val formats = mapOf(ActivityType.PICK to Kind.CHOICE,ActivityType.WORD to Kind.WORD,
            ActivityType.GAP to Kind.GAP,ActivityType.ORDER to Kind.ORDER,
            ActivityType.WRITE to Kind.SENTENCE,ActivityType.DICTATE to Kind.LISTEN)
        for (topic in EnglishA1.topics) {
            val rows = EnglishA1.load(topic)
            for (row in rows) for ((activity,kind) in formats) {
                val single = activity == ActivityType.PICK || activity == ActivityType.WORD
                for (i in 0..(if (single) 0 else 1)) {
                    val q = A1Generator(topic,rows,Random(seed++)).make(activity,row,row.band,i)
                    assertEquals(kind,q.kind)
                    assertTrue(EnglishQuality.accepts(q))
                    val rendered = if (kind == Kind.GAP) q.prompt.substringAfter("\n\n").replace("____",q.solution)
                        else q.solution
                    assertTrue(rendered,EnglishQuality.sound(rendered))
                    assertEquals(if (single) row.word.target else row.sentence(i),rendered)
                    assertEquals(if (single) row.word.source else row.source(i),q.prompt.substringBefore("\n\n"))
                    assertTrue(q.prompt,keys.add(Triple(kind,q.prompt,q.solution)))
                }
            }
        }
        assertEquals(10000,keys.size)
        assertEquals(20000,seed)
    }

    @Test fun tenThousandSeeds() {
        val bad = reference.map { it[1] }.toSet()
        val simple = setOf("like","read","wear","buy","see","drink","eat","count")
        val third = setOf("likes","reads","wears","buys","sees","drinks","eats","counts")
        val pack = Packs[ORIGINAL].content
        val guide = Guide(pack.revision,pack.levels,pack.plans,pack.fields.map {
            Outline(it.id,it.level,it.chapter,it.title,it.goal,it.rule,it.scene,it.interest)
        })
        val state = CourseState(guide,emptyList(),null,null)
        val stats = sortedMapOf<String,Int>()
        val distinct = mutableSetOf<Pair<String,String>>()
        fun verify(type: String,prompt: String,model: String) {
            assertFalse(model,model in bad)
            assertTrue(model,EnglishQuality.sound(model))
            assertFalse(model,Regex("""\b(?:[Ss]he|[Hh]e) (?:like|have|eat|go) |[Dd]oesn't likes\b|\ba (?:water|bread)[.!]?$""").containsMatchIn(model))
            stats[type] = (stats[type] ?: 0)+1
            distinct += prompt to model
        }
        for (seed in 0 until 10000) {
            val r = Random(seed)
            when {
                seed < 6000 -> {
                    val topic = EnglishA1.topics[seed/240]
                    val rows = EnglishA1.load(topic)
                    val w = rows.random(r)
                    val index = r.nextInt(2)
                    val type = listOf(ActivityType.GAP,ActivityType.WRITE,ActivityType.ORDER,ActivityType.DICTATE).random(r)
                    val q = A1Generator(topic,rows,r).make(type,w,w.band,index)
                    assertTrue(EnglishQuality.accepts(q))
                    val full = if (q.kind == Kind.GAP) q.prompt.substringAfter("\n\n").replace("____",q.solution) else q.solution
                    assertEquals(w.source(index),q.prompt.substringBefore("\n\n"))
                    assertEquals(w.word.id,w.sentence(index),full)
                    verify("A1",q.prompt,full)
                }
                seed < 8000 -> {
                    val lesson = catalog.lessons.random(r)
                    val queue = ExerciseEngine(catalog,r).generate(catalog.wordsFor(lesson.id),emptyMap(),1,true,count=7,
                        level=1+seed%4,expand=false)
                    assertTrue(queue.isNotEmpty())
                    for (q in queue) {
                        assertTrue(q.toString(),EnglishQuality.accepts(q))
                        val full = when (q.kind) {
                            Kind.GAP -> q.prompt.substringAfter("\n\n").replace("____",q.solution)
                            Kind.MATCH -> q.pairs.joinToString(", ") { it.target }
                            else -> if (q.reverse) q.word.target else q.solution
                        }
                        if (q.kind in setOf(Kind.SENTENCE,Kind.ORDER,Kind.GAP) &&
                            lesson.id.substringAfter("de-en-") in listOf("animals","drinks","city","food","fruit","veg","clothes","read")) {
                            val (subject,verb,noun) = full.split(" ")
                            assertTrue(full,when (subject) { "He","Mia" -> verb in third; "I","We" -> verb in simple; else -> false })
                            assertEquals(q.word.target,noun)
                        }
                        verify("Lernpfad",q.prompt,full)
                    }
                }
                seed < 9000 -> {
                    val id = Library.topics.random(r).id
                    val q = GrammarExerciseGenerator(r).generate(listOf(id)).single()
                    assertFalse(q.example.wrong in q.options)
                    assertTrue(q.format == Format.FIX || q.prompt != q.example.wrong)
                    assertEquals(true,q.grade(q.solution).correct)
                    verify("Grammatik",q.prompt,q.example.sentence)
                }
                else -> {
                    val f = pack.fields.random(r)
                    val run = CourseEngine(state,1,seed=seed).build(RunMode.FIELD,listOf(f))
                    for (card in run.cards) {
                        assertEquals(card,card.checked())
                        val q = card.question
                        verify("Academy",q.prompt,q.context?.replace("___",q.key) ?: q.key)
                    }
                }
            }
        }
        println("Grammar audit seeds=10000 generated=$stats total="+stats.values.sum()+" distinct="+distinct.size)
        assertTrue(stats.values.sum() >= 10000)
    }
}
