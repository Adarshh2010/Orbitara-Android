package com.orbitara.astrology.ui.void_

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.StarfieldBackground
import com.orbitara.astrology.ui.components.VideoBackground
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.delay
import java.util.Calendar

/**
 * VOID — the full-screen emotional reset experience.
 *
 * ## Architecture
 *
 * Three visual phases, driven by [VoidViewModel.Phase]:
 *
 * 1. **INPUT** — minimal screen, serif question, text field.
 * 2. **IMMERSIVE** — 55-second Canvas animation with phased copy and ambient audio.
 * 3. **COMPLETE** — calm landing with two choices: leave or look closer.
 *
 * The entire screen is a full-screen overlay (no nav bar) that renders on top of
 * everything else, like the Tarot experience.
 *
 * ## Privacy
 *
 * The thought text never leaves this composable's memory. It is not persisted,
 * not logged, not sent to analytics. The only way it leaves is if the user
 * explicitly taps "Save to Journal" or "Look Closer" (which routes to Ask).
 */
@Composable
fun VoidScreen(
    onDismiss: () -> Unit,
    onLookCloser: (String) -> Unit,
    onSaveToJournal: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val vm: VoidViewModel = viewModel()
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()
    val focusManager = LocalFocusManager.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Time of day for atmospheric adaptation
    val currentHour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val isNight = currentHour in 21..23 || currentHour in 0..5

    // Audio manager
    val audioManager = remember { VoidAudioManager(context) }

    // Lifecycle handling — pause/resume audio
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> audioManager.pause()
                Lifecycle.Event.ON_START -> {
                    if (vm.phase == VoidViewModel.Phase.IMMERSIVE && !vm.isAudioMuted) {
                        audioManager.resume()
                    }
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            audioManager.release()
        }
    }

    // React to mute toggle
    LaunchedEffect(vm.isAudioMuted) {
        if (vm.isAudioMuted) audioManager.mute() else audioManager.unmute()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (isNight) Color(0xFF060609) else DeepSpace)
            .systemBarsPadding()
    ) {
        VideoBackground(
            rawResId = CosmicVideo.MOON_VOID,
            modifier = Modifier.fillMaxSize(),
            overlayColor = CosmicVideo.MOON_VOID_SCRIM,
            showVignette = false
        )
        StarfieldBackground(modifier = Modifier.fillMaxSize())
        AnimatedContent(
            targetState = vm.phase,
            transitionSpec = {
                fadeIn(tween(800)) togetherWith fadeOut(tween(600))
            },
            label = "void_phase",
        ) { phase ->
            when (phase) {
                VoidViewModel.Phase.INPUT -> VoidInputPhase(
                    vm = vm,
                    isNight = isNight,
                    onContinue = {
                        focusManager.clearFocus()
                        haptic.play(HapticFeedbackType.Selection)
                        vm.beginExperience()
                        audioManager.start()
                    },
                    onBack = onDismiss,
                )
                VoidViewModel.Phase.IMMERSIVE -> VoidImmersivePhase(
                    vm = vm,
                    isNight = isNight,
                    currentHour = currentHour,
                    onComplete = {
                        haptic.play(HapticFeedbackType.Selection)
                        vm.completeExperience()
                        audioManager.fadeOutAndRelease()
                    },
                    onEarlyExit = {
                        audioManager.fadeOutAndRelease()
                        onDismiss()
                    },
                )
                VoidViewModel.Phase.COMPLETE -> VoidCompletePhase(
                    vm = vm,
                    isNight = isNight,
                    onLeave = {
                        haptic.play(HapticFeedbackType.Selection)
                        onDismiss()
                    },
                    onLookCloser = {
                        haptic.play(HapticFeedbackType.Selection)
                        onLookCloser(vm.thoughtAsAskPrompt())
                    },
                    onSaveToJournal = {
                        haptic.play(HapticFeedbackType.Selection)
                        onSaveToJournal(vm.thoughtText)
                    },
                    onShare = {
                        shareVoidCard(context, currentHour)
                    },
                )
            }
        }

        // Mute toggle — only during immersive phase
        if (vm.phase == VoidViewModel.Phase.IMMERSIVE) {
            IconButton(
                onClick = {
                    haptic.play(HapticFeedbackType.Light)
                    vm.toggleMute()
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 16.dp, end = 8.dp)
                    .alpha(0.5f),
            ) {
                Icon(
                    imageVector = if (vm.isAudioMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = if (vm.isAudioMuted) "Unmute" else "Mute",
                    tint = LabelTertiary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════
//  Phase 1: INPUT
// ═══════════════════════════════════════════════════════════

@Composable
private fun VoidInputPhase(
    vm: VoidViewModel,
    isNight: Boolean,
    onContinue: () -> Unit,
    onBack: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val haptic = rememberHapticFeedback()

    LaunchedEffect(Unit) {
        delay(400)
        focusRequester.requestFocus()
    }

    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, tween(1000, easing = EaseOutCubic))
    }

    val infiniteTransition = rememberInfiniteTransition(label = "input_orb_breath")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "input_pulse"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp)
            .alpha(entrance.value),
        contentAlignment = Alignment.Center
    ) {
        // Subtle top back button
        IconButton(
            onClick = {
                haptic.play(HapticFeedbackType.Light)
                onBack()
            },
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = 8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Exit Orba",
                tint = LabelTertiary.copy(alpha = 0.6f),
                modifier = Modifier.size(24.dp)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "ORBA",
                style = OrbitaraEyebrow.copy(
                    color = AccentGold.copy(alpha = 0.85f),
                ),
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = VoidCopy.INPUT_QUESTION,
                style = MaterialTheme.typography.serifDisplayMedium.copy(
                    color = if (isNight) Color(0xFFFDE68A) else AccentIvory,
                    textAlign = TextAlign.Center,
                ),
            )

            Spacer(modifier = Modifier.height(36.dp))

            // Central Glowing Orb input container
            Box(
                modifier = Modifier
                    .size(220.dp)
                    .scale(pulseScale),
                contentAlignment = Alignment.Center
            ) {
                // Background radial glow
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val outerGlow = size.width / 2f
                    val innerGlow = size.width * 0.35f

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                if (isNight) Color(0x35F59E0B) else Color(0x286366F1),
                                Color.Transparent
                            ),
                            center = Offset(cx, cy),
                            radius = outerGlow
                        ),
                        radius = outerGlow,
                        center = Offset(cx, cy)
                    )

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                if (isNight) Color(0x40FDE68A) else Color(0x35E0E7FF),
                                Color.Transparent
                            ),
                            center = Offset(cx, cy),
                            radius = innerGlow
                        ),
                        radius = innerGlow,
                        center = Offset(cx, cy)
                    )
                }

                BasicTextField(
                    value = vm.thoughtText,
                    onValueChange = { if (it.length <= 400) vm.thoughtText = it },
                    textStyle = TextStyle(
                        fontFamily = OrbitaraSerifFamily,
                        fontSize = 17.sp,
                        color = LabelPrimary,
                        lineHeight = 25.sp,
                        textAlign = TextAlign.Center,
                    ),
                    cursorBrush = SolidColor(AccentIvory.copy(alpha = 0.8f)),
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .focusRequester(focusRequester),
                    decorationBox = { innerTextField ->
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (vm.thoughtText.isEmpty()) {
                                Text(
                                    text = VoidCopy.INPUT_PLACEHOLDER,
                                    style = TextStyle(
                                        fontFamily = OrbitaraSansFamily,
                                        fontSize = 14.sp,
                                        color = LabelTertiary.copy(alpha = 0.6f),
                                        textAlign = TextAlign.Center,
                                        lineHeight = 20.sp,
                                    ),
                                )
                            }
                            innerTextField()
                        }
                    },
                )
            }

            Spacer(modifier = Modifier.height(36.dp))

            // Action button
            AnimatedVisibility(
                visible = vm.thoughtText.isNotBlank(),
                enter = fadeIn(tween(400)) + scaleIn(tween(400), initialScale = 0.9f),
                exit = fadeOut(tween(200)),
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(AccentGold.copy(alpha = 0.25f), AccentBlue.copy(alpha = 0.25f))
                            )
                        )
                        .border(
                            1.dp,
                            Brush.horizontalGradient(
                                listOf(AccentGold.copy(alpha = 0.6f), AccentBlue.copy(alpha = 0.6f))
                            ),
                            RoundedCornerShape(24.dp)
                        )
                        .pressable(onClick = onContinue)
                        .padding(horizontal = 32.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = VoidCopy.INPUT_CONTINUE,
                        style = TextStyle(
                            fontFamily = OrbitaraSansFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AccentIvory,
                            letterSpacing = 2.sp,
                        ),
                    )
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════
//  Phase 2: IMMERSIVE (the 55-second experience)
// ═══════════════════════════════════════════════════════════

