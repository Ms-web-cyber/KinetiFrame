// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.story

import com.donnclab.kinetiframe.director.style.StyleProfile

/**
 * A model-written story: who speaks and what the shots are. The request (title, length, language,
 * style and character modes) stays with the caller, so the same draft can be recomposed at another
 * fps or with another voice provider without asking the model again.
 */
data class StoryDraft(
    val cast: List<CharacterBrief>,
    val screenplay: Screenplay,
) {
    init {
        require(cast.isNotEmpty() && cast.size <= 8) { "A draft needs between 1 and 8 characters" }
        require(cast.map { it.id }.distinct().size == cast.size) { "Draft character IDs must be unique" }
        val known = cast.map { it.id }.toSet()
        val spoken = screenplay.scenes.flatMap { it.shots }.flatMap { it.dialogue }
        require(spoken.isNotEmpty()) { "A draft needs at least one spoken line" }
        require(spoken.all { it.characterId in known }) { "Dialogue names a character outside the cast" }
        require(spoken.size <= 48) { "A 60 second episode cannot carry more than 48 lines" }
    }

    fun withCast(briefs: List<CharacterBrief>): StoryDraft = copy(cast = briefs, screenplay = screenplay)
}

/**
 * The story-writing brain. Implementations may call a model (Gemini) or return a canned demo; the
 * studio only depends on this seam, so the offline path and the cloud path share every later step.
 */
interface StoryBrain {
    suspend fun draft(
        request: StoryRequest,
        style: StyleProfile,
        taste: TasteProfile = TasteProfile(),
    ): StoryDraft
}

/**
 * Reads the look of a reference photo or a video keyframe into the same [StyleProfile] the vector
 * artist draws from. Implementations must return a complete, validated profile: editing it later is
 * the user's job, not the next module's.
 */
interface StyleReader {
    suspend fun read(
        image: ByteArray,
        mimeType: String,
        displayName: String,
        base: StyleProfile,
    ): StyleProfile
}

/** Generates one still image (character sheet, backdrop plate) from a text prompt, as PNG bytes. */
interface ImagePainter {
    suspend fun paint(prompt: String, width: Int = 1024, height: Int = 1024): ByteArray
}
