// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.studio.story

import com.donnclab.kinetiframe.ai.AiCredentialStore
import com.donnclab.kinetiframe.ai.AiCredentials
import com.donnclab.kinetiframe.ai.gemini.GeminiStoryBrain
import com.donnclab.kinetiframe.ai.gemini.GeminiStyleReader
import com.donnclab.kinetiframe.ai.net.AiHttp
import com.donnclab.kinetiframe.ai.voice.ElevenLabsVoiceRenderer
import com.donnclab.kinetiframe.ai.voice.GeminiVoiceRenderer
import com.donnclab.kinetiframe.ai.voice.OpenAiVoiceRenderer
import com.donnclab.kinetiframe.core.contracts.StoreFailure
import com.donnclab.kinetiframe.core.contracts.StoreResult
import com.donnclab.kinetiframe.core.document.AssetKind
import com.donnclab.kinetiframe.core.document.AudioClipPlacement
import com.donnclab.kinetiframe.core.document.ProjectAsset
import com.donnclab.kinetiframe.director.episode.AssembledEpisode
import com.donnclab.kinetiframe.director.episode.DemoEpisodeFactory
import com.donnclab.kinetiframe.director.episode.EpisodeComposer
import com.donnclab.kinetiframe.director.episode.ToonComedyDemoFactory
import com.donnclab.kinetiframe.director.story.StoryRequest
import com.donnclab.kinetiframe.director.story.StyleLearning
import com.donnclab.kinetiframe.director.story.TasteProfile
import com.donnclab.kinetiframe.director.story.VoiceCaster
import com.donnclab.kinetiframe.director.story.VoiceProfile
import com.donnclab.kinetiframe.director.story.VoiceProvider
import com.donnclab.kinetiframe.director.style.FlatStylePresets
import com.donnclab.kinetiframe.director.style.StyleProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * The story screen's use cases: plan a story from the user's prompt, read a reference's style,
 * remember taste, or run the bundled offline demo. Screens never touch providers, files or the
 * planner directly; they call this one object and receive a saved project.
 */
