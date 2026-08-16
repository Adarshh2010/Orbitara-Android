package com.orbitara.astrology.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.R

// ═══════════════════════════════════════════════════════════
//  Orbitara Typography
// ═══════════════════════════════════════════════════════════
//
//  ## Why the faces changed
//
//  The app was set in Inter, chosen as "closest to SF Pro on Android". That is a reasonable
//  goal for an app imitating iOS chrome and the wrong goal for this product. Inter is the
//  default of the entire startup web — Linear, Figma, Vercel, and roughly every developer
//  tool shipped since 2019 — and a face that carries no association is a face that reads as
//  a template. Nothing set in Inter is ever mistaken for something a designer chose.
//
//  The pairing below is picked for one specific job: a reader in London or New York paying
//  $10/month has to open this and believe a person made it. That belief is carried almost
//  entirely by type, because type is the only thing on a mostly-black screen.
//
//  **DM Sans** for everything structural. A geometric humanist with a tall x-height and
//  single-storey 'a' that keeps small labels legible while reading distinctly warmer than a
//  grotesque. It is close enough to SF Pro's proportions that the iOS layout metrics in this
//  file still hold, without being a Helvetica clone.
//
//  **Cormorant Garamond** for anything emotional. A high-contrast Garamond revival — very
//  fine hairlines, small x-height, generous ascenders. On a dark ground the thin strokes read
//  as engraved rather than printed, which is exactly the register an astrology reading wants.
//  It is also, critically, *not* Playfair Display: Playfair's heavy vertical stress and large
//  x-height read as editorial-blog rather than as something old and observed.
//
//  ## The rule for using them
//
//  Sans for anything the user operates. Serif for anything the user is told. A button label
//  in the serif reads as decoration; a reading in the sans reads as a system message. The
//  split is not stylistic, it is what tells the reader which parts of the screen are the
//  product and which are the machine.

val provider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs
)

// ── Primary Font: DM Sans — all UI chrome, body copy, controls ──
//
// Weights are requested individually rather than as a variable axis because the downloadable
// fonts provider resolves per weight. `Font(googleFont = ...)` defaults to bestEffort, so a
// weight the provider cannot serve degrades to the nearest available one instead of failing to
// load — which is what keeps SemiBold safe to ask for even where the family ships only 500/700.
val DMSans = GoogleFont("DM Sans")
val OrbitaraSansFamily = FontFamily(
    Font(googleFont = DMSans, fontProvider = provider, weight = FontWeight.Light),
    Font(googleFont = DMSans, fontProvider = provider, weight = FontWeight.Normal),
    Font(googleFont = DMSans, fontProvider = provider, weight = FontWeight.Medium),
    Font(googleFont = DMSans, fontProvider = provider, weight = FontWeight.SemiBold),
    Font(googleFont = DMSans, fontProvider = provider, weight = FontWeight.Bold),
    Font(
        googleFont = DMSans,
        fontProvider = provider,
        weight = FontWeight.Normal,
        style = FontStyle.Italic,
    ),
    Font(
        googleFont = DMSans,
        fontProvider = provider,
        weight = FontWeight.Medium,
        style = FontStyle.Italic,
    ),
)

// ── Display Font: Cormorant Garamond — headlines, readings, emotional moments ──
//
// The italic is declared because it is load-bearing here, not decorative: [OrbitaraRitual]
// below is the voice of the Ask section, and a synthesised (skewed) italic on a high-contrast
// serif looks broken in a way a synthesised sans italic does not — the hairlines shear.
val CormorantGaramond = GoogleFont("Cormorant Garamond")
val OrbitaraSerifFamily = FontFamily(
    Font(googleFont = CormorantGaramond, fontProvider = provider, weight = FontWeight.Light),
    Font(googleFont = CormorantGaramond, fontProvider = provider, weight = FontWeight.Normal),
    Font(googleFont = CormorantGaramond, fontProvider = provider, weight = FontWeight.Medium),
    Font(googleFont = CormorantGaramond, fontProvider = provider, weight = FontWeight.SemiBold),
    Font(
        googleFont = CormorantGaramond,
        fontProvider = provider,
        weight = FontWeight.Light,
        style = FontStyle.Italic,
    ),
    Font(
        googleFont = CormorantGaramond,
        fontProvider = provider,
        weight = FontWeight.Normal,
        style = FontStyle.Italic,
    ),
    Font(
        googleFont = CormorantGaramond,
        fontProvider = provider,
        weight = FontWeight.Medium,
        style = FontStyle.Italic,
    ),
)

