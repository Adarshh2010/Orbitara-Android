package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.data.ChartCacheManager
import com.orbitara.astrology.data.CosmicOracleManager
import com.orbitara.astrology.data.NatalChartData
import com.orbitara.astrology.data.NatalChartPhase
import com.orbitara.astrology.data.NatalChartResult
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.getNatalChart
import com.orbitara.astrology.data.getZodiacByMonth
import com.orbitara.astrology.data.hasUnknownBirthTime
import com.orbitara.astrology.data.withinSignDegreeLabel
import com.orbitara.astrology.theme.AccentIvory
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.LabelTertiary
import com.orbitara.astrology.theme.OrbitaraEyebrow
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.SeparatorColor
import com.orbitara.astrology.theme.CosmicVideo
import com.orbitara.astrology.theme.SystemDarkBackground
import com.orbitara.astrology.theme.serifHeadline
import com.orbitara.astrology.ui.components.StarfieldBackground
import com.orbitara.astrology.ui.components.VideoBackground
import com.orbitara.astrology.ui.components.CosmicPulse
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.ui.components.CelestialNatalSealVisual
import com.orbitara.astrology.utils.EntranceMotion
import com.orbitara.astrology.utils.entrance
import com.orbitara.astrology.utils.rememberEntranceProgress

/**
 * The moment the app earns the paywall: the chart is cast, then one true thing is said.
 *
 * ## What this replaces, and why two screens became one
 *
 * Onboarding used to end with `CosmicProfileBuildingScreen` (cast the chart, show three
 * placements) followed by `TeaserReadingScreen` (three "INCLUDED" rows restating the sun sign,
 * then six padlocked "PREMIUM" rows) and only then the paywall. That is two asks for money in a
 * row, and the first one had nothing behind it — see
 * [CosmicOracleManager.generateOnboardingHook] for the full account of what was on that screen.
 *
 * They are one screen now because the drama and its payoff belong in one uninterrupted
 * sequence. The old flow built tension with a progress ring and then made the user tap a button
 * before anything was said, which discharges it. Here the ring resolves, the placements land,
 * and the observation arrives on the same screen without an interaction in between.
 *
 * Net effect on the funnel: one fewer step, and the screen before the paywall is now the most
 * personal thing in the product rather than a second paywall.
 *
 * ## The work is real
 *
 * Inherited wholesale from `CosmicProfileBuildingScreen`, which was already honest about this
 * and must not regress: there are three genuine stages — geocode the birth place, resolve the
 * historical UTC offset for that date, cast the chart — and the ring advances when a stage
 * *completes*. A fast network means a fast ring. A failure says so and offers to continue,
 * because the chart is re-cast on demand from Profile and a train tunnel must not be a dead end.
 *
 * The hook is fetched only after the chart lands, and deliberately not raced with it: the
 * observation is generated *from* the cached chart, so requesting it early would produce a
 * reading of a chart that does not exist yet — which is the exact class of fabrication the
 * prompt work in this pass exists to remove.
 *
 * ## Why the hook can be absent, and what happens then
 *
 * [CosmicOracleManager.generateOnboardingHook] returns null on a network failure or an
 * unusable response, and this screen falls back to the reader's **actual placements** rather
 * than to a generic sentence. A canned "you are a deep thinker" in this position would be
 * indistinguishable from a real reading and would poison the credibility of every real one
 * after it. Real degrees are a weaker hook and a stronger product.
 */
