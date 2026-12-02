package com.orbitara.astrology.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.PlatformTextStyle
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

//  ## Bundled Offline Premium Fonts
//  All fonts have been fully embedded into the APK as requested to provide instant, offline typography.

// ── Primary Font: DM Sans — all UI chrome, body copy, controls ──
//
// Both bundled files are *variable* fonts. Declaring every weight against the same file
// without variation settings loads the file's default instance and makes Android fake the
// rest: DM Sans' default is weight 400 at optical size 9 (its caption cut — wide, flat,
// meant for 9pt), and Cormorant's default is Light 300. So every "SemiBold" price and
// headline in the app was a smeared synthetic bold of a caption face. Pinning the axes
// per weight gives real Medium/SemiBold/Bold outlines (API 26+; older devices fall back
// to synthesis, which is what they had before).
//
// opsz 14 is DM Sans' text cut. [OrbitaraDisplaySansFamily] uses opsz 32 — tighter
// spacing and finer joins — for numerals and headlines 24sp and up.
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun dmSans(weight: FontWeight, opsz: Float = 14f) = Font(
    R.font.dmsans_regular,
    weight = weight,
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight.weight),
        FontVariation.Setting("opsz", opsz),
    ),
)

val OrbitaraSansFamily = FontFamily(
    dmSans(FontWeight.Light),
    dmSans(FontWeight.Normal),
    dmSans(FontWeight.Medium),
    dmSans(FontWeight.SemiBold),
    dmSans(FontWeight.Bold),
)

/** DM Sans at display optical size: prices, big numerals, sheet titles. */
val OrbitaraDisplaySansFamily = FontFamily(
    dmSans(FontWeight.Normal, 32f),
    dmSans(FontWeight.Medium, 32f),
    dmSans(FontWeight.SemiBold, 32f),
    dmSans(FontWeight.Bold, 32f),
)

// ── Secondary Font: Cormorant Garamond — emotion, horoscopes, prose ──
//
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun cormorant(weight: FontWeight, italic: Boolean = false) = Font(
    if (italic) R.font.cormorantgaramond_italic else R.font.cormorantgaramond_regular,
    weight = weight,
    style = if (italic) FontStyle.Italic else FontStyle.Normal,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

// The italic is Cormorant's own drawn italic (SIL OFL 1.1), not the phone slanting the upright.
val OrbitaraSerifFamily = FontFamily(
    cormorant(FontWeight.Light),
    cormorant(FontWeight.Normal),
    cormorant(FontWeight.Medium),
    cormorant(FontWeight.SemiBold),
    cormorant(FontWeight.Bold),
    cormorant(FontWeight.Light, italic = true),
    cormorant(FontWeight.Normal, italic = true),
    cormorant(FontWeight.Medium, italic = true),
    cormorant(FontWeight.SemiBold, italic = true),
    cormorant(FontWeight.Bold, italic = true),
)

// ── Newsreader — the "how this is made" notes, and nothing else ──
//
// The info sheets are Orbitara's receipts. They are set in a newspaper text face rather
// than the Cormorant used for readings, so a note about method never looks like more of the
// reading. Variable on weight and optical size; opsz 16 is its text cut.
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun newsreader(weight: FontWeight, opsz: Float) = Font(
    R.font.newsreader_variable,
    weight = weight,
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight.weight),
        FontVariation.Setting("opsz", opsz),
    ),
)

val OrbitaraNoteFamily = FontFamily(
    newsreader(FontWeight.Normal, 16f),
    newsreader(FontWeight.Medium, 16f),
)

val OrbitaraNoteTitleFamily = FontFamily(
    newsreader(FontWeight.Medium, 36f),
)

/**
 * Prices. Newsreader's display cut at semibold: sturdy, warm, full-height figures and a real
 * rupee sign (DM Sans has none, so a price set in it borrowed the system's ₹). A price should
 * read as a confident, settled figure, not small print.
 */
val OrbitaraPriceFamily = FontFamily(
    newsreader(FontWeight.SemiBold, 36f),
    newsreader(FontWeight.Bold, 36f),
)

// ── Cinzel — the wordmark, and nothing else ──
val CinzelFamily = FontFamily(
    Font(R.font.cinzel_regular, weight = FontWeight.Normal),
    Font(R.font.cinzel_regular, weight = FontWeight.Medium),
    Font(R.font.cinzel_regular, weight = FontWeight.Bold)
)

