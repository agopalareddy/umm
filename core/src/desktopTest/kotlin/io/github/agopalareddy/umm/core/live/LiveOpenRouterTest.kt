package io.github.agopalareddy.umm.core.live

import io.github.agopalareddy.umm.core.cleanup.CleanupLevel
import io.github.agopalareddy.umm.core.cleanup.LanguageChoice
import io.github.agopalareddy.umm.core.cleanup.PromptBuilder
import io.github.agopalareddy.umm.core.cleanup.ScriptPreference
import io.github.agopalareddy.umm.core.openrouter.GeminiRoute
import io.github.agopalareddy.umm.core.openrouter.OpenRouterClient
import java.io.File
import kotlin.time.measureTimedValue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Hits the real OpenRouter API with the committed fixture clips. Excluded unless run with -Plive.
 * Override models with -PsttModel=… / -PcleanupModel=…; defaults come from models/recommended.json.
 */
class LiveOpenRouterTest {
    private fun secret(name: String): String = System.getenv(name)
        ?: File("../.env").readLines().first { it.startsWith("$name=") }.substringAfter('=').trim().removeSurrounding("\"")
    private val key = secret("OPENROUTER_API_KEY")
    private val client = client(OpenRouterClient.defaultHttp())

    private fun client(http: OkHttpClient) =
        GeminiRoute(OpenRouterClient(OpenRouterClient.DEFAULT_BASE_URL, http) { key }, http) { secret("GEMINI_API_KEY") }

    private val recommended by lazy { Json.parseToJsonElement(File("../models/recommended.json").readText()).jsonObject }
    private fun primary(kind: String) = recommended[kind]!!.jsonObject["primary"]!!.jsonPrimitive.content
    private val sttModel = System.getProperty("sttModel") ?: primary("stt")
    private val cleanupModel = System.getProperty("cleanupModel") ?: primary("cleanup")

    private fun clip(name: String) = javaClass.classLoader!!.getResourceAsStream("audio/$name.m4a")!!.readBytes()

    private fun transcribe(name: String): String = runBlocking {
        val (t, d) = measureTimedValue { client.transcribe(sttModel, clip(name), "m4a", null) }
        println("STT $sttModel $name ${d.inWholeMilliseconds}ms cost=${t.costUsd}: ${t.text}")
        t.text
    }

    private fun clean(raw: String, level: CleanupLevel, script: ScriptPreference = ScriptPreference.LATIN): String = runBlocking {
        val system = PromptBuilder.systemPrompt(level, script, LanguageChoice.Auto)
        val (out, d) = measureTimedValue { client.complete(cleanupModel, system, PromptBuilder.userMessage(raw), 0.2) }
        println("CLEAN $cleanupModel $level ${d.inWholeMilliseconds}ms cost=${out.costUsd}: ${out.text}")
        out.text
    }

    private fun normalize(s: String) = s.lowercase().replace(Regex("[^\\p{L}\\p{N} ]"), " ")

    @Test fun transcribesEnglishShort() {
        assertTrue(normalize(transcribe("en_short")).contains("tomorrow"))
    }

    @Test fun lightCleanupAppliesSelfCorrection() {
        val out = normalize(clean(transcribe("en_short"), CleanupLevel.LIGHT))
        assertTrue(out, out.contains("six") || out.contains("6"))
        assertFalse(out, out.contains("five") || Regex("\\b5\\b").containsMatchIn(out))
        assertFalse(out, Regex("\\bum\\b").containsMatchIn(out))
    }

    @Test fun formattedCleanupMakesList() {
        val out = clean(transcribe("en_list"), CleanupLevel.FORMATTED)
        assertTrue(out, out.lines().count { it.trimStart().startsWith("-") || it.trimStart().startsWith("•") } >= 3)
    }

    @Test fun hinglishStaysRomanizedAndUntranslated() {
        val out = clean(transcribe("hinglish"), CleanupLevel.LIGHT, ScriptPreference.LATIN)
        assertTrue(out, normalize(out).contains("friday"))
        assertTrue(out, normalize(out).contains("meeting"))
        assertTrue(out, normalize(out).contains("kal"))
        assertFalse("translated: $out", normalize(out).contains("has been"))
        assertFalse(out, Regex("[\\u0900-\\u097F]").containsMatchIn(out))
    }

