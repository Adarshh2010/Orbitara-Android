package com.orbitara.astrology.theme

import androidx.annotation.RawRes
import androidx.compose.ui.graphics.Color
import com.orbitara.astrology.R

/**
 * Orbitara Environmental Video Registry.
 *
 * Each preset defines the video source, default contrast scrim overlay, and intended UX role.
 * Video in Orbitara is treated strictly as living environmental material (not media players).
 */
object CosmicVideo {
    /**
     * Earth terminator shadow with rising dawn sun flare against stars.
     * UX Role: Home Screen / Today's Sky / Daily Celestial Greeting.
     */
    @RawRes val EARTH_DAWN = R.raw.bg_earth_dawn
    val EARTH_DAWN_SCRIM = Color(0xB805050A)

    /**
     * Interstellar golden Milky Way nebula with floating stardust.
     * UX Role: Ask Screen / Cosmic Oracle / Ancient Consultation Sanctuary.
     */
    @RawRes val GALAXY_GOLD = R.raw.bg_galaxy_gold
    val GALAXY_GOLD_SCRIM = Color(0xC006040C)

    /**
     * Deep cyan/indigo nebula cosmos with orbiting moons & horizon.
     * UX Role: Cosmic Tarot & Deep Arcana Spreads.
     */
    @RawRes val COSMIC_DEEP = R.raw.bg_cosmic_deep
    val COSMIC_DEEP_SCRIM = Color(0xC007040E)

    /**
     * Pure black space with serene moon and drifting nocturnal clouds.
     * UX Role: VOID / ORBA Meditation & Thought Dissolution.
     */
    @RawRes val MOON_VOID = R.raw.bg_moon_void
    val MOON_VOID_SCRIM = Color(0x99030206)

    /**
     * 3D Blue Earth globe in deep space.
     * UX Role: Onboarding / Welcome / Celestial Coordinate Discovery.
     */
    @RawRes val EARTH_GLOBE = R.raw.bg_earth_globe
    val EARTH_GLOBE_SCRIM = Color(0xB805050A)

    /**
     * Solar eclipse corona flare and prominence.
     * UX Role: Natal Chart Unlock / Pro Paywall / Synastry Celestial Peak.
     */
    @RawRes val SOLAR_ECLIPSE = R.raw.bg_solar_eclipse
    val SOLAR_ECLIPSE_SCRIM = Color(0xB0060309)
}
