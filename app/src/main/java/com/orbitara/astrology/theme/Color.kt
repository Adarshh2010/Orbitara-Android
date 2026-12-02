package com.orbitara.astrology.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

// ═══════════════════════════════════════════════════════════
//  Orbitara Quiet Luxury Observatory Colour System
// ═══════════════════════════════════════════════════════════
//
//  ## Dual-Aura Architectural Design
//
//  1. Solar Parchment Codex (Day Mode)
//     - Warm Alabaster Linen ground (#F8F5EE) absorbs harsh light, eliminating blue-light glare.
//     - Obsidian Mineral Ink (#1C1917) provides razor-sharp readability without astigmatic halation.
//     - Antique Champagne Bronze (#9A7B38) and Celestial Twilight Slate (#38567A).
//     - Evokes Renaissance astronomical treatises (Galileo, Kepler) and artisanal luxury.
//
//  2. Celestial Obsidian Sanctuary (Night Mode)
//     - Deep space ground with violet-indigo warmth (#0B0B10) rather than cold pitch black.
//     - Candlelight Warm Ivory (#F5EFE6) replaces blinding white for intimate bedtime reading.
//     - Stardust Champagne Gold (#C8A96E) and Celestial Slate Blue (#6888B0).
//     - Glare-free, OLED battery-efficient, preserving circadian melatonin cycles.

/**
 * Dynamic Observatory Color Palette.
 * Adapts between Solar Parchment (Day / Anti-Glare) and Celestial Obsidian (Night / Starlight).
 */
data class OrbitaraColorPalette(
    val canvas: Color,
    val card: Color,
    val cardElevated: Color,
    val cardInset: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val textQuaternary: Color,
    val accentGold: Color,
    val accentBlue: Color,
    val accentPurple: Color,
    val accentIvory: Color,
    val separator: Color,
    val separatorOpaque: Color,
    val glassThin: Color,
    val glassRegular: Color,
    val glassThick: Color,
    val isDark: Boolean,
) {
    val surfaceElevated: Color get() = card
    val surfaceGrouped: Color get() = cardElevated
    val surfaceTertiary: Color get() = cardInset
}

// ── The Solar Parchment Codex (Daytime / Anti-Glare / Quiet Luxury) ──
val SolarParchmentPalette = OrbitaraColorPalette(
    canvas = Color(0xFFF8F5EE),             // Warm Alabaster Linen (Zero glare)
    card = Color(0xFFFFFFFF),               // Crisp Archival Vellum Card
    cardElevated = Color(0xFFFCFAF7),       // Subtle lift
    cardInset = Color(0xFFF1ECE1),          // Aged Papyrus / Reading receipt basis box
    textPrimary = Color(0xFF1C1917),        // Obsidian Mineral Ink (14.5:1 AAA Pass, zero halation)
    textSecondary = Color(0xFF57534E),      // Warm Umber Slate (5.9:1 AA Pass)
    textMuted = Color(0xFF665E54),          // Small annotations on parchment (6.0:1)
    textQuaternary = Color(0xFFB5ADA0),     // Subtle divider annotation
    accentGold = Color(0xFF7D632F),         // Antique bronze, readable at caption sizes
    accentBlue = Color(0xFF38567A),         // Celestial Twilight Slate (6.4:1 AA Pass)
    accentPurple = Color(0xFF6D5276),       // Imperial Mineral Amethyst
    accentIvory = Color(0xFF1C1917),        // Obsidian Ink in parchment mode
    separator = Color(0xFFD6CEBF),          // Soft, defined parchment border rule
    separatorOpaque = Color(0xFFC8BEAD),    // Crisp archival vellum card edge
    glassThin = Color(0x18000000),
    glassRegular = Color(0x28000000),
    glassThick = Color(0x3D000000),
    isDark = false,
)

// ── The Celestial Obsidian Sanctuary (Nighttime / Glare-Free Starlight) ──
val CelestialObsidianPalette = OrbitaraColorPalette(
    canvas = Color(0xFF09090D),             // Pure Astral Obsidian (Sleek, neutral, zero purple/green/yellow cast)
    card = Color(0xFF131318),               // Elevated Night Slate
    cardElevated = Color(0xFF181820),       // Prominent dark card
    cardInset = Color(0xFF0F0F14),          // Inset coordinate box
    textPrimary = Color(0xFFF5EFE6),        // Candlelight Warm Ivory (16.1:1 AAA Pass, zero glare)
    textSecondary = Color(0xFFB8B0A4),      // Warm moonlit stone, same warmth as the ivory (9.6:1)
    textMuted = Color(0xFF9D968B),          // Warm annotations, readable at caption sizes (7.0:1)
    textQuaternary = Color(0xFF424248),
    accentGold = Color(0xFFC8A96E),         // Stardust Champagne Gold (8.4:1 AAA Pass)
    accentBlue = Color(0xFF6888B0),         // Twilight Slate Blue
    accentPurple = Color(0xFF8A8098),       // Soft Muted Slate
    accentIvory = Color(0xFFF5EFE6),        // Warm Candlelight Ivory
    separator = Color(0xFF1C1C24),          // Whispering hairline divider
    separatorOpaque = Color(0xFF262630),
    glassThin = Color(0x10FFFFFF),
    glassRegular = Color(0x1FFFFFFF),
    glassThick = Color(0x35FFFFFF),
    isDark = true,
)

val LocalOrbitaraColors = staticCompositionLocalOf { CelestialObsidianPalette }

// ── Orbitara Design System Accessor ──
object OrbitaraTheme {
    val colors: OrbitaraColorPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalOrbitaraColors.current
}

