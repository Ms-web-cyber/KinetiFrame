// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.presentation.storystudio

import com.donnclab.kinetiframe.director.story.TasteProfile
import com.donnclab.kinetiframe.director.style.FlatStylePresets
import com.donnclab.kinetiframe.director.style.StyleProfile

/** Frames per second used for every story episode. */
internal const val STORY_FPS = 12

/** Largest reference image the style reader accepts. */
internal const val MAX_REFERENCE_BYTES = 8 * 1024 * 1024

/** The style the user last chose or learned, falling back to the bundled default. */
internal fun resolveStyle(taste: TasteProfile): StyleProfile {
    val preferred = taste.preferredStyleId ?: return FlatStylePresets.FlipaClipFlat
    return taste.learnedStyles[preferred]
        ?: FlatStylePresets.all.firstOrNull { it.id == preferred }
        ?: FlatStylePresets.FlipaClipFlat
}

/** The typed title, or the first line of the story when no title was given. */
internal fun titleOf(state: StoryStudioState): String = state.title.trim()
    .ifBlank { state.story.trim().lineSequence().firstOrNull().orEmpty().take(60) }
    .ifBlank { "Meri Kahani" }
    .take(80)

/** Rejects choices the current backend cannot honour yet, with a concrete next step. */
internal fun validate(state: StoryStudioState, needsKey: Boolean): String? = when {
    state.story.isBlank() -> "Pehle apni kahani ya idea likho."

    // EXACT_COPY, AI_ART and FULL_CONVERSION are experimental; they fall back to the vector
    // path with the learned style so the screen is never a dead end.

    needsKey && !state.hasGeminiKey ->
        "AI episode ke liye Gemini API key chahiye. Neeche keys section mein daalo, ya offline demo chalao."

    else -> null
}