// ── IBM Plex Mono — the mathematics: degrees, orbs, dates, coordinates, and nothing else ──
//
// Mono is reserved for data, so on any screen it reads as "this part was calculated". The
// system monospace it replaces differed by phone and looked like a terminal; Plex Mono is drawn
// to sit beside a serif. SIL Open Font License 1.1 (IBM Corp.), subset to Latin plus °, ·, ′, →.
val OrbitaraMonoFamily = FontFamily(
    Font(R.font.ibmplexmono_regular, weight = FontWeight.Normal),
    Font(R.font.ibmplexmono_medium, weight = FontWeight.Medium),
    Font(R.font.ibmplexmono_medium, weight = FontWeight.SemiBold),
    Font(R.font.ibmplexmono_medium, weight = FontWeight.Bold),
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
        fontSize = 30.sp,          // iOS Large Title
        lineHeight = 36.sp,
        letterSpacing = (-0.4).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = OrbitaraSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,          // iOS Title 1
        lineHeight = 36.sp,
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
        fontSize = 21.sp,          // iOS Title 2
        lineHeight = 27.sp,
        letterSpacing = (-0.2).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = OrbitaraSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,          // iOS Title 3
        lineHeight = 26.sp,
        letterSpacing = (-0.15).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = OrbitaraSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,          // iOS Headline
        lineHeight = 21.sp,
        letterSpacing = (-0.2).sp,
    ),

    // ── Title (Card titles, sub-sections) ──
    titleLarge = TextStyle(
        fontFamily = OrbitaraSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.15).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = OrbitaraSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,          // iOS Body Bold
        lineHeight = 21.sp,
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
        fontSize = 16.sp,          // iOS Body
        lineHeight = 24.sp,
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
        fontSize = 12.sp,          // iOS Caption 2
        lineHeight = 15.sp,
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
    fontSize = 12.sp,
    lineHeight = 15.sp,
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
    fontSize = 18.sp,
    lineHeight = 23.sp,
    letterSpacing = 5.sp,
    platformStyle = CosmicPlatformStyle,
    lineHeightStyle = CosmicLineHeightStyle,
)

/**
 * The voice of the reading: Cormorant Garamond's own italic, the highlight.
 *
 * ## What this is for
 *
 * The lines the app says *to* the reader about themselves, set apart from the body: the
 * provocative questions in the Ask empty state, the opening line of a reply, a single revealed
 * insight, a closing line on Today, a gold label. One or two per screen; body text stays upright
 * (Newsreader and DM Sans), so the italic reads as a voice and never as a font.
 *
 * ## Why this italic (Nov 4 2026)
 *
 * Until Nov 2 the italic was the phone slanting Cormorant's upright letters, a fake italic with
 * uneven strokes, so it was briefly set upright. The app now ships Cormorant's real italic
 * (`cormorantgaramond_italic`, the same OFL family), drawn as an italic. Medium weight, because
 * Cormorant's hairlines are fine and these lines are set from 14 to 22sp, on both grounds.
 */
val OrbitaraRitual: TextStyle = TextStyle(
    fontFamily = OrbitaraSerifFamily,
    fontWeight = FontWeight.Medium,
    fontStyle = FontStyle.Italic,
    fontSize = 21.sp,
    lineHeight = 30.sp,
    letterSpacing = 0.1.sp,
    platformStyle = CosmicPlatformStyle,
    lineHeightStyle = CosmicLineHeightStyle,
)

/**
 * Cormorant upright: section titles, names and values (a sign, "Sun in Scorpio", an event
 * title). Anything read as a name or a heading is upright; the italic is for sentences.
 */
// Medium, not regular: Cormorant's regular hairlines thin out on paper and blur on the night
// canvas at the 17 to 26sp these names are set at; 500 holds in both themes.
val OrbitaraTitle: TextStyle = OrbitaraRitual.copy(fontWeight = FontWeight.Medium, fontStyle = FontStyle.Normal)

/**
 * Technical / Monospace data display (degrees, dates, coordinates).
 */
val OrbitaraTechnical: TextStyle = TextStyle(
    fontFamily = OrbitaraMonoFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 12.sp,
    lineHeight = 16.sp,
    letterSpacing = 0.5.sp,
    platformStyle = CosmicPlatformStyle,
    lineHeightStyle = CosmicLineHeightStyle,
)

/**
 * The hero headline for today's reading — the first thing you see on the Home screen.
 *
 * Sized to fill roughly 60% of the viewport with 1-2 sentences, like Co-Star's
 * "Your Day at a Glance" but in Orbitara's Cormorant Garamond. The negative letter-spacing
 * tightens the large type so it reads as a single thought, not a collection of words.
 */
