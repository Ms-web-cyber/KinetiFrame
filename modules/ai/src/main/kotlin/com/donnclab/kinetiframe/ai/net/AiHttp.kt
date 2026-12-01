// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.ai.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/** One provider response. [bytes] is always the raw body, so audio and JSON share one transport. */
class AiHttpResponse(val status: Int, val bytes: ByteArray) {
    val text: String get() = bytes.toString(Charsets.UTF_8)
    val isSuccess: Boolean get() = status in 200..299
}

/**
 * The only network seam in the AI module. Tests replace it with a local server or a stub; the
 * providers themselves never know whether they run on a phone or in a plain JVM test.
 */
interface AiHttp {
    suspend fun post(
        url: String,
        headers: Map<String, String>,
        body: ByteArray,
        contentType: String = "application/json",
    ): AiHttpResponse
}

/** A plain [HttpURLConnection] client: no third-party dependency and no Android-specific type. */
class HttpUrlConnectionAiHttp(
    private val connectTimeoutMillis: Int = 30_000,
    private val readTimeoutMillis: Int = 120_000,
) : AiHttp {
    override suspend fun post(
        url: String,
        headers: Map<String, String>,
        body: ByteArray,
        contentType: String,
    ): AiHttpResponse = withContext(Dispatchers.IO) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = connectTimeoutMillis
            readTimeout = readTimeoutMillis
            doOutput = true
            setRequestProperty("Content-Type", contentType)
            setRequestProperty("Accept", "application/json, audio/*, */*")
            headers.forEach { (name, value) -> setRequestProperty(name, value) }
        }
        try {
            connection.outputStream.use { it.write(body) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            AiHttpResponse(status, stream?.use { it.readBytes() } ?: ByteArray(0))
        } finally {
            connection.disconnect()
        }
    }
}
