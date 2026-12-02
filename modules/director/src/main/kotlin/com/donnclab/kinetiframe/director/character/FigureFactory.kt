// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.character

import com.donnclab.kinetiframe.core.actor.document.ActorManifest
import com.donnclab.kinetiframe.core.actor.document.ActorRevision
import com.donnclab.kinetiframe.core.actor.figure.DrawnFigure
import com.donnclab.kinetiframe.core.actor.figure.FigurePart
import com.donnclab.kinetiframe.core.actor.figure.FigureTube
import com.donnclab.kinetiframe.core.actor.figure.FigureValidation
import com.donnclab.kinetiframe.core.actor.rigging.SceneGraph
import com.donnclab.kinetiframe.core.document.StageDimensions
import com.donnclab.kinetiframe.director.style.CharacterPalette
import com.donnclab.kinetiframe.director.style.StyleProfile

/**
 * Turns a [CharacterDesign] into the curve set the renderer draws. Bone creation stays in
 * [RigBuilder]; this only names colours and shapes. Every generated figure is validated against
 * its own graph before it is returned, so a bad path fails here rather than during export.
 */
object FigureFactory {
    fun build(
        design: CharacterDesign,
        style: StyleProfile,
        stage: StageDimensions,
        createdAtEpochMs: Long = 0L,
    ): GeneratedCharacter {
        val rig = RigBuilder.build(design, stage)
        val figure = figure(design, style, rig.metrics)
        val graph = rig.graph.copy(figure = figure)
        FigureValidation.validate(figure, graph)
        return CharacterFactory.create(design, graph, createdAtEpochMs)
    }

    internal fun figure(design: CharacterDesign, style: StyleProfile, metrics: RigMetrics): DrawnFigure {
        val palette = palette(design.palette)
        val head = metrics.headLength
        val lineWidth = style.lineWidth * (metrics.unit / design.proportions.height)
        val tubes = listOf(
            FigureTube(
                id = "left_leg",
                boneIds = listOf("left_thigh", "left_shin"),
                width = metrics.legWidth,
                fill = "bottom",
                drawOrder = 0,
            ),
            FigureTube(
                id = "right_leg",
                boneIds = listOf("right_thigh", "right_shin"),
                width = metrics.legWidth,
                fill = "bottom",
                drawOrder = 0,
            ),
            FigureTube(
                id = "left_arm",
                boneIds = listOf("left_upper_arm", "left_forearm"),
                width = metrics.armWidth,
                fill = "top",
                drawOrder = 3,
                cuff = true,
                rootPartId = "torso",
            ),
            FigureTube(
                id = "right_arm",
                boneIds = listOf("right_upper_arm", "right_forearm"),
                width = metrics.armWidth,
                fill = "top",
                drawOrder = 3,
                cuff = true,
                rootPartId = "torso",
            ),
        )
        val parts = buildList {
            add(
                FigurePart(
                    id = "left_shoe",
                    boneId = "left_foot",
                    variants = mapOf("default" to BodyShapes.shoe()),
                    drawOrder = 1,
                ),
            )
            add(
                FigurePart(
                    id = "right_shoe",
                    boneId = "right_foot",
                    variants = mapOf("default" to BodyShapes.shoe()),
                    drawOrder = 1,
                ),
            )
            add(
                FigurePart(
                    id = "torso",
                    boneId = "torso",
                    variants = mapOf(
                        "default" to BodyShapes.torso(
                            design = design,
                            length = metrics.torsoLength,
                            halfWidth = metrics.torsoHalfWidth,
                            neckLength = metrics.neckLength,
                        ),
                    ),
                    drawOrder = 2,
                ),
            )
            add(
                FigurePart(
                    id = "left_hand",
                    boneId = "left_hand",
                    variants = BodyShapes.hand(),
                    drawOrder = 4,
                ),
            )
            add(
                FigurePart(
                    id = "right_hand",
                    boneId = "right_hand",
                    variants = BodyShapes.hand(),
                    drawOrder = 4,
                    mirror = true,
                ),
            )
            add(
                FigurePart(
                    id = "head",
                    boneId = "head",
                    variants = mapOf("default" to FaceShapes.head(design, head)),
                    drawOrder = 5,
                ),
            )
            add(
                FigurePart(
                    id = "eyes",
                    boneId = "eyes",
                    variants = FaceShapes.eyes(head),
                    drawOrder = 6,
                ),
            )
            add(
                FigurePart(
                    id = "mouth",
                    boneId = "mouth",
                    variants = FaceShapes.mouth(head),
                    drawOrder = 7,
                ),
            )
            if (design.accessory == Accessory.GLASSES) {
                add(
                    FigurePart(
                        id = "glasses",
                        boneId = "head",
                        variants = mapOf("default" to FaceShapes.glasses(head)),
                        drawOrder = 8,
                    ),
                )
            }
            if (design.accessory == Accessory.CAP) {
                add(
                    FigurePart(
                        id = "cap",
                        boneId = "head",
                        variants = mapOf("default" to FaceShapes.capAccessory(head)),
                        drawOrder = 8,
                    ),
                )
            }
        }
        return DrawnFigure(
            palette = palette,
            ink = "ink",
            lineWidth = lineWidth,
            tubes = tubes,
            parts = parts,
            selections = mapOf(
                "eyes" to "open",
                "mouth" to "default",
                "left_hand" to "default",
                "right_hand" to "default",
            ),
        )
    }

    private fun palette(palette: CharacterPalette): Map<String, String> = linkedMapOf(
        "ink" to palette.ink,
        "skin" to palette.skin,
        "skinShadow" to palette.skinShadow,
        "hair" to palette.hair,
        "hairShadow" to palette.hairShadow,
        "top" to palette.top,
        "topShadow" to palette.topShadow,
        "bottom" to palette.bottom,
        "bottomShadow" to palette.bottomShadow,
        "shoe" to palette.shoe,
        "accent" to palette.accent,
        "mouth" to palette.mouth,
        "tongue" to palette.tongue,
        "white" to palette.white,
    )
}

/** Builds the saved actor identity around an already assembled scene graph. */
object CharacterFactory {
    fun create(design: CharacterDesign, graph: SceneGraph, createdAtEpochMs: Long = 0L): GeneratedCharacter {
        val actorId = "story-${slug(design.id)}"
        val revisionId = "$actorId-front-v1"
        return GeneratedCharacter(
            manifest = ActorManifest(
                actorId = actorId,
                displayName = design.displayName,
                templateId = ActorManifest.HUMAN_TEMPLATE_ID,
                currentRevisionId = revisionId,
                createdAtEpochMs = createdAtEpochMs,
                updatedAtEpochMs = createdAtEpochMs,
            ).validate(),
            revision = ActorRevision(
                revisionId = revisionId,
                actorId = actorId,
                sceneGraph = graph,
                createdAtEpochMs = createdAtEpochMs,
            ).validate(),
        )
    }

    internal fun slug(value: String): String {
        val cleaned = value.lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .ifBlank { "character" }
        return cleaned.take(48)
    }
}