@Composable
private fun VoidImmersivePhase(
    vm: VoidViewModel,
    isNight: Boolean,
    currentHour: Int,
    onComplete: () -> Unit,
    onEarlyExit: () -> Unit,
) {
    // The single timeline: 0 → 1 over 55 seconds
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = 55_000,
                easing = LinearEasing,
            ),
        )
        // Experience complete
        onComplete()
    }

    // Update VM progress for external consumers
    LaunchedEffect(progress.value) {
        vm.progress = progress.value
    }

    // Determine which copy phase we're in
    val copyPhase = when {
        progress.value < 0.05f -> CopyPhase.ARRIVAL
        progress.value < 0.25f -> CopyPhase.BEGINNING
        progress.value < 0.55f -> CopyPhase.MIDDLE
        progress.value < 0.82f -> CopyPhase.RELEASE
        else -> CopyPhase.ENDING
    }

    // Track displayed message with stable indices
    var displayedMessage by remember { mutableStateOf("") }
    var lastPhase by remember { mutableStateOf<CopyPhase?>(null) }
    var phaseCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(copyPhase) {
        if (copyPhase != lastPhase) {
            lastPhase = copyPhase
            val pool = when (copyPhase) {
                CopyPhase.ARRIVAL -> VoidCopy.ARRIVAL
                CopyPhase.BEGINNING -> VoidCopy.BEGINNING
                CopyPhase.MIDDLE -> VoidCopy.MIDDLE
                CopyPhase.RELEASE -> VoidCopy.RELEASE
                CopyPhase.ENDING -> VoidCopy.ENDING
            }
            displayedMessage = VoidCopy.pick(pool, vm.sessionSeed + phaseCount)
            phaseCount++
        }
    }

    // Message fade animation
    val messageAlpha by animateFloatAsState(
        targetValue = if (displayedMessage.isNotEmpty()) 1f else 0f,
        animationSpec = tween(1200),
        label = "msg_alpha",
    )

    Box(modifier = Modifier.fillMaxSize()) {
        // The Canvas experience
        VoidExperience(
            thoughtText = vm.thoughtText,
            progress = progress.value,
            isNight = isNight,
            modifier = Modifier.fillMaxSize(),
        )

        // Phased copy — positioned in the lower third
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 120.dp, start = 40.dp, end = 40.dp),
        ) {
            Text(
                text = displayedMessage,
                style = TextStyle(
                    fontFamily = OrbitaraSerifFamily,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Normal,
                    color = (if (isNight) Color(0xFFD0C4B4) else LabelSecondary)
                        .copy(alpha = messageAlpha * 0.8f),
                    lineHeight = 26.sp,
                    textAlign = TextAlign.Center,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Subtle back arrow — top left, very dim, no dialog
        Text(
            text = "×",
            style = TextStyle(
                fontSize = 24.sp,
                color = LabelTertiary.copy(alpha = 0.3f),
            ),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 16.dp, top = 16.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onEarlyExit,
                )
                .padding(8.dp),
        )
    }
}

