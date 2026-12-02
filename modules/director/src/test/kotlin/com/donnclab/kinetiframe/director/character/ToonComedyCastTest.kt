// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.character

import com.donnclab.kinetiframe.core.document.StageDimensions
import com.donnclab.kinetiframe.director.story.CharacterBrief
import com.donnclab.kinetiframe.director.story.VoiceProfile
import com.donnclab.kinetiframe.director.story.VoiceProvider
import com.donnclab.kinetiframe.director.style.FlatStylePresets
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ToonComedyCastTest {
    private val style = FlatStylePresets.ToonComedy
    private val stage = StageDimensions(1280, 720)

    @Test
    fun `the pack has four distinct family members with big heads`() {
        val cast = ToonComedyCast.all(style)
        assertEquals(4, cast.size)
        assertEquals(
            listOf(
                ToonComedyCast.PAPA_ID,
                ToonComedyCast.MUMMY_ID,
                ToonComedyCast.KID_ID,
                ToonComedyCast.DADI_ID,
            ),
            cast.map { it.id },
        )
        assertEquals(4, cast.map { it.palette }.toSet().size)
        cast.forEach { design ->
            assertTrue(design.proportions.head >= 1.12f, "${design.displayName} needs a bigger head")
            assertTrue(design.displayName.isNotBlank())
        }
    }

    @Test
    fun `briefs map to the right family archetype`() {
        assertArchetype(
            ToonComedyCast.designFor(brief("papa", "Rajesh", "papa, strict father"), style),
            paletteIndex = 0,
            hair = HairStyle.SHORT,
            outfit = OutfitStyle.KURTA,
            accessory = Accessory.NONE,
        )
        assertArchetype(
            ToonComedyCast.designFor(brief("maa", "Sunita", "mother, caring mummy"), style),
            paletteIndex = 1,
            hair = HairStyle.BUN,
            outfit = OutfitStyle.KURTA,
            accessory = Accessory.EARRINGS,
        )
        assertArchetype(
            ToonComedyCast.designFor(brief("beta", "Chhotu", "beta, school child"), style),
            paletteIndex = 2,
            hair = HairStyle.BOB,
            outfit = OutfitStyle.SHIRT_TROUSERS,
            accessory = Accessory.CAP,
        )
        assertArchetype(
            ToonComedyCast.designFor(brief("dadi", "Kamla", "dadi, grandmother"), style),
            paletteIndex = 3,
            hair = HairStyle.BUN,
            outfit = OutfitStyle.KURTA,
            accessory = Accessory.GLASSES,
        )
    }

    @Test
    fun `a brief that is not family keeps the normal designer`() {
        val stranger = brief("villain", "Doctor Dang", "villain, mad scientist")
        assertNull(ToonComedyCast.designFor(stranger, style))
        assertNotEquals(
            ToonComedyCast.PAPA_ID,
            CharacterDesigner.design(stranger, style, 0).id,
        )
    }

    @Test
    fun `a custom voice wins over the preset voice`() {
        val custom = VoiceProfile(
            provider = VoiceProvider.ELEVENLABS,
            voiceId = "voice-1",
            pitch = 1.1f,
            rate = 0.9f,
        )
        val design = ToonComedyCast.designFor(brief("maa", "Sunita", "mother", custom), style)
        assertNotNull(design)
        assertEquals(VoiceProvider.ELEVENLABS, design!!.voice.provider)
        assertEquals("voice-1", design.voice.voiceId)
        assertEquals(1.1f, design.voice.pitch)
    }

    @Test
    fun `the designer uses the pack only for the toon comedy style`() {
        val papa = brief("papa", "Rajesh", "papa, strict father")
        val toon = CharacterDesigner.design(papa, style, 0)
        assertEquals("papa", toon.id)
        assertEquals(style.palette(0), toon.palette)
        assertEquals(1.18f, toon.proportions.head)

        val normal = CharacterDesigner.design(papa, FlatStylePresets.FlipaClipFlat, 0)
        assertNotEquals(1.18f, normal.proportions.head)
    }

    @Test
    fun `the toon comedy style is registered by id`() {
        assertEquals(
            FlatStylePresets.ToonComedy,
            FlatStylePresets.byId(FlatStylePresets.TOON_COMEDY_ID),
        )
    }

    @Test
    fun `every family member builds a valid rig`() {
        ToonComedyCast.all(style).forEach { design ->
            FigureFactory.build(design, style, stage)
        }
    }

    private fun assertArchetype(
        design: CharacterDesign?,
        paletteIndex: Int,
        hair: HairStyle,
        outfit: OutfitStyle,
        accessory: Accessory,
    ) {
        assertNotNull(design)
        assertEquals(style.palette(paletteIndex), design!!.palette)
        assertEquals(hair, design.hair)
        assertEquals(outfit, design.outfit)
        assertEquals(accessory, design.accessory)
    }

    private fun brief(
        id: String,
        name: String,
        role: String,
        voice: VoiceProfile = VoiceProfile(),
    ) = CharacterBrief(id = id, displayName = name, role = role, voice = voice)
}