class StoryStudioService(
    private val installer: StoryEpisodeInstaller,
    private val http: AiHttp,
    private val credentials: AiCredentialStore,
    private val tastes: TasteStore,
    private val projects: com.donnclab.kinetiframe.data.project.ProjectRepository,
    private val files: com.donnclab.kinetiframe.data.storage.DocumentFileStore,
    private val environment: Environment = Environment(),
) {
    /** Clock and project-id source, injectable so tests get stable ids and timestamps. */
    class Environment(
        val now: () -> Long = System::currentTimeMillis,
        val newProjectId: () -> String = { "story-${UUID.randomUUID()}" },
    )

    private val now: () -> Long = environment.now
    private val newProjectId: () -> String = environment.newProjectId

    fun taste(): TasteProfile = tastes.load()

    fun credentials(): AiCredentials = credentials.load()

    fun saveCredentials(credentials: AiCredentials) = this.credentials.save(credentials)

    fun rememberNote(note: String): TasteProfile {
        val updated = StyleLearning.withNote(tastes.load(), note, now())
        tastes.save(updated)
        return updated
    }

    fun rememberChoice(style: StyleProfile, provider: VoiceProvider): TasteProfile {
        val updated = tastes.load().copy(
            preferredStyleId = style.id,
            preferredVoiceProvider = provider,
            updatedAtEpochMs = now(),
        )
        tastes.save(updated)
        return updated
    }

    fun evolvePolicy(style: StyleProfile, provider: VoiceProvider, note: String, success: Boolean): TasteProfile {
        val updated = StyleLearning.evolve(tastes.load(), note, style, provider, success, now())
        tastes.save(updated)
        return updated
    }

    /**
     * The offline episode. It runs through the exact planner and installer the AI path uses, so a
     * phone without a key still produces actors, distinct Hindi voices, camera and an exportable
     * project -- and the user can try any learned or preset style.
     */
    suspend fun demo(
        style: StyleProfile,
        provider: VoiceProvider = VoiceProvider.DEVICE,
    ): StoreResult<AssembledEpisode> {
        val demo = if (style.id == FlatStylePresets.TOON_COMEDY_ID) {
            ToonComedyDemoFactory
        } else {
            DemoEpisodeFactory
        }
        val base = demo.request
        val cast = if (provider == VoiceProvider.DEVICE) {
            base.cast
        } else {
            VoiceCaster.cast(base.cast, provider)
        }
        val request = base.copy(styleId = style.id, cast = cast)
        return install(
            EpisodeComposer.compose(
                request = request,
                screenplay = demo.screenplay,
                projectId = newProjectId(),
                style = style,
                seed = 1,
                nowEpochMs = now(),
            ),
        )
    }

    /** The AI episode: Gemini writes, the chosen voice provider speaks, the studio saves. */
    suspend fun generate(
        request: StoryRequest,
        style: StyleProfile,
        provider: VoiceProvider,
    ): StoreResult<AssembledEpisode> {
        val key = credentials.load().gemini
        if (key.isBlank()) {
            return StoreResult.Failure(
                StoreFailure.PROJECT_NOT_CREATED,
                IllegalStateException("Gemini API key set nahi hai. Settings mein key daalo ya offline demo banao."),
            )
        }
        return try {
            val draft = GeminiStoryBrain(http = http, apiKey = key).draft(request, style, tastes.load())
            val cast = VoiceCaster.cast(draft.cast, provider)
            val plan = EpisodeComposer.compose(
                request = request.copy(cast = cast, styleId = style.id),
                screenplay = draft.screenplay,
                projectId = newProjectId(),
                style = style,
                seed = now().toInt(),
                nowEpochMs = now(),
            )
            val result = install(plan)
            if (result is StoreResult.Value) rememberChoice(style, provider)
            result
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            StoreResult.Failure(StoreFailure.PROJECT_NOT_CREATED, error)
        }
    }

    /** Generates TTS audio for the current story using the selected voice provider. */
    suspend fun generateVoice(style: StyleProfile, provider: VoiceProvider, story: String): StoreResult<ByteArray> {
        val text = story.trim()
        if (text.isBlank()) {
            return StoreResult.Failure(
                StoreFailure.PROJECT_NOT_CREATED,
                IllegalArgumentException("Pehle apni kahani ya idea likho."),
            )
        }
        val key = credentials.load().forProvider(provider)
        if (provider != VoiceProvider.DEVICE && key.isBlank()) {
            return StoreResult.Failure(
                StoreFailure.PROJECT_NOT_CREATED,
                IllegalStateException("${provider.name} API key set nahi hai. Voice generation ke liye key chahiye."),
            )
        }
        return try {
            val voiceProfile = VoiceProfile(
                provider = provider,
                style = style.displayName.take(80),
            )
            val audio = when (provider) {
                VoiceProvider.GEMINI ->
                    GeminiVoiceRenderer(http = http, apiKey = key).render(text, voiceProfile)

                VoiceProvider.ELEVENLABS ->
                    ElevenLabsVoiceRenderer(http = http, apiKey = key).render(text, voiceProfile)

                VoiceProvider.OPENAI ->
                    OpenAiVoiceRenderer(http = http, apiKey = key).render(text, voiceProfile)

                VoiceProvider.DEVICE ->
                    installer.renderVoice(text, voiceProfile)
            }
            StoreResult.Value(audio)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            StoreResult.Failure(StoreFailure.PROJECT_NOT_CREATED, error)
        }
    }

    /**
     * Extracts a reusable style card from a reference image. Full video-to-animation keeps the same
     * entry point: the caller supplies the keyframe it chose, so a later video extractor only adds
     * frame selection, not a second style pipeline.
     */
    suspend fun readStyle(
        image: ByteArray,
        mimeType: String,
        displayName: String,
        base: StyleProfile = FlatStylePresets.FlipaClipFlat,
    ): StoreResult<StyleProfile> {
        val key = credentials.load().gemini
        if (key.isBlank()) {
            return StoreResult.Failure(
                StoreFailure.PROJECT_NOT_CREATED,
                IllegalStateException("Reference style padhne ke liye Gemini API key chahiye."),
            )
        }
        return try {
            val learned = GeminiStyleReader(http = http, apiKey = key).read(image, mimeType, displayName, base)
            tastes.save(StyleLearning.rememberStyle(tastes.load(), learned, now()))
            StoreResult.Value(learned)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            StoreResult.Failure(StoreFailure.PROJECT_NOT_CREATED, error)
        }
    }

    /**
     * Attaches a generated voice clip to an existing project so the standalone "Voice Now" action
     * is not a dead end: the WAV is written under the project's audio/ folder and registered as an
     * audio clip on track 1.
     */
    suspend fun attachVoiceToProject(projectId: String, audio: ByteArray): StoreResult<String> =
        withContext(Dispatchers.IO) {
            try {
                val (manifest, document) = when (val loaded = projects.load(projectId)) {
                    is StoreResult.Value -> loaded.value

                    is StoreResult.Failure -> return@withContext StoreResult.Failure(
                        com.donnclab.kinetiframe.core.contracts.StoreFailure.PROJECT_NOT_CREATED,
                        IllegalStateException(loaded.message, loaded.cause),
                    )
                }
                val audioDirectory = File(files.projectDirectory(projectId), "audio").apply { mkdirs() }
                val clipId = "voice-extra-${UUID.randomUUID()}"
                val audioFile = File(audioDirectory, "$clipId.wav")
                audioFile.writeBytes(audio)
                val assetId = "audio-$clipId"
                val assets = document.project.assets.toMutableMap()
                assets[assetId] = ProjectAsset(
                    id = assetId,
                    kind = AssetKind.AUDIO,
                    sourcePath = audioFile.absolutePath,
                    width = 0,
                    height = 0,
                )
                val clips = document.project.audioClips.toMutableMap()
                clips[clipId] = AudioClipPlacement(
                    clipId = clipId,
                    assetId = assetId,
                    trackIndex = 1,
                    label = EXTRA_VOICE_LABEL,
                    startFrame = 0,
                    durationFrames = 1,
                    sourceDurationMicros = audio.size.toLong(),
                    waveformPeaks = emptyList(),
                )
                val updatedDocument = document.copy(
                    project = document.project.copy(assets = assets, audioClips = clips),
                )
                val updatedManifest = manifest.copy(updatedAtEpochMs = now())
                when (val saved = projects.save(updatedManifest, updatedDocument)) {
                    is StoreResult.Value -> StoreResult.Value(clipId)

                    is StoreResult.Failure -> StoreResult.Failure(
                        com.donnclab.kinetiframe.core.contracts.StoreFailure.PROJECT_NOT_CREATED,
                        IllegalStateException(saved.message, saved.cause),
                    )
                }
            } catch (error: Exception) {
                StoreResult.Failure(
                    com.donnclab.kinetiframe.core.contracts.StoreFailure.PROJECT_NOT_CREATED,
                    error,
                )
            }
        }

    private suspend fun install(plan: com.donnclab.kinetiframe.director.episode.EpisodePlan) = installer.install(plan)
}

/** Editor label for a standalone voice clip. */
private const val EXTRA_VOICE_LABEL = "Extra voice"