private enum class CopyPhase { ARRIVAL, BEGINNING, MIDDLE, RELEASE, ENDING }

// ═══════════════════════════════════════════════════════════
//  Phase 3: COMPLETE
// ═══════════════════════════════════════════════════════════

@Composable
private fun VoidCompletePhase(
    vm: VoidViewModel,
    isNight: Boolean,
    onLeave: () -> Unit,
    onLookCloser: () -> Unit,
    onSaveToJournal: () -> Unit,
    onShare: () -> Unit,
) {
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, tween(1200, easing = EaseOutCubic))
    }

    // Whether the user tapped "Look Closer" to reveal astrology prompt
    var showAstrologyPrompt by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 36.dp)
            .alpha(entrance.value),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (!showAstrologyPrompt) {
            // Main completion message
            Text(
                text = VoidCopy.COMPLETE_HEADLINE,
                style = TextStyle(
                    fontFamily = OrbitaraSerifFamily,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Normal,
                    color = if (isNight) Color(0xFFFDE68A) else AccentIvory,
                    lineHeight = 36.sp,
                    textAlign = TextAlign.Center,
                ),
            )

            Spacer(modifier = Modifier.height(48.dp))

            // "Leave it here" — primary action pill
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(AccentGold.copy(alpha = 0.22f), AccentBlue.copy(alpha = 0.22f))
                        )
                    )
                    .border(
                        1.dp,
                        Brush.horizontalGradient(
                            listOf(AccentGold.copy(alpha = 0.5f), AccentBlue.copy(alpha = 0.5f))
                        ),
                        RoundedCornerShape(24.dp)
                    )
                    .pressable(onClick = onLeave)
                    .padding(horizontal = 36.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = VoidCopy.LEAVE_IT,
                    style = TextStyle(
                        fontFamily = OrbitaraSansFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AccentIvory,
                        letterSpacing = 1.5.sp,
                    ),
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // "Look closer" — secondary action
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .border(0.5.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(24.dp))
                    .pressable(onClick = { showAstrologyPrompt = true })
                    .padding(horizontal = 28.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = VoidCopy.LOOK_CLOSER,
                    style = TextStyle(
                        fontFamily = OrbitaraSansFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = LabelSecondary,
                        letterSpacing = 1.sp,
                    ),
                )
            }

            Spacer(modifier = Modifier.height(36.dp))

            // Tertiary actions — save to journal, share
            Row(
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.alpha(0.6f),
            ) {
                Text(
                    text = "Save to Journal",
                    style = TextStyle(
                        fontFamily = OrbitaraSansFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = LabelSecondary,
                    ),
                    modifier = Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onSaveToJournal,
                        )
                        .padding(8.dp),
                )

                Text(
                    text = "Share Reflection",
                    style = TextStyle(
                        fontFamily = OrbitaraSansFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = LabelSecondary,
                    ),
                    modifier = Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onShare,
                        )
                        .padding(8.dp),
                )
            }
        } else {
            // Astrology prompt
            Text(
                text = VoidCopy.LOOK_CLOSER_PROMPT,
                style = TextStyle(
                    fontFamily = OrbitaraSerifFamily,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Normal,
                    color = if (isNight) Color(0xFFFDE68A) else AccentIvory,
                    lineHeight = 34.sp,
                    textAlign = TextAlign.Center,
                ),
            )

            Spacer(modifier = Modifier.height(44.dp))

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(AccentGold.copy(alpha = 0.25f), AccentBlue.copy(alpha = 0.25f))
                        )
                    )
                    .border(
                        1.dp,
                        Brush.horizontalGradient(
                            listOf(AccentGold.copy(alpha = 0.6f), AccentBlue.copy(alpha = 0.6f))
                        ),
                        RoundedCornerShape(24.dp)
                    )
                    .pressable(onClick = onLookCloser)
                    .padding(horizontal = 32.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = VoidCopy.ASK_YOUR_SKY,
                    style = TextStyle(
                        fontFamily = OrbitaraSansFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AccentIvory,
                        letterSpacing = 1.5.sp,
                    ),
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Not now",
                style = TextStyle(
                    fontFamily = OrbitaraSansFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Normal,
                    color = LabelSecondary.copy(alpha = 0.6f),
                ),
                modifier = Modifier
                    .pressable(onClick = onLeave)
                    .padding(horizontal = 24.dp, vertical = 10.dp),
            )
        }
    }
}

// ═══════════════════════════════════════════════════════════
//  Share (anonymous)
// ═══════════════════════════════════════════════════════════

private fun shareVoidCard(context: Context, hour: Int) {
    val shareText = VoidCopy.shareMessage(hour) + "\n\nOrbitara"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    context.startActivity(Intent.createChooser(intent, null))
}
