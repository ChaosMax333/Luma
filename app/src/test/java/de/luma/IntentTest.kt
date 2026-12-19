package de.luma

import de.luma.data.dialogues
import de.luma.domain.*
import de.luma.grammar.Category
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class IntentTest {
    private fun start(scene: String) = Conversation(dialogues.first { it.id.endsWith("-$scene") })
    private val lunch = start("lunch")

    @Test fun independentCorpusOfDistinctUtterances() {
        val lines = checkNotNull(javaClass.getResourceAsStream("/intent-cases.txt")).bufferedReader().use { it.readLines() }
        val errors = mutableListOf<String>()
        val seen = mutableSetOf<String>()
        lines.forEach { row ->
            val (scene, goal, category, text) = row.split('|')
            assertTrue(text, seen.add(text.lowercase().trim()))
            val next = start(scene).respond(text)
            val actual = next.exchanges.singleOrNull()?.choice
            val result = checkNotNull(next.interpretation)
            if (goal.toIntOrNull() != actual || (actual != null && result.confidence < .8) ||
                (goal == "-" && (!next.retry || !next.unrated)) ||
                (category == "negation" && result.intent in listOf(DialogueIntent.ORDER_FOOD, DialogueIntent.ORDER_DRINK)))
                errors.add("$text ($category): expected $goal, got $actual $result")
            if (actual != null) {
                val expected = if (scene == "lunch") listOf("soup","sandwich") else listOf("coffee","tea")
                assertEquals(text, expected[actual], result.entities.item)
            }
        }
        assertTrue(seen.size >= 300)
        assertTrue(errors.joinToString("\n"), errors.isEmpty())
    }

    @Test fun successfulCommunicationAndGrammarHaveSeparateResults() = runBlocking {
        val text = "I would have to soup."
        val answer = lunch.respond(text)
        assertEquals(DialogueIntent.ORDER_FOOD, answer.interpretation!!.intent)
        assertEquals("soup", answer.interpretation!!.entities.item)
        assertEquals("I would have the soup.", answer.issue!!.correction)
        assertEquals("article", answer.issue!!.ruleId)
        assertEquals("to", text.substring(answer.issue!!.start,answer.issue!!.end))
        assertEquals(1,answer.firstTry)
        assertTrue("bread" in answer.line)
        val spoken = lunch.respond(text,RuleBasedDialogueEngine,spoken = true)
        assertTrue(spoken.interpretation!!.speechRepair)
        assertNull(spoken.issue)
        assertTrue("Hörfehler" in spoken.exchanges.single().feedback!!)
        assertEquals(answer.line, spoken.line)
        val error = start("cafe").respond("I wants coffee")
        assertTrue("milk" in error.line)
        assertEquals(Category.GRAMMAR,error.issue?.category)
        assertEquals(Category.STYLE,lunch.respond("I want soup").issue?.category)
    }

    @Test fun contextSlotsAndExclusions() {
        val order = lunch.respond("I'd like two bowls of tomato soup without onions.")
        val slots = order.interpretation!!.entities
        assertEquals(2,slots.quantity)
        assertEquals(setOf("tomato","without onions"), slots.wishes.toSet())
        assertTrue("2 bowls of tomato soup" in order.line)
        assertTrue("Tomate" in order.translation && "ohne Zwiebeln" in order.translation)
        val cafe = start("cafe").respond("Two large coffees to go")
        assertTrue("groß" in cafe.translation && "zum Mitnehmen" in cafe.translation)
        assertTrue(start("cafe").respond("coffee with milk without milk").retry)
        assertTrue(lunch.respond("spicy soup").translation.contains("scharf"))
        assertEquals(DialogueIntent.ACCEPT,order.respond("With it").interpretation!!.intent)
        assertEquals(DialogueIntent.DECLINE,order.respond("Just the soup").interpretation!!.intent)
        assertTrue(lunch.respond("With it").retry)
        val switched = lunch.respond("I don't want soup but I'll take the sandwich.")
        assertEquals(listOf("soup"),switched.interpretation!!.entities.excluded)
        assertEquals("sandwich",switched.interpretation!!.entities.item)
        assertTrue("Cheese" in switched.line)
        val negative = lunch.respond("I don't want soup")
        assertEquals(DialogueIntent.DECLINE,negative.interpretation!!.intent)
        assertTrue(negative.exchanges.isEmpty())
        assertEquals(0,negative.respond("The soup sounds good").exchanges.single().choice)
        val bread = order.respond("No bread")
        assertEquals(DialogueIntent.REQUEST_BILL,bread.respond("Check please").interpretation!!.intent)
        assertTrue(start("cafe").respond("Check please").retry)
        assertTrue(start("setup").respond("Java").retry)
        assertEquals("coffee",start("cafe").respond("Java").interpretation!!.entities.item)
    }

    @Test fun clarificationAndSideQuestionsNeverConsumeSteps() {
        val signals = mapOf("How much is the soup?" to DialogueIntent.ASK_PRICE,
            "Hi!" to DialogueIntent.GREETING, "Bye" to DialogueIntent.FAREWELL,
            "Can you help me?" to DialogueIntent.REQUEST_HELP, "What is in it?" to DialogueIntent.ASK_QUESTION,
            "Yes" to DialogueIntent.ACCEPT, "No" to DialogueIntent.DECLINE, "I saw a plane" to DialogueIntent.UNKNOWN)
        signals.forEach { (text, intent) ->
            val reply = lunch.respond(text)
            assertEquals(text,intent,reply.interpretation!!.intent)
            assertEquals(lunch.turn,reply.turn)
            assertTrue(reply.unrated && reply.feedback!!.isNotBlank())
        }
        val unclear = lunch.respond("Soup or sandwich?")
        assertTrue(unclear.interpretation!!.confidence < .8)
        assertTrue("Suppe" in unclear.feedback!! && "Sandwich" in unclear.feedback!!)
        val order = unclear.respond("The soup please")
        assertEquals(1,order.firstTry)
        val price = order.respond("How much does it cost?")
        assertEquals(order.turn,price.turn)
        assertEquals("soup",price.interpretation!!.entities.item)
        assertTrue("£5" in price.feedback!!)
    }

    @Test fun allAuthoredChoicesStillReachTheirBranches() {
        dialogues.forEach { scene ->
            scene.turns.forEach { turn ->
                val ctx = DialogueContext(scene,turn,emptyList(),Difficulty.NORMAL)
                turn.choices.forEachIndexed { index, reply ->
                    reply.phrases.forEach { text ->
                        assertEquals("${scene.title} · $text",index,RuleBasedDialogueEngine.evaluate(ctx,text).choice)
                    }
                }
            }
        }
    }

    @Test fun variationsInOtherScenesAndWholeWordNormalization() {
        for ((scene,text,index) in listOf(
            Triple("way","How can I get to the museum?",1),
            Triple("ride","Drive me to the airport please",1),
            Triple("past","I spent the weekend at the seaside",0),
            Triple("past","I have gone to a concert",1),
            Triple("hello","I grew up in Canada",1),
            Triple("clarify","Pardon?",0),
            Triple("ticket","A ticket to London please",0),
            Triple("cinema","Stay in",1),
            Triple("play","A game of cards",1),
            Triple("setup","My keyboard is broken",1),
            Triple("return","I want my money back",0)
        )) assertEquals(text,index,start(scene).respond(text).exchanges.singleOrNull()?.choice)
        for (text in listOf("I will have soup", "I'll have soup", "ill have soup")) {
            assertEquals("i will have soup",text.normalizedReply())
        }
        assertEquals("soup",lunch.respond("Soup but not the sandwich").interpretation!!.entities.item)
        assertTrue(lunch.respond("I don't want soup but I don't want a sandwich").retry)
    }
}
