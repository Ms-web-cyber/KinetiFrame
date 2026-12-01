// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.backdrop

import com.donnclab.kinetiframe.director.style.BackdropPalette
import com.donnclab.kinetiframe.director.style.StyleProfile
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.random.Random

/** A point in the stage's own 0..1 frame, independent of the project resolution. */
@Serializable
data class UnitPoint(val x: Float, val y: Float) {
    init {
        require(x.isFinite() && y.isFinite() && x in 0f..1f && y in 0f..1f) {
            "Backdrop points must stay inside the stage"
        }
    }
}

/**
 * One flat background element. The director never touches a Canvas: `:studio` walks this list and
 * paints rectangles, ovals and closed paths. That keeps the backdrop previewable in tests and lets
 * a future AI-art pack replace it without changing the project document.
 */
@Serializable
sealed interface BackdropShape

@Serializable
@SerialName("rect")
data class BackdropRect(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val fill: String,
    val alpha: Float = 1f,
) : BackdropShape

@Serializable
@SerialName("ellipse")
data class BackdropEllipse(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val fill: String,
    val alpha: Float = 1f,
) : BackdropShape

@Serializable
@SerialName("polygon")
data class BackdropPolygon(val points: List<UnitPoint>, val fill: String, val alpha: Float = 1f) : BackdropShape

@Serializable
@SerialName("stroke")
data class BackdropStroke(val points: List<UnitPoint>, val color: String, val width: Float) : BackdropShape

@Serializable
data class Backdrop(val skyTop: String, val skyBottom: String, val shapes: List<BackdropShape>, val seed: Int) {
    init {
        require(COLOUR.matches(skyTop) && COLOUR.matches(skyBottom)) { "Backdrop sky must be #RRGGBB" }
        require(shapes.size <= 256) { "A backdrop supports at most 256 shapes" }
        shapes.forEach { shape ->
            when (shape) {
                is BackdropRect -> {
                    require(COLOUR.matches(shape.fill)) { "Backdrop colour must be #RRGGBB" }
                    require(shape.width > 0f && shape.height > 0f) { "Backdrop rectangle needs a size" }
                }

                is BackdropEllipse -> {
                    require(COLOUR.matches(shape.fill)) { "Backdrop colour must be #RRGGBB" }
                    require(shape.width > 0f && shape.height > 0f) { "Backdrop ellipse needs a size" }
                }

                is BackdropPolygon -> {
                    require(COLOUR.matches(shape.fill)) { "Backdrop colour must be #RRGGBB" }
                    require(shape.points.size in 3..64) { "Backdrop polygon needs 3–64 points" }
                }

                is BackdropStroke -> {
                    require(COLOUR.matches(shape.color)) { "Backdrop colour must be #RRGGBB" }
                    require(shape.points.size in 2..64) { "Backdrop stroke needs 2–64 points" }
                    require(shape.width > 0f && shape.width <= 0.05f) { "Backdrop stroke is too wide" }
                }
            }
        }
    }

    private companion object {
        val COLOUR = Regex("#[0-9A-Fa-f]{6}")
    }
}

/**
 * Builds a flat, hand-drawn-looking stage: gradient sky, sun, puffs of cloud, two hill layers, a
 * path and a few trees. The centre stays clear because that is where the cast stands.
 *
 * The same style and seed always produce the same backdrop; changing [StyleProfile] is enough to
 * regenerate the whole look without touching the project.
 */
