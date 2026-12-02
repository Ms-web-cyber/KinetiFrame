// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.acting

/** One weighted mouth shape. Weights are relative syllable lengths, not milliseconds. */
data class VisemeUnit(val viseme: Viseme, val weight: Float)

/**
 * Maps Devanagari or Roman Hindi to mouth shapes. It is deliberately not a full phonetic
 * transliterator: a lip-sync plan only needs the mouth to open, narrow and close on the right beat.
 *
 * - A consonant with a vowel becomes one syllable. Labials `p/b/m/v/f` and dentals `t/th/d/dh`
 *   first close or bite the lips for a moment, then open on the vowel.
 * - A consonant with no vowel sign uses the inherent Hindi `a`.
 * - An anusvara (`ं`) nasalises the previous syllable by closing the mouth briefly.
 * - Spaces become a short silence so words stay visibly separated.
 */
object HindiVisemes {
    private const val VIRAMA = '\u094D'
    private const val ANUSVARA = '\u0902'
    private const val CANDRABINDU = '\u0901'
    private const val VISARGA = '\u0903'
    private const val NUKTA = '\u093C'

    fun units(text: String): List<VisemeUnit> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return emptyList()
        val devanagari = trimmed.any { it in '\u0900'..'\u097F' }
        return if (devanagari) devanagari(trimmed) else roman(trimmed)
    }

    private fun devanagari(text: String): List<VisemeUnit> {
        val out = mutableListOf<VisemeUnit>()
        var onset: Onset? = null
        var index = 0
        var pendingSpace = false
        var lastWasVirama = false
        while (index < text.length) {
            val char = text[index]
            when {
                char.isWhitespace() || char == '।' || char == '|' || char == '.' || char == ',' -> {
                    if (out.isNotEmpty()) pendingSpace = true
                    index++
                }

                char == VIRAMA -> {
                    lastWasVirama = true
                    index++
                }

                char == NUKTA -> index++

                char == ANUSVARA || char == CANDRABINDU -> {
                    flushOnset(onset, null, out)
                    onset = null
                    lastWasVirama = false
                    out += VisemeUnit(Viseme.M, 0.35f)
                    index++
                }

                char == VISARGA -> {
                    flushOnset(onset, null, out)
                    onset = null
                    lastWasVirama = false
                    index++
                }

                char in '\u0915'..'\u0939' -> {
                    if (pendingSpace) {
                        flushOnset(onset, null, out)
                        onset = null
                        out += VisemeUnit(Viseme.SILENCE, 0.28f)
                        pendingSpace = false
                    }
                    val next = consonant(char)
                    onset = when {
                        onset == null -> next

                        lastWasVirama -> mergeOnset(onset, next)

                        else -> {
                            flushOnset(onset, null, out)
                            next
                        }
                    }
                    lastWasVirama = false
                    index++
                }

                char in '\u093E'..'\u094C' -> {
                    pendingSpace = false
                    lastWasVirama = false
                    flushOnset(onset, vowelSign(char), out)
                    onset = null
                    index++
                }

                char in '\u0905'..'\u0914' -> {
                    pendingSpace = false
                    lastWasVirama = false
                    flushOnset(onset, null, out)
                    onset = null
                    out += VisemeUnit(independentVowel(char), 1f)
                    index++
                }

                else -> index++
            }
        }
        flushOnset(onset, null, out)
        return out
    }

    private fun roman(text: String): List<VisemeUnit> {
        val out = mutableListOf<VisemeUnit>()
        for (word in text.lowercase().split(Regex("[^a-z]+")).filter(String::isNotEmpty)) {
            var onset: Onset? = null
            var index = 0
            while (index < word.length) {
                val rest = word.substring(index)
                val vowel = VOWELS.firstOrNull { rest.startsWith(it.first) }
                if (vowel != null) {
                    flushOnset(onset, vowel.second, out)
                    onset = null
                    index += vowel.first.length
                    continue
                }
                val consonant = CONSONANTS.firstOrNull { rest.startsWith(it.first) }
                if (consonant != null) {
                    onset = mergeOnset(onset, consonant.second)
                    index += consonant.first.length
                    continue
                }
                index++
            }
            flushOnset(onset, null, out)
            out += VisemeUnit(Viseme.SILENCE, 0.28f)
        }
        return out.dropLastWhile { it.viseme == Viseme.SILENCE }
    }

    /** A consonant's mouth action before the vowel opens. */
    private data class Onset(val viseme: Viseme)

    private fun mergeOnset(current: Onset?, next: Onset): Onset =
        if (current == null || current.viseme == Viseme.AA) next else current

    private fun flushOnset(onset: Onset?, vowel: Viseme?, out: MutableList<VisemeUnit>) {
        if (onset == null) {
            if (vowel != null) out += VisemeUnit(vowel, 1f)
            return
        }
        when (onset.viseme) {
            Viseme.M, Viseme.F, Viseme.TH -> {
                out += VisemeUnit(onset.viseme, 0.45f)
                out += VisemeUnit(vowel ?: Viseme.AA, 0.55f)
            }

            else -> out += VisemeUnit(vowel ?: Viseme.AA, 1f)
        }
    }

    private fun consonant(char: Char): Onset = when (char) {
        'प', 'फ', 'ब', 'भ', 'म' -> Onset(Viseme.M)
        'व' -> Onset(Viseme.F)
        'त', 'थ', 'द', 'ध' -> Onset(Viseme.TH)
        'ट', 'ठ', 'ड', 'ढ' -> Onset(Viseme.TH)
        else -> Onset(Viseme.AA)
    }

    private fun vowelSign(char: Char): Viseme = when (char) {
        '\u093E', '\u0949' -> Viseme.AA
        '\u093F', '\u0940', '\u0943', '\u0944' -> Viseme.I
        '\u0941', '\u0942' -> Viseme.U
        '\u0945', '\u0947', '\u0948' -> Viseme.E
        '\u094B', '\u094C' -> Viseme.O
        else -> Viseme.AA
    }

    private fun independentVowel(char: Char): Viseme = when (char) {
        '\u0905', '\u0906' -> Viseme.AA
        '\u0907', '\u0908', '\u090B', '\u090C' -> Viseme.I
        '\u0909', '\u090A' -> Viseme.U
        '\u090F', '\u0910' -> Viseme.E
        '\u0913', '\u0914' -> Viseme.O
        else -> Viseme.AA
    }

    private val VOWELS: List<Pair<String, Viseme>> = listOf(
        "aa" to Viseme.AA,
        "ee" to Viseme.I,
        "oo" to Viseme.U,
        "ai" to Viseme.E,
        "au" to Viseme.O,
        "a" to Viseme.AA,
        "i" to Viseme.I,
        "u" to Viseme.U,
        "e" to Viseme.E,
        "o" to Viseme.O,
    )

    private val CONSONANTS: List<Pair<String, Onset>> = listOf(
        "chh" to Onset(Viseme.AA),
        "kh" to Onset(Viseme.AA),
        "gh" to Onset(Viseme.AA),
        "ch" to Onset(Viseme.AA),
        "jh" to Onset(Viseme.AA),
        "th" to Onset(Viseme.TH),
        "dh" to Onset(Viseme.TH),
        "ph" to Onset(Viseme.F),
        "bh" to Onset(Viseme.M),
        "sh" to Onset(Viseme.AA),
        "m" to Onset(Viseme.M),
        "b" to Onset(Viseme.M),
        "p" to Onset(Viseme.M),
        "v" to Onset(Viseme.F),
        "f" to Onset(Viseme.F),
        "w" to Onset(Viseme.U),
        "y" to Onset(Viseme.I),
        "t" to Onset(Viseme.TH),
        "d" to Onset(Viseme.TH),
        "n" to Onset(Viseme.AA),
        "l" to Onset(Viseme.AA),
        "r" to Onset(Viseme.AA),
        "s" to Onset(Viseme.AA),
        "h" to Onset(Viseme.AA),
        "j" to Onset(Viseme.AA),
        "k" to Onset(Viseme.AA),
        "g" to Onset(Viseme.AA),
        "c" to Onset(Viseme.AA),
    )
}
