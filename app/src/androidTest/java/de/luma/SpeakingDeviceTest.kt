package de.luma

import androidx.test.platform.app.InstrumentationRegistry
import de.luma.audio.OfflineRecognition
import de.luma.audio.hypotheses
import de.luma.domain.*
import de.luma.data.dialogues
import de.luma.data.English
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class SpeakingDeviceTest {
    @Test fun bundledModelRecognizesSpeechAndRejectsSilenceWithoutMicrophone() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val decoder = OfflineRecognition(instrumentation.targetContext, English.catalog())
        // Local Flite voice "slt", 16 kHz mono PCM. Never opens AudioRecord.
        val sample = instrumentation.context.assets.open("drink-water.pcm").use { it.readBytes() }
        runBlocking {
            val recognized = decoder.decode { recognizer ->
                sample.asList().chunked(2048).forEach { chunk ->
                    if (recognizer.acceptWaveForm(chunk.toByteArray(), chunk.size)) return@decode
                }
            }
            assertEquals("i drink water", recognized)
            val silence = decoder.decode { it.acceptWaveForm(ShortArray(16000), 16000) }
            assertEquals("", silence)
        }
    }

    @Test fun spokenCoffeeOrderLeadsToMilkQuestion() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val scene = de.luma.data.dialogues.first()
        val decoder = OfflineRecognition(instrumentation.targetContext, English.catalog(), scene.vocabulary)
        val sample = instrumentation.context.assets.open("cafe.pcm").use { it.readBytes() }
        val recognized = runBlocking {
            decoder.decode { it.acceptWaveForm(sample, sample.size) }
        }
        val round = de.luma.domain.Conversation(scene).respond(recognized)
        assertTrue(recognized, "milk" in round.line)
    }

    @Test fun spokenLunchAndNegationWithoutMicrophone() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val scene = dialogues.first { it.id.endsWith("-lunch") }
        val decoder = OfflineRecognition(instrumentation.targetContext, English.catalog(), scene.vocabulary)
        runBlocking {
            for (file in listOf("lunch", "decline")) {
                val sample = instrumentation.context.assets.open("$file.pcm").use { it.readBytes() }
                val options = decoder.decodeAlternatives { it.acceptWaveForm(sample, sample.size) }
                assertTrue("$file $options", options.size in 1..3)
                val result = Conversation(scene).respond(options.first(), RuleBasedDialogueEngine, true)
                assertNull(result.issue)
                if (file == "lunch") {
                    assertEquals(options.toString(), "soup", result.interpretation!!.entities.item)
                    assertTrue("bread" in result.line)
                } else {
                    assertTrue(options.toString(), result.exchanges.isEmpty())
                    assertEquals(options.toString(), DialogueIntent.DECLINE, result.interpretation!!.intent)
                }
            }
        }
    }

    @Test fun alternativesStayEditableWithoutLosingNegation() {
        val json = """{"alternatives":[{"text":"i do not want soup"},{"text":"i want soup"},{"text":"i want soup"}]}"""
        assertEquals(listOf("i do not want soup","i want soup"),hypotheses(json))
        assertTrue(hypotheses(json.replace("i do not", "[unk]")).isEmpty())
        assertEquals(listOf("hello"),hypotheses("""{"text":"hello"}"""))
    }
}
