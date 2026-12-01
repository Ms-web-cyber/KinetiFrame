// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.character

/** SVG-path text helpers for the figure subset (`M`, `L`, `Q`, `C`, `Z`). */
internal fun n(value: Float): String = when {
    value == 0f -> "0"
    value % 1f == 0f -> value.toInt().toString()
    else -> value.toString()
}

internal fun circlePath(cx: Float, cy: Float, radius: Float): String {
    val k = radius * 0.5522848f
    return "M ${n(cx + radius)} ${n(cy)} " +
        "C ${n(cx + radius)} ${n(cy + k)} ${n(cx + k)} ${n(cy + radius)} ${n(cx)} ${n(cy + radius)} " +
        "C ${n(cx - k)} ${n(cy + radius)} ${n(cx - radius)} ${n(cy + k)} ${n(cx - radius)} ${n(cy)} " +
        "C ${n(cx - radius)} ${n(cy - k)} ${n(cx - k)} ${n(cy - radius)} ${n(cx)} ${n(cy - radius)} " +
        "C ${n(cx + k)} ${n(cy - radius)} ${n(cx + radius)} ${n(cy - k)} ${n(cx + radius)} ${n(cy)} Z"
}

internal fun ellipsePath(cx: Float, cy: Float, rx: Float, ry: Float): String {
    val kx = rx * 0.5522848f
    val ky = ry * 0.5522848f
    return "M ${n(cx + rx)} ${n(cy)} " +
        "C ${n(cx + rx)} ${n(cy + ky)} ${n(cx + kx)} ${n(cy + ry)} ${n(cx)} ${n(cy + ry)} " +
        "C ${n(cx - kx)} ${n(cy + ry)} ${n(cx - rx)} ${n(cy + ky)} ${n(cx - rx)} ${n(cy)} " +
        "C ${n(cx - rx)} ${n(cy - ky)} ${n(cx - kx)} ${n(cy - ry)} ${n(cx)} ${n(cy - ry)} " +
        "C ${n(cx + kx)} ${n(cy - ry)} ${n(cx + rx)} ${n(cy - ky)} ${n(cx + rx)} ${n(cy)} Z"
}

internal fun roundedRectPath(x: Float, y: Float, width: Float, height: Float, radius: Float): String {
    val r = minOf(radius, width / 2f, height / 2f)
    return "M ${n(x + r)} ${n(y)} L ${n(x + width - r)} ${n(y)} " +
        "Q ${n(x + width)} ${n(y)} ${n(x + width)} ${n(y + r)} " +
        "L ${n(x + width)} ${n(y + height - r)} " +
        "Q ${n(x + width)} ${n(y + height)} ${n(x + width - r)} ${n(y + height)} " +
        "L ${n(x + r)} ${n(y + height)} " +
        "Q ${n(x)} ${n(y + height)} ${n(x)} ${n(y + height - r)} " +
        "L ${n(x)} ${n(y + r)} Q ${n(x)} ${n(y)} ${n(x + r)} ${n(y)} Z"
}
