// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.ai.voice

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class WavPcmTest {
    @Test
    fun `a header describes the pcm it wraps`() {
        val pcm = ByteArray(480)
        val wav = WavPcm.wrap(pcm, 24_000)
        assertEquals(44 + pcm.size, wav.size)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
        val buffer = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(36 + pcm.size, buffer.getInt(4))
        assertEquals(24_000, buffer.getInt(24))
        assertEquals(48_000, buffer.getInt(28))
        assertEquals(pcm.size, buffer.getInt(40))
    }

    @Test
    fun `impossible sample rates are rejected`() {
        assertThrows(IllegalArgumentException::class.java) { WavPcm.wrap(ByteArray(2), 1_000) }
    }
}
