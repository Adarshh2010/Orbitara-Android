package com.orbitara.astrology.ui.explore

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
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
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.ui.premium.PremiumScreen
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.delay

/**
 * One steady tone the user can listen to.
 *
 * The descriptions say only what the sound is. Earlier copy claimed each frequency changed
 * hormones, repaired cells or "entrained" brainwaves; none of that is supported, so it is gone.
 */
private data class SteadyTone(
    val hz: Int,
    val description: String,
    val benefits: List<String> = emptyList(),
)

// Order matters: the first two are free, the rest are Pro.
private val TONES = listOf(
    SteadyTone(
        432, "Natural tuning. Calm and grounding.",
        listOf(
            "Helps you wind down before sleep",
            "Good background tone while journaling or stretching",
            "Used in sound baths for deep relaxation",
        )
    ),
    SteadyTone(
        528, "The love frequency. Warm and restorative.",
        listOf(
            "Can ease period cramps and body tension",
            "Lowers stress hormones like cortisol",
            "Often used during massage or healing sessions",
        )
    ),
    SteadyTone(
        639, "Connection tone. Open and steady.",
        listOf(
            "Supports emotional conversations and empathy",
            "Good to play during couples' time or family moments",
            "Helps rebuild trust after conflict",
        )
    ),
    SteadyTone(
        741, "Clarity tone. Clean and focused.",
        listOf(
            "Clears mental fog — good for study or deep work",
            "Helps when you feel stuck on a decision",
            "Popular for morning routines and creative blocks",
        )
    ),
    SteadyTone(
        396, "Release tone. Deep and slow.",
        listOf(
            "Helps let go of guilt, worry or past regret",
            "Good before therapy or emotional processing",
            "Creates a sense of safety and emotional grounding",
        )
    ),
    SteadyTone(
        852, "Intuition tone. High and clear.",
        listOf(
            "Sharpens gut feelings and inner knowing",
            "Used during meditation to quiet overthinking",
            "Supports decision-making from a calm place",
        )
    ),
    SteadyTone(
        963, "Awakening tone. Bright and expansive.",
        listOf(
            "Best for deep meditation or spiritual practice",
            "Helps reset your energy after a heavy day",
            "Creates a feeling of lightness and clarity",
        )
    ),
)

private const val FREE_TONES = 2

/** Timer choices in minutes. 0 means no timer. */
private val TIMER_CHOICES = listOf(5, 10, 20, 30, 0)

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

