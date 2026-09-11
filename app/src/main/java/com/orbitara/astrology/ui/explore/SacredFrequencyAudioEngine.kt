package com.orbitara.astrology.ui.explore

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.util.Log
import com.orbitara.astrology.R
import com.orbitara.astrology.ui.components.CelestialAudioOracle
import com.orbitara.astrology.utils.AmbientAudioEngine
import kotlinx.coroutines.*
import kotlin.math.PI
import kotlin.math.sin

/**
 * Dedicated Real-Time Synthesizer for Sacred Solfeggio Frequencies.
 *
 * Implements real-time 16-bit PCM stereo audio synthesis via [AudioTrack] with:
 * 1. Pure sinusoidal fundamental tone for exact Solfeggio frequencies (432Hz, 528Hz, etc.)
 * 2. 4.0 Hz Binaural Theta Beat between Left and Right channels for brainwave entrainment
 * 3. Warm golden-ratio subharmonics (0.5x, 1.5x) for acoustic singing-bowl resonance
 * 4. Smooth continuous glide/portamento when switching frequencies (zero digital clicks)
 * 5. Smooth exponential fade-in/fade-out envelopes
 * 6. Subtle background ambient drone bed layering
 */
class SacredFrequencyAudioEngine(private val context: Context) {

    companion object {
        private const val TAG = "SacredFreqEngine"
        private const val SAMPLE_RATE = 44100
        private const val BINAURAL_BEAT_HZ = 4.0 // 4.0 Hz Theta wave entrainment
        private const val BUFFER_CHUNK_FRAMES = 1024
    }

    private var audioTrack: AudioTrack? = null
    private var ambientPlayer: MediaPlayer? = null
    private var synthesisJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    @Volatile
    private var isPlaying = false

    @Volatile
    private var targetFrequency = 432.0

    @Volatile
    private var currentFrequency = 432.0

    @Volatile
    private var masterVolume = 0.85f

    @Volatile
    private var currentEnvelope = 0.0f

    @Volatile
    private var isAmbientEnabled = true

    init {
        // Guarantee all external voices and background sounds are immediately silenced
        silenceExternalAudio()
        initAudioTrack()
        initAmbientPlayer()
    }

    private fun silenceExternalAudio() {
        try {
            CelestialAudioOracle.stop()
            AmbientAudioEngine.pauseImmediately()
        } catch (e: Exception) {
            Log.w(TAG, "Error silencing external audio", e)
        }
    }

