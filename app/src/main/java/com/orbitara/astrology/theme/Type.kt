package com.orbitara.astrology.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.R

// ═══════════════════════════════════════════════════════════
//  Orbitara Typography — SF Pro equivalent via Inter
//  Following Apple HIG typography scale exactly
// ═══════════════════════════════════════════════════════════

val provider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs
)

// ── Primary Font: Inter (closest to SF Pro on Android) ──
val Inter = GoogleFont("Inter")
val InterFamily = FontFamily(
    Font(googleFont = Inter, fontProvider = provider, weight = FontWeight.Thin),
    Font(googleFont = Inter, fontProvider = provider, weight = FontWeight.Light),
    Font(googleFont = Inter, fontProvider = provider, weight = FontWeight.Normal),
    Font(googleFont = Inter, fontProvider = provider, weight = FontWeight.Medium),
    Font(googleFont = Inter, fontProvider = provider, weight = FontWeight.SemiBold),
    Font(googleFont = Inter, fontProvider = provider, weight = FontWeight.Bold),
    Font(googleFont = Inter, fontProvider = provider, weight = FontWeight.ExtraBold),
)

// ── Accent Font: Playfair Display (for special moments only) ──
val PlayfairDisplay = GoogleFont("Playfair Display")
val PlayfairDisplayFamily = FontFamily(
    Font(googleFont = PlayfairDisplay, fontProvider = provider, weight = FontWeight.Normal),
    Font(googleFont = PlayfairDisplay, fontProvider = provider, weight = FontWeight.Medium),
    Font(googleFont = PlayfairDisplay, fontProvider = provider, weight = FontWeight.SemiBold),
    Font(googleFont = PlayfairDisplay, fontProvider = provider, weight = FontWeight.Bold),
)

// ── Cinzel for section headers ──
val Cinzel = GoogleFont("Cinzel")
val CinzelFamily = FontFamily(
    Font(googleFont = Cinzel, fontProvider = provider, weight = FontWeight.Normal),
    Font(googleFont = Cinzel, fontProvider = provider, weight = FontWeight.Medium),
    Font(googleFont = Cinzel, fontProvider = provider, weight = FontWeight.Bold),
)

/**
 * The scale itself. Wrapped by [CosmicTypography], which applies the metric polish.
 *
 * Private so no screen can bypass that pass — a style pulled from here directly would
 * reintroduce the legacy font padding on one screen and nowhere else, which is the kind of
 * inconsistency that reads as sloppiness without ever looking like a bug.
 */
private val BaseCosmicTypography = Typography(
    // ── Display (Hero text, splash, major headings) ──
    displayLarge = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,          // iOS Large Title
        lineHeight = 41.sp,
        letterSpacing = 0.37.sp,
    ),
    displayMedium = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,          // iOS Title 1
        lineHeight = 34.sp,
        letterSpacing = 0.36.sp,
    ),
    displaySmall = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,          // iOS Title 2 (slightly larger)
        lineHeight = 30.sp,
    ),

    // ── Headline (Screen titles, card titles) ──
    headlineLarge = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,          // iOS Title 2
        lineHeight = 28.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,          // iOS Title 3
        lineHeight = 25.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,          // iOS Headline
        lineHeight = 22.sp,
        letterSpacing = (-0.41).sp,
    ),

    // ── Title (Card titles, sub-sections) ──
    titleLarge = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 25.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,          // iOS Body Bold
        lineHeight = 22.sp,
        letterSpacing = (-0.41).sp,
    ),
    titleSmall = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,          // iOS Subhead Bold
        lineHeight = 20.sp,
        letterSpacing = (-0.24).sp,
    ),

    // ── Body (Descriptions, paragraphs) ──
    bodyLarge = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 17.sp,          // iOS Body
        lineHeight = 22.sp,
        letterSpacing = (-0.41).sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,          // iOS Subhead
        lineHeight = 20.sp,
        letterSpacing = (-0.24).sp,
    ),
    bodySmall = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,          // iOS Footnote
        lineHeight = 18.sp,
        letterSpacing = (-0.08).sp,
    ),

    // ── Label (Buttons, tags, badges, captions) ──
    labelLarge = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,          // Button text
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,          // iOS Caption 1
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,          // iOS Caption 2
        lineHeight = 13.sp,
        letterSpacing = 0.07.sp,
    ),
)

// ── Co-Star Inspired Serif Text Styles ──
// ═══════════════════════════════════════════════════════════
//  Metric polish
// ═══════════════════════════════════════════════════════════

/**
 * Drops the legacy font padding Android adds above and below every line.
 *
 * `includeFontPadding` is a pre-Compose compatibility behaviour: it pads each line by the
 * font's ascent/descent metrics on top of the line height you asked for. The visible result
 * is that text never sits where the layout says it does — a centred label is a couple of
 * pixels high, a 24sp line in a 24sp box clips at the bottom, and vertical rhythm between
 * two different sizes never quite lines up. It is why hand-tuned `Spacer` heights end up
 * scattered through a Compose codebase, each one compensating for padding nobody asked for.
 *
 * Turning it off is what the Compose text team recommends for new apps, and it is the single
 * change that makes the type feel typeset rather than approximately placed. Combined with
 * [CosmicLineHeightStyle] below, line height finally means what it says.
 *
 * Applied through [polished] rather than per style, so it cannot be applied to fourteen
 * styles and forgotten on the fifteenth.
 */
