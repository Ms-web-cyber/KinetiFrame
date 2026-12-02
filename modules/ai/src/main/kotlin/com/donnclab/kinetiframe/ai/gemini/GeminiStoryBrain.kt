// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.ai.gemini

import com.donnclab.kinetiframe.ai.AiJson
import com.donnclab.kinetiframe.ai.AiProviderException
import com.donnclab.kinetiframe.director.acting.SpeechTiming
import com.donnclab.kinetiframe.director.story.CharacterBrief
import com.donnclab.kinetiframe.director.story.DialogueCue
import com.donnclab.kinetiframe.director.story.Emotion
import com.donnclab.kinetiframe.director.story.Screenplay
import com.donnclab.kinetiframe.director.story.ScreenplayScene
import com.donnclab.kinetiframe.director.story.ScreenplayShot
import com.donnclab.kinetiframe.director.story.StoryBrain
import com.donnclab.kinetiframe.director.story.StoryDraft
import com.donnclab.kinetiframe.director.story.StoryLanguage
import com.donnclab.kinetiframe.director.story.StoryRequest
import com.donnclab.kinetiframe.director.story.TasteProfile
import com.donnclab.kinetiframe.director.style.StyleProfile
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Writes a complete Hindi episode with Gemini, then validates every frame of it against the same
 * models the offline demo uses. The model only proposes names, dialogue and shot durations; this
 * class owns every timing decision, so a hallucinated two-minute line can never break a 24 second
 * episode. Voice casting happens later through [com.donnclab.kinetiframe.director.story.VoiceCaster].
 */
