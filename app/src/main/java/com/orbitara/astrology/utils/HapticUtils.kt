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
    Light, Medium, Heavy, Success, Warning, Error, Selection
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
            val effect = when (type) {
                HapticFeedbackType.Light -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
                HapticFeedbackType.Medium -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
                HapticFeedbackType.Heavy -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)
                HapticFeedbackType.Success -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK) // Fallback for success
                HapticFeedbackType.Warning -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK)
                HapticFeedbackType.Error -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK)
                HapticFeedbackType.Selection -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
            }
            vibrator.vibrate(effect)
        } else {
            // Fallback for older devices
            @Suppress("DEPRECATION")
            val duration = when (type) {
                HapticFeedbackType.Light, HapticFeedbackType.Selection -> 10L
                HapticFeedbackType.Medium -> 20L
                HapticFeedbackType.Heavy -> 30L
                HapticFeedbackType.Success -> 40L
                HapticFeedbackType.Warning, HapticFeedbackType.Error -> 50L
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
