package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.launch
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.utils.SemanticLabels
import com.orbitara.astrology.theme.CosmicMotion
import com.orbitara.astrology.theme.EnergyCareer
import com.orbitara.astrology.theme.EnergyLove
import com.orbitara.astrology.theme.EnergyMind

@Composable
fun CosmicActivityRings(
    loveScore: Float, // 0f to 1f
    mindScore: Float, // 0f to 1f
    careerScore: Float, // 0f to 1f
    modifier: Modifier = Modifier,
    ringWidth: Dp = 8.dp,
    spacing: Dp = 2.dp
) {
    val animatedLove = remember { Animatable(0f) }
    val animatedMind = remember { Animatable(0f) }
    val animatedCareer = remember { Animatable(0f) }

    // Three rings filling together with a stagger, not one after another.
    //
    // ## The bug
    //
    // This was three bare `animateTo` calls in sequence:
    //
    //     animatedLove.animateTo(loveScore,   tween(1000, delayMillis = 100))
    //     animatedMind.animateTo(mindScore,   tween(1000, delayMillis = 300))
    //     animatedCareer.animateTo(careerScore, tween(1000, delayMillis = 500))
    //
    // `animateTo` is a suspending call that returns when the animation *finishes*, so those ran
    // strictly one after the other and every `delayMillis` was additive rather than overlapping:
    // 1100ms, then 1300ms, then 1500ms. The career ring finished **3.9 seconds** after the rings
    // appeared. The `delayMillis` arguments show the author intended a stagger — that only works
    // if the three run concurrently, which they were not.
    //
    // Nearly four seconds is not a flourish, it is the primary content of the Home tab arriving
    // late. A user who scrolls past in under four seconds never sees their own scores finish.
    //
    // ## The fix
    //
    // `launch` each one so they overlap and `delayMillis` becomes the stagger it was written to
    // be, and pull the duration onto the shared scale. Last ring now completes at
    // 420 + 160 = 580ms — still clearly a sequence the eye can follow, roughly a seventh of the
    // time. See CosmicMotion for why the scale tops out where it does.
    LaunchedEffect(loveScore, mindScore, careerScore) {
        launch {
            animatedLove.animateTo(
                loveScore,
                tween(CosmicMotion.Deliberate, easing = FastOutSlowInEasing),
            )
        }
        launch {
            animatedMind.animateTo(
                mindScore,
                tween(CosmicMotion.Deliberate, delayMillis = 80, easing = FastOutSlowInEasing),
            )
        }
        launch {
            animatedCareer.animateTo(
                careerScore,
                tween(CosmicMotion.Deliberate, delayMillis = 160, easing = FastOutSlowInEasing),
            )
        }
    }

    // The three scores, spoken.
    //
    // This is a Canvas, which contributes nothing to the semantics tree — no text, no nodes,
    // no description. A screen-reader user reached this component and heard silence, so the
    // love/mind/career reading, which is one of the two things the Home tab exists to show,
    // was simply absent for them. Not degraded: absent.
    //
    // Built from the target scores rather than the Animatables on purpose. The animation runs
    // for ~1.5s with staggered delays, and TalkBack reads the description when focus lands —
    // announcing a mid-flight value would report a number that was never the answer.
    //
    // SemanticLabels.energyRing is the phrasing helper that already existed in
    // AccessibilityUtils for exactly this and had no callers anywhere in the app.
    val ringsDescription = remember(loveScore, mindScore, careerScore) {
        listOf(
            SemanticLabels.energyRing("Love", loveScore),
            SemanticLabels.energyRing("Mind", mindScore),
            SemanticLabels.energyRing("Career", careerScore),
        ).joinToString(". ")
    }

    Box(
        modifier = modifier
            .size(100.dp)
            .semantics(mergeDescendants = true) { contentDescription = ringsDescription },
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
            val strokeW = ringWidth.toPx()
            val space = spacing.toPx()
            val center = Offset(size.width / 2, size.height / 2)
            
            // Background Rings
            val radiusLove = (size.width / 2) - (strokeW / 2)
            val radiusMind = radiusLove - strokeW - space
            val radiusCareer = radiusMind - strokeW - space

            // Draw Background Tracks
            drawCircle(color = EnergyLove.copy(alpha = 0.2f), radius = radiusLove, center = center, style = Stroke(width = strokeW))
            drawCircle(color = EnergyMind.copy(alpha = 0.2f), radius = radiusMind, center = center, style = Stroke(width = strokeW))
            drawCircle(color = EnergyCareer.copy(alpha = 0.2f), radius = radiusCareer, center = center, style = Stroke(width = strokeW))

            // Draw Active Rings
            val startAngle = -90f
            drawArc(
                color = EnergyLove,
                startAngle = startAngle,
                sweepAngle = 360f * animatedLove.value,
                useCenter = false,
                topLeft = Offset(center.x - radiusLove, center.y - radiusLove),
                size = Size(radiusLove * 2, radiusLove * 2),
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )
            
            drawArc(
                color = EnergyMind,
                startAngle = startAngle,
                sweepAngle = 360f * animatedMind.value,
                useCenter = false,
                topLeft = Offset(center.x - radiusMind, center.y - radiusMind),
                size = Size(radiusMind * 2, radiusMind * 2),
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )
            
            drawArc(
                color = EnergyCareer,
                startAngle = startAngle,
                sweepAngle = 360f * animatedCareer.value,
                useCenter = false,
                topLeft = Offset(center.x - radiusCareer, center.y - radiusCareer),
                size = Size(radiusCareer * 2, radiusCareer * 2),
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )
        }
    }
}
