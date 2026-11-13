package com.orbitara.astrology.ui.components

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.CosmicMotion
import com.orbitara.astrology.utils.LocalMotionPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * How a full page arrives over another and leaves again.
 *
 * Pages used to rise the whole screen height on a default spring, which is how a stock bottom
 * sheet moves and is the single most "template" motion in an app. A page here instead settles
 * into place: it fades up from a short distance and grows the last 1.5% to full size on the
 * emphasized curve, then leaves faster than it came, the way a well-made native app does.
 * Under reduce-motion it only cross-fades, briefly.
 */
object PageMotion {

    fun enter(reduceMotion: Boolean): EnterTransition =
        if (reduceMotion) fadeIn(tween(CosmicMotion.Instant))
        else fadeIn(tween(CosmicMotion.Quick, easing = CosmicMotion.StandardDecelerate)) +
            slideInVertically(tween(CosmicMotion.Deliberate, easing = CosmicMotion.EmphasizedDecelerate)) { it / 14 } +
            scaleIn(tween(CosmicMotion.Deliberate, easing = CosmicMotion.EmphasizedDecelerate), initialScale = 0.985f)

    fun exit(reduceMotion: Boolean): ExitTransition =
        if (reduceMotion) fadeOut(tween(CosmicMotion.Instant))
        else fadeOut(tween(CosmicMotion.Quick, easing = CosmicMotion.EmphasizedAccelerate)) +
            slideOutVertically(tween(CosmicMotion.Quick + 40, easing = CosmicMotion.EmphasizedAccelerate)) { it / 18 }
}

/**
 * A full page that follows the back gesture.
 *
 * On Android 14 and later a back swipe previews where it will land: while the thumb moves, the
 * page shrinks a little, slides toward the far edge and rounds its corners, exactly as the
 * system does between apps. Letting go completes the back ([onBack]); pulling back cancels and
 * the page settles to full size. On older versions and with three-button navigation it is an
 * ordinary back. Under reduce-motion nothing moves; back still works.
 *
 * Put it inside the page's AnimatedVisibility so the page's own exit plays after the gesture.
 */
@Composable
fun PredictiveBackPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val reduceMotion = LocalMotionPreferences.current.reduceMotion
    val progress = remember { Animatable(0f) }
    var edge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    val scope = rememberCoroutineScope()

    PredictiveBackHandler(enabled = enabled) { events ->
        try {
            events.collect { event ->
                edge = event.swipeEdge
                if (!reduceMotion) progress.snapTo(event.progress)
            }
            onBack()
        } catch (cancelled: CancellationException) {
            scope.launch { progress.animateTo(0f, tween(CosmicMotion.Quick, easing = CosmicMotion.StandardDecelerate)) }
            throw cancelled
        }
    }

    Box(
        modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = progress.value
                if (p > 0f) {
                    val fromLeft = edge == BackEventCompat.EDGE_LEFT
                    val s = 1f - 0.1f * p
                    scaleX = s
                    scaleY = s
                    translationX = (if (fromLeft) 1f else -1f) * 8.dp.toPx() * p
                    transformOrigin = TransformOrigin(if (fromLeft) 1f else 0f, 0.5f)
                    shape = RoundedCornerShape((32f * p).dp)
                    clip = true
                }
            },
    ) {
        content()
    }
}
