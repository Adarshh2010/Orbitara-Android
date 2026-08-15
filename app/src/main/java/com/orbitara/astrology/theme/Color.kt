package com.orbitara.astrology.theme

import androidx.compose.ui.graphics.Color

// ═══════════════════════════════════════════════════════════
//  Orbitara iOS-Inspired Color System
//  Based on Apple HIG Dark Mode + Liquid Glass
// ═══════════════════════════════════════════════════════════

// ── System Backgrounds (iOS Dark Mode) ──
val SystemBlack = Color(0xFF000000)
val SystemDarkBackground = Color(0xFF0C0C0E)
val SystemDarkElevated = Color(0xFF1C1C1E)
val SystemDarkGrouped = Color(0xFF2C2C2E)
val SystemDarkTertiary = Color(0xFF3A3A3C)

// ── Glass Materials (Liquid Glass aesthetic) ──
val GlassThin = Color(0x1AFFFFFF)       // Ultra-thin frosted overlay
val GlassRegular = Color(0x33FFFFFF)    // Standard frosted panel
val GlassThick = Color(0x4DFFFFFF)      // Prominent frosted card
val GlassUltraThin = Color(0x0DFFFFFF)  // Subtle hint of glass

// ── Primary Accents ──
val AccentIvory = Color(0xFFF5E6D3)
val AccentIvoryMuted = Color(0xFFD4C4B0)
val AccentBlue = Color(0xFF6E8EF0)
val AccentBlueMuted = Color(0xFF4A6AD0)
val AccentIndigo = Color(0xFF5E5CE6)     // iOS system indigo
val AccentTeal = Color(0xFF64D2FF)       // iOS system teal
val AccentMint = Color(0xFF63E6BE)       // Fresh mint accent
val AccentOrange = Color(0xFFFF9F0A)     // iOS system orange
val AccentPurple = Color(0xFFA259FF)     // Deep mystical purple

// ── Text Colors (iOS Label Hierarchy) ──
val LabelPrimary = Color(0xFFFFFFFF)
val LabelSecondary = Color(0xFF8E8E93)
val LabelTertiary = Color(0xFF636366)
val LabelQuaternary = Color(0xFF48484A)

// ── Surface/Card Colors ──
val CardBackground = Color(0xFF1C1C1E)
val CardBackgroundElevated = Color(0xFF2C2C2E)
val CardBackgroundSubtle = Color(0xFF161618)

// ── Separator & Fill (iOS System) ──
val SeparatorColor = Color(0xFF38383A)
val SeparatorOpaque = Color(0xFF545456)
val SystemFill = Color(0x29787880)
val TertiaryFill = Color(0x1E767680)

// ── Semantic Colors (iOS System) ──
val SuccessGreen = Color(0xFF30D158)
val DestructiveRed = Color(0xFFFF453A)
val WarningYellow = Color(0xFFFFD60A)
val InfoBlue = Color(0xFF0A84FF)
val ErrorRed = Color(0xFFFF453A)

// ── Energy Ring Colors (Apple Fitness inspired) ──
val EnergyLove = Color(0xFFFF375F)       // Red — Love/Heart
val EnergyMind = Color(0xFF30D158)       // Green — Mind/Growth
val EnergyCareer = Color(0xFF5AC8FA)     // Blue — Career/Sky

// ── Gradient Tones ──
val GradientDarkTop = Color(0xFF0C0C0E)
val GradientDarkBottom = Color(0xFF111118)

// ── Extended Colors ──
/**
 * Brand gold, taken from the Orbitara guideline sheet (`brand/orbitara-*-gold.svg`).
 *
 * The app previously used `#D4A855`, a warmer, more saturated gold that was close enough
 * to pass unnoticed on a single screen and obviously wrong beside the real mark. The
 * guideline sheet is the source of truth, so the code moved rather than the brand.
 */
val StardustGold = Color(0xFFC6A76A)

/** Alias, not a copy — two literals for one brand colour is how they drift apart. */
val AccentGold = StardustGold
val SystemDarkSecondary = Color(0xFF1C1C1E)
val DeepSpace = Color(0xFF0A0A12)
val BackgroundDark = Color(0xFF0C0C0E)

