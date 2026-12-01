// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.episode

import com.donnclab.kinetiframe.core.document.camera.CameraShots
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DemoEpisodeTest {
    private val json = Json { ignoreUnknownKeys = false }

    @Test
    fun `the demo plans a 24 second two character episode`() {
        val plan = DemoEpisodeFactory.plan()
        assertEquals(DemoEpisodeFactory.TOTAL_FRAMES, plan.totalFrames)
        assertEquals(24_000_000L, plan.durationMicros)
        assertEquals(12, plan.fps)
        assertEquals(2, plan.cast.size)
        assertEquals(listOf("mira", "arjun"), plan.cast.map { it.design.id })
        assertTrue(plan.voices.size >= 4)
        assertEquals(2, plan.voices.map { it.voice.pitch }.distinct().size)
        assertEquals(4, plan.cameraShots.size)
        CameraShots.validate(plan.cameraShots)
        assertEquals(0, plan.cameraShots.first().startFrame)
        assertEquals(plan.totalFrames, plan.cameraShots.last().endFrame)
    }

    @Test
    fun `each character owns a separate performance with matching dialogue`() {
        val plan = DemoEpisodeFactory.plan()
        plan.cast.forEach { slot ->
            assertNotNull(slot.character.revision.sceneGraph.figure)
            assertEquals(plan.durationMicros, slot.performance.durationMicros)
            assertEquals(slot.character.actorId, slot.performance.actorId)
            assertEquals(slot.character.revisionId, slot.performance.actorRevisionId)
            assertEquals(2, slot.cues.size)
            assertTrue(slot.cues.all { it.characterId == slot.design.id })
            assertTrue(slot.performance.poseKeys.isNotEmpty())
            assertTrue(slot.performance.artworkKeys.isNotEmpty())
        }
        val mira = plan.cast.single { it.design.id == "mira" }
        val arjun = plan.cast.single { it.design.id == "arjun" }
        assertTrue(mira.placement.transform.x < 0f)
        assertTrue(arjun.placement.transform.x > 0f)
        assertEquals(2, plan.voices.map { it.trackIndex }.distinct().size)
    }

    @Test
    fun `assembled document is a valid project that round trips through JSON`() {
        val document = DemoEpisodeFactory.document()
        assertEquals(DemoEpisodeFactory.TOTAL_FRAMES, document.totalFrames)
        assertEquals(12, document.project.fps)
        assertTrue(document.project.actorPlacements.isNotEmpty())
        assertTrue(document.project.audioClips.isNotEmpty())
        assertEquals(4, document.project.audioClips.size)
        assertTrue(document.project.assets.values.any { it.sourcePath?.endsWith("backdrop.png") == true })
        assertNotNull(document.project.backgroundAssetId)
        assertEquals(2, document.project.actorPlacements.size)
        assertEquals(4, document.project.cameraShots.size)

        val encoded = json.encodeToString(document)
        val decoded = json.decodeFromString<com.donnclab.kinetiframe.core.document.ProjectSaveDocument>(encoded)
        assertEquals(document, decoded)
    }

    @Test
    fun `a line that runs past its shot is rejected`() {
        val screenplay = DemoEpisodeFactory.screenplay
        val broken = screenplay.copy(
            scenes = screenplay.scenes.mapIndexed { sceneIndex, scene ->
                if (sceneIndex != 0) {
                    scene
                } else {
                    scene.copy(
                        shots = scene.shots.mapIndexed { shotIndex, shot ->
                            if (shotIndex != 0) {
                                shot
                            } else {
                                shot.copy(
                                    dialogue = shot.dialogue.map { it.copy(durationMicros = 9_000_000L) },
                                )
                            }
                        },
                    )
                }
            },
        )
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException::class.java) {
            EpisodeComposer.compose(
                request = DemoEpisodeFactory.request,
                screenplay = broken,
                projectId = "story-broken",
            )
        }
    }
}