val OrbitaraHeroHeadline: TextStyle = TextStyle(
    fontFamily = OrbitaraSerifFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 30.sp,
    lineHeight = 36.sp,
    letterSpacing = (-0.5).sp,
    platformStyle = CosmicPlatformStyle,
    lineHeightStyle = CosmicLineHeightStyle,
)

/**
 * The Embrace/Release item text — warm, readable, medium weight.
 *
 * Used for the daily Embrace/Release pairs ("The person in line behind you").
 * Medium weight so it sits between the hero headline and the body, and 16sp so the
 * short phrases have presence without competing with the reading.
 */
val OrbitaraEmbraceStyle: TextStyle = TextStyle(
    fontFamily = OrbitaraSansFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 16.sp,
    lineHeight = 22.sp,
    letterSpacing = 0.sp,
    platformStyle = CosmicPlatformStyle,
    lineHeightStyle = CosmicLineHeightStyle,
)

/**
 * The "EMBRACE" / "RELEASE" column labels — subtle, tertiary.
 */
val OrbitaraEmbraceLabel: TextStyle = TextStyle(
    fontFamily = OrbitaraSansFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 13.sp,
    lineHeight = 16.sp,
    letterSpacing = 0.8.sp,
    platformStyle = CosmicPlatformStyle,
    lineHeightStyle = CosmicLineHeightStyle,
)

/**
 * Question text in the recommended questions view.
 *
 * Serif at 18sp — large enough to feel considered, small enough not to compete
 * with the hero headline. The conversational questions ("What are you pretending
 * doesn't bother you?") need the serif's warmth to read as a voice rather than
 * as a button label.
 */
val OrbitaraQuestionStyle: TextStyle = TextStyle(
    fontFamily = OrbitaraSerifFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 18.sp,
    lineHeight = 26.sp,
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

val Typography.serifHero: TextStyle
    get() = TextStyle(
        fontFamily = OrbitaraSerifFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 44.sp,
        lineHeight = 50.sp,
        letterSpacing = 0.2.sp,
        platformStyle = CosmicPlatformStyle,
        lineHeightStyle = CosmicLineHeightStyle,
    )

val Typography.serifDisplayLarge: TextStyle
    get() = TextStyle(
        fontFamily = OrbitaraSerifFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 40.sp,
        lineHeight = 47.sp,
        letterSpacing = 0.2.sp,
        platformStyle = CosmicPlatformStyle,
        lineHeightStyle = CosmicLineHeightStyle,
    )

val Typography.serifDisplayMedium: TextStyle
    get() = TextStyle(
        fontFamily = OrbitaraSerifFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 30.sp,
        lineHeight = 38.sp,
        letterSpacing = 0.15.sp,
        platformStyle = CosmicPlatformStyle,
        lineHeightStyle = CosmicLineHeightStyle,
    )

val Typography.serifHeadline: TextStyle
    get() = TextStyle(
        fontFamily = OrbitaraSerifFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 21.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.1.sp,
        platformStyle = CosmicPlatformStyle,
        lineHeightStyle = CosmicLineHeightStyle,
    )

val Typography.serifBody: TextStyle
    get() = TextStyle(
        fontFamily = OrbitaraSerifFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 18.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.1.sp,
        platformStyle = CosmicPlatformStyle,
        lineHeightStyle = CosmicLineHeightStyle,
    )

val Typography.serifBodySmall: TextStyle
    get() = TextStyle(
        fontFamily = OrbitaraSerifFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.1.sp,
        platformStyle = CosmicPlatformStyle,
        lineHeightStyle = CosmicLineHeightStyle,
    )

val Typography.displayHero: TextStyle
    get() = TextStyle(
        fontFamily = OrbitaraSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 46.sp,
        letterSpacing = (-0.5).sp,
        platformStyle = CosmicPlatformStyle,
        lineHeightStyle = CosmicLineHeightStyle,
    )

/** Numeric tabular readout style for counters, percentages, and metrics. */
val OrbitaraNumeric: TextStyle = TextStyle(
    fontFamily = OrbitaraSansFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 21.sp,
    lineHeight = 25.sp,
    letterSpacing = (-0.2).sp,
    fontFeatureSettings = TabularFigures,
    platformStyle = CosmicPlatformStyle,
    lineHeightStyle = CosmicLineHeightStyle,
)
