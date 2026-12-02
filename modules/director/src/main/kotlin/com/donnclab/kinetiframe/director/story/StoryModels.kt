// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.story

import com.donnclab.kinetiframe.core.document.StageDimensions
import kotlinx.serialization.Serializable

@Serializable
enum class StoryLanguage { HINDI, HINGLISH }

@Serializable
enum class ReferenceVideoMode { STYLE_ONLY, STORY_AND_STYLE, FULL_CONVERSION }

@Serializable
enum class CharacterLookMode { STYLE_INSPIRED, EXACT_COPY }

@Serializable
enum class ArtMode { VECTOR, AI_ART }

@Serializable
enum class Emotion { NEUTRAL, HAPPY, SAD, ANGRY, SURPRISED, THOUGHTFUL, EXCITED, CALM }

@Serializable
enum class VoiceProvider { DEVICE, GEMINI, ELEVENLABS, OPENAI }

/**
 * How one character should sound. Provider IDs are opaque: a device TTS voice, an ElevenLabs
 * voice ID or a Gemini speaker name. Pitch/rate remain useful even when the provider changes.
 */
@Serializable
data class VoiceProfile(
    val provider: VoiceProvider = VoiceProvider.DEVICE,
    val voiceId: String? = null,
    val languageTag: String = "hi-IN",
    val pitch: Float = 1f,
    val rate: Float = 1f,
    val style: String? = null,
) {
    init {
        require(languageTag.isNotBlank() && languageTag.length <= 16) { "Invalid voice language" }
        require(pitch.isFinite() && pitch in 0.5f..2f) { "Voice pitch must stay between 0.5 and 2" }
        require(rate.isFinite() && rate in 0.5f..2f) { "Voice rate must stay between 0.5 and 2" }
        require(voiceId == null || voiceId.length <= 80) { "Voice ID is too long" }
        require(style == null || style.length <= 80) { "Voice style is too long" }
    }
}

/** One spoken line, already placed on the episode timeline. */
@Serializable
data class DialogueCue(
    val characterId: String,
    val text: String,
    val startMicros: Long,
    val durationMicros: Long,
    val emotion: Emotion = Emotion.NEUTRAL,
) {
    init {
        require(characterId.isNotBlank() && characterId.length <= 80) { "Invalid dialogue character" }
        require(text.isNotBlank() && text.length <= 1_000) { "Dialogue must contain 1–1000 characters" }
        require(startMicros >= 0) { "Dialogue cannot start before the episode" }
        require(durationMicros in 1..120_000_000L) { "Dialogue duration is out of range" }
    }

    val endMicros: Long get() = startMicros + durationMicros
}

/** What the AI brain should cast before it writes a screenplay. */
@Serializable
data class CharacterBrief(
    val id: String,
    val displayName: String,
    val role: String,
    val ageHint: Int? = null,
    val personality: String = "",
    val voice: VoiceProfile = VoiceProfile(),
) {
    init {
        require(id.isNotBlank() && id.length <= 80) { "Invalid character ID" }
        require(displayName.isNotBlank() && displayName.length <= 60) { "Character name must contain 1–60 characters" }
        require(role.isNotBlank() && role.length <= 80) { "Character role must contain 1–80 characters" }
        require(ageHint == null || ageHint in 1..120) { "Invalid character age" }
        require(personality.length <= 240) { "Character personality is too long" }
    }
}

/**
 * The user's request. It is intentionally provider-neutral so the same request can be fulfilled by
 * a cloud model, a local template or the offline demo.
 */
@Serializable
data class StoryRequest(
    val title: String,
    val logline: String,
    val language: StoryLanguage = StoryLanguage.HINDI,
    val targetSeconds: Int = 45,
    val fps: Int = 12,
    val stage: StageDimensions = StageDimensions.LandscapeHd,
    val styleId: String = "flipaclip-flat",
    val cast: List<CharacterBrief> = emptyList(),
    val referenceUri: String? = null,
    val referenceMode: ReferenceVideoMode = ReferenceVideoMode.STYLE_ONLY,
    val lookMode: CharacterLookMode = CharacterLookMode.STYLE_INSPIRED,
    val artMode: ArtMode = ArtMode.VECTOR,
) {
    init {
        require(title.isNotBlank() && title.length <= 80) { "Story title must contain 1–80 characters" }
        require(logline.isNotBlank() && logline.length <= 1_000) { "Story logline must contain 1–1000 characters" }
        require(targetSeconds in 5..60) { "An episode must target 5–60 seconds; split longer stories" }
        require(fps in 1..30) { "Project FPS must be between 1 and 30" }
        require(targetSeconds * fps <= 1_000) { "The project format caps an episode at 1000 frames" }
        require(cast.size <= 8) { "An episode supports at most 8 speaking characters" }
        require(cast.map { it.id }.distinct().size == cast.size) { "Character IDs must be unique" }
        require(referenceUri == null || referenceUri.length <= 2_000) { "Reference URI is too long" }
    }
}

/** A scene heading and its ordered shots; the same shape a Gemini JSON response is validated into. */
@Serializable
data class ScreenplayScene(
    val heading: String,
    val location: String,
    val timeOfDay: String,
    val shots: List<ScreenplayShot>,
) {
    init {
        require(heading.isNotBlank() && heading.length <= 120) { "Invalid scene heading" }
        require(location.isNotBlank() && location.length <= 120) { "Invalid scene location" }
        require(timeOfDay.isNotBlank() && timeOfDay.length <= 40) { "Invalid scene time" }
        require(shots.isNotEmpty() && shots.size <= 32) { "A scene needs between 1 and 32 shots" }
    }
}

@Serializable
data class ScreenplayShot(
    val id: String,
    val action: String,
    val camera: String = "PUSH_IN",
    val durationSeconds: Float = 4f,
    val dialogue: List<DialogueCue> = emptyList(),
) {
    init {
        require(id.isNotBlank() && id.length <= 80) { "Invalid shot ID" }
        require(action.isNotBlank() && action.length <= 600) { "Shot action must contain 1–600 characters" }
        require(camera.length <= 40) { "Camera description is too long" }
        require(durationSeconds.isFinite() && durationSeconds in 1f..30f) {
            "Shot duration must stay between 1 and 30 seconds"
        }
        require(dialogue.size <= 32) { "A shot supports at most 32 dialogue lines" }
    }
}

@Serializable
data class Screenplay(val title: String, val logline: String, val scenes: List<ScreenplayScene>) {
    init {
        require(title.isNotBlank() && title.length <= 80) { "Invalid screenplay title" }
        require(logline.isNotBlank() && logline.length <= 1_000) { "Invalid screenplay logline" }
        require(scenes.isNotEmpty() && scenes.size <= 24) { "A screenplay needs between 1 and 24 scenes" }
    }
}
