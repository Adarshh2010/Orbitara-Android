package com.orbitara.astrology.ui.void_

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.StarfieldBackground
import com.orbitara.astrology.ui.components.VideoBackground
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPolicy
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.delay

// ═══════════════════════════════════════════════════════════
//  Pixelthoughts-Inspired Design Palette
// ═══════════════════════════════════════════════════════════

/** The iconic dark navy sky — radial gradient from bottom */
private val SkyDark = Color(0xFF090A0F)
private val SkyMid = Color(0xFF1B2735)

/** Star body colour — light grey/white */
private val StarBody = Color(0xFFDDDDDD)
private val StarBodyLight = Color(0xFFCCCCCC)

/** The tomato/orange glow around the star */
private val StarGlowOuter = Color(0xFFFF6347) // tomato
private val StarGlowInner = Color(0xFFFFA500) // orange

/** Copper/brown button — #A7582C */
private val CopperButton = Color(0xFFA7582C)
private val CopperButtonHover = Color(0xFF8C4822)

/** Message text white */
private val MessageWhite = Color(0xFFFFFFFF)

/** Muted text */
private val MutedText = Color(0xFFCECECF)

/**
 * ORBA — the full-screen emotional reset experience,
 * inspired by the visual language of Pixel Thoughts.
 *
 * ## Architecture
 *
 * Three visual phases, driven by [VoidViewModel.Phase]:
 *
 * 1. **INPUT** — dark sky, glowing star, white text input at bottom, copper DONE button.
 * 2. **IMMERSIVE** — 60-second star-shrink animation with phased messages.
 * 3. **COMPLETE** — calm landing with choices.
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
    BackHandler(onBack = onDismiss)

    val vm: VoidViewModel = viewModel()
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()
    val focusManager = LocalFocusManager.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Audio manager — wrapped in try/catch for devices that throw on MediaPlayer state issues
    val audioManager = remember { VoidAudioManager(context) }
    val view = androidx.compose.ui.platform.LocalView.current

    // Auto-reset when screen is dismissed or navigated away + isolate Orba audio
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        try {
            com.orbitara.astrology.ui.components.CelestialAudioOracle.stop()
            com.orbitara.astrology.utils.AmbientAudioEngine.isSuppressed = true
            com.orbitara.astrology.utils.AmbientAudioEngine.pauseImmediately()
        } catch (_: Exception) {}
        try {
            if (!vm.isAudioMuted) {
                audioManager.start()
            }
        } catch (_: Exception) {}
        onDispose {
            vm.reset()
            try { audioManager.release() } catch (_: Exception) {}
            try {
                com.orbitara.astrology.utils.AmbientAudioEngine.pauseImmediately()
            } catch (_: Exception) {}
            view.keepScreenOn = false
        }
    }

    // Lifecycle handling — pause/resume audio
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    try { audioManager.pause() } catch (_: Exception) {}
                }
                Lifecycle.Event.ON_START -> {
                    try {
                        com.orbitara.astrology.utils.AmbientAudioEngine.isSuppressed = true
                        com.orbitara.astrology.utils.AmbientAudioEngine.pauseImmediately()
                    } catch (_: Exception) {}
                    try {
                        if (!vm.isAudioMuted) {
                            audioManager.resume()
                        }
                    } catch (_: Exception) {}
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // React to mute toggle
    LaunchedEffect(vm.isAudioMuted) {
        try {
            if (vm.isAudioMuted) audioManager.mute() else audioManager.unmute()
        } catch (_: Exception) {}
    }

    val motionPolicy = LocalMotionPolicy.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                // Pixelthoughts background: radial gradient ellipse at bottom
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(SkyMid, SkyDark),
                        center = Offset(size.width / 2f, size.height),
                        radius = size.height * 1.2f,
                    )
                )
            }
            .systemBarsPadding()
    ) {
        if (motionPolicy.allowVideoBackground) {
            VideoBackground(
                rawResId = CosmicVideo.MOON_VOID,
                modifier = Modifier.fillMaxSize(),
                overlayColor = CosmicVideo.MOON_VOID_SCRIM
            )
        } else {
            StarfieldBackground(modifier = Modifier.fillMaxSize())
        }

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
                    onContinue = {
                        focusManager.clearFocus()
                        haptic.play(HapticFeedbackType.Selection)
                        vm.beginExperience()
                        try { audioManager.start() } catch (_: Exception) {}
                    },
                    onBack = {
                        vm.reset()
                        onDismiss()
                    },
                )
                VoidViewModel.Phase.IMMERSIVE -> VoidImmersivePhase(
                    vm = vm,
                    onComplete = {
                        haptic.play(HapticFeedbackType.Selection)
                        vm.completeExperience()
                        try { audioManager.fadeOutAndRelease() } catch (_: Exception) {}
                    },
                    onEarlyExit = {
                        try { audioManager.fadeOutAndRelease() } catch (_: Exception) {}
                        vm.reset()
                        onDismiss()
                    },
                )
                VoidViewModel.Phase.COMPLETE -> VoidCompletePhase(
                    vm = vm,
                    onLeave = {
                        haptic.play(HapticFeedbackType.Selection)
                        vm.reset()
                        onDismiss()
                    },
                    onLookCloser = {
                        haptic.play(HapticFeedbackType.Selection)
                        val prompt = vm.thoughtAsAskPrompt()
                        vm.reset()
                        onLookCloser(prompt)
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
//  Phase 1: INPUT — Pixelthoughts-style layout
//  Title at top, glowing star in center, input + DONE at bottom
// ═══════════════════════════════════════════════════════════

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VoidInputPhase(
    vm: VoidViewModel,
    onContinue: () -> Unit,
    onBack: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val haptic = rememberHapticFeedback()

    LaunchedEffect(Unit) {
        delay(500)
        focusRequester.requestFocus()
    }

    // Entrance fade
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, tween(1200, easing = EaseOutCubic))
    }

    // Star opacity fade in
    val starAlpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(400)
        starAlpha.animateTo(1f, tween(1500, easing = EaseOutCubic))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = entrance.value }
    ) {
        // Subtle top-left close button
        IconButton(
            onClick = {
                haptic.play(HapticFeedbackType.Light)
                onBack()
            },
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = 8.dp, start = 4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Exit Orba",
                tint = LabelTertiary.copy(alpha = 0.5f),
                modifier = Modifier.size(22.dp)
            )
        }

        val isKeyboardOpen = WindowInsets.isImeVisible
        val starScale by animateFloatAsState(
            targetValue = if (isKeyboardOpen) 0.65f else 1f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 400f),
            label = "star_scale_kb"
        )
        val starOffsetY by animateDpAsState(
            targetValue = if (isKeyboardOpen) (-60).dp else (-20).dp,
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 400f),
            label = "star_offset_kb"
        )

        // ── Title text & Motive Subheading (top area) ──
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(top = if (isKeyboardOpen) 36.dp else 64.dp, start = 24.dp, end = 24.dp),
        ) {
            Text(
                text = VoidCopy.INPUT_QUESTION,
                style = TextStyle(
                    fontFamily = OrbitaraSerifFamily,
                    fontSize = if (isKeyboardOpen) 22.sp else 28.sp,
                    fontWeight = FontWeight.Normal,
                    color = MutedText.copy(alpha = 0.90f),
                    lineHeight = if (isKeyboardOpen) 28.sp else 36.sp,
                    textAlign = TextAlign.Center,
                ),
            )
            Spacer(modifier = Modifier.height(if (isKeyboardOpen) 4.dp else 8.dp))
            Text(
                text = VoidCopy.INPUT_SUBTITLE,
                style = TextStyle(
                    fontFamily = OrbitaraSansFamily,
                    fontSize = if (isKeyboardOpen) 12.sp else 14.sp,
                    fontWeight = FontWeight.Normal,
                    color = StardustGold.copy(alpha = 0.90f),
                    letterSpacing = 0.2.sp,
                    textAlign = TextAlign.Center,
                ),
            )
        }

        // ── Glowing Star (center) ──
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer {
                    translationY = starOffsetY.toPx()
                    scaleX = starScale
                    scaleY = starScale
                    alpha = starAlpha.value
                },
            contentAlignment = Alignment.Center
        ) {
            PixelThoughtsStar(
                size = 220f,
                hasText = vm.thoughtText.isNotBlank(),
            )
        }

        // ── Bottom input area (positioned above keyboard) ──
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(bottom = if (isKeyboardOpen) 8.dp else 24.dp),
        ) {
            // White rounded input field
            BasicTextField(
                value = vm.thoughtText,
                onValueChange = { if (it.length <= 400) vm.thoughtText = it },
                textStyle = TextStyle(
                    fontFamily = OrbitaraSansFamily,
                    fontSize = 16.sp,
                    color = Color.Black,
                    textAlign = TextAlign.Start,
                ),
                cursorBrush = SolidColor(Color.Black.copy(alpha = 0.6f)),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = { if (vm.thoughtText.isNotBlank()) onContinue() }
                ),
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .focusRequester(focusRequester),
                decorationBox = { innerTextField ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(15.dp))
                            .background(Color.White)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        if (vm.thoughtText.isEmpty()) {
                            Text(
                                text = VoidCopy.INPUT_PLACEHOLDER,
                                style = TextStyle(
                                    fontFamily = OrbitaraSansFamily,
                                    fontSize = 16.sp,
                                    color = Color.Black.copy(alpha = 0.4f),
                                ),
                            )
                        }
                        innerTextField()
                    }
                },
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Copper DONE button
            AnimatedVisibility(
                visible = vm.thoughtText.isNotBlank(),
                enter = fadeIn(tween(300)) + scaleIn(tween(300), initialScale = 0.9f),
                exit = fadeOut(tween(200)),
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(15.dp))
                        .background(CopperButton)
                        .border(1.dp, CopperButton, RoundedCornerShape(15.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onContinue,
                        )
                        .padding(horizontal = 40.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = VoidCopy.INPUT_CONTINUE,
                        style = TextStyle(
                            fontFamily = OrbitaraSansFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Normal,
                            color = Color.White,
                            letterSpacing = 2.sp,
                        ),
                    )
                }
            }

            if (!isKeyboardOpen) {
                Spacer(modifier = Modifier.height(16.dp))

                // Attribution — "Inspired by pixelthoughts.co"
                Text(
                    text = "Inspired by pixelthoughts.co",
                    style = TextStyle(
                        fontFamily = OrbitaraSansFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Normal,
                        fontStyle = FontStyle.Italic,
                        color = Color.White.copy(alpha = 0.35f),
                        textAlign = TextAlign.Center,
                    ),
                )
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════
//  Glowing Star Composable
//  Draws the iconic Pixelthoughts-style glowing celestial orb
// ═══════════════════════════════════════════════════════════

@Composable
private fun PixelThoughtsStar(
    size: Float,
    hasText: Boolean,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current

    // Gentle breathing animation
    val infiniteTransition = rememberInfiniteTransition(label = "star_breath")
    val breathScale by infiniteTransition.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "star_breath_scale"
    )

    // Glow pulse
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.6f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "star_glow_alpha"
    )

    // Star becomes visible (with glow) when text is entered
    val starGlowAnimated by animateFloatAsState(
        targetValue = if (hasText) 1f else 0f,
        animationSpec = tween(800, easing = EaseOutCubic),
        label = "star_glow_visible"
    )

    Canvas(
        modifier = modifier
            .size((size * 1.8f).dp)
            .graphicsLayer {
                scaleX = breathScale
                scaleY = breathScale
            }
    ) {
        val canvasSize = this.size
        val cx = canvasSize.width / 2f
        val cy = canvasSize.height / 2f
        val starRadius = (size / 2f) * density.density

        // Outer tomato glow (50px spread equivalent)
        val outerGlowRadius = starRadius * 1.65f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    StarGlowOuter.copy(alpha = 0.45f * glowAlpha * starGlowAnimated),
                    StarGlowOuter.copy(alpha = 0.15f * glowAlpha * starGlowAnimated),
                    Color.Transparent,
                ),
                center = Offset(cx, cy),
                radius = outerGlowRadius,
            ),
            radius = outerGlowRadius,
            center = Offset(cx, cy),
        )

        // Inner orange glow (30px spread equivalent)
        val innerGlowRadius = starRadius * 1.35f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    StarGlowInner.copy(alpha = 0.5f * glowAlpha * starGlowAnimated),
                    StarGlowInner.copy(alpha = 0.2f * glowAlpha * starGlowAnimated),
                    Color.Transparent,
                ),
                center = Offset(cx, cy),
                radius = innerGlowRadius,
            ),
            radius = innerGlowRadius,
            center = Offset(cx, cy),
        )

        // Core star body — multi-stop radial to simulate the CSS inset shadows
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFEEEEEE), // bright center
                    StarBody,          // mid tone
                    StarBodyLight,     // edge
                ),
                center = Offset(cx - starRadius * 0.15f, cy - starRadius * 0.1f),
                radius = starRadius,
            ),
            radius = starRadius,
            center = Offset(cx, cy),
        )

        // Subtle inner shadow overlay for depth
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.Transparent,
                    Color(0x15000000),
                ),
                center = Offset(cx + starRadius * 0.2f, cy + starRadius * 0.2f),
                radius = starRadius * 0.9f,
            ),
            radius = starRadius,
            center = Offset(cx, cy),
        )
    }
}

// ═══════════════════════════════════════════════════════════
//  Phase 2: IMMERSIVE (the 60-second star-shrink experience)
// ═══════════════════════════════════════════════════════════

@Composable
private fun VoidImmersivePhase(
    vm: VoidViewModel,
    onComplete: () -> Unit,
    onEarlyExit: () -> Unit,
) {
    // The single timeline: 0 → 1 over 60 seconds
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = 60_000,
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

    val currentMessage = remember(progress.value) {
        VoidCopy.messageForProgress(progress.value)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // The Canvas experience — moving stars & star shrink & dissolution
        VoidExperience(
            thoughtText = vm.thoughtText,
            progress = progress.value,
            isNight = true,
            modifier = Modifier.fillMaxSize(),
        )

        // Phased message copy — centered on screen, above the star
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = 150.dp)
                .padding(horizontal = 32.dp),
        ) {
            AnimatedContent(
                targetState = currentMessage,
                transitionSpec = {
                    fadeIn(tween(900)) togetherWith fadeOut(tween(600))
                },
                label = "void_message_anim"
            ) { msg ->
                Text(
                    text = msg,
                    style = TextStyle(
                        fontFamily = OrbitaraSerifFamily,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Normal,
                        color = Color.White.copy(alpha = 0.9f),
                        lineHeight = 34.sp,
                        textAlign = TextAlign.Center,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // Subtle close × — top left, very dim
        Text(
            text = "×",
            style = TextStyle(
                fontSize = 24.sp,
                color = LabelTertiary.copy(alpha = 0.35f),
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

// ═══════════════════════════════════════════════════════════
//  Phase 3: COMPLETE
// ═══════════════════════════════════════════════════════════

@Composable
private fun VoidCompletePhase(
    vm: VoidViewModel,
    onLeave: () -> Unit,
    onLookCloser: () -> Unit,
) {
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, tween(1200, easing = EaseOutCubic))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp)
            .graphicsLayer { alpha = entrance.value },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Main completion headline
        Text(
            text = VoidCopy.COMPLETE_HEADLINE,
            style = TextStyle(
                fontFamily = OrbitaraSerifFamily,
                fontSize = 28.sp,
                fontWeight = FontWeight.Normal,
                color = AccentIvory,
                lineHeight = 38.sp,
                textAlign = TextAlign.Center,
            ),
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = VoidCopy.COMPLETE_SUBTITLE,
            style = TextStyle(
                fontFamily = OrbitaraSansFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.Normal,
                color = LabelSecondary,
                textAlign = TextAlign.Center,
            ),
        )

        Spacer(modifier = Modifier.height(48.dp))

        // Option 1: "I'm feeling relaxed" — copper button (Pixelthoughts style)
        Box(
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .clip(RoundedCornerShape(16.dp))
                .background(CopperButton)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onLeave,
                )
                .padding(horizontal = 24.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = VoidCopy.FEELING_RELAXED,
                style = TextStyle(
                    fontFamily = OrbitaraSansFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    letterSpacing = 1.5.sp,
                ),
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Option 2: "Ask Orbitara about this" — luminous glass button
        Box(
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.dp, AccentGold.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onLookCloser,
                )
                .padding(horizontal = 24.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = VoidCopy.ASK_ORBITARA,
                style = TextStyle(
                    fontFamily = OrbitaraSansFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = AccentGold,
                    letterSpacing = 1.2.sp,
                ),
            )
        }

        Spacer(modifier = Modifier.height(36.dp))

        // Attribution
        Text(
            text = "Inspired by pixelthoughts.co",
            style = TextStyle(
                fontFamily = OrbitaraSansFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Normal,
                fontStyle = FontStyle.Italic,
                color = Color.White.copy(alpha = 0.3f),
                textAlign = TextAlign.Center,
            ),
        )
    }
}
