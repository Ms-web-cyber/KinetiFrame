// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.character

import com.donnclab.kinetiframe.director.story.CharacterBrief
import com.donnclab.kinetiframe.director.style.CharacterProportions
import com.donnclab.kinetiframe.director.style.FlatStylePresets
import com.donnclab.kinetiframe.director.style.StyleProfile
import kotlin.random.Random

/**
 * Turns a text brief into a drawing. Nothing here calls an image model: the same brief always
 * yields the same cast, which keeps an episode reproducible and lets a user tweak one trait
 * without redrawing everyone.
 *
 * AI-art mode can replace [FigureFactory] later, but it still receives this [CharacterDesign], so
 * the screenplay, voice casting and performance timing stay identical.
 */
object CharacterDesigner {
    fun design(brief: CharacterBrief, style: StyleProfile, index: Int, seed: Int = 1): CharacterDesign {
        if (style.id == FlatStylePresets.TOON_COMEDY_ID) {
            ToonComedyCast.designFor(brief, style)?.let { return it }
        }
        val random = Random(brief.id.hashCode() * 31 + seed * 17 + index)
        val words = (brief.role + " " + brief.personality + " " + brief.displayName).lowercase()
        val child =
            (brief.ageHint ?: 30) <= 14 ||
                listOf("bachcha", "bachchi", "beta", "beti", "child", "kid").any { it in words }
        val elder = (brief.ageHint ?: 30) >= 58 || listOf("dadi", "dada", "nani", "nana", "elder").any { it in words }
        val height = when {
            child -> 0.82f + random.nextFloat() * 0.07f
            elder -> 0.93f + random.nextFloat() * 0.05f
            else -> 0.98f + random.nextFloat() * 0.08f
        }
        val head = when {
            child -> 1.14f + random.nextFloat() * 0.08f
            else -> 0.98f + random.nextFloat() * 0.08f
        }
        val proportions = CharacterProportions(
            height = height,
            head = head,
            torso = 0.96f + random.nextFloat() * 0.1f,
            shoulder = if (child) 0.9f else 0.94f + random.nextFloat() * 0.12f,
            hip = 0.94f + random.nextFloat() * 0.1f,
            arm = if (child) 0.92f else 0.96f + random.nextFloat() * 0.08f,
            leg = if (child) 0.9f else 0.96f + random.nextFloat() * 0.08f,
            limbWidth = if (child) 0.92f else 0.96f + random.nextFloat() * 0.1f,
        )
        val hair = when {
            child -> listOf(HairStyle.BOB, HairStyle.SHORT, HairStyle.CURLY, HairStyle.LONG)[random.nextInt(4)]

            "mother" in words || "maa" in words || "mummy" in words -> listOf(
                HairStyle.BUN,
                HairStyle.LONG,
            )[random.nextInt(2)]

            "father" in words || "papa" in words -> HairStyle.SHORT

            else -> listOf(HairStyle.SHORT, HairStyle.BOB, HairStyle.LONG, HairStyle.BUN)[random.nextInt(4)]
        }
        val outfit = when {
            "dress" in words || "girl" in words || "ladki" in words -> OutfitStyle.DRESS
            "teacher" in words || "guru" in words || "dadi" in words || "nani" in words -> OutfitStyle.KURTA
            "father" in words || "papa" in words || "farmer" in words || "kisan" in words -> OutfitStyle.KURTA
            "student" in words || "school" in words || "bachcha" in words -> OutfitStyle.SHIRT_TROUSERS
            child -> OutfitStyle.SHIRT_TROUSERS
            else -> listOf(OutfitStyle.KURTA, OutfitStyle.SHIRT_TROUSERS, OutfitStyle.HOODIE)[random.nextInt(3)]
        }
        val accessory = when {
            listOf("teacher", "professor", "guru", "pandit", "doctor").any { it in words } -> Accessory.GLASSES
            listOf("kid", "bachcha", "child", "cricketer").any { it in words } -> Accessory.CAP
            listOf("mother", "maa", "mummy", "dadi", "nani", "girl").any { it in words } -> Accessory.EARRINGS
            else -> if (random.nextInt(4) == 0) Accessory.EARRINGS else Accessory.NONE
        }
        return CharacterDesign(
            id = brief.id,
            displayName = brief.displayName,
            palette = style.palette(index),
            proportions = proportions,
            hair = hair,
            outfit = outfit,
            accessory = accessory,
            voice = brief.voice,
        )
    }
}
