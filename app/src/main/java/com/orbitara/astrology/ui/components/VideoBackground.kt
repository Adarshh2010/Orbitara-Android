package com.orbitara.astrology.ui.components

import android.net.Uri
import androidx.annotation.OptIn
import androidx.annotation.RawRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.orbitara.astrology.utils.DeviceCapabilityTier
import com.orbitara.astrology.utils.rememberEffectiveTier
import kotlinx.coroutines.launch

/**
 * Ambient cinematic video background.
 *
 * Designed as living environmental material rather than a media player:
 * - 0% UI chrome or controls
 * - Seamless hardware-accelerated looping
 * - Smooth first-frame alpha fade-in to eliminate black flashes
 * - Multi-stop vertical gradient scrims to anchor typography and bottom bars to OLED black
 * - Tier-aware: on Low tier / low-RAM devices, uses an atmospheric cosmic gradient
 *   to avoid media codec exhaustion and memory pressure.
 * - Lifecycle-aware auto-pausing when offscreen or backgrounded
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoBackground(
    modifier: Modifier = Modifier,
    @RawRes rawResId: Int = 0,
    videoUrl: String? = null,
    overlayColor: Color = Color(0xB305050A),
    showVignette: Boolean = true,
) {
    val tier = rememberEffectiveTier()
    val canPlayVideo = tier != DeviceCapabilityTier.Low

    if (!canPlayVideo) {
        // High-performance static atmospheric backdrop for budget/older devices
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF0D0B18),
                            Color(0xFF040207),
                            Color(0xFF080612),
                        )
                    )
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(overlayColor)
            )
            if (showVignette) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color(0xCC030206),
                                    0.25f to Color.Transparent,
                                    0.70f to Color.Transparent,
                                    1.0f to Color(0xF2030206)
                                )
                            )
                        )
                )
            }
        }
        return
    }

    val context = LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val alphaAnim = remember { Animatable(0f) }

    val videoUri = remember(rawResId, videoUrl) {
        when {
            rawResId != 0 -> Uri.parse("android.resource://${context.packageName}/$rawResId")
            !videoUrl.isNullOrBlank() -> Uri.parse(videoUrl)
            else -> Uri.parse("android.resource://${context.packageName}/${com.orbitara.astrology.R.raw.bg_earth_dawn}")
        }
    }

    val exoPlayer = remember(videoUri) {
        ExoPlayer.Builder(context).build().apply {
            val mediaItem = MediaItem.Builder()
                .setUri(videoUri)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(3500L)
                        .build()
                )
                .build()
            setMediaItem(mediaItem)
            repeatMode = Player.REPEAT_MODE_ALL
            volume = 0f // Environmental background video is always muted
            playWhenReady = true
            addListener(object : Player.Listener {
                override fun onRenderedFirstFrame() {
                    coroutineScope.launch {
                        alphaAnim.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing)
                        )
                    }
                }
            })
            prepare()
        }
    }

    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> exoPlayer.play()
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> exoPlayer.pause()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            exoPlayer.release()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF040207))
    ) {
        // Video View with smooth alpha entrance
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .alpha(alphaAnim.value),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                    setKeepContentOnPlayerReset(true)
                }
            },
            update = { view ->
                if (view.player != exoPlayer) {
                    view.player = exoPlayer
                }
            }
        )

        // Flat contrast scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(overlayColor)
        )

        // Multi-stop gradient vignette for editorial contrast (OLED black at headers and footers)
        if (showVignette) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color(0xCC030206),
                                0.25f to Color.Transparent,
                                0.70f to Color.Transparent,
                                1.0f to Color(0xF2030206)
                            )
                        )
                    )
            )
        }
    }
}
