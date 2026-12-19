package de.luma

import de.luma.course.*
import de.luma.domain.*
import de.luma.grammar.*
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class FrenchFieldTest {
    private val pack = Packs["de-fr"]
    private val data = pack.content
    private val fields = data.fields
    private val guide = Guide(data.revision,data.levels,data.plans,fields.map {
        Outline(it.id,it.level,it.chapter,it.title,it.goal,it.rule,it.scene,it.interest)
    })

    @Test fun allFieldPathsAndLessons() {
        assertEquals(27,fields.size)
        assertEquals(9,fields.groupBy { it.chapter }.size)
        assertEquals(54,fields.flatMap { it.path!!.scenes }.distinct().size)
        var tasks = 0
        var seed = 0
        for (f in fields) {
            val p = f.path!!
            val t = p.bank()
            assertTrue(t.french)
            assertEquals(4,p.steps.size)
            assertTrue(p.band in 1..4)
            assertTrue(p.scenes.all { name -> pack.scenes.any { it.id == "dialogue-de-fr-"+name } })
            val rows = FrenchA1.load(t)
            assertEquals(40,rows.size)
            for (step in 1..4) {
                val core = rows.filter { it.band == step }.map { it.word.id }
                assertEquals(10,core.size)
                for (n in listOf(5,8,15,18,20,25,30,35)) {
                    val audio = seed%2 == 0
                    val pace = Pace.entries[1+(seed/2)%4]
                    val round = p.practice(step,n,Random(seed++),emptyMap(),1,Adaptation(pace),
                        null,audio,TaskHistory())
                    val label = f.id+" / "+step+" / "+n
                    assertEquals(label,n,round.size)
                    assertEquals(label,n,round.distinctBy { it.fingerprint }.size)
                    assertTrue(label,round.all { it.info?.level == pace.ordinal })
                    val ids = round.filter { it.info?.repeatWord == true }.flatMap { it.terms() }.distinct()
                    assertTrue(label,ids.any { it in core })
                    if (n <= 18) assertTrue(label,ids.all { it in core })
                    assertTrue(label,audio || round.none { it.kind == Kind.LISTEN || it.info?.audio != null })
                    round.forEach { q ->
                        assertTrue(label,FrenchQuality.accepts(q))
                        assertTrue(label,q.evaluate(q.solution,q.pairs.associate { it.id to it.target }).values.all { it })
                        if (q.kind == Kind.CHOICE || q.kind == Kind.GAP) {
                            assertEquals(label,1,q.options.count { it == q.solution })
                            q.options.filterNot { it == q.solution }.forEach { wrong ->
                                assertFalse(label,q.evaluate(wrong).values.all { it })
                            }
                        }
                    }
                    tasks += round.size
                }
            }
        }
        println("Field lessons = $seed, exercises = $tasks")
    }

    @Test fun examAndReviewAfterResume() {
        for ((i,f) in fields.withIndex()) {
            val state = CourseState(guide,emptyList(),null,null)
            for (audio in listOf(false,true)) {
                var run = CourseEngine(state,1,seed=i).build(RunMode.FIELD_TEST,listOf(f),audio=audio)
                assertEquals(if (audio) 8 else 7,run.cards.size)
                assertEquals(4,run.cards.count { it.word != null })
                assertEquals(run.cards.size,run.cards.distinctBy { it.question.prompt to it.question.context }.size)
                assertEquals(run.cards.size,run.cards.distinctBy { it.progressKey }.size)
                while (!run.done) {
                    val c = run.current
                    assertEquals(c,c.checked())
                    val item = c.question
                    assertEquals(3,item.choices!!.distinct().size)
                    assertEquals(1,item.choices!!.count(c::matches))
                    run = run.answer(item.key)
                    assertFalse(run.showing)
                }
                assertEquals(100,run.percent)
            }
            val p = f.path!!
            val t = p.bank()
            val rows = FrenchA1.load(t)
            val progress = rows.take(9).associate { it.word.id to UserProgress(it.word.id,3,1,1,1) }
            val summary = f.progress(progress,emptyMap(),1)
            assertEquals(9,summary.due)
            assertEquals(9,summary.learned)
            assertEquals(3,summary.weak.size)
            val review = A1Generator(t,rows,Random(i)).generate(2,progress,Evidence(),1,false,15,reviewOnly=true)
            assertTrue(review.isNotEmpty())
            assertTrue(review.flatMap { it.terms() }.all { it in progress })
        }
    }

    @Test fun vocabularyAndDialogueChecks() {
        assertNull(FrenchGrammar.inspect("Le pantalon vous va ?"))
        assertNull(FrenchGrammar.inspect("Ce pull nous va."))
        assertNotNull(FrenchGrammar.inspect("Vous va à Paris."))
        val refs = listOf("rouge" to "rot","jupe" to "der Rock","prix" to "der Preis",
            "passer l’aspirateur" to "staubsaugen","au printemps" to "im Frühling","cheval" to "das Pferd",
            "omelette" to "das Omelett","faire la vaisselle" to "abwaschen","jouer aux échecs" to "Schach spielen",
            "lever la main" to "die Hand heben","serveur" to "Kellner","chargeur" to "das Ladegerät",
            "mal au dos" to "Rückenschmerzen","triste" to "traurig","en Italie" to "nach Italien")
        for ((field,pair) in fields.drop(12).zip(refs)) {
            assertTrue(field.id,field.words.any { it.term == pair.first && it.translation == pair.second })
            for (task in field.tasks+field.assessment) {
                val text = task.context?.replace("___",task.key) ?: task.key
                assertNull(text,FrenchGrammar.inspect(text))
            }
        }
        for (scene in pack.scenes.drop(14)) {
            for ((i,reply) in scene.opening.choices.withIndex()) {
                val phrases = pack.supplement.phrases.getValue(reply.intent!!)
                assertTrue(phrases.size >= 2)
                val response = Conversation(scene).respond(phrases.last())
                assertEquals(scene.branches[i],response.turn)
                assertTrue(response.respond("Oui.").complete)
                assertTrue(response.respond("Non, merci.").complete)
            }
            assertTrue(Conversation(scene).respond("Je ne sais pas du tout.").unrated)
        }
    }
}
