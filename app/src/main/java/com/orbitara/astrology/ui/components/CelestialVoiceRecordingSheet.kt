package com.orbitara.astrology.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.CosmicSpeechRecognizer
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.LabelTertiary
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.StardustGold
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

/**
 * Celestial Voice Recording Sheet.
 *
 * Quiet luxury voice conversation experience engineered to Google/Siri/ChatGPT standards:
 * - Fluid audio-reactive voice orb in champagne stardust gold and warm astral ivory
 * - Uniform deep obsidian dark theme background (zero purple, zero green, zero yellow casts)
 * - Clean, open, frameless layout without cheap heavy box borders
 * - Automatic silence detection & commit: when the user finishes speaking, smoothly auto-advances
 *   to Oracle response without premature cutoff or getting stuck
 * - Editorial serif typography with live real-time transcription
 */
@Composable
fun CelestialVoiceRecordingSheet(
    onTranscriptionComplete: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()
    val isDark = OrbitaraTheme.colors.isDark

    var liveRms by remember { mutableFloatStateOf(0.08f) }
    var recognizedText by remember { mutableStateOf("") }
    var isRecording by remember { mutableStateOf(true) }
    var isAutoSubmitting by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("Listening...") }
    var recordingSeconds by remember { mutableIntStateOf(0) }

    // Smooth spring interpolation of audio decibels for organic Siri/ChatGPT motion
    val animatedRms by animateFloatAsState(
        targetValue = if (isRecording) liveRms else 0.05f,
        animationSpec = spring(
            dampingRatio = 0.62f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "animated_rms"
    )

    // Live recording elapsed timer
    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingSeconds = 0
            while (isRecording) {
                delay(1000)
                recordingSeconds++
            }
        }
    }

    // Auto-advance execution: when speech is recognized and finalized,
    // transition seamlessly into submission without freezing or requiring manual tap
    LaunchedEffect(isAutoSubmitting) {
        if (isAutoSubmitting) {
            haptic.play(HapticFeedbackType.HarmonicPulse)
            delay(650) // Graceful cosmic transition
            val textToSubmit = recognizedText.trim()
            if (textToSubmit.isNotBlank()) {
                onTranscriptionComplete(textToSubmit)
            } else {
                isAutoSubmitting = false
                isRecording = false
                statusMessage = "No question detected. Tap to try again."
            }
        }
    }

    // Ambient infinite motion
    val infiniteTransition = rememberInfiniteTransition(label = "celestial_voice_motion")

    val orbSwirl by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_swirl"
    )

    val idleBreath = 1f // Fixed — no breathing scale. Size changes feel cheap.

    val recBlink by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rec_blink"
    )

    val speechEngine = remember {
        lateinit var engine: CosmicSpeechRecognizer
        engine = CosmicSpeechRecognizer(
            context = context,
            onRmsChanged = { rms ->
                if (isRecording && !isAutoSubmitting) {
                    liveRms = rms
                }
            },
            onPartialResult = { partial ->
                recognizedText = partial
                statusMessage = "Listening…"
            },
            onFinalResult = { final ->
                recognizedText = final
                isRecording = false
                statusMessage = "Got it."
                isAutoSubmitting = true
            },
            onError = { err ->
                if (!isAutoSubmitting) {
                    // Auto-restart on silence timeouts — keep the mic live like Google does
                    val isSilenceError = err == "No speech detected" || err == "No speech heard"
                    if (isSilenceError && recognizedText.isBlank()) {
                        // User hasn't spoken yet. Restart silently.
                        statusMessage = "Still listening\u2026"
                        engine.startListening()
                    } else {
                        statusMessage = err
                        isRecording = false
                        liveRms = 0.05f
                    }
                }
            }
        )
        engine
    }

    LaunchedEffect(Unit) {
        haptic.play(HapticFeedbackType.HarmonicPulse)
        speechEngine.startListening()
    }

    DisposableEffect(Unit) {
        onDispose {
            speechEngine.stopListening()
        }
    }

    // Modal Scrim & Container
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (isDark) 0.82f else 0.60f))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) {
                speechEngine.stopListening()
                onDismiss()
            },
        contentAlignment = Alignment.BottomCenter
    ) {
        // Main Sanctuary Bottom Card - Uniform deep obsidian canvas, no gaudy purple or heavy gold border
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(
                    if (isDark) {
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF14141A),
                                Color(0xFF0D0D12),
                                Color(0xFF08080C)
                            )
                        )
                    } else {
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFFFAF7F2),
                                Color(0xFFF4EEE2),
                                Color(0xFFEBE3D3)
                            )
                        )
                    }
                )
                .border(
                    width = 0.6.dp,
                    color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f),
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                )
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { /* Consume taps on sheet */ }
                .padding(horizontal = 24.dp, vertical = 22.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Drag handle
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(3.5.dp)
                        .clip(CircleShape)
                        .background(if (isDark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.15f))
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Title and recording status pill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "VOICE INPUT",
                        style = MaterialTheme.typography.labelSmall,
                        letterSpacing = 1.8.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDark) AccentGold else Color(0xFF7A5F20)
                    )

                    if (isRecording) {
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFE53935).copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFE53935).copy(alpha = recBlink))
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                val mins = recordingSeconds / 60
                                val secs = recordingSeconds % 60
                                Text(
                                    text = String.format("%02d:%02d", mins, secs),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFEF5350)
                                )
                            }
                        }
                    } else if (isAutoSubmitting) {
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(AccentGold.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = OrbitaraGlyphs.Orbit,
                                    contentDescription = null,
                                    tint = AccentGold,
                                    modifier = Modifier.size(11.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "SENDING",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                    color = AccentGold
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isAutoSubmitting) AccentGold else LabelSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                // ── Dynamic Siri / ChatGPT Audio-Reactive Celestial Voice Orb ──
                // Unified Stardust Gold & Astral Ivory Palette (No purple / green / yellow clashing)
                Box(
                    modifier = Modifier.size(210.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(
                        modifier = Modifier
                            .size(210.dp)
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() }
                            ) {
                                if (isAutoSubmitting) return@clickable
                                if (isRecording) {
                                    if (recognizedText.isNotBlank()) {
                                        isRecording = false
                                        isAutoSubmitting = true
                                    } else {
                                        speechEngine.stopListening()
                                        isRecording = false
                                    }
                                } else {
                                    isRecording = true
                                    speechEngine.startListening()
                                }
                                haptic.play(HapticFeedbackType.Selection)
                            }
                    ) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val maxDimension = size.minDimension / 2f

                        val audioScale = (animatedRms * 1.4f).coerceIn(0f, 1f)
                        val dynamicRadius = (maxDimension * 0.44f) * (idleBreath + audioScale * 0.38f)

                        // 1. Outermost Diffuse Gold Starlight Halo
                        val outerAuraRadius = (dynamicRadius * 1.65f).coerceAtMost(maxDimension * 0.96f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    AccentGold.copy(alpha = (0.16f + audioScale * 0.30f)),
                                    Color(0xFFE5A93C).copy(alpha = (0.08f + audioScale * 0.16f)),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = outerAuraRadius
                            ),
                            radius = outerAuraRadius,
                            center = center
                        )

                        // 2. Concentric Acoustic Waves when voice energy is active
                        if (audioScale > 0.08f) {
                            val rippleRadius = dynamicRadius * (1.20f + audioScale * 0.30f)
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        AccentGold.copy(alpha = (0.28f * audioScale)),
                                        Color.Transparent
                                    ),
                                    center = center,
                                    radius = rippleRadius
                                ),
                                radius = rippleRadius,
                                center = center,
                                style = Stroke(width = (1.2f + audioScale * 2.5f).dp.toPx())
                            )
                        }

                        // 3. Harmonic Undulating Fluid Contour (Siri / ChatGPT Organic Fluid Blob)
                        rotate(orbSwirl, pivot = center) {
                            val fluidPath = Path()
                            val pointsCount = 48
                            val baseFluidR = dynamicRadius * 1.05f
                            val waveAmplitude = (4.dp.toPx() + audioScale * 12.dp.toPx())

                            for (i in 0 until pointsCount) {
                                val angle = (i * 2 * Math.PI / pointsCount).toFloat()
                                val harmonicOffset = sin(angle * 3f + (orbSwirl * Math.PI / 90f).toFloat()) * waveAmplitude * 0.6f +
                                        cos(angle * 5f - (orbSwirl * Math.PI / 60f).toFloat()) * waveAmplitude * 0.4f

                                val r = baseFluidR + harmonicOffset
                                val x = center.x + r * cos(angle)
                                val y = center.y + r * sin(angle)

                                if (i == 0) {
                                    fluidPath.moveTo(x, y)
                                } else {
                                    fluidPath.lineTo(x, y)
                                }
                            }
                            fluidPath.close()

                            // Draw glowing stardust gold fluid stroke
                            drawPath(
                                path = fluidPath,
                                brush = Brush.sweepGradient(
                                    colors = listOf(
                                        StardustGold,
                                        Color(0xFFFFE082),
                                        Color(0xFFE5A93C),
                                        Color(0xFFFFF8E1),
                                        StardustGold
                                    ),
                                    center = center
                                ),
                                style = Stroke(
                                    width = (1.5f + audioScale * 1.8f).dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                            )
                        }

                        // 4. Luminous Spherical Core in Quiet Luxury Warm Ivory & Gold
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFFFFDE7),
                                    Color(0xFFFFE082),
                                    Color(0xFFC8A96E),
                                    Color(0xFF5D4037).copy(alpha = 0.70f),
                                    Color(0xFF14141A)
                                ),
                                center = Offset(center.x - dynamicRadius * 0.20f, center.y - dynamicRadius * 0.22f),
                                radius = dynamicRadius
                            ),
                            radius = dynamicRadius,
                            center = center
                        )

                        // 5. Subtle Frosted Center Rim
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.45f),
                                    Color.Transparent
                                ),
                                center = Offset(center.x - dynamicRadius * 0.15f, center.y - dynamicRadius * 0.18f),
                                radius = dynamicRadius * 0.85f
                            ),
                            radius = dynamicRadius * 0.85f,
                            center = center
                        )
                    }

                    // Center Microphone or Cosmic Auto-Submit Spinner Glyph
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.40f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isAutoSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = AccentGold,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = "Voice Listening",
                                tint = Color(0xFFFFF9C4),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // ── Spoken Text Display Area (Clean, open typography — NO cheap boxed borders) ──
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (recognizedText.isNotBlank()) {
                        Text(
                            text = "$recognizedText",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = OrbitaraSerifFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 18.sp,
                            lineHeight = 26.sp,
                            color = LabelPrimary,
                            textAlign = TextAlign.Center
                        )
                    } else {
                        Text(
                            text = "Ask your question…",
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = OrbitaraSerifFamily,
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                            color = LabelTertiary,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // ── Actions: Cancel / Retry / Send Question ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Cancel Button (Frameless, clean quiet luxury pill)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(if (isDark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.05f))
                            .clickable {
                                speechEngine.cancel()
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cancel",
                                tint = LabelSecondary,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Cancel",
                                style = MaterialTheme.typography.labelMedium,
                                color = LabelSecondary
                            )
                        }
                    }

                    // Retry Button (if idle and not recording and not submitting)
                    if (!isRecording && !isAutoSubmitting) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(if (isDark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.05f))
                            .clickable {
                                isRecording = true
                                recognizedText = ""
                                statusMessage = "Listening..."
                                speechEngine.startListening()
                                haptic.play(HapticFeedbackType.Selection)
                            },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Retry",
                                    tint = AccentGold,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Retry",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AccentGold,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    // Send / Ask Button (Manual trigger or instant submit)
                    val hasText = recognizedText.trim().isNotEmpty()
                    Box(
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(
                                if (hasText) {
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color(0xFFE5C178),
                                            AccentGold
                                        )
                                    )
                                } else {
                                    Brush.horizontalGradient(
                                        listOf(
                                            AccentGold.copy(alpha = 0.28f),
                                            AccentGold.copy(alpha = 0.20f)
                                        )
                                    )
                                }
                            )
                            .clickable(enabled = hasText && !isAutoSubmitting) {
                                haptic.play(HapticFeedbackType.Medium)
                                speechEngine.stopListening()
                                isRecording = false
                                isAutoSubmitting = true
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (isAutoSubmitting) "Sending…" else "Ask",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = if (hasText) Color(0xFF14120C) else LabelTertiary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send",
                                tint = if (hasText) Color(0xFF14120C) else LabelTertiary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
