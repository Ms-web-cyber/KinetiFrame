// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.ai.voice

import com.donnclab.kinetiframe.ai.gemini.GeminiApi
import com.donnclab.kinetiframe.ai.net.AiHttp
import com.donnclab.kinetiframe.director.story.VoiceProfile
import com.donnclab.kinetiframe.director.story.VoiceProvider

/**
 * Gemini's TTS preview. It returns raw PCM, which is wrapped into WAV here. The style string is
 * passed as a natural-language performance note, which is how Gemini controls tone.
 */
class GeminiVoiceRenderer(
    private val http: AiHttp,
    private val apiKey: String,
    private val model: String = "gemini-2.5-flash-preview-tts",
) : VoiceRenderer {
    override val provider = VoiceProvider.GEMINI

    override suspend fun render(text: String, voice: VoiceProfile): ByteArray {
        val api = GeminiApi(http = http, apiKey = apiKey)
        val speaker = voice.voiceId?.takeIf { it.isNotBlank() } ?: "Kore"
        val direction = voice.style?.take(80)?.let { "Perform it with this mood: $it. " }.orEmpty()
        val speech = api.generateSpeech(
            text = "${direction}Say this Hindi line naturally: $text",
            voiceName = speaker,
            speechModel = model,
        )
        return WavPcm.wrap(speech.pcm, speech.sampleRate)
    }
}
