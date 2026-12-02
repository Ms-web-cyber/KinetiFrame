// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.acting

/** A mouth shape placed on the performance clock. Times are absolute microseconds. */
data class TimedViseme(val timeMicros: Long, val viseme: Viseme)

/**
 * Fits a line's mouth shapes into the duration the voice track actually takes. The plan never
 * invents audio timing: callers first synthesize (or estimate) the line, then pass its real
 * duration, so the lips stay on the voice even when a provider speaks faster or slower.
 */
object LipSync {
    private const val MAX_TAIL_MICROS = 90_000L

    fun plan(text: String, startMicros: Long, durationMicros: Long): List<TimedViseme> {
        require(startMicros >= 0) { "Speech cannot start before the episode" }
        require(durationMicros > 0) { "Speech needs a positive duration" }
        val units = HindiVisemes.units(text)
        if (units.isEmpty()) return emptyList()
        val total = units.sumOf { it.weight.toDouble() }
        if (total <= 0.0) return emptyList()
        val tail = minOf(MAX_TAIL_MICROS, durationMicros / 8)
        val usable = durationMicros - tail
        val microsPerWeight = usable / total
        val out = mutableListOf<TimedViseme>()
        var cursor = startMicros.toDouble()
        for (unit in units) {
            val time = cursor.toLong().coerceIn(startMicros, startMicros + durationMicros)
            if (out.isNotEmpty() && out.last().timeMicros == time) {
                out[out.lastIndex] = TimedViseme(time, unit.viseme)
            } else if (out.isEmpty() || out.last().timeMicros < time) {
                out += TimedViseme(time, unit.viseme)
            }
            cursor += unit.weight * microsPerWeight
        }
        val closeAt = startMicros + durationMicros - tail
        if (out.isNotEmpty() && closeAt > out.last().timeMicros) {
            out += TimedViseme(closeAt, Viseme.SILENCE)
        }
        return out
    }
}
