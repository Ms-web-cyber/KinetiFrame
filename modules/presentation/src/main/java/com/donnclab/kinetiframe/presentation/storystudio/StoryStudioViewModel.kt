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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
    // Agent mode (hybrid auto + manual override)
    val agentMode: Boolean = false,
    val agentRunning: Boolean = false,
    val agentPaused: Boolean = false,
    val agentStage: String? = null,
    val agentProgress: Float = 0f,
    val selectedVideoUri: String? = null,
    val lastProjectId: String? = null,
    val agentPolicyVersion: Int = 1,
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

    // Agent intents
    data object ToggleAgentMode : StoryStudioIntent
    data object AgentAutoRun : StoryStudioIntent
    data object AgentPause : StoryStudioIntent
    data object AgentResume : StoryStudioIntent
    data object AgentStop : StoryStudioIntent
    data object AgentStepNext : StoryStudioIntent
    data object AgentDrawNow : StoryStudioIntent
    data object AgentVoiceNow : StoryStudioIntent
    data object AgentEvolveTaste : StoryStudioIntent
    data class AgentWatchVideo(val uri: String, val durationMs: Long = 0L, val frameCount: Int = 0) : StoryStudioIntent
    data object AgentExport : StoryStudioIntent
    data class AgentFeedback(val success: Boolean, val note: String = "") : StoryStudioIntent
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

    private var agentJob: Job? = null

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
                    agentPolicyVersion = taste.agentVersion,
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

            StoryStudioIntent.ToggleAgentMode -> _state.update {
                it.copy(agentMode = !it.agentMode)
            }

            StoryStudioIntent.AgentAutoRun -> startAgentAutoRun()

            StoryStudioIntent.AgentPause -> _state.update { it.copy(agentPaused = true) }

            StoryStudioIntent.AgentResume -> _state.update { it.copy(agentPaused = false) }

            StoryStudioIntent.AgentStop -> stopAgent()

            StoryStudioIntent.AgentStepNext -> stepAgent()

            StoryStudioIntent.AgentDrawNow -> drawNow()

            StoryStudioIntent.AgentVoiceNow -> generateVoice()

            StoryStudioIntent.AgentEvolveTaste -> evolveTaste()

            is StoryStudioIntent.AgentWatchVideo -> {
                _state.update { it.copy(selectedVideoUri = intent.uri, status = "Video selected.") }
                if (intent.durationMs > 0) {
                    viewModelScope.launch {
                        withContext(Dispatchers.IO) {
                            studio.rememberNote("Video reference: ${intent.durationMs / 1000}s, ${intent.frameCount} keyframes")
                        }
                    }
                }
            }

            StoryStudioIntent.AgentExport -> exportProject()

            is StoryStudioIntent.AgentFeedback -> recordFeedback(intent.success, intent.note)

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
            when (result) {
                is StoreResult.Value -> {
                    val projectId = _state.value.lastProjectId
                    if (projectId != null) {
                        val attached = withContext(Dispatchers.IO) {
                            studio.attachVoiceToProject(projectId, result.value)
                        }
                        when (attached) {
                            is StoreResult.Value -> _state.update {
                                it.copy(generating = false, status = "Aawaaz project mein add ho gayi.")
                            }

                            is StoreResult.Failure -> _state.update {
                                it.copy(generating = false, status = null, error = "Voice save nahi hui: ${attached.message}")
                            }
                        }
                    } else {
                        _state.update { it.copy(generating = false, status = "Aawaaz generate ho gayi.") }
                    }
                }

                is StoreResult.Failure -> _state.update {
                    it.copy(generating = false, status = null, error = "Aawaaz save nahi hui: ${result.message}")
                }
            }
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

    private fun startAgentAutoRun() {
        if (_state.value.agentRunning) return
        agentJob?.cancel()
        agentJob = viewModelScope.launch {
            _state.update {
                it.copy(agentRunning = true, agentPaused = false, agentStage = "Starting", agentProgress = 0f, error = null)
            }
            try {
                // Stage 1: story/episode
                awaitAgentResume()
                setAgentStage("Kahani aur episode plan ho raha hai…", 0.2f)
                val current = _state.value
                val validation = validate(current, needsKey = current.hasGeminiKey)
                if (validation != null) {
                    _state.update { it.copy(error = validation, agentRunning = false, agentStage = "Stopped") }
                    return@launch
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
                setAgentStage("Episode generate ho raha hai…", 0.5f)
                awaitAgentResume()
                val result = withContext(Dispatchers.IO) {
                    if (current.hasGeminiKey) {
                        studio.generate(request, current.style, current.voiceProvider)
                    } else {
                        studio.demo(current.style, current.voiceProvider)
                    }
                }
                when (result) {
                    is StoreResult.Value -> {
                        val projectId = result.value.plan.projectId
                        _state.update { it.copy(lastProjectId = projectId) }
                        _effect.emit(StoryStudioEffect.OpenProject(projectId))
                    }

                    is StoreResult.Failure -> {
                        _state.update {
                            it.copy(error = "Episode save nahi hua: ${result.message}", agentRunning = false, agentStage = "Failed")
                        }
                        return@launch
                    }
                }
                // Stage 2: voice
                awaitAgentResume()
                setAgentStage("Aawaaz generate ho rahi hai…", 0.8f)
                withContext(Dispatchers.IO) {
                    studio.generateVoice(_state.value.style, _state.value.voiceProvider, _state.value.story)
                }
                // Stage 3: evolve taste
                awaitAgentResume()
                setAgentStage("Taste evolve ho raha hai…", 0.95f)
                evolveTasteInternal()
                setAgentStage("Done", 1f)
                _state.update { it.copy(agentRunning = false, agentPaused = false, status = "Agent run complete.") }
            } catch (cancelled: CancellationException) {
                _state.update { it.copy(agentRunning = false, agentPaused = false, agentStage = "Stopped") }
                throw cancelled
            } catch (error: Exception) {
                _state.update {
                    it.copy(agentRunning = false, agentPaused = false, agentStage = "Failed", error = error.message)
                }
            }
        }
    }

    private fun stopAgent() {
        agentJob?.cancel()
        agentJob = null
        _state.update { it.copy(agentRunning = false, agentPaused = false, agentStage = "Stopped", agentProgress = 0f) }
    }

    private suspend fun awaitAgentResume() {
        while (_state.value.agentPaused && _state.value.agentRunning) {
            delay(200)
        }
    }

    private fun setAgentStage(stage: String, progress: Float) {
        _state.update { it.copy(agentStage = stage, agentProgress = progress, status = stage) }
    }

    private fun stepAgent() {
        val current = _state.value
        when {
            current.lastProjectId == null -> drawNow()
            else -> generateVoice()
        }
    }

    private fun drawNow() {
        if (_state.value.hasGeminiKey) generateEpisode() else generateDemo()
    }

    private fun evolveTaste() {
        val current = _state.value
        viewModelScope.launch {
            val policy = withContext(Dispatchers.IO) {
                studio.evolvePolicy(current.style, current.voiceProvider, current.story, success = true)
            }
            _state.update {
                it.copy(
                    status = "Taste evolved (v${policy.agentVersion}).",
                    agentPolicyVersion = policy.agentVersion,
                    tasteNotes = policy.storyNotes,
                )
            }
        }
    }

    private fun evolveTasteInternal() {
        val current = _state.value
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                studio.rememberChoice(current.style, current.voiceProvider)
                if (current.story.isNotBlank()) studio.rememberNote("Agent run: ${current.story.take(80)}")
                studio.evolvePolicy(current.style, current.voiceProvider, current.story, success = true)
            }
        }
    }

    private fun exportProject() {
        val projectId = _state.value.lastProjectId
        if (projectId != null) {
            viewModelScope.launch { _effect.emit(StoryStudioEffect.OpenProject(projectId)) }
        } else {
            _state.update { it.copy(error = "Pehle episode generate karo.") }
        }
    }

    private fun recordFeedback(success: Boolean, note: String) {
        val current = _state.value
        viewModelScope.launch {
            val policy = withContext(Dispatchers.IO) {
                studio.evolvePolicy(current.style, current.voiceProvider, note, success)
            }
            _state.update {
                it.copy(
                    agentPolicyVersion = policy.agentVersion,
                    tasteNotes = policy.storyNotes,
                    status = if (success) "Feedback saved (positive)." else "Feedback saved (negative).",
                )
            }
        }
    }

    private suspend fun finish(result: StoreResult<com.donnclab.kinetiframe.director.episode.AssembledEpisode>) {
        when (result) {
            is StoreResult.Value -> {
                _state.update { it.copy(generating = false, status = null, lastProjectId = result.value.plan.projectId) }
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

        // EXACT_COPY, AI_ART and FULL_CONVERSION are experimental; they fall back to the vector
        // path with the learned style so the screen is never a dead end.

        needsKey && !state.hasGeminiKey ->
            "AI episode ke liye Gemini API key chahiye. Neeche keys section mein daalo, ya offline demo chalao."

        else -> null
    }

    override fun onCleared() {
        super.onCleared()
        agentJob?.cancel()
    }

    private companion object {
        const val FPS = 12
        const val MAX_REFERENCE_BYTES = 8 * 1024 * 1024
    }
}
