package de.luma

import de.luma.course.*
import de.luma.data.English
import de.luma.domain.*
import de.luma.grammar.*
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class FrenchTest {
    private val pack = Packs["de-fr"]
    private val fields = pack.content.fields

    @Test fun packageIntegrityAndTranslations() {
        assertEquals(27,fields.size)
        assertEquals(108,fields.sumOf { it.words.size })
        assertEquals(54,pack.scenes.size)
        val pairs = fields.flatMap { it.words }.associate { it.term to it.translation }
        for ((term,meaning) in mapOf("gare" to "Bahnhof","pomme" to "Apfel","sœur" to "Schwester",
            "pain" to "Brot","eau" to "Wasser","midi" to "Mittag","train" to "Zug","chambre" to "Zimmer"))
            assertEquals(meaning,pairs[term])
        fields.forEach { f ->
            assertTrue(f.id.startsWith("fr-"))
            assertTrue(pack.scenes.any { it.id == "dialogue-de-fr-${f.scene}" })
            (f.tasks + f.assessment).filter { it.kind == TaskKind.GAP }.forEach {
                val text = it.context!!.replace("___",it.key)
                assertNull(text,FrenchGrammar.inspect(text))
            }
            f.words.forEach { assertNull(it.example,FrenchGrammar.inspect(it.example)) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            ContentValidator.validate(pack.content.copy(supplement = null))
        }
    }

    @Test fun generationAndAssessment() {
        val catalog = pack.trainer().playable()
        assertEquals(27,catalog.lessons.size)
        val engine = ExerciseEngine(catalog,Random(27))
        for (lesson in catalog.lessons) repeat(16) {
            val words = catalog.wordsFor(lesson.id)
            val questions = engine.generate(words,emptyMap(),1,true) +
                engine.generate(words,emptyMap(),1,true,speaking = true)
            assertEquals(Kind.entries.toSet(),questions.map { it.kind }.toSet())
            for (q in questions) {
                assertTrue(q.solution,q.evaluate(q.solution,q.pairs.associate { it.id to it.target }).values.all { it })
                assertFalse(q.solution.contains("{"))
                if (q.kind == Kind.ORDER) assertEquals(q.solution.split(" ").sorted(),q.options.sorted())
            }
        }
        assertEquals(54,English.catalog().playable().lessons.size)
    }

    @Test fun strictWritingAndFrenchGrammar() {
        assertEquals(true,FrenchGrammar.assess("J'habite à Lyon",listOf("J’habite à Lyon.")).correct)
        assertEquals(true,FrenchGrammar.assess("cafe\u0301",listOf("café")).correct)
        assertEquals(false,FrenchGrammar.assess("cafe",listOf("café")).correct)
        assertNull(FrenchGrammar.assess("I am",listOf("I'm")).correct)
        for ((text,id) in mapOf("Je suis pas ici" to "negation","la citron" to "genre","de le pain" to "partitif",
            "une soupe chaud" to "accord","je ai" to "elision","nous parle" to "present",
            "je mange pas" to "negation","les pomme" to "pluriel","tu est" to "etre","nous avez" to "avoir"))
            assertEquals(text,"fr-$id",FrenchGrammar.inspect(text)?.ruleId)
        for (topic in pack.topics) {
            val exam = GrammarExamEngine.create(20,false,topic.id,false,emptyMap(),1,Random(7),pack.id)
            exam.questions.forEach { q ->
                assertEquals(topic.id,q.topic.id)
                assertEquals(q.solution,true,q.grade(q.solution).correct)
                assertEquals(q.example.wrong,false,q.grade(q.example.wrong).correct)
            }
        }
    }

    @Test fun placementAndFinalAreSolvableAndUseFreshItems() {
        val content = pack.content
        val guide = Guide(content.revision,content.levels,content.plans,fields.map {
            Outline(it.id,it.level,it.chapter,it.title,it.goal,it.rule,it.scene,it.interest)
        })
        val state = CourseState(guide,emptyList(),null,null)
        repeat(30) { seed ->
            val engine = CourseEngine(state,1,seed = seed)
            for (mode in listOf(RunMode.PLACEMENT, RunMode.FINAL)) {
                var run = engine.build(mode,fields,audio = mode == RunMode.FINAL)
                assertEquals(if (mode == RunMode.FINAL) 12 else 6,run.cards.distinctBy { it.fieldId }.size)
                assertEquals(if (mode == RunMode.FINAL) 4 else 3,run.cards.distinctBy { it.question.skill }.size)
                while (!run.done) run = run.answer(run.current.question.key)
                assertEquals(100,run.percent)
            }
            val micro = engine.build(RunMode.MICRO,listOf(fields[seed%fields.size]),audio = false)
            assertEquals(3,micro.cards.size)
            assertTrue(micro.cards.none { it.question.skill == Skill.LISTEN })
        }
    }

    @Test fun everyBranchAndAlternatives() {
        pack.scenes.forEach { scene ->
            scene.turns.forEach { turn ->
                val context = DialogueContext(scene,turn,emptyList(),Difficulty.NORMAL)
                turn.choices.forEachIndexed { index,reply ->
                    val all = reply.phrases + pack.supplement.phrases.getValue(reply.intent!!)
                    all.forEach { input ->
                        assertEquals("${scene.id} / $input",index,RuleBasedDialogueEngine.evaluate(context,input).choice)
                    }
                }
            }
        }
        val scene = pack.scenes.first { it.id.endsWith("restaurant") }
        val start = Conversation(scene)
        for (phrase in listOf("Je voudrais de la soupe.","J’aimerais un potage, svp.","Une soupe, s'il vous plaît.",
            "Pour moi, le velouté !","Est-ce que je peux avoir la soupe du jour ?","Je prends un bol de soupe."))
            assertEquals(phrase,0,start.respond(phrase).exchanges.single().choice)
        for (text in listOf("Je ne veux pas de soupe","pas de salade","sans soupe","la soupe ou la salade","le train"))
            assertTrue(text,start.respond(text).unrated)
        assertTrue(start.respond("La salade").respond("Non merci").respond("De l’eau").complete)
        assertEquals("fr-genre",start.respond("Un soupe").issue?.ruleId)
    }
}
