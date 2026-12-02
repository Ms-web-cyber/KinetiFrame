// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.story

import com.donnclab.kinetiframe.director.style.FlatStylePresets
import com.donnclab.kinetiframe.director.style.MotionStyle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class StyleLearningTest {
    private val base = FlatStylePresets.FlipaClipFlat

    @Test
    fun `an adjustment overrides only the fields the user changed`() {
        val taste = StyleLearning.record(
            style = base,
            taste = TasteProfile(),
            adjustment = StyleAdjustment(lineWidth = 7.5f, motion = MotionStyle.BOUNCY),
            nowEpochMs = 5,
        )
        val learned = StyleLearning.apply(base, taste)
        assertEquals(7.5f, learned.lineWidth)
        assertEquals(MotionStyle.BOUNCY, learned.motion)
        assertEquals(base.backgroundComplexity, learned.backgroundComplexity)
        assertEquals(5L, taste.updatedAtEpochMs)
    }

    @Test
    fun `palette order moves the chosen palette to the front`() {
        val taste = StyleLearning.record(
            style = base,
            taste = TasteProfile(),
            adjustment = StyleAdjustment(paletteOrder = listOf(2, 0, 1)),
            nowEpochMs = 1,
        )
        val learned = StyleLearning.apply(base, taste)
        assertEquals(base.palettes[2], learned.palettes.first())
        assertEquals(base.palettes.size, learned.palettes.size)
    }

    @Test
    fun `a learned style is kept beside the presets`() {
        val reference = base.copy(id = "ref-monsoon", displayName = "Monsoon")
        val taste = StyleLearning.rememberStyle(TasteProfile(), reference, nowEpochMs = 9)
        assertEquals("ref-monsoon", taste.preferredStyleId)
        assertEquals(reference, taste.learnedStyles["ref-monsoon"])
    }

    @Test
    fun `learned styles are capped at eight and old ones fall away`() {
        var taste = TasteProfile()
        (1..10).forEach { index ->
            taste = StyleLearning.rememberStyle(
                taste,
                base.copy(id = "ref-$index", displayName = "Ref $index"),
                nowEpochMs = index.toLong(),
            )
        }
        assertEquals(8, taste.learnedStyles.size)
        assertTrue("ref-10" in taste.learnedStyles)
        assertTrue("ref-1" !in taste.learnedStyles)
    }

    @Test
    fun `notes are trimmed, de-duplicated and bounded`() {
        var taste = TasteProfile()
        taste = StyleLearning.withNote(taste, "  garma-garam colours ", 1)
        taste = StyleLearning.withNote(taste, "garma-garam colours", 2)
        assertEquals(listOf("garma-garam colours"), taste.storyNotes)
    }
}