// ── Cinzel — the wordmark, and nothing else ──
//
// Kept because it now has exactly one legitimate use: the letterspaced "ORBITARA" lockup.
// Cinzel is derived from Roman inscriptional capitals and has no lowercase worth setting, so
// it is structurally unsuitable for anything but a wordmark — which is the reason it survived
// the previous pass unused and the reason it must not spread.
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
 *
 * ## On the tracking values
 *
 * The negative letter-spacing here is roughly half what iOS specifies, and that is deliberate
 * rather than a partial port. Apple's figures (-0.41 at 17pt) are tuned for SF Pro, whose
 * default sidebearings are unusually generous; DM Sans is already set tighter, so applying
 * SF's tracking on top of it closes the counters and the text loses legibility at exactly the
 * sizes where it matters most — 13sp footnotes and 11sp captions on a dark ground.
 */
private val BaseCosmicTypography = Typography(
    // ── Display (Hero text, splash, major headings) ──
    displayLarge = TextStyle(
        fontFamily = OrbitaraSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,          // iOS Large Title
        lineHeight = 41.sp,
        letterSpacing = (-0.4).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = OrbitaraSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,          // iOS Title 1
        lineHeight = 34.sp,
        letterSpacing = (-0.3).sp,
    ),
    displaySmall = TextStyle(
        fontFamily = OrbitaraSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,          // iOS Title 2
        lineHeight = 30.sp,
        letterSpacing = (-0.2).sp,
    ),

    // ── Headline (Screen titles, card titles) ──
    headlineLarge = TextStyle(
        fontFamily = OrbitaraSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,          // iOS Title 2
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = OrbitaraSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,          // iOS Title 3
        lineHeight = 25.sp,
        letterSpacing = (-0.15).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = OrbitaraSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,          // iOS Headline
        lineHeight = 22.sp,
        letterSpacing = (-0.2).sp,
    ),

    // ── Title (Card titles, sub-sections) ──
    titleLarge = TextStyle(
        fontFamily = OrbitaraSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.15).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = OrbitaraSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,          // iOS Body Bold
        lineHeight = 22.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleSmall = TextStyle(
        fontFamily = OrbitaraSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,          // iOS Subhead Bold
        lineHeight = 20.sp,
        letterSpacing = (-0.1).sp,
    ),

    // ── Body (Descriptions, paragraphs) ──
    //
    // Line heights are one step looser than iOS specifies. DM Sans has a taller x-height than
    // SF Pro at the same point size, so lines set to SF's leading touch — and this app's body
    // copy is frequently a five-line paragraph of reading text on black, which is the hardest
    // case for vertical rhythm there is.
    bodyLarge = TextStyle(
        fontFamily = OrbitaraSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 17.sp,          // iOS Body
        lineHeight = 25.sp,
        letterSpacing = (-0.1).sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = OrbitaraSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,          // iOS Subhead
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = OrbitaraSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,          // iOS Footnote
        lineHeight = 19.sp,
        letterSpacing = 0.sp,
    ),

    // ── Label (Buttons, tags, badges, captions) ──
    labelLarge = TextStyle(
        fontFamily = OrbitaraSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,          // Button text
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = OrbitaraSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,          // iOS Caption 1
        lineHeight = 16.sp,
        letterSpacing = 0.1.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = OrbitaraSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,          // iOS Caption 2
        lineHeight = 14.sp,
        letterSpacing = 0.2.sp,
    ),
)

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
 * It matters more now than it did under Inter. Cormorant Garamond has very long ascenders and
 * descenders relative to its x-height, so its font padding is proportionally larger — a serif
 * headline set with padding on sits visibly low in its box and no amount of `Spacer` tuning
 * fixes it, because the offset scales with the font size.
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
 * Proportional figures are the default in both faces here, so "1" is narrower than "8". Any
 * number that animates or ticks therefore changes width as it counts, and the text around it
 * shuffles sideways — visible on the streak counter, the animated credit balance, the three
 * energy percentages on Home, and the countdown on the streak hero. `tnum` gives every digit
 * the same advance width so only the glyphs change.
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

/**
 * A section eyebrow — the small all-caps label above a block of content.
 *
 * The app uses this shape in a dozen places ("COSMIC ALIGNMENT", "PRIMARY STONE", "DAILY
 * RITUAL", "MILESTONES", "ACCOUNT"), each of which previously had its own hand-written size,
 * weight and `letterSpacing` between 1.sp and 1.6.sp. Naming it once is what makes those
 * consistent, and consistency at this scale is most of what reads as "designed".
 *
 * Tracking raised from 1.6 to 1.8 for DM Sans. Wide letterspacing on an all-caps label is
 * doing optical work — separating the caps so they read as a label rather than a shouted word
 * — and DM Sans' caps are slightly wider than Inter's, so they need proportionally more air
 * to achieve the same separation.
 */
