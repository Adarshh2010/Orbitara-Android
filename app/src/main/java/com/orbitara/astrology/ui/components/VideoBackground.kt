package com.orbitara.astrology.ui.components

import android.media.MediaPlayer
import android.graphics.SurfaceTexture
import android.view.Surface
import android.view.TextureView
import androidx.annotation.RawRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.orbitara.astrology.theme.SystemDarkBackground
import com.orbitara.astrology.utils.LocalMotionPolicy

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * Premium video background. Loops a RawRes video using MediaPlayer & TextureView.
 * Fades in gently once the first frame is ready to avoid visual popping.
 * Pauses automatically when the screen/app goes into the background to save battery and GPU cycles.
 * Releases the native Surface and MediaPlayer safely upon disposal.
 * Falls back to StarfieldBackground if the user prefers reduced motion or is on a low-end device.
 */
@Composable
fun VideoBackground(
    modifier: Modifier = Modifier,
    @RawRes rawResId: Int = 0,
    overlayColor: Color = SystemDarkBackground,
    alpha: Float = 1.0f,
) {
    val isDark = com.orbitara.astrology.theme.OrbitaraTheme.colors.isDark
    if (!isDark) {
        Box(modifier = modifier.fillMaxSize().background(SystemDarkBackground))
        return
    }

    val motionPolicy = LocalMotionPolicy.current
    if (!motionPolicy.allowVideoBackground || rawResId == 0) {
        Box(modifier = modifier.fillMaxSize().background(SystemDarkBackground)) {
            StarfieldBackground(modifier = Modifier.matchParentSize())
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(overlayColor.copy(alpha = alpha.coerceIn(0f, 1f)))
            )
        }
        return
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isVideoReady by remember { mutableStateOf(false) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var surfaceRef by remember { mutableStateOf<Surface?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    try {
                        if (mediaPlayerRef?.isPlaying == true) {
                            mediaPlayerRef?.pause()
                        }
                    } catch (_: Exception) {}
                }
                Lifecycle.Event.ON_RESUME -> {
                    try {
                        if (isVideoReady && mediaPlayerRef != null) {
                            mediaPlayerRef?.start()
                        }
                    } catch (_: Exception) {}
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            try {
                mediaPlayerRef?.stop()
                mediaPlayerRef?.release()
            } catch (_: Exception) {}
            mediaPlayerRef = null
            try {
                surfaceRef?.release()
            } catch (_: Exception) {}
            surfaceRef = null
        }
    }

    val fadeAlpha by animateFloatAsState(
        targetValue = if (isVideoReady) 1f else 0f,
        animationSpec = tween(durationMillis = 800),
        label = "videoFade"
    )

    Box(modifier = modifier.fillMaxSize().background(SystemDarkBackground)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                TextureView(ctx).apply {
                    var mediaPlayer: MediaPlayer? = null
                    
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                            val nativeSurface = Surface(surface)
                            surfaceRef = nativeSurface
                            mediaPlayer = MediaPlayer().apply {
                                setSurface(nativeSurface)
                                try {
                                    val afd = ctx.resources.openRawResourceFd(rawResId)
                                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                                    afd.close()
                                    isLooping = true
                                    setVolume(0f, 0f)
                                    setOnPreparedListener { 
                                        start()
                                        isVideoReady = true
                                    }
                                    prepareAsync()
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                }
                            }
                            mediaPlayerRef = mediaPlayer
                        }

                        override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {}
                        override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                            try {
                                mediaPlayer?.stop()
                                mediaPlayer?.release()
                            } catch (_: Exception) {}
                            mediaPlayer = null
                            mediaPlayerRef = null
                            try {
                                surfaceRef?.release()
                            } catch (_: Exception) {}
                            surfaceRef = null
                            return true
                        }
                        override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}
                    }
                }
            },
            update = {}
        )
        
        // Solid black scrim before video is ready to hide any flashes
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(Color.Black.copy(alpha = 1f - fadeAlpha))
        )
        
        // Theme-defined overlay scrim
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(overlayColor.copy(alpha = alpha.coerceIn(0f, 1f)))
        )

        // Alive $1M Starfield & Shooting Star overlay atop video
        StarfieldBackground(
            modifier = Modifier.matchParentSize(),
            starCount = 50,
            showNebula = false,
            showMeteors = true
        )
    }
}
