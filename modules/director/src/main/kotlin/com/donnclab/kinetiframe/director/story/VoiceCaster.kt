// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.story

/**
 * Gives every character a different voice. A provider's catalog is ordered from young/bright to
 * deep; the character's age bends the fallback pitch, while the catalog index makes the timbre
 * itself distinct. The assignment is deterministic, so regenerating the same story keeps the same
 * cast voices unless the user changes the provider.
 *
 * Catalogs hold at least eight entries because a story may cast eight speaking characters; index
 * repeats only after the whole catalog, so no two characters in one episode share a voice.
 */
object VoiceCaster {
    private data class CatalogEntry(val id: String?, val pitch: Float, val rate: Float)

    /**
     * ElevenLabs' public starter library. A user can replace any ID later with a cloned or
     * library voice; the IDs here keep cloud generation working without extra setup.
     */
    private val elevenLabs = listOf(
        CatalogEntry("EXAVITQu4vr4xnSDxMaL", 1.24f, 1.03f),
        CatalogEntry("MF3mGyEYCl7XYWbV9V6O", 1.14f, 1.01f),
        CatalogEntry("21m00Tcm4TlvDq8ikWAM", 1.05f, 1.0f),
        CatalogEntry("AZnzlk1XvdvUeBnXmlld", 0.98f, 0.99f),
        CatalogEntry("TxGEqnHWrfWFTfGW9XjX", 0.9f, 0.98f),
        CatalogEntry("ErXwobaYiN019PkySvjV", 0.84f, 0.97f),
        CatalogEntry("pNInz6obpgDQGcFmaJgB", 0.8f, 0.95f),
        CatalogEntry("VR6AewLTigWG4xSOukaG", 0.74f, 0.93f),
    )

    private val openAi = listOf(
        CatalogEntry("nova", 1.24f, 1.03f),
        CatalogEntry("shimmer", 1.15f, 1.01f),
        CatalogEntry("coral", 1.06f, 1.0f),
        CatalogEntry("alloy", 1.0f, 0.99f),
        CatalogEntry("fable", 0.93f, 0.98f),
        CatalogEntry("echo", 0.88f, 0.97f),
        CatalogEntry("sage", 0.83f, 0.96f),
        CatalogEntry("onyx", 0.76f, 0.94f),
    )

    private val gemini = listOf(
        CatalogEntry("Aoede", 1.24f, 1.03f),
        CatalogEntry("Kore", 1.15f, 1.01f),
        CatalogEntry("Leda", 1.06f, 1.0f),
        CatalogEntry("Zephyr", 1.0f, 0.99f),
        CatalogEntry("Puck", 0.93f, 0.98f),
        CatalogEntry("Charon", 0.86f, 0.97f),
        CatalogEntry("Fenrir", 0.8f, 0.95f),
        CatalogEntry("Orus", 0.74f, 0.93f),
    )

    private val device = listOf(
        CatalogEntry(null, 1.34f, 1.07f),
        CatalogEntry(null, 1.19f, 1.04f),
        CatalogEntry(null, 1.07f, 1.01f),
        CatalogEntry(null, 1.0f, 1.0f),
        CatalogEntry(null, 0.93f, 0.98f),
        CatalogEntry(null, 0.86f, 0.96f),
        CatalogEntry(null, 0.8f, 0.94f),
        CatalogEntry(null, 0.74f, 0.92f),
    )

    private val catalogs = mapOf(
        VoiceProvider.ELEVENLABS to elevenLabs,
        VoiceProvider.OPENAI to openAi,
        VoiceProvider.GEMINI to gemini,
        VoiceProvider.DEVICE to device,
    )

    fun cast(
        briefs: List<CharacterBrief>,
        provider: VoiceProvider,
        languageTag: String = "hi-IN",
    ): List<CharacterBrief> {
        require(briefs.size <= 8) { "A story supports at most eight speaking characters" }
        require(briefs.map { it.id }.distinct().size == briefs.size) { "Character IDs must be unique" }
        val catalog = catalogs.getValue(provider)
        return briefs.mapIndexed { index, brief ->
            val entry = catalog[index % catalog.size]
            val age = brief.ageHint ?: 30
            val ageFactor = when {
                age <= 12 -> 1.06f
                age >= 58 -> 0.94f
                else -> 1f
            }
            brief.copy(
                voice = brief.voice.copy(
                    provider = provider,
                    voiceId = entry.id,
                    languageTag = languageTag,
                    pitch = (entry.pitch * ageFactor).coerceIn(0.5f, 2f),
                    rate = entry.rate.coerceIn(0.5f, 2f),
                    style = brief.personality.take(80).ifBlank { null },
                ),
            )
        }
    }
}
