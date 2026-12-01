// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.ai.voice

import com.donnclab.kinetiframe.ai.AiProviderException
import com.donnclab.kinetiframe.ai.net.AiHttp
import com.donnclab.kinetiframe.ai.requireSuccess
import com.donnclab.kinetiframe.director.story.VoiceProfile
import com.donnclab.kinetiframe.director.story.VoiceProvider
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** OpenAI's speech endpoint. It returns WAV directly, so only the duration must be read later. */
class OpenAiVoiceRenderer(
    private val http: AiHttp,
    private val apiKey: String,
    private val model: String = "gpt-4o-mini-tts",
) : VoiceRenderer {
    override val provider = VoiceProvider.OPENAI

    override suspend fun render(text: String, voice: VoiceProfile): ByteArray {
        if (apiKey.isBlank()) throw AiProviderException("OpenAI", 401, "OpenAI API key set nahi hai.")
        val payload = buildJsonObject {
            put("model", model)
            put("input", text)
            put("voice", voice.voiceId?.takeIf { it.isNotBlank() } ?: "nova")
            put("response_format", "wav")
            voice.style?.take(80)?.let { mood ->
                put("instructions", "Speak Hindi warmly and clearly. Character mood: $mood")
            }
        }
        val response = http.post(
            url = "$BASE/audio/speech",
            headers = mapOf("Authorization" to "Bearer $apiKey"),
            body = payload.toString().toByteArray(),
        )
        requireSuccess("OpenAI", response)
        if (response.bytes.size < 44) {
            throw AiProviderException("OpenAI", response.status, "OpenAI ne khaali awaaz bheji.")
        }
        return response.bytes
    }

    private companion object {
        const val BASE = "https://api.openai.com/v1"
    }
}
