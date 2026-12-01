// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.character

import com.donnclab.kinetiframe.core.actor.figure.FigureShape

/**
 * Torso and the small drawings on the limb bones. Coordinates are in each bone's space: +x runs
 * along the bone (up the torso, out along a forearm), +y is the character's left on screen.
 *
 * Arms and legs are drawn as tubes by [FigureFactory] so they bend smoothly; only hands, shoes,
 * the torso and its clothing details are part parts.
 */
internal object BodyShapes {
    fun torso(design: CharacterDesign, length: Float, halfWidth: Float, neckLength: Float): List<FigureShape> {
        val body = when (design.outfit) {
            OutfitStyle.DRESS -> dressBody(length, halfWidth)
            OutfitStyle.KURTA -> tunicBody(length, halfWidth)
            OutfitStyle.HOODIE, OutfitStyle.SHIRT_TROUSERS -> shirtBody(length, halfWidth)
        }
        val neck = FigureShape(
            "M ${n(length - 2)} ${n(-halfWidth * 0.18f)} L ${n(length + neckLength)} ${n(-halfWidth * 0.14f)} " +
                "Q ${n(length + neckLength + 5)} 0 ${n(length + neckLength)} ${n(halfWidth * 0.14f)} " +
                "L ${n(length - 2)} ${n(halfWidth * 0.18f)} Z",
            "skin",
        )
        val details = when (design.outfit) {
            OutfitStyle.SHIRT_TROUSERS -> collar(length, halfWidth)
            OutfitStyle.KURTA -> placket(length, halfWidth)
            OutfitStyle.HOODIE -> hoodieDetails(length, halfWidth)
            OutfitStyle.DRESS -> dressDetails(length, halfWidth)
        }
        return listOf(neck, body) + details
    }

    fun hand(): Map<String, List<FigureShape>> = mapOf(
        "default" to listOf(
            FigureShape(
                "M -4 -15 C 8 -19 25 -16 34 -9 C 41 -3 41 3 34 9 C 25 16 8 19 -4 15 " +
                    "C 2 8 2 -8 -4 -15 Z",
                "skin",
            ),
            FigureShape("M 8 -13 C 15 -20 24 -20 30 -14", null, 0.8f),
            FigureShape("M 14 -8 C 18 -12 22 -12 25 -9", null, 0.7f),
        ),
        "fist" to listOf(
            FigureShape(
                "M -4 -15 C 8 -18 22 -16 30 -10 C 36 -4 36 4 30 10 C 22 16 8 18 -4 15 " +
                    "C 2 8 2 -8 -4 -15 Z",
                "skin",
            ),
            FigureShape("M 10 -9 C 16 -6 22 -6 28 -8", null, 0.7f),
            FigureShape("M 10 9 C 16 6 22 6 28 8", null, 0.7f),
        ),
        "point" to listOf(
            FigureShape(
                "M -4 -15 C 8 -18 20 -16 28 -10 L 56 -6 L 56 6 L 28 10 C 20 16 8 18 -4 15 " +
                    "C 2 8 2 -8 -4 -15 Z",
                "skin",
            ),
            FigureShape("M 8 -12 C 16 -18 24 -18 30 -13", null, 0.8f),
        ),
        "palm" to listOf(
            FigureShape(
                "M -6 -20 C 10 -26 30 -22 42 -12 C 50 -4 50 4 42 12 C 30 22 10 26 -6 20 " +
                    "C 2 10 2 -10 -6 -20 Z",
                "skin",
            ),
            FigureShape("M 14 -14 L 36 -8 M 16 -4 L 40 0 M 16 6 L 36 10", null, 0.7f),
        ),
    )

    fun shoe(): List<FigureShape> = listOf(
        FigureShape(
            "M -8 -16 C 4 -22 20 -20 30 -12 C 38 -6 40 0 36 8 C 30 18 12 20 0 14 " +
                "C -8 10 -12 2 -8 -16 Z",
            "shoe",
        ),
        FigureShape("M -4 12 C 8 15 22 14 34 9", null, 0.9f),
    )

    private fun shirtBody(length: Float, width: Float): FigureShape = FigureShape(
        "M ${n(length)} ${n(-width * 0.62f)} " +
            "C ${n(length * 1.03f)} ${n(-width * 0.26f)} ${n(length * 1.03f)} ${n(width * 0.26f)} " +
            "${n(length)} ${n(width * 0.62f)} " +
            "C ${n(length * 0.86f)} ${n(width * 0.98f)} ${n(length * 0.48f)} ${n(width * 1.02f)} " +
            "${n(length * 0.12f)} ${n(width * 0.94f)} " +
            "C ${n(-width * 0.2f)} ${n(width * 0.9f)} ${n(-width * 0.3f)} ${n(width * 0.5f)} " +
            "${n(-width * 0.3f)} 0 " +
            "C ${n(-width * 0.3f)} ${n(-width * 0.5f)} ${n(-width * 0.2f)} ${n(-width * 0.9f)} " +
            "${n(length * 0.12f)} ${n(-width * 0.94f)} " +
            "C ${n(length * 0.48f)} ${n(-width * 1.02f)} ${n(length * 0.86f)} ${n(-width)} " +
            "${n(length)} ${n(-width * 0.62f)} Z",
        "top",
    )

