package com.orbitara.astrology.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.LiveSkyState
import com.orbitara.astrology.data.PlanetPosition
import com.orbitara.astrology.data.withinSignDegreeLabel
import com.orbitara.astrology.theme.AccentTeal
import com.orbitara.astrology.theme.CosmicRadius
import com.orbitara.astrology.theme.CosmicSpacing
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.OrbitaraTechnical
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.LabelTertiary
import com.orbitara.astrology.theme.SeparatorColor
import com.orbitara.astrology.theme.SystemDarkElevated
import com.orbitara.astrology.theme.SystemDarkGrouped
import com.orbitara.astrology.theme.pressable

/**
 * The live sky module's three honest states.
 *
 * Kept together in one file because their correctness is a property of the *set*: the reason
 * the fabricated-position bug survived so long is that the placeholder lived in the data layer
 * (`PreGeneratedContent.weatherPlanets`) while the rendering lived on two screens, so no single
 * file was visibly wrong. Here, the unavailable state sits next to the live one and any future
 * edit that tries to render a position without a [LiveSkyState.Live] has to add a branch that
 * is obviously a lie.
 *
 * See [LiveSkyState] for the full account of what was being fabricated and why it mattered.
 */

/** Glyph for a body. Classical domain, not decoration — the icon carries meaning. */
private fun glyphFor(name: String): String = when (name.lowercase()) {
    "sun" -> "\u2609"
    "moon" -> "\u263D"
    "mercury" -> "\u263F"
    "venus" -> "\u2640"
    "mars" -> "\u2642"
    "jupiter" -> "\u2643"
    "saturn" -> "\u2644"
    "rahu" -> "\u260A"
    "ketu" -> "\u260B"
    "uranus" -> "\u2645"
    "neptune" -> "\u2646"
    "pluto" -> "\u2647"
    else -> "\u2022"
}

/**
 * Skeleton for the moment before the sky is known.
 *
 * A shimmer rather than a spinner, and specifically a shimmer *in the shape of the content* —
 * three planet cards. That is the iOS convention because it communicates what is coming as
 * well as that something is coming, so the layout does not jump when the real row arrives.
 */
@Composable
fun LiveSkyLoadingRow(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = CosmicSpacing.Medium.dp)
            // One announcement for the whole row. Without this a screen reader reads three
            // identical decorative placeholders, which is noise standing in for information.
            .clearAndSetSemantics { contentDescription = "Loading current sky positions" },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        repeat(3) {
            Column(
                modifier = Modifier
                    .width(104.dp)
                    .clip(RoundedCornerShape(CosmicRadius.Medium.dp))
                    .background(SystemDarkGrouped)
                    .padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ShimmerCircle(diameter = 28.dp)
                Spacer(modifier = Modifier.height(10.dp))
                ShimmerBlock(height = 11.dp)
                Spacer(modifier = Modifier.height(6.dp))
                ShimmerBlock(width = 52.dp, height = 9.dp)
            }
        }
    }
}

/**
 * What the user sees when the sky genuinely cannot be computed.
 *
 * ## Why this is a full card and not a toast
 *
 * The module it replaces occupies real estate on the landing screen, and silently collapsing
 * it would leave a reader assuming the app has nothing to say today rather than understanding
 * that a fetch failed. The card states the situation, says explicitly that Orbitara is not
 * substituting placeholder positions — which is the differentiating promise, so it is worth
 * spending a line on — and offers the one action that resolves it.
 *
 * Deliberately not styled as an error. No red, no warning triangle. Nothing has gone wrong
 * with the user's account or their chart; the sky is simply not known this second. An alarming
 * treatment would imply otherwise and is the reason so many apps prefer to fake the data.
 */
@Composable
fun LiveSkyUnavailableCard(
    reason: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IosGroupedCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(SystemDarkElevated),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudOff,
                    contentDescription = null,
                    tint = LabelSecondary,
                    modifier = Modifier.size(17.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Live sky data unavailable",
                    style = MaterialTheme.typography.titleSmall,
                    color = LabelPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = LabelSecondary,
                    lineHeight = 18.sp,
                )
                Spacer(modifier = Modifier.height(12.dp))
                // The haptic is played by `pressable` inside RetryPill, so it is not repeated
                // here — two haptics on one tap reads as a stutter.
                RetryPill(onClick = onRetry)
            }
        }
    }
}