class GeminiStoryBrain(
    private val http: com.donnclab.kinetiframe.ai.net.AiHttp,
    private val apiKey: String,
    private val model: String = "gemini-2.5-flash",
) : StoryBrain {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    override suspend fun draft(request: StoryRequest, style: StyleProfile, taste: TasteProfile): StoryDraft {
        val api = GeminiApi(http = http, apiKey = apiKey, model = model)
        val text = api.generateText(
            prompt = prompt(request, style, taste),
            system = SYSTEM,
            temperature = 0.9f,
            jsonResponse = true,
        )
        return parse(text, request)
    }

    private fun prompt(request: StoryRequest, style: StyleProfile, taste: TasteProfile): String {
        val language = when (request.language) {
            StoryLanguage.HINDI ->
                "Write every spoken line in natural Hindi using Devanagari script. Keep action lines in simple Hinglish."

            StoryLanguage.HINGLISH ->
                "Write every spoken line in Hinglish (Hindi in Roman letters) with common English words. Keep it easy for a Hindi TTS voice to read."
        }
        val direction = taste.directionFor(style.id).joinToString("\n") { "- $it" }.ifBlank { "- none yet" }
        return """
            Story idea from the user:
            "${request.logline}"

            Make a ${request.targetSeconds}-second flat 2D hand-drawn cartoon episode (FlipaClip style)
            with ${if (request.cast.isEmpty()) "2-3" else request.cast.size} speaking characters.
            $language
            Style: ${style.displayName}; bold ink lines, flat colours, simple shapes, no gradients,
            no on-screen text, no logos, no photorealism.
            The user's learned preferences:
            $direction

            Return ONLY a JSON object, no markdown, with this exact shape:
            {
              "cast": [
                {"id": "mira", "displayName": "Meera", "role": "beti, curious child",
                 "ageHint": 8, "personality": "curious, bubbly"}
              ],
              "scenes": [
                {"heading": "SCENE 1 - AANGAN, SHAAM", "location": "Ghar ka aangan", "timeOfDay": "Shaam",
                 "shots": [
                   {"action": "Meera aasman ki taraf dekhti hai.",
                    "camera": "PUSH_IN",
                    "durationSeconds": 6.0,
                    "dialogue": [
                      {"characterId": "mira", "text": "पापा, सूरज रोज़ छुप क्यों जाता है?",
                       "startSeconds": 0.8, "emotion": "THOUGHTFUL"}
                    ]}
                 ]}
              ]
            }

            Rules:
            - 2-4 scenes, 4-8 shots in total. Every shot needs 1-3 spoken lines, except at most one silent beat.
            - Shot durations sum to about ${request.targetSeconds} seconds; every shot lasts 1-12 seconds.
            - camera is one of: PUSH_IN, PULL_OUT, PAN, TILT, HANDHELD, WHIP_PAN, FOLLOW.
            - emotion is one of: NEUTRAL, HAPPY, SAD, ANGRY, SURPRISED, THOUGHTFUL, EXCITED, CALM.
            - characterId must match a cast id. Each character keeps a distinct way of speaking.
            - A line is at most 18 words; it must finish inside its shot.
            - Every character needs at least one line, and the last shot should end on a warm, complete feeling.
        """.trimIndent()
    }

    private fun parse(text: String, request: StoryRequest): StoryDraft {
        val dto = try {
            json.decodeFromString(StoryDraftDto.serializer(), AiJson.extractObject(text))
        } catch (error: Exception) {
            throw AiProviderException("Gemini", null, "Gemini ki story ka format galat hai. Dobara try karo.", error)
        }
        if (dto.cast.isEmpty()) throw AiProviderException("Gemini", null, "Gemini ne koi character nahi banaya.")
        if (dto.scenes.isEmpty()) throw AiProviderException("Gemini", null, "Gemini ne koi scene nahi banaya.")

        val taken = mutableSetOf<String>()
        val cast = dto.cast.take(8).mapIndexed { index, item -> item.toBrief(index, taken) }
        val known = cast.map { it.id }.toSet()
        // The model usually echoes IDs exactly, but names and casing drift; resolve every line
        // through both the raw ID and the display name before trusting it.
        val speakers = buildMap<String, String> {
            dto.cast.take(8).forEachIndexed { index, raw ->
                val brief = cast[index]
                raw.id?.trim()?.lowercase()?.let { put(it, brief.id) }
                put(brief.displayName.lowercase(), brief.id)
            }
        }
        val scenes = dto.scenes.take(6).map { it.toScene(speakers) }.filter { it.shots.isNotEmpty() }
        if (scenes.isEmpty()) throw AiProviderException("Gemini", null, "Gemini ki story mein koi shot nahi hai.")

        val fitted = fitTiming(scenes, request.targetSeconds)
        var lineBudget = 48
        val scripted = fitted.map { scene ->
            scene.copy(
                shots = scene.shots.map { shot ->
                    val kept = placeLines(shot.dialogue, shot.durationSeconds, known).take(lineBudget)
                    lineBudget -= kept.size
                    shot.copy(dialogue = kept)
                },
            )
        }.filter { scene -> scene.shots.any { it.dialogue.isNotEmpty() } }
        if (scripted.isEmpty()) {
            throw AiProviderException(
                "Gemini",
                null,
                "Gemini ki story mein koi dialogue nahi bacha.",
            )
        }
        if (scripted.flatMap { it.shots }.flatMap { it.dialogue }.isEmpty()) {
            throw AiProviderException("Gemini", null, "Gemini ki story khaali hai.")
        }

        return StoryDraft(
            cast = cast,
            screenplay = Screenplay(
                title = request.title,
                logline = request.logline,
                scenes = scripted,
            ),
        )
    }

    /**
     * Scales the model's shot lengths onto the requested episode length. After scaling, one small
     * adjustment on the longest shot makes the sum land within a tenth of a second of target, so
     * project frame counts stay stable across regenerations.
     */
    private fun fitTiming(scenes: List<ScreenplayScene>, targetSeconds: Int): List<ScreenplayScene> {
        val raw = scenes.flatMap { it.shots }.map { it.durationSeconds }
        if (raw.isEmpty()) return scenes
        val scale = (targetSeconds.toFloat() / raw.sum()).coerceIn(0.25f, 4f)
        val durations = raw.map { (it * scale).coerceIn(1f, 30f) }.toMutableList()
        val gap = targetSeconds - durations.sum()
        if (abs(gap) > 0.1f) {
            // One clamped shot absorbs the rounding difference; every shot still respects 1..30s.
            val index = durations.indices.maxBy { durations[it] }
            durations[index] = (durations[index] + gap).coerceIn(1f, 30f)
        }

        var cursor = 0
        return scenes.map { scene ->
            scene.copy(
                shots = scene.shots.map { shot ->
                    shot.copy(durationSeconds = durations[cursor++])
                },
            )
        }
    }

    /**
     * Places each line inside its shot sequentially: measured by the same Hindi estimator the
     * offline demo uses, never overlapping, and dropped only if the shot cannot hold it. The
     * installer replaces these estimates with real TTS durations later.
     */
    private fun placeLines(lines: List<DialogueCue>, shotSeconds: Float, known: Set<String>): List<DialogueCue> {
        val shotMicros = (shotSeconds * 1_000_000.0).roundToLong()
        var previousEnd = 150_000L
        return lines.mapNotNull { cue ->
            if (cue.characterId !in known) return@mapNotNull null
            val available = shotMicros - previousEnd - 100_000L
            if (available < 500_000L) return@mapNotNull null
            val wanted = SpeechTiming.estimate(cue.text).coerceAtMost(available)
            val start = previousEnd.coerceAtMost(shotMicros - wanted).coerceAtLeast(0L)
            previousEnd = start + wanted + 150_000L
            cue.copy(startMicros = start, durationMicros = wanted)
        }
    }

    @Serializable
    private data class StoryDraftDto(val cast: List<CastDto> = emptyList(), val scenes: List<SceneDto> = emptyList())

    @Serializable
    private data class CastDto(
        val id: String? = null,
        val displayName: String? = null,
        val role: String? = null,
        val ageHint: Int? = null,
        val personality: String? = null,
    ) {
        fun toBrief(index: Int, taken: MutableSet<String>): CharacterBrief {
            val base = slug(id ?: displayName, index)
            var unique = base
            var suffix = 2
            while (!taken.add(unique)) unique = "${base.take(38)}-$suffix".also { suffix++ }
            return CharacterBrief(
                id = unique,
                displayName = displayName?.trim()?.take(60)?.ifBlank { null } ?: unique.replace('-', ' ')
                    .replaceFirstChar { it.uppercase() },
                role = role?.trim()?.take(80)?.ifBlank { null } ?: "story character",
                ageHint = ageHint?.coerceIn(1, 120),
                personality = personality?.trim()?.take(240).orEmpty(),
            )
        }
    }

    @Serializable
    private data class SceneDto(
        val heading: String? = null,
        val location: String? = null,
        val timeOfDay: String? = null,
        val shots: List<ShotDto> = emptyList(),
    ) {
        fun toScene(speakers: Map<String, String>): ScreenplayScene = ScreenplayScene(
            heading = heading?.trim()?.take(120)?.ifBlank { null } ?: "SCENE",
            location = location?.trim()?.take(120)?.ifBlank { null } ?: "Ghar",
            timeOfDay = timeOfDay?.trim()?.take(40)?.ifBlank { null } ?: "Din",
            shots = shots.take(32).mapIndexedNotNull { index, shot ->
                shot.toShot(index, speakers)
            },
        )
    }

    @Serializable
    private data class ShotDto(
        val action: String? = null,
        val camera: String? = null,
        val durationSeconds: Float? = null,
        val dialogue: List<LineDto> = emptyList(),
    ) {
        fun toShot(index: Int, speakers: Map<String, String>): ScreenplayShot? {
            val description = action?.trim()?.take(600)?.ifBlank { null } ?: return null
            return ScreenplayShot(
                id = "shot-${index + 1}",
                action = description,
                camera = camera?.trim()?.take(40) ?: "PUSH_IN",
                durationSeconds = (durationSeconds ?: 4f).coerceIn(1f, 30f),
                dialogue = dialogue.take(32).mapNotNull { line ->
                    line.toCue(speakers[line.characterId?.trim()?.lowercase()])
                },
            )
        }
    }

    @Serializable
    private data class LineDto(
        val characterId: String? = null,
        val text: String? = null,
        val startSeconds: Float? = null,
        val emotion: String? = null,
    ) {
        fun toCue(resolvedSpeaker: String?): DialogueCue? {
            val speaker = resolvedSpeaker ?: characterId?.trim()?.take(80)?.ifBlank { null } ?: return null
            val line = text?.trim()?.take(1_000)?.ifBlank { null } ?: return null
            return DialogueCue(
                characterId = speaker,
                text = line,
                startMicros = ((startSeconds ?: 0.8f).coerceAtLeast(0f) * 1_000_000f).roundToLong(),
                durationMicros = SpeechTiming.estimate(line),
                emotion = emotion?.uppercase()?.let { name ->
                    runCatching { Emotion.valueOf(name) }.getOrNull()
                } ?: Emotion.NEUTRAL,
            )
        }
    }

    private companion object {
        const val SYSTEM =
            "You are the head writer of KinetiFrame, a Hindi flat-2D animation studio. " +
                "You write tiny, warm, visual stories for a hand-drawn 12 fps cartoon. " +
                "You answer with JSON only. No markdown, no commentary."
    }
}

/** A stable, storage-safe character ID derived from whatever the model called it. */
private fun slug(raw: String?, index: Int): String {
    val slug = raw.orEmpty().lowercase()
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
        .take(40)
    return slug.ifBlank { "character-${index + 1}" }
}