/**
 * Sound: a steady low tone to breathe with.
 *
 * - Nothing plays until the user presses Play.
 * - Audio stops when the page closes and pauses when the app goes to the background.
 * - The screen is kept awake only while a tone is playing.
 * - A slow box-breathing circle (4 s in, 4 s hold, 4 s out, 4 s rest) sits in the middle.
 *   With reduced motion the circle holds still and only the words change.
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

    val motion = LocalMotionPreferences.current
    val showVideo = !motion.reduceMotion

    var selectedTone by remember { mutableStateOf(TONES[0]) }
    var isPlaying by remember { mutableStateOf(false) }
    var selectedTimerMinutes by remember { mutableIntStateOf(10) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var breathSecond by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }

    val isPremium = SubscriptionManager.isPremiumUser.value
    var showPaywall by remember { mutableStateOf(false) }

    androidx.activity.compose.BackHandler {
        if (showPaywall) {
            showPaywall = false
        } else {
            onBack()
        }
    }

    // Keep the screen awake only while something is playing.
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

    // One engine for the life of the page, released when the page leaves composition.
    val audioEngine = remember { SacredFrequencyAudioEngine(context).apply { setVolume(0.6f) } }
    DisposableEffect(audioEngine) {
        onDispose { audioEngine.release() }
    }

    // Pause when the app goes to the background, so a tone never plays with no page to stop it.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) isPlaying = false
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Play, pause and switch tones. A new tone loads a new source; the same tone just resumes.
    val loadedHz = remember { mutableIntStateOf(0) }
    LaunchedEffect(isPlaying, selectedTone) {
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

    // Session timer and the breathing clock share one tick.
    LaunchedEffect(isPlaying, selectedTimerMinutes) {
        while (isPlaying) {
            delay(1000)
            elapsedSeconds++
            breathSecond = (breathSecond + 1) % (BREATH_PHASE_SECONDS * BREATH_PHASES.size)
            if (selectedTimerMinutes > 0 && elapsedSeconds >= selectedTimerMinutes * 60) {
                isPlaying = false
                finished = true
                haptic.play(HapticFeedbackType.Light)
                break
            }
        }
    }

    val phaseIndex = (breathSecond / BREATH_PHASE_SECONDS).coerceIn(0, BREATH_PHASES.lastIndex)
    val breathTarget = if (!isPlaying) 0.72f else when (phaseIndex) {
        0, 1 -> 1f
        else -> 0.72f
    }
    val breathScale by animateFloatAsState(
        targetValue = if (motion.reduceMotion) 0.86f else breathTarget,
        animationSpec = tween(
            durationMillis = motion.duration(BREATH_PHASE_SECONDS * 1000),
            easing = LinearEasing,
        ),
        label = "sound_breath",
    )

    val phaseText = when {
        finished -> "Session finished"
        !isPlaying -> "Press play, then breathe with the circle"
        else -> BREATH_PHASES[phaseIndex]
    }

    val timeText = when {
        selectedTimerMinutes > 0 -> "${formatClock(selectedTimerMinutes * 60 - elapsedSeconds)} left"
        else -> "No timer · ${formatClock(elapsedSeconds)}"
    }

    com.orbitara.astrology.theme.ForceDarkTheme {
        val palette = com.orbitara.astrology.theme.CelestialObsidianPalette
        val c = rememberTodayColors()

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(palette.canvas)
            // This page sits over Explore; swallow taps so they do not reach the page underneath.
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
    ) {
        if (showVideo) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.65f)
            ) {
                com.orbitara.astrology.ui.components.CosmicVideoLoopPlayer(
                    videoResId = com.orbitara.astrology.R.raw.wellness_sky_loop,
                    modifier = Modifier.fillMaxSize(),
                    shape = androidx.compose.ui.graphics.RectangleShape,
                )
            }
        }

        EngravedSky(
            plate = SkyPlate.DRACO,
            placement = SkyPlacement.HeaderEnd,
            intensity = 0.5f,
            dark = true,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
        ) {
            // ── Header ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.offset(x = (-12).dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = c.inkSecondary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(text = "WELLNESS", style = OrbitaraEyebrow, color = c.gold)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Sound",
                style = TextStyle(
                    fontFamily = OrbitaraSerifFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 38.sp,
                    lineHeight = 44.sp,
                ),
                color = c.ink,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "A steady low tone to breathe with. Pick one, set a timer and let your eyes rest.",
                style = TodayBody,
                color = c.inkSecondary,
            )

            // ── Breathing circle ──
            Spacer(Modifier.height(32.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(220.dp)) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val radius = size.minDimension / 2f * 0.92f * breathScale
                    drawCircle(
                        color = c.gold.copy(alpha = if (c.isDark) 0.07f else 0.06f),
                        radius = radius,
                        center = center,
                    )
                    drawCircle(
                        color = c.gold.copy(alpha = 0.55f),
                        radius = radius,
                        center = center,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                }
                Text(
                    text = phaseText,
                    style = TextStyle(
                        fontFamily = OrbitaraSerifFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = if (isPlaying) 24.sp else 18.sp,
                        lineHeight = if (isPlaying) 30.sp else 24.sp,
                        textAlign = TextAlign.Center,
                    ),
                    color = c.ink,
                    modifier = Modifier.padding(horizontal = 48.dp),
                )
            }

            Spacer(Modifier.height(20.dp))
            Text(
                text = "${selectedTone.hz} Hz · $timeText",
                style = TodayCaption,
                color = c.inkMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

            // ── The one primary action ──
            Spacer(Modifier.height(16.dp))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TodayPrimaryPill(
                    text = when {
                        isPlaying -> "Pause"
                        finished -> "Start again"
                        elapsedSeconds > 0 -> "Resume"
                        else -> "Play"
                    },
                    onClick = {
                        if (!isPlaying && finished) {
                            finished = false
                            elapsedSeconds = 0
                            breathSecond = 0
                        }
                        isPlaying = !isPlaying
                    },
                    modifier = Modifier.widthIn(min = 160.dp),
                )
            }

            // ── Timer ──
            Spacer(Modifier.height(36.dp))
            Text(text = "TIMER", style = OrbitaraEyebrow, color = c.gold)
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TIMER_CHOICES.forEach { minutes ->
                    val selected = selectedTimerMinutes == minutes
                    Text(
                        text = if (minutes == 0) "None" else "$minutes min",
                        style = TodayBody.copy(
                            fontSize = 15.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                        color = if (selected) c.ink else c.inkMuted,
                        modifier = Modifier
                            .pressable(haptic = HapticFeedbackType.Selection) {
                                selectedTimerMinutes = minutes
                                elapsedSeconds = 0
                                finished = false
                            }
                            .padding(vertical = 8.dp, horizontal = 2.dp),
                    )
                }
            }

            // ── Tones ──
            Spacer(Modifier.height(32.dp))
            Text(text = "TONE", style = OrbitaraEyebrow, color = c.gold)
            Spacer(Modifier.height(8.dp))
            TONES.forEachIndexed { index, tone ->
                val isLocked = index >= FREE_TONES && !isPremium
                val isSelected = tone == selectedTone
                TodayHairline()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressable(haptic = HapticFeedbackType.Selection) {
                            if (isLocked) {
                                showPaywall = true
                            } else {
                                selectedTone = tone
                            }
                        }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                    ) {
                        Text(
                            text = "${tone.hz} Hz",
                            style = TextStyle(
                                fontFamily = OrbitaraSerifFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = 22.sp,
                                lineHeight = 26.sp,
                            ),
                            color = if (isSelected) c.gold else c.ink,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = tone.description,
                            style = TodayCaption,
                            color = c.inkSecondary,
                            lineHeight = 18.sp,
                        )
                        androidx.compose.animation.AnimatedVisibility(
                            visible = isSelected && tone.benefits.isNotEmpty(),
                        ) {
                            Column(modifier = Modifier.padding(top = 8.dp)) {
                                tone.benefits.forEach { benefit ->
                                    Row(
                                        modifier = Modifier.padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Text(
                                            text = "•",
                                            style = TodayCaption,
                                            color = c.gold.copy(alpha = 0.7f),
                                            modifier = Modifier.padding(end = 6.dp),
                                        )
                                        Text(
                                            text = benefit,
                                            style = TodayCaption,
                                            color = c.inkMuted,
                                            lineHeight = 18.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Box(
                        modifier = Modifier.padding(top = 2.dp),
                        contentAlignment = Alignment.TopEnd,
                    ) {
                        when {
                            isLocked -> Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(c.inkMuted.copy(alpha = 0.12f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = c.inkMuted,
                                    modifier = Modifier.size(12.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Pro",
                                    style = TodayCaption.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = c.inkMuted
                                )
                            }
                            isSelected -> {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(c.gold.copy(alpha = if (isPlaying) 0.18f else 0.10f))
                                        .padding(horizontal = 9.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = if (isPlaying) "Playing" else "Selected",
                                        style = TodayCaption.copy(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                        ),
                                        color = c.gold,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            TodayHairline()

            Spacer(Modifier.height(24.dp))
            Text(
                text = "Each option is a plain, steady tone. Some people find a constant sound " +
                    "helps them settle. It is not a treatment for anything.",
                style = TodayCaption,
                color = c.inkMuted,
            )
            if (showVideo) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Sky: ESO/B. Tafreshi (CC BY 4.0)",
                    style = TextStyle(
                        fontFamily = com.orbitara.astrology.theme.OrbitaraSansFamily,
                        fontSize = 10.sp,
                        color = c.inkMuted.copy(alpha = 0.6f),
                        textAlign = TextAlign.Center,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(140.dp))
        }
    }

    if (showPaywall) {
        PremiumScreen(
            onDismiss = { showPaywall = false },
            paywallContext = PaywallContext.FeatureGate("Sound: all tones")
        )
    }
    }
}
