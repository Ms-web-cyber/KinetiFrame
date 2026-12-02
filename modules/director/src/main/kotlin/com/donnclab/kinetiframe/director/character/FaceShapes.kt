// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.character

import com.donnclab.kinetiframe.core.actor.figure.FigureShape
import com.donnclab.kinetiframe.director.style.CharacterPalette

/**
 * Face, hair, eyes and mouth in head-bone space: the bone starts at the neck and +x points up the
 * face, +y points to the character's left on screen. All sizes derive from `headLength`, so one
 * set of drawings fits every proportion preset.
 *
 * The head drawing is a flat ink shape with a separate hair cap: no gradients, matching the
 * hand-drawn look. Variant names on the eye and mouth parts are exactly what the acting layer
 * selects through `ActorArtworkKey`.
 */
internal object FaceShapes {
    fun head(design: CharacterDesign, headLength: Float): List<FigureShape> {
        val radius = headLength * 0.36f
        val centre = headLength * 0.58f
        val shapes = mutableListOf<FigureShape>()
        shapes += backHair(design, centre, radius)
        shapes += ear(centre, radius, -1f)
        shapes += ear(centre, radius, 1f)
        shapes += FigureShape(circlePath(centre, 0f, radius), "skin")
        shapes += FigureShape(
            "M ${n(centre - radius * 0.42f)} ${n(-radius * 0.02f)} " +
                "C ${n(centre - radius * 0.34f)} ${n(radius * 0.06f)} " +
                "${n(centre - radius * 0.27f)} ${n(radius * 0.1f)} " +
                "${n(centre - radius * 0.24f)} ${n(radius * 0.18f)}",
            null,
            0.8f,
        )
        if (design.hair != HairStyle.BALD) shapes += cap(centre, radius)
        if (design.hair == HairStyle.CURLY) {
            for (index in 0..4) {
                val angle = -0.85f + index * 0.425f
                shapes += FigureShape(
                    circlePath(centre + radius * 0.84f, angle * radius, radius * 0.26f),
                    "hair",
                )
            }
        }
        if (design.accessory == Accessory.EARRINGS) {
            shapes += FigureShape(circlePath(centre - radius * 0.08f, -radius * 1.08f, radius * 0.11f), "accent")
            shapes += FigureShape(circlePath(centre - radius * 0.08f, radius * 1.08f, radius * 0.11f), "accent")
        }
        return shapes
    }

    fun eyes(headLength: Float): Map<String, List<FigureShape>> {
        val spacing = headLength * 0.155f
        val rx = headLength * 0.045f
        val ry = headLength * 0.075f
        val pupil = headLength * 0.027f

        fun open(side: Float) = listOf(
            FigureShape(ellipsePath(0f, side * spacing, rx, ry), "white", 0.6f),
            FigureShape(circlePath(0f, side * spacing, pupil), "ink"),
            FigureShape(circlePath(pupil * 0.35f, side * spacing - pupil * 0.35f, pupil * 0.3f), "white"),
            brow(spacing, side, ry, angle = 0f),
        )

        fun closed(side: Float) = listOf(
            FigureShape(
                "M 0 ${n(side * spacing - ry)} C -4 ${n(side * spacing - ry * 0.3f)} " +
                    "-4 ${n(side * spacing + ry * 0.3f)} 0 ${n(side * spacing + ry)}",
                null,
                1.1f,
            ),
            brow(spacing, side, ry, angle = 0f),
        )

        fun happy(side: Float) = listOf(
            FigureShape(
                "M 0 ${n(side * spacing - ry)} C 6 ${n(side * spacing - ry * 0.3f)} " +
                    "6 ${n(side * spacing + ry * 0.3f)} 0 ${n(side * spacing + ry)}",
                null,
                1.2f,
            ),
            brow(spacing, side, ry, angle = 0.6f),
        )

        fun half(side: Float) = listOf(
            FigureShape(ellipsePath(0f, side * spacing, rx, ry), "white", 0.6f),
            FigureShape(circlePath(-1f, side * spacing, pupil), "ink"),
            FigureShape(roundedRectPath(0f, side * spacing - ry, rx, ry * 2f, rx * 0.4f), "skin", 0.7f),
            brow(spacing, side, ry, angle = 0f),
        )

        fun angry(side: Float) = listOf(
            FigureShape(ellipsePath(0f, side * spacing, rx, ry), "white", 0.6f),
            FigureShape(circlePath(0f, side * spacing, pupil), "ink"),
            brow(spacing, side, ry, angle = -0.8f),
        )

        fun sad(side: Float) = listOf(
            FigureShape(ellipsePath(0f, side * spacing, rx, ry), "white", 0.6f),
            FigureShape(circlePath(0f, side * spacing, pupil), "ink"),
            brow(spacing, side, ry, angle = 0.9f),
        )

        fun wide(side: Float) = listOf(
            FigureShape(ellipsePath(0f, side * spacing, rx * 1.15f, ry * 1.1f), "white", 0.7f),
            FigureShape(circlePath(1f, side * spacing, pupil * 1.15f), "ink"),
            FigureShape(circlePath(pupil * 0.6f, side * spacing - pupil * 0.45f, pupil * 0.35f), "white"),
            brow(spacing, side, ry * 1.2f, angle = 1f),
        )

        return mapOf(
            "open" to listOf(open(-1f), open(1f)).flatten(),
            "closed" to listOf(closed(-1f), closed(1f)).flatten(),
            "happy" to listOf(happy(-1f), happy(1f)).flatten(),
            "half" to listOf(half(-1f), half(1f)).flatten(),
            "angry" to listOf(angry(-1f), angry(1f)).flatten(),
            "sad" to listOf(sad(-1f), sad(1f)).flatten(),
            "wide" to listOf(wide(-1f), wide(1f)).flatten(),
        )
    }

