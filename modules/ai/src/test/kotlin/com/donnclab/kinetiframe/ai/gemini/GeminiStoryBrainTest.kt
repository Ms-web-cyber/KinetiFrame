// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.ai.gemini

import com.donnclab.kinetiframe.ai.AiProviderException
import com.donnclab.kinetiframe.ai.net.AiHttp
import com.donnclab.kinetiframe.ai.net.AiHttpResponse
import com.donnclab.kinetiframe.director.story.StoryLanguage
import com.donnclab.kinetiframe.director.story.StoryRequest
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
import kotlin.math.abs

class GeminiStoryBrainTest {
    private class CapturingHttp(private val response: AiHttpResponse) : AiHttp {
        var url: String? = null
        var headers: Map<String, String> = emptyMap()
        var body: String = ""
        var calls = 0

        override suspend fun post(
            url: String,
            headers: Map<String, String>,
            body: ByteArray,
            contentType: String,
        ): AiHttpResponse {
            calls++
            this.url = url
            this.headers = headers
            this.body = body.toString(Charsets.UTF_8)
            return response
        }
    }

    private val request = StoryRequest(
        title = "Sooraj ki Chitthi",
        logline = "Ek bachchi apne papa se sooraj ke chhupne ki wajah poochti hai.",
        language = StoryLanguage.HINDI,
        targetSeconds = 24,
        fps = 12,
        styleId = FlatStylePresets.FLIPACLIP_FLAT_ID,
    )

    private fun response(content: String): AiHttpResponse = AiHttpResponse(
        200,
        buildJsonObject {
            putJsonArray("candidates") {
                addJsonObject {
                    putJsonObject("content") {
                        putJsonArray("parts") {
                            addJsonObject { put("text", content) }
                        }
                    }
                    put("finishReason", "STOP")
                }
            }
        }.toString().toByteArray(),
    )

    private fun script(secondSpeaker: String = "arjun"): String = """
        {
          "cast": [
            {"id": "mira", "displayName": "Meera", "role": "beti", "ageHint": 8,
             "personality": "curious"},
            {"id": "arjun", "displayName": "Arjun", "role": "papa", "ageHint": 38,
             "personality": "calm"}
          ],
          "scenes": [
            {"heading": "SCENE 1", "location": "Aangan", "timeOfDay": "Shaam",
             "shots": [
               {"action": "Meera aasman dekhti hai.", "camera": "PUSH_IN", "durationSeconds": 8,
                "dialogue": [
                  {"characterId": "mira", "text": "पापा, सूरज छुप क्यों जाता है?", "emotion": "THOUGHTFUL"}
                ]},
               {"action": "Arjun paas aata hai.", "camera": "PAN", "durationSeconds": 8,
                "dialogue": [
                  {"characterId": "$secondSpeaker", "text": "सूरज थक कर सो जाता है।", "emotion": "CALM"}
                ]}
             ]}
          ]
        }
    """.trimIndent()

    @Test
    fun `a model reply becomes a timed, validated draft`() = runTest {
        val http = CapturingHttp(response(script()))
        val draft = GeminiStoryBrain(http, "test-key").draft(request, FlatStylePresets.FlipaClipFlat)

        assertEquals(listOf("mira", "arjun"), draft.cast.map { it.id })
        val shots = draft.screenplay.scenes.flatMap { it.shots }
        assertEquals(2, shots.size)
        assertEquals(24f, shots.sumOf { it.durationSeconds.toDouble() }.toFloat(), 0.2f)
        val lines = shots.flatMap { it.dialogue }
        assertEquals(2, lines.size)
        lines.forEachIndexed { index, line ->
            val shot = shots[index]
            assertTrue(line.startMicros >= 0)
            assertTrue(line.endMicros <= (shot.durationSeconds * 1_000_000).toLong())
        }
    }

    @Test
    fun `the key travels in a header and the model name in the url`() = runTest {
        val http = CapturingHttp(response(script()))
        GeminiStoryBrain(http, "secret-key").draft(request, FlatStylePresets.FlipaClipFlat)
        assertEquals("secret-key", http.headers["x-goog-api-key"])
        assertTrue(http.url.orEmpty().contains("gemini-2.5-flash:generateContent"))
        assertTrue(http.body.contains("Ek bachchi apne papa"))
    }

    @Test
    fun `json wrapped in prose is still accepted`() = runTest {
        val http = CapturingHttp(response("Here is the episode:\n```json\n${script()}\n```"))
        val draft = GeminiStoryBrain(http, "key").draft(request, FlatStylePresets.FlipaClipFlat)
        assertEquals(2, draft.cast.size)
    }

    @Test
    fun `a line naming an unknown character is dropped, not trusted`() = runTest {
        val http = CapturingHttp(response(script(secondSpeaker = "ghost")))
        val draft = GeminiStoryBrain(http, "key").draft(request, FlatStylePresets.FlipaClipFlat)
        val speakers = draft.screenplay.scenes.flatMap { it.shots }.flatMap { it.dialogue }.map { it.characterId }
        assertEquals(listOf("mira"), speakers)
    }

    @Test
    fun `a reply without json fails with a friendly provider error`() = runTest {
        val http = CapturingHttp(response("Sorry, I cannot write that."))
        val failure = runCatching {
            GeminiStoryBrain(http, "key").draft(request, FlatStylePresets.FlipaClipFlat)
        }.exceptionOrNull()
        assertTrue(failure is AiProviderException)
        assertEquals("Gemini", (failure as AiProviderException).provider)
    }

    @Test
    fun `shot lengths are normalised onto the requested episode length`() = runTest {
        val content = script().replace("\"durationSeconds\": 8", "\"durationSeconds\": 3")
        val draft = GeminiStoryBrain(CapturingHttp(response(content)), "key")
            .draft(request, FlatStylePresets.FlipaClipFlat)
        val total = draft.screenplay.scenes.flatMap { it.shots }.sumOf { it.durationSeconds.toDouble() }
        assertTrue(abs(total - 24.0) < 0.5, "expected ~24s, got $total")
    }
}
