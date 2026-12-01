// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.ai.voice

import com.donnclab.kinetiframe.director.story.VoiceProfile
import com.donnclab.kinetiframe.director.story.VoiceProvider

/**
 * A cloud voice that returns a complete WAV file. Every provider speaks Hindi with a different
 * timbre; the rest of the studio only sees bytes plus a duration, exactly like the device voice.
 */
interface VoiceRenderer {
    val provider: VoiceProvider

    suspend fun render(text: String, voice: VoiceProfile): ByteArray
}

/** Wraps the raw 16-bit mono PCM that ElevenLabs and Gemini TTS return into a playable WAV. */
object WavPcm {
    fun wrap(pcm: ByteArray, sampleRate: Int, channels: Int = 1, bitsPerSample: Int = 16): ByteArray {
        require(sampleRate in 8_000..48_000) { "Unsupported sample rate" }
        require(channels in 1..2 && bitsPerSample == 16) { "Only 16-bit mono/stereo PCM is supported" }
        val blockAlign = channels * bitsPerSample / 8
        val header = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(36 + pcm.size)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16)
        header.putShort(1)
        header.putShort(channels.toShort())
        header.putInt(sampleRate)
        header.putInt(sampleRate * blockAlign)
        header.putShort(blockAlign.toShort())
        header.putShort(bitsPerSample.toShort())
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(pcm.size)
        return header.array() + pcm
    }
}
