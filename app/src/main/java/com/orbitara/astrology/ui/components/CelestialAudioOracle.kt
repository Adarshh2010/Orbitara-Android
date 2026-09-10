package com.orbitara.astrology.ui.components

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.AccentIvory
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import java.util.Locale

/**
 * Native Text-to-Speech Celestial Audio Oracle.
 *
 * Provides serene, meditative spoken audio for Orba prophecy readings and daily horoscopes,
 * elevating Orbitara to the level of guided mindfulness audio apps (CHANI, Headspace).
 */
object CelestialAudioOracle {
    private var tts: TextToSpeech? = null
    private var isInitialized = false

    var isSpeaking = mutableStateOf(false)
    var currentUtteranceId = mutableStateOf<String?>(null)

    fun initialize(context: Context) {
        if (tts != null) return
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.let { engine ->
                    engine.language = Locale.ENGLISH
                    engine.setPitch(0.92f) // Meditative, warm resonance
                    engine.setSpeechRate(0.86f) // Serene, unhurried cadence
                    val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            mainHandler.post {
                                isSpeaking.value = true
                            }
                        }
                        override fun onDone(utteranceId: String?) {
                            mainHandler.post {
                                isSpeaking.value = false
                                currentUtteranceId.value = null
                            }
                        }
                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            mainHandler.post {
                                isSpeaking.value = false
                                currentUtteranceId.value = null
                            }
                        }
                    })
                    isInitialized = true
                }
            }
        }
    }

    fun speak(text: String, id: String = "oracle_speech") {
        if (tts == null) return
        if (isSpeaking.value && currentUtteranceId.value == id) {
            stop()
            return
        }
        stop()
        currentUtteranceId.value = id
        // Sanitize LLM meta-prompts and clean markdown artifacts for fluid spoken audio
        val sanitized = com.orbitara.astrology.data.DailyHoroscopeRepository.sanitizeText(text)
        val spokenText = sanitized
            .replace(Regex("[#*_`\\[\\]()]"), "")
            .replace("✦", "")
            .replace("—", ", ")
            .trim()

        tts?.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, id)
        isSpeaking.value = true
    }

    fun stop() {
        tts?.stop()
        isSpeaking.value = false
        currentUtteranceId.value = null
    }
}

/**
 * Elegant interactive voice pill with living Canvas audio waveform.
 */
@Composable
fun CelestialVoiceButton(
    textToSpeak: String,
    utteranceId: String,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp
) {
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()

    LaunchedEffect(Unit) {
        CelestialAudioOracle.initialize(context)
    }

    DisposableEffect(Unit) {
        onDispose {
            if (CelestialAudioOracle.currentUtteranceId.value == utteranceId) {
                CelestialAudioOracle.stop()
            }
        }
    }

    val isCurrentlySpeaking = CelestialAudioOracle.isSpeaking.value &&
            CelestialAudioOracle.currentUtteranceId.value == utteranceId

    val infiniteTransition = rememberInfiniteTransition(label = "VoiceWaveform")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "WavePhase"
    )

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (isCurrentlySpeaking) AccentGold.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f))
            .clickable {
                haptic.play(HapticFeedbackType.Medium)
                if (isCurrentlySpeaking) {
                    CelestialAudioOracle.stop()
                } else {
                    CelestialAudioOracle.speak(textToSpeak, utteranceId)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (isCurrentlySpeaking) {
            // Living 4-Bar Audio Waveform
            Canvas(modifier = Modifier.size(size * 0.55f)) {
                val w = this.size.width
                val h = this.size.height
                val barCount = 4
                val spacing = w / (barCount + 1)

                for (i in 0 until barCount) {
                    val x = spacing * (i + 1)
                    val waveFactor = kotlin.math.sin(wavePhase.toDouble() + (i * 1.3)).toFloat()
                    val barHeight = ((waveFactor * 0.35f) + 0.65f) * (h * 0.85f)
                    val yTop = (h - barHeight) / 2f
                    val yBottom = yTop + barHeight

                    drawLine(
                        color = AccentGold,
                        start = Offset(x, yTop),
                        end = Offset(x, yBottom),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        } else {
            Icon(
                imageVector = Icons.Rounded.VolumeUp,
                contentDescription = "Listen to this reading",
                tint = AccentGold.copy(alpha = 0.85f),
                modifier = Modifier.size(size * 0.55f)
            )
        }
    }
}
