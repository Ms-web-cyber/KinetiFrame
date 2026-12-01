// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.character

import com.donnclab.kinetiframe.core.actor.rigging.BoneDisplay
import com.donnclab.kinetiframe.core.actor.rigging.BoneHierarchy
import com.donnclab.kinetiframe.core.actor.rigging.BoneNode
import com.donnclab.kinetiframe.core.actor.rigging.BoneRest
import com.donnclab.kinetiframe.core.actor.rigging.SceneGraph
import com.donnclab.kinetiframe.core.actor.rigging.Transform
import com.donnclab.kinetiframe.core.document.StageDimensions

/**
 * Sizes shared by the rig and the figure, in stage pixels. Everything is derived from a 720-high
 * reference stage and the character's proportion multipliers, so the same design scales cleanly
 * from a preview card to a 1080p project.
 */
internal data class RigMetrics(
    val unit: Float,
    val torsoLength: Float,
    val headLength: Float,
    val shoulderHalf: Float,
    val hipHalf: Float,
    val upperArm: Float,
    val forearm: Float,
    val hand: Float,
    val thigh: Float,
    val shin: Float,
    val foot: Float,
    val armWidth: Float,
    val legWidth: Float,
    val neckLength: Float,
    val torsoHalfWidth: Float,
) {
    /** Rest rotations the acting layer offsets from. Kept beside the bone table, never guessed. */
    val restRotations: Map<String, Float> = mapOf(
        "torso" to -90f,
        "head" to 0f,
        "eyes" to 0f,
        "mouth" to 0f,
        "left_upper_arm" to -158.2f,
        "left_forearm" to -15.6f,
        "left_hand" to -2.4f,
        "right_upper_arm" to 158.2f,
        "right_forearm" to 15.6f,
        "right_hand" to 2.4f,
        "left_thigh" to -177.5f,
        "left_shin" to -1.1f,
        "left_foot" to 62f,
        "right_thigh" to 177.5f,
        "right_shin" to 1.1f,
        "right_foot" to -62f,
    )
}

internal data class RigBuild(val graph: SceneGraph, val metrics: RigMetrics)

/**
 * A front-facing humanoid using the semantic bone IDs of the built-in `human-v1` template plus
 * `eyes` and `mouth` artwork bones. The A-pose matches the sample rig's shoulder angles, so every
 * preset and saved performance written for the stock Tavi character can drive a generated one.
 */
internal object RigBuilder {
    private const val REFERENCE_HEIGHT = 720f

    fun build(design: CharacterDesign, stage: StageDimensions): RigBuild {
        val p = design.proportions
        val unit = stage.height / REFERENCE_HEIGHT * p.height
        val torso = 140f * unit * p.torso
        val head = 158f * unit * p.head
        val upperArm = 75.4f * unit * p.arm
        val forearm = 74.4f * unit * p.arm
        val hand = 30.1f * unit * p.arm
        val thigh = 92.1f * unit * p.leg
        val shin = 82f * unit * p.leg
        val foot = 26.8f * unit * p.leg
        val metrics = RigMetrics(
            unit = unit,
            torsoLength = torso,
            headLength = head,
            shoulderHalf = 54f * unit * p.shoulder,
            hipHalf = 30f * unit * p.hip,
            upperArm = upperArm,
            forearm = forearm,
            hand = hand,
            thigh = thigh,
            shin = shin,
            foot = foot,
            armWidth = 40f * unit * p.limbWidth,
            legWidth = 50f * unit * p.limbWidth,
            neckLength = head * 0.3f,
            torsoHalfWidth = 76f * unit * p.shoulder,
        )
        // The foot's bone points sideways, so only its projected drop lowers the hips.
        val legSpan = thigh + shin + foot * 0.45f
        val originX = stage.width / 2f
        val originY = stage.height * 0.925f - legSpan
        val shoulderUp = torso * (110f / 140f)
        val shoulderSide = metrics.shoulderHalf
        val hipSide = metrics.hipHalf
        val rot = metrics.restRotations

        val bones = linkedMapOf<String, BoneNode>()
        fun rest(
            length: Float,
            x: Float,
            y: Float,
            rotation: Float,
            ikRoot: String? = null,
        ): BoneRest = BoneRest(length, Transform(x = x, y = y, rotationDegrees = rotation), ikRoot)

        fun bone(
            id: String,
            name: String,
            parent: String?,
            rest: BoneRest,
            order: Int,
        ) {
            bones[id] = BoneNode(
                hierarchy = BoneHierarchy(id, name, parent),
                rest = rest,
                display = BoneDisplay(drawOrder = order),
            )
        }

        bone("torso", "Torso", null, rest(torso, originX, originY, rot.getValue("torso")), 0)
        bone("head", "Head", "torso", rest(head, torso, 0f, rot.getValue("head")), 1)
        bone("eyes", "Eyes", "head", rest(1f, head * 0.54f, 0f, rot.getValue("eyes")), 2)
        bone("mouth", "Mouth", "head", rest(1f, head * 0.38f, 0f, rot.getValue("mouth")), 3)

        for ((side, sign) in listOf("left" to -1f, "right" to 1f)) {
            val label = if (side == "left") "Left" else "Right"
            val armOrder = if (side == "left") 4 else 10
            val legOrder = if (side == "left") 7 else 13
            val upper = "${side}_upper_arm"
            val lower = "${side}_forearm"
            val palm = "${side}_hand"
            val thighId = "${side}_thigh"
            val shinId = "${side}_shin"
            val footId = "${side}_foot"
            bone(upper, "$label Upper Arm", "torso", rest(upperArm, shoulderUp, sign * shoulderSide, rot.getValue(upper)), armOrder)
            bone(lower, "$label Forearm", upper, rest(forearm, upperArm, 0f, rot.getValue(lower), upper), armOrder + 1)
            bone(palm, "$label Hand", lower, rest(hand, forearm, 0f, rot.getValue(palm)), armOrder + 2)
            bone(thighId, "$label Thigh", "torso", rest(thigh, 0f, sign * hipSide, rot.getValue(thighId)), legOrder)
            bone(shinId, "$label Shin", thighId, rest(shin, thigh, 0f, rot.getValue(shinId), thighId), legOrder + 1)
            bone(footId, "$label Foot", shinId, rest(foot, shin, 0f, rot.getValue(footId)), legOrder + 2)
        }

        return RigBuild(
            graph = SceneGraph(rootBoneIds = listOf("torso"), bones = bones),
            metrics = metrics,
        )
    }
}
