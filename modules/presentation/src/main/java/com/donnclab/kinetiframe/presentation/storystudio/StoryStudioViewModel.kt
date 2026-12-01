// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.presentation.storystudio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.donnclab.kinetiframe.ai.AiCredentials
import com.donnclab.kinetiframe.core.contracts.StoreResult
import com.donnclab.kinetiframe.core.document.StageDimensions
import com.donnclab.kinetiframe.director.story.ArtMode
import com.donnclab.kinetiframe.director.story.CharacterLookMode
import com.donnclab.kinetiframe.director.story.ReferenceVideoMode
import com.donnclab.kinetiframe.director.story.StoryLanguage
import com.donnclab.kinetiframe.director.story.StoryRequest
import com.donnclab.kinetiframe.director.story.TasteProfile
import com.donnclab.kinetiframe.director.story.VoiceProvider
import com.donnclab.kinetiframe.director.style.FlatStylePresets
import com.donnclab.kinetiframe.director.style.StyleProfile
import com.donnclab.kinetiframe.studio.story.StoryStudioService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the story screen currently has selected. */
data class StoryStudioState(
    val story: String = "",
    val title: String = "",
    val targetSeconds: Int = 24,
    val style: StyleProfile = FlatStylePresets.FlipaClipFlat,
    val referenceMode: ReferenceVideoMode = ReferenceVideoMode.STORY_AND_STYLE,
    val lookMode: CharacterLookMode = CharacterLookMode.STYLE_INSPIRED,
    val artMode: ArtMode = ArtMode.VECTOR,
    val voiceProvider: VoiceProvider = VoiceProvider.DEVICE,
    val consentToExactCopy: Boolean = false,
    val generating: Boolean = false,
    val learningStyle: Boolean = false,
    val status: String? = null,
    val error: String? = null,
    val learnedStyleName: String? = null,
    val hasGeminiKey: Boolean = false,
    val tasteNotes: List<String> = emptyList(),
) {
    val canGenerate: Boolean
        get() = !generating && !learningStyle && story.isNotBlank()
}

sealed interface StoryStudioIntent {
    data class StoryChanged(val story: String) : StoryStudioIntent
    data class TitleChanged(val title: String) : StoryStudioIntent
    data class DurationSelected(val seconds: Int) : StoryStudioIntent
    data class StyleSelected(val styleId: String) : StoryStudioIntent
    data class ReferenceModeSelected(val mode: ReferenceVideoMode) : StoryStudioIntent
    data class LookModeSelected(val mode: CharacterLookMode) : StoryStudioIntent
    data class ArtModeSelected(val mode: ArtMode) : StoryStudioIntent
    data class VoiceProviderSelected(val provider: VoiceProvider) : StoryStudioIntent
    data class ConsentChanged(val consented: Boolean) : StoryStudioIntent

    /** A photo chosen by the user, read into a style card by Gemini. */
    data class LearnStyle(val image: ByteArray, val mimeType: String) : StoryStudioIntent
    data class SaveKeys(val gemini: String, val elevenLabs: String, val openAi: String) : StoryStudioIntent
    data class SaveNote(val note: String) : StoryStudioIntent
    data object Generate : StoryStudioIntent
    data object GenerateDemo : StoryStudioIntent
    data object GenerateVoice : StoryStudioIntent
    data object DismissError : StoryStudioIntent
}

sealed interface StoryStudioEffect {
    data class OpenProject(val projectId: String) : StoryStudioEffect
}

/**
 * Drives the story screen. Planning, cloud calls, voice rendering, backdrop painting and file
 * writes all run as one background job; the screen only sees progress strings and one final effect
 * to open the saved project. Without a key the offline demo still works, so the screen is never a
 * dead end.
 */
class StoryStudioViewModel(private val studio: StoryStudioService) : ViewModel() {
    private val _state = MutableStateFlow(StoryStudioState())
    val state = _state.asStateFlow()

    private val _effect = MutableSharedFlow<StoryStudioEffect>()
    val effect = _effect.asSharedFlow()

    init {
        viewModelScope.launch {
            val taste = withContext(Dispatchers.IO) { studio.taste() }
            val credentials = withContext(Dispatchers.IO) { studio.credentials() }
            _state.update { current ->
                current.copy(
                    style = resolveStyle(taste),
                    voiceProvider = taste.preferredVoiceProvider ?: current.voiceProvider,
                    tasteNotes = taste.storyNotes,
                    hasGeminiKey = credentials.hasGemini,
                )
            }
        }
    }

