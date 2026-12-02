// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.character

import com.donnclab.kinetiframe.director.acting.PerformanceBuilder
import com.donnclab.kinetiframe.director.acting.Viseme
import com.donnclab.kinetiframe.director.story.Emotion
import com.donnclab.kinetiframe.director.style.FlatStylePresets
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FigureFactoryTest {
    private val stage = com.donnclab.kinetiframe.core.document.StageDimensions(1280, 720)

    private fun design(
        id: String = "mira",
        hair: HairStyle = HairStyle.BOB,
        outfit: OutfitStyle = OutfitStyle.DRESS,
        accessory: Accessory = Accessory.NONE,
    ) = CharacterDesign(
        id = id,
        displayName = id.replaceFirstChar { it.uppercase() },
        palette = FlatStylePresets.FlipaClipFlat.palette(0),
        hair = hair,
        outfit = outfit,
        accessory = accessory,
    )

    @Test
    fun `builds a valid human rig with the semantic template bones`() {
        val character = FigureFactory.build(design(), FlatStylePresets.FlipaClipFlat, stage)
        val graph = character.revision.sceneGraph
        assertTrue(
            graph.bones.keys.containsAll(
                setOf(
                    "torso", "head", "eyes", "mouth",
                    "left_upper_arm", "left_forearm", "left_hand",
                    "right_upper_arm", "right_forearm", "right_hand",
                    "left_thigh", "left_shin", "left_foot",
                    "right_thigh", "right_shin", "right_foot",
                ),
            ),
        )
        assertEquals(16, graph.bones.size)
        assertEquals(listOf("torso"), graph.rootBoneIds)
        assertNotNull(graph.figure)
        assertEquals(character.actorId, character.revision.actorId)
        assertEquals(character.revisionId, character.manifest.currentRevisionId)
    }

    @Test
    fun `every style, outfit and hair builds without touching Android`() {
        val hairs = HairStyle.entries
        val outfits = OutfitStyle.entries
        val accessories = Accessory.entries
        var index = 0
        FlatStylePresets.all.forEach { style ->
            repeat(6) {
                val design = design(
                    id = "hero-$index",
                    hair = hairs[index % hairs.size],
                    outfit = outfits[index % outfits.size],
                    accessory = accessories[index % accessories.size],
                )
                FigureFactory.build(design, style, stage)
                index++
            }
        }
    }

    @Test
    fun `mouth and eye variants cover everything the acting layer selects`() {
        val figure = FigureFactory.build(design(), FlatStylePresets.FlipaClipFlat, stage).revision.sceneGraph.figure!!
        val mouth = figure.parts.single { it.boneId == "mouth" }
        Viseme.entries.forEach { viseme ->
            assertTrue(viseme.mouthVariant in mouth.variants, "Missing mouth variant ${viseme.mouthVariant}")
        }
        val eyes = figure.parts.single { it.boneId == "eyes" }
        Emotion.entries.forEach { emotion ->
            assertTrue(
                PerformanceBuilder.eyesFor(emotion) in eyes.variants,
                "Missing eye variant for $emotion",
            )
        }
    }

    @Test
    fun `the right hand is mirrored and the left is not`() {
        val figure = FigureFactory.build(design(), FlatStylePresets.FlipaClipFlat, stage).revision.sceneGraph.figure!!
        assertTrue(figure.parts.single { it.id == "right_hand" }.mirror)
        assertFalse(figure.parts.single { it.id == "left_hand" }.mirror)
        assertEquals("open", figure.selections["eyes"])
    }
}
