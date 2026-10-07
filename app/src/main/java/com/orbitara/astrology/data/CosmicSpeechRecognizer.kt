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
import okhttp3.Request
import java.util.Locale

/**
 * Celestial Speech-to-Text Engine for Orbitara.
 *
 * Supports:
 * 1. Native on-device SpeechRecognizer with live RMS decibel streaming to power
 *    fluid celestial soundwave animations.
 * (The Google Cloud Speech REST fallback was removed: it shipped a billable API key in the
 * APK and had no callers. On-device recognition is the only path.)
 */
class CosmicSpeechRecognizer(
    private val context: Context,
    private val onRmsChanged: (Float) -> Unit = {},
    private val onPartialResult: (String) -> Unit = {},
    private val onFinalResult: (String) -> Unit = {},
    private val onError: (String) -> Unit = {}
) {
    companion object {
        private const val TAG = "CosmicSpeechRecognizer"
    }

    private var speechRecognizer: SpeechRecognizer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var isListening = false
    private var lastKnownTranscript = ""
    private var endOfSpeechRunnable: Runnable? = null

    /**
     * Start listening to the user's voice with real-time decibel updates.
     */
    fun startListening() {
        mainHandler.post {
            try {
                if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                    onError("Voice recognition service is not available on this device.")
                    return@post
                }

                stopListening() // Cleanup any previous session
                lastKnownTranscript = ""

                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                    setRecognitionListener(object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) {
                            isListening = true
                        }

                        override fun onBeginningOfSpeech() {
                            isListening = true
                        }

                        override fun onRmsChanged(rmsdB: Float) {
                            // rmsdB typically ranges from -2dB to 10dB; normalize to 0.0 .. 1.0
                            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1f)
                            onRmsChanged(normalized)
                        }

                        override fun onBufferReceived(buffer: ByteArray?) {}

                        override fun onEndOfSpeech() {
                            isListening = false
                            onRmsChanged(0f)
                            // Android detected end of speech (user finished speaking).
                            // Set safety commit runnable in case onResults hangs on OEM engines.
                            endOfSpeechRunnable?.let { mainHandler.removeCallbacks(it) }
                            endOfSpeechRunnable = Runnable {
                                if (lastKnownTranscript.isNotBlank()) {
                                    Log.d(TAG, "Silence commit triggered with: $lastKnownTranscript")
                                    onFinalResult(lastKnownTranscript)
                                }
                            }.also {
                                mainHandler.postDelayed(it, 1000L)
                            }
                        }

                        override fun onError(error: Int) {
                            endOfSpeechRunnable?.let { mainHandler.removeCallbacks(it) }
                            isListening = false
                            onRmsChanged(0f)

                            // If we already captured spoken text and recognizer timed out, commit it!
                            if (lastKnownTranscript.isNotBlank() && 
                                (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
                            ) {
                                Log.d(TAG, "Graceful speech recovery from error $error with transcript: $lastKnownTranscript")
                                onFinalResult(lastKnownTranscript)
                                return
                            }

                            val message = when (error) {
                                SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
                                SpeechRecognizer.ERROR_CLIENT -> "Client recognition error"
                                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required"
                                SpeechRecognizer.ERROR_NETWORK -> "Network error during speech recognition"
                                SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network timeout"
                                SpeechRecognizer.ERROR_NO_MATCH -> "No speech detected"
                                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Voice recognizer is busy"
                                SpeechRecognizer.ERROR_SERVER -> "Server recognition error"
                                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard"
                                else -> "Speech recognition encountered an issue ($error)"
                            }
                            Log.w(TAG, "SpeechRecognizer error: $error ($message)")
                            onError(message)
                        }

                        override fun onResults(results: Bundle?) {
                            endOfSpeechRunnable?.let { mainHandler.removeCallbacks(it) }
                            isListening = false
                            onRmsChanged(0f)
                            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            val bestTranscript = matches?.firstOrNull()?.trim().orEmpty().ifBlank { lastKnownTranscript.trim() }
                            if (bestTranscript.isNotBlank()) {
                                lastKnownTranscript = bestTranscript
                                onFinalResult(bestTranscript)
                            } else {
                                onError("No speech detected. Please speak clearly.")
                            }
                        }

                        override fun onPartialResults(partialResults: Bundle?) {
                            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            val partial = matches?.firstOrNull()?.trim().orEmpty()
                            if (partial.isNotBlank()) {
                                lastKnownTranscript = partial
                                onPartialResult(partial)
                            }
                        }

                        override fun onEvent(eventType: Int, params: Bundle?) {}
                    })
                }

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
                    // High-accuracy silence detection mimicking Google Search / Gemini / Siri:
                    // 1500ms after user stops speaking completes recognition automatically without mid-sentence cutoff
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1500L)
                }

                speechRecognizer?.startListening(intent)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start speech recognition", e)
                onError("Could not start voice recognition: ${e.localizedMessage}")
            }
        }
    }

    /**
     * Stop listening and trigger final transcription.
     */
    fun stopListening() {
        mainHandler.post {
            try {
                endOfSpeechRunnable?.let { mainHandler.removeCallbacks(it) }
                endOfSpeechRunnable = null
                if (isListening) {
                    speechRecognizer?.stopListening()
                }
                speechRecognizer?.destroy()
                speechRecognizer = null
                isListening = false
                onRmsChanged(0f)
            } catch (e: Exception) {
                Log.w(TAG, "Error stopping speech recognizer", e)
            }
        }
    }

    /**
     * Cancel ongoing recognition without delivering results.
     */
    fun cancel() {
        mainHandler.post {
            try {
                endOfSpeechRunnable?.let { mainHandler.removeCallbacks(it) }
                endOfSpeechRunnable = null
                lastKnownTranscript = ""
                speechRecognizer?.cancel()
                speechRecognizer?.destroy()
                speechRecognizer = null
                isListening = false
                onRmsChanged(0f)
            } catch (e: Exception) {
                Log.w(TAG, "Error cancelling speech recognizer", e)
            }
        }
    }
}
