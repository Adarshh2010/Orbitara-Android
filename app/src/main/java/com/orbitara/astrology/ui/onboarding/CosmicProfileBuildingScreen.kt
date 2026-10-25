package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.orbitara.astrology.data.*
import com.orbitara.astrology.utils.LocalMotionPreferences
import kotlinx.coroutines.CancellationException

/** One chart pipeline, followed by the cinematic calculation and the expandable Big Three. */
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
    var result by remember(profile) { mutableStateOf<NatalChartResult?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var reveal by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(profile, attempt) {
        result = null
        phase = NatalChartPhase.CheckingSaved
        result = try {
            when (val cast = getNatalChart(profile) { phase = it }) {
                is NatalChartResult.Success -> NatalChartResult.Success(CalculationStory.withBirthInputs(profile, cast.chart))
                else -> cast
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            NatalChartResult.ServiceUnavailable
        }
    }
    val raw = (result as? NatalChartResult.Success)?.chart
    val shown = remember(raw, profile) { raw?.westernView(profile.birthDateOrNull()) }
    val reduceMotion = LocalMotionPreferences.current.reduceMotion
    AnimatedContent(
        targetState = reveal && shown != null,
        transitionSpec = {
            if (reduceMotion) EnterTransition.None togetherWith ExitTransition.None
            else (fadeIn(tween(650)) + scaleIn(tween(900), initialScale = .96f)) togetherWith fadeOut(tween(480))
        }, label = "calculation_to_big_three",
    ) { showReveal ->
        if (showReveal && shown != null) {
            BigThreeRevealView(
                sunSign = shown.getPlanet("Sun")?.rasiName.orEmpty(),
                moonSign = shown.getPlanet("Moon")?.rasiName.orEmpty(),
                risingSign = shown.ascendant.takeUnless { profile.hasUnknownBirthTime() }.orEmpty(),
                hasExactBirthTime = !profile.hasUnknownBirthTime(),
                onComplete = onNext, onSkip = onNext, modifier = modifier,
            )
        } else {
            key(profile, attempt) {
                CalculationFilm(profile, phase, result, shown,
                    onComplete = { reveal = true }, onRetry = { attempt++ }, onSkip = onNext, modifier = modifier)
            }
        }
    }
}
