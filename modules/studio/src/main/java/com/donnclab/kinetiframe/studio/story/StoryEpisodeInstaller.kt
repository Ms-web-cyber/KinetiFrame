// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.studio.story

import com.donnclab.kinetiframe.actors.data.ActorRepository
import com.donnclab.kinetiframe.actors.data.PerformanceRepository
import com.donnclab.kinetiframe.core.contracts.StoreFailure
import com.donnclab.kinetiframe.core.contracts.StoreResult
import com.donnclab.kinetiframe.core.document.ProjectManifest
import com.donnclab.kinetiframe.data.project.ProjectRepository
import com.donnclab.kinetiframe.data.storage.DocumentFileStore
import com.donnclab.kinetiframe.director.acting.PerformanceBuilder
import com.donnclab.kinetiframe.director.acting.PerformanceRequest
import com.donnclab.kinetiframe.director.character.GeneratedCharacter
import com.donnclab.kinetiframe.director.episode.ActorSlot
import com.donnclab.kinetiframe.director.episode.AssembledEpisode
import com.donnclab.kinetiframe.director.episode.EpisodePlan
import com.donnclab.kinetiframe.director.episode.ProjectAssembler
import com.donnclab.kinetiframe.director.story.Emotion
import com.donnclab.kinetiframe.director.story.VoiceProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/**
 * Writes a director [EpisodePlan] to the same files the editor already reads: actors, project-owned
 * performances, the painted backdrop, one WAV per Hindi line, and finally `manifest.json` +
 * `document.json`. Rendering stays in `:engine`; this class only makes the generated project
 * indistinguishable from a hand-built one, so every editor feature keeps working on it.
 *
 * Voice files are rendered before performances are saved, because the real WAV duration replaces
 * the script's estimate and the lip sync is rebuilt from it. Call this off the main thread.
 */
