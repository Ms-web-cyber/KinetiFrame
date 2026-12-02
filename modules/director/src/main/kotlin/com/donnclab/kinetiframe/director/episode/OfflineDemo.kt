// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.episode

import com.donnclab.kinetiframe.director.story.Screenplay
import com.donnclab.kinetiframe.director.story.StoryRequest

/**
 * The two pieces every offline demo supplies. The studio can switch demos by style without
 * knowing which factory produced them, and tests can compose either one without a network.
 */
interface OfflineDemo {
    val request: StoryRequest
    val screenplay: Screenplay
}
