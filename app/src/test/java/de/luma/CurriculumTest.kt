package de.luma

import de.luma.course.*
import de.luma.data.dialogues
import de.luma.domain.*
import de.luma.grammar.GrammarEngine
import org.junit.Assert.*
import org.junit.Test

class CurriculumTest {
    private val pack = ContentValidator.bundled()
    private val fields = pack.fields
    private val guide = Guide(pack.revision,pack.levels,pack.plans,fields.map {
        Outline(it.id,it.level,it.chapter,it.title,it.goal,it.rule,it.scene,it.interest)
    })
    private val empty = CourseState(guide,emptyList(),null,null)

    @Test fun goalsAndExamples() {
        assertEquals(30,pack.levels.sumOf { it.goals.size })
        assertEquals(12,fields.size)
        assertEquals(48,fields.sumOf { it.words.size })
        assertEquals(4,fields.map { it.chapter }.distinct().size)
        for (f in fields) {
            assertEquals("A1",f.level)
            f.tasks.filter { it.kind == TaskKind.GAP }.forEach {
                val completed = it.context!!.replace("___",it.key)
                assertNull(completed,GrammarEngine.inspect(completed))
            }
        }
    }

    @Test fun rejectInvalidPackages() {
        val first = fields.first()
        fun broken(field: Field) = pack.copy(fields = listOf(field) + fields.drop(1))
        fun invalid(content: Content) = assertThrows(IllegalArgumentException::class.java) {
            ContentValidator.parse(json.toJson(content))
        }
        invalid(pack.copy(schema = 2))
        invalid(pack.copy(license = ""))
        invalid(pack.copy(fields = fields + first))
        invalid(broken(first.copy(scene = "missing")))
        invalid(broken(first.copy(rule = "missing")))
        invalid(broken(first.copy(tasks = first.tasks.dropLast(1))))
        invalid(broken(first.copy(words = first.words + first.words.first())))
        invalid(broken(first.copy(assessment = first.assessment.copy(key = "not in choices"))))
        invalid(broken(first.copy(assessment = first.assessment.copy(choices = listOf("Tim","tim!","Tom")))))
        assertThrows(IllegalArgumentException::class.java) { ContentValidator.parse("{}") }
    }

    @Test fun variedSeedsStaySolvable() {
        var count = 0
        val formats = mutableSetOf<TaskKind>()
        repeat(250) { seed ->
            val engine = CourseEngine(empty,42,seed = seed)
            val runs = listOf(engine.build(RunMode.FIELD,listOf(fields[seed % fields.size])),
                engine.build(RunMode.FINAL,fields),engine.build(RunMode.PLACEMENT,fields,audio = false),
                engine.build(RunMode.AREA,fields,Skill.VOCAB))
            assertEquals(12,runs[1].cards.size)
            assertEquals(6,runs[2].cards.size)
            assertFalse(runs[2].cards.any { it.question.skill == Skill.LISTEN })
            runs.forEach { initial ->
                assertEquals(initial.cards.size,initial.cards.map { it.progressKey }.distinct().size)
                var run = initial
                for (card in run.cards) {
                    val q = card.question
                    formats += q.kind
                    if (!q.skill.personal) {
                        assertEquals(3,q.choices!!.distinct().size)
                        assertEquals(1,q.choices.count { card.matches(it) })
                    }
                    run = run.answer(q.key,listOf(true,true))
                    assertEquals(!initial.mode.test,run.showing)
                    if (run.showing) run = run.copy(showing = false)
                    count++
                }
                assertTrue(run.done)
                assertEquals(100,run.percent)
                if (run.mode == RunMode.PLACEMENT) assertEquals(0,run.xp)
            }
        }
        assertEquals(6750,count)
        assertEquals(TaskKind.entries.toSet() - TaskKind.DICTATION, formats)
    }

