// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.episode

import com.donnclab.kinetiframe.director.character.Accessory
import com.donnclab.kinetiframe.director.style.FlatStylePresets
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ToonComedyDemoFactoryTest {
    @Test
    fun `the demo is a sixteen second family episode`() {
        val request = ToonComedyDemoFactory.request
        assertEquals(FlatStylePresets.TOON_COMEDY_ID, request.styleId)
        assertEquals(4, request.cast.size)
        assertEquals(16, request.targetSeconds)
        assertEquals(12, request.fps)

        val shots = ToonComedyDemoFactory.screenplay.scenes.flatMap { it.shots }
        assertEquals(4, shots.size)
        assertEquals(16.25f, shots.sumOf { it.durationSeconds.toDouble() }.toFloat())
        assertEquals(4, shots.sumOf { it.dialogue.size })
    }

    @Test
    fun `the plan casts all four family members with their pack designs`() {
        val plan = ToonComedyDemoFactory.plan()
        assertEquals(ToonComedyDemoFactory.PROJECT_ID, plan.projectId)
        assertEquals(ToonComedyDemoFactory.TOTAL_FRAMES, plan.totalFrames)
        assertEquals(FlatStylePresets.TOON_COMEDY_ID, plan.style.id)
        assertEquals(4, plan.cast.size)
        assertEquals(4, plan.voices.size)

        val byId = plan.cast.associateBy { it.design.id }
        assertEquals(1.18f, byId.getValue("papa").design.proportions.head)
        assertEquals(1.12f, byId.getValue("mummy").design.proportions.head)
        assertEquals(1.32f, byId.getValue("chhotu").design.proportions.head)
        assertEquals(1.22f, byId.getValue("dadi").design.proportions.head)
        assertEquals(Accessory.CAP, byId.getValue("chhotu").design.accessory)
        assertEquals(Accessory.GLASSES, byId.getValue("dadi").design.accessory)
    }

    @Test
    fun `every voice line sits inside the episode`() {
        val plan = ToonComedyDemoFactory.plan()
        plan.voices.forEach { line ->
            assertTrue(line.startFrame >= 0, "${line.clipId} starts before frame zero")
            assertTrue(
                line.startFrame + line.durationFrames <= plan.totalFrames,
                "${line.clipId} runs past the episode",
            )
            assertTrue(line.text.isNotBlank())
        }
    }

    @Test
    fun `the document assembles without touching disk`() {
        val document = ToonComedyDemoFactory.document()
        assertEquals(ToonComedyDemoFactory.PROJECT_ID, document.project.id)
        assertEquals(ToonComedyDemoFactory.TOTAL_FRAMES, document.totalFrames)
        assertEquals(4, document.project.actorPlacements.size)
    }
}
