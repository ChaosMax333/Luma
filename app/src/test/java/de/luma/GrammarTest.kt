package de.luma

import de.luma.grammar.*
import de.luma.domain.*
import de.luma.data.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class GrammarTest {
    @Test fun correctionsUseRealOffsetsAndKnownTopics() {
        val fixtures = listOf(
            "She work in a restaurant." to "She works in a restaurant.",
            "He go to school." to "He goes to school.",
            "I coffee like." to "I like coffee.",
            "Where the station is?" to "Where is the station?",
            "She is teacher." to "She is a teacher.",
            "I have a apple." to "I have an apple.",
            "I have two childs." to "I have two children.",
            "They have two dog." to "They have two dogs.",
            "She has went home." to "She has gone home.",
            "I go home yesterday." to "I went home yesterday.",
            "Him likes tea." to "He likes tea.",
            "She working now." to "She is working now.",
            "She don't like tea." to "She does not like tea.",
            "I didn't went." to "I didn't go.",
            "I would likes coffee." to "I would like coffee.",
            "He can swims." to "He can swim."
        )
        for ((bad, good) in fixtures) {
            val result = GrammarEngine.assess(bad, listOf(good))
            assertEquals(bad, false, result.correct)
            val e = checkNotNull(result.issue) { bad }
            assertEquals(bad, good, e.correction)
            assertTrue(bad, e.start in bad.indices && e.end in e.start+1..bad.length)
            assertTrue(e.ruleId in Library.byId)
            assertEquals(Category.GRAMMAR, e.category)
        }
        val e = GrammarEngine.inspect(fixtures.first().first)!!
        assertEquals("work", fixtures.first().first.substring(e.start, e.end))
    }

    @Test fun alternativesStylePunctuationAndAbstention() {
        for ((variant, key) in listOf(
            "I’d like a coffee, please." to "I would like a coffee.",
            "Could I have an apple?" to "Can I have an apple?",
            "Yesterday, Mia played tennis." to "Mia played tennis yesterday.",
            "Ben doesn't play tennis." to "Ben does not play tennis.",
            "Mia's reading a book right now." to "Mia is reading a book.",
            "Ben's written a letter." to "Ben has written a letter.",
            "Sam’ll call me tomorrow." to "Sam will call me tomorrow.",
            "Mia has got a bicycle." to "Mia has a bike."
        )) assertEquals(variant, true, GrammarEngine.assess(variant, listOf(key)).correct)
        val style = GrammarEngine.assess("I want tea.", listOf("I want tea."))
        assertEquals(true, style.correct)
        assertEquals(Category.STYLE, style.issue?.category)
        val question = GrammarEngine.assess("Do you like it", listOf("Do you like it?"))
        assertEquals(true, question.correct)
        assertEquals(Category.PUNCTUATION, question.issue?.category)
        assertEquals(Category.SPELLING, GrammarEngine.inspect("My freind is here.")?.category)
        assertNull(GrammarEngine.assess("The service here is splendid.", listOf("I like it.")).correct)
        assertNull(GrammarEngine.assess("Coffee or tea?", listOf("Coffee")).correct)
        val q = Exercise(Kind.SENTENCE, English.catalog().words.first(), "Ich hätte gern Kaffee", "I would like coffee")
        assertTrue(q.evaluate("I'd like coffee, please").values.single())
        assertNull(q.assessment("Could you get me some coffee?")?.correct)
        assertEquals(false, q.assessment("I wants coffee")?.correct)
        assertTrue(Conversation(dialogues.first()).respond("She work in a restaurant.").retry)
    }

    @Test fun allLibraryExamplesAndGeneratedItems() {
        assertEquals(28, Library.byId.size)
        assertEquals(17, Library.topics.count { it.level == "A1" })
        val formats = mutableSetOf<Format>()
        Library.topics.forEach { topic ->
            assertTrue(listOf(topic.rule, topic.hint, topic.exception, topic.usage).all { it.isNotBlank() })
            topic.examples.forEach { template ->
                for (i in Library.names.indices) {
                    val row = template.bind(Library.names[i], Library.cities[i])
                    assertTrue(row.german.isNotBlank() && row.target.isNotBlank() && row.mistake.isNotBlank())
                    assertNull(row.sentence, GrammarEngine.inspect(row.sentence))
                    val q = GrammarExercise(topic.id, row, Format.FIX, emptyList())
                    assertEquals(true, q.grade(row.sentence).correct)
                    assertEquals(row.wrong, false, q.grade(row.wrong).correct)
                    assertEquals(row.sentence, q.grade(row.wrong).issue?.correction)
                }
            }
            val exam = GrammarExamEngine.create(20, false, topic.id, false, emptyMap(), 1, Random(91))
            assertEquals(20, exam.questions.distinctBy { it.example.sentence }.size)
            exam.questions.forEach { q ->
                formats.add(q.format)
                assertEquals(q.solution, true, q.grade(q.solution).correct)
                if (q.format in listOf(Format.GAP, Format.TENSE))
                    assertEquals(q.toString(), 1, q.options.count { q.grade(it).correct == true })
                if (q.format == Format.ORDER) assertEquals(q.options.sorted(), q.solution.trimEnd('.', '?').replace(",", "").split(" ").sorted())
            }
        }
        assertEquals(Format.entries.toSet(), formats)
    }

    @Test fun mixedExamsAdaptiveRepetitionAndScoring() {
        val weak = GrammarProgress("present", 4, 3, 0, 9)
        val learned = GrammarProgress("past", 6, 0, 5, 35)
        val progress = listOf(weak, learned).associateBy { it.ruleId }
        for (size in listOf(5, 10, 20)) {
            var exam = GrammarExamEngine.create(size, false, null, false, progress, 10)
            assertEquals("present", exam.current.ruleId)
            assertEquals(size, exam.questions.size)
            assertTrue(exam.questions.map { it.ruleId }.distinct().size > 1)
            repeat(size) {
                val answer = when (it) { 0 -> false; 1 -> null; else -> true }
                exam = GrammarExamEngine.answer(exam, "test", Assessment(answer))
                assertFalse(exam.showing)
            }
            assertTrue(exam.finished)
            assertEquals(size-2, exam.result.right)
            assertEquals(1, exam.result.wrong)
            assertEquals(1, exam.result.skipped)
            assertEquals(5*(size-2), exam.result.xp)
            assertEquals("present", exam.result.mistakes.single().first)
            assertThrows(IllegalArgumentException::class.java) { GrammarExamEngine.answer(exam, "test", Assessment(true)) }
        }
        val errors = GrammarExamEngine.create(5,true,null,true,progress,10)
        assertTrue(errors.questions.all { it.ruleId == "present" })
        assertTrue(GrammarExamEngine.answer(errors, "test", Assessment(true)).showing)
        val updated = weak.review(true,10)
        assertEquals(11, updated.dueDay)
        assertEquals(updated.stage, updated.review(true,10).stage)
        assertEquals(14, updated.review(true,11).dueDay)
        assertEquals("Wiederholung empfohlen", updated.status(11))
    }
}
