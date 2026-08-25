package com.orbitara.astrology.ui.void_

import android.content.Context
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import androidx.annotation.RawRes
import com.orbitara.astrology.R

/**
 * Lightweight audio lifecycle for VOID's ambient piano.
 *
 * ## Why MediaPlayer and not ExoPlayer
 *
 * The VOID audio is a single short loop at low volume. MediaPlayer handles this in one
 * allocation with no dependency beyond the platform SDK. ExoPlayer brings adaptive
 * streaming, DRM and codec negotiation — none of which a 60-second OGG loop needs, and
 * all of which it pays for in initialisation time and APK weight.
 *
 * ## Volume rules
 *
 * - Never starts at full volume. Fades from 0 to [TARGET_VOLUME] over [FADE_IN_MS].
 * - Respects the system ringer mode: if silent or vibrate, no audio.
 * - Fades out over [FADE_OUT_MS] before releasing, so there is no audible click.
 * - Stops cleanly on lifecycle stop (app backgrounded).
 * - Never continues after the VOID screen is dismissed.
 */
class VoidAudioManager(private val context: Context) {

    companion object {
        private const val TARGET_VOLUME = 0.35f
        private const val FADE_IN_MS = 3000L
        private const val FADE_OUT_MS = 2000L
        private const val FADE_STEP_MS = 50L
    }

    private var player: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var currentVolume = 0f
    private var isFading = false

    /**
     * Start the ambient audio. Fades in gently.
     *
     * Safe to call multiple times — only the first call creates a player.
     * Respects the system ringer mode: no audio in silent or vibrate.
     */
    fun start(@RawRes audioRes: Int = R.raw.celestial_ambient) {
        if (player != null) return

        // Respect the user's system volume settings
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val ringerMode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        if (ringerMode != AudioManager.RINGER_MODE_NORMAL) return

        try {
            player = MediaPlayer.create(context, audioRes)?.apply {
                isLooping = true
                setVolume(0f, 0f)
                start()
            }
            fadeIn()
        } catch (e: Exception) {
            // Audio failure should never crash the experience.
            // The visual experience is complete without sound.
            release()
        }
    }

    /** Mute without stopping — the audio is still running but silent. */
    fun mute() {
        handler.removeCallbacksAndMessages(null)
        isFading = false
        currentVolume = 0f
        player?.setVolume(0f, 0f)
    }

    /** Unmute — fade back in from silence. */
    fun unmute() {
        if (player?.isPlaying == true) {
            fadeIn()
        }
    }

    /** Pause audio (app backgrounded). */
    fun pause() {
        handler.removeCallbacksAndMessages(null)
        isFading = false
        try {
            player?.pause()
        } catch (_: Exception) {}
    }

    /** Resume audio (app foregrounded). */
    fun resume() {
        try {
            player?.start()
        } catch (_: Exception) {}
    }

    /** Fade out and release. Call when leaving VOID. */
    fun fadeOutAndRelease() {
        if (player == null) return
        fadeOut {
            release()
        }
    }

    /** Immediate release. For emergencies and onCleared. */
    fun release() {
        handler.removeCallbacksAndMessages(null)
        isFading = false
        try {
            player?.stop()
            player?.release()
        } catch (_: Exception) {}
        player = null
        currentVolume = 0f
    }

    private fun fadeIn() {
        if (isFading) return
        isFading = true
        val steps = (FADE_IN_MS / FADE_STEP_MS).toInt()
        val volumeStep = (TARGET_VOLUME - currentVolume) / steps

        var step = 0
        val runnable = object : Runnable {
            override fun run() {
                if (step >= steps || player == null) {
                    isFading = false
                    return
                }
                currentVolume = (currentVolume + volumeStep).coerceIn(0f, TARGET_VOLUME)
                player?.setVolume(currentVolume, currentVolume)
                step++
                handler.postDelayed(this, FADE_STEP_MS)
            }
        }
        handler.post(runnable)
    }

    private fun fadeOut(onComplete: () -> Unit = {}) {
        if (isFading) {
            handler.removeCallbacksAndMessages(null)
        }
        isFading = true
        val steps = (FADE_OUT_MS / FADE_STEP_MS).toInt()
        val volumeStep = currentVolume / steps

        var step = 0
        val runnable = object : Runnable {
            override fun run() {
                if (step >= steps || player == null) {
                    isFading = false
                    onComplete()
                    return
                }
                currentVolume = (currentVolume - volumeStep).coerceAtLeast(0f)
                player?.setVolume(currentVolume, currentVolume)
                step++
                handler.postDelayed(this, FADE_STEP_MS)
            }
        }
        handler.post(runnable)
    }
}
