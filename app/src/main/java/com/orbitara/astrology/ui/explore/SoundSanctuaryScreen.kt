package com.orbitara.astrology.ui.explore

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.animation.core.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.orbitara.astrology.data.PaywallContext
import com.orbitara.astrology.data.SubscriptionManager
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

/** Timer choices in minutes. 0 means no timer. */
internal val SanctuaryTimers = listOf(5, 10, 15, 20, 30, 0)

/** Box breathing: four phases of four seconds. */
internal val SanctuaryBreathPhases = listOf("Breathe in", "Hold", "Breathe out", "Rest")
internal const val SanctuaryBreathSeconds = 4

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

internal fun sanctuaryClock(totalSeconds: Int): String {
    val s = totalSeconds.coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

/** Playback remains deliberate: no autoplay, pause on background, release on exit. */
@Composable
fun SoundSanctuaryScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val view = androidx.compose.ui.platform.LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val motion = LocalMotionPreferences.current
    val haptic = rememberHapticFeedback()
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var timer by rememberSaveable { mutableIntStateOf(15) }
    var elapsed by rememberSaveable { mutableIntStateOf(0) }
    var breathSecond by rememberSaveable { mutableIntStateOf(0) }
    var volume by rememberSaveable { mutableFloatStateOf(.6f) }
    var finished by rememberSaveable { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    val premium = SubscriptionManager.isPremiumUser.value
    val engine = remember(context) { SacredFrequencyAudioEngine(context) }
    DisposableEffect(engine) { onDispose { engine.release() } }
    LaunchedEffect(volume) { engine.setVolume(volume) }
    DisposableEffect(activity, view, playing) {
        if (playing) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            view.keepScreenOn = true
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            view.keepScreenOn = false
        }
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) playing = false }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var loadedHz by remember { mutableIntStateOf(0) }
    LaunchedEffect(playing, selected) {
        if (playing) {
            if (loadedHz != SanctuaryTones[selected].hz) {
                engine.play(SanctuaryTones[selected].hz)
                loadedHz = SanctuaryTones[selected].hz
            } else engine.resume()
        } else engine.pause()
    }
    LaunchedEffect(playing, timer) {
        while (playing) {
            delay(1000)
            elapsed++
            breathSecond = (breathSecond + 1) % 16
            if (timer > 0 && elapsed >= timer * 60) {
                playing = false
                finished = true
                haptic.play(HapticFeedbackType.Light)
            }
        }
    }
    LaunchedEffect(premium) {
        if (!premium && selected >= SanctuaryFreeTones) playing = false
    }
    val phase = breathSecond / SanctuaryBreathSeconds
    val breath by animateFloatAsState(
        if (motion.reduceMotion || !playing) .5f else if (phase < 2) 1f else 0f,
        animationSpec = tween(motion.duration(SanctuaryBreathSeconds * 1000), easing = LinearEasing), label = "sanctuary_breath")
    // The paywall is the app's own full-screen page above the tab bar, with its own Back.
    androidx.activity.compose.BackHandler(enabled = !SubscriptionManager.showPaywallDialog.value) { onBack() }
    SoundSanctuaryContent(selected, timer, elapsed, playing, finished, phase, { breath }, volume, premium,
        onClose = onBack,
        onSelect = { index ->
            if (index >= SanctuaryFreeTones && !premium) {
                playing = false
                SubscriptionManager.showPaywall(PaywallContext.FeatureGate("Sound: all tones"))
            } else if (selected != index) {
                selected = index
                elapsed = 0
                breathSecond = 0
                finished = false
            }
        },
        onPlayPause = {
            if (selected >= SanctuaryFreeTones && !premium) {
                playing = false
                SubscriptionManager.showPaywall(PaywallContext.FeatureGate("Sound: all tones"))
            } else {
                if (finished) { elapsed = 0; breathSecond = 0; finished = false }
                playing = !playing
                haptic.play(HapticFeedbackType.Light)
            }
        },
        onTimer = { timer = it; elapsed = 0; finished = false },
        onVolume = { volume = it }, modifier = modifier)
}
