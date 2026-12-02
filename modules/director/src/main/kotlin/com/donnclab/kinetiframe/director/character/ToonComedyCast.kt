// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.character

import com.donnclab.kinetiframe.director.story.CharacterBrief
import com.donnclab.kinetiframe.director.story.VoiceProfile
import com.donnclab.kinetiframe.director.style.CharacterProportions
import com.donnclab.kinetiframe.director.style.FlatStylePresets
import com.donnclab.kinetiframe.director.style.StyleProfile

/**
 * The ready-made Toon Comedy family: big heads, short bodies, saturated clothes and voices that
 * already sound like the role. It is deliberately data, not drawing code: the same designs can be
 * rendered, edited, re-voiced or replaced by an AI-art source later.
 *
 * The cast is only used when the episode's style is [FlatStylePresets.TOON_COMEDY_ID]. Other
 * styles keep the existing [CharacterDesigner] variety.
 */
object ToonComedyCast {
    const val PAPA_ID = "toon-papa"
    const val MUMMY_ID = "toon-mummy"
    const val KID_ID = "toon-kid"
    const val DADI_ID = "toon-dadi"

    /** All four designs in a stable order, painted with the Toon Comedy palettes. */
    fun all(style: StyleProfile = FlatStylePresets.ToonComedy): List<CharacterDesign> =
        Archetype.entries.map { it.design(it.id, it.displayName, it.voice, style) }

    /**
     * Maps a screenplay brief to a family archetype. Returns null when the brief is not a parent,
     * child or grandparent, so unusual casts still use the normal designer.
     */
    fun designFor(brief: CharacterBrief, style: StyleProfile): CharacterDesign? {
        val archetype = archetypeFor(brief) ?: return null
        return archetype.design(
            id = brief.id,
            displayName = brief.displayName,
            voice = voiceFor(brief, archetype.voice),
            style = style,
        )
    }

    private fun voiceFor(brief: CharacterBrief, preset: VoiceProfile): VoiceProfile =
        if (brief.voice == VoiceProfile()) preset else brief.voice

    private fun archetypeFor(brief: CharacterBrief): Archetype? {
        val tokens = Regex("[a-z]+")
            .findAll((brief.role + " " + brief.personality + " " + brief.displayName).lowercase())
            .map { it.value }
            .toSet()
        fun has(vararg words: String) = words.any { it in tokens }

        return when {
            has("dadi", "nani", "grandmother", "grandma", "elder") ||
                ("grand" in tokens && "mother" in tokens) -> Archetype.DADI

            has("papa", "father", "dad", "daddy", "pita", "pitaji", "baap") -> Archetype.PAPA
            has("mummy", "mother", "mom", "maa", "mata", "mumma", "ammi") -> Archetype.MUMMY
            has(
                "beta",
                "beti",
                "bachcha",
                "bachchi",
                "bachche",
                "kid",
                "child",
                "son",
                "daughter",
                "student",
                "school",
                "boy",
                "girl",
            ) -> Archetype.KID

            else -> null
        }
    }

    /** Hair, clothes and accessory travel together, so one design stays one small record. */
    private data class Look(
        val hair: HairStyle,
        val outfit: OutfitStyle,
        val accessory: Accessory,
    )

    private enum class Archetype(
        val id: String,
        val displayName: String,
        val paletteIndex: Int,
        val look: Look,
        val proportions: CharacterProportions,
        val voice: VoiceProfile,
    ) {
        PAPA(
            id = ToonComedyCast.PAPA_ID,
            displayName = "Papa",
            paletteIndex = 0,
            look = Look(HairStyle.SHORT, OutfitStyle.KURTA, Accessory.NONE),
            proportions = CharacterProportions(
                height = 1.02f,
                head = 1.18f,
                torso = 1.04f,
                shoulder = 1.08f,
                hip = 1.02f,
                arm = 1.02f,
                leg = 1f,
                limbWidth = 1.08f,
            ),
            voice = VoiceProfile(pitch = 0.82f, rate = 0.94f, style = "warm-father"),
        ),
        MUMMY(
            id = ToonComedyCast.MUMMY_ID,
            displayName = "Mummy",
            paletteIndex = 1,
            look = Look(HairStyle.BUN, OutfitStyle.KURTA, Accessory.EARRINGS),
            proportions = CharacterProportions(
                height = 0.96f,
                head = 1.12f,
                torso = 0.98f,
                shoulder = 0.94f,
                hip = 1.06f,
                arm = 0.96f,
                leg = 0.96f,
                limbWidth = 0.96f,
            ),
            voice = VoiceProfile(pitch = 1.12f, rate = 1f, style = "mother"),
        ),
        KID(
            id = ToonComedyCast.KID_ID,
            displayName = "Chhotu",
            paletteIndex = 2,
            look = Look(HairStyle.BOB, OutfitStyle.SHIRT_TROUSERS, Accessory.CAP),
            proportions = CharacterProportions(
                height = 0.82f,
                head = 1.32f,
                torso = 0.9f,
                shoulder = 0.88f,
                hip = 0.92f,
                arm = 0.9f,
                leg = 0.88f,
                limbWidth = 0.9f,
            ),
            voice = VoiceProfile(pitch = 1.32f, rate = 1.05f, style = "young-child"),
        ),
        DADI(
            id = ToonComedyCast.DADI_ID,
            displayName = "Dadi",
            paletteIndex = 3,
            look = Look(HairStyle.BUN, OutfitStyle.KURTA, Accessory.GLASSES),
            proportions = CharacterProportions(
                height = 0.9f,
                head = 1.22f,
                torso = 0.98f,
                shoulder = 0.92f,
                hip = 1f,
                arm = 0.94f,
                leg = 0.94f,
                limbWidth = 0.94f,
            ),
            voice = VoiceProfile(pitch = 1.02f, rate = 0.88f, style = "elder"),
        ),
        ;

        fun design(id: String, displayName: String, voice: VoiceProfile, style: StyleProfile): CharacterDesign =
            CharacterDesign(
                id = id,
                displayName = displayName,
                palette = style.palette(paletteIndex),
                proportions = proportions,
                hair = look.hair,
                outfit = look.outfit,
                accessory = look.accessory,
                voice = voice,
            )
    }
}
