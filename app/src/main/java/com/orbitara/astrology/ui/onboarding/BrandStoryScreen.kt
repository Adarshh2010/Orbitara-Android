package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.ui.components.StarfieldBackground
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun BrandStoryScreen(
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = rememberHapticFeedback()
    val scrollState = rememberScrollState()

    // Smooth continuous celestial rotation and breathing pulse
    val infiniteTransition = rememberInfiniteTransition(label = "celestialMotion")
    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(20000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbitRotation"
    )
    val pulseGlow by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseGlow"
    )

    Box(modifier = modifier.fillMaxSize().background(SystemDarkBackground)) {
        StarfieldBackground(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
        ) {
            Spacer(modifier = Modifier.height(20.dp))

            // Scrollable Story Content
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scrollState),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // High-Art Realistic Celestial Astrolabe / Orbital Sphere
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(110.dp)
                ) {
                    // Radial background glow
                    Box(
                        modifier = Modifier
                            .size(110.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        AccentGold.copy(alpha = pulseGlow * 0.35f),
                                        AccentBlue.copy(alpha = pulseGlow * 0.15f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )

                    // Canvas rendering real geometric planetary orbital rings
                    Canvas(modifier = Modifier.size(96.dp)) {
                        val center = Offset(size.width / 2, size.height / 2)
                        val radiusOuter = size.width * 0.44f
                        val radiusMiddle = size.width * 0.32f
                        val radiusInner = size.width * 0.18f

                        // Outer ecliptic track
                        drawCircle(
                            color = AccentGold.copy(alpha = 0.35f),
                            radius = radiusOuter,
                            center = center,
                            style = Stroke(width = 1.2f)
                        )

                        // Middle celestial equator
                        drawCircle(
                            color = AccentBlue.copy(alpha = 0.45f),
                            radius = radiusMiddle,
                            center = center,
                            style = Stroke(width = 1.0f)
                        )

                        // Rotating planetary orbital ring with nodes
                        rotate(rotationAngle, center) {
                            // Tilted elliptical orbit
                            drawOval(
                                color = AccentGold.copy(alpha = 0.65f),
                                topLeft = Offset(center.x - radiusOuter, center.y - radiusMiddle * 0.7f),
                                size = androidx.compose.ui.geometry.Size(radiusOuter * 2, radiusMiddle * 1.4f),
                                style = Stroke(width = 1.4f)
                            )

                            // Planetary node 1
                            drawCircle(
                                color = AccentGold,
                                radius = 3.5f,
                                center = Offset(center.x + radiusOuter, center.y)
                            )
                            // Planetary node 2
                            drawCircle(
                                color = Color.White,
                                radius = 2.5f,
                                center = Offset(center.x - radiusMiddle, center.y)
                            )
                        }

                        // Counter-rotating inner ring
                        rotate(-rotationAngle * 1.4f, center) {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.3f),
                                radius = radiusInner,
                                center = center,
                                style = Stroke(width = 0.8f)
                            )
                            drawCircle(
                                color = StardustGold,
                                radius = 2.0f,
                                center = Offset(center.x, center.y - radiusInner)
                            )
                        }

                        // Core stellar singularity
                        drawCircle(
                            color = AccentGold,
                            radius = 4f,
                            center = center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "THE ORBITARA MANIFESTO",
                    style = OrbitaraEyebrow,
                    color = AccentGold,
                    letterSpacing = 2.8.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "The Super-Astrology Platform For Absolute Truth.",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = OrbitaraSerifFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        lineHeight = 30.sp
                    ),
                    color = LabelPrimary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Astrology was never meant to be vague horoscope columns or fortune-telling cliches. It is the exact mathematical geometry of the universe.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LabelSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 22.sp
                )

                Spacer(modifier = Modifier.height(22.dp))

                // 4 Pillars of Astronomical & Psychological Precision (Clean Luxury Numbers)
                StoryPillarCard(
                    stepNumber = "01",
                    title = "NASA JPL Planetary Ephemeris",
                    description = "Micro-degree precision. We compute exact celestial bodies and orbital velocity using models derived from NASA deep space ephemeris data."
                )

                Spacer(modifier = Modifier.height(10.dp))

                StoryPillarCard(
                    stepNumber = "02",
                    title = "Vedic Lahiri Ayanamsha",
                    description = "True sidereal alignment. We compensate for Earth's axial precession so your natal blueprint maps to the visible stars in the night sky."
                )

                Spacer(modifier = Modifier.height(10.dp))

                StoryPillarCard(
                    stepNumber = "03",
                    title = "Live Astronomical Transits",
                    description = "Real-time energetic friction. Tracking active planetary conjunctions, retrograde motion, and dasha time-cycles minute by minute."
                )

                Spacer(modifier = Modifier.height(10.dp))

                StoryPillarCard(
                    stepNumber = "04",
                    title = "Psychological Truth Synthesis",
                    description = "Unfiltered depth. Blending ancient Vedic wisdom with modern Jungian archetypes to illuminate your subconscious patterns and soul destiny."
                )

                Spacer(modifier = Modifier.height(24.dp))
            }

            // Bottom CTA
            Column(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                GoldenButton(
                    text = "Begin Cosmic Alignment",
                    onClick = {
                        haptic.play(HapticFeedbackType.Selection)
                        onNext()
                    }
                )
            }
        }
    }
}

@Composable
private fun StoryPillarCard(
    stepNumber: String,
    title: String,
    description: String,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SystemDarkElevated)
            .border(0.5.dp, SeparatorColor, RoundedCornerShape(14.dp))
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            // Illuminated Luxury Badge (No Emojis)
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(CardBackgroundElevated)
                    .border(0.8.dp, AccentGold.copy(alpha = 0.5f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stepNumber,
                    style = OrbitaraEyebrow,
                    color = AccentGold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = LabelPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = LabelSecondary,
                    lineHeight = 18.sp
                )
            }
        }
    }
}
