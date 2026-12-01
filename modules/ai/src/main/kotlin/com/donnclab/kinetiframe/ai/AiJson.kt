// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.ai

/** Models sometimes wrap JSON in prose or a fenced block; this keeps only the object itself. */
internal object AiJson {
    fun extractObject(text: String): String {
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        require(start >= 0 && end > start) { "Response did not contain a JSON object" }
        return text.substring(start, end + 1)
    }
}
