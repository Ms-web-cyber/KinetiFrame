// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.presentation.storystudio

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.donnclab.kinetiframe.designsystem.theme.Dimens
import com.donnclab.kinetiframe.director.story.ArtMode
import com.donnclab.kinetiframe.director.story.CharacterLookMode
import com.donnclab.kinetiframe.director.story.ReferenceVideoMode
import com.donnclab.kinetiframe.director.story.VoiceProvider
import com.donnclab.kinetiframe.director.style.FlatStylePresets
import com.donnclab.kinetiframe.media.video.ReferenceVideoExtractor
import com.donnclab.kinetiframe.presentation.R
import com.donnclab.kinetiframe.presentation.common.AddFlowTopBar
import com.donnclab.kinetiframe.ui.appViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Story prompt + reference + style choices in, a saved, editable episode out. Cloud generation and
 * the offline demo share this screen; the demo exists so the studio is usable before any key is set.
 */
@Composable
fun StoryStudioRoute(onBack: () -> Unit, onOpenProject: (String) -> Unit) {
    val model: StoryStudioViewModel = appViewModel()
    val state by model.state.collectAsStateWithLifecycle()
    LaunchedEffect(model) {
        model.effect.collect { effect ->
            when (effect) {
                is StoryStudioEffect.OpenProject -> onOpenProject(effect.projectId)
            }
        }
    }
    StoryStudioScreen(state = state, onIntent = model::handleIntent, onBack = onBack)
}

