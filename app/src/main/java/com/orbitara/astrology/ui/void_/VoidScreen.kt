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
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.home.today.TodaySecondaryPill
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.delay
import com.orbitara.astrology.ui.components.OrbitaraIcons

/**
 * Orba: a full-screen, 60-second reset.
 *
 * Three phases, driven by [VoidViewModel.Phase]:
 *
 * 1. **INPUT**: the user writes one thought; a plain disc waits in the middle.
 * 2. **IMMERSIVE**: for 60 seconds the disc shrinks and fades while short breathing lines change.
 * 3. **COMPLETE**: a calm landing with one primary action.
 *
 * Colours come from the theme, so it reads on the warm light canvas and the near-black dark one.
 *
 * ## Privacy
 *
 * The thought text never leaves this composable's memory. It is not persisted,
 * not logged, not sent to analytics. The only way it leaves is if the user
 * explicitly taps "Talk it through" (which routes to Ask).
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
    val firstName = remember {
        runCatching { com.orbitara.astrology.data.UserManager.loadProfile(context)?.name }.getOrNull()
            ?.trim()?.substringBefore(' ')?.takeIf { it.isNotBlank() }
    }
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

    // Orba is always dark: a meditative reset needs the contrast of a night sky.
    val palette = CelestialObsidianPalette
    val motion = LocalMotionPreferences.current
    val showVideo = !motion.reduceMotion

    ForceDarkTheme {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(palette.canvas)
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
                plate = com.orbitara.astrology.ui.components.sky.rememberSkyPlate("void"),
                placement = SkyPlacement.Low,
                intensity = 0.45f,
                dark = true,
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
            ) {
                AnimatedContent(
                    targetState = vm.phase,
                    transitionSpec = {
                        fadeIn(tween(motion.duration(800))) togetherWith fadeOut(tween(motion.duration(600)))
                    },
                    label = "void_phase",
                ) { phase ->
                    when (phase) {
                        VoidViewModel.Phase.INPUT -> VoidInputPhase(
                            vm = vm,
                            firstName = firstName,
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
                            .alpha(0.7f),
                    ) {
                        Icon(
                            imageVector = if (vm.isAudioMuted) OrbitaraIcons.VolumeOff else OrbitaraIcons.Volume,
                            contentDescription = if (vm.isAudioMuted) "Unmute" else "Mute",
                            tint = palette.textMuted,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            if (showVideo) {
                Text(
                    text = "Sky: ESO/B. Tafreshi (CC BY 4.0)",
                    style = TextStyle(
                        fontFamily = OrbitaraSansFamily,
                        fontSize = 10.sp,
                        color = palette.textMuted.copy(alpha = 0.5f),
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 6.dp),
                )
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════
//  Phase 1: INPUT
//  Title at top, a quiet disc in the centre, input and Begin at the bottom
// ═══════════════════════════════════════════════════════════

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VoidInputPhase(
    vm: VoidViewModel,
    firstName: String?,
    onContinue: () -> Unit,
    onBack: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val haptic = rememberHapticFeedback()
    val palette = OrbitaraTheme.colors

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
                imageVector = OrbitaraIcons.Close,
                contentDescription = "Close Orba",
                tint = palette.textMuted,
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

        // ── Title and subtitle (top area) ──
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(top = if (isKeyboardOpen) 36.dp else 64.dp, start = 28.dp, end = 28.dp),
        ) {
            Text(
                text = VoidCopy.INPUT_QUESTION,
                style = TextStyle(
                    fontFamily = OrbitaraSerifFamily,
                    fontSize = if (isKeyboardOpen) 24.sp else 32.sp,
                    fontWeight = FontWeight.Normal,
                    color = palette.textPrimary,
                    lineHeight = if (isKeyboardOpen) 30.sp else 38.sp,
                    textAlign = TextAlign.Center,
                ),
            )
            if (!isKeyboardOpen) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = VoidCopy.INPUT_SUBTITLE,
                    style = TextStyle(
                        fontFamily = OrbitaraSansFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Normal,
                        color = palette.textSecondary,
                        lineHeight = 22.sp,
                        textAlign = TextAlign.Center,
                    ),
                )
            }
        }

        // ── The disc (centre) ──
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
            OrbaDisc(
                size = 200f,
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
            BasicTextField(
                value = vm.thoughtText,
                onValueChange = { if (it.length <= 400) vm.thoughtText = it },
                textStyle = TextStyle(
                    fontFamily = OrbitaraSansFamily,
                    fontSize = 16.sp,
                    color = palette.textPrimary,
                    textAlign = TextAlign.Start,
                ),
                cursorBrush = SolidColor(palette.accentGold),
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
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.card)
                            .border(0.8.dp, palette.separator, RoundedCornerShape(14.dp))
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        if (vm.thoughtText.isEmpty()) {
                            Text(
                                text = VoidCopy.inputPlaceholder(firstName),
                                style = TextStyle(
                                    fontFamily = OrbitaraSansFamily,
                                    fontSize = 16.sp,
                                    color = palette.textMuted,
                                ),
                            )
                        }
                        innerTextField()
                    }
                },
            )

            Spacer(modifier = Modifier.height(16.dp))

            // The one primary action. Shown once there is something to set down.
            AnimatedVisibility(
                visible = vm.thoughtText.isNotBlank(),
                enter = fadeIn(tween(300)),
                exit = fadeOut(tween(200)),
            ) {
                TodayPrimaryPill(
                    text = VoidCopy.INPUT_CONTINUE,
                    onClick = onContinue,
                    modifier = Modifier.widthIn(min = 160.dp),
                )
            }

            if (!isKeyboardOpen) {
                Spacer(modifier = Modifier.height(16.dp))

                // Credit for the idea this exercise is based on.
                Text(
                    text = "Inspired by pixelthoughts.co",
                    style = TextStyle(
                        fontFamily = OrbitaraSansFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Normal,
                        fontStyle = FontStyle.Italic,
                        color = palette.textMuted,
                        textAlign = TextAlign.Center,
                    ),
                )
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════
//  The disc shown while the user writes: the same plain disc the
//  60-second exercise uses, so nothing jumps when it begins.
// ═══════════════════════════════════════════════════════════

@Composable
private fun OrbaDisc(
    size: Float,
    hasText: Boolean,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val palette = OrbitaraTheme.colors
    val motion = LocalMotionPreferences.current

    // One slow breath, held still when motion is reduced.
    val breathScale: Float = if (motion.allowAmbientMotion) {
        val transition = rememberInfiniteTransition(label = "orba_disc_breath")
        val value by transition.animateFloat(
            initialValue = 0.985f,
            targetValue = 1.015f,
            animationSpec = infiniteRepeatable(
                animation = tween(5000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "orba_disc_breath_scale"
        )
        value
    } else {
        1f
    }

    // The ring firms up once the user has written something.
    val ringStrength by animateFloatAsState(
        targetValue = if (hasText) 1f else 0.45f,
        animationSpec = tween(motion.duration(800), easing = EaseOutCubic),
        label = "orba_disc_ring"
    )

    val discFill = if (palette.isDark) palette.cardElevated else palette.card
    val ring = palette.accentGold

    Canvas(
        modifier = modifier
            .size((size * 1.4f).dp)
            .graphicsLayer {
                scaleX = breathScale
                scaleY = breathScale
            }
    ) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val radius = (size / 2f) * density.density
        val center = Offset(cx, cy)

        drawCircle(color = discFill, radius = radius, center = center)
        drawCircle(
            color = ring.copy(alpha = 0.6f * ringStrength),
            radius = radius,
            center = center,
            style = Stroke(width = 1f * density.density),
        )
        drawCircle(
            color = ring.copy(alpha = 0.18f * ringStrength),
            radius = radius * 1.35f,
            center = center,
            style = Stroke(width = 0.8f * density.density),
        )
    }
}

// ═══════════════════════════════════════════════════════════
//  Phase 2: IMMERSIVE (the 60-second exercise)
// ═══════════════════════════════════════════════════════════

@Composable
private fun VoidImmersivePhase(
    vm: VoidViewModel,
    onComplete: () -> Unit,
    onEarlyExit: () -> Unit,
) {
    val palette = OrbitaraTheme.colors
    val motion = LocalMotionPreferences.current

    // The single timeline: 0 to 1 over 60 seconds.
    //
    // Driven by the frame clock rather than a tween: a tween is scaled by the system's
    // animator duration setting, so with animations turned off it would finish instantly and
    // skip the whole minute. Frame deltas are capped so a pause (app in background, where no
    // frames arrive) holds the timer instead of jumping ahead.
    var progress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var last = withFrameMillis { it }
        var elapsed = 0L
        while (elapsed < 60_000L) {
            val now = withFrameMillis { it }
            elapsed += (now - last).coerceIn(0L, 100L)
            last = now
            progress = (elapsed / 60_000f).coerceAtMost(1f)
            vm.progress = progress
        }
        onComplete()
    }

    val currentMessage = VoidCopy.messageForProgress(progress)

    Box(modifier = Modifier.fillMaxSize()) {
        VoidExperience(
            thoughtText = vm.thoughtText,
            progress = progress,
            isNight = palette.isDark,
            modifier = Modifier.fillMaxSize(),
        )

        // Breathing lines, below the disc.
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = 150.dp)
                .padding(horizontal = 32.dp),
        ) {
            AnimatedContent(
                targetState = currentMessage,
                transitionSpec = {
                    fadeIn(tween(motion.duration(900))) togetherWith fadeOut(tween(motion.duration(600)))
                },
                label = "void_message_anim"
            ) { msg ->
                Text(
                    text = msg,
                    style = TextStyle(
                        fontFamily = OrbitaraSerifFamily,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Normal,
                        color = palette.textPrimary,
                        lineHeight = 34.sp,
                        textAlign = TextAlign.Center,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        IconButton(
            onClick = onEarlyExit,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = 8.dp, start = 4.dp),
        ) {
            Icon(
                imageVector = OrbitaraIcons.Close,
                contentDescription = "End early",
                tint = palette.textMuted,
                modifier = Modifier.size(22.dp),
            )
        }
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
    val palette = OrbitaraTheme.colors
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
        Text(
            text = VoidCopy.COMPLETE_HEADLINE,
            style = TextStyle(
                fontFamily = OrbitaraSerifFamily,
                fontSize = 32.sp,
                fontWeight = FontWeight.Normal,
                color = palette.textPrimary,
                lineHeight = 40.sp,
                textAlign = TextAlign.Center,
            ),
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = VoidCopy.COMPLETE_SUBTITLE,
            style = TextStyle(
                fontFamily = OrbitaraSansFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.Normal,
                color = palette.textSecondary,
                lineHeight = 22.sp,
                textAlign = TextAlign.Center,
            ),
        )

        Spacer(modifier = Modifier.height(48.dp))

        TodayPrimaryPill(
            text = VoidCopy.FEELING_RELAXED,
            onClick = onLeave,
            modifier = Modifier.fillMaxWidth(0.7f),
        )

        Spacer(modifier = Modifier.height(12.dp))

        TodaySecondaryPill(
            text = VoidCopy.ASK_ORBITARA,
            onClick = onLookCloser,
            modifier = Modifier.fillMaxWidth(0.7f),
        )
    }
}