    fun mouth(headLength: Float): Map<String, List<FigureShape>> {
        val w = headLength * 0.075f
        val h = headLength * 0.045f

        fun line(path: String) = listOf(FigureShape(path, null, 1.1f))

        fun open(rx: Float, ry: Float, tongue: Boolean = true): List<FigureShape> = buildList {
            add(FigureShape(ellipsePath(0f, 0f, rx, ry), "mouth", 0.8f))
            if (tongue) add(FigureShape(ellipsePath(-rx * 0.3f, 0f, rx * 0.48f, ry * 0.52f), "tongue", 0f))
            add(
                FigureShape(
                    roundedRectPath(rx * 0.55f, -ry * 0.45f, rx * 0.22f, ry * 0.9f, rx * 0.08f),
                    "white",
                    0f,
                ),
            )
        }

        return mapOf(
            "default" to line("M 1 ${n(-w)} C -6 ${n(-w * 0.35f)} -6 ${n(w * 0.35f)} 1 ${n(w)}"),
            "smile" to line("M 2 ${n(-w)} C -8 ${n(-w * 0.35f)} -8 ${n(w * 0.35f)} 2 ${n(w)}"),
            "frown" to line("M 2 ${n(-w)} C 9 ${n(-w * 0.35f)} 9 ${n(w * 0.35f)} 2 ${n(w)}"),
            "smirk" to line("M 0 ${n(-w)} C -7 ${n(-w * 0.2f)} -5 ${n(w * 0.5f)} 6 ${n(w * 0.8f)}"),
            "a" to open(h, w),
            "i" to open(h * 0.5f, w * 1.05f, tongue = false),
            "u" to open(h * 0.72f, w * 0.55f),
            "e" to open(h * 0.82f, w * 0.85f),
            "o" to open(h * 1.1f, w * 0.8f),
            "m" to listOf(
                FigureShape("M 0 ${n(-w)} L 0 ${n(w)}", null, 1.1f),
                FigureShape(
                    "M -1 ${n(-w * 0.55f)} C 2 ${n(-w * 0.2f)} 2 ${n(w * 0.2f)} -1 ${n(w * 0.55f)}",
                    null,
                    0.7f,
                ),
            ),
            "f" to listOf(
                FigureShape("M 0 ${n(-w)} L 0 ${n(w)}", null, 1.1f),
                FigureShape(
                    "M -3 ${n(-w * 0.75f)} C 2 ${n(-w * 0.3f)} 2 ${n(w * 0.3f)} -3 ${n(w * 0.75f)}",
                    null,
                    0.8f,
                ),
            ),
            "th" to listOf(
                FigureShape(ellipsePath(0f, 0f, h * 0.7f, w * 0.9f), "mouth", 0.8f),
                FigureShape(ellipsePath(-h * 0.2f, 0f, h * 0.3f, w * 0.55f), "tongue", 0f),
                FigureShape(
                    roundedRectPath(h * 0.35f, -w * 0.65f, h * 0.2f, w * 1.3f, h * 0.06f),
                    "white",
                    0f,
                ),
            ),
            "laugh" to listOf(
                FigureShape(ellipsePath(2f, 0f, h * 1.5f, w * 1.15f), "mouth", 0.8f),
                FigureShape(ellipsePath(-h * 0.75f, 0f, h * 0.55f, w * 0.7f), "tongue", 0f),
                FigureShape(
                    roundedRectPath(h * 0.7f, -w * 0.75f, h * 0.3f, w * 1.5f, h * 0.08f),
                    "white",
                    0f,
                ),
            ),
        )
    }

