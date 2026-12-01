// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.acting

/**
 * Mouth shapes shared by the artwork and the lipsync planner. The names are exactly the variants
 * [com.donnclab.kinetiframe.director.character.FaceShapes.mouth] draws, so a plan cannot select a
 * mouth the actor does not own.
 */
enum class Viseme(val mouthVariant: String, val weight: Float) {
    SILENCE("default", 0.3f),
    AA("a", 1f),
    I("i", 0.85f),
    U("u", 0.9f),
    E("e", 0.9f),
    O("o", 1.05f),
    M("m", 0.7f),
    F("f", 0.7f),
    TH("th", 0.8f),
    LAUGH("laugh", 1.3f),
    ;

    val spoken: Boolean get() = this != SILENCE
}
