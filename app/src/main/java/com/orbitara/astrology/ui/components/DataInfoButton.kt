package com.orbitara.astrology.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.OrbitaraTheme

/**
 * What one section is built on, in a single short paragraph.
 *
 * Every sentence must be true of the code that produces the section, and none may name a
 * provider, service, model or algorithm: the paragraph earns trust with checkable facts about
 * the result (precision, tradition, freshness), never with invented accuracy figures for
 * predictions. Precision claims must match [com.orbitara.astrology.data.CalculationProvenance].
 */
data class DataInfo(
    val title: String,
    val body: String,
)

/**
 * A quiet "i" beside a section title that opens how that section was produced.
 *
 * 48dp touch target around an 18dp glyph in secondary ink, so it sits on a title row without
 * competing with it.
 */
@Composable
fun DataInfoButton(info: DataInfo, modifier: Modifier = Modifier) {
    var showSheet by rememberSaveable { mutableStateOf(false) }
    IconButton(onClick = { showSheet = true }, modifier = modifier.size(48.dp)) {
        Icon(
            imageVector = OrbitaraIcons.Info,
            contentDescription = "How this is calculated",
            tint = OrbitaraTheme.colors.textSecondary,
            modifier = Modifier.size(18.dp),
        )
    }
    if (showSheet) {
        DataInfoSheet(info = info, onDismiss = { showSheet = false })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DataInfoSheet(
    info: DataInfo,
    onDismiss: () -> Unit,
    eyebrow: String = "How this is made",
    footer: @Composable () -> Unit = {},
) {
    val colors = OrbitaraTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.card,
        contentColor = colors.textPrimary,
        scrimColor = colors.canvas.copy(alpha = if (colors.isDark) 0.72f else 0.48f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
                .navigationBarsPadding(),
        ) {
            com.orbitara.astrology.ui.home.today.TodayEyebrow(eyebrow)
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = info.title,
                    style = androidx.compose.ui.text.TextStyle(
                        fontFamily = com.orbitara.astrology.theme.OrbitaraNoteTitleFamily,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                        fontSize = 24.sp,
                        lineHeight = 30.sp,
                        letterSpacing = (-0.2).sp,
                    ),
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = OrbitaraIcons.Close,
                        contentDescription = "Close",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = info.body,
                style = androidx.compose.ui.text.TextStyle(
                    fontFamily = com.orbitara.astrology.theme.OrbitaraNoteFamily,
                    fontSize = 16.sp,
                    lineHeight = 25.sp,
                ),
                color = colors.textSecondary,
                textAlign = TextAlign.Start,
            )
            footer()
        }
    }
}

/**
 * Ready entries for each surface. Each one states only what the named implementation does.
 */
object DataInfos {

    /** Shared sun-sign reading (backend/functions/dailyHoroscope.js, DailyHoroscopeRepository). */
    val dailyHoroscope = DataInfo(
        title = "Today's horoscope",
        body = "Written fresh every morning for your sign from where the planets actually stand " +
            "today, calculated from astronomical ephemeris data, and read in the Western " +
            "(tropical) zodiac, the signs most people know. Your life-area scores " +
            "come from the same day's sky, so they move with it. The day's colour and number " +
            "start from the planet that rules the day (Sunday the Sun, 1, orange; Monday the " +
            "Moon, 2, white; and so on), and the house the Moon is passing through for your " +
            "sign sets the shade and adds to the number, so neither repeats every week. Your " +
            "personal dasha period is added from your own birth chart.",
    )

    /** AstrologyApiClient, KundliData, VimshottariDasha. */
    val natalChart = DataInfo(
        title = "Your birth chart",
        body = "Cast for the exact minute and place of your birth, with the time zone that " +
            "applied on that date, from astronomical ephemeris data in the Lahiri sidereal " +
            "frame used by India's national calendar. Without a birth time, positions use a noon " +
            "reference: the Moon and placements near a sign boundary may differ. Your ascendant " +
            "and houses require an accurate birth time. The wheel and your big three use Western " +
            "(tropical) signs, tied to the seasons. The Vedic (sidereal) kundali measures " +
            "against the stars, which have drifted about 24° from the seasons over the " +
            "centuries (the ayanamsa), so a Vedic sign is often one sign earlier: a Pisces " +
            "Sun can be Aquarius in Vedic. Both are right in their own system.",
    )

    /** TarotManager.drawRandomCards. */
    val tarot = DataInfo(
        title = "Your tarot reading",
        body = "All 78 cards of the Rider–Waite–Smith deck are shuffled fresh for every draw, " +
            "and nothing about you biases which cards come up. Their meanings follow the " +
            "deck's traditional interpretations, offered as prompts for reflection on the " +
            "question you hold.",
    )

    /** PalmistryScanner → CosmicOracleManager.analyzePalmImage. */
    val palmistry = DataInfo(
        title = "Your palm reading",
        body = "Your photo is checked on your phone and read once for the major lines and " +
            "mounts that can be seen, following the classical palmistry tradition. It is not " +
            "stored on our servers. Good light and focus give the clearest reading; palmistry " +
            "says nothing about health or lifespan.",
    )

    /** CompatibilityEngine. */
    val compatibility = DataInfo(
        title = "Compatibility score",
        body = "Built from the classical relationships between your two signs, their elements " +
            "and their modalities, scored across four separate dimensions. The same pair always " +
            "gets the same result, and names play no part. The full compatibility report goes " +
            "planet by planet. The score is an interpretation within astrology, not a measured " +
            "probability that a relationship will succeed.",
    )

    /** data/reports/Year2027Facts, YearReportBuilder. */
    val yearForecast = DataInfo(
        title = "Your 2027",
        body = "Every sign change, retrograde, New and Full Moon and eclipse of 2027 is " +
            "calculated from astronomical data, placed in your houses and timed against your " +
            "own chart. Dates are accurate to about a day, and where a planet's stay runs past " +
            "the year the report says so rather than guessing.",
    )

    /** data/reports/NatalReport.kt. */
    val natalReport = DataInfo(
        title = "Your birth chart report",
        body = "Every sign, house, aspect and element balance in this report is taken directly " +
            "from your calculated birth chart, then written up as one document you can keep. " +
            "Houses appear only when your birth time is known.",
    )

    /** data/reports/CompatFacts, CompatReportBuilder. */
    val compatibilityReport = DataInfo(
        title = "Compatibility report",
        body = "Both charts are calculated from astronomical data, then every classical contact " +
            "between your Sun, Moon, Mercury, Venus, Mars, Jupiter and Saturn is measured, " +
            "along with the elements across both charts. A Moon that may have changed sign on " +
            "a birthday with no birth time is left out rather than guessed.",
    )

    /** NumerologyEngine.personalYear. */
    val numerology = DataInfo(
        title = "Personal year",
        body = "Your birth day and month are combined with the current year and reduced to a " +
            "single digit, the traditional Pythagorean method. The same date always gives the " +
            "same number, naming the theme of your year in numerology's nine-year cycle.",
    )

    /** LocalMoon. */
    val moonPhase = DataInfo(
        title = "The Moon tonight",
        body = "Calculated on your phone with astronomical precision, so it stays current even " +
            "offline. Moonrise, moonset and the tilt of the crescent are worked out for your " +
            "location and agree with published almanac times to within about a minute.",
    )
}
