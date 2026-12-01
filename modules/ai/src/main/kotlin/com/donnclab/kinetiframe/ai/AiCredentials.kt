// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.ai

import com.donnclab.kinetiframe.director.story.VoiceProvider

/**
 * The user's provider keys, kept in one value so a screen can save them atomically. Empty strings
 * mean "not configured"; no provider client ever sees a key it does not need.
 */
data class AiCredentials(
    val gemini: String = "",
    val elevenLabs: String = "",
    val openAi: String = "",
) {
    val hasGemini: Boolean get() = gemini.isNotBlank()
    val hasAnyVoiceCloud: Boolean get() = elevenLabs.isNotBlank() || openAi.isNotBlank() || gemini.isNotBlank()

    fun forProvider(provider: VoiceProvider): String = when (provider) {
        VoiceProvider.GEMINI -> gemini
        VoiceProvider.ELEVENLABS -> elevenLabs
        VoiceProvider.OPENAI -> openAi
        VoiceProvider.DEVICE -> ""
    }
}