@Composable
private fun StoryStudioScreen(state: StoryStudioState, onIntent: (StoryStudioIntent) -> Unit, onBack: () -> Unit) {
    Scaffold(topBar = {
        AddFlowTopBar(title = stringResource(R.string.story_studio_title), onBack = onBack)
    }) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.spaceL, vertical = Dimens.spaceS),
            verticalArrangement = Arrangement.spacedBy(Dimens.spaceM),
        ) {
            Text(
                stringResource(R.string.story_studio_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = state.story,
                onValueChange = { onIntent(StoryStudioIntent.StoryChanged(it)) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.story_studio_story_label)) },
                placeholder = {
                    Text(stringResource(R.string.story_studio_story_placeholder))
                },
                minLines = 4,
                enabled = !state.generating && !state.learningStyle,
            )

            OutlinedTextField(
                value = state.title,
                onValueChange = { onIntent(StoryStudioIntent.TitleChanged(it)) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.story_studio_title_label)) },
                singleLine = true,
                enabled = !state.generating && !state.learningStyle,
            )

            Section(stringResource(R.string.story_studio_duration_section)) {
                ChoiceRow {
                    listOf(12, 24, 30, 45, 60).forEach { seconds ->
                        ModeChip(
                            label = stringResource(R.string.story_studio_seconds, seconds),
                            selected = state.targetSeconds == seconds,
                            enabled = !state.generating,
                        ) { onIntent(StoryStudioIntent.DurationSelected(seconds)) }
                    }
                }
            }

            Section(stringResource(R.string.story_studio_reference_section)) {
                ChoiceRow {
                    ModeChip(
                        label = stringResource(R.string.story_studio_ref_style_only),
                        selected = state.referenceMode == ReferenceVideoMode.STYLE_ONLY,
                        enabled = !state.generating,
                    ) { onIntent(StoryStudioIntent.ReferenceModeSelected(ReferenceVideoMode.STYLE_ONLY)) }
                    ModeChip(
                        label = stringResource(R.string.story_studio_ref_story_style),
                        selected = state.referenceMode == ReferenceVideoMode.STORY_AND_STYLE,
                        enabled = !state.generating,
                    ) { onIntent(StoryStudioIntent.ReferenceModeSelected(ReferenceVideoMode.STORY_AND_STYLE)) }
                    ModeChip(
                        label = stringResource(R.string.story_studio_ref_full_conversion),
                        selected = state.referenceMode == ReferenceVideoMode.FULL_CONVERSION,
                        enabled = !state.generating,
                    ) { onIntent(StoryStudioIntent.ReferenceModeSelected(ReferenceVideoMode.FULL_CONVERSION)) }
                }
                Text(
                    stringResource(R.string.story_studio_ref_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Section(stringResource(R.string.story_studio_style_section)) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spaceS),
                ) {
                    FlatStylePresets.all.forEach { style ->
                        ModeChip(
                            label = style.displayName,
                            selected = state.style.id == style.id,
                            enabled = !state.generating,
                        ) { onIntent(StoryStudioIntent.StyleSelected(style.id)) }
                    }
                    if (state.learnedStyleName != null) {
                        ModeChip(
                            label = stringResource(R.string.story_studio_learned_style, state.learnedStyleName ?: ""),
                            selected = true,
                            enabled = false,
                        ) {}
                    }
                }
                ReferenceStylePicker(state, onIntent)
            }

            Section(stringResource(R.string.story_studio_character_mode_section)) {
                ChoiceRow {
                    ModeChip(
                        label = stringResource(R.string.story_studio_look_style_inspired),
                        selected = state.lookMode == CharacterLookMode.STYLE_INSPIRED,
                        enabled = !state.generating,
                    ) { onIntent(StoryStudioIntent.LookModeSelected(CharacterLookMode.STYLE_INSPIRED)) }
                    ModeChip(
                        label = stringResource(R.string.story_studio_look_exact_copy),
                        selected = state.lookMode == CharacterLookMode.EXACT_COPY,
                        enabled = !state.generating,
                    ) { onIntent(StoryStudioIntent.LookModeSelected(CharacterLookMode.EXACT_COPY)) }
                }
                if (state.lookMode == CharacterLookMode.EXACT_COPY) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = state.consentToExactCopy,
                            onCheckedChange = { onIntent(StoryStudioIntent.ConsentChanged(it)) },
                            enabled = !state.generating,
                        )
                        Text(
                            stringResource(R.string.story_studio_exact_copy_consent),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            Section(stringResource(R.string.story_studio_art_section)) {
                ChoiceRow {
                    ModeChip(
                        label = stringResource(R.string.story_studio_art_vector),
                        selected = state.artMode == ArtMode.VECTOR,
                        enabled = !state.generating,
                    ) { onIntent(StoryStudioIntent.ArtModeSelected(ArtMode.VECTOR)) }
                    ModeChip(
                        label = stringResource(R.string.story_studio_art_ai),
                        selected = state.artMode == ArtMode.AI_ART,
                        enabled = !state.generating,
                    ) { onIntent(StoryStudioIntent.ArtModeSelected(ArtMode.AI_ART)) }
                }
            }

            VoiceSection(state, onIntent)

            KeysSection(state, onIntent)

            Section(stringResource(R.string.story_studio_taste_section)) {
                if (state.tasteNotes.isNotEmpty()) {
                    Text(
                        state.tasteNotes.takeLast(3).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TasteNoteField(state.generating, onIntent)
            }

            state.error?.let { message ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        message,
                        modifier = Modifier.padding(Dimens.spaceM),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            HorizontalDivider()

            Button(
                onClick = { onIntent(StoryStudioIntent.Generate) },
                enabled = state.canGenerate,
                modifier = Modifier.fillMaxWidth(),
            ) {
                ProgressSpinner(state.generating)
                Text(
                    if (state.hasGeminiKey) {
                        stringResource(
                            R.string.story_studio_generate_ai,
                        )
                    } else {
                        stringResource(R.string.story_studio_generate_ai_needs_key)
                    },
                )
            }

            OutlinedButton(
                onClick = { onIntent(StoryStudioIntent.GenerateVoice) },
                enabled = state.canGenerate,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    if (state.voiceProvider != VoiceProvider.GEMINI || state.hasGeminiKey) {
                        stringResource(R.string.story_studio_generate_voice)
                    } else {
                        stringResource(R.string.story_studio_generate_voice_needs_key)
                    },
                )
            }
            OutlinedButton(
                onClick = { onIntent(StoryStudioIntent.GenerateDemo) },
                enabled = state.canGenerate,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.story_studio_generate_demo))
            }

            HorizontalDivider()

            AgentSection(state = state, onIntent = onIntent)

            state.status?.let { status ->
                Text(
                    status,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                stringResource(R.string.story_studio_footer),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun VoiceSection(state: StoryStudioState, onIntent: (StoryStudioIntent) -> Unit) {
    Section(stringResource(R.string.story_studio_voice_section)) {
        ChoiceRow {
            VoiceChip(stringResource(R.string.story_studio_voice_elevenlabs), VoiceProvider.ELEVENLABS, state, onIntent)
            VoiceChip(stringResource(R.string.story_studio_voice_gemini), VoiceProvider.GEMINI, state, onIntent)
            VoiceChip(stringResource(R.string.story_studio_voice_openai), VoiceProvider.OPENAI, state, onIntent)
            VoiceChip(stringResource(R.string.story_studio_voice_device), VoiceProvider.DEVICE, state, onIntent)
        }
        Text(
            stringResource(R.string.story_studio_voice_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun KeysSection(state: StoryStudioState, onIntent: (StoryStudioIntent) -> Unit) {
    var expanded by remember { mutableStateOf(!state.hasGeminiKey) }
    var gemini by remember { mutableStateOf("") }
    var elevenLabs by remember { mutableStateOf("") }
    var openAi by remember { mutableStateOf("") }
    Section(stringResource(R.string.story_studio_keys_section)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                if (state.hasGeminiKey) {
                    stringResource(
                        R.string.story_studio_gemini_key_set,
                    )
                } else {
                    stringResource(R.string.story_studio_gemini_key_unset)
                },
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = if (state.hasGeminiKey) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            TextButton(onClick = { expanded = !expanded }) {
                Text(
                    if (expanded) {
                        stringResource(
                            R.string.story_studio_keys_hide,
                        )
                    } else {
                        stringResource(R.string.story_studio_keys_show)
                    },
                )
            }
        }
        if (expanded) {
            KeyField(stringResource(R.string.story_studio_gemini_key_label), gemini) { gemini = it }
            KeyField(stringResource(R.string.story_studio_elevenlabs_key_label), elevenLabs) { elevenLabs = it }
            KeyField(stringResource(R.string.story_studio_openai_key_label), openAi) { openAi = it }
            OutlinedButton(
                onClick = { onIntent(StoryStudioIntent.SaveKeys(gemini, elevenLabs, openAi)) },
                enabled = !state.generating,
            ) { Text(stringResource(R.string.story_studio_keys_save)) }
            Text(
                stringResource(R.string.story_studio_keys_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun KeyField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
    )
}

@Composable
private fun TasteNoteField(enabled: Boolean, onIntent: (StoryStudioIntent) -> Unit) {
    var note by remember { mutableStateOf("") }
    OutlinedTextField(
        value = note,
        onValueChange = { note = it },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.story_studio_taste_note_label)) },
        placeholder = { Text(stringResource(R.string.story_studio_taste_note_placeholder)) },
        enabled = enabled,
    )
    OutlinedButton(
        onClick = {
            onIntent(StoryStudioIntent.SaveNote(note))
            note = ""
        },
        enabled = enabled && note.isNotBlank(),
    ) { Text(stringResource(R.string.story_studio_taste_save)) }
}

@Composable
private fun ReferenceStylePicker(state: StoryStudioState, onIntent: (StoryStudioIntent) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
        scope.launch {
            val bytes = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            }
            if (bytes != null) onIntent(StoryStudioIntent.LearnStyle(bytes, mime))
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.spaceS)) {
        OutlinedButton(
            onClick = { picker.launch("image/*") },
            enabled = !state.generating && !state.learningStyle,
        ) { Text(stringResource(R.string.story_studio_reference_photo)) }
        if (state.learningStyle) {
            CircularProgressIndicator(modifier = Modifier.size(Dimens.iconSPlus), strokeWidth = Dimens.spaceXxs)
        }
    }
}

@Composable
private fun ProgressSpinner(visible: Boolean) {
    if (!visible) return
    CircularProgressIndicator(
        modifier = Modifier.size(Dimens.iconSPlus),
        strokeWidth = Dimens.spaceXxs,
        color = MaterialTheme.colorScheme.onPrimary,
    )
    Spacer(Modifier.padding(horizontal = Dimens.spaceXsPlus))
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.spaceXsPlus)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        content()
    }
}

@Composable
private fun ChoiceRow(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Dimens.spaceS),
        content = content,
    )
}

