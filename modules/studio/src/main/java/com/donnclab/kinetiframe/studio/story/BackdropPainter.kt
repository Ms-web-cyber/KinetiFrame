// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.studio.story

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import com.donnclab.kinetiframe.director.backdrop.Backdrop
import com.donnclab.kinetiframe.director.backdrop.BackdropEllipse
import com.donnclab.kinetiframe.director.backdrop.BackdropPolygon
import com.donnclab.kinetiframe.director.backdrop.BackdropRect
import com.donnclab.kinetiframe.director.backdrop.BackdropShape
import com.donnclab.kinetiframe.director.backdrop.BackdropStroke
import java.io.File
import java.io.FileOutputStream

/**
 * Paints the director's platform-free [Backdrop] with the ordinary Android canvas. The director
 * only describes normalised shapes; keeping the paint call here means the same backdrop can be
 * drawn at any project resolution, and tests can compare a small bitmap without a renderer.
 */
object BackdropPainter {
    fun paint(backdrop: Backdrop, width: Int, height: Int): Bitmap {
        require(width > 0 && height > 0) { "Backdrop needs a positive size" }
        val stageWidth = width.toFloat()
        val stageHeight = height.toFloat()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(
            0f,
            0f,
            0f,
            stageHeight,
            Color.parseColor(backdrop.skyTop),
            Color.parseColor(backdrop.skyBottom),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, stageWidth, stageHeight, paint)
        paint.shader = null

        backdrop.shapes.forEach { shape ->
            paint.reset()
            paint.isAntiAlias = true
            paint.color = Color.parseColor(fillOf(shape))
            paint.alpha = (alphaOf(shape) * 255f).toInt().coerceIn(0, 255)
            when (shape) {
                is BackdropRect -> canvas.drawRect(
                    shape.x * stageWidth,
                    shape.y * stageHeight,
                    (shape.x + shape.width) * stageWidth,
                    (shape.y + shape.height) * stageHeight,
                    paint,
                )

                is BackdropEllipse -> canvas.drawOval(
                    (shape.x - shape.width / 2f) * stageWidth,
                    (shape.y - shape.height / 2f) * stageHeight,
                    (shape.x + shape.width / 2f) * stageWidth,
                    (shape.y + shape.height / 2f) * stageHeight,
                    paint,
                )

                is BackdropPolygon -> canvas.drawPath(polygonPath(shape, stageWidth, stageHeight), paint)

                is BackdropStroke -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = (shape.width * stageWidth).coerceAtLeast(1f)
                    paint.strokeCap = Paint.Cap.ROUND
                    paint.strokeJoin = Paint.Join.ROUND
                    canvas.drawPath(strokePath(shape, stageWidth, stageHeight), paint)
                }
            }
        }
        return bitmap
    }

    /** Writes [bitmap] as a PNG, creating its folder first. A partially written file never survives. */
    fun write(bitmap: Bitmap, target: File) {
        target.parentFile?.mkdirs()
        val temporary = File(target.parentFile, "${target.name}.part")
        try {
            FileOutputStream(temporary).use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) { "Could not encode backdrop" }
            }
            if (target.exists() && !target.delete()) error("Could not replace the old backdrop")
            if (!temporary.renameTo(target)) error("Could not move the backdrop into place")
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }

    private fun polygonPath(shape: BackdropPolygon, width: Float, height: Float): Path {
        val path = Path()
        shape.points.forEachIndexed { index, point ->
            if (index == 0) {
                path.moveTo(point.x * width, point.y * height)
            } else {
                path.lineTo(point.x * width, point.y * height)
            }
        }
        path.close()
        return path
    }

    private fun strokePath(shape: BackdropStroke, width: Float, height: Float): Path {
        val path = Path()
        shape.points.forEachIndexed { index, point ->
            if (index == 0) {
                path.moveTo(point.x * width, point.y * height)
            } else {
                path.lineTo(point.x * width, point.y * height)
            }
        }
        return path
    }

    private fun fillOf(shape: BackdropShape): String = when (shape) {
        is BackdropRect -> shape.fill
        is BackdropEllipse -> shape.fill
        is BackdropPolygon -> shape.fill
        is BackdropStroke -> shape.color
    }

    private fun alphaOf(shape: BackdropShape): Float = when (shape) {
        is BackdropRect -> shape.alpha
        is BackdropEllipse -> shape.alpha
        is BackdropPolygon -> shape.alpha
        is BackdropStroke -> 1f
    }
}