    fun glasses(headLength: Float): List<FigureShape> {
        val spacing = headLength * 0.155f
        val x = headLength * 0.54f
        val lensWidth = headLength * 0.11f
        val lensHeight = headLength * 0.17f
        val bridge = FigureShape(
            "M ${n(x - lensWidth * 0.1f)} ${n(-spacing + lensHeight * 0.45f)} " +
                "L ${n(x - lensWidth * 0.1f)} ${n(spacing - lensHeight * 0.45f)}",
            null,
            1f,
        )
        val temple = FigureShape(
            "M ${n(x + lensWidth * 0.1f)} ${n(-spacing - lensHeight * 0.4f)} " +
                "L ${n(x + lensWidth * 0.5f)} ${n(-spacing - lensHeight * 0.75f)} " +
                "M ${n(x + lensWidth * 0.1f)} ${n(spacing + lensHeight * 0.4f)} " +
                "L ${n(x + lensWidth * 0.5f)} ${n(spacing + lensHeight * 0.75f)}",
            null,
            0.9f,
        )
        return listOf(
            FigureShape(
                roundedRectPath(
                    x - lensWidth / 2f,
                    -spacing - lensHeight / 2f,
                    lensWidth,
                    lensHeight,
                    lensWidth * 0.45f,
                ),
                null,
                1f,
            ),
            FigureShape(
                roundedRectPath(
                    x - lensWidth / 2f,
                    spacing - lensHeight / 2f,
                    lensWidth,
                    lensHeight,
                    lensWidth * 0.45f,
                ),
                null,
                1f,
            ),
            bridge,
            temple,
        )
    }

    fun capAccessory(headLength: Float): List<FigureShape> {
        val radius = headLength * 0.36f
        val centre = headLength * 0.58f
        return listOf(
            FigureShape(ellipsePath(centre + radius * 0.25f, 0f, radius * 0.55f, radius * 0.9f), "accent", 0.8f),
            FigureShape(
                roundedRectPath(centre - radius * 0.32f, -radius * 0.95f, radius * 0.24f, radius * 1.9f, radius * 0.1f),
                "accent",
                0.8f,
            ),
            FigureShape(
                "M ${n(centre - radius * 0.05f)} ${n(-radius * 0.7f)} " +
                    "L ${n(centre + radius * 0.5f)} ${n(-radius * 0.5f)}",
                null,
                0.8f,
            ),
        )
    }

    private fun ear(centre: Float, radius: Float, side: Float): FigureShape =
        FigureShape(circlePath(centre, side * radius * 0.98f, radius * 0.16f), "skin")

    private fun backHair(design: CharacterDesign, centre: Float, radius: Float): List<FigureShape> =
        when (design.hair) {
            HairStyle.LONG -> listOf(
                curtain(centre, radius, -1f, tip = 1.35f),
                curtain(centre, radius, 1f, tip = 1.35f),
            )

            HairStyle.BOB -> listOf(
                curtain(centre, radius, -1f, tip = 1.02f),
                curtain(centre, radius, 1f, tip = 1.02f),
            )

            HairStyle.BUN -> listOf(
                FigureShape(circlePath(centre + radius * 0.92f, 0f, radius * 0.4f), "hair"),
                FigureShape(circlePath(centre + radius * 0.92f, 0f, radius * 0.13f), "accent"),
            )

            else -> emptyList()
        }

    /** A flat side strand. [tip] is how far below the face centre it hangs, in head radii. */
    private fun curtain(centre: Float, radius: Float, side: Float, tip: Float): FigureShape {
        fun x(value: Float) = n(centre + radius * value)
        fun y(value: Float) = n(side * radius * value)
        return FigureShape(
            "M ${x(0.55f)} ${y(0.86f)} " +
                "C ${x(0.2f)} ${y(1.08f)} ${x(-0.9f)} ${y(1.18f)} ${x(-tip)} ${y(0.98f)} " +
                "C ${x(-tip - 0.16f)} ${y(0.8f)} ${x(-tip - 0.12f)} ${y(0.55f)} " +
                "${x(-tip + 0.06f)} ${y(0.38f)} " +
                "C ${x(-0.9f)} ${y(0.62f)} ${x(-0.3f)} ${y(0.56f)} ${x(0.35f)} ${y(0.68f)} Z",
            "hair",
            1f,
        )
    }

    private fun cap(centre: Float, radius: Float): FigureShape {
        fun x(value: Float) = n(centre + radius * value)
        fun y(value: Float) = n(radius * value)
        return FigureShape(
            "M ${x(-0.16f)} ${y(-1.02f)} " +
                "C ${x(0.62f)} ${y(-1.18f)} ${x(1.04f)} ${y(-0.58f)} ${x(1.03f)} ${y(0f)} " +
                "C ${x(1.03f)} ${y(0.58f)} ${x(0.62f)} ${y(1.18f)} ${x(-0.16f)} ${y(1.02f)} " +
                "L ${x(0.05f)} ${y(0.62f)} L ${x(0.18f)} ${y(0.3f)} L ${x(0.08f)} ${y(0f)} " +
                "L ${x(0.2f)} ${y(-0.32f)} L ${x(0.06f)} ${y(-0.62f)} Z",
            "hair",
            1f,
        )
    }

    private fun brow(spacing: Float, side: Float, ry: Float, angle: Float): FigureShape {
        val innerY = side * (spacing - ry)
        val outerY = side * (spacing + ry)
        val innerX = 4f + angle * -3f
        val outerX = 4f + angle * 3f
        return FigureShape(
            "M ${n(innerX)} ${n(innerY)} Q 9 ${n(side * spacing)} ${n(outerX)} ${n(outerY)}",
            null,
            1.2f,
        )
    }
}
