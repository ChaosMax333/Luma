package de.luma

import de.luma.domain.*
import de.luma.grammar.*
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class GrammarQualityDeviceTest {
    @Test fun correctionsAndBilingualKeysUnderAndroid() {
        for ((bad,good) in listOf(
            "She like apples." to "She likes apples.",
            "He have a dog." to "He has a dog.",
            "I am go to school." to "I go to school.",
            "She doesn't likes coffee." to "She doesn't like coffee.",
            "I have a water." to "I have some water."
        )) {
            assertEquals(good,GrammarEngine.inspect(bad)?.correction)
            assertFalse(EnglishQuality.sound(bad))
            assertTrue(EnglishQuality.sound(good))
        }
        EnglishA1.topics.forEachIndexed { index,topic ->
            val rows = EnglishA1.load(topic)
            val generator = A1Generator(topic,rows,Random(index))
            for (context in 0..1) for (row in rows.take(3)) {
                val q = generator.make(ActivityType.WRITE,row,4,context)
                assertEquals(Kind.SENTENCE,q.kind)
                assertEquals(row.sentence(context),q.solution)
                assertTrue(EnglishQuality.accepts(q))
            }
        }
        val topic = EnglishA1.topics.single { it.id == "questions" }
        val words = EnglishA1.load(topic)
        val q = A1Generator(topic,words).make(ActivityType.WRITE,words.single { it.word.target == "I don't know" },3,0)
        assertEquals(Verdict.CORRECT,q.assessment("I have no idea what his name is.")!!.verdict)
        assertEquals(Verdict.UNDERSTOOD,q.assessment("I have no idea his name.")!!.verdict)
    }
}
