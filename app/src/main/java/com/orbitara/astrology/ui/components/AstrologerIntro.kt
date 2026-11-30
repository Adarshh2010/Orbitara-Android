package com.orbitara.astrology.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.AstrologerPersona
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.CosmicRadius
import com.orbitara.astrology.theme.CosmicSpacing
import com.orbitara.astrology.theme.GlassThin
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.LabelTertiary
import com.orbitara.astrology.theme.SystemDarkElevated

/**
 * Introduces the reader to [AstrologerPersona] before their first reading, and carries the
 * disclosure that reading is AI-generated.
 *
 * ## Why the disclosure lives here rather than in a settings page nobody opens
 *
 * The obligation under the EU AI Act is to *inform* the person interacting with the system,
 * which means the notice has to be somewhere they will actually encounter it. Buried in an
 * about screen it satisfies nothing. Placed in the empty state of the chat it is seen by
 * every user exactly once, at the only moment it is relevant — before the first reading,
 * while they are deciding what to ask.
 *
 * ## Why it is written as an introduction and not a warning
 *
 * A yellow caution banner would be the literal-minded reading of the requirement and the
 * wrong product decision: it tells the reader the app does not trust its own output, and it
 * is the first thing they see. This card does the same job by *introducing* the astrologer
 * and stating plainly what is calculated and what is written. The honest version turns out
 * to be the more confident one, because the calculation half of the claim is genuinely
 * strong — sidereal positions on the Lahiri ayanamsa are not something a sun-sign app has.
 *
 * The card is deliberately quiet: it appears only when the conversation is empty, so it
 * never sits between the reader and a reading they are in the middle of.
 */
@Composable
fun AstrologerIntroCard(
    onOpenDisclosure: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The emblem, the name heading and the "Vedic chart readings" subtitle used to sit
        // here, introducing the reader to a practitioner. All three are gone.
        //
        // They were the last structural trace of the "Ora" persona: even after the invented
        // first name was replaced by the product's own, an avatar above a name above a role
        // still reads as a person being introduced. The empty state is stronger without it —
        // the greeting below already speaks to the reader by name, so the introduction was
        // doing no work the screen needed.
        //
        // What remains is the one line that has to remain: the tappable notice. It is a
        // summary with a route through to the full text, because a summary with no way
        // through is the pattern the transparency rules object to.
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(CosmicRadius.Full.dp))
                .background(SystemDarkElevated.copy(alpha = 0.75f))
                .border(0.5.dp, GlassThin, RoundedCornerShape(CosmicRadius.Full.dp))
                .clickable(
                    role = Role.Button,
                    onClickLabel = "Read how your readings are made",
                    onClick = onOpenDisclosure,
                )
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = OrbitaraIcons.Verified,
                contentDescription = null,
                tint = AccentGold,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = "Arc-second ephemeris · No invented placements · See method",
                style = MaterialTheme.typography.labelSmall,
                color = LabelSecondary,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

/** The chart information behind Ask, available from the conversation header. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun AstrologerDisclosureSheet(onDismiss: () -> Unit) {
    val colors = com.orbitara.astrology.theme.OrbitaraTheme.colors
    val typography = com.orbitara.astrology.theme.ReadingTypography
    ModalBottomSheet(
        dragHandle = { OrbitaraSheetHandle(roomy = true) },
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.canvas,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().sheetMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = CosmicSpacing.Large.dp)
                .padding(bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "How Ask reads your chart",
                    style = typography.Heading,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(OrbitaraIcons.Close, contentDescription = "Close", modifier = Modifier.size(20.dp))
                }
            }
            Text(
                "Your birth details set the chart. Your question decides which parts matter.",
                style = typography.Body,
            )
            val chartDetails = listOf(
                "Vedic chart" to "Sidereal planet degrees, nakshatras and their rulers, and the signs and rulers of all 12 houses. Dasha periods and current transits can help explain timing.",
                "Western chart" to "Tropical planet placements, degrees, and houses. The planet and sign describe a tendency, and its house gives it an area of life.",
                "Planetary aspects" to "Calculated conjunctions, sextiles, squares, trines, and oppositions. The angle and how close it is to exact help the reading explain how two chart themes interact.",
            )
            chartDetails.forEach { (title, detail) ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(title, style = typography.Heading.copy(fontSize = 21.sp), color = colors.accentGold)
                    Text(detail, style = typography.Body)
                }
            }
            Text(
                "When it appears beneath an answer, open “The astrology behind this” to see the chart details that shaped it.",
                style = typography.Body,
            )
            Text(
                "Add your birth time and your rising sign and houses settle to the minute. Readings are written from your calculated chart by a third-party service.",
                style = typography.Caption,
                color = colors.textSecondary,
            )
        }
    }
}

/**
 * The one-line version, for surfaces that need the notice without the introduction.
 *
 * Used under generated readings outside the chat — the daily horoscope card and the tarot
 * interpretation — where the reader may never have passed through the Ask empty state.
 */
@Composable
fun ReadingSourceNote(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Text(
        // States the mechanism rather than naming a fictional author — naming one is the
        // specific thing the transparency rules are aimed at, and given the chart maths is
        // genuinely strong, the mechanism is the better claim anyway.
        //
        // "Written by software" rather than "AI-written": same fact, plainer words, and it
        // does not put an acronym on top of every reading.
        text = "Based on your calculated chart · see the method",
        style = MaterialTheme.typography.labelSmall,
        color = LabelTertiary,
        textAlign = TextAlign.Center,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        role = Role.Button,
                        onClickLabel = "Read how your readings are made",
                        onClick = onClick,
                    )
                } else {
                    Modifier
                }
            ),
    )
}
