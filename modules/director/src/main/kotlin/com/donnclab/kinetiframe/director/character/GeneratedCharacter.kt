// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.character

import com.donnclab.kinetiframe.core.actor.document.ActorManifest
import com.donnclab.kinetiframe.core.actor.document.ActorRevision

/** A saved actor identity paired with the immutable revision the performance pins. */
data class GeneratedCharacter(
    val manifest: ActorManifest,
    val revision: ActorRevision,
) {
    val actorId: String get() = manifest.actorId
    val revisionId: String get() = manifest.currentRevisionId
}