@Composable
private fun ModeChip(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
    )
}

@Composable
private fun VoiceChip(
    label: String,
    provider: VoiceProvider,
    state: StoryStudioState,
    onIntent: (StoryStudioIntent) -> Unit,
) {
    ModeChip(
        label = label,
        selected = state.voiceProvider == provider,
        enabled = !state.generating,
    ) { onIntent(StoryStudioIntent.VoiceProviderSelected(provider)) }
}

@Composable
private fun AgentSection(state: StoryStudioState, onIntent: (StoryStudioIntent) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val extractor = ReferenceVideoExtractor()
            val extracted = withContext(Dispatchers.IO) {
                extractor.extract(context, uri, frameCount = 5)
            }
            val motion = withContext(Dispatchers.IO) {
                extractor.motionSummary(context, uri)
            }
            onIntent(
                StoryStudioIntent.AgentWatchVideo(
                    uri = uri.toString(),
                    durationMs = extracted.durationMs,
                    frameCount = extracted.frames.size,
                ),
            )
            onIntent(StoryStudioIntent.SaveNote("Video: ${motion}"))
            extracted.frames.firstOrNull()?.let { bytes ->
                onIntent(StoryStudioIntent.LearnStyle(bytes, "image/png"))
            }
        }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Dimens.spaceS)) {
        Text(stringResource(R.string.story_studio_agent_section), fontWeight = FontWeight.SemiBold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = state.agentMode, onCheckedChange = { onIntent(StoryStudioIntent.ToggleAgentMode) })
            Text(stringResource(R.string.story_studio_agent_mode))
        }
        if (state.agentMode) {
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.spaceS)) {
                OutlinedButton(onClick = { videoPicker.launch("video/*") }, enabled = !state.agentRunning) {
                    Text(stringResource(R.string.story_studio_agent_watch_video))
                }
                state.selectedVideoUri?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.spaceS)) {
                if (!state.agentRunning) {
                    Button(onClick = { onIntent(StoryStudioIntent.AgentAutoRun) }, enabled = state.canGenerate) {
                        Text(stringResource(R.string.story_studio_agent_auto_run))
                    }
                } else {
                    if (state.agentPaused) {
                        OutlinedButton(onClick = { onIntent(StoryStudioIntent.AgentResume) }) {
                            Text(stringResource(R.string.story_studio_agent_resume))
                        }
                    } else {
                        OutlinedButton(onClick = { onIntent(StoryStudioIntent.AgentPause) }) {
                            Text(stringResource(R.string.story_studio_agent_pause))
                        }
                    }
                    OutlinedButton(onClick = { onIntent(StoryStudioIntent.AgentStop) }) {
                        Text(stringResource(R.string.story_studio_agent_stop))
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(Dimens.spaceS),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                OutlinedButton(onClick = { onIntent(StoryStudioIntent.AgentStepNext) }, enabled = !state.agentRunning) {
                    Text(stringResource(R.string.story_studio_agent_step))
                }
                OutlinedButton(onClick = { onIntent(StoryStudioIntent.AgentDrawNow) }, enabled = !state.agentRunning && state.canGenerate) {
                    Text(stringResource(R.string.story_studio_agent_draw))
                }
                OutlinedButton(onClick = { onIntent(StoryStudioIntent.AgentVoiceNow) }, enabled = !state.agentRunning && state.story.isNotBlank()) {
                    Text(stringResource(R.string.story_studio_agent_voice))
                }
                OutlinedButton(onClick = { onIntent(StoryStudioIntent.AgentEvolveTaste) }, enabled = !state.agentRunning) {
                    Text(stringResource(R.string.story_studio_agent_evolve))
                }
                OutlinedButton(onClick = { onIntent(StoryStudioIntent.AgentExport) }, enabled = state.lastProjectId != null) {
                    Text(stringResource(R.string.story_studio_agent_export))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.spaceS)) {
                OutlinedButton(onClick = { onIntent(StoryStudioIntent.AgentFeedback(true)) }) {
                    Text(stringResource(R.string.story_studio_agent_feedback_good))
                }
                OutlinedButton(onClick = { onIntent(StoryStudioIntent.AgentFeedback(false)) }) {
                    Text(stringResource(R.string.story_studio_agent_feedback_bad))
                }
            }
            state.agentStage?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            if (state.agentRunning) {
                LinearProgressIndicator(progress = { state.agentProgress }, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
