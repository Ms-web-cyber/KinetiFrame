// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.presentation.storystudio

import com.donnclab.kinetiframe.director.story.ArtMode
import com.donnclab.kinetiframe.director.story.CharacterLookMode
import com.donnclab.kinetiframe.director.story.ReferenceVideoMode
import com.donnclab.kinetiframe.director.story.VoiceProvider
import com.donnclab.kinetiframe.director.style.FlatStylePresets
import com.donnclab.kinetiframe.director.style.StyleProfile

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
