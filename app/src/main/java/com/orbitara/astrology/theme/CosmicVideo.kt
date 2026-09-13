package com.orbitara.astrology.theme

import androidx.annotation.RawRes
import androidx.compose.ui.graphics.Color

/**
 * Orbitara Environmental Visual Registry.
 *
 * UX roles and default contrast scrim overlays.
 * Video files are retired to maintain a lean, high-performance APK footprint,
 * seamlessly falling back to the procedural Starfield motion system.
 */
object CosmicVideo {
    /**
     * Golden nebula stardust theme.
     * UX Role: Ask Screen / Cosmic Oracle / Ancient Consultation Sanctuary.
     */
    @RawRes val GALAXY_GOLD = 0
    val GALAXY_GOLD_SCRIM = Color(0xC006040C)

    /**
     * Deep cyan/indigo nebula cosmos theme.
     * UX Role: Cosmic Tarot & Deep Arcana Spreads.
     */
    @RawRes val COSMIC_DEEP = 0
    val COSMIC_DEEP_SCRIM = Color(0xC007040E)

    /**
     * Serene moon and night void theme.
     * UX Role: VOID / ORBA Meditation & Thought Dissolution.
     */
    @RawRes val MOON_VOID = 0
    val MOON_VOID_SCRIM = Color(0x99030206)

    /**
     * Solar eclipse corona flare theme.
     * UX Role: Natal Chart Unlock / Pro Paywall / Synastry Celestial Peak.
     */
    @RawRes val SOLAR_ECLIPSE = 0
    val SOLAR_ECLIPSE_SCRIM = Color(0xB0060309)
}