    private fun tunicBody(length: Float, width: Float): FigureShape = FigureShape(
        "M ${n(length)} ${n(-width * 0.62f)} " +
            "C ${n(length * 1.03f)} ${n(-width * 0.26f)} ${n(length * 1.03f)} ${n(width * 0.26f)} " +
            "${n(length)} ${n(width * 0.62f)} " +
            "C ${n(length * 0.86f)} ${n(width * 0.98f)} ${n(length * 0.48f)} ${n(width * 1.02f)} " +
            "${n(length * 0.12f)} ${n(width * 0.94f)} " +
            "C ${n(-width * 0.15f)} ${n(width * 0.98f)} ${n(-width * 0.3f)} ${n(width * 0.95f)} " +
            "${n(-width * 0.34f)} ${n(width * 0.82f)} " +
            "L ${n(-width * 0.34f)} ${n(-width * 0.82f)} " +
            "C ${n(-width * 0.3f)} ${n(-width * 0.95f)} ${n(-width * 0.15f)} ${n(-width * 0.98f)} " +
            "${n(length * 0.12f)} ${n(-width * 0.94f)} " +
            "C ${n(length * 0.48f)} ${n(-width * 1.02f)} ${n(length * 0.86f)} ${n(-width)} " +
            "${n(length)} ${n(-width * 0.62f)} Z",
        "top",
    )

    private fun dressBody(length: Float, width: Float): FigureShape = FigureShape(
        "M ${n(length)} ${n(-width * 0.62f)} " +
            "C ${n(length * 1.03f)} ${n(-width * 0.26f)} ${n(length * 1.03f)} ${n(width * 0.26f)} " +
            "${n(length)} ${n(width * 0.62f)} " +
            "C ${n(length * 0.86f)} ${n(width * 0.98f)} ${n(length * 0.48f)} ${n(width * 1.02f)} " +
            "${n(length * 0.12f)} ${n(width * 0.94f)} " +
            "C ${n(-width * 0.2f)} ${n(width * 1.02f)} ${n(-width * 0.65f)} ${n(width * 1.22f)} " +
            "${n(-width * 1.05f)} ${n(width * 1.3f)} " +
            "L ${n(-width * 1.05f)} ${n(-width * 1.3f)} " +
            "C ${n(-width * 0.65f)} ${n(-width * 1.22f)} ${n(-width * 0.2f)} ${n(-width * 1.02f)} " +
            "${n(length * 0.12f)} ${n(-width * 0.94f)} " +
            "C ${n(length * 0.48f)} ${n(-width * 1.02f)} ${n(length * 0.86f)} ${n(-width)} " +
            "${n(length)} ${n(-width * 0.62f)} Z",
        "top",
    )

    private fun collar(length: Float, width: Float): List<FigureShape> = listOf(
        FigureShape(
            "M ${n(length - 6)} ${n(-width * 0.3f)} L ${n(length + 17)} 0 L ${n(length - 6)} ${n(width * 0.3f)} " +
                "L ${n(length - 24)} ${n(width * 0.18f)} L ${n(length - 10)} 0 " +
                "L ${n(length - 24)} ${n(-width * 0.18f)} Z",
            "accent",
        ),
        FigureShape(
            "M ${n(length * 0.12f)} ${n(-width * 0.2f)} L ${n(length * 0.12f)} ${n(width * 0.2f)}",
            null,
            0.7f,
        ),
    )

    private fun placket(length: Float, width: Float): List<FigureShape> = listOf(
        FigureShape(
            "M ${n(length - 4)} ${n(-width * 0.17f)} L ${n(length + 12)} 0 L ${n(length - 4)} ${n(width * 0.17f)} " +
                "L ${n(length * 0.2f)} ${n(width * 0.1f)} L ${n(length * 0.2f)} ${n(-width * 0.1f)} Z",
            "topShadow",
            0.8f,
        ),
        FigureShape(
            "M ${n(length * 0.62f)} ${n(-width * 0.12f)} L ${n(length * 0.62f)} ${n(width * 0.12f)}",
            null,
            0.7f,
        ),
    )

    private fun hoodieDetails(length: Float, width: Float): List<FigureShape> = listOf(
        FigureShape(
            "M ${n(length * 0.2f)} ${n(-width * 0.55f)} L ${n(length * 0.2f)} ${n(width * 0.55f)} " +
                "L ${n(length * 0.05f)} ${n(width * 0.55f)} L ${n(length * 0.05f)} ${n(-width * 0.55f)} Z",
            "topShadow",
        ),
        FigureShape(
            "M ${n(length * 0.16f)} ${n(-width * 0.3f)} L ${n(length * 0.02f)} ${n(-width * 0.42f)} " +
                "M ${n(length * 0.16f)} ${n(width * 0.3f)} L ${n(length * 0.02f)} ${n(width * 0.42f)}",
            null,
            0.8f,
        ),
    )

    private fun dressDetails(length: Float, width: Float): List<FigureShape> = listOf(
        FigureShape(
            "M ${n(length * 0.02f)} ${n(-width * 0.75f)} L ${n(length * 0.02f)} ${n(width * 0.75f)}",
            null,
            1.1f,
        ),
        FigureShape(
            "M ${n(-width * 0.1f)} ${n(-width * 0.85f)} L ${n(-width * 0.1f)} ${n(width * 0.85f)}",
            "accent",
            0.8f,
        ),
    )
}
