package io.github.agopalareddy.umm.core.cleanup

import org.junit.Assert.assertEquals
import org.junit.Test

class DictionaryTest {
    @Test fun readsOneTrimmedTermPerLine() {
        assertEquals(listOf("Aadarsha", "Smith, Jones & Co"), Dictionary.parse("  Aadarsha \n\n Smith, Jones & Co\r\n   "))
        assertEquals(emptyList<String>(), Dictionary.parse(""))
    }

    @Test fun keepsTheFirstSpellingOfARepeatedTerm() {
        assertEquals(listOf("OpenRouter", "Umm"), Dictionary.parse("OpenRouter\nopenrouter\nUmm"))
    }

    @Test fun staysWithinTheProviderLimits() {
        val terms = Dictionary.parse((1..150).joinToString("\n") { "term $it" })
        assertEquals(Dictionary.MAX_TERMS, terms.size)
        assertEquals("term 1", terms.first())
        assertEquals(Dictionary.MAX_TERM_LENGTH, Dictionary.parse("x".repeat(300)).single().length)
    }

    @Test fun addAppendsAndRespellsInPlace() {
        assertEquals(listOf("OpenRouter", "Umm", "Aadarsha"), Dictionary.add(listOf("openrouter", "Umm"), listOf("OpenRouter", "Aadarsha")))
    }

    @Test fun formatRoundTrips() {
        val terms = listOf("Aadarsha", "Smith, Jones & Co")
        assertEquals(terms, Dictionary.parse(Dictionary.format(terms)))
    }
}
