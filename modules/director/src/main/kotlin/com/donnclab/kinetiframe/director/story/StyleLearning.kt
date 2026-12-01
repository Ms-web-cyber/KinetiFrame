// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.story

import com.donnclab.kinetiframe.director.style.CharacterPalette
import com.donnclab.kinetiframe.director.style.MotionStyle
import com.donnclab.kinetiframe.director.style.StyleProfile
import kotlinx.serialization.Serializable

/**
 * One correction the user made to a style. Only deltas are stored, so a preset update does not
 * erase taste; [StyleLearning.apply] re-applies them on top of the newest profile.
 */
@Serializable
data class StyleAdjustment(
    val lineWidth: Float? = null,
    val backgroundComplexity: Float? = null,
    val motion: MotionStyle? = null,
    /** Palette indices in the user's preferred order; the first one is used for the lead. */
    val paletteOrder: List<Int> = emptyList(),
    /** Character whose look the user kept adjusting, if any. */
    val favouriteCharacter: String? = null,
) {
    init {
        require(lineWidth == null || (lineWidth.isFinite() && lineWidth in 1f..12f)) { "Invalid line width" }
        require(backgroundComplexity == null || backgroundComplexity in 0f..1f) { "Invalid background detail" }
        require(paletteOrder.all { it >= 0 } && paletteOrder.size <= 24) { "Invalid palette order" }
        require(favouriteCharacter == null || favouriteCharacter.length <= 60) { "Character name is too long" }
    }
}

/**
 * What the studio remembers about this user. It is deliberately small, human-readable JSON: the
 * "self-evolution" is a persistent taste memory, not on-device model training. A new episode applies
 * it silently, and the story prompt receives [storyNotes] as additional direction.
 */
@Serializable
data class TasteProfile(
    val preferredStyleId: String? = null,
    val preferredVoiceProvider: VoiceProvider? = null,
    val adjustments: Map<String, StyleAdjustment> = emptyMap(),
    /** Styles read from references. They live beside the presets and survive app restarts. */
    val learnedStyles: Map<String, StyleProfile> = emptyMap(),
    val storyNotes: List<String> = emptyList(),
    /** Versioned agent policy: bumped on every successful evolution. */
    val agentVersion: Int = 1,
    val promptTemplates: List<String> = emptyList(),
    val outcomes: List<String> = emptyList(),
    val updatedAtEpochMs: Long = 0L,
) {
    init {
        require(preferredStyleId == null || preferredStyleId.length <= 60)
        require(adjustments.size <= 24)
        require(learnedStyles.size <= 8)
        require(learnedStyles.all { (id, style) -> id == style.id })
        require(storyNotes.size <= 40)
        require(storyNotes.all { it.isNotBlank() && it.length <= 160 })
        require(agentVersion >= 1)
        require(promptTemplates.size <= 24)
        require(promptTemplates.all { it.isNotBlank() && it.length <= 240 })
        require(outcomes.size <= 64)
        require(outcomes.all { it.isNotBlank() && it.length <= 240 })
    }

    /** Notes for the story model: recent global direction plus anything learned about this style. */
    fun directionFor(styleId: String): List<String> = buildList {
        addAll(storyNotes.takeLast(6))
        adjustments[styleId]?.favouriteCharacter?.let {
            add("The user keeps refining $it's look; keep that role central.")
        }
    }.distinct()
}

object StyleLearning {
    fun apply(profile: StyleProfile, taste: TasteProfile): StyleProfile {
        val adjustment = taste.adjustments[profile.id] ?: return profile
        val palettes = when {
            adjustment.paletteOrder.isEmpty() -> profile.palettes

            else -> {
                val ordered = adjustment.paletteOrder.filter { it in profile.palettes.indices }.distinct()
                    .map { profile.palettes[it] }
                (ordered + profile.palettes).distinctBy(::paletteKey).ifEmpty { profile.palettes }
            }
        }
        return profile.copy(
            lineWidth = adjustment.lineWidth ?: profile.lineWidth,
            backgroundComplexity = adjustment.backgroundComplexity ?: profile.backgroundComplexity,
            motion = adjustment.motion ?: profile.motion,
            palettes = palettes,
        )
    }

    fun record(style: StyleProfile, taste: TasteProfile, adjustment: StyleAdjustment, nowEpochMs: Long): TasteProfile =
        taste.copy(
            preferredStyleId = style.id,
            adjustments = taste.adjustments + (style.id to merge(taste.adjustments[style.id], adjustment)),
            updatedAtEpochMs = nowEpochMs,
        )

    fun learn(style: StyleProfile, taste: TasteProfile, from: StyleProfile, nowEpochMs: Long): TasteProfile = record(
        style = style,
        taste = taste,
        adjustment = StyleAdjustment(
            lineWidth = from.lineWidth.takeIf { it != style.lineWidth },
            backgroundComplexity = from.backgroundComplexity.takeIf { it != style.backgroundComplexity },
            motion = from.motion.takeIf { it != style.motion },
            paletteOrder = from.palettes.mapNotNull { palette ->
                style.palettes.indexOfFirst { paletteKey(it) == paletteKey(palette) }.takeIf { it >= 0 }
            },
        ),
        nowEpochMs = nowEpochMs,
    )

    /** Keeps the newest eight reference styles; an older one is dropped rather than growing forever. */
    fun rememberStyle(taste: TasteProfile, style: StyleProfile, nowEpochMs: Long): TasteProfile {
        val merged = (taste.learnedStyles + (style.id to style)).entries.toList().takeLast(8)
            .associate { it.key to it.value }
        return taste.copy(
            learnedStyles = merged,
            preferredStyleId = style.id,
            updatedAtEpochMs = nowEpochMs,
        )
    }

    fun evolve(
        taste: TasteProfile,
        note: String,
        style: StyleProfile,
        provider: VoiceProvider,
        success: Boolean,
        nowEpochMs: Long,
    ): TasteProfile {
        val clean = note.trim().take(240)
        val outcome = "${if (success) "OK" else "FAIL"}: ${clean.ifBlank { style.id }}"
        return taste.copy(
            preferredStyleId = style.id,
            preferredVoiceProvider = provider,
            agentVersion = taste.agentVersion + 1,
            outcomes = (taste.outcomes + outcome).takeLast(64),
            updatedAtEpochMs = nowEpochMs,
        )
    }

    fun withNote(taste: TasteProfile, note: String, nowEpochMs: Long): TasteProfile {
        val clean = note.trim().take(160)
        require(clean.isNotBlank()) { "A story note cannot be empty" }
        return taste.copy(
            storyNotes = (taste.storyNotes + clean).distinct().takeLast(40),
            updatedAtEpochMs = nowEpochMs,
        )
    }

    private fun merge(old: StyleAdjustment?, new: StyleAdjustment): StyleAdjustment = StyleAdjustment(
        lineWidth = new.lineWidth ?: old?.lineWidth,
        backgroundComplexity = new.backgroundComplexity ?: old?.backgroundComplexity,
        motion = new.motion ?: old?.motion,
        paletteOrder = new.paletteOrder.ifEmpty { old?.paletteOrder.orEmpty() },
        favouriteCharacter = new.favouriteCharacter ?: old?.favouriteCharacter,
    )

    private fun paletteKey(palette: CharacterPalette): String =
        "${palette.skin}|${palette.hair}|${palette.top}|${palette.bottom}|${palette.accent}"
}