class StoryEpisodeInstaller(
    private val files: DocumentFileStore,
    private val actors: ActorRepository,
    private val performances: PerformanceRepository,
    private val projects: ProjectRepository,
    private val voices: HindiVoiceSynthesizer,
    private val now: () -> Long = System::currentTimeMillis,
) {
    suspend fun install(plan: EpisodePlan): StoreResult<AssembledEpisode> = withContext(Dispatchers.IO) {
        runCatching { installValue(plan) }
            .fold({ StoreResult.Value(it) }, { StoreResult.Failure(StoreFailure.PROJECT_NOT_CREATED, it) })
    }

    internal suspend fun renderVoice(text: String, voice: VoiceProfile): ByteArray = withContext(Dispatchers.IO) {
        val tempFile = File.createTempFile("kinetiframe-voice-", ".wav")
        try {
            voices.synthesize(text, voice, tempFile)
            tempFile.readBytes()
        } finally {
            tempFile.delete()
        }
    }

    private suspend fun installValue(plan: EpisodePlan): AssembledEpisode {
        val projectDirectory = files.projectDirectory(plan.projectId).apply { mkdirs() }
        val installedCast = plan.cast.map { slot ->
            slot.copy(character = ensureActor(slot.character))
        }

        val audioDirectory = File(projectDirectory, "audio").apply { mkdirs() }
        val rendered = linkedMapOf<String, RenderedVoice>()
        plan.voices.forEach { line ->
            val output = File(audioDirectory, "${line.clipId}.wav")
            rendered[line.clipId] = voices.synthesize(line.text, line.voice, output)
        }

        val voicesWithRealDurations = plan.voices.map { line ->
            val real = requireNotNull(rendered[line.clipId]).durationMicros
            val remainingMicros = (plan.durationMicros - line.startMicros).coerceAtLeast(1L)
            val durationMicros = real.coerceIn(1L, remainingMicros)
            val remainingFrames = (plan.totalFrames - line.startFrame).coerceAtLeast(1)
            val durationFrames = ((durationMicros * plan.fps) / 1_000_000.0)
                .roundToInt()
                .coerceIn(1, remainingFrames)
            line.copy(durationMicros = durationMicros, durationFrames = durationFrames)
        }

        val cast = installedCast.mapIndexed { index, slot ->
            val characterVoices = voicesWithRealDurations.filter { it.characterId == slot.design.id }
            val cues = slot.cues.mapIndexed { cueIndex, cue ->
                val voice = characterVoices.getOrNull(cueIndex)
                cue.copy(
                    durationMicros = voice?.durationMicros
                        ?: cue.durationMicros.coerceAtMost((plan.durationMicros - cue.startMicros).coerceAtLeast(1L)),
                )
            }
            val performance = PerformanceBuilder.build(
                PerformanceRequest(
                    performanceId = slot.performanceId,
                    projectId = plan.projectId,
                    actor = slot.character,
                    displayName = slot.performanceName,
                    durationMicros = plan.durationMicros,
                    cues = cues,
                    emotion = cues.firstOrNull()?.emotion ?: Emotion.NEUTRAL,
                    motion = plan.style.motion,
                    seed = plan.seed + index,
                    createdAtEpochMs = slot.performance.createdAtEpochMs,
                ),
            )
            slot.copy(performance = performance, cues = cues)
        }
        val updatedPlan = plan.copy(cast = cast, voices = voicesWithRealDurations)

        val backdrop = BackdropPainter.paint(plan.backdrop, plan.stage.width, plan.stage.height)
        val background = File(projectDirectory, "background.png")
        BackdropPainter.write(backdrop, background)
        projectDirectory.resolve("thumbnail.png").let { thumbnail ->
            BackdropPainter.write(backdrop, thumbnail)
        }
        backdrop.recycle()

        cast.forEach { slot -> save(performances.save(slot.performance), "performance") }

        val assembled = ProjectAssembler.assemble(
            plan = updatedPlan,
            backdropSourcePath = background.absolutePath,
            voiceSourcePaths = rendered.mapValues { it.value.file.absolutePath },
        )
        val manifest = manifestFor(updatedPlan, projectDirectory)
        save(projects.save(manifest, assembled.document), "project")
        return assembled
    }

    /**
     * Actors are content-addressed by their scene graph: a reinstall of the same story reuses the
     * saved actor and its timestamps, while a redesigned character with the same display name gets
     * a stable variant ID instead of clashing with the existing revision.
     */
    private fun ensureActor(character: GeneratedCharacter): GeneratedCharacter {
        val existing = actors.load(character.actorId)
        if (existing is StoreResult.Value) {
            val (manifest, revision) = existing.value
            if (revision.sceneGraph == character.revision.sceneGraph) {
                return GeneratedCharacter(manifest, revision)
            }
            val variantId = "${character.actorId.take(
                64,
            )}-${character.revision.sceneGraph.hashCode().toUInt().toString(16)}"
            val variant = actors.load(variantId)
            if (variant is StoreResult.Value && variant.value.second.sceneGraph == character.revision.sceneGraph) {
                return GeneratedCharacter(variant.value.first, variant.value.second)
            }
            return saveActor(character, variantId)
        }
        return saveActor(character, character.actorId)
    }

    private fun saveActor(character: GeneratedCharacter, actorId: String): GeneratedCharacter {
        val revisionId = "$actorId-front-v1"
        val manifest = character.manifest.copy(
            actorId = actorId,
            currentRevisionId = revisionId,
            updatedAtEpochMs = myNow(),
        )
        val revision = character.revision.copy(actorId = actorId, revisionId = revisionId)
        save(actors.save(manifest, revision), "actor")
        return GeneratedCharacter(manifest, revision)
    }

    private fun manifestFor(plan: EpisodePlan, projectDirectory: File): ProjectManifest {
        val existing = when (val loaded = projects.load(plan.projectId)) {
            is StoreResult.Value -> loaded.value.first
            is StoreResult.Failure -> null
        }
        val time = myNow()
        val name = uniqueName(plan.title, plan.projectId)
        return ProjectManifest(
            projectId = plan.projectId,
            displayName = name,
            stage = plan.stage,
            fps = plan.fps,
            createdAtEpochMs = existing?.createdAtEpochMs ?: time,
            updatedAtEpochMs = time,
            totalFrames = plan.totalFrames,
            thumbnailPath = File(projectDirectory, "thumbnail.png").absolutePath,
        ).validate()
    }

    private fun uniqueName(title: String, projectId: String): String {
        val base = title.trim().take(60).ifBlank { "Story Episode" }
        var name = base
        var suffix = 2
        while (true) {
            val available = when (val result = projects.isDisplayNameAvailable(name, projectId)) {
                is StoreResult.Value -> result.value
                is StoreResult.Failure -> throw IllegalStateException(result.message, result.cause)
            }
            if (available) return name
            val marker = " ($suffix)"
            name = base.take((60 - marker.length).coerceAtLeast(1)) + marker
            suffix++
            require(suffix < 10_000) { "Could not find a free project name" }
        }
    }

    private fun <T> save(result: StoreResult<T>, label: String): T = when (result) {
        is StoreResult.Value -> result.value

        is StoreResult.Failure -> throw IllegalStateException(
            "Could not save the $label: ${result.message}",
            result.cause,
        )
    }

    private fun myNow(): Long = now()
}
