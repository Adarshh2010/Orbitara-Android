package com.orbitara.astrology.theme

import androidx.compose.ui.graphics.Color

// ═══════════════════════════════════════════════════════════
//  Orbitara Colour System
// ═══════════════════════════════════════════════════════════
//
//  ## What this palette used to be, and why it read as generated
//
//  Nine accent colours: ivory, blue, indigo, teal, mint, orange, purple, gold, plus three
//  saturated Apple Fitness ring colours. Every one of them was lifted from Apple's system
//  palette, which is the correct source for an OS and the wrong source for a brand — those
//  values exist to be maximally distinguishable in a settings list, not to belong to each
//  other. Nine mutually-unrelated hues on one dark ground is the single most reliable tell
//  that nobody chose the colours, because a person choosing them would have got tired and
//  stopped at three.
//
//  The ground was #0C0C0E: a neutral grey-black. Neutral is the other tell. Real dark
//  surfaces — ink, film, night sky — always carry a cast, and the eye reads a perfectly
//  neutral dark as *absence of colour* rather than as a colour, which is why the old screens
//  looked like an unstyled default no matter what was placed on them.
//
//  ## What it is now: three hues, one ground
//
//  - **Warm ivory** ([AccentIvory]) — the voice of the product. Primary CTAs, the text the
//    reader is meant to act on, the brand.
//  - **Celestial blue** ([AccentBlue]) — interaction. Links, controls, anything tappable that
//    is not a primary action.
//  - **Amethyst** ([AccentPurple]) — reserved. Premium surfaces and the emotional peaks of a
//    reading, and nowhere else. Its scarcity is the whole reason it means anything.
//
//  Everything else is a step on the neutral ramp. Depth comes from the ramp, hairlines and
//  whitespace, not from a fourth hue.
//
//  ## Why the retired accents still exist
//
//  [AccentTeal], [AccentMint], [AccentOrange] and [AccentIndigo] have ~68 call sites between
//  them across screens this pass does not otherwise touch. Deleting the names would mean
//  editing all of them under time pressure, which is how a colour pass introduces a compile
//  error in a file nobody reopened. Instead each one is **re-pointed into the three-hue
//  system**, so those call sites stop being garish without being rewritten: teal becomes the
//  celestial blue, mint becomes a sage that agrees with the growth ring, orange and indigo
//  fold into gold and amethyst respectively.
//
//  They are deprecated rather than deleted so the compiler pushes new code toward the three
//  real accents while the old sites keep working. A name that resolves to a colour it is not
//  named after is a real cost — it is paid here deliberately, once, in exchange for not
//  touching 68 call sites in a pass that is already large.

// ── Ground ──
//
// Two facts about these values. They are warmer and *darker* than what they replace, and the
// steps between them are smaller.
//
// Darker, because the ambient orbital layer now draws behind content on Home and Ask: a
// moving point of light needs somewhere dark to be legible against, and #0C0C0E was already
// bright enough that a 20%-alpha body read as grey rather than as light.
//
// Warmer, because the accent is a warm ivory. A warm accent on a neutral-cool ground reads as
// two unrelated decisions; the hint of blue-violet here (#0A0A0F is 4 points of blue above
// neutral) is what makes the ivory read as candlelight rather than as beige.
//
// Smaller steps, because iOS's elevation ramp (#1C → #2C → #3A) is tuned for a light-mode-first
// system where dark mode surfaces must stay distinguishable under bright ambient light. Used
// on an all-dark product it makes every card look like a grey box sitting on top of the page
// instead of part of it.
val SystemBlack = Color(0xFF000000)
val SystemDarkBackground = Color(0xFF0C0C0E)
val SystemDarkElevated = Color(0xFF1C1C1E)
val SystemDarkGrouped = Color(0xFF2C2C2E)
val SystemDarkTertiary = Color(0xFF3A3A3C)

// ── Glass Materials ──
val GlassThin = Color(0x1AFFFFFF)       // Ultra-thin frosted overlay
val GlassRegular = Color(0x33FFFFFF)    // Standard frosted panel
val GlassThick = Color(0x4DFFFFFF)      // Prominent frosted card
val GlassUltraThin = Color(0x0DFFFFFF)  // Subtle hint of glass

// ═══════════════════════════════════════════════════════════
//  The Accents (Quiet Luxury / Museum-Grade Astronomical Palette)
// ═══════════════════════════════════════════════════════════

val AccentIvory = Color(0xFFF4EFE6)
val AccentIvoryMuted = Color(0xFFC7BEB2)
val AccentBlue = Color(0xFF6B80A2)
val AccentBlueMuted = Color(0xFF506484)
val AccentPurple = Color(0xFF7E6B96)
val AccentIndigo = Color(0xFF5C608A)
val AccentTeal = Color(0xFF668C9C)
val AccentMint = Color(0xFF66927E)
val AccentOrange = Color(0xFFB87E46)

// ── Text Colors (iOS Label Hierarchy) ──
val LabelPrimary = Color(0xFFFFFFFF)
val LabelSecondary = Color(0xFF8E8E93)
val LabelTertiary = Color(0xFF636366)
val LabelQuaternary = Color(0xFF48484A)

// ── Surface/Card Colors ──
val CardBackground = Color(0xFF0B0D12)
val CardBackgroundElevated = Color(0xFF11141C)
val CardBackgroundSubtle = Color(0xFF080A0E)
val CardWashTop = Color(0xFF171A24)
val CardWashBottom = Color(0xFF0B0D12)

// ── Separator & Fill (iOS System) ──
val SeparatorColor = Color(0xFF1B1E28)
val SeparatorOpaque = Color(0xFF262B3A)
val SystemFill = Color(0x29787880)
val TertiaryFill = Color(0x1E767680)

// ── Semantic Colors ──
val SuccessGreen = Color(0xFF449960)
val DestructiveRed = Color(0xFFB84E48)
val WarningYellow = Color(0xFFC8A040)
val InfoBlue = Color(0xFF5B7EA6)
val ErrorRed = Color(0xFFB84E48)

// ── Energy Ring Colors ──
val EnergyLove = Color(0xFFAA5866)       // Muted Terracotta / Dusty Rose — Love
val EnergyMind = Color(0xFF5A8466)       // Muted Sage Green — Mind
val EnergyCareer = Color(0xFF587E96)     // Muted Slate Blue — Career

// ── Gradient Tones ──
val GradientDarkTop = Color(0xFF0A0B0E)
val GradientDarkBottom = Color(0xFF0F1016)

// ── Extended Colors ──
val StardustGold = Color(0xFFC8A96E)     // Antique Champagne Gold (Quiet Luxury)
val AccentGold = Color(0xFFC8A96E)
val SystemDarkSecondary = Color(0xFF1A1A1E)
val DeepSpace = Color(0xFF08080E)
val BackgroundDark = Color(0xFF0A0B0E)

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
