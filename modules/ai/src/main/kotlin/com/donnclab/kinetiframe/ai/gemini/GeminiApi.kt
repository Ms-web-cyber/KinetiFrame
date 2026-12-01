// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.ai.gemini

import com.donnclab.kinetiframe.ai.AiProviderException
import com.donnclab.kinetiframe.ai.net.AiHttp
import com.donnclab.kinetiframe.ai.net.AiHttpResponse
import com.donnclab.kinetiframe.ai.requireSuccess
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.Base64

/** Gemini's wire shapes, kept private to this module. Only [GeminiApi] reads them. */
@Serializable
internal data class GeminiPart(
    val text: String? = null,
    val inlineData: GeminiInlineData? = null,
)

@Serializable
internal data class GeminiInlineData(
    val mimeType: String,
    val data: String,
)

@Serializable
internal data class GeminiContent(
    val role: String? = null,
    val parts: List<GeminiPart> = emptyList(),
)

@Serializable
internal data class GeminiGenerationConfig(
    val temperature: Float? = null,
    val responseMimeType: String? = null,
    val maxOutputTokens: Int? = null,
    val responseModalities: List<String>? = null,
    val speechConfig: GeminiSpeechConfig? = null,
)

@Serializable
internal data class GeminiSpeechConfig(
    val voiceConfig: GeminiVoiceConfig,
)

@Serializable
internal data class GeminiVoiceConfig(
    val prebuiltVoiceConfig: GeminiPrebuiltVoice,
)

@Serializable
internal data class GeminiPrebuiltVoice(
    val voiceName: String,
)

/** Raw 16-bit mono PCM plus the rate Gemini encoded it at. */
internal class GeminiSpeech(val pcm: ByteArray, val sampleRate: Int)

@Serializable
internal data class GeminiRequest(
    val contents: List<GeminiContent>,
    val systemInstruction: GeminiContent? = null,
    val generationConfig: GeminiGenerationConfig? = null,
)

@Serializable
internal data class GeminiCandidate(
    val content: GeminiContent? = null,
    val finishReason: String? = null,
)

@Serializable
internal data class GeminiPromptFeedback(
    val blockReason: String? = null,
)

@Serializable
internal data class GeminiResponse(
    val candidates: List<GeminiCandidate> = emptyList(),
    val promptFeedback: GeminiPromptFeedback? = null,
)

/** Image payload sent with a multimodal Gemini prompt. */
class GeminiImage(
    val bytes: ByteArray,
    val mimeType: String,
)

/** Sampling and output formatting options for a Gemini prompt. */
data class GeminiPromptOptions(
    val temperature: Float = 0.4f,
    val maxOutputTokens: Int = 4096,
    val jsonResponse: Boolean = true,
)

/**
 * One Gemini endpoint, shared by every capability: text JSON, vision and image generation all post
 * `contents` to `:generateContent` and read parts back. The API key travels in a header, never the
 * URL, so it cannot leak through a URL log.
 */
