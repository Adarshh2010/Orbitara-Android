package com.orbitara.astrology.utils

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.Log
import com.orbitara.astrology.R

object SoundEffectEngine {
    private var soundPool: SoundPool? = null
    private var isInitialized = false
    private val soundIds = mutableMapOf<Int, Int>()
    
    var isEnabled = true

    fun init(context: Context) {
        if (isInitialized) return
        
        try {
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
                
            soundPool = SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(audioAttributes)
                .build()
                
            // Load sounds
            loadSound(context, R.raw.sfx_selection_tick)
            loadSound(context, R.raw.sfx_card_flip)
            loadSound(context, R.raw.sfx_celestial_chime)
            loadSound(context, R.raw.sfx_unlock_glow)
            loadSound(context, R.raw.sfx_cosmic_whoosh)
            loadSound(context, R.raw.sfx_deep_resonance)
            loadSound(context, R.raw.sfx_gentle_bell)
            loadSound(context, R.raw.sfx_dissolve)
            
            isInitialized = true
        } catch (e: Exception) {
            Log.e("SoundEffectEngine", "Failed to initialize SoundPool", e)
        }
    }
    
    private fun loadSound(context: Context, resId: Int) {
        try {
            soundPool?.let { pool ->
                val soundId = pool.load(context, resId, 1)
                soundIds[resId] = soundId
            }
        } catch (e: Exception) {
            Log.e("SoundEffectEngine", "Failed to load sound $resId", e)
        }
    }

    fun play(resId: Int, volume: Float = 1.0f) {
        if (!isEnabled || !isInitialized) return
        
        val soundId = soundIds[resId] ?: return
        try {
            soundPool?.play(soundId, volume, volume, 1, 0, 1.0f)
        } catch (e: Exception) {
            Log.e("SoundEffectEngine", "Failed to play sound $resId", e)
        }
    }

    fun playCardFlip() = play(R.raw.sfx_card_flip, 0.85f)
    fun playChime() = play(R.raw.sfx_celestial_chime, 0.90f)
    fun playUnlock() = play(R.raw.sfx_unlock_glow, 0.80f)
    fun playWhoosh() = play(R.raw.sfx_cosmic_whoosh, 0.70f)
    fun playTick() = play(R.raw.sfx_selection_tick, 0.60f)
    
    fun release() {
        soundPool?.release()
        soundPool = null
        soundIds.clear()
        isInitialized = false
    }
}
