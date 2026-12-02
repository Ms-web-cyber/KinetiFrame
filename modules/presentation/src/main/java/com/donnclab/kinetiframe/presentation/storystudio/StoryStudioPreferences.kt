// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.presentation.storystudio

import com.donnclab.kinetiframe.ai.AiCredentials
import com.donnclab.kinetiframe.director.story.VoiceProvider
import com.donnclab.kinetiframe.director.style.StyleProfile
import com.donnclab.kinetiframe.studio.story.StoryStudioService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Keys and taste notes: the small, durable choices the story screen remembers between runs. */
internal class StoryStudioPreferences(
    private val studio: StoryStudioService,
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<StoryStudioState>,
) {
    fun saveKeys(intent: StoryStudioIntent.SaveKeys) {
        scope.launch {
            try {
                val existing = withContext(Dispatchers.IO) { studio.credentials() }
                // Blank fields keep the stored key: the screen never shows a key it already has.
                val credentials = AiCredentials(
                    gemini = intent.gemini.trim().ifBlank { existing.gemini },
                    elevenLabs = intent.elevenLabs.trim().ifBlank { existing.elevenLabs },
                    openAi = intent.openAi.trim().ifBlank { existing.openAi },
                )
                withContext(Dispatchers.IO) { studio.saveCredentials(credentials) }
                state.update {
                    it.copy(
                        hasGeminiKey = credentials.hasGemini,
                        status = "API keys save ho gayi.",
                        error = null,
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                state.update { it.copy(error = "Keys save nahi hui: ${error.message}") }
            }
        }
    }

    fun saveNote(note: String) {
        if (note.isBlank()) return
        scope.launch {
            val taste = withContext(Dispatchers.IO) { studio.rememberNote(note) }
            state.update {
                it.copy(tasteNotes = taste.storyNotes, status = "Studio ne yeh pasand yaad rakh li.", error = null)
            }
        }
    }

    fun rememberChoice(style: StyleProfile, provider: VoiceProvider) {
        scope.launch {
            withContext(Dispatchers.IO) { studio.rememberChoice(style, provider) }
        }
    }
}
