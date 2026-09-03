package com.orbitara.astrology.ui.explore

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.OrbitaraAstrolabeMark
import com.orbitara.astrology.ui.components.StarfieldBackground
import com.orbitara.astrology.utils.AmbientAudioEngine
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.delay

data class SacredFrequency(
    val hz: Int,
    val title: String,
    val subtitle: String,
    val chakra: String,
    val color: Color
)

private val FREQUENCIES = listOf(
    SacredFrequency(432, "432 Hz", "Harmonic Miracle", "Cosmic Unity", Color(0xFFE2C992)),
    SacredFrequency(528, "528 Hz", "Transformation", "Heart Chakra", Color(0xFF8AE0AA)),
    SacredFrequency(639, "639 Hz", "Harmonious Synastry", "Relational Bond", Color(0xFF8BB5F8)),
    SacredFrequency(741, "741 Hz", "Intuition & Truth", "Third Eye", Color(0xFFB598F5)),
    SacredFrequency(396, "396 Hz", "Deep Grounding", "Root Liberation", Color(0xFFF39898)),
)

/**
 * Celestial Sound Sanctuary & Sacred Frequency Bath.
 *
 * An audiovisual meditation experience providing guided box-breathing,
 * Solfeggio frequency soundscapes, and interactive sacred geometry wave rings.
 */
@Composable
fun SoundSanctuaryScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()

    var selectedFreq by remember { mutableStateOf(FREQUENCIES[0]) }
    var isPlaying by remember { mutableStateOf(true) }
    var selectedTimerMinutes by remember { mutableIntStateOf(5) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }

    // Breathing Cycle: 16s Total (4s Inhale, 4s Hold, 4s Exhale, 4s Rest)
    val breathingTransition = rememberInfiniteTransition(label = "SoundBreathing")
    val breathProgress by breathingTransition.animateFloat(
        initialValue = 0f,
        targetValue = 16f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "BreathPhase"
    )

    val (breathPhaseText, breathScale) = remember(breathProgress) {
        when {
            breathProgress < 4f -> {
                val t = breathProgress / 4f
                Pair("Breathe In...", 0.65f + 0.35f * t)
            }
            breathProgress < 8f -> Pair("Hold Gently...", 1.0f)
            breathProgress < 12f -> {
                val t = (breathProgress - 8f) / 4f
                Pair("Release & Exhale...", 1.0f - 0.35f * t)
            }
            else -> Pair("Rest in Stillness...", 0.65f)
        }
    }

    // Gentle haptic at transition points
    LaunchedEffect(breathProgress.toInt()) {
        if (isPlaying && (breathProgress.toInt() % 4 == 0)) {
            haptic.play(HapticFeedbackType.Light)
        }
    }

    // Manage Background Audio Engine
    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            AmbientAudioEngine.initAndPlay(context)
        } else {
            AmbientAudioEngine.pause()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            AmbientAudioEngine.pause()
        }
    }

    // Session Timer
    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            delay(1000)
            elapsedSeconds++
            if (selectedTimerMinutes > 0 && elapsedSeconds >= selectedTimerMinutes * 60) {
                isPlaying = false
                haptic.play(HapticFeedbackType.CelestialResonance)
                break
            }
        }
    }

    Box(modifier = modifier.fillMaxSize().background(SystemDarkBackground)) {
        StarfieldBackground(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onBack) {
                    Icon(imageVector = Icons.Rounded.Close, contentDescription = "Close", tint = LabelSecondary)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isPlaying) selectedFreq.color else LabelTertiary)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "CELESTIAL SOUND SANCTUARY",
                        style = OrbitaraEyebrow,
                        color = AccentGold,
                        letterSpacing = 1.8.sp
                    )
                }

                IconButton(onClick = { isPlaying = !isPlaying }) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = AccentGold
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Central Pulsing Breathing Ring Mandala
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val baseRadius = (size.minDimension / 2f) * 0.72f * breathScale

                    // Multi-layer Sound Bath Waves
                    for (i in 3 downTo 1) {
                        val layerRadius = baseRadius * (1f + i * 0.18f)
                        val alpha = (0.18f / i) * if (isPlaying) 1f else 0.4f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(selectedFreq.color.copy(alpha = alpha), Color.Transparent),
                                center = center,
                                radius = layerRadius
                            ),
                            radius = layerRadius,
                            center = center
                        )
                        drawCircle(
                            color = selectedFreq.color.copy(alpha = alpha * 1.5f),
                            radius = layerRadius,
                            center = center,
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }

                    // Main Center Core
                    drawCircle(
                        color = SystemDarkElevated,
                        radius = baseRadius * 0.65f,
                        center = center
                    )
                    drawCircle(
                        color = selectedFreq.color.copy(alpha = 0.8f),
                        radius = baseRadius * 0.65f,
                        center = center,
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    OrbitaraAstrolabeMark(size = 54.dp)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = breathPhaseText,
                        style = MaterialTheme.typography.headlineSmall,
                        color = LabelPrimary,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${selectedFreq.title} · ${selectedFreq.chakra}",
                        style = MaterialTheme.typography.bodySmall,
                        color = selectedFreq.color,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Frequency Selector Pills
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(FREQUENCIES) { freq ->
                    val isSelected = freq == selectedFreq
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isSelected) CardBackgroundElevated else SystemDarkElevated)
                            .border(
                                width = if (isSelected) 1.2.dp else 0.6.dp,
                                color = if (isSelected) freq.color else SeparatorColor,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                haptic.play(HapticFeedbackType.Selection)
                                selectedFreq = freq
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = freq.title,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) freq.color else LabelPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = freq.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = LabelTertiary,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Timer Duration Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(3, 5, 10, 15).forEach { min ->
                    val isTimerSelected = selectedTimerMinutes == min
                    TextButton(
                        onClick = {
                            haptic.play(HapticFeedbackType.Light)
                            selectedTimerMinutes = min
                            elapsedSeconds = 0
                            isPlaying = true
                        }
                    ) {
                        Text(
                            text = "${min}m",
                            color = if (isTimerSelected) AccentGold else LabelTertiary,
                            fontWeight = if (isTimerSelected) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
