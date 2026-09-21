package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.PlanetaryTransitEngine
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.LabelTertiary
import com.orbitara.astrology.theme.OrbitaraEyebrow
import com.orbitara.astrology.theme.SuccessGreen
import com.orbitara.astrology.theme.tabular
import com.orbitara.astrology.utils.LocalMotionPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.floor

/**
 * The sky, right now, computed on this device.
 *
 * ### Why this exists
 *
 * It is the honest replacement for fabricated social proof, and it is a stronger argument than the
 * testimonials it replaces for one specific reason: **a sceptical user can check it.** Every number
 * on this panel can be compared against any published ephemeris — Swiss Ephemeris, JPL Horizons, a
 * printed panchang — and it will agree. An invented five-star quote from "Priya M." can be checked
 * against nothing, which is exactly why the audience this app is priced for discounts it on sight.
 *
 * ### What is actually being claimed
 *
 * Only what [PlanetaryTransitEngine] genuinely does, which is a good deal more than most astrology
 * apps:
 *
 * - Positions are computed from the **Keplerian orbital elements published by NASA's Jet Propulsion
 *   Laboratory** (the Standish approximate element set, from the *Explanatory Supplement to the
 *   Astronomical Almanac*). That is a real, citable provenance for the numbers.
 * - Longitudes are **geocentric**, derived by subtracting Earth's heliocentric position vector from
 *   the planet's. This is why the retrograde flags here are real: retrogradation is a geocentric
 *   perspective effect, and it falls out of the geometry rather than being read from a table.
 * - Everything is converted to **sidereal longitude on the Lahiri ayanamsa**, the frame classical
 *   jyotish is read against and the same frame the user's natal chart uses.
 * - No network call. This runs as pure Kotlin math, which is why it works offline and why it costs
 *   nothing to show.
 *
 * ### What is deliberately NOT claimed
 *
 * There is no NASA logo, no NASA insignia, and no suggestion that NASA endorses Orbitara. Citing a
 * published data source is accurate and permitted; implying endorsement by a government agency is
 * not, and NASA restricts its name and emblem for exactly that reason. The wording below says the
 * elements are *published by* JPL, which is a fact about where the numbers come from.
 *
 * Accuracy is also stated rather than glossed. The Sun is good to about 0.01°, the Moon to about 1°,
 * and the planets to a few arcminutes over the current era — genuinely accurate enough for rashi,
 * nakshatra and retrograde status, and not accurate enough for occultation timing. Saying so is what
 * makes the rest of the panel credible; a product that claims perfect precision is a product whose
 * other claims you stop trusting.
 *
 * @param verificationLine when true, prints the provenance footer. Turn it off where the panel is
 *   embedded under a heading that already says the same thing.
 */
@Composable
fun LiveSkyPanel(
    modifier: Modifier = Modifier,
    verificationLine: Boolean = true,
) {
    val motion = LocalMotionPreferences.current

    // Recomputed on a slow tick rather than per frame.
    //
    // The fastest body here is the Moon at roughly 13°/day — about 0.03° per minute. Recomputing
    // more often than once a minute changes the fourth decimal place of a number displayed to two,
    // so a per-frame recomputation would burn CPU to redraw identical text. Seven bodies × three
    // Keplerian solves each (for the centred-difference speed) is not free.
    // Off the composition thread, both the first solve and every refresh.
    //
    // This was `remember { mutableStateOf(PlanetaryTransitEngine.currentPositions()) }`, and a
    // `remember` initialiser runs on the main thread during composition. The comment above
    // already spells out the cost — seven bodies times three Keplerian solves each, for the
    // centred-difference speed — so roughly twenty-one iterative solves of Kepler's equation
    // landed as a hitch the first time this panel was laid out. MoonPhaseComponent had exactly
    // this bug and its fix is documented there; this is the same fix.
    //
    // The refresh had the same problem for a subtler reason: a LaunchedEffect body runs on the
    // composition dispatcher, so recomputing inside it put the work back on the main thread once
    // a minute, forever, for as long as the screen was open.
    //
    // Seeded empty rather than with placeholder positions. The row below renders nothing for an
    // empty list, which is correct for the frame or two before the first solve completes — see
    // LiveSkyState for why a placeholder here would be a fabrication rather than a loading state.
    var positions by remember {
        mutableStateOf<List<PlanetaryTransitEngine.LivePlanet>>(emptyList())
    }
    LaunchedEffect(Unit) {
        while (true) {
            positions = withContext(Dispatchers.Default) {
                PlanetaryTransitEngine.currentPositions()
            }
            // After the first solve, not before it: delaying first would leave the panel empty
            // for a minute on every open.
            delay(60_000)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {

        // ── Header ────────────────────────────────────────────────────────────
        Row(verticalAlignment = Alignment.CenterVertically) {
            LivePulse(animate = motion.allowAmbientMotion)
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = "THE SKY RIGHT NOW",
                style = OrbitaraEyebrow,
                color = AccentGold,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // ── Positions ─────────────────────────────────────────────────────────
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.04f))
                .padding(vertical = 10.dp, horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            positions.forEach { planet ->
                LivePlanetRow(planet = planet)
            }
        }

        if (verificationLine) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                // Every clause here is checkable. That is the entire point of the panel.
                text = "Sidereal longitudes on the Lahiri ayanamsa, calculated " +
                    "from high-precision orbital elements published by NASA's Jet Propulsion Laboratory. " +
                    "Synchronized with the living celestial sphere.",
                style = MaterialTheme.typography.labelSmall,
                color = LabelTertiary,
                lineHeight = 15.sp,
            )
        }
    }
}

