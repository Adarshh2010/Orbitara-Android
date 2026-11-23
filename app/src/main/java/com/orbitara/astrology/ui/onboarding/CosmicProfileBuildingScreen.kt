package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.orbitara.astrology.data.*
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.utils.LocalMotionPreferences
import kotlinx.coroutines.CancellationException

/**
 * The zodiac the onboarding reveal resolves into. Western, because the app's readers are Western
 * and the Big Three, the daily horoscope and the reports all speak the tropical zodiac; the
 * sidereal sign appears only as a secondary note inside each chapter's longer read. Switching to [ZodiacFrame.Vedic] adds the precession beat to the film
 * and the Sanskrit rashi names to the Big Three.
 */
private val RevealFrame = ZodiacFrame.Western

/**
 * One chart pipeline, then the birth-chart reveal and the Big Three.
 *
 * The cast is exactly the app's: [getNatalChart] (saved chart, then geocode with the historical
 * UTC offset, then the ephemeris service with the on-device [LocalNatalChart] as fallback, with
 * [ChartCacheManager] persisting the result). Older saved charts gain their resolved birth inputs
 * through [ChartReveal.withBirthInputs]. The film only ever presents values derived from these.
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
    coreFocus: String = "",
    modifier: Modifier = Modifier,
) {
    val profile = remember(userName, birthDay, birthMonth, birthYear, birthTime, birthPlace, coreFocus) {
        UserProfile(name = userName, birthDay = birthDay, birthMonth = birthMonth,
            birthYear = birthYear, birthTime = birthTime, birthPlace = birthPlace, coreFocus = coreFocus)
    }
    var phase by remember { mutableStateOf(NatalChartPhase.CheckingSaved) }
    var attempt by remember { mutableIntStateOf(0) }
    var result by remember(profile, attempt) { mutableStateOf<NatalChartResult?>(null) }
    var geo by remember(profile, attempt) { mutableStateOf<GeoCoordinates?>(null) }
    var revealed by rememberSaveable { mutableStateOf(false) }
    var continuous by remember { mutableStateOf(false) }

    LaunchedEffect(profile, attempt) {
        result = null
        phase = NatalChartPhase.CheckingSaved
        result = try {
            when (val cast = getNatalChart(profile) { phase = it }) {
                is NatalChartResult.Success -> NatalChartResult.Success(ChartReveal.withBirthInputs(profile, cast.chart))
                else -> cast
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            NatalChartResult.ServiceUnavailable
        }
    }
    // The cast reports CalculatingPositions only after it has geocoded the place, so this lookup
    // is answered from GeoLocationProvider's cache: the film gets real coordinates while the
    // ephemeris call is still in flight, without a second network request.
    LaunchedEffect(profile, attempt, phase) {
        if (phase == NatalChartPhase.CalculatingPositions && geo == null) {
            geo = try {
                GeoLocationProvider.getCoordinates(profile.birthPlace.trim(), ChartReveal.birthLocal(profile))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) { null }
        }
    }

    val chart = (result as? NatalChartResult.Success)?.chart
    val failure = result?.takeUnless { it is NatalChartResult.Success }
    // Dates and the birth time follow the device: "Mar 14, 1996 · 6:42 AM" or "14 Mar 1996 · 06:42".
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val use24Hour = remember(context, locale) { android.text.format.DateFormat.is24HourFormat(context) }
    val facts = remember(profile, geo, chart, locale, use24Hour) {
        ChartReveal.facts(profile, geo?.latitude, geo?.longitude, geo?.timezoneOffset, chart, RevealFrame, locale, use24Hour, birthZoneId = geo?.zoneId)
    }
    val reading = remember(facts) { BigThreeReading.from(facts) }
    val focusLine = remember(profile, chart, facts) {
        if (facts.exactMoment) ReaderFocus.line(profile.coreFocus, chart, facts.birthDate) else null
    }
    val reduceMotion = LocalMotionPreferences.current.reduceMotion

    val timeline = remember(profile, attempt) { RevealTimeline(knownTime = facts.knownTime, startSkipped = revealed) }
    val geometry = remember { RevealGeometry() }
    val handoff = remember(profile, attempt) { Animatable(if (revealed) 1f else 0f) }
    var anchors by remember { mutableStateOf<BigThreeAnchors?>(null) }
    val showBigThree = revealed && chart != null
    val handingOff by remember { derivedStateOf { handoff.value < 1f } }

    LaunchedEffect(showBigThree, anchors != null) {
        if (!showBigThree || handoff.value >= 1f) return@LaunchedEffect
        // Without motion, or after Skip, the page crossfades; otherwise wait for the emblem's
        // position so the ring has somewhere exact to land.
        if (continuous && !reduceMotion && anchors == null) return@LaunchedEffect
        handoff.animateTo(1f, tween(
            if (reduceMotion) RevealTiming.ReducedCrossfadeMs else if (continuous) RevealTiming.HandoffMs else 600,
            easing = LinearEasing))
    }

    // The reader's Big Three has landed: the satisfying moment of onboarding, so the place to
    // ask for a rating (ReviewPrompter keeps it to once a version, never as the app first opens).
    val reviewContext = LocalContext.current
    LaunchedEffect(showBigThree, handingOff) {
        if (!showBigThree || handingOff) return@LaunchedEffect
        kotlinx.coroutines.delay(2_500)
        com.orbitara.astrology.utils.ReviewPrompter.requestReview(reviewContext, "chart_reveal")
    }

    Box(modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas)) {
        if (!showBigThree || handingOff) {
            key(profile, attempt) {
                ChartRevealFilm(
                    facts = facts,
                    phase = phase,
                    failure = failure,
                    timeline = timeline,
                    geometry = geometry,
                    handoff = { handoff.value },
                    onReveal = { flowing -> continuous = flowing; revealed = true },
                    onRetry = { attempt++ },
                    onContinueWithoutChart = onNext,
                )
            }
        }
        if (showBigThree) {
            val flowing = continuous && !reduceMotion
            BigThreeRevealView(
                reading = reading,
                facts = facts,
                focusLine = focusLine,
                onComplete = onNext,
                contentAlpha = { if (flowing) window(handoff.value, .35f, .65f) else handoff.value },
                anchorsAlpha = { if (flowing) (if (handoff.value >= 1f) 1f else 0f) else handoff.value },
                onAnchorsPlaced = { anchors = it },
            )
            val landing = anchors
            if (flowing && handingOff && landing != null) {
                ChartRevealHandoff(facts, geometry, landing, progress = { handoff.value })
            }
        }
    }
}
