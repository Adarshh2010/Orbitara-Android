package com.orbitara.astrology.utils

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

// ═══════════════════════════════════════════════════════════
//  iOS-style Haptic Feedback Utility
// ═══════════════════════════════════════════════════════════

enum class HapticFeedbackType {
    Light, Medium, Heavy, Success, Warning, Error, Selection, CelestialResonance, HarmonicPulse
}

class CosmicHapticManager(private val context: Context) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
        vibratorManager.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    }

    fun play(type: HapticFeedbackType) {
        if (vibrator == null || !vibrator.hasVibrator()) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val predefined = when (type) {
                HapticFeedbackType.Selection -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
                HapticFeedbackType.Light -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
                HapticFeedbackType.Heavy -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)
                else -> null
            }
            if (predefined != null) {
                try {
                    vibrator.vibrate(predefined)
                    return
                } catch (_: Exception) {}
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val effect = when (type) {
                HapticFeedbackType.Light -> VibrationEffect.createOneShot(12L, VibrationEffect.DEFAULT_AMPLITUDE)
                HapticFeedbackType.Medium -> VibrationEffect.createOneShot(25L, VibrationEffect.DEFAULT_AMPLITUDE)
                HapticFeedbackType.Heavy -> VibrationEffect.createOneShot(45L, VibrationEffect.DEFAULT_AMPLITUDE)
                HapticFeedbackType.Success -> VibrationEffect.createWaveform(longArrayOf(0, 20, 60, 35), intArrayOf(0, 120, 0, 200), -1)
                HapticFeedbackType.Warning -> VibrationEffect.createWaveform(longArrayOf(0, 30, 40, 30), intArrayOf(0, 150, 0, 180), -1)
                HapticFeedbackType.Error -> VibrationEffect.createWaveform(longArrayOf(0, 40, 50, 60), intArrayOf(0, 200, 0, 255), -1)
                HapticFeedbackType.Selection -> VibrationEffect.createOneShot(8L, 90)
                HapticFeedbackType.CelestialResonance -> VibrationEffect.createWaveform(
                    longArrayOf(0, 18, 50, 30, 60, 45),
                    intArrayOf(0, 70, 0, 140, 0, 220),
                    -1
                )
                HapticFeedbackType.HarmonicPulse -> VibrationEffect.createWaveform(
                    longArrayOf(0, 15, 45, 25),
                    intArrayOf(0, 90, 0, 160),
                    -1
                )
            }
            vibrator.vibrate(effect)
        } else {
            // Fallback for older devices
            @Suppress("DEPRECATION")
            val duration = when (type) {
                HapticFeedbackType.Light, HapticFeedbackType.Selection -> 10L
                HapticFeedbackType.Medium -> 20L
                HapticFeedbackType.Heavy -> 30L
                HapticFeedbackType.Success, HapticFeedbackType.HarmonicPulse -> 40L
                HapticFeedbackType.Warning, HapticFeedbackType.Error -> 50L
                HapticFeedbackType.CelestialResonance -> 80L
            }
            @Suppress("DEPRECATION")
            vibrator.vibrate(duration)
        }
    }
}

@Composable
fun rememberHapticFeedback(): CosmicHapticManager {
    val context = LocalContext.current
    return remember(context) { CosmicHapticManager(context) }
}
