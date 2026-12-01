// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.ai.voice

import com.donnclab.kinetiframe.ai.AiProviderException
import com.donnclab.kinetiframe.ai.net.AiHttp
import com.donnclab.kinetiframe.ai.requireSuccess
import com.donnclab.kinetiframe.director.story.VoiceProfile
import com.donnclab.kinetiframe.director.story.VoiceProvider
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * ElevenLabs, the studio's primary voice. PCM output is requested instead of MP3 so the installer
 * can measure exact samples; the WAV wrapper removes any codec dependency from the app.
 */
class ElevenLabsVoiceRenderer(
    private val http: AiHttp,
    private val apiKey: String,
    private val model: String = "eleven_multilingual_v2",
) : VoiceRenderer {
    override val provider = VoiceProvider.ELEVENLABS
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun render(text: String, voice: VoiceProfile): ByteArray {
        if (apiKey.isBlank()) throw AiProviderException("ElevenLabs", 401, "ElevenLabs API key set nahi hai.")
        val voiceId = voice.voiceId?.takeIf { it.isNotBlank() } ?: DEFAULT_VOICE
        val body = json.encodeToString(
            Request.serializer(),
            Request(
                text = text,
                model_id = model,
                voice_settings = VoiceSettings(stability = 0.45f, similarity_boost = 0.8f, style = 0.3f),
            ),
        ).toByteArray()
        val response = http.post(
            url = "$BASE/text-to-speech/$voiceId?output_format=pcm_24000",
            headers = mapOf("xi-api-key" to apiKey),
            body = body,
        )
        requireSuccess("ElevenLabs", response)
        if (response.bytes.size < 2) throw AiProviderException("ElevenLabs", response.status, "ElevenLabs ne khaali awaaz bheji.")
        return WavPcm.wrap(response.bytes, 24_000)
    }

    @Serializable
    private data class Request(
        val text: String,
        val model_id: String,
        val voice_settings: VoiceSettings,
    )

    @Serializable
    private data class VoiceSettings(
        val stability: Float,
        val similarity_boost: Float,
        val style: Float,
    )

    private companion object {
        const val BASE = "https://api.elevenlabs.io/v1"
        const val DEFAULT_VOICE = "21m00Tcm4TlvDq8ikWAM"
    }
}
