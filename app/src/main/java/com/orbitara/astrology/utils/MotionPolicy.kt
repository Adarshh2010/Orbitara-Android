package com.orbitara.astrology.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf

/** One decision point for motion, media backgrounds, and ambient decoration. */
@Immutable
data class MotionPolicy(
    val reduceMotion: Boolean,
    val allowVideoBackground: Boolean,
    val allowAmbientParticles: Boolean,
    val allowExpressiveMotion: Boolean,
) {
    fun duration(normalMillis: Int): Int = if (reduceMotion) 0 else normalMillis
}

private val DefaultMotionPolicy = MotionPolicy(
    reduceMotion = false,
    allowVideoBackground = true,
    allowAmbientParticles = false,
    allowExpressiveMotion = true,
)

val LocalMotionPolicy: ProvidableCompositionLocal<MotionPolicy> =
    staticCompositionLocalOf { DefaultMotionPolicy }

@Composable
fun rememberMotionPolicy(): MotionPolicy {
    val preferences = LocalMotionPreferences.current
    val tier = LocalDeviceTier.current
    return remember(preferences, tier) {
        MotionPolicy(
            reduceMotion = preferences.reduceMotion,
            allowVideoBackground = preferences.allowAmbientMotion && tier == DeviceCapabilityTier.High,
            allowAmbientParticles = preferences.allowAmbientMotion && tier != DeviceCapabilityTier.Low,
            allowExpressiveMotion = !preferences.reduceMotion && tier != DeviceCapabilityTier.Low,
        )
    }
}
