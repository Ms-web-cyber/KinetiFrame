// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.acting

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LipSyncTest {
    @Test
    fun `mouth shapes are strictly ordered inside the line`() {
        val start = 1_000_000L
        val duration = 2_000_000L
        val plan = LipSync.plan("नमस्ते दुनिया", start, duration)
        assertTrue(plan.size >= 4)
        assertEquals(start, plan.first().timeMicros)
        assertTrue(plan.zipWithNext().all { (a, b) -> a.timeMicros < b.timeMicros })
        assertTrue(plan.all { it.timeMicros in start..(start + duration) })
        assertEquals(Viseme.SILENCE, plan.last().viseme)
    }

    @Test
    fun `a very short line still produces ordered keys`() {
        val plan = LipSync.plan("हाँ", 0, 120_000)
        assertTrue(plan.isNotEmpty())
        assertTrue(plan.zipWithNext().all { (a, b) -> a.timeMicros < b.timeMicros })
        assertTrue(plan.all { it.timeMicros in 0..120_000 })
    }
}
