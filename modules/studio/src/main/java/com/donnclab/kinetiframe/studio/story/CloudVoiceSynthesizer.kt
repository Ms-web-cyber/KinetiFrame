// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.studio.story

import com.donnclab.kinetiframe.ai.AiCredentials
import com.donnclab.kinetiframe.ai.net.AiHttp
import com.donnclab.kinetiframe.ai.voice.ElevenLabsVoiceRenderer
import com.donnclab.kinetiframe.ai.voice.GeminiVoiceRenderer
import com.donnclab.kinetiframe.ai.voice.OpenAiVoiceRenderer
import com.donnclab.kinetiframe.ai.voice.VoiceRenderer
import com.donnclab.kinetiframe.data.storage.DurableFile
import com.donnclab.kinetiframe.director.story.VoiceProfile
import com.donnclab.kinetiframe.director.story.VoiceProvider
import com.donnclab.kinetiframe.media.audio.AudioDurations
import kotlinx.coroutines.CancellationException
import java.io.File
import java.io.IOException

/**
 * Routes each line to its chosen cloud voice, falling back to the device engine whenever the key
 * is missing, the network is down or the provider returns an unreadable file. A story always gets
 * audio: the fallback is per line, so one failed request does not silence a whole episode.
 */
class CloudVoiceSynthesizer(
    private val device: HindiVoiceSynthesizer,
    private val credentials: () -> AiCredentials,
    private val http: AiHttp,
) : HindiVoiceSynthesizer {
    override suspend fun synthesize(text: String, voice: VoiceProfile, output: File): RenderedVoice {
        val key = credentials().forProvider(voice.provider)
        if (key.isBlank() || voice.provider == VoiceProvider.DEVICE) {
            return device.synthesize(text, voice, output)
        }
        return try {
            val renderer = rendererFor(voice.provider, key)
                ?: return device.synthesize(text, voice, output)
            val wav = renderer.render(text, voice)
            output.parentFile?.mkdirs()
            DurableFile.write(output) { it.write(wav) }
            val duration = AudioDurations.readMicros(output.absolutePath)
            if (duration <= 0) throw IOException("${voice.provider} produced an unreadable audio file")
            RenderedVoice(output, duration)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            device.synthesize(text, voice, output)
        }
    }

    private fun rendererFor(provider: VoiceProvider, key: String): VoiceRenderer? = when (provider) {
        VoiceProvider.ELEVENLABS -> ElevenLabsVoiceRenderer(http, key)
        VoiceProvider.OPENAI -> OpenAiVoiceRenderer(http, key)
        VoiceProvider.GEMINI -> GeminiVoiceRenderer(http, key)
        VoiceProvider.DEVICE -> null
    }
}
