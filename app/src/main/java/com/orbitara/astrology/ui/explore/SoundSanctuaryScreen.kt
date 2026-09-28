package com.orbitara.astrology.ui.explore

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.orbitara.astrology.data.PaywallContext
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.OrbitaraEyebrow
import com.orbitara.astrology.theme.OrbitaraSansFamily
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.ui.premium.PremiumScreen
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * How much we actually know about a tone. Shown on every tone, because a reader who can see
 * the difference between "early research" and "tradition" trusts everything else we say.
 */
private enum class Evidence(val label: String) {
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
private data class Tone(
    val hz: Int,
    val name: String,
    val oneLine: String,
    val moments: List<String>,
    val ritual: String,
    val story: String,
    val evidence: Evidence,
    val evidenceNote: String,
)

// Order matters: the first two are free, the rest are Pro.
private val TONES = listOf(
    Tone(
        hz = 432,
        name = "The settling tone",
        oneLine = "Low, round and unhurried. The one to fall asleep to.",
        moments = listOf("Winding down for sleep", "A racing mind at night", "Reading or journaling"),
        ritual = "Lights low, phone face down. Set 20 minutes, breathe with the circle, and let the timer end it for you.",
        story = "Most music today is tuned so the note A is 440 Hz, a standard fixed in 1975. Some musicians prefer the slightly lower 432 Hz and describe it as warmer.",
        evidence = Evidence.EARLY_RESEARCH,
        evidenceNote = "A small 2019 double-blind pilot (33 people) found music tuned to 432 Hz lowered heart rate a little more than the same music at 440 Hz.",
    ),
    Tone(
        hz = 528,
        name = "The warm tone",
        oneLine = "Soft and steady. Made for heavy days and a tense body.",
        moments = listOf("Cramp days, with a heat pad", "Body tension after a long day", "Stress before a big moment"),
        ritual = "Lie down with a hot water bottle or heat pad on your stomach or back. Play 15 minutes and breathe with the circle, slower on every out-breath.",
        story = "One of the six \"Solfeggio\" tones popularised in the 1970s to 90s, nicknamed the love frequency.",
        evidence = Evidence.EARLY_RESEARCH,
        evidenceNote = "A small 2018 study of 9 adults reported lower stress markers in saliva after 528 Hz music than after 440 Hz. Heat and slow breathing are the widely recommended comforts for period pain; the tone gives you something to breathe with.",
    ),
    Tone(
        hz = 639,
        name = "The connection tone",
        oneLine = "Open and even. For the moments between two people.",
        moments = listOf("After an argument", "Before a hard conversation", "A quiet evening together"),
        ritual = "Play it low in the room before you talk. Do two rounds of breathing together, then start with what you appreciate.",
        story = "A Solfeggio tone traditionally linked with relationships and harmony.",
        evidence = Evidence.TRADITION,
        evidenceNote = "No clinical studies yet. Use it as a calm backdrop; the breathing is what does the settling.",
    ),
    Tone(
        hz = 741,
        name = "The clarity tone",
        oneLine = "Clean and bright. A backdrop for focus.",
        moments = listOf("Deep work or study", "Stuck on a decision", "Morning planning"),
        ritual = "Set 30 minutes, write the one thing you must finish at the top of a page, and work until the timer ends.",
        story = "A Solfeggio tone traditionally tied to clearing the mind.",
        evidence = Evidence.TRADITION,
        evidenceNote = "No clinical studies yet. Steady sound can mask distracting noise, which many people find helps them focus.",
    ),
    Tone(
        hz = 396,
        name = "The release tone",
        oneLine = "Deep and slow. For putting something down.",
        moments = listOf("A worry you keep replaying", "Guilt or regret", "After a hard phone call"),
        ritual = "Write the worry on paper, then play 10 minutes. On each out-breath, loosen your jaw and shoulders.",
        story = "The lowest of the Solfeggio tones, traditionally linked with letting go of fear.",
        evidence = Evidence.TRADITION,
        evidenceNote = "No clinical studies yet. Writing a worry down before rest is a well-used technique for a busy mind.",
    ),
    Tone(
        hz = 852,
        name = "The quiet tone",
        oneLine = "High and clear. For a quieter head.",
        moments = listOf("Meditation", "Overthinking", "Before a decision"),
        ritual = "Sit upright, eyes closed. Count ten slow breaths with the circle, then start again at one.",
        story = "A Solfeggio tone traditionally tied to intuition.",
        evidence = Evidence.TRADITION,
        evidenceNote = "No clinical studies yet. Counting breaths is a classic way to steady attention.",
    ),
    Tone(
        hz = 963,
        name = "The reset tone",
        oneLine = "Bright and spacious. For starting fresh.",
        moments = listOf("Reset after a heavy day", "Before sleep on a busy night", "Meditation practice"),
        ritual = "Stand at a window if you can. Five minutes, breathing with the circle, then do one small kind thing for yourself.",
        story = "The highest Solfeggio tone, traditionally linked with renewal.",
        evidence = Evidence.TRADITION,
        evidenceNote = "No clinical studies yet. A short pause between one part of the day and the next is the point.",
    ),
)

/** Need-first entry points. Tapping one picks the tone people most often use for it. */
private val NEEDS = listOf(
    "Sleep" to 432,
    "Cramp days" to 528,
    "Stress" to 528,
    "After an argument" to 639,
    "Focus" to 741,
    "A worry" to 396,
    "Overthinking" to 852,
    "Reset" to 963,
)

private const val FREE_TONES = 2

/** Timer choices in minutes. 0 means no timer. */
private val TIMER_CHOICES = listOf(5, 10, 15, 20, 30, 0)

/** Box breathing: four phases of four seconds. */
private val BREATH_PHASES = listOf("Breathe in", "Hold", "Breathe out", "Rest")
private const val BREATH_PHASE_SECONDS = 4

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun formatClock(totalSeconds: Int): String {
    val s = totalSeconds.coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

private val SerifDisplay = TextStyle(fontFamily = OrbitaraSerifFamily, fontWeight = FontWeight.Normal)
private val Sans = TextStyle(fontFamily = OrbitaraSansFamily, fontWeight = FontWeight.Normal)

/**
 * Sound Sanctuary: steady tones to breathe with, chosen by what you need right now.
 *
 * Behaviour kept from the previous version, on purpose:
 * - Nothing plays until the user presses Play; audio stops when the page closes and pauses in
 *   the background; the screen stays awake only while a tone plays.
 * - Box breathing (4 s in, hold, out, rest). With reduced motion the circle holds still.
 */
@Composable
fun SoundSanctuaryScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()
    val activity = remember(context) { context.findActivity() }
    val view = androidx.compose.ui.platform.LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val motion = LocalMotionPreferences.current
    val showVideo = !motion.reduceMotion

    val pager = rememberPagerState(initialPage = 0) { TONES.size }
    var selectedIndex by remember { mutableIntStateOf(0) }
    val selectedTone = TONES[selectedIndex]
    var isPlaying by remember { mutableStateOf(false) }
    var selectedTimerMinutes by remember { mutableIntStateOf(15) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var breathSecond by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    var sessionsCompleted by remember { mutableIntStateOf(0) }

    val isPremium = SubscriptionManager.isPremiumUser.value
    var showPaywall by remember { mutableStateOf(false) }

    fun isLocked(index: Int) = index >= FREE_TONES && !isPremium

    fun choose(index: Int) {
        if (isLocked(index)) {
            showPaywall = true
            return
        }
        if (index != selectedIndex) {
            selectedIndex = index
            elapsedSeconds = 0
            finished = false
        }
        scope.launch {
            if (motion.reduceMotion) pager.scrollToPage(index) else pager.animateScrollToPage(index)
        }
    }

    // Swiping the tone cards selects the tone, unless it is locked.
    LaunchedEffect(pager.settledPage) {
        val page = pager.settledPage
        if (!isLocked(page) && page != selectedIndex) {
            selectedIndex = page
            elapsedSeconds = 0
            finished = false
        }
    }

    androidx.activity.compose.BackHandler {
        if (showPaywall) showPaywall = false else onBack()
    }

    DisposableEffect(activity, view, isPlaying) {
        if (isPlaying) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            view.keepScreenOn = true
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            view.keepScreenOn = false
        }
    }

    val audioEngine = remember { SacredFrequencyAudioEngine(context).apply { setVolume(0.6f) } }
    DisposableEffect(audioEngine) {
        onDispose { audioEngine.release() }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) isPlaying = false
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val loadedHz = remember { mutableIntStateOf(0) }
    LaunchedEffect(isPlaying, selectedTone.hz) {
        if (isPlaying) {
            if (loadedHz.intValue != selectedTone.hz) {
                audioEngine.play(selectedTone.hz)
                loadedHz.intValue = selectedTone.hz
            } else {
                audioEngine.resume()
            }
        } else {
            audioEngine.pause()
        }
    }

    LaunchedEffect(isPlaying, selectedTimerMinutes) {
        while (isPlaying) {
            delay(1000)
            elapsedSeconds++
            breathSecond = (breathSecond + 1) % (BREATH_PHASE_SECONDS * BREATH_PHASES.size)
            if (breathSecond % BREATH_PHASE_SECONDS == 0) haptic.play(HapticFeedbackType.Light)
            if (selectedTimerMinutes > 0 && elapsedSeconds >= selectedTimerMinutes * 60) {
                isPlaying = false
                finished = true
                sessionsCompleted++
                haptic.play(HapticFeedbackType.Success)
                break
            }
        }
    }

    val phaseIndex = (breathSecond / BREATH_PHASE_SECONDS).coerceIn(0, BREATH_PHASES.lastIndex)
    val breathTarget = if (!isPlaying) 0.74f else when (phaseIndex) {
        0, 1 -> 1f
        else -> 0.74f
    }
    val breathScale by animateFloatAsState(
        targetValue = if (motion.reduceMotion) 0.86f else breathTarget,
        animationSpec = tween(durationMillis = motion.duration(BREATH_PHASE_SECONDS * 1000), easing = LinearEasing),
        label = "sound_breath",
    )

    val phaseText = when {
        finished -> "Well done."
        !isPlaying -> "Press play, then breathe with the circle"
        else -> BREATH_PHASES[phaseIndex]
    }
    val timeText = when {
        selectedTimerMinutes > 0 -> "${formatClock(selectedTimerMinutes * 60 - elapsedSeconds)} left"
        else -> formatClock(elapsedSeconds)
    }

    // The waveform drifts while playing: a picture of the steady tone itself.
    val wavePhase: Float
    if (isPlaying && motion.allowAmbientMotion) {
        val infinite = rememberInfiniteTransition(label = "sound_wave")
        val v by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
            label = "sound_wave_phase",
        )
        wavePhase = v
    } else {
        wavePhase = 0f
    }

