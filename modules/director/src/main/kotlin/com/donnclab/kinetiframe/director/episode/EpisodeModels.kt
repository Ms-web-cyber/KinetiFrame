// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.episode

import com.donnclab.kinetiframe.core.actor.document.ActorPlacement
import com.donnclab.kinetiframe.core.actor.document.PerformanceDocument
import com.donnclab.kinetiframe.core.document.ProjectSaveDocument
import com.donnclab.kinetiframe.core.document.StageDimensions
import com.donnclab.kinetiframe.core.document.camera.CameraShot
import com.donnclab.kinetiframe.director.backdrop.Backdrop
import com.donnclab.kinetiframe.director.character.CharacterDesign
import com.donnclab.kinetiframe.director.character.GeneratedCharacter
import com.donnclab.kinetiframe.director.story.DialogueCue
import com.donnclab.kinetiframe.director.story.Emotion
import com.donnclab.kinetiframe.director.story.Screenplay
import com.donnclab.kinetiframe.director.story.VoiceProfile
import com.donnclab.kinetiframe.director.style.StyleProfile

/** One character and everything the installer must save for it, in dependency order. */
data class ActorSlot(
    val design: CharacterDesign,
    val character: GeneratedCharacter,
    val performanceId: String,
    val performanceName: String,
    val performance: PerformanceDocument,
    val cues: List<DialogueCue>,
    val placement: ActorPlacement,
)

/** One line the installer must synthesize and place on an audio lane. */
data class VoiceLine(
    val clipId: String,
    val characterId: String,
    val characterName: String,
    val text: String,
    val voice: VoiceProfile,
    val emotion: Emotion,
    val startMicros: Long,
    val durationMicros: Long,
    val startFrame: Int,
    val durationFrames: Int,
    val trackIndex: Int,
)

/**
 * The complete, platform-free result of planning an episode. It references no file paths: the
 * Android installer writes the backdrop PNG and voice WAVs, then [ProjectAssembler] turns the plan
 * plus those paths into the project document that is actually saved.
 */
data class EpisodePlan(
    val projectId: String,
    val title: String,
    val stage: StageDimensions,
    val fps: Int,
    val totalFrames: Int,
    val durationMicros: Long,
    val style: StyleProfile,
    val screenplay: Screenplay,
    val backdrop: Backdrop,
    val cast: List<ActorSlot>,
    val voices: List<VoiceLine>,
    val cameraShots: List<CameraShot>,
    val seed: Int,
) {
    init {
        require(projectId.isNotBlank()) { "Episode needs a project id" }
        require(title.isNotBlank()) { "Episode needs a title" }
        require(fps in 1..30) { "Invalid project FPS" }
        require(totalFrames in 1..1_000) { "A project must have between 1 and 1000 frames" }
        require(durationMicros > 0) { "Episode needs a positive duration" }
        require(cast.isNotEmpty()) { "An episode needs at least one character" }
        require(cast.map { it.design.id }.distinct().size == cast.size) { "Character IDs must be unique" }
        require(voices.all { it.trackIndex in 0..5 }) { "Voice lanes must stay within the six audio tracks" }
    }
}

/** Result handed to the UI after a successful headless assembly. */
data class AssembledEpisode(
    val plan: EpisodePlan,
    val document: ProjectSaveDocument,
)
