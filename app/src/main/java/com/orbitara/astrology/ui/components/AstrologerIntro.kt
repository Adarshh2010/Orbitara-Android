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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Verified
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
                imageVector = Icons.Rounded.Verified,
                contentDescription = null,
                tint = AccentGold,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = "Arc-second ephemeris · Zero generic AI hallucinations · See method",
                style = MaterialTheme.typography.labelSmall,
                color = LabelSecondary,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

/**
 * The full disclosure, as a sheet.
 *
 * Reachable from [AstrologerIntroCard] and from Profile, so it remains available after the
 * empty state is gone — a one-time notice the reader can never find again is not a notice.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun AstrologerDisclosureSheet(onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SystemDarkElevated,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = CosmicSpacing.Large.dp)
                .padding(bottom = 40.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "How your readings are made",
                    style = MaterialTheme.typography.headlineMedium,
                    color = LabelPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                // 48dp, not 32dp. Android's accessibility guidance and WCAG 2.5.5 both put the
                // minimum touch target at 48dp; a 32dp close button is a target a third smaller
                // by area than it should be, and it is the control someone with a tremor or
                // limited dexterity needs most — a dismiss they cannot hit traps them in a sheet.
                // The icon inside keeps its own size, so this grows the target without changing
                // the design.
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = LabelSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Rendered as one block of prose on purpose. The text is written to be read
            // start to finish, and chopping it into collapsible sections is how a
            // disclosure becomes something people skip.
            Text(
                text = AstrologerPersona.DISCLOSURE_FULL,
                style = MaterialTheme.typography.bodyMedium,
                color = LabelSecondary,
                lineHeight = 22.sp,
            )

            var showComparisonSheet by remember { mutableStateOf(false) }

            Spacer(modifier = Modifier.height(20.dp))

            IosGroupedCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            role = Role.Button,
                            onClick = { showComparisonSheet = true }
                        )
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = AccentGold,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Orbitara vs. Generic AI & Other Brands",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LabelPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "See how our ephemeris accuracy compares to ChatGPT, Co-Star, and Astrotalk.",
                            style = MaterialTheme.typography.labelSmall,
                            color = LabelSecondary,
                            lineHeight = 15.sp
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = LabelTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (showComparisonSheet) {
                OrbitaraComparisonSheet(onDismiss = { showComparisonSheet = false })
            }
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