    com.orbitara.astrology.theme.ForceDarkTheme {
        val palette = com.orbitara.astrology.theme.CelestialObsidianPalette
        val c = rememberTodayColors()
        val onGold = Color(0xFF14120F)

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(palette.canvas)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        ) {
            if (showVideo) {
                Box(modifier = Modifier.fillMaxSize().alpha(0.55f)) {
                    com.orbitara.astrology.ui.components.CosmicVideoLoopPlayer(
                        videoResId = com.orbitara.astrology.R.raw.wellness_sky_loop,
                        modifier = Modifier.fillMaxSize(),
                        shape = androidx.compose.ui.graphics.RectangleShape,
                    )
                }
            }
            // A soft vignette so text always reads over the sky.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(palette.canvas.copy(alpha = 0.55f), palette.canvas.copy(alpha = 0.15f), palette.canvas.copy(alpha = 0.9f)),
                        ),
                    ),
            )
            EngravedSky(plate = SkyPlate.DRACO, placement = SkyPlacement.HeaderEnd, intensity = 0.45f, dark = true)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = c.inkSecondary, modifier = Modifier.size(22.dp))
                    }
                }

                Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                    Text(text = "ORBITARA WELLNESS", style = OrbitaraEyebrow, color = c.gold)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Sound Sanctuary",
                        style = SerifDisplay.copy(fontSize = 38.sp, lineHeight = 44.sp),
                        color = c.ink,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "A steady tone and a slow breath. Pick what you need right now and give it ten minutes.",
                        style = Sans.copy(fontSize = 15.sp, lineHeight = 22.sp),
                        color = c.inkSecondary,
                    )
                }

                // ── What do you need right now? ──
                Spacer(Modifier.height(22.dp))
                Text(
                    text = "WHAT DO YOU NEED RIGHT NOW?",
                    style = OrbitaraEyebrow.copy(fontSize = 10.sp),
                    color = c.gold,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NEEDS.forEach { (need, hz) ->
                        val index = TONES.indexOfFirst { it.hz == hz }
                        val active = index == selectedIndex
                        val locked = isLocked(index)
                        val bg by animateColorAsState(if (active) c.gold else Color.Transparent, tween(200), label = "need_bg")
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(bg)
                                .border(0.8.dp, if (active) c.gold else c.hairline, RoundedCornerShape(50))
                                .pressable(haptic = HapticFeedbackType.Selection) { choose(index) }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = need,
                                style = Sans.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Medium),
                                color = if (active) onGold else c.ink,
                            )
                            if (locked) {
                                Spacer(Modifier.width(5.dp))
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = c.inkMuted, modifier = Modifier.size(11.dp))
                            }
                        }
                    }
                }

                // ── The player ──
                Spacer(Modifier.height(26.dp))
                Box(
                    modifier = Modifier.fillMaxWidth().height(260.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val gold = c.gold
                    val hz = selectedTone.hz
                    Canvas(modifier = Modifier.size(260.dp)) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val radius = size.minDimension / 2f * 0.80f * breathScale
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(gold.copy(alpha = if (isPlaying) 0.20f else 0.10f), Color.Transparent),
                                center = center,
                                radius = radius * 1.35f,
                            ),
                            radius = radius * 1.35f,
                            center = center,
                        )
                        drawCircle(color = gold.copy(alpha = 0.06f), radius = radius, center = center)
                        drawCircle(color = gold.copy(alpha = 0.6f), radius = radius, center = center, style = Stroke(width = 1.dp.toPx()))
                        // The tone as a wave around the circle: more ripples for higher tones.
                        val ripples = (hz / 60f)
                        val amp = if (isPlaying) 5.dp.toPx() else 2.dp.toPx()
                        val path = Path()
                        val steps = 240
                        for (i in 0..steps) {
                            val t = i / steps.toFloat()
                            val ang = t * 2f * PI.toFloat()
                            val r = radius * 1.12f + amp * sin(ang * ripples + wavePhase * 2f * PI.toFloat())
                            val x = center.x + r * kotlin.math.cos(ang)
                            val y = center.y + r * sin(ang)
                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        path.close()
                        drawPath(path, color = gold.copy(alpha = if (isPlaying) 0.55f else 0.25f), style = Stroke(width = 1.dp.toPx()))
                    }
                    AnimatedContent(
                        targetState = phaseText,
                        transitionSpec = { fadeIn(tween(motion.duration(500))) togetherWith fadeOut(tween(motion.duration(300))) },
                        label = "phase_text",
                    ) { text ->
                        Text(
                            text = text,
                            style = SerifDisplay.copy(
                                fontSize = if (isPlaying || finished) 26.sp else 18.sp,
                                lineHeight = if (isPlaying || finished) 32.sp else 24.sp,
                                textAlign = TextAlign.Center,
                            ),
                            color = c.ink,
                            modifier = Modifier.padding(horizontal = 64.dp),
                        )
                    }
                }

                Text(
                    text = "${selectedTone.hz} Hz  ·  ${selectedTone.name}  ·  $timeText",
                    style = Sans.copy(fontSize = 12.5.sp),
                    color = c.inkMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                )
                if (finished) {
                    Text(
                        text = if (sessionsCompleted == 1) "One session done. Notice how your shoulders feel." else "$sessionsCompleted sessions done tonight.",
                        style = SerifDisplay.copy(fontSize = 16.sp, fontStyle = FontStyle.Italic),
                        color = c.gold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    )
                }

                Spacer(Modifier.height(16.dp))
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(c.gold)
                            .pressable(haptic = HapticFeedbackType.Medium) {
                                if (!isPlaying && finished) {
                                    finished = false
                                    elapsedSeconds = 0
                                    breathSecond = 0
                                }
                                isPlaying = !isPlaying
                            }
                            .padding(horizontal = 26.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = onGold,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when {
                                isPlaying -> "Pause"
                                finished -> "Start again"
                                elapsedSeconds > 0 -> "Resume"
                                else -> "Play ${selectedTone.hz} Hz"
                            },
                            style = Sans.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                            color = onGold,
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TIMER_CHOICES.forEach { minutes ->
                        val selected = selectedTimerMinutes == minutes
                        Text(
                            text = if (minutes == 0) "No timer" else "$minutes min",
                            style = Sans.copy(fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
                            color = if (selected) c.ink else c.inkMuted,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .border(0.8.dp, if (selected) c.gold else c.hairline, RoundedCornerShape(50))
                                .pressable(haptic = HapticFeedbackType.Selection) {
                                    selectedTimerMinutes = minutes
                                    elapsedSeconds = 0
                                    finished = false
                                }
                                .padding(horizontal = 13.dp, vertical = 8.dp),
                        )
                    }
                }

                // ── The tones, one card each ──
                Spacer(Modifier.height(34.dp))
                Text(
                    text = "THE SEVEN TONES",
                    style = OrbitaraEyebrow.copy(fontSize = 10.sp),
                    color = c.gold,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
                Spacer(Modifier.height(12.dp))
                HorizontalPager(
                    state = pager,
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    pageSpacing = 12.dp,
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.fillMaxWidth(),
                ) { page ->
                    ToneCard(
                        tone = TONES[page],
                        selected = page == selectedIndex,
                        playing = page == selectedIndex && isPlaying,
                        locked = isLocked(page),
                        onUse = { choose(page) },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    TONES.indices.forEach { i ->
                        val active = i == pager.currentPage
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .size(width = if (active) 16.dp else 6.dp, height = 6.dp)
                                .clip(CircleShape)
                                .background(if (active) c.gold else c.hairline),
                        )
                    }
                }

                // ── Why breathing with it helps ──
                Spacer(Modifier.height(30.dp))
                Column(
                    modifier = Modifier
                        .padding(horizontal = 24.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFF15151C).copy(alpha = 0.85f))
                        .border(0.8.dp, c.hairline, RoundedCornerShape(22.dp))
                        .padding(20.dp),
                ) {
                    Text(text = "WHY THE CIRCLE", style = OrbitaraEyebrow.copy(fontSize = 10.sp), color = c.gold)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Four seconds in, hold, out, rest.",
                        style = SerifDisplay.copy(fontSize = 21.sp, lineHeight = 27.sp),
                        color = c.ink,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "This is box breathing, taught by clinicians, athletes and the military to settle the body under stress. Research on slow breathing links it to a lower heart rate and a calmer mood. The tone is there to give your attention somewhere steady to rest.",
                        style = Sans.copy(fontSize = 14.sp, lineHeight = 21.sp),
                        color = c.inkSecondary,
                    )
                }

                Spacer(Modifier.height(20.dp))
                Text(
                    text = "Each option is a plain, steady tone for rest and focus. It is not a medical treatment. For pain that is severe or new, please see a doctor.",
                    style = Sans.copy(fontSize = 12.sp, lineHeight = 17.sp),
                    color = c.inkMuted,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
                if (showVideo) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Sky: ESO/B. Tafreshi (CC BY 4.0)",
                        style = Sans.copy(fontSize = 10.sp, textAlign = TextAlign.Center),
                        color = c.inkMuted.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(140.dp))
            }
        }

        if (showPaywall) {
            PremiumScreen(
                onDismiss = { showPaywall = false },
                paywallContext = PaywallContext.FeatureGate("Sound: all tones"),
            )
        }
    }
}

