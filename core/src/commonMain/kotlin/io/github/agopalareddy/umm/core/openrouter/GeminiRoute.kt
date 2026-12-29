package io.github.agopalareddy.umm.core.openrouter

import java.io.IOException
import java.net.SocketTimeoutException
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Sends [MODEL] straight to Google with the user's own Gemini key, because OpenRouter doesn't offer it. Everything
 * else goes to [openRouter]. When Google can't take a request, the model counts as unavailable, so the dictation falls
 * back to an OpenRouter model instead of failing.
 */
class GeminiRoute(
    private val openRouter: OpenRouterApi,
    private val http: OkHttpClient,
    private val baseUrl: HttpUrl = DEFAULT_BASE_URL,
    private val apiKey: () -> String?,
) : OpenRouterApi by openRouter {

    override suspend fun transcribe(
        model: String,
        audio: ByteArray,
        format: String,
        language: String?,
        keyterms: List<String>,
    ): Transcription {
        if (model != MODEL.id) return openRouter.transcribe(model, audio, format, language, keyterms)
        val key = apiKey() ?: throw OpenRouterException.ModelUnavailable(0)
        val body = buildJsonObject {
            put("model", GOOGLE_NAME)
            // This API saves each request on Google's side by default.
            put("store", false)
            put("input", buildJsonArray {
                add(buildJsonObject {
                    put("type", "audio")
                    put("data", Base64.getEncoder().encodeToString(audio))
                    put("mime_type", "audio/$format")
                })
            })
            if (language != null || keyterms.isNotEmpty()) {
                putJsonObject("generation_config") {
                    putJsonObject("transcription_config") {
                        if (language != null) put("language_codes", JsonArray(listOf(JsonPrimitive(language))))
                        if (keyterms.isNotEmpty()) put("custom_vocabulary", JsonArray(keyterms.map(::JsonPrimitive)))
                    }
                }
            }
        }
        val request = Request.Builder().url(endpoint("interactions")).post(body.toString().toRequestBody(JSON_MEDIA_TYPE))
        val (status, text) = execute(request, key)
        if (status !in 200..299) throw OpenRouterException.ModelUnavailable(status)
        val content = json.decodeFromString<Interaction>(text).steps.flatMap { it.content }
        return Transcription(content.joinToString("") { it.text.orEmpty() }, costUsd = null)
    }

    /** Whether Google accepts [key] for this model. Free. Null when Google can't be reached. */
    suspend fun accepts(key: String): Boolean? = try {
        when (execute(Request.Builder().url(endpoint("models/$GOOGLE_NAME")).get(), key).first) {
            in 200..299 -> true
            400, 401, 403 -> false
            else -> null
        }
    } catch (e: OpenRouterException) {
        null
    }

    private fun endpoint(path: String): HttpUrl = baseUrl.newBuilder().addPathSegments(path).build()

    private suspend fun execute(builder: Request.Builder, key: String): Pair<Int, String> = withContext(Dispatchers.IO) {
        try {
            http.newCall(builder.header("x-goog-api-key", key).build()).execute().use { it.code to it.body.string() }
        } catch (e: SocketTimeoutException) {
            throw OpenRouterException.Timeout
        } catch (e: IOException) {
            throw OpenRouterException.Network(e)
        }
    }

    @Serializable
    private data class Interaction(val steps: List<Step> = emptyList())

    @Serializable
    private data class Step(val content: List<Content> = emptyList())

    @Serializable
    private data class Content(val text: String? = null)

    companion object {
        private const val GOOGLE_NAME = "gemini-transcribe-1"

        /** Dated 0 so "Always the newest" never picks a model that needs a second key. */
        val MODEL = ModelInfo("google-direct/$GOOGLE_NAME", "Google: Gemini Transcribe 1 (your Google key)", 0, null, null)
        val DEFAULT_BASE_URL: HttpUrl = "https://generativelanguage.googleapis.com/v1beta".toHttpUrl()
        private val JSON_MEDIA_TYPE = "application/json".toMediaType()
        private val json = Json { ignoreUnknownKeys = true }
    }
}
