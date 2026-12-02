// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.ai.gemini

import com.donnclab.kinetiframe.ai.AiProviderException
import com.donnclab.kinetiframe.ai.net.AiHttp
import com.donnclab.kinetiframe.ai.net.AiHttpResponse
import com.donnclab.kinetiframe.director.style.FlatStylePresets
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GeminiStyleReaderTest {
    private class FakeHttp(private val content: String) : AiHttp {
        var body = ""
        override suspend fun post(
            url: String,
            headers: Map<String, String>,
            body: ByteArray,
            contentType: String,
        ): AiHttpResponse {
            this.body = body.toString(Charsets.UTF_8)
            val response = buildJsonObject {
                putJsonArray("candidates") {
                    addJsonObject {
                        putJsonObject("content") {
                            putJsonArray("parts") { addJsonObject { put("text", content) } }
                        }
                    }
                }
            }
            return AiHttpResponse(200, response.toString().toByteArray())
        }
    }

    @Test
    fun `a reference becomes a complete style profile`() = runTest {
        val http = FakeHttp(
            """
            {
              "displayName": "Monsoon Sketch",
              "lineWidth": 7.2,
              "paper": "#FAF3E0",
              "palettes": [
                {"skin": "#C68863", "hair": "#1E1A19", "top": "#2A7F8F"}
              ],
              "backdrop": {"skyTop": "#7C9DB5", "ground": "#789B5B"},
              "shade": "CEL",
              "motion": "BOUNCY",
              "backgroundComplexity": 0.3
            }
            """.trimIndent(),
        )
        val base = FlatStylePresets.FlipaClipFlat
        val style = GeminiStyleReader(http, "key").read(byteArrayOf(1, 2, 3), "image/jpeg", "Monsoon", base)

        assertEquals("Monsoon Sketch", style.displayName)
        assertTrue(style.id.startsWith("ref-"))
        assertEquals(7.2f, style.lineWidth)
        assertEquals("#FAF3E0", style.paper)
        assertEquals("#C68863", style.palettes.first().skin)
        assertEquals(base.palettes[0].skinShadow, style.palettes.first().skinShadow)
        assertEquals("#7C9DB5", style.backdrop.skyTop)
        assertEquals("#789B5B", style.backdrop.ground)
        assertEquals(base.backdrop.skyBottom, style.backdrop.skyBottom)
        assertEquals(0.3f, style.backgroundComplexity)
        assertTrue(http.body.contains("inlineData") || http.body.contains("inline_data") || http.body.contains("AAEC"))
    }

    @Test
    fun `an unreadable style reply fails with a provider error`() = runTest {
        val http = FakeHttp("not json at all")
        val failure = runCatching {
            GeminiStyleReader(http, "key").read(byteArrayOf(1), "image/png", "Ref", FlatStylePresets.FlipaClipFlat)
        }.exceptionOrNull()
        assertTrue(failure is AiProviderException)
    }
}
