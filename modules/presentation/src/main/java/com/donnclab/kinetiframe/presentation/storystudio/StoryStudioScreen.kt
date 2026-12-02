// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.presentation.storystudio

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.donnclab.kinetiframe.designsystem.theme.Dimens
import com.donnclab.kinetiframe.director.story.ArtMode
import com.donnclab.kinetiframe.director.story.CharacterLookMode
import com.donnclab.kinetiframe.director.story.ReferenceVideoMode
import com.donnclab.kinetiframe.director.story.VoiceProvider
import com.donnclab.kinetiframe.director.style.FlatStylePresets
import com.donnclab.kinetiframe.presentation.R
import com.donnclab.kinetiframe.presentation.common.AddFlowTopBar
import com.donnclab.kinetiframe.ui.appViewModel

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
internal fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.spaceXsPlus)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        content()
    }
}

@Composable
internal fun ChoiceRow(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Dimens.spaceS),
        content = content,
    )
}

@Composable
internal fun ModeChip(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
    )
}