    fun handleIntent(intent: StoryStudioIntent) {
        when (intent) {
            is StoryStudioIntent.StoryChanged -> _state.update { it.copy(story = intent.story, error = null) }

            is StoryStudioIntent.TitleChanged -> _state.update { it.copy(title = intent.title, error = null) }

            is StoryStudioIntent.DurationSelected -> _state.update {
                it.copy(targetSeconds = intent.seconds.coerceIn(5, 60))
            }

            is StoryStudioIntent.StyleSelected -> {
                val style = FlatStylePresets.byId(intent.styleId)
                _state.update { it.copy(style = style, learnedStyleName = null) }
                rememberChoice(style, _state.value.voiceProvider)
            }

            is StoryStudioIntent.ReferenceModeSelected ->
                _state.update { it.copy(referenceMode = intent.mode) }

            is StoryStudioIntent.LookModeSelected -> _state.update {
                it.copy(
                    lookMode = intent.mode,
                    consentToExactCopy = if (intent.mode == CharacterLookMode.STYLE_INSPIRED) {
                        false
                    } else {
                        it.consentToExactCopy
                    },
                )
            }

            is StoryStudioIntent.ArtModeSelected -> _state.update { it.copy(artMode = intent.mode) }

            is StoryStudioIntent.VoiceProviderSelected -> {
                _state.update { it.copy(voiceProvider = intent.provider) }
                rememberChoice(_state.value.style, intent.provider)
            }

            is StoryStudioIntent.ConsentChanged -> _state.update { it.copy(consentToExactCopy = intent.consented) }

            is StoryStudioIntent.LearnStyle -> learnStyle(intent.image, intent.mimeType)

            is StoryStudioIntent.SaveKeys -> saveKeys(intent)

            is StoryStudioIntent.SaveNote -> saveNote(intent.note)

            StoryStudioIntent.Generate -> generateEpisode()

            StoryStudioIntent.GenerateDemo -> generateDemo()

            StoryStudioIntent.GenerateVoice -> generateVoice()

            StoryStudioIntent.DismissError -> _state.update { it.copy(error = null) }
        }
    }

