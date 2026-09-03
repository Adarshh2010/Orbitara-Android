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

/**
 * Premium video background. Loops a RawRes video using MediaPlayer & TextureView.
 * Fades in gently once the first frame is ready to avoid visual popping.
 * Falls back to StarfieldBackground if the user prefers reduced motion or is on a low-end device.
 */
@Composable
fun VideoBackground(
    modifier: Modifier = Modifier,
    @RawRes rawResId: Int = 0,
    overlayColor: Color = SystemDarkBackground,
    alpha: Float = 1.0f,
) {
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
    var isVideoReady by remember { mutableStateOf(false) }
    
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
                            mediaPlayer = MediaPlayer().apply {
                                setSurface(Surface(surface))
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
                        }

                        override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {}
                        override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                            mediaPlayer?.release()
                            mediaPlayer = null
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
    }
}
