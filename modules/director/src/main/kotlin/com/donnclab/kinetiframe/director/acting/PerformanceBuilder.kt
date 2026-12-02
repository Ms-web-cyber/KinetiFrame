// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.acting

import com.donnclab.kinetiframe.core.actor.artwork.ActorArtworkKey
import com.donnclab.kinetiframe.core.actor.document.PerformanceDocument
import com.donnclab.kinetiframe.core.actor.motion.ActorPoseKey
import com.donnclab.kinetiframe.core.actor.motion.CurveInterpolation
import com.donnclab.kinetiframe.core.actor.motion.PerformancePlayback
import com.donnclab.kinetiframe.director.character.GeneratedCharacter
import com.donnclab.kinetiframe.director.story.DialogueCue
import com.donnclab.kinetiframe.director.story.Emotion
import com.donnclab.kinetiframe.director.style.MotionStyle
import java.util.TreeMap
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

data class PerformanceRequest(
    val performanceId: String,
    val projectId: String,
    val actor: GeneratedCharacter,
    val displayName: String,
    val durationMicros: Long,
    val cues: List<DialogueCue> = emptyList(),
    val emotion: Emotion = Emotion.NEUTRAL,
    val motion: MotionStyle = MotionStyle.SMOOTH,
    val seed: Int = 1,
    val createdAtEpochMs: Long = 0L,
)

/**
 * Turns dialogue timing into an editable performance: idle breathing, a head tilt that follows the
 * emotion, a raised hand on each line, blinks, and per-syllable mouth keys. The output is an
 * ordinary [PerformanceDocument], so the animator can open it in Actor Studio and change any key.
 */
object PerformanceBuilder {
    private const val POSE_STEP_MICROS = 200_000L
    private const val BLINK_MICROS = 90_000L

    fun build(request: PerformanceRequest): PerformanceDocument {
        val cues = request.cues.sortedBy { it.startMicros }
        require(cues.all { it.endMicros <= request.durationMicros }) {
            "Dialogue runs past the performance duration"
        }
        val actor = request.actor
        val rest = actor.revision.sceneGraph.bones.mapValues { (_, bone) -> bone.localTransform.rotationDegrees }
        val gestures = planGestures(cues, request.emotion, request.motion, request.seed)
        val poseKeys = planPoses(request, cues, gestures, rest)
        val artworkKeys = planArtwork(request, cues, gestures)
        return PerformanceDocument(
            performanceId = request.performanceId,
            projectId = request.projectId,
            actorId = actor.actorId,
            actorRevisionId = actor.revisionId,
            displayName = request.displayName.take(60),
            durationMicros = request.durationMicros,
            playback = PerformancePlayback.END_HOLD,
            poseKeys = poseKeys,
            artworkKeys = artworkKeys,
            poseInterpolation = CurveInterpolation.SMOOTH,
            createdAtEpochMs = request.createdAtEpochMs,
            updatedAtEpochMs = request.createdAtEpochMs,
        ).validate()
    }

    fun eyesFor(emotion: Emotion): String = when (emotion) {
        Emotion.HAPPY, Emotion.EXCITED -> "happy"
        Emotion.SAD -> "sad"
        Emotion.ANGRY -> "angry"
        Emotion.SURPRISED -> "wide"
        Emotion.THOUGHTFUL -> "half"
        Emotion.NEUTRAL, Emotion.CALM -> "open"
    }

    fun restMouthFor(emotion: Emotion): String = when (emotion) {
        Emotion.HAPPY, Emotion.EXCITED -> "smile"
        Emotion.SAD, Emotion.ANGRY -> "frown"
        Emotion.SURPRISED -> "o"
        Emotion.THOUGHTFUL -> "smirk"
        Emotion.NEUTRAL, Emotion.CALM -> "default"
    }

    private data class Gesture(
        val startMicros: Long,
        val endMicros: Long,
        val handBone: String,
        val handVariant: String,
        val side: Int,
    )

    private fun planGestures(
        cues: List<DialogueCue>,
        emotion: Emotion,
        motion: MotionStyle,
        seed: Int,
    ): List<Gesture> {
        val random = Random(seed * 31 + 7)
        val hold = when (motion) {
            MotionStyle.SNAPPY -> 620_000L
            MotionStyle.SMOOTH -> 880_000L
            MotionStyle.BOUNCY -> 780_000L
        }
        val gestures = mutableListOf<Gesture>()
        var side = if (random.nextBoolean()) -1 else 1
        cues.forEach { cue ->
            if (cue.durationMicros < 500_000L) return@forEach
            val length = minOf(hold, cue.durationMicros * 2 / 3)
            val start = cue.startMicros + 140_000L
            val end = minOf(cue.endMicros - 120_000L, start + length)
            if (end - start < 260_000L) return@forEach
            val variant = when (emotion) {
                Emotion.ANGRY -> if (side > 0) "point" else "fist"
                Emotion.THOUGHTFUL -> "point"
                Emotion.SURPRISED -> "palm"
                else -> "palm"
            }
            gestures += Gesture(
                startMicros = start,
                endMicros = end,
                handBone = if (side > 0) "right_hand" else "left_hand",
                handVariant = variant,
                side = side,
            )
            side = -side
        }
        return gestures
    }