    private fun generateEpisode() {
        val current = _state.value
        validate(current, needsKey = true)?.let { message ->
            _state.update { it.copy(error = message) }
            return
        }
        val request = StoryRequest(
            title = titleOf(current),
            logline = current.story.trim().take(1_000),
            language = StoryLanguage.HINDI,
            targetSeconds = current.targetSeconds,
            fps = FPS,
            stage = StageDimensions(1280, 720),
            styleId = current.style.id,
            referenceMode = current.referenceMode,
            lookMode = current.lookMode,
            artMode = current.artMode,
        )
        _state.update {
            it.copy(generating = true, error = null, status = "Gemini kahani aur screenplay likh raha hai…")
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                studio.generate(request, current.style, current.voiceProvider)
            }
            finish(result)
        }
    }

    private fun generateDemo() {
        val current = _state.value
        validate(current, needsKey = false)?.let { message ->
            _state.update { it.copy(error = message) }
            return
        }
        _state.update {
            it.copy(generating = true, error = null, status = "Demo characters aur Hindi awaazein ban rahi hain…")
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                studio.demo(current.style, current.voiceProvider)
            }
            finish(result)
        }
    }

    private fun generateVoice() {
        val current = _state.value
        validate(current, needsKey = current.voiceProvider == VoiceProvider.GEMINI)?.let { message ->
            _state.update { it.copy(error = message) }
            return
        }
        _state.update {
            it.copy(generating = true, error = null, status = "Aawaaz generate ki ja rahi hai…")
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                studio.generateVoice(current.style, current.voiceProvider, current.story)
            }
            finishVoice(result)
        }
    }

    private fun finishVoice(result: StoreResult<ByteArray>) {
        when (result) {
            is StoreResult.Value -> _state.update {
                it.copy(
                    generating = false,
                    status = "Aawaaz generate ho gayi (${result.value.size} bytes).",
                )
            }

            is StoreResult.Failure -> _state.update {
                it.copy(generating = false, status = null, error = "Aawaaz save nahi hui: ${result.message}")
            }
        }
    }

    private suspend fun finish(result: StoreResult<com.donnclab.kinetiframe.director.episode.AssembledEpisode>) {
        when (result) {
            is StoreResult.Value -> {
                _state.update { it.copy(generating = false, status = null) }
                _effect.emit(StoryStudioEffect.OpenProject(result.value.plan.projectId))
            }

            is StoreResult.Failure -> _state.update {
                it.copy(generating = false, status = null, error = "Episode save nahi hua: ${result.message}")
            }
        }
    }

    private fun learnStyle(image: ByteArray, mimeType: String) {
        if (!_state.value.hasGeminiKey) {
            _state.update { it.copy(error = "Reference style padhne ke liye pehle Gemini key save karo.") }
            return
        }
        if (image.isEmpty()) {
            _state.update { it.copy(error = "Reference image khaali hai.") }
            return
        }
        if (image.size > MAX_REFERENCE_BYTES) {
            _state.update { it.copy(error = "Reference image 8 MB se chhoti honi chahiye.") }
            return
        }
        _state.update { it.copy(learningStyle = true, error = null, status = "Reference ka style padha ja raha hai…") }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                studio.readStyle(image, mimeType, "Reference style")
            }
            when (result) {
                is StoreResult.Value -> _state.update {
                    it.copy(
                        style = result.value,
                        learnedStyleName = result.value.displayName,
                        learningStyle = false,
                        status = null,
                    )
                }

                is StoreResult.Failure -> _state.update {
                    it.copy(learningStyle = false, status = null, error = result.message)
                }
            }
        }
    }

    private fun saveKeys(intent: StoryStudioIntent.SaveKeys) {
        viewModelScope.launch {
            try {
                val existing = withContext(Dispatchers.IO) { studio.credentials() }
                // Blank fields keep the stored key: the screen never shows a key it already has.
                val credentials = AiCredentials(
                    gemini = intent.gemini.trim().ifBlank { existing.gemini },
                    elevenLabs = intent.elevenLabs.trim().ifBlank { existing.elevenLabs },
                    openAi = intent.openAi.trim().ifBlank { existing.openAi },
                )
                withContext(Dispatchers.IO) { studio.saveCredentials(credentials) }
                _state.update {
                    it.copy(
                        hasGeminiKey = credentials.hasGemini,
                        status = "API keys save ho gayi.",
                        error = null,
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _state.update { it.copy(error = "Keys save nahi hui: ${error.message}") }
            }
        }
    }

    private fun saveNote(note: String) {
        if (note.isBlank()) return
        viewModelScope.launch {
            val taste = withContext(Dispatchers.IO) { studio.rememberNote(note) }
            _state.update {
                it.copy(tasteNotes = taste.storyNotes, status = "Studio ne yeh pasand yaad rakh li.", error = null)
            }
        }
    }

    private fun rememberChoice(style: StyleProfile, provider: VoiceProvider) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { studio.rememberChoice(style, provider) }
        }
    }

    private fun resolveStyle(taste: TasteProfile): StyleProfile {
        val preferred = taste.preferredStyleId ?: return FlatStylePresets.FlipaClipFlat
        return taste.learnedStyles[preferred]
            ?: FlatStylePresets.all.firstOrNull { it.id == preferred }
            ?: FlatStylePresets.FlipaClipFlat
    }

    private fun titleOf(state: StoryStudioState): String = state.title.trim()
        .ifBlank { state.story.trim().lineSequence().firstOrNull().orEmpty().take(60) }
        .ifBlank { "Meri Kahani" }
        .take(80)

    /** Rejects choices the current backend cannot honour yet, with a concrete next step. */
    private fun validate(state: StoryStudioState, needsKey: Boolean): String? = when {
        state.story.isBlank() -> "Pehle apni kahani ya idea likho."

        state.lookMode == CharacterLookMode.EXACT_COPY ->
            "Exact copy mode reference character art par kaam kar raha hai. Filhaal Style-inspired chuno."

        state.artMode == ArtMode.AI_ART ->
            "AI Art abhi vector path se wire ho raha hai. Filhaal vector drawing chuno."

        state.referenceMode == ReferenceVideoMode.FULL_CONVERSION ->
            "Poori video-to-animation abhi ban rahi hai. Style Only ya Story + Style chuno."

        needsKey && !state.hasGeminiKey ->
            "AI episode ke liye Gemini API key chahiye. Neeche keys section mein daalo, ya offline demo chalao."

        else -> null
    }

    private companion object {
        const val FPS = 12
        const val MAX_REFERENCE_BYTES = 8 * 1024 * 1024
    }
}
