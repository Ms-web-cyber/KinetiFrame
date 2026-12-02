// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.episode

import com.donnclab.kinetiframe.core.document.ActorPlacementReference
import com.donnclab.kinetiframe.core.document.AssetKind
import com.donnclab.kinetiframe.core.document.AudioClipPlacement
import com.donnclab.kinetiframe.core.document.Layer
import com.donnclab.kinetiframe.core.document.ProjectAsset
import com.donnclab.kinetiframe.core.document.ProjectDocument
import com.donnclab.kinetiframe.core.document.ProjectSaveDocument

/**
 * Joins a plan with the files `:studio` has actually written. The director never invents an
 * absolute path: the installer passes the backdrop PNG and every voice WAV, and this builds the
 * exact `document.json` the normal project loader reads back.
 */
object ProjectAssembler {
    fun assemble(
        plan: EpisodePlan,
        backdropSourcePath: String,
        voiceSourcePaths: Map<String, String>,
    ): AssembledEpisode {
        require(backdropSourcePath.isNotBlank()) { "The backdrop image has no path" }
        val backgroundId = "background-${plan.projectId}"
        val assets = linkedMapOf<String, ProjectAsset>(
            backgroundId to ProjectAsset(
                id = backgroundId,
                kind = AssetKind.IMPORTED_IMAGE,
                sourcePath = backdropSourcePath,
                width = plan.stage.width,
                height = plan.stage.height,
            ),
        )
        val clips = linkedMapOf<String, AudioClipPlacement>()
        plan.voices.forEach { line ->
            val path = requireNotNull(voiceSourcePaths[line.clipId]) { "Missing voice audio for ${line.clipId}" }
            val assetId = "audio-${line.clipId}"
            assets[assetId] = ProjectAsset(
                id = assetId,
                kind = AssetKind.AUDIO,
                sourcePath = path,
                width = 0,
                height = 0,
            )
            clips[line.clipId] = AudioClipPlacement(
                clipId = line.clipId,
                assetId = assetId,
                trackIndex = line.trackIndex,
                label = "${line.characterName}: ${line.text.take(42)}",
                startFrame = line.startFrame,
                durationFrames = line.durationFrames,
                sourceDurationMicros = line.durationMicros,
                waveformPeaks = emptyList(),
            )
        }
        val placements = plan.cast.associate { slot ->
            val placement = slot.placement
            placement.placementId to ActorPlacementReference(
                placementId = placement.placementId,
                performanceId = placement.performanceId,
                actorId = slot.character.actorId,
                actorRevisionId = slot.character.revisionId,
                label = placement.label ?: slot.design.displayName,
                startFrame = placement.startFrame,
                durationFrames = placement.durationFrames,
                repeatCount = placement.repeatCount,
                zIndex = placement.zIndex,
                transform = placement.transform,
            )
        }
        val mainLayer = Layer(name = "Main Layer", id = "main")
        val project = ProjectDocument(
            version = 1,
            id = plan.projectId,
            stage = plan.stage,
            fps = plan.fps,
            layers = listOf(mainLayer),
            assets = assets,
            actorPlacements = placements,
            backgroundAssetId = backgroundId,
            audioClips = clips,
            cameraShots = plan.cameraShots,
        )
        val document = ProjectSaveDocument(
            project = project,
            frameLayers = (0 until plan.totalFrames).associateWith { listOf(mainLayer) },
            totalFrames = plan.totalFrames,
            activeLayerIndex = 0,
        )
        return AssembledEpisode(plan = plan, document = document)
    }
}
