package io.github.agopalareddy.umm.core.openrouter

import io.github.agopalareddy.umm.core.pipeline.FakeApi
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class GeminiRouteTest {
    private val server = MockWebServer()
    private val openRouter = FakeApi()
    private var key: String? = "g-key"
    private val model = GeminiRoute.MODEL.id

    @Before fun setUp() = server.start()
    @After fun tearDown() = server.close()

    private fun route() = GeminiRoute(openRouter, OpenRouterClient.defaultHttp(), server.url("/")) { key }

    private fun enqueue(code: Int, body: String) = server.enqueue(MockResponse.Builder().code(code).body(body).build())

    private val reply = """{"status":"completed","steps":[{"type":"model_output","content":[
        {"type":"text","text":"Hello there.","annotations":[{"type":"word_info","text":"Hello there."}]}]}]}"""

    @Test fun sendsAudioToGoogleAndReadsTheText() = runTest {
        enqueue(200, reply)
        val result = route().transcribe(model, byteArrayOf(1, 2, 3), "wav", "hi", listOf("Aadarsha", "Umm"))
        assertEquals(Transcription("Hello there.", null), result)
        val request = server.takeRequest()
        assertEquals("/interactions", request.url.encodedPath)
        assertEquals("g-key", request.headers["x-goog-api-key"])
        assertNull(request.headers["Authorization"])
        val body = Json.parseToJsonElement(request.body!!.utf8()).jsonObject
        assertEquals("gemini-transcribe-1", body["model"]!!.jsonPrimitive.content)
        assertEquals("false", body["store"]!!.jsonPrimitive.content)
        val audio = body["input"]!!.jsonArray.single().jsonObject
        assertEquals("AQID", audio["data"]!!.jsonPrimitive.content)
        assertEquals("audio/wav", audio["mime_type"]!!.jsonPrimitive.content)
        val config = body["generation_config"]!!.jsonObject["transcription_config"]!!.jsonObject
        assertEquals(listOf("hi"), config["language_codes"]!!.jsonArray.map { it.jsonPrimitive.content })
        assertEquals(listOf("Aadarsha", "Umm"), config["custom_vocabulary"]!!.jsonArray.map { it.jsonPrimitive.content })
        assertEquals(0, openRouter.transcribeCalls.size)
    }

    @Test fun leavesOutOptionsThatAreNotSet() = runTest {
        enqueue(200, """{"status":"completed"}""")
        assertEquals("", route().transcribe(model, byteArrayOf(1), "m4a", null).text)
        assertFalse(Json.parseToJsonElement(server.takeRequest().body!!.utf8()).jsonObject.containsKey("generation_config"))
    }

    @Test fun otherModelsGoToOpenRouter() = runTest {
        openRouter.transcribeResults += "from OpenRouter"
        assertEquals("from OpenRouter", route().transcribe("google/gemini-3.5-transcribe", byteArrayOf(1), "m4a", null).text)
        assertEquals(0, server.requestCount)
    }

    @Test fun missingKeyOrRefusalLetsThePipelineFallBack() = runTest {
        key = null
        assertUnavailable(0)
        key = "g-key"
        for (status in listOf(400, 403, 429, 503)) {
            enqueue(status, "{}")
            assertUnavailable(status)
        }
        assertEquals(4, server.requestCount)
    }

    private suspend fun assertUnavailable(status: Int) {
        val error = runCatching { route().transcribe(model, byteArrayOf(1), "m4a", null) }.exceptionOrNull()
        assertEquals(OpenRouterException.ModelUnavailable(status), error)
    }

    @Test fun checksAKeyWithoutTranscribing() = runTest {
        enqueue(200, "{}")
        enqueue(400, "{}")
        enqueue(500, "{}")
        assertEquals(true, route().accepts("new-key"))
        val request = server.takeRequest()
        assertEquals("/models/gemini-transcribe-1", request.url.encodedPath)
        assertEquals("new-key", request.headers["x-goog-api-key"])
        assertEquals(false, route().accepts("bad"))
        assertNull(route().accepts("unsure"))
    }
}
