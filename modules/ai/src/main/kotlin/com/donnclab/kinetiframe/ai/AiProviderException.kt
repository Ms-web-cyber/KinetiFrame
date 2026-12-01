// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.ai

import com.donnclab.kinetiframe.ai.net.AiHttpResponse

/**
 * A provider call failed. The message is written for the story screen: it names the provider and
 * keeps only a short server reason, never a request body or an API key.
 */
class AiProviderException(
    val provider: String,
    val statusCode: Int?,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

/** Turns a failed HTTP response into a typed error, keeping any readable provider reason. */
fun requireSuccess(provider: String, response: AiHttpResponse): AiHttpResponse {
    if (response.isSuccess) return response
    val reason = response.text
        .replace(Regex("\\s+"), " ")
        .take(240)
        .ifBlank { "HTTP ${response.status}" }
    throw AiProviderException(provider, response.status, "$provider ne request reject kar di: $reason")
}