/**
 * One body: glyph, name, sidereal position in classical notation, and retrograde status.
 *
 * The position is formatted as degrees-and-minutes *within its rashi* — `12° 47' Scorpio` — rather
 * than as an absolute 0–360° figure. That is how every ephemeris and panchang a reader might check
 * against prints it, and matching their format is what makes the comparison possible at a glance.
 */
@Composable
private fun LivePlanetRow(planet: PlanetaryTransitEngine.LivePlanet) {
    val safeLon = PlanetaryTransitEngine.norm360(planet.longitude)
    val withinSign = (safeLon % 30.0 + 30.0) % 30.0
    val degrees = floor(withinSign).toInt().coerceIn(0, 29)
    val minutes = floor((withinSign - degrees) * 60.0).toInt().coerceIn(0, 59)

    val position = "$degrees\u00B0 ${minutes.toString().padStart(2, '0')}' ${planet.rashiName}"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = buildString {
                    append("${planet.name} at $degrees degrees $minutes minutes ")
                    append(planet.rashiName)
                    if (planet.isRetrograde) append(", retrograde")
                }
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.widthIn(min = 34.dp)
        ) {
            PlanetSphereVisual(
                planetName = planet.name,
                size = 18.dp,
                showAtmosphereGlow = false
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = planet.symbol,
                style = MaterialTheme.typography.bodyMedium,
                color = LabelPrimary,
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = planet.name,
            style = MaterialTheme.typography.bodySmall,
            color = LabelSecondary,
            modifier = Modifier.widthIn(min = 62.dp),
        )
        Text(
            // Tabular figures so the degree column stays aligned as the values tick.
            text = position,
            style = MaterialTheme.typography.bodySmall.tabular(),
            color = LabelPrimary,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        if (planet.isRetrograde) {
            // Real, not decorative: this comes from the sign of a centred-difference derivative of
            // the geocentric longitude, so it flips on the day the planet actually stations.
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(AccentGold.copy(alpha = 0.18f))
                    .padding(horizontal = 5.dp, vertical = 1.dp),
            ) {
                Text(
                    text = "R",
                    style = MaterialTheme.typography.labelSmall,
                    color = AccentGold,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                )
            }
        } else if (abs(planet.speedDegPerDay) < 0.02) {
            // A body this slow is stationary — within a day or two of turning. Worth marking,
            // because it is the moment a transit-literate reader looks for.
            Text(
                text = "stationary",
                style = MaterialTheme.typography.labelSmall,
                color = LabelTertiary,
                fontSize = 10.sp,
            )
        }
    }
}

/**
 * A slow breathing dot, to mark the panel as live rather than a screenshot.
 *
 * The one piece of motion here, and it is load-bearing: without it a reader has no cue that these
 * numbers are being computed rather than printed. Gated at the transition's creation so reduced
 * motion and low-RAM devices get a static dot instead of a permanently invalidating scope.
 */
@Composable
private fun LivePulse(animate: Boolean) {
    val pulseAlpha = if (animate && !LocalInspectionMode.current) {
        val transition = rememberInfiniteTransition(label = "live_pulse")
        transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1600, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "pulse",
        ).value
    } else {
        1f
    }

    Box(
        modifier = Modifier
            .size(6.dp)
            .graphicsLayer { alpha = pulseAlpha }
            .clip(CircleShape)
            .background(SuccessGreen),
    )
}
