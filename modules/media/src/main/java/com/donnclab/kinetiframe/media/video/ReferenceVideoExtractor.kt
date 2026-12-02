// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.media.video

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import java.io.ByteArrayOutputStream

/**
 * Pulls a small set of keyframes out of a reference video so the agent can read its style (and,
 * later, its motion) the same way it reads a reference photo. Decoding stays off the main thread;
 * callers are responsible for recycling nothing, because bitmaps are converted to PNG bytes here.
 */
class ReferenceVideoExtractor(private val maxEdge: Int = 1024) {

    data class Keyframes(val durationMs: Long, val frames: List<ByteArray>)

    fun extractFirstFrame(context: Context, uri: Uri): ByteArray? =
        extract(context, uri, frameCount = 1).frames.firstOrNull()

    /** Coarse motion energy: low/medium/high, from sampled frame differences. Experimental. */
    fun motionSummary(context: Context, uri: Uri, samples: Int = 8): String {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val durationMs =
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            if (durationMs <= 0) return "motion: unknown"
            val stepMs = (durationMs / samples.coerceAtLeast(2)).coerceAtLeast(100L)
            val energies = mutableListOf<Double>()
            var previous: IntArray? = null
            for (i in 0 until samples) {
                val timeUs = (i * stepMs * 1000L).coerceAtMost(durationMs * 1000L)
                val bitmap = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: continue
                val gray = downsampleGray(bitmap, 64)
                bitmap.recycle()
                previous?.let { prev ->
                    val diff = prev.zip(gray).map { (a, b) -> kotlin.math.abs(a - b) }.average()
                    energies += diff
                }
                previous = gray
            }
            val avg = if (energies.isEmpty()) 0.0 else energies.average()
            val label = when {
                avg < 8.0 -> "low"
                avg < 24.0 -> "medium"
                else -> "high"
            }
            "motion: $label (energy=${avg.toInt()})"
        } catch (failure: Exception) {
            "motion: unknown"
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun downsampleGray(bitmap: Bitmap, size: Int): IntArray {
        val scaled = if (bitmap.width == size && bitmap.height == size) {
            bitmap
        } else {
            Bitmap.createScaledBitmap(bitmap, size, size, true)
        }
        val pixels = IntArray(size * size)
        scaled.getPixels(pixels, 0, size, 0, 0, size, size)
        if (scaled !== bitmap) scaled.recycle()
        return pixels.map {
            (it shr 16 and 0xFF) * 0.299 + (it shr 8 and 0xFF) * 0.587 + (it and 0xFF) * 0.114
        }.map { it.toInt() }.toIntArray()
    }

    fun extract(context: Context, uri: Uri, frameCount: Int = 5): Keyframes {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val durationMs =
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val count = frameCount.coerceIn(1, 16)
            val stepMs = if (durationMs > 0) (durationMs / count).coerceAtLeast(100L) else 0L
            val frames = mutableListOf<ByteArray>()
            if (durationMs > 0) {
                for (i in 0 until count) {
                    val timeUs = (i * stepMs * 1000L).coerceAtMost(durationMs * 1000L)
                    val bitmap = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    if (bitmap != null) {
                        frames += toPng(scale(bitmap))
                        bitmap.recycle()
                    }
                }
            } else {
                retriever.frameAtTime?.let { bitmap ->
                    frames += toPng(scale(bitmap))
                    bitmap.recycle()
                }
            }
            Keyframes(durationMs = durationMs, frames = frames)
        } catch (failure: Exception) {
            Keyframes(durationMs = 0L, frames = emptyList())
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun scale(bitmap: Bitmap): Bitmap {
        val max = maxOf(bitmap.width, bitmap.height).coerceAtLeast(1)
        if (max <= maxEdge) return bitmap
        val scale = maxEdge.toDouble() / max
        val width = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val height = (bitmap.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, width, height, true)
    }

    private fun toPng(bitmap: Bitmap): ByteArray {
        val output = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
        return output.toByteArray()
    }
}
