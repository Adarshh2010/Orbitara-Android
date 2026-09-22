package com.orbitara.astrology.ui.onboarding.cinematic

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.GeoCoordinates
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.AccentIvory
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.LabelTertiary
import com.orbitara.astrology.theme.OrbitaraNumeric
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.SeparatorColor
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Compact Celestial Coordinate Resolver: Replaces heavy map views with a precision
 * astrolabe coordinate lock that visualizes the birthplace "locking into the sky".
 *
 * Features:
 * - Animated reticle convergence and coordinate resolving.
 * - Micro-pulse on lock acquisition with haptic detent.
 * - Displays precise Latitude, Longitude, and Horizon Alignment.
 * - Uses [OrbitaraMotion] tokens and honors [LocalMotionPreferences.reduceMotion].
 */
@Composable
fun CelestialCoordinateLock(
    coordinates: GeoCoordinates?,
    modifier: Modifier = Modifier,
) {
    val haptic = rememberHapticFeedback()
    val motion = LocalMotionPreferences.current
    val reduceMotion = motion.reduceMotion
    val palette = OrbitaraTheme.colors
    val isDark = palette.isDark

    val lat = coordinates?.latitude ?: 28.6139
    val lng = coordinates?.longitude ?: 77.2090

    // Coordinate lock progress: 0f (resolving) -> 1f (locked into the sky)
    val lockAnim = remember { Animatable(if (reduceMotion) 1f else 0f) }

    LaunchedEffect(lat, lng) {
        if (!reduceMotion) {
            lockAnim.snapTo(0f)
            lockAnim.animateTo(1f, tween(OrbitaraMotion.Cinematic, easing = OrbitaraMotion.EaseEnter))
            haptic.play(HapticFeedbackType.Selection)
        }
    }

    // Gentle ambient pulse while locked
    val infiniteTransition = rememberInfiniteTransition(label = "coord_beacon")
    val beaconPulse by if (motion.allowAmbientMotion) {
        infiniteTransition.animateFloat(
            initialValue = 0.4f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1800, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "beacon_pulse",
        )
    } else {
        remember { Animatable(0.7f).asState() }
    }

    val latHemisphere = if (lat >= 0) "N" else "S"
    val lngHemisphere = if (lng >= 0) "E" else "W"
    val formattedLat = String.format(Locale.US, "%.4f° %s", abs(lat), latHemisphere)
    val formattedLng = String.format(Locale.US, "%.4f° %s", abs(lng), lngHemisphere)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(130.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.radialGradient(
                    colors = if (isDark) {
                        listOf(Color(0xFF161825), Color(0xFF0C0D14))
                    } else {
                        listOf(palette.cardElevated, palette.cardInset)
                    },
                )
            )
            .border(
                width = 1.dp,
                color = AccentGold.copy(alpha = if (isDark) 0.35f else 0.25f),
                shape = RoundedCornerShape(16.dp),
            )
            .padding(14.dp)
            .semantics {
                contentDescription = "Birthplace sky coordinates locked: $formattedLat, $formattedLng"
            },
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Left: Astronomical Telemetry Readouts
            Column(
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.weight(1f),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(AccentGold.copy(alpha = beaconPulse)),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (lockAnim.value >= 0.99f) "SKY COORDINATES LOCKED" else "RESOLVING CELESTIAL HORIZON…",
                        style = MaterialTheme.typography.labelSmall,
                        color = AccentGold,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Latitude
                    Column {
                        Text(
                            text = "LATITUDE",
                            style = MaterialTheme.typography.labelSmall,
                            color = LabelTertiary,
                            fontSize = 9.sp,
                            letterSpacing = 0.8.sp,
                        )
                        Text(
                            text = formattedLat,
                            style = OrbitaraNumeric.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                letterSpacing = 0.3.sp,
                            ),
                            color = LabelPrimary,
                        )
                    }

                    // Longitude
                    Column {
                        Text(
                            text = "LONGITUDE",
                            style = MaterialTheme.typography.labelSmall,
                            color = LabelTertiary,
                            fontSize = 9.sp,
                            letterSpacing = 0.8.sp,
                        )
                        Text(
                            text = formattedLng,
                            style = OrbitaraNumeric.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                letterSpacing = 0.3.sp,
                            ),
                            color = LabelPrimary,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Horizon ascendant calibrated to geographic coordinates",
                    style = MaterialTheme.typography.bodySmall,
                    color = LabelSecondary.copy(alpha = 0.75f),
                    fontSize = 11.sp,
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Right: Reticle Astrolabe Radar Canvas
            Box(
                modifier = Modifier
                    .size(90.dp)
                    .clip(CircleShape)
                    .background(Color.Transparent),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val p = lockAnim.value
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val center = Offset(cx, cy)
                    val r = cx - 4.dp.toPx()

                    // Outer reticle circle
                    drawCircle(
                        color = AccentGold.copy(alpha = 0.25f + 0.25f * p),
                        radius = r,
                        center = center,
                        style = Stroke(width = 1.dp.toPx()),
                    )

                    // Inner locking ring
                    val innerR = r * (0.45f + 0.15f * (1f - p))
                    drawCircle(
                        color = AccentGold.copy(alpha = 0.4f * p),
                        radius = innerR,
                        center = center,
                        style = Stroke(width = 1.2.dp.toPx()),
                    )

                    // Crosshair guides
                    val crosshairLen = r * 0.9f
                    drawLine(
                        color = AccentGold.copy(alpha = 0.25f * p),
                        start = Offset(cx - crosshairLen, cy),
                        end = Offset(cx + crosshairLen, cy),
                        strokeWidth = 0.8.dp.toPx(),
                    )
                    drawLine(
                        color = AccentGold.copy(alpha = 0.25f * p),
                        start = Offset(cx, cy - crosshairLen),
                        end = Offset(cx, cy + crosshairLen),
                        strokeWidth = 0.8.dp.toPx(),
                    )

                    // Concentric tick notches (4 compass points)
                    for (i in 0 until 4) {
                        val angle = i * 90f * (PI / 180f)
                        val tickStart = Offset(
                            cx + (r - 6.dp.toPx()) * cos(angle).toFloat(),
                            cy + (r - 6.dp.toPx()) * sin(angle).toFloat(),
                        )
                        val tickEnd = Offset(
                            cx + r * cos(angle).toFloat(),
                            cy + r * sin(angle).toFloat(),
                        )
                        drawLine(
                            color = AccentGold,
                            start = tickStart,
                            end = tickEnd,
                            strokeWidth = 1.5.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }

                    // Rotating scan reticle while locking
                    if (p < 0.99f) {
                        rotate(p * 360f, pivot = center) {
                            drawLine(
                                color = AccentGold.copy(alpha = 0.6f * (1f - p)),
                                start = center,
                                end = Offset(cx + r * 0.9f, cy),
                                strokeWidth = 1.5.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }
                    }

                    // Center Locked Celestial Beacon
                    val beaconRadius = 4.dp.toPx() * (0.8f + 0.2f * beaconPulse)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                AccentGold.copy(alpha = 0.6f * p),
                                Color.Transparent,
                            ),
                            center = center,
                            radius = beaconRadius * 3f,
                        ),
                        radius = beaconRadius * 3f,
                        center = center,
                    )
                    drawCircle(color = AccentGold, radius = beaconRadius, center = center)
                    drawCircle(color = Color.White, radius = 1.8.dp.toPx(), center = center)
                }
            }
        }
    }
}
