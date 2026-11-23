package com.orbitara.astrology.ui.explore

import android.os.SystemClock
import androidx.compose.animation.core.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.orbitara.astrology.R
import com.orbitara.astrology.data.AccountScopedData
import com.orbitara.astrology.data.AuthManager
import com.orbitara.astrology.data.PaywallContext
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.ui.components.WellnessAudio
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.delay

/**
 * How much we actually know about a tone. Shown on every tone, because a reader who can see
 * the difference between "early research" and "tradition" trusts everything else we say.
 */
internal enum class SanctuaryEvidence(val label: String) {
    EARLY_RESEARCH("Early research"),
    TRADITION("Tradition, not yet studied"),
}

/**
 * One steady tone, told the way a person decides: what it is good for in real life, how to use
 * it tonight, where it comes from, and how much is known.
 *
 * Copy rules: say what people use it for, never what it cures. No claim that a tone treats pain,
 * changes hormones or heals anything. Where a study exists it is described with its size.
 * (Play policy on health claims; BRAND.md provenance position.)
 */
internal data class SanctuaryTone(
    val hz: Int,
    val name: String,
    val oneLine: String,
    val moments: List<String>,
    val ritual: String,
    val story: String,
    val evidence: SanctuaryEvidence,
    val evidenceNote: String,
)

// Order matters: the first two are free, the rest are Pro.
internal val SanctuaryTones = listOf(
    SanctuaryTone(
        hz = 432,
        name = "The settling tone",
        oneLine = "Low, round and unhurried. The one to fall asleep to.",
        moments = listOf("Winding down for sleep", "A racing mind at night", "Reading or journaling"),
        ritual = "Lights low, phone face down. Set 20 minutes, breathe with the line, and let the timer end it for you.",
        story = "Most music today is tuned so the note A is 440 Hz, a standard fixed in 1975. Some musicians prefer the slightly lower 432 Hz and describe it as warmer.",
        evidence = SanctuaryEvidence.EARLY_RESEARCH,
        evidenceNote = "A small 2019 double-blind pilot (33 people) found music tuned to 432 Hz lowered heart rate a little more than the same music at 440 Hz.",
    ),
    SanctuaryTone(
        hz = 528,
        name = "The warm tone",
        oneLine = "Soft and steady. Made for heavy days and a tense body.",
        moments = listOf("Cramp days, with a heat pad", "Body tension after a long day", "Stress before a big moment"),
        ritual = "Lie down with a hot water bottle or heat pad on your stomach or back. Play 15 minutes and breathe with the line, slower on every out-breath.",
        story = "One of the six \"Solfeggio\" tones popularised in the 1970s to 90s, nicknamed the love frequency.",
        evidence = SanctuaryEvidence.EARLY_RESEARCH,
        evidenceNote = "A small 2018 study of 9 adults reported lower stress markers in saliva after 528 Hz music than after 440 Hz. Heat and slow breathing are the widely recommended comforts for period pain; the tone gives you something to breathe with.",
    ),
    SanctuaryTone(
        hz = 639,
        name = "The connection tone",
        oneLine = "Open and even. For the moments between two people.",
        moments = listOf("After an argument", "Before a hard conversation", "A quiet evening together"),
        ritual = "Play it low in the room before you talk. Do two rounds of breathing together, then start with what you appreciate.",
        story = "A Solfeggio tone traditionally linked with relationships and harmony.",
        evidence = SanctuaryEvidence.TRADITION,
        evidenceNote = "No clinical studies yet. Use it as a calm backdrop; the breathing is what does the settling.",
    ),
    SanctuaryTone(
        hz = 741,
        name = "The clarity tone",
        oneLine = "Clean and bright. A backdrop for focus.",
        moments = listOf("Deep work or study", "Stuck on a decision", "Morning planning"),
        ritual = "Set 30 minutes, write the one thing you must finish at the top of a page, and work until the timer ends.",
        story = "A Solfeggio tone traditionally tied to clearing the mind.",
        evidence = SanctuaryEvidence.TRADITION,
        evidenceNote = "No clinical studies yet. Steady sound can mask distracting noise, which many people find helps them focus.",
    ),
    SanctuaryTone(
        hz = 396,
        name = "The release tone",
        oneLine = "Deep and slow. For putting something down.",
        moments = listOf("A worry you keep replaying", "Guilt or regret", "After a hard phone call"),
        ritual = "Write the worry on paper, then play 10 minutes. On each out-breath, loosen your jaw and shoulders.",
        story = "The lowest of the six original Solfeggio tones, traditionally linked with letting go of fear.",
        evidence = SanctuaryEvidence.TRADITION,
        evidenceNote = "No clinical studies yet. Writing a worry down before rest is a well-used technique for a busy mind.",
    ),
    SanctuaryTone(
        hz = 852,
        name = "The quiet tone",
        oneLine = "High and clear. For a quieter head.",
        moments = listOf("Meditation", "Overthinking", "Before a decision"),
        ritual = "Sit upright, eyes closed. Count ten slow breaths with the line, then start again at one.",
        story = "A Solfeggio tone traditionally tied to intuition.",
        evidence = SanctuaryEvidence.TRADITION,
        evidenceNote = "No clinical studies yet. Counting breaths is a classic way to steady attention.",
    ),
    SanctuaryTone(
        hz = 963,
        name = "The reset tone",
        oneLine = "Bright and spacious. For starting fresh.",
        moments = listOf("Reset after a heavy day", "Before sleep on a busy night", "Meditation practice"),
        ritual = "Stand at a window if you can. Five minutes, breathing with the line, then do one small kind thing for yourself.",
        story = "The highest of the nine Solfeggio tones, traditionally linked with renewal.",
        evidence = SanctuaryEvidence.TRADITION,
        evidenceNote = "No clinical studies yet. A short pause between one part of the day and the next is the point.",
    ),
)

