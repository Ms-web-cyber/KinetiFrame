// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.episode

import com.donnclab.kinetiframe.core.actor.document.ActorPlacement
import com.donnclab.kinetiframe.core.actor.rigging.Transform
import com.donnclab.kinetiframe.director.acting.PerformanceBuilder
import com.donnclab.kinetiframe.director.acting.PerformanceRequest
import com.donnclab.kinetiframe.director.backdrop.BackdropComposer
import com.donnclab.kinetiframe.director.camera.CameraPlanner
import com.donnclab.kinetiframe.director.character.CharacterDesigner
import com.donnclab.kinetiframe.director.character.CharacterFactory
import com.donnclab.kinetiframe.director.character.FigureFactory
import com.donnclab.kinetiframe.director.story.DialogueCue
import com.donnclab.kinetiframe.director.story.Emotion
import com.donnclab.kinetiframe.director.story.Screenplay
import com.donnclab.kinetiframe.director.story.StoryRequest
import com.donnclab.kinetiframe.director.style.FlatStylePresets
import com.donnclab.kinetiframe.director.style.StyleProfile
import java.util.UUID
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * The deterministic heart of the studio: story request + screenplay in, an editable episode plan
 * out. No model, network, file or Android type is involved; the Android layer only supplies the
 * screenplay, the voice files and a place to save.
 */
object EpisodeComposer {
    fun compose(
        request: StoryRequest,
        screenplay: Screenplay,
        projectId: String = "story-${UUID.randomUUID()}",
        style: StyleProfile = FlatStylePresets.byId(request.styleId),
        seed: Int = 1,
        nowEpochMs: Long = 0L,
    ): EpisodePlan {
        require(request.cast.isNotEmpty()) { "A story request needs a cast before it can be composed" }
        val shots = screenplay.scenes.flatMap { it.shots }
        require(shots.isNotEmpty()) { "A screenplay needs at least one shot" }
        val totalSeconds = shots.sumOf { it.durationSeconds.toDouble() }
        require(totalSeconds <= 60.0) { "An episode cannot exceed 60 seconds" }
        val fps = request.fps
        val totalFrames = (totalSeconds * fps).roundToInt().coerceIn(1, 1_000)
        val durationMicros = (totalSeconds * 1_000_000.0).roundToLong()

        val knownCharacters = request.cast.map { it.id }.toSet()
        val placed = mutableListOf<PlacedCue>()
        var cursorMicros = 0L
        shots.forEach { shot ->
            val shotMicros = (shot.durationSeconds * 1_000_000.0).roundToLong()
            shot.dialogue.forEach { cue ->
                require(cue.characterId in knownCharacters) {
                    "Dialogue names '${cue.characterId}', who is not in the cast"
                }
                require(cue.startMicros + cue.durationMicros <= shotMicros) {
                    "Line for '${cue.characterId}' runs past its shot"
                }
                placed += PlacedCue(cue = cue, startMicros = cursorMicros + cue.startMicros)
            }
            cursorMicros += shotMicros
        }

        val designs = request.cast.mapIndexed { index, brief ->
            CharacterDesigner.design(brief, style, index, seed)
        }
        val characters = designs.map { design ->
            FigureFactory.build(design, style, request.stage, nowEpochMs)
        }
        val cast = designs.mapIndexed { index, design ->
            val character = characters[index]
            val cues = placed
                .filter { it.cue.characterId == design.id }
                .map { it.cue.copy(startMicros = it.startMicros) }
            val performanceId = "perf-${CharacterFactory.slug(design.id)}-${index + 1}"
            val performanceName = "${design.displayName} acting".take(60)
            val emotion = cues.firstOrNull()?.emotion ?: Emotion.NEUTRAL
            val performance = PerformanceBuilder.build(
                PerformanceRequest(
                    performanceId = performanceId,
                    projectId = projectId,
                    actor = character,
                    displayName = performanceName,
                    durationMicros = durationMicros,
                    cues = cues,
                    emotion = emotion,
                    motion = style.motion,
                    seed = seed + index,
                    createdAtEpochMs = nowEpochMs,
                ),
            )
            val spread = if (designs.size == 1) {
                0f
            } else {
                (index - (designs.size - 1) / 2f) * request.stage.width * 0.24f
            }
            val placement = ActorPlacement(
                placementId = "slot-${CharacterFactory.slug(design.id)}-${index + 1}",
                projectId = projectId,
                performanceId = performanceId,
                startFrame = 0,
                durationFrames = totalFrames,
                transform = Transform(x = spread, y = 0f),
                zIndex = index,
                label = design.displayName,
            ).validate()
            ActorSlot(
                design = design,
                character = character,
                performanceId = performanceId,
                performanceName = performanceName,
                performance = performance,
                cues = cues,
                placement = placement,
            )
        }

        val voices = placed.mapIndexed { index, placedCue ->
            val slotIndex = designs.indexOfFirst { it.id == placedCue.cue.characterId }
            val design = designs[slotIndex]
            val startFrame = (placedCue.startMicros * fps / 1_000_000.0).roundToInt()
            val durationFrames = (placedCue.cue.durationMicros * fps / 1_000_000.0).roundToInt().coerceAtLeast(1)
            require(startFrame + durationFrames <= totalFrames) { "A voice line runs past the episode" }
            VoiceLine(
                clipId = "line-${index + 1}-${CharacterFactory.slug(design.id)}",
                characterId = design.id,
                characterName = design.displayName,
                text = placedCue.cue.text,
                voice = design.voice,
                emotion = placedCue.cue.emotion,
                startMicros = placedCue.startMicros,
                durationMicros = placedCue.cue.durationMicros,
                startFrame = startFrame,
                durationFrames = durationFrames,
                trackIndex = slotIndex % 6,
            )
        }

        return EpisodePlan(
            projectId = projectId,
            title = request.title,
            stage = request.stage,
            fps = fps,
            totalFrames = totalFrames,
            durationMicros = durationMicros,
            style = style,
            screenplay = screenplay,
            backdrop = BackdropComposer.compose(style, seed),
            cast = cast,
            voices = voices,
            cameraShots = CameraPlanner.plan(
                shotSeconds = shots.map { it.durationSeconds },
                fps = fps,
                hints = shots.map { it.camera },
                seed = seed,
            ),
            seed = seed,
        )
    }

    private data class PlacedCue(val cue: DialogueCue, val startMicros: Long)
}