/**
 * A small, calm retry control.
 *
 * Press feedback comes from [pressable], which is the shared token — this used to declare its own
 * interaction source and scale animation, as did [LivePlanetCard] below and the actions in
 * `SystemNoticeCard`, with three slightly different scale values between them. See the KDoc on
 * `Modifier.pressable`.
 */
@Composable
private fun RetryPill(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            // 48dp minimum height. The padding alone gave this about 34dp, which is below both
            // Android's accessibility minimum and WCAG 2.5.5 — and this is a recovery control, so
            // the person reaching for it is already having a bad time. defaultMinSize rather than
            // a fixed height so it still grows with a large font scale instead of clipping.
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(CosmicRadius.Full.dp))
            .background(SystemDarkElevated)
            .border(1.dp, SeparatorColor, RoundedCornerShape(CosmicRadius.Full.dp))
            .pressable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = null,
            tint = AccentTeal,
            modifier = Modifier.size(14.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "Try again",
            style = MaterialTheme.typography.labelLarge,
            color = AccentTeal,
            fontWeight = FontWeight.Medium,
        )
    }
}

/**
 * The real thing: computed positions, with their provenance stated underneath.
 *
 * The provenance line is not a badge. It says which of two real computations produced these
 * numbers, because they differ in what they can show — the on-device solver has no nakshatra
 * or house data — and because a reader who wants to check the chart against a panchang needs
 * to know what they are checking. See [com.orbitara.astrology.data.CalculationProvenance].
 */
@Composable
fun LiveSkyPlanetRow(
    sky: LiveSkyState.Live,
    onSelect: (PlanetPosition) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = CosmicSpacing.Medium.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(sky.planets, key = { it.name }) { planet ->
                LivePlanetCard(planet = planet, onClick = { onSelect(planet) })
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = when (sky.source) {
                LiveSkyState.Source.ON_DEVICE ->
                    "Live \u00B7 computed on this device \u00B7 sidereal, Lahiri"
                LiveSkyState.Source.EPHEMERIS_SERVICE ->
                    "Live \u00B7 ephemeris \u00B7 sidereal, Lahiri"
            },
            style = MaterialTheme.typography.labelSmall,
            color = LabelTertiary,
            modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp),
        )
    }
}

/**
 * One body, one card.
 *
 * Shows the degree within the sign when — and only when — there is a real longitude behind it.
 * [withinSignDegreeLabel] returns null for a zero longitude precisely so this cannot print
 * "0° 00'" for a body whose position was never computed, and the retrograde mark appears only
 * from a real speed sign rather than as decoration.
 */
@Composable
private fun LivePlanetCard(
    planet: PlanetPosition,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val degreeLabel = planet.withinSignDegreeLabel

    // One coherent sentence for a screen reader instead of four disconnected labels.
    val spoken = buildString {
        append(planet.name)
        append(" in ")
        append(planet.rasiName)
        degreeLabel?.let { append(", at $it") }
        if (planet.isRetrograde) append(", retrograde")
    }

    Column(
        modifier = modifier
            .width(104.dp)
            .clip(RoundedCornerShape(CosmicRadius.Medium.dp))
            .background(SystemDarkGrouped)
            .pressable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 12.dp)
            // clearAndSetSemantics after pressable, so the merged node keeps the button role and
            // the click action while replacing the four child labels with one spoken sentence.
            .clearAndSetSemantics {
                contentDescription = spoken
                role = Role.Button
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = glyphFor(planet.name),
            fontSize = 22.sp,
            color = AccentTeal,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = planet.name,
            style = MaterialTheme.typography.labelLarge,
            color = LabelPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = planet.rasiName,
            style = MaterialTheme.typography.labelSmall,
            color = LabelSecondary,
            maxLines = 1,
        )
        if (degreeLabel != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = degreeLabel,
                    style = OrbitaraTechnical,
                    color = LabelTertiary,
                )
                if (planet.isRetrograde) {
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "\u211E",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFFF9F0A),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
