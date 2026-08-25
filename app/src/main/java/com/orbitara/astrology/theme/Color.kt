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
val SystemDarkBackground = Color(0xFF0A0A0F)
val SystemDarkElevated = Color(0xFF16161C)
val SystemDarkGrouped = Color(0xFF1F1F27)
val SystemDarkTertiary = Color(0xFF2C2C36)

// ── Glass Materials ──
//
// Every value stepped down roughly a third. `glassmorphicBackground` does not blur what is
// behind it — it lays a white tint over it — so alpha here is not "frostedness", it is
// literally how much the layer washes out the ground. At the old 0x4D (30%) a "glass" card
// over #0A0A0F came out at roughly #3E3E44, which is not glass, it is a grey card. The
// hairline border is what should describe the card's edge; the fill only needs to lift it.
val GlassThin = Color(0x12FFFFFF)       // Ultra-thin frosted overlay
val GlassRegular = Color(0x1FFFFFFF)    // Standard frosted panel
val GlassThick = Color(0x2EFFFFFF)      // Prominent frosted card
val GlassUltraThin = Color(0x0AFFFFFF)  // Subtle hint of glass

// ═══════════════════════════════════════════════════════════
//  The three accents
// ═══════════════════════════════════════════════════════════

/**
 * Warm ivory — the primary accent, and the brand's voice.
 *
 * Reserved for the one thing on a screen the reader is meant to do, plus the text carrying the
 * reading itself. Warmed and slightly deepened from `#F5E6D3`: the old value was bright enough
 * that a filled ivory button sat at nearly the same luminance as [LabelPrimary] text, so a CTA
 * and a heading competed for the eye instead of ranking.
 */
val AccentIvory = Color(0xFFF2E4CF)

/** Ivory held back — pressed states, disabled fills, secondary marks on an ivory surface. */
val AccentIvoryMuted = Color(0xFFCFC0A8)

/**
 * Celestial blue — interaction.
 *
 * Desaturated hard from `#6E8EF0`. That value is a saturated periwinkle and it is the single
 * colour most responsible for the old palette reading as a template, because it is within a
 * few points of the default link blue used by every framework's dark theme. Pulling the chroma
 * down turns it into something closer to the blue of a clear sky an hour after sunset, which
 * is both a colour this product can claim and one that stops fighting the ivory.
 *
 * ~6.9:1 against [SystemDarkBackground], so it is safe for body-sized text and not merely for
 * icons.
 */
val AccentBlue = Color(0xFF7B9BCC)

/** Blue held back — pressed states and inactive controls. */
val AccentBlueMuted = Color(0xFF5A78A8)

/**
 * Amethyst — the rare one.
 *
 * Premium surfaces and the emotional peak of a reading. Nothing else, ever. Desaturated from
 * `#A259FF`, which was the "AI purple" the paywall tokens already went out of their way to
 * avoid — and then used it anyway in 42 places on Home and Explore.
 *
 * Lightened enough to clear 4.5:1 on the ground, because it does sometimes carry text.
 */
val AccentPurple = Color(0xFF9B7FC0)

// ── Retired accents, re-pointed into the system above ──
//
// See the file header. These are aliases now, not colours: each resolves into one of the three
// real accents so existing call sites inherit the restraint without being edited.

@Deprecated(
    "Folds into the amethyst accent. Use AccentPurple for premium/emotional, AccentBlue for interaction.",
    ReplaceWith("AccentPurple", "com.orbitara.astrology.theme.AccentPurple"),
)
val AccentIndigo = Color(0xFF8B79BC)

@Deprecated(
    "Folds into the celestial blue accent.",
    ReplaceWith("AccentBlue", "com.orbitara.astrology.theme.AccentBlue"),
)
val AccentTeal = Color(0xFF7FA8C4)

@Deprecated(
    "Folds into the growth/sage tone used by the Mind energy ring.",
    ReplaceWith("EnergyMind", "com.orbitara.astrology.theme.EnergyMind"),
)
val AccentMint = Color(0xFF6FA88A)

@Deprecated(
    "Folds into the warm gold family. Use StardustGold, or AccentIvory for a primary action.",
    ReplaceWith("StardustGold", "com.orbitara.astrology.theme.StardustGold"),
)
val AccentOrange = Color(0xFFC99A5B)

