package de.luma

import de.luma.course.WordKeys
import org.junit.Assert.*
import org.junit.Test

class WordKeysTest {
    @Test fun correctionsKeepIdentityAndRejectAmbiguousKeys() {
        val keys = WordKeys(mapOf("de-fr-fr-test/école" to "de-fr-fr-test/ecole"))
        assertEquals("de-fr-fr-test/ecole",keys["de-fr-fr-test/école"])
        assertEquals("de-en-school",keys["de-en-school"])
        assertTrue(runCatching { WordKeys(mapOf("de-en-a" to "de-fr-a")) }.isFailure)
        assertTrue(runCatching { WordKeys(mapOf("de-en-a" to "de-en-c","de-en-b" to "de-en-c")) }.isFailure)
    }
}
