package com.orbitara.astrology.theme

import androidx.annotation.RawRes
import androidx.compose.ui.graphics.Color

import com.orbitara.astrology.R

/**
 * Orbitara Environmental Visual Registry.
 *
 * UX roles and default contrast scrim overlays.
 * Uses bundled high-definition MP4 loops in res/raw.
 */
object CosmicVideo {
    /**
     * Golden nebula stardust theme.
     * UX Role: Ask Screen / Cosmic Oracle / Ancient Consultation Sanctuary.
     */
    @RawRes val GALAXY_GOLD = R.raw.cosmic_nebula_loop
    val GALAXY_GOLD_SCRIM = Color(0xC006040C)

    /**
     * Deep cyan/indigo nebula cosmos theme.
     * UX Role: Cosmic Tarot & Deep Arcana Spreads.
     */
    @RawRes val COSMIC_DEEP = R.raw.cosmic_nebula_loop
    val COSMIC_DEEP_SCRIM = Color(0xC007040E)

    /**
     * Serene starry night-sky and void theme.
     * UX Role: VOID / ORBA Meditation & Thought Dissolution.
     */
    @RawRes val MOON_VOID = R.raw.wellness_sky_loop
    val MOON_VOID_SCRIM = Color(0x99030206)

    /**
     * Solar eclipse corona flare theme.
     * UX Role: Natal Chart Unlock / Pro Paywall / Synastry Celestial Peak.
     */
    @RawRes val SOLAR_ECLIPSE = R.raw.solar_corona_loop
    val SOLAR_ECLIPSE_SCRIM = Color(0xB0060309)
}
