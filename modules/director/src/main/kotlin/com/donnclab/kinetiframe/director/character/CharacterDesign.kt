// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.character

import com.donnclab.kinetiframe.director.story.VoiceProfile
import com.donnclab.kinetiframe.director.style.CharacterPalette
import com.donnclab.kinetiframe.director.style.CharacterProportions
import kotlinx.serialization.Serializable

@Serializable
enum class HairStyle { SHORT, BOB, LONG, BUN, CURLY, BALD }

@Serializable
enum class OutfitStyle { SHIRT_TROUSERS, KURTA, HOODIE, DRESS }

@Serializable
enum class Accessory { NONE, GLASSES, EARRINGS, CAP }

/** Everything the vector factory needs. No bones or curves live here, so a future AI-art source
 *  can produce the same design and swap only the drawing step. */
@Serializable
data class CharacterDesign(
    val id: String,
    val displayName: String,
    val palette: CharacterPalette,
    val proportions: CharacterProportions = CharacterProportions(),
    val hair: HairStyle = HairStyle.SHORT,
    val outfit: OutfitStyle = OutfitStyle.SHIRT_TROUSERS,
    val accessory: Accessory = Accessory.NONE,
    val voice: VoiceProfile = VoiceProfile(),
) {
    init {
        require(id.isNotBlank() && id.length <= 80) { "Invalid character design ID" }
        require(displayName.isNotBlank() && displayName.length <= 60) { "Character name must contain 1–60 characters" }
    }
}