@Composable
private fun ToneCard(
    tone: Tone,
    selected: Boolean,
    playing: Boolean,
    locked: Boolean,
    onUse: () -> Unit,
) {
    val c = rememberTodayColors()
    val onGold = Color(0xFF14120F)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF1B1A22).copy(alpha = 0.95f), Color(0xFF111117).copy(alpha = 0.95f)),
                ),
            )
            .border(if (selected) 1.2.dp else 0.8.dp, if (selected) c.gold else c.hairline, RoundedCornerShape(26.dp))
            .padding(22.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = tone.hz.toString(),
                style = SerifDisplay.copy(fontSize = 60.sp, lineHeight = 60.sp, fontWeight = FontWeight.Light),
                color = if (selected) c.gold else c.ink,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Hz",
                style = SerifDisplay.copy(fontSize = 20.sp),
                color = c.inkSecondary,
                modifier = Modifier.padding(bottom = 9.dp),
            )
            Spacer(Modifier.weight(1f))
            EvidenceBadge(tone.evidence)
        }
        Text(
            text = tone.name,
            style = SerifDisplay.copy(fontSize = 22.sp, fontStyle = FontStyle.Italic),
            color = c.ink,
        )
        Spacer(Modifier.height(4.dp))
        Text(text = tone.oneLine, style = Sans.copy(fontSize = 14.sp, lineHeight = 20.sp), color = c.inkSecondary)

        Spacer(Modifier.height(18.dp))
        Text(text = "PEOPLE USE IT FOR", style = OrbitaraEyebrow.copy(fontSize = 9.5.sp), color = c.gold)
        Spacer(Modifier.height(8.dp))
        tone.moments.forEach { m ->
            Row(modifier = Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(5.dp).clip(CircleShape).background(c.gold))
                Spacer(Modifier.width(10.dp))
                Text(text = m, style = Sans.copy(fontSize = 14.5.sp), color = c.ink)
            }
        }

        Spacer(Modifier.height(16.dp))
        Text(text = "TRY IT TONIGHT", style = OrbitaraEyebrow.copy(fontSize = 9.5.sp), color = c.gold)
        Spacer(Modifier.height(6.dp))
        Text(text = tone.ritual, style = Sans.copy(fontSize = 14.sp, lineHeight = 21.sp), color = c.inkSecondary)

        Spacer(Modifier.height(16.dp))
        Text(text = "THE STORY", style = OrbitaraEyebrow.copy(fontSize = 9.5.sp), color = c.gold)
        Spacer(Modifier.height(6.dp))
        Text(text = tone.story, style = Sans.copy(fontSize = 13.5.sp, lineHeight = 20.sp), color = c.inkSecondary)
        Spacer(Modifier.height(8.dp))
        Text(text = tone.evidenceNote, style = Sans.copy(fontSize = 12.5.sp, lineHeight = 18.sp), color = c.inkMuted)

        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(if (selected && !locked) Color.Transparent else c.gold)
                .border(0.8.dp, c.gold, RoundedCornerShape(50))
                .pressable(haptic = HapticFeedbackType.Selection, onClick = onUse)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (locked) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = onGold, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = when {
                    locked -> "Unlock with Pro"
                    playing -> "Playing now"
                    selected -> "Selected"
                    else -> "Use this tone"
                },
                style = Sans.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                color = if (selected && !locked) c.gold else onGold,
            )
        }
    }
}

@Composable
private fun EvidenceBadge(evidence: Evidence) {
    val c = rememberTodayColors()
    val strong = evidence == Evidence.EARLY_RESEARCH
    Text(
        text = evidence.label,
        style = Sans.copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.3.sp),
        color = if (strong) c.gold else c.inkMuted,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .border(0.8.dp, if (strong) c.gold.copy(alpha = 0.6f) else c.hairline, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}