    private fun planPoses(
        request: PerformanceRequest,
        cues: List<DialogueCue>,
        gestures: List<Gesture>,
        rest: Map<String, Float>,
    ): List<ActorPoseKey> {
        val times = sortedSetOf<Long>()
        var time = 0L
        while (time < request.durationMicros) {
            times += time
            time += POSE_STEP_MICROS
        }
        times += request.durationMicros
        cues.forEach {
            times += it.startMicros
            times += it.endMicros
        }
        gestures.forEach {
            times += it.startMicros - 150_000L
            times += it.startMicros
            times += it.endMicros
            times += it.endMicros + 150_000L
        }
        val clamped = times.filter { it in 0..request.durationMicros }
        val step = if (clamped.size > 700) (clamped.size / 700) + 1 else 1
        val keys = clamped.filterIndexed { index, _ -> index % step == 0 || index == clamped.lastIndex }
        val sway = when (request.motion) {
            MotionStyle.SNAPPY -> 1.15f
            MotionStyle.SMOOTH -> 1f
            MotionStyle.BOUNCY -> 1.45f
        }
        val tilt = when (request.emotion) {
            Emotion.HAPPY -> 2.4f
            Emotion.EXCITED -> 3.1f
            Emotion.SAD -> -2.6f
            Emotion.ANGRY -> -1.2f
            Emotion.SURPRISED -> 1.6f
            Emotion.THOUGHTFUL -> -1.8f
            Emotion.NEUTRAL, Emotion.CALM -> 0f
        }
        return keys.map { at ->
            val seconds = at / 1_000_000.0
            val talking = cues.any { at in it.startMicros..it.endMicros }
            val energy = if (talking) 1f else 0.28f
            val rotations = linkedMapOf<String, Float>()
            fun pose(bone: String, degrees: Float) {
                val base = rest[bone] ?: 0f
                if (abs(degrees - base) >= 0.01f) rotations[bone] = degrees
            }

            val torso = -90f + sway * (
                0.9f * sin(seconds * 2.0 * Math.PI / 3.6).toFloat() +
                    0.3f * sin(seconds * 2.0 * Math.PI / 1.9 + 1.1).toFloat()
                )
            pose("torso", torso)
            val head = tilt + sway * energy * (
                1.9f * sin(seconds * 2.0 * Math.PI / 2.9 + 0.6).toFloat() +
                    1.2f * sin(seconds * 2.0 * Math.PI / 0.83).toFloat()
                )
            pose("head", head)
            pose("left_upper_arm", -158.2f + sway * 1.5f * sin(seconds * 2.0 * Math.PI / 4.1 + 1.2).toFloat())
            pose("right_upper_arm", 158.2f - sway * 1.5f * sin(seconds * 2.0 * Math.PI / 4.1).toFloat())
            pose("left_forearm", -15.6f + sway * 0.9f * sin(seconds * 2.0 * Math.PI / 3.1 + 0.4).toFloat())
            pose("right_forearm", 15.6f - sway * 0.9f * sin(seconds * 2.0 * Math.PI / 3.1 + 0.4).toFloat())
            gestures.forEach { gesture ->
                val envelope = envelope(at, gesture)
                if (envelope <= 0f) return@forEach
                val sign = if (gesture.side > 0) -1f else 1f
                val bone = if (gesture.side > 0) "right_upper_arm" else "left_upper_arm"
                val restAngle = if (gesture.side > 0) 158.2f else -158.2f
                pose(bone, restAngle + sign * 46f * sway * envelope)
                val forearm = if (gesture.side > 0) "right_forearm" else "left_forearm"
                val forearmRest = if (gesture.side > 0) 15.6f else -15.6f
                pose(forearm, forearmRest + sign * 16f * envelope)
            }
            ActorPoseKey(timeMicros = at, rotations = rotations)
        }
    }

    private fun planArtwork(
        request: PerformanceRequest,
        cues: List<DialogueCue>,
        gestures: List<Gesture>,
    ): List<ActorArtworkKey> {
        val timeline = TreeMap<Long, MutableMap<String, String>>()
        fun put(at: Long, bone: String, variant: String) {
            if (at !in 0..request.durationMicros) return
            timeline.getOrPut(at) { linkedMapOf() }[bone] = variant
        }

        val baseEyes = eyesFor(request.emotion)
        put(0, "eyes", baseEyes)
        put(0, "mouth", restMouthFor(request.emotion))
        put(0, "left_hand", "default")
        put(0, "right_hand", "default")
        cues.forEach { cue ->
            put(cue.startMicros, "eyes", eyesFor(cue.emotion))
            put(cue.startMicros, "mouth", restMouthFor(cue.emotion))
            LipSync.plan(cue.text, cue.startMicros, cue.durationMicros).forEach { timed ->
                put(
                    timed.timeMicros,
                    "mouth",
                    if (timed.viseme.spoken) timed.viseme.mouthVariant else restMouthFor(cue.emotion),
                )
            }
            put(cue.endMicros, "eyes", eyesFor(request.emotion))
        }
        gestures.forEach { gesture ->
            put(gesture.startMicros, gesture.handBone, gesture.handVariant)
            put(gesture.endMicros, gesture.handBone, "default")
        }

        val random = Random(request.seed * 977 + 13)
        var blink = 900_000L + random.nextLong(1_400_000L)
        while (blink < request.durationMicros - BLINK_MICROS) {
            put(blink, "eyes", "closed")
            put(blink + BLINK_MICROS, "eyes", eyesFor(request.emotion))
            blink += 2_200_000L + random.nextLong(1_500_000L)
        }
        return timeline.map { (time, selections) -> ActorArtworkKey(time, selections) }
    }

    private fun envelope(at: Long, gesture: Gesture): Float {
        if (at <= gesture.startMicros - 150_000L || at >= gesture.endMicros + 150_000L) return 0f
        val ramp = 150_000f
        return when {
            at < gesture.startMicros -> (at - (gesture.startMicros - 150_000L)) / ramp
            at > gesture.endMicros -> (gesture.endMicros + 150_000L - at) / ramp
            else -> 1f
        }.coerceIn(0f, 1f)
    }
}
