// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.acting

/**
 * A deterministic duration estimate for a line, used only until a real voice file exists. Once a
 * provider reports the generated clip's true length, callers rebuild the performance from that
 * length instead; the estimator never overrides measured audio.
 */
object SpeechTiming {
    private const val PER_SYLLABLE_MICROS = 180_000L
    private const val TAIL_MICROS = 320_000L
    private const val MIN_MICROS = 900_000L
    private const val MAX_MICROS = 8_000_000L

    fun estimate(text: String): Long {
        val syllables = HindiVisemes.units(text).count { it.viseme.spoken }
        return (syllables * PER_SYLLABLE_MICROS + TAIL_MICROS).coerceIn(MIN_MICROS, MAX_MICROS)
    }
}
