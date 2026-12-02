// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.story

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class VoiceCasterTest {
    private fun brief(id: String, age: Int) = CharacterBrief(
        id = id,
        displayName = id.replaceFirstChar { it.uppercase() },
        role = "hero",
        ageHint = age,
        personality = "warm",
    )

    @Test
    fun `a full cast shares no voice`() {
        val cast = VoiceCaster.cast((1..8).map { brief("c$it", 20 + it * 3) }, VoiceProvider.ELEVENLABS)
        assertEquals(8, cast.map { it.voice.voiceId }.distinct().size)
        assertTrue(cast.all { it.voice.provider == VoiceProvider.ELEVENLABS })
        assertTrue(cast.all { it.voice.languageTag == "hi-IN" })
    }

    @Test
    fun `casting the same briefs twice keeps the same voices`() {
        val briefs = listOf(brief("mira", 8), brief("arjun", 38))
        assertEquals(
            VoiceCaster.cast(briefs, VoiceProvider.OPENAI).map { it.voice },
            VoiceCaster.cast(briefs, VoiceProvider.OPENAI).map { it.voice },
        )
    }

    @Test
    fun `young characters get a higher fallback pitch than older ones`() {
        val child = VoiceCaster.cast(listOf(brief("mira", 8)), VoiceProvider.DEVICE).single()
        val elder = VoiceCaster.cast(listOf(brief("dadi", 70)), VoiceProvider.DEVICE).single()
        assertTrue(child.voice.pitch > elder.voice.pitch)
    }

    @Test
    fun `character personality becomes the voice style hint`() {
        val cast = VoiceCaster.cast(
            listOf(CharacterBrief("mira", "Meera", "beti", 8, "curious, bubbly")),
            VoiceProvider.GEMINI,
        ).single()
        assertEquals("curious, bubbly", cast.voice.style)
    }
}