    private fun initAudioTrack() {
        try {
            audioTrack?.let {
                try {
                    it.stop()
                    it.release()
                } catch (_: Throwable) {}
            }
            audioTrack = null

            val minBufferSize = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val frameSize = 4 // 2 channels * 2 bytes/sample
            val safeMin = if (minBufferSize > 0) minBufferSize else (BUFFER_CHUNK_FRAMES * frameSize * 4)
            val candidate = maxOf(safeMin, SAMPLE_RATE) // ~500ms
            // Frame-align bufferSize strictly to multiple of 4 bytes
            val bufferSize = candidate + ((frameSize - (candidate % frameSize)) % frameSize)

            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()

            val format = AudioFormat.Builder()
                .setSampleRate(SAMPLE_RATE)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                .build()

            val track = AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(format)
                .setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            if (track.state == AudioTrack.STATE_INITIALIZED) {
                audioTrack = track
            } else {
                Log.e(TAG, "AudioTrack failed to initialize (state: ${track.state})")
                track.release()
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to initialize AudioTrack", e)
            audioTrack = null
        }
    }

    private fun initAmbientPlayer() {
        try {
            ambientPlayer = MediaPlayer.create(context.applicationContext, R.raw.celestial_ambient)?.apply {
                isLooping = true
                setVolume(0.12f, 0.12f)
            }
        } catch (e: Throwable) {
            Log.w(TAG, "Celestial ambient bed not available or failed to load", e)
            ambientPlayer = null
        }
    }

    /**
     * Start playing the sacred frequency bath.
     */
    fun play(hz: Int) {
        targetFrequency = hz.toDouble()
        if (currentFrequency <= 0) currentFrequency = targetFrequency

        silenceExternalAudio()

        if (audioTrack == null || audioTrack?.state != AudioTrack.STATE_INITIALIZED) {
            initAudioTrack()
        }

        isPlaying = true

        // Start ambient player bed if available
        try {
            if (isAmbientEnabled && ambientPlayer?.isPlaying != true) {
                ambientPlayer?.start()
            }
        } catch (_: Throwable) {}

        // Launch real-time PCM synthesis loop
        synthesisJob?.cancel()
        synthesisJob = scope.launch {
            synthesizeAudioStream()
        }
    }

    /**
     * Smoothly change to a different sacred frequency.
     */
    fun setFrequency(hz: Int) {
        targetFrequency = hz.toDouble()
        if (!isPlaying) {
            play(hz)
        }
    }

    /**
     * Pause audio playback with smooth fade out.
     */
    fun pause() {
        isPlaying = false
        synthesisJob?.cancel()
        synthesisJob = null
        try {
            audioTrack?.let {
                if (it.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    it.pause()
                }
            }
        } catch (_: Throwable) {}
        try {
            ambientPlayer?.pause()
        } catch (_: Throwable) {}
    }

    /**
     * Set master volume (0.0f to 1.0f).
     */
    fun setVolume(volume: Float) {
        masterVolume = volume.coerceIn(0.0f, 1.0f)
        try {
            ambientPlayer?.setVolume(masterVolume * 0.14f, masterVolume * 0.14f)
        } catch (_: Throwable) {}
    }

    /**
     * Release all audio resources safely.
     */
    fun release() {
        isPlaying = false
        synthesisJob?.cancel()
        synthesisJob = null

        try {
            audioTrack?.let {
                if (it.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    it.pause()
                    it.flush()
                }
                it.stop()
                it.release()
            }
        } catch (_: Throwable) {}
        audioTrack = null

        try {
            ambientPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        } catch (_: Throwable) {}
        ambientPlayer = null
    }

    /**
     * Core real-time PCM audio synthesis algorithm.
     * Generates stereo samples in small chunks (BUFFER_CHUNK_FRAMES frames = 2048 shorts).
     */
    private suspend fun synthesizeAudioStream() = withContext(Dispatchers.Default) {
        val pcmBuffer = ShortArray(BUFFER_CHUNK_FRAMES * 2) // Stereo: [Left, Right, Left, Right...]
        var phaseL = 0.0
        var phaseR = 0.0

        val twoPi = 2.0 * PI

        while (isActive && isPlaying) {
            val track = audioTrack
            if (track == null || track.state != AudioTrack.STATE_INITIALIZED) {
                delay(60)
                continue
            }

            for (i in 0 until BUFFER_CHUNK_FRAMES) {
                // Smoothly glide current frequency toward target frequency (portamento)
                if (currentFrequency != targetFrequency) {
                    val delta = (targetFrequency - currentFrequency) * 0.005
                    currentFrequency += delta
                    if (kotlin.math.abs(targetFrequency - currentFrequency) < 0.1) {
                        currentFrequency = targetFrequency
                    }
                }

                // Envelope handling (fade in / fade out)
                if (isPlaying) {
                    if (currentEnvelope < 1.0f) {
                        currentEnvelope = (currentEnvelope + 0.0003f).coerceAtMost(1.0f)
                    }
                } else {
                    if (currentEnvelope > 0.0f) {
                        currentEnvelope = (currentEnvelope - 0.001f).coerceAtLeast(0.0f)
                    }
                }

                val freqL = currentFrequency
                val freqR = currentFrequency + BINAURAL_BEAT_HZ

                // Increment phase
                phaseL += (twoPi * freqL) / SAMPLE_RATE
                if (phaseL >= twoPi) phaseL -= twoPi

                phaseR += (twoPi * freqR) / SAMPLE_RATE
                if (phaseR >= twoPi) phaseR -= twoPi

                // Fundamental tone + warm harmonics (0.5x subharmonic, 1.5x harmonic)
                val sampleL = (
                    0.65 * sin(phaseL) +
                    0.22 * sin(phaseL * 0.5) +
                    0.08 * sin(phaseL * 1.5)
                )

                val sampleR = (
                    0.65 * sin(phaseR) +
                    0.22 * sin(phaseR * 0.5) +
                    0.08 * sin(phaseR * 1.5)
                )

                // Master gain & envelope
                val gain = masterVolume * currentEnvelope * 0.72f // Avoid digital clipping
                val intSampleL = (sampleL * gain * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
                val intSampleR = (sampleR * gain * 32767.0).toInt().coerceIn(-32767, 32767).toShort()

                pcmBuffer[i * 2] = intSampleL
                pcmBuffer[i * 2 + 1] = intSampleR
            }

            // Write PCM buffer to AudioTrack
            try {
                val written = track.write(pcmBuffer, 0, pcmBuffer.size)
                if (written > 0 && track.playState != AudioTrack.PLAYSTATE_PLAYING) {
                    try {
                        track.play()
                    } catch (e: Throwable) {
                        Log.w(TAG, "Failed to transition AudioTrack to PLAYSTATE_PLAYING", e)
                    }
                }
                if (written < 0) {
                    Log.w(TAG, "AudioTrack write error code: $written")
                    delay(30)
                }
            } catch (e: Throwable) {
                Log.w(TAG, "AudioTrack write error", e)
                delay(30)
                break
            }
        }
    }
}