    @Test fun profileAdaptsToSpacingPersonalInterestsAndErrors() {
        val miss = Competence("time/READ","time",Skill.READ).review(false,25,1,"TEXT")
        val audio = Competence("family/LISTEN","family",Skill.LISTEN).review(true,25,1,"AUDIO")
        assertEquals(26L,audio.dueDay)
        assertEquals(1,audio.review(true,25,2,"AUDIO").stage)
        assertEquals(29L,audio.review(true,26,3,"AUDIO").dueDay)
        val state = empty.copy(profile = listOf(miss,audio))
        val engine = CourseEngine(state,25,interests = Interest.FOOD.bit)
        assertEquals("time",engine.recommend("A1")!!.id)
        assertEquals("FOOD",CourseEngine(empty,25,interests = Interest.FOOD.bit).recommend("A1")!!.interest)
        assertNull(engine.recommend("B2"))
        assertEquals(miss.id,engine.build(RunMode.REVIEW,fields).cards.single().progressKey)
        val dictation = CourseEngine(state,26).build(RunMode.AREA,fields,Skill.LISTEN).current
        assertEquals(TaskKind.DICTATION,dictation.question.kind)
        assertTrue(dictation.matches(dictation.question.key.uppercase()))
        assertFalse(dictation.matches("a completely different sentence"))
        assertEquals(1,state.covered("family"))
    }

    @Test fun selfChecksAndSkippedAudioCannotInflateTestScores() {
        val engine = CourseEngine(empty,25)
        val self = engine.build(RunMode.CHECK,fields,Skill.WRITE)
        assertThrows(IllegalArgumentException::class.java) { self.answer("",listOf(true,true)) }
        val next = self.answer("My example.",listOf(true,false))
        assertEquals("",next.marks.single().input)
        assertEquals(false,next.marks.single().ok)
        assertNull(next.percent)
        assertEquals(0,next.xp)
        val skip = engine.build(RunMode.CHECK,fields,Skill.LISTEN).answer("",skip = true)
        assertNull(skip.percent)
        assertEquals(0,skip.xp)
        var test = engine.build(RunMode.PLACEMENT,fields,audio = false)
        while (!test.done) {
            val q = test.current.question
            test = test.answer(q.choices!!.first { it != q.key })
        }
        assertTrue(test.placement().contains("ersten Kontakten"))
        assertEquals(0,test.percent)
        assertTrue(test.mistakes.isNotEmpty())
    }

    @Test fun sixAreasAndOptionalAudio() {
        val engine = CourseEngine(empty,10)
        for (skill in Skill.entries) {
            for (mode in listOf(RunMode.AREA, RunMode.CHECK)) {
                val run = engine.build(mode,fields,skill)
                assertEquals(if (mode == RunMode.AREA) 3 else 6, run.cards.size)
                assertTrue(run.cards.all { it.question.skill == skill })
            }
        }
        val silent = engine.build(RunMode.FIELD,fields.take(1),audio = false)
        assertEquals(5,silent.cards.size)
        assertFalse(silent.cards.any { it.question.skill == Skill.LISTEN })
        assertThrows(IllegalArgumentException::class.java) { engine.build(RunMode.FINAL,fields,audio = false) }
        val dictation = engine.build(RunMode.DICTATION,fields)
        assertTrue(dictation.cards.all { it.question.kind == TaskKind.DICTATION })
        val word = fields.first().words.first().term
        val old = UserProgress(word, attempts = 3, errors = 2, dueDay = 9)
        val priority = CourseEngine(empty,10,vocabulary = mapOf(word to old))
        assertEquals(word,priority.build(RunMode.AREA,fields,Skill.VOCAB).current.word)
    }

    @Test fun originIntentsAcceptVariantsButRespectNegation() {
        val opening = Conversation(dialogues.first { it.id.endsWith("-hello") })
        val reply = opening.respond("Hi, I from Germany.")
        assertEquals(0,reply.exchanges.single().choice)
        assertEquals("be",reply.issue?.ruleId)
        assertEquals(1,opening.respond("I come from Canada originally.").exchanges.single().choice)
        assertTrue(opening.respond("I am not from Germany.").retry)
    }
}
