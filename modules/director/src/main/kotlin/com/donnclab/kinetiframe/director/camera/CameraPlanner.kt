// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.camera

import com.donnclab.kinetiframe.core.document.camera.CameraAction
import com.donnclab.kinetiframe.core.document.camera.CameraEasing
import com.donnclab.kinetiframe.core.document.camera.CameraPose
import com.donnclab.kinetiframe.core.document.camera.CameraShot
import com.donnclab.kinetiframe.core.document.camera.CameraShots
import kotlin.math.roundToInt

/**
 * Plans camera moves that never overlap, because KinetiFrame treats a shot as an exclusive frame
 * range. Each screenplay shot gets exactly one move; a later cut can split it without disturbing
 * the ranges around it.
 */
object CameraPlanner {
    fun plan(
        shotSeconds: List<Float>,
        fps: Int,
        hints: List<String> = emptyList(),
        seed: Int = 1,
    ): List<CameraShot> {
        require(shotSeconds.isNotEmpty()) { "A camera plan needs at least one shot" }
        require(fps in 1..30) { "Invalid project FPS" }
        var cursor = 0f
        val ranges = shotSeconds.map { seconds ->
            require(seconds > 0f) { "Every shot needs a positive duration" }
            val start = (cursor * fps).roundToInt()
            cursor += seconds
            val end = (cursor * fps).roundToInt().coerceAtLeast(start + 1)
            start to end
        }
        val shots = ranges.mapIndexed { index, (start, end) ->
            val action = actionFor(hints.getOrNull(index))
            val poses = posesFor(action, seed + index)
            CameraShot(
                id = "camera-${index + 1}",
                action = action,
                startFrame = start,
                endFrame = end,
                start = poses.first,
                end = poses.second,
                strength = if (action == CameraAction.HANDHELD) 0.28f else 0.42f,
                seed = seed + index,
                easing = if (action == CameraAction.HANDHELD) CameraEasing.LINEAR else CameraEasing.SMOOTH,
            )
        }
        CameraShots.validate(shots)
        return shots
    }

    fun actionFor(hint: String?): CameraAction {
        val text = hint.orEmpty().uppercase()
        return when {
            "PULL" in text || "ZOOM OUT" in text -> CameraAction.PULL_OUT
            "WHIP" in text -> CameraAction.WHIP_PAN
            "PAN" in text -> CameraAction.PAN
            "TILT" in text -> CameraAction.TILT
            "HANDHELD" in text || "SHAKE" in text -> CameraAction.HANDHELD
            "FOLLOW" in text -> CameraAction.FOLLOW
            else -> CameraAction.PUSH_IN
        }
    }

    private fun posesFor(action: CameraAction, seed: Int): Pair<CameraPose, CameraPose> {
        val drift = (seed % 5 - 2) * 0.006f
        return when (action) {
            CameraAction.PUSH_IN -> CameraPose(0.5f, 0.52f, 1f) to CameraPose(0.5f + drift, 0.52f, 1.09f)
            CameraAction.PULL_OUT -> CameraPose(0.5f + drift, 0.52f, 1.1f) to CameraPose(0.5f, 0.52f, 1f)
            CameraAction.PAN -> CameraPose(0.46f, 0.52f, 1.06f) to CameraPose(0.55f, 0.52f, 1.06f)
            CameraAction.TILT -> CameraPose(0.5f, 0.46f, 1.05f) to CameraPose(0.5f, 0.55f, 1.05f)
            CameraAction.HANDHELD -> CameraPose(0.5f, 0.52f, 1.04f) to CameraPose(0.5f + drift, 0.52f, 1.05f)
            CameraAction.WHIP_PAN -> CameraPose(0.42f, 0.52f, 1.08f) to CameraPose(0.6f, 0.52f, 1.08f)
            CameraAction.FOLLOW -> CameraPose(0.5f, 0.52f, 1.05f) to CameraPose(0.5f + drift, 0.52f, 1.08f)
            CameraAction.SHAKE -> CameraPose(0.5f, 0.52f, 1.02f) to CameraPose(0.5f, 0.52f, 1.02f)
            CameraAction.FADE_IN, CameraAction.FADE_OUT -> CameraPose(0.5f, 0.52f, 1f) to CameraPose(0.5f, 0.52f, 1.02f)
        }
    }
}
