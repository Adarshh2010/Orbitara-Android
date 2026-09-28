package com.orbitara.astrology.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate

/**
 * The shared background for every screen that is not a main tab (sign-in, the Void, Sound
 * Sanctuary, tarot, testimonials, the launch sequence and a few onboarding fallbacks).
 *
 * This used to be 42 random stars, a nebula, meteors and a gyroscope parallax: the look of
 * most generated apps. It is now the engraved sky (see [EngravedSky]): real stars around a
 * real constellation, Orion unless the screen names another, with its Hevelius figure.
 *
 * The old parameters are kept so existing call sites compile; the random-sky ones no longer
 * do anything.
 */
@Composable
fun StarfieldBackground(
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") showBackgroundGradient: Boolean = false,
    @Suppress("UNUSED_PARAMETER") starCount: Int = 42,
    @Suppress("UNUSED_PARAMETER") showNebula: Boolean = true,
    @Suppress("UNUSED_PARAMETER") showMeteors: Boolean = true,
    plate: SkyPlate = SkyPlate.ORION,
    placement: SkyPlacement = SkyPlacement.Center,
    intensity: Float = 0.85f,
) {
    // Inside onboarding one shared CelestialEnvironment draws the sky behind every step.
    if (com.orbitara.astrology.ui.onboarding.cinematic.LocalCinematicOnboarding.current) return
    EngravedSky(
        plate = plate,
        modifier = modifier,
        placement = placement,
        intensity = intensity,
    )
}
