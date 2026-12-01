// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.studio.story

import com.donnclab.kinetiframe.director.story.VoiceProfile
import java.io.File

/** What one rendered voice line produced: the file and how long it really plays. */
data class RenderedVoice(
    val file: File,
    val durationMicros: Long,
)

/**
 * Renders one Hindi line. Implementations may call a cloud provider or the device's offline voice;
 * the installer only cares that the file is a playable audio file and how long it runs, because
 * every later timing (lip sync, clip length, camera pacing) is rebuilt from that real duration.
 */
fun interface HindiVoiceSynthesizer {
    suspend fun synthesize(text: String, voice: VoiceProfile, output: File): RenderedVoice

    companion object {
        /** A synthesizer for previews and tests that never need audio: a silent, one-second WAV. */
        fun silent(): HindiVoiceSynthesizer = HindiVoiceSynthesizer { _, _, output ->
            SilentWav.write(output)
            RenderedVoice(output, 1_000_000L)
        }
    }
}

/** Writes a tiny silent WAV so the installer can be exercised without a speech engine. */
internal object SilentWav {
    private const val SAMPLE_RATE = 8_000
    private const val SECONDS = 1

    fun write(target: File) {
        target.parentFile?.mkdirs()
        val samples = SAMPLE_RATE * SECONDS
        val dataSize = samples * 2
        val header = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(36 + dataSize)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16)
        header.putShort(1)
        header.putShort(1)
        header.putInt(SAMPLE_RATE)
        header.putInt(SAMPLE_RATE * 2)
        header.putShort(2)
        header.putShort(16)
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(dataSize)
        java.io.FileOutputStream(target).use { output ->
            output.write(header.array())
            output.write(ByteArray(dataSize))
        }
    }
}