@Composable
fun ChartRevealScreen(
    onNext: () -> Unit,
    userName: String = "",
    birthDay: Int = 0,
    birthMonth: Int = 0,
    birthYear: String = "",
    birthTime: String = "",
    birthPlace: String = "",
    coreFocus: String = "",
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    /** Real stages reported by the shared natal-chart pipeline. */
    val stageLabels = remember {
        listOf(
            "Checking for your saved chart",
            "Locating your birth place and time zone",
            "Calculating planetary positions",
        )
    }

    var stageIndex by remember { mutableIntStateOf(0) }
    var chart by remember { mutableStateOf<NatalChartData?>(null) }
    var failure by remember { mutableStateOf<String?>(null) }
    var cast by remember { mutableStateOf(false) }

    var hook by remember { mutableStateOf<String?>(null) }
    var hookSettled by remember { mutableStateOf(false) }

    LaunchedEffect(birthPlace, birthDay, birthMonth, birthYear, birthTime) {
        val zodiac = if (birthMonth in 1..12 && birthDay in 1..31) {
            getZodiacByMonth(birthMonth, birthDay)
        } else null
        val profile = UserProfile(
            name = userName,
            birthDay = birthDay,
            birthMonth = birthMonth,
            birthYear = birthYear,
            birthTime = birthTime,
            birthPlace = birthPlace,
            zodiacSign = zodiac,
            coreFocus = coreFocus,
        )

        val result = runCatching {
            getNatalChart(profile) { phase ->
                stageIndex = when (phase) {
                    NatalChartPhase.CheckingSaved -> 0
                    NatalChartPhase.LocatingBirthPlace -> 1
                    NatalChartPhase.CalculatingPositions -> 2
                }
            }
        }.getOrElse { NatalChartResult.ServiceUnavailable }

        when (result) {
            is NatalChartResult.Success -> {
                chart = result.chart
                ChartCacheManager.saveChart(context, profile, result.chart)
            }
            NatalChartResult.IncompleteBirthData ->
                failure = "Add a valid birth date and place to cast your chart."
            NatalChartResult.UnresolvedBirthPlace ->
                failure = "Couldn't find \"$birthPlace\". You can correct it in Profile."
            NatalChartResult.ServiceUnavailable ->
                failure = "Your chart couldn't be cast right now. Nothing has been guessed."
        }
        cast = true

        if (result is NatalChartResult.Success) {
            com.orbitara.astrology.utils.SoundEffectEngine.playUnlock()
            com.orbitara.astrology.utils.HapticManager.performMysticPulse(context)
            hook = runCatching {
                CosmicOracleManager.generateOnboardingHook(profile, context)
            }.getOrNull()
        }
        hookSettled = true
    }

    val entrance = rememberEntranceProgress()

    Box(modifier = modifier.fillMaxSize().background(SystemDarkBackground)) {
        VideoBackground(
            rawResId = CosmicVideo.GALAXY_GOLD,
            modifier = Modifier.matchParentSize(),
            overlayColor = CosmicVideo.GALAXY_GOLD_SCRIM
        )
        com.orbitara.astrology.ui.components.StarfieldBackground(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(48.dp))

            Text(
                text = if (cast && chart != null) "YOUR CHART" else "CASTING",
                style = OrbitaraEyebrow,
                color = AccentIvory.copy(alpha = 0.7f),
                modifier = Modifier.entrance(0, entrance),
            )

            Spacer(Modifier.weight(1f))

            // ── While casting: the ring and the current stage ──────────────
            //
            // Removed once the cast finishes rather than merely hidden. A 160dp node holding
            // layout space under the reveal would push the observation off centre on a short
            // viewport, which is the one place on this screen where vertical position matters.
            if (!cast) {
                CosmicPulse(
                    size = 92.dp,
                    color = AccentIvory,
                    label = stageLabels[stageIndex.coerceIn(stageLabels.indices)],
                )

                Spacer(Modifier.height(40.dp))

                AnimatedContent(
                    targetState = stageIndex,
                    transitionSpec = {
                        (fadeIn(tween(EntranceMotion.DurationMs)) +
                            slideInVertically(tween(EntranceMotion.DurationMs)) { it / 3 }) togetherWith
                            (fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 3 })
                    },
                    label = "stage",
                ) { index ->
                    Text(
                        text = stageLabels[index.coerceIn(stageLabels.indices)],
                        style = MaterialTheme.typography.bodyMedium,
                        color = LabelSecondary,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            // ── The placements ────────────────────────────────────────────
            AnimatedVisibility(
                visible = cast,
                enter = fadeIn(tween(EntranceMotion.DurationMs, easing = EntranceMotion.Easing)) +
                    slideInVertically(
                        tween(EntranceMotion.DurationMs, easing = EntranceMotion.Easing)
                    ) { it / 4 },
            ) {
                val resolved = chart
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (resolved != null) {
                        // Alive Celestial Natal Chart Mandala Seal
                        CelestialNatalSealVisual(
                            size = 88.dp,
                            modifier = Modifier.padding(bottom = 14.dp)
                        )

                        // The ascendant row appears only when the ephemeris actually returned
                        // one — AstrologyApiClient no longer substitutes Aries when it is
                        // absent, so a blank value here means genuinely unknown, and the Sun
                        // and Moon below are still real.
                        val unknownBirthTime = UserProfile(birthTime = birthTime).hasUnknownBirthTime()
                        if (resolved.ascendant.isNotBlank() && !unknownBirthTime) {
                            PlacementLine("Rising", resolved.ascendant, null)
                        }
                        resolved.getPlanet("Sun")?.let {
                            PlacementLine("Sun", it.rasiName, it.withinSignDegreeLabel)
                        }
                        resolved.getPlanet("Moon")?.let {
                            PlacementLine("Moon", it.rasiName, it.withinSignDegreeLabel)
                        }

                        if (unknownBirthTime) {
                            Spacer(Modifier.height(16.dp))
                            Text(
                                // The label CalculationProvenance.LIMITS promises. Without it a
                                // noon ascendant reads as the reader's own.
                                text = "Cast for noon because your birth time is unknown. " +
                                    "The Moon can change sign during a day; your rising sign " +
                                    "and houses are hidden until an exact time is added.",
                                style = MaterialTheme.typography.bodySmall,
                                color = LabelTertiary,
                                textAlign = TextAlign.Center,
                            )
                        }
                    } else {
                        Text(
                            text = failure ?: "Your chart will be ready shortly.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LabelSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            Spacer(Modifier.height(36.dp))

            // ── The observation ───────────────────────────────────────────
            //
            // Set in the ritual italic — the one serif italic reserved for the app speaking to
            // the reader about themselves. See OrbitaraRitual for why its scarcity is what
            // makes it work.
            AnimatedVisibility(
                visible = hookSettled,
                enter = fadeIn(tween(720, easing = EntranceMotion.Easing)),
            ) {
                val observation = hook
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    HairlineRule()
                    Spacer(Modifier.height(28.dp))

                    if (observation != null) {
                        Text(
                            text = observation,
                            style = OrbitaraRitual,
                            color = LabelPrimary,
                            textAlign = TextAlign.Center,
                        )
                    } else {
                        // No fabricated sentence. What the app genuinely knows, stated plainly.
                        Text(
                            text = if (chart != null) {
                                "That is your chart, computed from the sky over " +
                                    "${birthPlace.ifBlank { "your birth place" }} the moment " +
                                    "you were born."
                            } else {
                                "Your chart is ready to cast as soon as Orbitara can reach " +
                                    "the network."
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = LabelSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1.2f))

            // Continue appears with the observation, not before it. The reader is never waiting
            // on a button, and never given one before there is anything to have read.
            AnimatedVisibility(
                visible = hookSettled,
                enter = fadeIn(tween(EntranceMotion.DurationMs)),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    GoldenButton(text = "Continue", onClick = onNext)
                    Spacer(Modifier.height(28.dp))
                }
            }
        }
    }
}

/**
 * One placement, as a measurement.
 *
 * Set in the serif rather than the sans, and larger than the old `PlacementRow` in a bordered
 * card. These three lines are the first genuinely personal thing the product has shown, and
 * they were previously styled as a settings list. A card with a border says "field"; centred
 * serif with a hairline under it says "this is about you".
 */
@Composable
private fun PlacementLine(label: String, sign: String, degree: String?) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        com.orbitara.astrology.ui.components.PlanetSphereVisual(
            planetName = label,
            size = 24.dp
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = label.uppercase(),
            style = OrbitaraEyebrow,
            color = LabelTertiary,
            modifier = Modifier.padding(end = 8.dp),
        )
        Text(
            text = sign.ifBlank { "\u2014" },
            style = MaterialTheme.typography.serifHeadline,
            color = LabelPrimary,
        )
        if (degree != null) {
            Text(
                text = "  $degree",
                style = MaterialTheme.typography.labelMedium,
                color = com.orbitara.astrology.theme.AccentGold.copy(alpha = 0.85f),
                modifier = Modifier.padding(start = 6.dp),
            )
        }
    }
}

/** A short centred hairline. Separates the measurement from the interpretation. */
@Composable
private fun HairlineRule() {
    Box(
        modifier = Modifier
            .size(width = 44.dp, height = 1.dp)
            .background(SeparatorColor)
    )
}
