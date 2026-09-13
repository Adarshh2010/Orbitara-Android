package com.orbitara.astrology.utils

import android.content.Context
import android.media.MediaPlayer
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Singleton engine for playing subtle, meditative ambient audio.
 *
 * This separates a premium $5M ARR app from a standard app — the feeling of stepping into
 * a curated sensory space when reading deep cosmic insights.
 */
object AmbientAudioEngine {
    private var mediaPlayer: MediaPlayer? = null
    private var isPlaying = false
    private var currentVolume = 0f
    private const val MAX_VOLUME = 0.12f // Subtle, non-intrusive ambient bed
    private var fadeJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Main.immediate + kotlinx.coroutines.SupervisorJob())

    var isEnabled = false
    var isSuppressed = true

    fun pauseImmediately() {
        fadeJob?.cancel()
        try {
            mediaPlayer?.pause()
            mediaPlayer?.setVolume(0f, 0f)
        } catch (_: Exception) {}
        isPlaying = false
        currentVolume = 0f
    }

    fun initAndPlay(context: Context) {
        if (!isEnabled || isSuppressed || isPlaying) return

        try {
            val resId = try {
                val id = context.resources.getIdentifier("celestial_ambient", "raw", context.packageName)
                if (id != 0) id else com.orbitara.astrology.R.raw.celestial_ambient
            } catch (_: Exception) {
                0
            }

            if (resId == 0) {
                Log.w("AmbientAudioEngine", "No celestial_ambient audio file found in res/raw. Skipping audio.")
                return
            }

            if (mediaPlayer == null) {
                mediaPlayer = MediaPlayer.create(context.applicationContext, resId)?.apply {
                    isLooping = true
                    setVolume(0f, 0f)
                    setOnErrorListener { mp, what, extra ->
                        Log.w("AmbientAudioEngine", "MediaPlayer error: what=$what extra=$extra")
                        try {
                            mp.reset()
                            mp.release()
                        } catch (_: Exception) {}
                        AmbientAudioEngine.mediaPlayer = null
                        AmbientAudioEngine.isPlaying = false
                        true // Handled
                    }
                }
            }

            mediaPlayer?.start()
            isPlaying = true
            fadeIn()
        } catch (e: Exception) {
            Log.e("AmbientAudioEngine", "Failed to start ambient audio", e)
            isPlaying = false
            mediaPlayer = null
        }
    }

    fun stopAndRelease() {
        if (!isPlaying && mediaPlayer == null) return

        fadeOut {
            try {
                mediaPlayer?.stop()
                mediaPlayer?.release()
            } catch (e: Exception) {
                Log.w("AmbientAudioEngine", "Error releasing MediaPlayer", e)
            } finally {
                mediaPlayer = null
                isPlaying = false
                currentVolume = 0f
            }
        }
    }

    fun pause() {
        if (isPlaying) {
            fadeOut {
                try {
                    mediaPlayer?.pause()
                } catch (e: Exception) {
                    Log.w("AmbientAudioEngine", "Error pausing MediaPlayer", e)
                } finally {
                    isPlaying = false
                }
            }
        }
    }

    fun resume(context: Context) {
        if (isSuppressed || !isEnabled) return
        if (!isPlaying && mediaPlayer != null) {
            try {
                mediaPlayer?.start()
                isPlaying = true
                fadeIn()
            } catch (e: Exception) {
                Log.e("AmbientAudioEngine", "Error resuming MediaPlayer, reinitializing", e)
                mediaPlayer = null
                isPlaying = false
                initAndPlay(context)
            }
        } else if (mediaPlayer == null && isEnabled) {
            initAndPlay(context)
        }
    }

    private fun fadeIn() {
        fadeJob?.cancel()
        fadeJob = scope.launch {
            while (currentVolume < MAX_VOLUME && isPlaying) {
                currentVolume = (currentVolume + 0.01f).coerceAtMost(MAX_VOLUME)
                try {
                    mediaPlayer?.setVolume(currentVolume, currentVolume)
                } catch (_: Exception) {
                    break
                }
                delay(60)
            }
        }
    }

    private fun fadeOut(onComplete: () -> Unit) {
        fadeJob?.cancel()
        fadeJob = scope.launch {
            while (currentVolume > 0f) {
                currentVolume = (currentVolume - 0.015f).coerceAtLeast(0f)
                try {
                    mediaPlayer?.setVolume(currentVolume, currentVolume)
                } catch (_: Exception) {
                    break
                }
                delay(30)
            }
            onComplete()
        }
    }
}

/**
 * A Composable side-effect that manages the lifecycle of the ambient audio for a specific screen.
 * It handles pausing the audio when the app goes to the background.
 */
@Composable
fun CosmicAudioEnvironment() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        // Start playing when the environment is mounted
        AmbientAudioEngine.initAndPlay(context)
        SoundEffectEngine.init(context)

        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                AmbientAudioEngine.resume(context)
            } else if (event == Lifecycle.Event.ON_PAUSE) {
                AmbientAudioEngine.pause()
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            AmbientAudioEngine.stopAndRelease()
            SoundEffectEngine.release()
        }
    }
}
