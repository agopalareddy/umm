package io.github.agopalareddy.umm.settings

import io.github.agopalareddy.umm.core.openrouter.ModelInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ModelTextTest {
    private fun model(name: String, prompt: String? = null, completion: String? = null, id: String = "openai/x") =
        ModelInfo(id, name, 0, prompt, completion)

    @Test fun splitsCompanyFromName() {
        val m = model("OpenAI: GPT-4o Mini Transcribe")
        assertEquals("OpenAI", m.company())
        assertEquals("GPT-4o Mini Transcribe", m.shortName())
    }

    @Test fun nameWithoutCompanyUsesTheId() {
        val m = model("Amazon Ergo", id = "amazon/ergo-1.0")
        assertEquals("amazon", m.company())
        assertEquals("Amazon Ergo", m.shortName())
    }

    @Test fun unknownIdStillGetsAReadableModel() {
        val m = modelNamed("mistralai/voxtral-mini-transcribe", emptyList())
        assertEquals("mistralai", m.company())
        assertEquals("voxtral-mini-transcribe", m.shortName())
    }

    @Test fun tokenPricesArePerMillion() {
        assertEquals("$1.25 in, $5.00 out per 1M tokens", model("m", "0.00000125", "0.000005").price(speech = true))
        assertEquals("$0.30 in, $0.00 out per 1M tokens", model("m", "0.0000003", "0").price(speech = false))
    }

    @Test fun speechWithOnlyAnInputPriceIsPerMinute() {
        assertEquals("$0.0030 per minute", model("m", "0.00005", "0").price(speech = true))
    }

    @Test fun freeModelsSayFree() {
        assertEquals("Free", model("m", "0", "0").price(speech = true))
    }

    @Test fun unclearPricesAreLeftOut() {
        assertNull(model("m").price(speech = false))
        // OpenRouter lists a few speech models per hour, which would read as $6 a minute.
        assertNull(model("m", "0.1", "0").price(speech = true))
        // Router models such as openrouter/auto have a price of -1.
        assertNull(model("m", "-1", "-1").price(speech = false))
    }

    @Test fun companiesWithMostModelsComeFirst() {
        val models = listOf(model("A: 1"), model("B: 1"), model("B: 2"), model("C: 1"))
        assertEquals(listOf("B", "A"), topCompanies(models, 2))
    }
}
