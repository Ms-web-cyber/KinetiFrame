// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.studio.story

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.donnclab.kinetiframe.director.story.VoiceProfile
import com.donnclab.kinetiframe.media.audio.AudioDurations
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.UUID

/**
 * The offline fallback voice: Android's own Hindi text-to-speech engine, rendered to a WAV in the
 * project folder. It needs no network or key, so a story always gets audio even when ElevenLabs is
 * unreachable. The engine is kept alive between lines because creating it costs a second; calls are
 * serialised because the platform renders one utterance at a time.
 */
class DeviceHindiVoiceSynthesizer(context: Context) :
    HindiVoiceSynthesizer,
    Closeable {
    private val appContext = context.applicationContext
    private val initMutex = Mutex()
    private val utteranceMutex = Mutex()

    @Volatile
    private var engine: TextToSpeech? = null

    @Volatile
    private var pending: CompletableDeferred<Unit>? = null

    override suspend fun synthesize(text: String, voice: VoiceProfile, output: File): RenderedVoice {
        require(text.isNotBlank()) { "A voice line needs text" }
        val tts = ensureEngine()
        return utteranceMutex.withLock {
            output.parentFile?.mkdirs()
            if (output.exists() && !output.delete()) throw IOException("Could not replace ${output.name}")
            val done = CompletableDeferred<Unit>()
            pending = done
            tts.setPitch(voice.pitch.coerceIn(0.5f, 2f))
            tts.setSpeechRate(voice.rate.coerceIn(0.5f, 2f))
            val utteranceId = "story-line-${UUID.randomUUID()}"
            val started = tts.synthesizeToFile(text, Bundle(), output, utteranceId)
            if (started != TextToSpeech.SUCCESS) {
                pending = null
                throw IOException("The Hindi voice could not start rendering this line")
            }
            try {
                withTimeout(60_000) { done.await() }
            } finally {
                pending = null
            }
            if (!output.isFile || output.length() == 0L) {
                throw IOException("The Hindi voice produced no audio")
            }
            RenderedVoice(output, AudioDurations.readMicros(output.absolutePath).coerceAtLeast(1))
        }
    }

    private suspend fun ensureEngine(): TextToSpeech {
        engine?.let { return it }
        return initMutex.withLock {
            engine?.let { return@withLock it }
            val started = CompletableDeferred<Int>()
            val tts = TextToSpeech(appContext) { status -> started.complete(status) }
            val status = try {
                withTimeout(20_000) { started.await() }
            } catch (error: Exception) {
                tts.shutdown()
                throw IOException("The Hindi voice engine did not start", error)
            }
            if (status != TextToSpeech.SUCCESS) {
                tts.shutdown()
                throw IOException("The Hindi voice engine is unavailable (status $status)")
            }
            val locale = when {
                tts.isLanguageAvailable(Locale("hi", "IN")) >= TextToSpeech.LANG_AVAILABLE -> Locale("hi", "IN")

                tts.isLanguageAvailable(Locale("hi")) >= TextToSpeech.LANG_AVAILABLE -> Locale("hi")

                else -> {
                    tts.shutdown()
                    throw IOException("This device has no Hindi voice installed")
                }
            }
            if (tts.setLanguage(locale) < TextToSpeech.LANG_AVAILABLE) {
                tts.shutdown()
                throw IOException("The Hindi voice could not be selected")
            }
            tts.setOnUtteranceProgressListener(
                object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit

                    override fun onDone(utteranceId: String?) {
                        pending?.complete(Unit)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        pending?.completeExceptionally(IOException("The Hindi voice failed to render a line"))
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        pending?.completeExceptionally(
                            IOException("The Hindi voice failed to render a line (error $errorCode)"),
                        )
                    }
                },
            )
            engine = tts
            tts
        }
    }

    override fun close() {
        pending?.completeExceptionally(IOException("The voice engine was closed"))
        pending = null
        engine?.shutdown()
        engine = null
    }
}