val OrbitaraEyebrow: TextStyle = TextStyle(
    fontFamily = OrbitaraSansFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 11.sp,
    lineHeight = 14.sp,
    letterSpacing = 1.8.sp,
    platformStyle = CosmicPlatformStyle,
    lineHeightStyle = CosmicLineHeightStyle,
)

/**
 * The wordmark lockup. Cinzel, wide-tracked, all caps.
 *
 * The only sanctioned use of [CinzelFamily]. Exists as a style so the four places that draw
 * "ORBITARA" as text cannot disagree about its tracking — they previously each set their own,
 * between 4.sp and 6.sp, which is visible when two of them appear in the same session.
 */
val OrbitaraWordmark: TextStyle = TextStyle(
    fontFamily = CinzelFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 17.sp,
    lineHeight = 22.sp,
    letterSpacing = 5.sp,
    platformStyle = CosmicPlatformStyle,
    lineHeightStyle = CosmicLineHeightStyle,
)

/**
 * The voice of the reading: Cormorant Garamond italic.
 *
 * ## What this is for
 *
 * Exactly three things, and nothing else: the provocative questions in the Ask empty state,
 * the opening line of an astrologer's reply, and a single revealed insight (the onboarding
 * hook, the daily card). It is the app speaking *to* the reader about themselves.
 *
 * ## Why italic, and why it has to be restricted
 *
 * A high-contrast serif italic is the closest thing type has to a lowered voice. It reads as
 * handwritten, addressed, and slightly private — which is the register the whole emotional
 * strategy in the Ask section depends on. That effect is entirely relative: it works because
 * everything around it is upright sans. Set two paragraphs in it and it stops being a voice
 * and becomes a font, and there is no way to get the effect back afterwards.
 *
 * So the size is fixed rather than parameterised. A caller that wants this at 32sp wants a
 * headline, and should use [Typography.serifDisplayMedium].
 *
 * Light rather than Normal: at 20sp Cormorant's regular weight is heavier than the body copy
 * it sits beside, which inverts the hierarchy — the aside would out-shout the answer.
 */
val OrbitaraRitual: TextStyle = TextStyle(
    fontFamily = OrbitaraSerifFamily,
    fontWeight = FontWeight.Light,
    fontStyle = FontStyle.Italic,
    fontSize = 20.sp,
    lineHeight = 29.sp,
    letterSpacing = 0.1.sp,
    platformStyle = CosmicPlatformStyle,
    lineHeightStyle = CosmicLineHeightStyle,
)

// ═══════════════════════════════════════════════════════════
//  Serif display scale
// ═══════════════════════════════════════════════════════════
//
//  Every size here is larger than the sans style it replaces, and the line heights are looser.
//  That is not a style preference — it is correcting for the face. Cormorant Garamond has a
//  small x-height relative to its em, so it renders roughly 15% optically smaller than a sans
//  at the same nominal size; set at the sans sizes it looks timid rather than grand. The long
//  ascenders and descenders then need the extra leading or consecutive lines collide.
//
//  Tracking is very slightly positive throughout. Garamond revivals were cut for letterpress
//  on paper, where ink spread filled the gaps; on a backlit dark screen the hairlines thin out
//  and the letters crowd, and a fraction of a point of tracking restores what the medium took.

val Typography.serifDisplayLarge: TextStyle
    get() = TextStyle(
        fontFamily = OrbitaraSerifFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 40.sp,
        lineHeight = 46.sp,
        letterSpacing = 0.2.sp,
        platformStyle = CosmicPlatformStyle,
        lineHeightStyle = CosmicLineHeightStyle,
    )

val Typography.serifDisplayMedium: TextStyle
    get() = TextStyle(
        fontFamily = OrbitaraSerifFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 30.sp,
        lineHeight = 37.sp,
        letterSpacing = 0.15.sp,
        platformStyle = CosmicPlatformStyle,
        lineHeightStyle = CosmicLineHeightStyle,
    )

val Typography.serifHeadline: TextStyle
    get() = TextStyle(
        fontFamily = OrbitaraSerifFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 24.sp,
        lineHeight = 31.sp,
        letterSpacing = 0.1.sp,
        platformStyle = CosmicPlatformStyle,
        lineHeightStyle = CosmicLineHeightStyle,
    )

val Typography.serifBody: TextStyle
    get() = TextStyle(
        fontFamily = OrbitaraSerifFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 19.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.1.sp,
        platformStyle = CosmicPlatformStyle,
        lineHeightStyle = CosmicLineHeightStyle,
    )