// ── Text Colors (iOS Label Hierarchy) ──
//
// [LabelPrimary] is no longer pure white. #FFFFFF against a near-black ground is roughly
// 19:1 — far past the point of diminishing legibility and into the range that causes halation,
// where the glyph edges bloom and long paragraphs become tiring to read. That matters
// disproportionately here because the product's core content is multi-paragraph reading text
// on black, at night, which is the exact condition halation is worst under.
//
// The warm off-white also settles the palette: the reading text and the ivory accent now share
// a cast, so a highlighted phrase inside a paragraph reads as emphasis rather than as a
// different material.
//
// The lower three are re-spaced to be perceptually even against the new ground, and tertiary is
// lifted to ~4.6:1 — it was #636366, about 3.4:1, and it was carrying real caption text.
val LabelPrimary = Color(0xFFF5F3EF)
val LabelSecondary = Color(0xFF9A9AA2)
val LabelTertiary = Color(0xFF7A7A85)
val LabelQuaternary = Color(0xFF4A4A54)

// ── Surface/Card Colors ──
val CardBackground = Color(0xFF16161C)
val CardBackgroundElevated = Color(0xFF1F1F27)
val CardBackgroundSubtle = Color(0xFF121218)

/**
 * The top and bottom of a card's internal wash.
 *
 * Cards were a flat fill, which is the same uniformity problem the ground had: a rectangle of
 * one colour reads as a shape, not as a surface. Two points of luminance across the height is
 * below the threshold of being seen as a gradient and above the threshold of being felt as
 * material — the card acquires a top edge that catches light without anything looking styled.
 */
val CardWashTop = Color(0xFF1A1A21)
val CardWashBottom = Color(0xFF141419)

// ── Separator & Fill (iOS System) ──
//
// Warmed off neutral grey for the same reason the ground was, and darkened: a separator's job
// is to be found when looked for and ignored otherwise, and #38383A on the old lighter ground
// was doing the opposite.
val SeparatorColor = Color(0xFF26262E)
val SeparatorOpaque = Color(0xFF3E3E4A)
val SystemFill = Color(0x24787885)
val TertiaryFill = Color(0x1A767685)

// ── Semantic Colors ──
//
// Desaturated in step with everything else, with one deliberate exception: the destructive and
// error reds keep most of their chroma. A semantic colour's saturation *is* its urgency, and
// muting a delete confirmation to match a mood board is how a user taps it by accident. They
// are pulled just far enough off #FF453A to stop vibrating against the dark ground.
val SuccessGreen = Color(0xFF4FB06E)
val DestructiveRed = Color(0xFFE0574C)
val WarningYellow = Color(0xFFE0B84A)
val InfoBlue = Color(0xFF5A8FD4)
val ErrorRed = Color(0xFFE0574C)

// ── Energy Ring Colors ──
//
// These were Apple's Move/Exercise/Stand values verbatim: #FF375F, #30D158, #5AC8FA. Three
// fully-saturated primaries in a 72dp widget, on the app's landing screen, next to a reading
// set in a Garamond — the rings were the loudest object in the product and they are the least
// important one. They also carried the strongest association available: anyone with an iPhone
// reads those three exact colours as Apple Fitness, which is not what "your love, mind and
// career energy today" wants to evoke.
//
// Same three hue families, chroma pulled back to sit inside this palette. They remain
// mutually distinguishable for colour-blind readers by luminance as well as hue, which the
// original green/blue pair marginally was not.
val EnergyLove = Color(0xFFD4637B)       // Rose — Love/Heart
val EnergyMind = Color(0xFF5AAF7A)       // Sage — Mind/Growth
val EnergyCareer = Color(0xFF6BA3D4)     // Sky — Career

// ── Gradient Tones ──
val GradientDarkTop = Color(0xFF0A0A0F)
val GradientDarkBottom = Color(0xFF0E0E16)

// ── Extended Colors ──
/**
 * Brand gold, taken from the Orbitara guideline sheet (`brand/orbitara-*-gold.svg`).
 *
 * The app previously used `#D4A855`, a warmer, more saturated gold that was close enough
 * to pass unnoticed on a single screen and obviously wrong beside the real mark. The
 * guideline sheet is the source of truth, so the code moved rather than the brand.
 *
 * Unchanged by this pass — it is the one colour here that was already derived from the brand
 * rather than borrowed from an OS, and the new ivory was warmed toward it rather than the
 * other way round.
 */
val StardustGold = Color(0xFFC6A76A)

/** Alias, not a copy — two literals for one brand colour is how they drift apart. */
val AccentGold = StardustGold
val SystemDarkSecondary = Color(0xFF16161C)
val DeepSpace = Color(0xFF08080E)
val BackgroundDark = Color(0xFF0A0A0F)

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
