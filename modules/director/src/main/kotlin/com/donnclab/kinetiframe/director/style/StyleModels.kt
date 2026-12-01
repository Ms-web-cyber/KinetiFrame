// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.style

import kotlinx.serialization.Serializable

/** A colour is always persisted as #RRGGBB, matching `DrawnFigure`'s own contract. */
internal object ColourValue {
    private val pattern = Regex("#[0-9A-Fa-f]{6}")

    fun require(value: String, label: String): String {
        require(pattern.matches(value)) { "$label must be #RRGGBB" }
        return value.uppercase()
    }
}

/**
 * A flat 2D character palette. Every role has a shadow rather than a gradient: the renderer only
 * fills vector shapes, so "lighting" has to be authored as separate shapes.
 */
@Serializable
data class CharacterPalette(
    val skin: String,
    val skinShadow: String,
    val hair: String,
    val hairShadow: String,
    val top: String,
    val topShadow: String,
    val bottom: String,
    val bottomShadow: String,
    val shoe: String,
    val accent: String,
    val ink: String,
    val mouth: String,
    val tongue: String,
    val white: String = "#FFF8EE",
) {
    init {
        ColourValue.require(skin, "skin")
        ColourValue.require(skinShadow, "skin shadow")
        ColourValue.require(hair, "hair")
        ColourValue.require(hairShadow, "hair shadow")
        ColourValue.require(top, "top")
        ColourValue.require(topShadow, "top shadow")
        ColourValue.require(bottom, "bottom")
        ColourValue.require(bottomShadow, "bottom shadow")
        ColourValue.require(shoe, "shoe")
        ColourValue.require(accent, "accent")
        ColourValue.require(ink, "ink")
        ColourValue.require(mouth, "mouth")
        ColourValue.require(tongue, "tongue")
        ColourValue.require(white, "white")
    }
}

/** Proportions are multipliers around a neutral 1280×720 stage character. */
@Serializable
data class CharacterProportions(
    val height: Float = 1f,
    val head: Float = 1f,
    val torso: Float = 1f,
    val shoulder: Float = 1f,
    val hip: Float = 1f,
    val arm: Float = 1f,
    val leg: Float = 1f,
    val limbWidth: Float = 1f,
) {
    init {
        listOf(height, head, torso, shoulder, hip, arm, leg, limbWidth).forEach {
            require(it.isFinite() && it in 0.55f..1.8f) { "Character proportions must stay between 0.55 and 1.8" }
        }
    }
}

@Serializable
enum class MotionStyle { SNAPPY, SMOOTH, BOUNCY }

@Serializable
enum class ShadeStyle { FLAT, CEL }

@Serializable
data class BackdropPalette(
    val skyTop: String,
    val skyBottom: String,
    val ground: String,
    val groundShadow: String,
    val distant: String,
    val distantShadow: String,
    val sun: String,
    val cloud: String,
    val accent: String,
    val tree: String,
    val treeShadow: String,
    val path: String,
    val pathShadow: String,
) {
    init {
        ColourValue.require(skyTop, "sky top")
        ColourValue.require(skyBottom, "sky bottom")
        ColourValue.require(ground, "ground")
        ColourValue.require(groundShadow, "ground shadow")
        ColourValue.require(distant, "distant")
        ColourValue.require(distantShadow, "distant shadow")
        ColourValue.require(sun, "sun")
        ColourValue.require(cloud, "cloud")
        ColourValue.require(accent, "backdrop accent")
        ColourValue.require(tree, "tree")
        ColourValue.require(treeShadow, "tree shadow")
        ColourValue.require(path, "path")
        ColourValue.require(pathShadow, "path shadow")
    }
}

/**
 * The look of one generated episode. A reference photo/video is reduced to this card before any
 * drawing is created, so the same style can be previewed, edited and reused by later episodes.
 */
@Serializable
data class StyleProfile(
    val id: String,
    val displayName: String,
    val lineWidth: Float,
    val paper: String,
    val palettes: List<CharacterPalette>,
    val backdrop: BackdropPalette,
    val shade: ShadeStyle = ShadeStyle.FLAT,
    val motion: MotionStyle = MotionStyle.SMOOTH,
    val backgroundComplexity: Float = 0.5f,
) {
    init {
        require(id.isNotBlank() && id.length <= 60)
        require(displayName.isNotBlank() && displayName.length <= 60)
        require(lineWidth.isFinite() && lineWidth in 1f..12f) { "Line width must stay between 1 and 12" }
        ColourValue.require(paper, "paper")
        require(palettes.isNotEmpty() && palettes.size <= 24) { "A style needs between 1 and 24 palettes" }
        require(backgroundComplexity.isFinite() && backgroundComplexity in 0f..1f)
    }

    fun palette(index: Int): CharacterPalette = palettes[index.mod(palettes.size)]
}