private val CosmicPlatformStyle = PlatformTextStyle(includeFontPadding = false)

/**
 * Distributes line height evenly around each line instead of piling it above.
 *
 * By default the extra space in a line box goes to the top, so a two-line heading has a gap
 * above it that the first line does not share — headings look bottom-heavy and multi-line
 * body copy drifts. `Alignment.Center` splits it, and `Trim.None` keeps the leading on the
 * first and last lines so a paragraph's optical box matches its layout box. That last part
 * matters here because almost every card in this app puts text directly against a rounded
 * border with fixed padding.
 */
private val CosmicLineHeightStyle = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None,
)

private fun TextStyle.polished(): TextStyle = copy(
    platformStyle = CosmicPlatformStyle,
    lineHeightStyle = CosmicLineHeightStyle,
)

/**
 * Applies the metric polish to all fifteen Material slots.
 *
 * Written out rather than reflected over because [Typography] is a data class with named
 * parameters and no iteration API; listing them is verbose but a missing slot is a compile
 * error rather than a screen that silently keeps the old metrics.
 */
private fun Typography.polished() = Typography(
    displayLarge = displayLarge.polished(),
    displayMedium = displayMedium.polished(),
    displaySmall = displaySmall.polished(),
    headlineLarge = headlineLarge.polished(),
    headlineMedium = headlineMedium.polished(),
    headlineSmall = headlineSmall.polished(),
    titleLarge = titleLarge.polished(),
    titleMedium = titleMedium.polished(),
    titleSmall = titleSmall.polished(),
    bodyLarge = bodyLarge.polished(),
    bodyMedium = bodyMedium.polished(),
    bodySmall = bodySmall.polished(),
    labelLarge = labelLarge.polished(),
    labelMedium = labelMedium.polished(),
    labelSmall = labelSmall.polished(),
)

/** The typography the theme installs. */
val CosmicTypography = BaseCosmicTypography.polished()

// ═══════════════════════════════════════════════════════════
//  Numerals
// ═══════════════════════════════════════════════════════════

/**
 * Tabular figures, for numbers that change in place.
 *
 * Inter's default figures are proportional, so "1" is narrower than "8". Any number that
 * animates or ticks therefore changes width as it counts, and the text around it shuffles
 * sideways — visible on the streak counter, the animated credit balance, the three energy
 * percentages on Home, and the countdown on the streak hero. `tnum` gives every digit the
 * same advance width so only the glyphs change.
 *
 * Deliberately not applied to the whole typography: tabular digits are slightly wider and
 * look mechanical in running prose. This is for the places where a number is a readout.
 */
val TabularFigures: String = "tnum"

/** [TabularFigures] applied to a style, for numeric readouts. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = TabularFigures)

// ═══════════════════════════════════════════════════════════
//  Brand signature
// ═══════════════════════════════════════════════════════════

// There is deliberately no wordmark TextStyle here. The brand mark is drawn on a Canvas in
// OrbitaraLogo, not set in type, so a wordmark style would have no call site — and an unused
// style in a design system is how the next person ends up with two competing definitions of
// the same thing. CinzelFamily above is still unused for the same reason; it is left in place
// because it is cheap and documented, but nothing should reference it until there is a real
// use for a serif display face.

/**
 * A section eyebrow — the small gold all-caps label above a block of content.
 *
 * The app already uses this shape in a dozen places ("COSMIC ALIGNMENT", "PRIMARY STONE",
 * "DAILY RITUAL", "MILESTONES", "ACCOUNT"), each with its own hand-written size, weight and
 * `letterSpacing` between 1.sp and 1.6.sp. Naming it once is what makes those consistent,
 * and consistency at this scale is most of what reads as "designed".
 */
val OrbitaraEyebrow: TextStyle = TextStyle(
    fontFamily = InterFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 11.sp,
    lineHeight = 14.sp,
    letterSpacing = 1.6.sp,
    platformStyle = CosmicPlatformStyle,
    lineHeightStyle = CosmicLineHeightStyle,
)

val Typography.serifDisplayLarge: TextStyle
    get() = TextStyle(
        fontFamily = PlayfairDisplayFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = 0.2.sp
    )

val Typography.serifDisplayMedium: TextStyle
    get() = TextStyle(
        fontFamily = PlayfairDisplayFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.15.sp
    )

val Typography.serifHeadline: TextStyle
    get() = TextStyle(
        fontFamily = PlayfairDisplayFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
        lineHeight = 28.sp
    )

val Typography.serifBody: TextStyle
    get() = TextStyle(
        fontFamily = PlayfairDisplayFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp
    )

