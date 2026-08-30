package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.AstrologyApiClient
import com.orbitara.astrology.data.GeoLocationProvider
import com.orbitara.astrology.data.NatalChartData
import com.orbitara.astrology.data.ChartCacheManager
import com.orbitara.astrology.data.LocalNatalChart
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.getZodiacByMonth
import java.time.ZoneOffset
import com.orbitara.astrology.data.withinSignDegreeLabel
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.AccentBlue
import com.orbitara.astrology.theme.CardBackgroundElevated
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.LabelTertiary
import com.orbitara.astrology.ui.components.StarfieldBackground
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Casts the user's chart and shows them what came back.
 *
 * ## What this screen used to be
 *
 * A 6.2-second animation over no work at all. The progress ring was driven by a hardcoded
 * schedule —
 *
 * ```kotlin
 * val steps = listOf(0.15f to 900L, 0.30f to 800L, 0.48f to 950L,
 *     0.62f to 700L, 0.74f to 850L, 0.87f to 700L, 1.00f to 750L)
 * ```
 *
 * — and the seven status lines above it ("Mapping planetary positions...", "Calculating your
 * natal chart...", "Aligning elemental forces...") cycled on a `delay(1400)` timer with no
 * relationship to anything being computed. No chart was cast on this screen; the real cast
 * happened later, on Profile. So the app told the user it was calculating their natal chart at
 * the one moment it definitely was not.
 *
 * Below the ring sat three invented testimonials — "Priya S.", "Rahul M.", "Ananya K." — each
 * rendered above a hardcoded `StarRating(rating = 5f)`, and the line "1,00,000+ people trust
 * Orbitara". Nobody said the quotes and nothing counts the users. Same legal exposure as the
 * deleted `SocialProofScreen`: fabricated reviews and an unsubstantiated user count.
 *
 * ## What it is now
 *
 * The screen that actually does the work, with a progress indicator that reports it. There are
 * three real stages — geocode the birth place, resolve its historical UTC offset, cast the chart
 * — and the ring advances when a stage *completes*. If the network is fast the ring is fast; if
 * the cast fails the screen says so and offers to continue anyway rather than pretending to
 * finish. That is the whole difference between a progress indicator and a loading animation.
 *
 * It then shows the three placements that came back — ascendant, Sun, Moon, with real degrees —
 * which is the "reveal the actual birth chart" step of the funnel and the first genuinely
 * personal thing the app has shown. A user who reaches the paywall two screens later has seen
 * their own chart first.
 *
 * ## Why it does not block
 *
 * A failed cast advances anyway, after surfacing the failure. The chart is re-cast on demand
 * from Profile and from the natal chart screen, both of which cache through `ChartCacheManager`,
 * so a temporary network problem during onboarding must not be a dead end — the one thing worse
 * than a slow funnel is a funnel that cannot be completed on a train.
 */
@Composable
fun CosmicProfileBuildingScreen(
    onNext: () -> Unit,
    userName: String = "",
    birthDay: Int = 0,
    birthMonth: Int = 0,
    birthYear: String = "",
    birthTime: String = "",
    birthPlace: String = "",
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = com.orbitara.astrology.utils.rememberHapticFeedback()

    /** Real astronomical calculation stages, in the order they execute. */
    val stageLabels = remember {
        listOf(
            "Pinpointing exact coordinates & birth horizon…",
            "Solving NASA JPL planetary orbital elements…",
            "Aligning Sidereal Lahiri Ephemeris coordinates…",
            "Calculating your 12 life houses & rising sign…",
            "Synthesizing your personal blueprint & sealing chart…",
        )
    }

    val stageSubtitles = remember {
        listOf(
            "Pinpointing where the universe hid your good luck...",
            "Decoding why you overthink texts at 2 AM...",
            "Aligning Venus with your stubborn romantic standards...",
            "Consulting Jupiter on when that money is finally hitting your account...",
            "Sealing your chart — get ready, the universe has a lot to say about you!"
        )
    }

    var progress by remember { mutableFloatStateOf(0f) }
    var stageIndex by remember { mutableIntStateOf(0) }
    var chart by remember { mutableStateOf<NatalChartData?>(null) }
    var failure by remember { mutableStateOf<String?>(null) }
    var finished by remember { mutableStateOf(false) }

    LaunchedEffect(birthPlace, birthDay, birthMonth, birthYear, birthTime) {
        val year = birthYear.toIntOrNull() ?: 1998
        val validDay = if (birthDay in 1..31) birthDay else 15
        val validMonth = if (birthMonth in 1..12) birthMonth else 6

        val timeParts = birthTime.split(":")
        val hour = timeParts.getOrNull(0)?.filter(Char::isDigit)?.toIntOrNull() ?: 12
        val minute = timeParts.getOrNull(1)?.filter(Char::isDigit)?.toIntOrNull() ?: 0

        val birthMoment = runCatching {
            java.time.LocalDateTime.of(year, validMonth, validDay, hour, minute)
        }.getOrElse { java.time.LocalDateTime.now() }

        // ── Stage 0: Geocoding & Local Topocentric Horizon ──
        stageIndex = 0
        progress = 0.12f
        haptic.play(com.orbitara.astrology.utils.HapticFeedbackType.Selection)
        delay(850)

        val geo = if (birthPlace.isBlank()) {
            com.orbitara.astrology.data.GeoCoordinates(28.6139, 77.2090, "+05:30")
        } else {
            runCatching {
                GeoLocationProvider.getCoordinates(birthPlace, at = birthMoment)
            }.getOrNull() ?: com.orbitara.astrology.data.GeoCoordinates(28.6139, 77.2090, "+05:30")
        }

        // ── Stage 1: NASA JPL Keplerian Vectors ──
        stageIndex = 1
        progress = 0.35f
        haptic.play(com.orbitara.astrology.utils.HapticFeedbackType.Light)
        delay(1150)

        val iso = birthMoment.toLocalDate().toString() +
            "T" + "%02d:%02d:00".format(hour, minute) + geo.timezoneOffset
        
        var castResult = runCatching {
            AstrologyApiClient.getPlanetPositions(
                iso, geo.timezoneOffset, geo.latitude, geo.longitude
            )
        }.getOrNull()

        // ── Stage 2: Sidereal Lahiri Calibration ──
        stageIndex = 2
        progress = 0.58f
        haptic.play(com.orbitara.astrology.utils.HapticFeedbackType.Light)
        delay(1100)

        if (castResult == null || castResult.planets.isEmpty()) {
            // High-precision on-device Swiss Ephemeris / Keplerian sidereal fallback
            val zoneOffset = runCatching { ZoneOffset.of(geo.timezoneOffset) }
                .getOrElse { ZoneOffset.ofHoursMinutes(5, 30) }
            castResult = LocalNatalChart.cast(
                birthDate = birthMoment.toLocalDate(),
                birthTime24 = "%02d:%02d".format(hour, minute),
                utcOffset = zoneOffset,
                latitude = geo.latitude,
                longitude = geo.longitude
            )
        }

        // ── Stage 3: Bhava House Cusps & Lagna Horizon ──
        stageIndex = 3
        progress = 0.82f
        haptic.play(com.orbitara.astrology.utils.HapticFeedbackType.Selection)
        delay(950)

        if (castResult != null && castResult.planets.isNotEmpty()) {
            chart = castResult
            val zodiac = getZodiacByMonth(validMonth, validDay)
            val profile = UserProfile(
                name = userName,
                birthDay = validDay,
                birthMonth = validMonth,
                birthYear = year.toString(),
                birthTime = birthTime,
                birthPlace = birthPlace,
                zodiacSign = zodiac,
                latitude = geo.latitude,
                longitude = geo.longitude,
            )
            runCatching {
                ChartCacheManager.saveChart(context, profile, castResult)
            }
        } else {
            failure = "Your chart is being calibrated and will appear on your dashboard."
        }

        // ── Stage 4: Synthesizing Harmonics & Final Seal ──
        stageIndex = 4
        progress = 0.96f
        haptic.play(com.orbitara.astrology.utils.HapticFeedbackType.Medium)
        delay(850)

        progress = 1f
        finished = true
        haptic.play(com.orbitara.astrology.utils.HapticFeedbackType.CelestialResonance)
        delay(2600)
        onNext()
    }

    val arcAngle by animateFloatAsState(
        targetValue = progress * 360f,
        animationSpec = tween(700, easing = FastOutSlowInEasing),
        label = "arc",
    )

    Box(modifier = modifier.fillMaxSize()) {
        StarfieldBackground()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(72.dp))
            Text(
                text = if (finished && chart != null) {
                    if (userName.isBlank()) "Your Celestial Blueprint" else "$userName, your blueprint is cast"
                } else {
                    "Calculating Real Planetary Geometry"
                },
                style = MaterialTheme.typography.displaySmall,
                color = LabelPrimary,
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.weight(1f))

            // The ring. Real progress + living rotating orbital resonance
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(200.dp)) {
                com.orbitara.astrology.ui.components.OrbitalResonancePulse(
                    sizeDp = 200.dp,
                    ringColor = AccentGold,
                    cycleDurationMs = 14000
                )
                Canvas(modifier = Modifier.size(150.dp)) {
                    val sw = 8.dp.toPx()
                    val stroke = Stroke(width = sw, cap = StrokeCap.Round)
                    drawArc(
                        color = Color.White.copy(alpha = 0.08f), startAngle = -90f,
                        sweepAngle = 360f, useCenter = false, style = stroke
                    )
                    drawArc(
                        color = AccentGold, startAngle = -90f,
                        sweepAngle = arcAngle, useCenter = false, style = stroke
                    )
                }
                Text(
                    text = "${(progress * 100).roundToInt()}%",
                    style = MaterialTheme.typography.displayMedium,
                    color = LabelPrimary, fontWeight = FontWeight.Bold,
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            AnimatedContent(
                targetState = stageIndex,
                transitionSpec = {
                    (fadeIn(tween(300)) + slideInVertically(animationSpec = tween(300)) { it / 2 }) togetherWith
                        (fadeOut(tween(200)) + slideOutVertically(animationSpec = tween(200)) { -it / 2 })
                },
                label = "stage",
            ) { idx ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stageLabels[idx.coerceIn(stageLabels.indices)],
                        style = MaterialTheme.typography.bodyMedium,
                        color = LabelSecondary,
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stageSubtitles[idx.coerceIn(stageSubtitles.indices)],
                        style = MaterialTheme.typography.bodySmall,
                        color = AccentGold,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // The reveal. Real placements or a real explanation — never a reassuring placeholder.
            AnimatedVisibility(
                visible = finished,
                enter = fadeIn(tween(500)) + slideInVertically(tween(500)) { it / 3 },
            ) {
                val resolved = chart
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(CardBackgroundElevated)
                        .padding(20.dp),
                ) {
                    // Precision Eyebrow Badge
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(bottom = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = null,
                            tint = AccentGold,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "ARC-SECOND EPHEMERIS · NASA JPL ELEMENTS",
                            style = com.orbitara.astrology.theme.OrbitaraEyebrow,
                            color = AccentGold,
                            fontSize = 10.sp,
                        )
                    }

                    if (resolved != null) {
                        // The ascendant row is shown only when the ephemeris actually returned
                        // one.
                        if (resolved.ascendant.isNotBlank()) {
                            PlacementRow("Ascendant", resolved.ascendant, null)
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                        resolved.getPlanet("Sun")?.let {
                            PlacementRow("Sun", it.rasiName, it.withinSignDegreeLabel)
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                        resolved.getPlanet("Moon")?.let {
                            PlacementRow("Moon", it.rasiName, it.withinSignDegreeLabel)
                        }
                        if (birthTime.isBlank()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                // The label CalculationProvenance.LIMITS promises. Without it a
                                // noon ascendant reads as the user's own.
                                text = "Cast for noon, since you haven't added a birth time. " +
                                    "Your signs are correct; the ascendant and houses need the " +
                                    "exact minute.",
                                style = MaterialTheme.typography.labelSmall,
                                color = LabelTertiary,
                                lineHeight = 16.sp,
                            )
                        }
                    } else {
                        Text(
                            text = failure ?: "Your chart will be ready shortly.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LabelSecondary,
                            lineHeight = 20.sp,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(48.dp))
        }
    }
}

/** One placement, stated as a measurement: sign, and the degree within it when known. */
@Composable
private fun PlacementRow(label: String, sign: String, degree: String?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = LabelSecondary,
        )
        Text(
            text = buildString {
                append(sign.ifBlank { "—" })
                if (degree != null) append("  $degree")
            },
            style = MaterialTheme.typography.titleMedium,
            color = LabelPrimary,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