// ═══════════════════════════════════════════════════════════
//  iOS Light Mode
//
//  The app was dark-only, enforced. That is a defensible brand choice for an astrology
//  product and an indefensible one for an app people open at 8am — the morning slot is
//  the busiest of the five daily notifications, which means the highest-traffic session
//  of the day happened on a black screen in daylight. Every competitor that ships a light
//  theme wins that session by default.
//
//  These are Apple's actual light-mode system values, not inverted dark ones. Inverting a
//  dark palette produces grey-on-grey text and washed accents; the light hierarchy has its
//  own contrast ratios, and label opacity in light mode is carried by alpha over black
//  rather than by discrete greys.
// ═══════════════════════════════════════════════════════════

// ── System Backgrounds (iOS Light Mode) ──
val SystemLightBackground = Color(0xFFF2F2F7)   // iOS systemGroupedBackground
val SystemLightElevated = Color(0xFFFFFFFF)     // Cards, sheets
val SystemLightGrouped = Color(0xFFFFFFFF)      // Grouped list rows
val SystemLightTertiary = Color(0xFFE5E5EA)     // Inset fills

// ── Text Colors (iOS Light Label Hierarchy) ──
// Apple defines these as black at descending alpha, which is why they sit correctly on
// any background tint rather than only on one specific grey.
val LabelPrimaryLight = Color(0xFF000000)
val LabelSecondaryLight = Color(0x993C3C43)     // 60% — iOS secondaryLabel
val LabelTertiaryLight = Color(0x4D3C3C43)      // 30% — iOS tertiaryLabel
val LabelQuaternaryLight = Color(0x2E3C3C43)    // 18% — iOS quaternaryLabel

// ── Separator & Fill (iOS Light System) ──
val SeparatorLight = Color(0x493C3C43)          // iOS separator
val SeparatorOpaqueLight = Color(0xFFC6C6C8)    // iOS opaqueSeparator
val SystemFillLight = Color(0x33787880)
val TertiaryFillLight = Color(0x1F767680)

// ── Accents tuned for light backgrounds ──
// The dark-mode accents are chosen for luminance against near-black and fail contrast on
// white: AccentBlue #6E8EF0 on white is roughly 2.9:1, below the 4.5:1 text minimum. These
// are the same hues pulled down in luminance until they pass.
val AccentBlueLight = Color(0xFF3A5CCC)
val AccentGoldLight = Color(0xFF8F7434)
val AccentPurpleLight = Color(0xFF7038C8)
val SuccessGreenLight = Color(0xFF248A3D)
val DestructiveRedLight = Color(0xFFD70015)

// ── Glass materials over a light background ──
// Black at low alpha rather than white: white-on-white glass is invisible, which is why a
// naive port of a glassmorphic dark theme to light mode loses every card edge.
val GlassThinLight = Color(0x0D000000)
val GlassRegularLight = Color(0x14000000)
val GlassThickLight = Color(0x1F000000)
val GlassUltraThinLight = Color(0x08000000)

// ── iOS-style Corner Radii (constants for consistency) ──
object CosmicRadius {
    const val Small = 8      // Chips, tags
    const val Medium = 12    // Buttons, inputs
    const val Large = 16     // Cards
    const val XLarge = 20    // Featured cards
    const val Full = 50      // Pill buttons
}

// ── iOS-style Spacing (8pt grid) ──
object CosmicSpacing {
    const val XXSmall = 4
    const val XSmall = 8
    const val Small = 12
    const val Medium = 16
    const val Large = 20
    const val XLarge = 24
    const val XXLarge = 32
    const val Section = 40
}

// ── Elevation (iOS-style shadow depths) ──
object CosmicElevation {
    const val None = 0
    const val Low = 2       // Subtle lift
    const val Medium = 4    // Card hover
    const val High = 8      // Modals, dialogs
    const val XHigh = 12    // Floating action buttons
}

// ── Animation Durations (iOS standard timing) ──
object CosmicDuration {
    const val Instant = 100     // Immediate feedback
    const val Fast = 200        // Quick transitions
    const val Normal = 300      // Standard UI animations
    const val Slow = 500        // Emphasis animations
    const val Glacial = 800     // Heavy content loads
}

// ── Icon Sizes (iOS standard) ──
object CosmicIconSize {
    const val XXSmall = 12   // Inline badges
    const val XSmall = 16    // List item icons
    const val Small = 20     // Toolbar icons
    const val Medium = 24    // Primary actions
    const val Large = 32     // Featured icons
    const val XLarge = 48    // Hero icons
}

// ── Alpha Values (iOS opacity hierarchy) ──
object CosmicAlpha {
    const val Disabled = 0.3f
    const val Muted = 0.5f
    const val Secondary = 0.7f
    const val Primary = 1.0f
}
