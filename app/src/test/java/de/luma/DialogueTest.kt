package de.luma

import de.luma.data.English
import de.luma.data.dialogues
import de.luma.domain.*
import org.junit.Assert.*
import org.junit.Test

class DialogueTest {
    @Test fun courseHasUniqueIdsAndSixLessonsAndTwoScenesPerUnit() {
        val catalog = English.catalog()
        assertEquals(9, catalog.units.size)
        assertEquals((0..53).toList(), catalog.lessons.map { it.position })
        assertEquals(54, catalog.lessons.distinctBy { it.id }.size)
        assertEquals(270, catalog.words.distinctBy { it.id }.size)
        assertEquals(18, dialogues.distinctBy { it.id }.size)
        catalog.units.forEach { unit ->
            assertEquals(6, catalog.lessons.count { it.unitId == unit.id })
            assertEquals(2, dialogues.count { it.unitId == unit.id })
        }
    }

    @Test fun everyPossiblePathEndsAndEachVariantMatchesItsIntent() {
        fun play(round: Conversation) {
            assertTrue(round.line.isNotBlank())
            if (round.complete) {
                assertNull(round.turn)
                assertEquals(round.scene.total, round.firstTry)
                assertEquals(Rewards.xp(round.scene.total, round.scene.total), round.xp)
                return
            }
            val turn = checkNotNull(round.turn)
            assertTrue(turn.goal.isNotBlank())
            assertNull(turn.match("something completely unrelated"))
            turn.choices.forEachIndexed { index, reply ->
                reply.phrases.forEach { phrase ->
                    assertEquals(phrase, index, turn.match(phrase))
                    assertTrue(phrase.spokenForm() in round.scene.vocabulary)
                }
                val next = round.respond(reply.example)
                assertEquals(round.exchanges.size + 1, next.exchanges.size)
                assertTrue(next.line.startsWith(reply.reaction))
                play(next)
            }
        }
        dialogues.forEach {
            assertTrue(it.total in 4..5)
            assertNotEquals(it.branches.first().prompt, it.branches.last().prompt)
            play(Conversation(it))
        }
    }

    @Test fun clarificationKeepsTheQuestionWithoutPenalty() {
        val start = Conversation(dialogues.first())
        assertEquals(start, start.respond("  "))
        val retry = start.respond("no coffee").respond("maybe")
        assertTrue(retry.retry)
        assertEquals(start.line, retry.line)
        val coffee = retry.respond("I’d like a coffee, please!")
        assertTrue("milk" in coffee.line)
        assertFalse(coffee.retry)
        assertEquals(1, coffee.firstTry)
        assertTrue("green tea" in start.respond("Tea please").line)
        val end = coffee.respond("Black").respond("To go").respond("Card")
        assertTrue(end.complete)
        assertEquals(30, end.xp)
        assertThrows(IllegalStateException::class.java) { end.respond("Cash") }
    }

    @Test fun freeOrdersSynonymsTyposAndAmbiguities() {
        val cafe = Conversation(dialogues.first())
        for (text in listOf("I'd like a coffee.", "Can I have a coffee, please?", "A coffee, please.",
            "Hello! Could I get a cup of coffee, please?", "I'd LOVE some COFFEE!",
            "A coffe please", "cofefe")) {
            val result = cafe.respond(text)
            assertTrue(text, "milk" in result.line)
            assertTrue("Milch" in result.translation)
        }
        for (text in listOf("I would like some tea.", "May I get a pot of tea?", "Tea would be lovely.",
            "Hey, I'd prefer some tea!", "Can I order a cup of tea, please?")) {
            assertTrue(text, "green tea" in cafe.respond(text).line)
        }
        for (text in listOf("no coffee", "I don't want tea", "coffee or tea", "tea and coffee", "teapot",
                "I hate coffee", "I want a spaceship", "Yesterday I spilled coffee", "!!!", "a".repeat(500))) {
            val result = cafe.respond(text)
            assertTrue(text, result.retry)
            assertEquals(cafe.turn, result.turn)
            assertTrue(result.exchanges.isEmpty())
        }
        assertFalse(cafe.respond("coffee").respond("no milk").retry)
        assertTrue(cafe.respond("coffee").respond("green tea").retry)
        assertFalse(cafe.respond("coffee").respond("yeah").respond("take out").respond("credit card").retry)
        val directions = Conversation(dialogues.first { it.id.endsWith("-way") })
        assertFalse(directions.respond("Where can I find the railway station?").retry)
    }

    @Test fun feedbackAndDifficultyAreSpecificAndCanBeRetried() {
        val start = Conversation(dialogues.first())
        val error = start.respond("I would likes a coffee")
        assertEquals(0, error.exchanges.single().choice)
        assertTrue("Grundform" in error.issue?.explanation.orEmpty())
        val fixed = start.respond("May I have a cofee?")
        assertFalse(fixed.retry)
        assertEquals(1, fixed.firstTry)
        assertTrue("coffee" in fixed.exchanges.single().feedback.orEmpty())
        val easy = start.copy(difficulty = Difficulty.EASY)
        val phrase = "I woud like coffe"
        assertFalse(easy.respond(phrase).retry)
        assertTrue(start.copy(difficulty = Difficulty.HARD).respond(phrase).retry)
        for (scene in dialogues) for (turn in scene.turns) {
            assertTrue(turn.translation.isNotBlank())
            assertTrue(turn.choices.all { it.translation.isNotBlank() })
        }
    }

    @Test fun futureProviderGetsContextAndCannotSelectInvalidBranch() = kotlinx.coroutines.runBlocking {
        val start = Conversation(dialogues.first()).respond("tea")
        val adapter = ModelDialogueEngine(LanguageModelProvider { context, _ ->
            assertEquals(1, context.history.size)
            assertEquals(start.turn, context.turn)
            DialogueResponse(choice = 99)
        })
        val next = start.respond("Green tea", adapter)
        assertEquals(2, next.exchanges.size)
        assertEquals(0, next.exchanges.last().choice)
    }
}
