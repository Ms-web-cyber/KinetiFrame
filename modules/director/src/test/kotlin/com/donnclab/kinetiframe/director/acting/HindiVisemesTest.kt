// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.acting

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HindiVisemesTest {
    @Test
    fun `devanagari syllables map to mouth shapes in order`() {
        assertEquals(
            listOf(Viseme.AA, Viseme.M, Viseme.AA, Viseme.TH, Viseme.E),
            HindiVisemes.units("नमस्ते").map { it.viseme },
        )
    }

    @Test
    fun `roman hindi labials close the lips before the vowel`() {
        assertEquals(
            listOf(Viseme.M, Viseme.AA, Viseme.M, Viseme.AA),
            HindiVisemes.units("papa").map { it.viseme },
        )
    }

    @Test
    fun `words are separated by a short silence`() {
        val units = HindiVisemes.units("मैं ठीक हूँ")
        assertTrue(units.any { it.viseme == Viseme.SILENCE })
        assertTrue(units.count { it.viseme.spoken } >= 3)
    }

    @Test
    fun `roman and devanagari produce the same number of mouth shapes`() {
        val devanagari = HindiVisemes.units("मेरा नाम मीरा है")
        val roman = HindiVisemes.units("mera naam meera hai")
        assertTrue(kotlin.math.abs(devanagari.size - roman.size) <= 2)
        assertTrue(devanagari.any { it.viseme == Viseme.M })
        assertTrue(roman.any { it.viseme == Viseme.M })
    }

    @Test
    fun `estimates stay inside the dialogue limits`() {
        assertTrue(SpeechTiming.estimate("हाँ") >= 900_000L)
        assertTrue(SpeechTiming.estimate("यह एक बहुत लंबी कहानी है जो चलती रहती है") <= 8_000_000L)
    }
}