// ── Static Dark Tokens for non-composable initializations (Theme.kt, etc.) ──
object StaticDarkColors {
    val SystemBlack = Color(0xFF000000)
    val SystemDarkBackground = Color(0xFF09090D)
    val SystemDarkElevated = Color(0xFF131318)
    val SystemDarkGrouped = Color(0xFF181820)
    val SystemDarkTertiary = Color(0xFF1F1F26)
    val LabelPrimary = Color(0xFFF5EFE6)
    val LabelSecondary = Color(0xFFB8B0A4)
    val LabelTertiary = Color(0xFF9D968B)
    val AccentIvory = Color(0xFFF5EFE6)
    val AccentIvoryMuted = Color(0xFFA8A095)
    val AccentBlue = Color(0xFF6888B0)
    val AccentBlueMuted = Color(0xFF4A6584)
    val AccentGold = Color(0xFFC8A96E)
    val AccentPurple = Color(0xFF8A8098)
    val SeparatorColor = Color(0xFF1C1C24)
    val SeparatorOpaque = Color(0xFF262630)
}

val currentPalette: OrbitaraColorPalette
    get() = if (ThemePreferences.isCurrentDark()) CelestialObsidianPalette else SolarParchmentPalette

// ── Top-Level Standard Color Constants (Dynamic to Active Theme across Composables & DrawScope) ──
val SystemBlack = Color(0xFF000000)

val SystemDarkBackground: Color get() = currentPalette.canvas
val SystemDarkElevated: Color get() = currentPalette.card
val SystemDarkGrouped: Color get() = currentPalette.cardElevated
val SystemDarkTertiary: Color get() = currentPalette.cardInset

// ── Glass Materials ──
val GlassThin = Color(0x14FFFFFF)
val GlassRegular = Color(0x26FFFFFF)
val GlassThick = Color(0x40FFFFFF)
val GlassUltraThin = Color(0x0AFFFFFF)

// ── Brand Accents (Natural Premium Cosmic & Quiet Luxury - Dynamic to Active Theme) ──
val AccentIvory: Color get() = currentPalette.accentIvory         // Candlelight ivory in dark mode, Obsidian Ink in solar parchment
val AccentIvoryMuted: Color get() = currentPalette.textMuted
val AccentBlue: Color get() = currentPalette.accentBlue          // Refined celestial slate blue
val AccentBlueMuted = Color(0xFF4A6584)     // Deep twilight slate
val AccentPurple: Color get() = currentPalette.accentPurple        // Muted antique amethyst
val AccentIndigo = Color(0xFF5A688C)        // Refined astral indigo
val AccentTeal = Color(0xFF528A94)          // Muted deep oceanic slate
val AccentMint = Color(0xFF5E8E78)          // Natural muted sage
val AccentOrange = Color(0xFFC87A3E)        // Warm natural ochre

// ── Text Colors (Dynamic Hierarchy based on active theme) ──
val LabelPrimary: Color get() = currentPalette.textPrimary
val LabelSecondary: Color get() = currentPalette.textSecondary
val LabelTertiary: Color get() = currentPalette.textMuted
val LabelQuaternary: Color get() = currentPalette.textQuaternary

// ── Surface/Card Colors (Dynamic to active theme) ──
val CardBackground: Color get() = currentPalette.card
val CardBackgroundElevated: Color get() = currentPalette.cardElevated
val CardBackgroundSubtle: Color get() = currentPalette.cardInset

val CardWashTop: Color get() = currentPalette.cardElevated
val CardWashBottom: Color get() = currentPalette.cardInset

// ── Separator & Fill ──
val SeparatorColor: Color get() = currentPalette.separator
val SeparatorOpaque: Color get() = currentPalette.separatorOpaque

val SystemFill = Color(0x29787880)
val TertiaryFill = Color(0x1E767680)

// ── Semantic Colors (Natural & Grounded) ──
val SuccessGreen = Color(0xFF4D9B66)        // Natural living leaf green
val DestructiveRed = Color(0xFFC85050)      // Warm vermilion
val WarningYellow = Color(0xFFDCA85E)       // Warm solar amber
val InfoBlue = Color(0xFF6888B0)            // Celestial twilight slate
val ErrorRed = Color(0xFFC85050)

// ── Energy Ring Colors (Natural Organic Triplets) ──
val EnergyLove = Color(0xFFC06868)          // Warm Terracotta Rose
val EnergyMind = Color(0xFF5A8466)          // Natural Muted Sage
val EnergyCareer = Color(0xFF5C82A6)        // Celestial Twilight Blue

// ── Gradient Tones ──
val GradientDarkTop: Color get() = currentPalette.canvas
val GradientDarkBottom: Color get() = currentPalette.card

// ── Stardust Gold Accents (Warm Candlelight Luxury - Dynamic) ──
val StardustGold: Color get() = currentPalette.accentGold
val AccentGold: Color get() = currentPalette.accentGold

val SystemDarkSecondary: Color get() = currentPalette.cardElevated
val DeepSpace: Color get() = currentPalette.canvas
val BackgroundDark: Color get() = currentPalette.canvas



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
    const val Medium = 14    // Buttons, inputs
    const val Large = 20     // Cards
    const val XLarge = 24    // Featured cards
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

// ── Animation Durations ──
// Deprecated: use CosmicMotion in Motion.kt as the single source of truth.
// These remain so existing call sites compile, but new code should use CosmicMotion.
@Deprecated("Use CosmicMotion.Instant / Quick / Standard / Deliberate", level = DeprecationLevel.WARNING)
object CosmicDuration {
    const val Micro = 150
    const val Standard = 300
    const val Expressive = 600
    const val Cinematic = 1200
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
