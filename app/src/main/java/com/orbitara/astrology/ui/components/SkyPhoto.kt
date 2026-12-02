package com.orbitara.astrology.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.utils.LocalMotionPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A real photograph of the sky across the whole width of a page, moving the way a camera does:
 * a slow push and drift that turns back on itself so gently the turn is never seen. One per page,
 * and only where the picture means something there. Still on weak phones and under Reduce Motion.
 *
 * [bleed] is the page's own side margin, so the picture reaches the screen's edges.
 */
@Composable
internal fun SkyPhoto(name: String, modifier: Modifier = Modifier, height: Dp = 260.dp, bleed: Dp = 24.dp) {
    val context = LocalContext.current.applicationContext
    val motion = LocalMotionPreferences.current
    val photo by produceState<ImageBitmap?>(null, name) {
        value = withContext(Dispatchers.IO) {
            runCatching { context.assets.open("photos/$name.webp").use { BitmapFactory.decodeStream(it) }?.asImageBitmap() }.getOrNull()
        }
    }
    val arrived by animateFloatAsState(
        if (photo == null) 0f else 1f, if (motion.reduceMotion) snap() else tween(1100), label = "photo_arrives",
    )
    val drift: State<Float> = if (!motion.allowAmbientMotion) remember { mutableFloatStateOf(0.4f) } else {
        rememberInfiniteTransition(label = "photo").animateFloat(
            0f, 1f,
            infiniteRepeatable(tween(26_000, easing = CubicBezierEasing(0.45f, 0f, 0.55f, 1f)), RepeatMode.Reverse),
            label = "photo_drift",
        )
    }
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .layout { measurable, constraints ->
                val extra = bleed.roundToPx() * 2
                val placeable = measurable.measure(constraints.copy(minWidth = constraints.maxWidth + extra, maxWidth = constraints.maxWidth + extra))
                layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
            }
            .clipToBounds(),
    ) {
        photo?.let {
            Image(
                bitmap = it,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    val t = drift.value
                    alpha = arrived
                    scaleX = 1.10f + 0.12f * t
                    scaleY = scaleX
                    translationX = (t - 0.5f) * size.width * 0.06f
                    translationY = (0.5f - t) * size.height * 0.05f
                },
            )
        }
    }
}
