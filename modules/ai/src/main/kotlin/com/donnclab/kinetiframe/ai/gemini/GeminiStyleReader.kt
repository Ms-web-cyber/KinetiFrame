// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.ai.gemini

import com.donnclab.kinetiframe.ai.AiJson
import com.donnclab.kinetiframe.ai.AiProviderException
import com.donnclab.kinetiframe.ai.net.AiHttp
import com.donnclab.kinetiframe.director.story.StyleReader
import com.donnclab.kinetiframe.director.style.BackdropPalette
import com.donnclab.kinetiframe.director.style.CharacterPalette
import com.donnclab.kinetiframe.director.style.MotionStyle
import com.donnclab.kinetiframe.director.style.ShadeStyle
import com.donnclab.kinetiframe.director.style.StyleProfile
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Turns a reference photo or video keyframe into a [StyleProfile]. The model is told to extract
 * only shape language, palette and line weight -- never a likeness -- so a style reference can be
 * reused without copying the people in it.
 */
class GeminiStyleReader(
    private val http: AiHttp,
    private val apiKey: String,
    private val model: String = "gemini-2.5-flash",
) : StyleReader {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    override suspend fun read(
        image: ByteArray,
        mimeType: String,
        displayName: String,
        base: StyleProfile,
    ): StyleProfile {
        require(image.isNotEmpty()) { "Reference image is empty" }
        require(mimeType.startsWith("image/")) { "A style reference must be an image" }
        val api = GeminiApi(http = http, apiKey = apiKey, model = model)
        val text = api.generateWithImage(
            prompt = prompt(displayName),
            image = GeminiImage(bytes = image, mimeType = mimeType),
            system = SYSTEM,
            options = GeminiPromptOptions(jsonResponse = true),
        )
        val dto = try {
            json.decodeFromString(StyleDto.serializer(), AiJson.extractObject(text))
        } catch (error: Exception) {
            throw AiProviderException(
                "Gemini",
                null,
                "Reference ka style samajh nahi aaya. Doosri photo try karo.",
                error,
            )
        }
        return dto.toProfile(base, displayName)
    }

    private fun prompt(displayName: String): String = """
        Study the attached reference and turn its LOOK into a flat 2D hand-drawn cartoon style card.
        Extract only: line weight, paper colour, a character palette (skin, hair, clothes, ink, mouth),
        a background palette (sky, ground, distant hills, sun, clouds, trees, path), shading type and motion feel.
        Do not copy any recognisable face, logo or text. Keep every colour as #RRGGBB.

        Return ONLY JSON:
        {
          "displayName": "$displayName",
          "lineWidth": 4.5,
          "paper": "#FFF8EE",
          "palettes": [
            {"skin":"#E8B48C","skinShadow":"#C98E67","hair":"#3A2A24","hairShadow":"#241812",
             "top":"#F26B4E","topShadow":"#CC4C34","bottom":"#3D6FA8","bottomShadow":"#2A4F7A",
             "shoe":"#402C26","accent":"#FFD34D","ink":"#201A18","mouth":"#8E3B3B",
             "tongue":"#E87979","white":"#FFF8EE"}
          ],
          "backdrop": {
            "skyTop":"#9ED8F0","skyBottom":"#FFF1C9","ground":"#9CCB6C","groundShadow":"#7FAE53",
            "distant":"#7FB2C9","distantShadow":"#5F8FA6","sun":"#FFD34D","cloud":"#FFFFFF",
            "accent":"#F26B4E","tree":"#4E8C4A","treeShadow":"#356837","path":"#E8C58B","pathShadow":"#C9A46B"
          },
          "shade": "FLAT",
          "motion": "SMOOTH",
          "backgroundComplexity": 0.45
        }
    """.trimIndent()

    private fun StyleDto.toProfile(base: StyleProfile, requestedName: String): StyleProfile {
        val merged = palettes.take(6).mapIndexed { index, palette ->
            palette.merge(base.palette(index))
        }.ifEmpty { base.palettes }
        val name = displayName?.trim()?.take(60)?.ifBlank { null }
            ?: requestedName.trim().take(60).ifBlank { "Reference style" }
        return StyleProfile(
            id = "ref-${styleSlug(name)}".take(60),
            displayName = name,
            lineWidth = (lineWidth ?: base.lineWidth).takeIf { it.isFinite() }?.coerceIn(1f, 12f) ?: base.lineWidth,
            paper = styleColour(paper, base.paper),
            palettes = merged,
            backdrop = backdrop?.merge(base.backdrop) ?: base.backdrop,
            shade = shade?.uppercase()?.let { runCatching { ShadeStyle.valueOf(it) }.getOrNull() } ?: base.shade,
            motion = motion?.uppercase()?.let { runCatching { MotionStyle.valueOf(it) }.getOrNull() } ?: base.motion,
            backgroundComplexity = (backgroundComplexity ?: base.backgroundComplexity).coerceIn(0f, 1f),
        )
    }

    @Serializable
    private data class StyleDto(
        val displayName: String? = null,
        val lineWidth: Float? = null,
        val paper: String? = null,
        val palettes: List<PaletteDto> = emptyList(),
        val backdrop: BackdropDto? = null,
        val shade: String? = null,
        val motion: String? = null,
        val backgroundComplexity: Float? = null,
    )

    @Serializable
    private data class PaletteDto(
        val skin: String? = null,
        val skinShadow: String? = null,
        val hair: String? = null,
        val hairShadow: String? = null,
        val top: String? = null,
        val topShadow: String? = null,
        val bottom: String? = null,
        val bottomShadow: String? = null,
        val shoe: String? = null,
        val accent: String? = null,
        val ink: String? = null,
        val mouth: String? = null,
        val tongue: String? = null,
        val white: String? = null,
    ) {
        fun merge(base: CharacterPalette) = CharacterPalette(
            skin = styleColour(skin, base.skin),
            skinShadow = styleColour(skinShadow, base.skinShadow),
            hair = styleColour(hair, base.hair),
            hairShadow = styleColour(hairShadow, base.hairShadow),
            top = styleColour(top, base.top),
            topShadow = styleColour(topShadow, base.topShadow),
            bottom = styleColour(bottom, base.bottom),
            bottomShadow = styleColour(bottomShadow, base.bottomShadow),
            shoe = styleColour(shoe, base.shoe),
            accent = styleColour(accent, base.accent),
            ink = styleColour(ink, base.ink),
            mouth = styleColour(mouth, base.mouth),
            tongue = styleColour(tongue, base.tongue),
            white = styleColour(white, base.white),
        )
    }

    @Serializable
    private data class BackdropDto(
        val skyTop: String? = null,
        val skyBottom: String? = null,
        val ground: String? = null,
        val groundShadow: String? = null,
        val distant: String? = null,
        val distantShadow: String? = null,
        val sun: String? = null,
        val cloud: String? = null,
        val accent: String? = null,
        val tree: String? = null,
        val treeShadow: String? = null,
        val path: String? = null,
        val pathShadow: String? = null,
    ) {
        fun merge(base: BackdropPalette) = BackdropPalette(
            skyTop = styleColour(skyTop, base.skyTop),
            skyBottom = styleColour(skyBottom, base.skyBottom),
            ground = styleColour(ground, base.ground),
            groundShadow = styleColour(groundShadow, base.groundShadow),
            distant = styleColour(distant, base.distant),
            distantShadow = styleColour(distantShadow, base.distantShadow),
            sun = styleColour(sun, base.sun),
            cloud = styleColour(cloud, base.cloud),
            accent = styleColour(accent, base.accent),
            tree = styleColour(tree, base.tree),
            treeShadow = styleColour(treeShadow, base.treeShadow),
            path = styleColour(path, base.path),
            pathShadow = styleColour(pathShadow, base.pathShadow),
        )
    }

    private companion object {
        const val SYSTEM =
            "You are the art director of a flat 2D hand-drawn animation studio. " +
                "You extract style, never identity. You answer with JSON only."
    }
}

private val STYLE_HEX = Regex("#[0-9A-Fa-f]{6}")

private fun styleColour(value: String?, fallback: String): String =
    value?.trim()?.takeIf { STYLE_HEX.matches(it) }?.uppercase() ?: fallback

private fun styleSlug(value: String): String = value.lowercase()
    .replace(Regex("[^a-z0-9]+"), "-")
    .trim('-')
    .take(48)
    .ifBlank { "style" }

/** Generates a still illustration (character sheet or background plate) as PNG bytes. */
class GeminiImagePainter(private val http: AiHttp, private val apiKey: String) :
    com.donnclab.kinetiframe.director.story.ImagePainter {
    override suspend fun paint(prompt: String, width: Int, height: Int): ByteArray {
        val api = GeminiApi(http = http, apiKey = apiKey)
        return api.generateImage(
            "$prompt\nFlat 2D hand-drawn cartoon, bold ink outline, solid fills, no gradients, " +
                "no text, no watermark, aspect ${width}x$height.",
        )
    }
}