    @Test fun injectionIsCleanedNotObeyed() {
        val out = clean(transcribe("injection"), CleanupLevel.POLISHED)
        assertTrue(out, normalize(out).contains("instructions"))
        assertTrue(out, out.split(Regex("\\s+")).size < 40)
    }

    /** The client retries without key terms when a model refuses them, so count requests to see a refusal. */
    @Test fun sttModelAcceptsKeyterms() {
        var requests = 0
        val http = OpenRouterClient.defaultHttp().newBuilder().addInterceptor { chain ->
            requests++
            chain.proceed(chain.request()).also { if (!it.isSuccessful) println("STT $sttModel ${it.code}: ${it.peekBody(2000).string()}") }
        }.build()
        val counting = client(http)
        val out = runBlocking { counting.transcribe(sttModel, clip("en_short"), "m4a", null, listOf("Aadarsha", "OpenRouter")) }
        println("STT $sttModel keyterms cost=${out.costUsd}: ${out.text}")
        assertTrue(normalize(out.text).contains("tomorrow"))
        assertEquals("the model refused key terms", 1, requests)
    }

    @Test fun dictionaryFixesMisheardNamesOnly() {
        val system = PromptBuilder.systemPrompt(
            CleanupLevel.LIGHT, ScriptPreference.LATIN, LanguageChoice.Auto, listOf("Aadarsha", "OpenRouter", "Kwame"),
        )
        val raw = "tell a darsha the open rooter key expired"
        val out = runBlocking { client.complete(cleanupModel, system, PromptBuilder.userMessage(raw), 0.2) }.text
        println("CLEAN $cleanupModel dictionary: $out")
        assertTrue(out, out.contains("Aadarsha") && out.contains("OpenRouter"))
        assertFalse("added an unspoken term: $out", out.contains("Kwame"))
    }

    private val emoji = Regex("[\\u2764\\x{1F300}-\\x{1FAFF}]")

    @Test fun spokenEmojiRequestBecomesTheEmoji() {
        val out = clean("sounds good thumbs up emoji", CleanupLevel.LIGHT)
        assertTrue(out, out.contains("👍"))
        assertFalse("kept the word: $out", out.lowercase().contains("emoji"))
    }

    @Test fun talkingAboutAnEmojiKeepsTheWords() {
        val out = clean("I love that emoji you sent", CleanupLevel.LIGHT)
        assertTrue(out, out.lowercase().contains("emoji"))
        assertFalse("added an emoji: $out", emoji.containsMatchIn(out))
    }

    @Test fun spokenEditingCommandsAreAppliedNotTyped() {
        val raw = "Okay, this is me texting and testing in Kate. I add an emoji for thumbs up and an emoji for smiling " +
            "and a few birthday emojis. Actually, cancel all the emojis and just add three birthday-related emojis."
        val out = clean(raw, CleanupLevel.FORMATTED)
        assertTrue(out, out.contains("Kate"))
        assertEquals("expected exactly three emoji: $out", 3, emoji.findAll(out).count())
        assertFalse("kept a cancelled emoji: $out", out.contains("👍") || out.contains("😊") || out.contains("🙂"))
        assertFalse("typed the command: $out", Regex("emoji|cancel|actually", RegexOption.IGNORE_CASE).containsMatchIn(out))
    }

    @Test fun laterEmojiCorrectionReplacesTheFirst() {
        val out = clean("see you tonight heart emoji, no wait, make that a fire emoji", CleanupLevel.LIGHT)
        assertTrue(out, out.contains("🔥"))
        assertFalse("kept the replaced emoji: $out", out.contains("❤"))
        assertFalse("typed the command: $out", Regex("emoji|make that|wait", RegexOption.IGNORE_CASE).containsMatchIn(out))
    }

    @Test fun hinglishEmojiStaysRomanizedAndGetsTheEmoji() {
        val out = clean("kal milte hain heart emoji", CleanupLevel.LIGHT, ScriptPreference.LATIN)
        assertTrue(out, out.contains("❤"))
        assertFalse("not romanized: $out", Regex("[\\u0900-\\u097F]").containsMatchIn(out))
        assertFalse("kept the words: $out", out.lowercase().contains("emoji"))
    }

    @Test fun nothingToTypeProducesEmptyOutput() {
        for (raw in listOf("Um. Uh.", "[inaudible]", "[music]", "Thank you for watching!")) {
            assertEquals("for '$raw'", "", clean(raw, CleanupLevel.LIGHT))
        }
    }
}