object BackdropComposer {
    fun compose(style: StyleProfile, seed: Int = 1): Backdrop {
        val palette = style.backdrop
        val random = Random(seed)
        val complexity = style.backgroundComplexity
        val shapes = mutableListOf<BackdropShape>()
        val sunX = 0.78f + random.nextFloat() * 0.06f
        shapes += BackdropEllipse(sunX, 0.15f, 0.13f, 0.23f, palette.sun)
        shapes += BackdropEllipse(sunX - 0.02f, 0.14f, 0.09f, 0.16f, palette.cloud, 0.35f)

        val cloudCount = 2 + (complexity * 3f).toInt()
        repeat(cloudCount) { index ->
            val x = 0.12f + index * 0.19f + random.nextFloat() * 0.05f
            val y = 0.1f + random.nextFloat() * 0.18f
            val scale = 0.7f + random.nextFloat() * 0.5f
            shapes += BackdropEllipse(x, y, 0.1f * scale, 0.17f * scale, palette.cloud)
            shapes += BackdropEllipse(x - 0.05f * scale, y + 0.02f, 0.07f * scale, 0.12f * scale, palette.cloud)
            shapes += BackdropEllipse(x + 0.055f * scale, y + 0.025f, 0.075f * scale, 0.13f * scale, palette.cloud)
        }

        shapes += hill(
            points = listOf(0f, 0.70f, 0.08f, 0.63f, 0.19f, 0.69f, 0.32f, 0.58f, 0.46f, 0.68f),
            base = 0.76f,
            fill = palette.distant,
        )
        shapes += hill(
            points = listOf(0.24f, 0.70f, 0.4f, 0.62f, 0.53f, 0.71f, 0.66f, 0.6f, 0.8f, 0.69f, 0.9f, 0.64f, 1f, 0.70f),
            base = 0.77f,
            fill = palette.distant,
        )
        shapes += hill(
            points = listOf(
                0f, 0.76f, 0.12f, 0.7f, 0.28f, 0.76f, 0.42f, 0.72f,
                0.55f, 0.78f, 0.72f, 0.73f, 0.88f, 0.78f, 1f, 0.74f,
            ),
            base = 0.79f,
            fill = palette.distantShadow,
        )

        shapes += BackdropRect(0f, 0.74f, 1f, 0.26f, palette.ground)
        shapes += BackdropRect(0f, 0.88f, 1f, 0.12f, palette.groundShadow, 0.55f)
        shapes += BackdropPolygon(
            points = listOf(
                UnitPoint(0.44f, 0.74f),
                UnitPoint(0.55f, 0.74f),
                UnitPoint(0.72f, 1f),
                UnitPoint(0.26f, 1f),
            ),
            fill = palette.path,
        )
        shapes += BackdropPolygon(
            points = listOf(
                UnitPoint(0.47f, 0.76f),
                UnitPoint(0.51f, 0.76f),
                UnitPoint(0.58f, 1f),
                UnitPoint(0.38f, 1f),
            ),
            fill = palette.pathShadow,
            alpha = 0.55f,
        )

        val treeCount = 1 + (complexity * 3f).toInt()
        val treeSpots = listOf(0.13f, 0.86f, 0.23f, 0.76f, 0.06f)
        repeat(treeCount.coerceAtMost(treeSpots.size)) { index ->
            shapes += tree(treeSpots[index], 0.56f + random.nextFloat() * 0.1f, palette)
        }

        val bushCount = 2 + (complexity * 3f).toInt()
        repeat(bushCount) { index ->
            val x = if (index % 2 == 0) {
                0.3f + random.nextFloat() * 0.06f
            } else {
                0.64f + random.nextFloat() * 0.06f
            }
            val y = 0.77f + random.nextFloat() * 0.05f
            shapes += BackdropEllipse(x, y, 0.055f, 0.09f, palette.groundShadow)
            shapes += BackdropEllipse(x - 0.03f, y + 0.015f, 0.04f, 0.065f, palette.treeShadow)
            shapes += BackdropEllipse(x + 0.032f, y + 0.012f, 0.042f, 0.07f, palette.treeShadow)
        }

        val tuftCount = 4 + (complexity * 6f).toInt()
        repeat(tuftCount) { index ->
            val x = if (index % 2 == 0) 0.02f + random.nextFloat() * 0.2f else 0.78f + random.nextFloat() * 0.2f
            val y = 0.82f + random.nextFloat() * 0.1f
            shapes += BackdropStroke(
                points = listOf(UnitPoint(x, y), UnitPoint(x + 0.006f, y - 0.025f)),
                color = palette.groundShadow,
                width = 0.003f,
            )
        }

        return Backdrop(
            skyTop = palette.skyTop,
            skyBottom = palette.skyBottom,
            shapes = shapes,
            seed = seed,
        )
    }

    private fun hill(points: List<Float>, base: Float, fill: String): BackdropPolygon {
        val list = points.chunked(2).map { (x, y) -> UnitPoint(x, y) }.toMutableList()
        list += UnitPoint(1f, base)
        list += UnitPoint(0f, base)
        return BackdropPolygon(points = list, fill = fill)
    }

    private fun tree(x: Float, top: Float, palette: BackdropPalette): List<BackdropShape> = listOf(
        BackdropRect(x - 0.008f, top + 0.1f, 0.016f, 0.15f, palette.treeShadow),
        BackdropEllipse(x, top + 0.02f, 0.085f, 0.15f, palette.tree),
        BackdropEllipse(x - 0.045f, top + 0.06f, 0.06f, 0.1f, palette.tree),
        BackdropEllipse(x + 0.048f, top + 0.055f, 0.06f, 0.105f, palette.tree),
        BackdropEllipse(x + 0.02f, top - 0.02f, 0.05f, 0.085f, palette.tree),
    )
}
