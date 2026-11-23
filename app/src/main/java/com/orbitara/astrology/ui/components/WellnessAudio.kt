package com.orbitara.astrology.ui.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.MainThread
import androidx.annotation.RawRes
import androidx.core.content.ContextCompat
import com.orbitara.astrology.utils.AmbientAudioEngine

/** Owns one bundled player and its foreground audio focus. */
@MainThread
internal class WellnessAudio(context: Context) {
    companion object {
        const val PLAYBACK_ERROR = "Sound is unavailable right now. Please try again."
    }

    private val app = context.applicationContext
    private val audioManager = app.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var resource: Int? = null
    private var focused = false
    private var routeRegistered = false
    private var fade: Runnable? = null
    private var volume = .6f
    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change < 0 && focused) {
            pause()
            onStopped?.invoke(null)
        }
    }
    private val focusRequest = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setOnAudioFocusChangeListener(focusListener)
            .setWillPauseWhenDucked(true)
            .build()
    } else null
    private val routeListener = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY && focused) {
                pause()
                onStopped?.invoke(null)
            }
        }
    }
    var onStopped: ((String?) -> Unit)? = null

    fun play(@RawRes raw: Int): Boolean {
        if (!acquireFocus()) return false
        return runCatching {
            CelestialAudioOracle.stop()
            AmbientAudioEngine.pauseImmediately()
            if (resource != raw || player == null) {
                releasePlayer()
                val created = checkNotNull(MediaPlayer.create(app, raw))
                player = created
                created.apply {
                    isLooping = true
                    setOnErrorListener { failed, _, _ ->
                        if (failed === player) {
                            this@WellnessAudio.release()
                            onStopped?.invoke(PLAYBACK_ERROR)
                        }
                        true
                    }
                }
                resource = raw
            }
            checkNotNull(player).apply {
                setVolume(0f, 0f)
                start()
                check(isPlaying)
                fadeIn(this)
            }
        }.fold({ true }, { release(); false })
    }

    fun setVolume(level: Float) {
        volume = level.coerceIn(0f, 1f)
        cancelFade()
        runCatching { player?.setVolume(volume, volume) }
    }

    fun pause() {
        cancelFade()
        if (runCatching { player?.pause() }.isFailure) releasePlayer()
        abandonFocus()
    }

    fun release() {
        releasePlayer()
        abandonFocus()
    }

    private fun releasePlayer() {
        cancelFade()
        val old = player
        player = null
        resource = null
        runCatching { old?.release() }
    }

    private fun fadeIn(started: MediaPlayer) {
        cancelFade()
        val start = SystemClock.elapsedRealtime()
        val ramp = object : Runnable {
            override fun run() {
                if (player !== started || !focused) return
                val amount = ((SystemClock.elapsedRealtime() - start) / 1500f).coerceIn(0f, 1f)
                val level = volume * amount
                if (runCatching { started.setVolume(level, level) }.isFailure) {
                    release()
                    onStopped?.invoke(PLAYBACK_ERROR)
                } else if (amount < 1f) handler.postDelayed(this, 50)
            }
        }
        fade = ramp
        handler.post(ramp)
    }

    private fun cancelFade() {
        fade?.let(handler::removeCallbacks)
        fade = null
    }

    @Suppress("DEPRECATION")
    private fun acquireFocus(): Boolean {
        if (focused) return true
        val manager = audioManager ?: return false
        focused = runCatching {
            val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && focusRequest != null) {
                manager.requestAudioFocus(focusRequest)
            } else manager.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
            result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }.getOrDefault(false)
        if (focused) {
            routeRegistered = runCatching {
                ContextCompat.registerReceiver(app, routeListener, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                    ContextCompat.RECEIVER_NOT_EXPORTED)
            }.isSuccess
        }
        return focused
    }

    @Suppress("DEPRECATION")
    private fun abandonFocus() {
        if (!focused) return
        focused = false
        if (routeRegistered) {
            runCatching { app.unregisterReceiver(routeListener) }
            routeRegistered = false
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && focusRequest != null) {
                audioManager?.abandonAudioFocusRequest(focusRequest)
            } else audioManager?.abandonAudioFocus(focusListener)
        }
    }
}