/** Need-first entry points. Tapping one picks the tone people most often use for it. */
internal val SanctuaryNeeds = listOf(
    "Sleep" to 432,
    "Cramp days" to 528,
    "Stress" to 528,
    "After an argument" to 639,
    "Focus" to 741,
    "A worry" to 396,
    "Overthinking" to 852,
    "Reset" to 963,
)

internal const val SanctuaryFreeTones = 2

private val SanctuaryAudioFiles = mapOf(
    432 to R.raw.freq_432,
    528 to R.raw.freq_528,
    639 to R.raw.freq_639,
    741 to R.raw.freq_741,
    396 to R.raw.freq_396,
    852 to R.raw.freq_852,
    963 to R.raw.freq_963,
)

/** Timer choices in minutes. 0 means no timer. */
internal val SanctuaryTimers = listOf(5, 10, 15, 20, 30, 0)

/** Box breathing: four phases of four seconds. */
internal val SanctuaryBreathPhases = listOf("Breathe in", "Hold", "Breathe out", "Rest")
internal const val SanctuaryBreathSeconds = 4

internal fun sanctuaryClock(totalSeconds: Int): String {
    val s = totalSeconds.coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

internal data class SanctuaryTime(val elapsedMillis: Long = 0, val breathMillis: Long = 0) {
    fun advance(delta: Long, timerMinutes: Int): SanctuaryTime {
        val available = if (timerMinutes == 0) Long.MAX_VALUE else (timerMinutes * 60_000L - elapsedMillis).coerceAtLeast(0)
        val played = delta.coerceIn(0, available)
        return SanctuaryTime(elapsedMillis + played, (breathMillis + played) % 16_000)
    }
}

/** Playback starts only by request and stops when the reader leaves or the timer ends. */
@Composable
fun SoundSanctuaryScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val view = androidx.compose.ui.platform.LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val motion = LocalMotionPreferences.current
    val haptic = rememberHapticFeedback()
    val owner = remember { AuthManager.getCurrentUser()?.uid }
    val epoch = remember { AccountScopedData.epoch.intValue }
    val currentEpoch = AccountScopedData.epoch.intValue
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var timer by rememberSaveable { mutableIntStateOf(15) }
    var time by rememberSaveable(stateSaver = listSaver<SanctuaryTime, Long>(
        save = { listOf(it.elapsedMillis, it.breathMillis) },
        restore = { SanctuaryTime(it[0], it[1]) },
    )) { mutableStateOf(SanctuaryTime()) }
    var volume by rememberSaveable { mutableFloatStateOf(.6f) }
    var finished by rememberSaveable { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var lastTick by remember { mutableLongStateOf(0L) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    val premium = SubscriptionManager.isPremiumUser.value
    val paywall = SubscriptionManager.showPaywallDialog.value
    val engine = remember(context) { WellnessAudio(context) }

    fun isCurrent(): Boolean =
        AccountScopedData.epoch.intValue == epoch && AuthManager.getCurrentUser()?.uid == owner

    fun tick() {
        if (!playing) return
        val now = SystemClock.elapsedRealtime()
        time = time.advance(now - lastTick, timer)
        lastTick = now
        if (timer > 0 && time.elapsedMillis >= timer * 60_000L) {
            playing = false
            finished = true
            engine.pause()
            haptic.play(HapticFeedbackType.Light)
        }
    }

    fun pause() {
        tick()
        playing = false
        engine.pause()
    }

    fun startTone() {
        if (!isCurrent() || !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) ||
            (selected >= SanctuaryFreeTones && !SubscriptionManager.isPremiumUser.value)) return
        engine.setVolume(volume)
        playing = engine.play(SanctuaryAudioFiles.getValue(SanctuaryTones[selected].hz))
        playbackError = if (playing) null else WellnessAudio.PLAYBACK_ERROR
        lastTick = SystemClock.elapsedRealtime()
    }

    DisposableEffect(engine, lifecycleOwner) {
        engine.onStopped = { error -> pause(); playbackError = error }
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_PAUSE) pause() }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            engine.onStopped = null
            engine.release()
        }
    }
    if (playing) {
        DisposableEffect(view) {
            val wasKeptOn = view.keepScreenOn
            view.keepScreenOn = true
            onDispose { view.keepScreenOn = wasKeptOn }
        }
    }
    LaunchedEffect(playing) {
        while (playing) {
            delay(200)
            tick()
        }
    }
    LaunchedEffect(premium, paywall, currentEpoch) {
        if (!isCurrent()) {
            pause()
            engine.release()
            onBack()
        } else if (!premium && selected >= SanctuaryFreeTones) {
            pause()
            engine.release()
            selected = 0
            time = SanctuaryTime()
            finished = false
            playbackError = null
        } else if (paywall) pause()
    }

    val elapsed = (time.elapsedMillis / 1000).toInt()
    val phase = (time.breathMillis / (1000 * SanctuaryBreathSeconds)).toInt()
    val breath by animateFloatAsState(
        if (motion.reduceMotion || !playing) .5f else if (phase < 2) 1f else 0f,
        animationSpec = tween(motion.duration(SanctuaryBreathSeconds * 1000), easing = LinearEasing), label = "sanctuary_breath")
    SoundSanctuaryContent(selected, timer, elapsed, playing, finished, phase, { breath }, volume, premium,
        onClose = { pause(); onBack() },
        onSelect = { index ->
            if (index >= SanctuaryFreeTones && !SubscriptionManager.isPremiumUser.value) {
                pause()
                SubscriptionManager.showPaywall(PaywallContext.FeatureGate("Sound: all tones"))
            } else if (selected != index) {
                tick()
                val wasPlaying = playing
                selected = index
                time = SanctuaryTime()
                finished = false
                playbackError = null
                if (wasPlaying) startTone()
            }
        },
        onPlayPause = {
            if (selected >= SanctuaryFreeTones && !SubscriptionManager.isPremiumUser.value) {
                pause()
                SubscriptionManager.showPaywall(PaywallContext.FeatureGate("Sound: all tones"))
            } else if (playing) {
                pause()
                haptic.play(HapticFeedbackType.Light)
            } else {
                if (finished) { time = SanctuaryTime(); finished = false }
                startTone()
                if (playing) haptic.play(HapticFeedbackType.Light)
            }
        },
        onTimer = { chosen ->
            tick()
            timer = chosen
            time = time.copy(elapsedMillis = 0)
            finished = false
        },
        onVolume = { level -> volume = level; engine.setVolume(level) },
        modifier = modifier,
        playbackError = playbackError,
    )
}