class GeminiApi(
    private val http: AiHttp,
    private val apiKey: String,
    private val model: String = "gemini-2.5-flash",
    private val baseUrl: String = "https://generativelanguage.googleapis.com/v1beta",
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /** Sends one text prompt and returns the concatenated text parts. */
    suspend fun generateText(
        prompt: String,
        system: String? = null,
        temperature: Float = 0.85f,
        maxOutputTokens: Int = 8192,
        jsonResponse: Boolean = false,
    ): String = generate(
        parts = listOf(GeminiPart(text = prompt)),
        system = system,
        temperature = temperature,
        maxOutputTokens = maxOutputTokens,
        jsonResponse = jsonResponse,
    )

    /**
     * Sends a prompt plus one reference image, for style reading. The image is inlined as base64:
     * references are at most a few megabytes and Gemini's inline limit is well above that.
     */
    suspend fun generateWithImage(
        prompt: String,
        image: GeminiImage,
        system: String? = null,
        options: GeminiPromptOptions = GeminiPromptOptions(),
    ): String = generate(
        parts = listOf(
            GeminiPart(text = prompt),
            GeminiPart(
                inlineData = GeminiInlineData(
                    mimeType = image.mimeType,
                    data = Base64.getEncoder().encodeToString(image.bytes),
                ),
            ),
        ),
        system = system,
        temperature = options.temperature,
        maxOutputTokens = options.maxOutputTokens,
        jsonResponse = options.jsonResponse,
    )

    /** Generates one PNG image. Gemini 2.5 Flash Image returns it as an inline data part. */
    suspend fun generateImage(prompt: String, temperature: Float = 1f): ByteArray {
        val response = post(
            GeminiRequest(
                contents = listOf(GeminiContent(role = "user", parts = listOf(GeminiPart(text = prompt)))),
                generationConfig = GeminiGenerationConfig(
                    temperature = temperature,
                    responseModalities = listOf("IMAGE"),
                ),
            ),
            model = imageModel,
        )
        val part = response.candidates.firstOrNull()?.content?.parts.orEmpty()
            .firstOrNull { it.inlineData != null }
        val inline = part?.inlineData
            ?: fail("Gemini returned no image. Try a shorter, clearer prompt.")
        return try {
            Base64.getDecoder().decode(inline.data)
        } catch (error: IllegalArgumentException) {
            throw AiProviderException("Gemini", null, "Gemini ka image data kharab aaya.", error)
        }
    }

    /** Renders speech with a prebuilt Gemini voice and returns its raw PCM. */
    internal suspend fun generateSpeech(
        text: String,
        voiceName: String,
        speechModel: String = "gemini-2.5-flash-preview-tts",
    ): GeminiSpeech {
        val response = post(
            GeminiRequest(
                contents = listOf(GeminiContent(role = "user", parts = listOf(GeminiPart(text = text)))),
                generationConfig = GeminiGenerationConfig(
                    responseModalities = listOf("AUDIO"),
                    speechConfig = GeminiSpeechConfig(
                        voiceConfig = GeminiVoiceConfig(
                            prebuiltVoiceConfig = GeminiPrebuiltVoice(voiceName = voiceName),
                        ),
                    ),
                ),
            ),
            model = speechModel,
        )
        val inline = response.candidates.firstOrNull()?.content?.parts.orEmpty()
            .mapNotNull { it.inlineData }
            .firstOrNull { it.mimeType.startsWith("audio/") }
            ?: fail("Gemini ne awaaz generate nahi ki.")
        val rate = Regex("rate=(\\d+)").find(inline.mimeType)?.groupValues?.get(1)?.toIntOrNull() ?: 24_000
        val pcm = try {
            Base64.getDecoder().decode(inline.data)
        } catch (error: IllegalArgumentException) {
            throw AiProviderException("Gemini", null, "Gemini ka audio data kharab aaya.", error)
        }
        if (pcm.size < 2) fail("Gemini ne khaali awaaz bheji.")
        return GeminiSpeech(pcm, rate.coerceIn(8_000, 48_000))
    }

    private val imageModel = "gemini-2.5-flash-image"

    private suspend fun generate(
        parts: List<GeminiPart>,
        system: String?,
        temperature: Float,
        maxOutputTokens: Int,
        jsonResponse: Boolean,
    ): String {
        val response = post(
            GeminiRequest(
                contents = listOf(GeminiContent(role = "user", parts = parts)),
                systemInstruction = system?.let { GeminiContent(parts = listOf(GeminiPart(text = it))) },
                generationConfig = GeminiGenerationConfig(
                    temperature = temperature,
                    responseMimeType = if (jsonResponse) "application/json" else null,
                    maxOutputTokens = maxOutputTokens,
                ),
            ),
            model = model,
        )
        response.promptFeedback?.blockReason?.let { reason ->
            throw AiProviderException("Gemini", null, "Gemini ne story block kar di: $reason")
        }
        val candidate = response.candidates.firstOrNull()
            ?: fail("Gemini ne koi jawab nahi diya.")
        val text = candidate.content?.parts.orEmpty().mapNotNull { it.text }.joinToString("").trim()
        if (text.isEmpty()) {
            val reason = candidate.finishReason ?: "empty response"
            throw AiProviderException("Gemini", null, "Gemini ka jawab khaali aaya ($reason).")
        }
        return text
    }

    private suspend fun post(request: GeminiRequest, model: String): GeminiResponse {
        if (apiKey.isBlank()) throw AiProviderException("Gemini", 401, "Gemini API key set nahi hai.")
        val body = json.encodeToString(GeminiRequest.serializer(), request).toByteArray()
        val response: AiHttpResponse = http.post(
            url = "$baseUrl/models/$model:generateContent",
            headers = mapOf("x-goog-api-key" to apiKey),
            body = body,
        )
        requireSuccess("Gemini", response)
        return try {
            json.decodeFromString(GeminiResponse.serializer(), response.text)
        } catch (error: Exception) {
            throw AiProviderException("Gemini", response.status, "Gemini ka jawab samajh nahi aaya.", error)
        }
    }

    private fun fail(message: String): Nothing = throw AiProviderException("Gemini", null, message)
}
