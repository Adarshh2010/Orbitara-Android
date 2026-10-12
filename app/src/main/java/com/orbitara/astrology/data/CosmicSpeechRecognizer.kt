package com.orbitara.astrology.data

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import java.util.Locale

/**
 * On-device speech to text for Ask, with live loudness for the listening animation.
 *
 * ## What was wrong before
 *
 * Three separate faults made voice look broken:
 *  1. The manifest had no `<queries>` for `android.speech.RecognitionService`, so on Android 11+
 *     the speech service was invisible and [SpeechRecognizer.isRecognitionAvailable] said no.
 *  2. `startListening()` ran inside a posted block and called `stopListening()`, which posted
 *     *another* block. That one ran after the new session had started, and destroyed it.
 *  3. `stopListening()` destroyed the recognizer straight after asking it to stop, so the final
 *     result ("Done" after speaking) never arrived.
 *
 * Now every call runs on the main thread in order, [finish] asks for the result and keeps the
 * session alive until it comes, and the recognizer is only destroyed once a session has ended.
 */
class CosmicSpeechRecognizer(
    private val context: Context,
    private val onRmsChanged: (Float) -> Unit = {},
    private val onPartialResult: (String) -> Unit = {},
    private val onFinalResult: (String) -> Unit = {},
    private val onError: (VoiceError) -> Unit = {},
    private val onReady: () -> Unit = {},
) {
    /** Why a session ended without words. [message] is written for the person, not a log. */
    enum class VoiceError(val message: String, val retryable: Boolean = true) {
        UNAVAILABLE("Voice input isn't available in the app on this phone.", retryable = false),
        PERMISSION("Allow the microphone to ask with your voice.", retryable = false),
        NO_SPEECH("I didn't catch anything. Tap to try again."),
        NETWORK("Voice needs a connection on this phone. Check it and try again."),
        BUSY("The microphone is busy in another app. Try again in a moment."),
        OTHER("Something interrupted the microphone. Try again."),
    }

    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var transcript = ""
    private var heardSpeech = false
    private var delivered = false
    private var fallbackCommit: Runnable? = null

    /** True when an in-app speech service can be used; otherwise use the system voice dialog. */
    fun isAvailable(): Boolean = runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)

    fun startListening() = runOnMain {
        if (!isAvailable()) {
            onError(VoiceError.UNAVAILABLE)
            return@runOnMain
        }
        releaseNow()
        transcript = ""
        heardSpeech = false
        delivered = false
        val created = runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
        if (created == null) {
            onError(VoiceError.UNAVAILABLE)
            return@runOnMain
        }
        recognizer = created
        created.setRecognitionListener(listener)
        runCatching { created.startListening(recognizerIntent()) }.onFailure {
            Log.w(TAG, "startListening failed", it)
            releaseNow()
            onError(VoiceError.OTHER)
        }
    }

    /** The person tapped done: ask for the final words and keep the session until they arrive. */
    fun finish() = runOnMain {
        val r = recognizer ?: return@runOnMain
        runCatching { r.stopListening() }
        // Some OEM engines never call onResults after a manual stop; commit what was heard.
        scheduleFallbackCommit(900L)
    }

    /** Throw the session away with no result (dismissed, or an edit instead of a send). */
    fun cancel() = runOnMain {
        delivered = true
        runCatching { recognizer?.cancel() }
        releaseNow()
        onRmsChanged(0f)
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = this@CosmicSpeechRecognizer.onReady()
        override fun onBeginningOfSpeech() { heardSpeech = true }

        override fun onRmsChanged(rmsdB: Float) {
            // Typical range is about -2 dB to 10 dB.
            this@CosmicSpeechRecognizer.onRmsChanged(((rmsdB + 2f) / 12f).coerceIn(0f, 1f))
        }

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {
            this@CosmicSpeechRecognizer.onRmsChanged(0f)
            scheduleFallbackCommit(1200L)
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()?.trim().orEmpty()
            if (partial.isNotBlank()) {
                transcript = partial
                onPartialResult(partial)
            }
        }

        override fun onResults(results: Bundle?) {
            val best = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()?.trim().orEmpty().ifBlank { transcript }
            deliver(best)
        }

        override fun onError(error: Int) {
            this@CosmicSpeechRecognizer.onRmsChanged(0f)
            // Words already heard are a result, whatever the engine says afterwards.
            if (transcript.isNotBlank()) {
                deliver(transcript)
                return
            }
            if (delivered) return
            delivered = true
            releaseNow()
            this@CosmicSpeechRecognizer.onError(
                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> VoiceError.NO_SPEECH
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> VoiceError.PERMISSION
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                    SpeechRecognizer.ERROR_SERVER -> VoiceError.NETWORK
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> VoiceError.BUSY
                    else -> VoiceError.OTHER
                }
            )
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    private fun deliver(text: String) {
        if (delivered) return
        delivered = true
        releaseNow()
        onRmsChanged(0f)
        if (text.isNotBlank()) onFinalResult(text.trim()) else onError(VoiceError.NO_SPEECH)
    }

    private fun scheduleFallbackCommit(delayMs: Long) {
        fallbackCommit?.let(main::removeCallbacks)
        fallbackCommit = Runnable { if (!delivered && (transcript.isNotBlank() || heardSpeech)) deliver(transcript) }
            .also { main.postDelayed(it, delayMs) }
    }

    private fun releaseNow() {
        fallbackCommit?.let(main::removeCallbacks)
        fallbackCommit = null
        recognizer?.let { r -> runCatching { r.destroy() } }
        recognizer = null
    }

    private fun recognizerIntent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        // Let a person pause mid-question without being cut off.
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
    }

    private inline fun runOnMain(crossinline block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post { block() }
    }

    companion object {
        private const val TAG = "CosmicSpeechRecognizer"

        /** The system voice dialog (Google), for phones whose speech service the app can't bind. */
        fun systemDialogIntent(prompt: String): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
        }
    }
}
