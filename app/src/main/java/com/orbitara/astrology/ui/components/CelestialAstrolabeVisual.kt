package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.AccentIvory
import com.orbitara.astrology.theme.OrbitaraTheme
import kotlin.math.cos
import kotlin.math.sin

/**
 * Handcrafted alive celestial astrolabe & meridian horizon illustration.
 *
 * Rendered purely in Compose Canvas:
 * - Counter-rotating astronomical brass coordinate rings with engraved degree ticks.
 * - Pulsing latitude/longitude meridian and horizon crosshairs in a 3.2s rhythmic breath.
 * - 4 Cardinal compass diamond stars (N, E, S, W) with diffraction spikes.
 * - Glowing zenith star with radial starlight aura and drifting stardust particles.
 */
@Composable
fun CelestialAstrolabeVisual(
    modifier: Modifier = Modifier,
    size: Dp = 140.dp,
    isDark: Boolean = OrbitaraTheme.colors.isDark,
    animated: Boolean = true,
) {
    val transition = rememberInfiniteTransition(label = "astrolabe_clock")

    // Slow astronomical rotation of outer ring
    val outerAngle by if (animated) {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 32000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "outerAngle"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    // Counter-rotation of tilted ecliptic ring
    val innerAngle by if (animated) {
        transition.animateFloat(
            initialValue = 360f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 24000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "innerAngle"
        )
    } else {
        remember { mutableFloatStateOf(45f) }
    }

    // Pulsing coordinate breathing phase (3.2s cadence)
    val pulseAlpha by if (animated) {
        transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.90f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulseAlpha"
        )
    } else {
        remember { mutableFloatStateOf(0.7f) }
    }

    val goldPrimary = if (isDark) Color(0xFFE5C07B) else Color(0xFFB8860B)
    val goldSecondary = if (isDark) Color(0xFFC8A96E) else Color(0xFF986801)
    val starlightColor = if (isDark) AccentIvory else Color(0xFF3B2F1F)
    val hairlineColor = if (isDark) Color(0x40E5C07B) else Color(0x35B8860B)

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val center = Offset(w / 2f, h / 2f)
            val outerRadius = w * 0.44f

            // ── 1. Soft Ambient Radial Glow ──
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        goldPrimary.copy(alpha = 0.16f * pulseAlpha),
                        goldPrimary.copy(alpha = 0.04f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = outerRadius * 1.15f
                ),
                radius = outerRadius * 1.15f,
                center = center
            )

            // ── 2. Outer Astrolabe Rim with Degree Ticks ──
            drawCircle(
                color = goldSecondary.copy(alpha = 0.45f),
                radius = outerRadius,
                center = center,
                style = Stroke(width = 1.2.dp.toPx())
            )
            drawCircle(
                color = goldSecondary.copy(alpha = 0.22f),
                radius = outerRadius - 4.dp.toPx(),
                center = center,
                style = Stroke(width = 0.8.dp.toPx())
            )

            // Outer Degree Ticks (24 divisions around rim)
            rotate(degrees = outerAngle, pivot = center) {
                val tickStep = 360f / 24f
                for (i in 0 until 24) {
                    val deg = i * tickStep
                    val isMajor = i % 6 == 0
                    val tickLen = if (isMajor) 5.dp.toPx() else 3.dp.toPx()
                    val rad = Math.toRadians(deg.toDouble())
                    val startR = outerRadius - 1.dp.toPx()
                    val endR = startR - tickLen

                    val startX = (center.x + startR * cos(rad)).toFloat()
                    val startY = (center.y + startR * sin(rad)).toFloat()
                    val endX = (center.x + endR * cos(rad)).toFloat()
                    val endY = (center.y + endR * sin(rad)).toFloat()

                    drawLine(
                        color = if (isMajor) goldPrimary.copy(alpha = 0.7f) else goldSecondary.copy(alpha = 0.35f),
                        start = Offset(startX, startY),
                        end = Offset(endX, endY),
                        strokeWidth = if (isMajor) 1.dp.toPx() else 0.7.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // ── 3. Coordinate Meridian & Horizon Crosshairs ──
            drawLine(
                color = hairlineColor.copy(alpha = pulseAlpha * 0.55f),
                start = Offset(center.x - outerRadius * 0.92f, center.y),
                end = Offset(center.x + outerRadius * 0.92f, center.y),
                strokeWidth = 0.8.dp.toPx()
            )
            drawLine(
                color = hairlineColor.copy(alpha = pulseAlpha * 0.55f),
                start = Offset(center.x, center.y - outerRadius * 0.92f),
                end = Offset(center.x, center.y + outerRadius * 0.92f),
                strokeWidth = 0.8.dp.toPx()
            )

            // ── 4. Tilted Elliptical Ecliptic Ring (23.4° Tilt) ──
            rotate(degrees = -23.4f, pivot = center) {
                drawOval(
                    color = goldPrimary.copy(alpha = 0.32f),
                    topLeft = Offset(center.x - outerRadius * 0.85f, center.y - outerRadius * 0.52f),
                    size = androidx.compose.ui.geometry.Size(outerRadius * 1.7f, outerRadius * 1.04f),
                    style = Stroke(width = 0.9.dp.toPx())
                )

                // Traveling planet node on ecliptic
                val nodeAngleRad = Math.toRadians(innerAngle.toDouble())
                val nodeX = (center.x + outerRadius * 0.85f * cos(nodeAngleRad)).toFloat()
                val nodeY = (center.y + outerRadius * 0.52f * sin(nodeAngleRad)).toFloat()

                drawCircle(
                    color = goldPrimary.copy(alpha = 0.25f),
                    radius = 4.dp.toPx(),
                    center = Offset(nodeX, nodeY)
                )
                drawCircle(
                    color = starlightColor,
                    radius = 1.8.dp.toPx(),
                    center = Offset(nodeX, nodeY)
                )
            }

            // ── 5. Inner Concentric Horizon Disc ──
            val innerRadius = outerRadius * 0.55f
            drawCircle(
                color = goldSecondary.copy(alpha = 0.28f),
                radius = innerRadius,
                center = center,
                style = Stroke(width = 0.8.dp.toPx())
            )

            // ── 6. Four Cardinal Compass Stars (N, E, S, W) ──
            drawCardinalDiamond(center = Offset(center.x, center.y - outerRadius * 0.86f), size = 3.5.dp.toPx(), color = goldPrimary)
            drawCardinalDiamond(center = Offset(center.x, center.y + outerRadius * 0.86f), size = 3.5.dp.toPx(), color = goldPrimary)
            drawCardinalDiamond(center = Offset(center.x - outerRadius * 0.86f, center.y), size = 3.5.dp.toPx(), color = goldPrimary)
            drawCardinalDiamond(center = Offset(center.x + outerRadius * 0.86f, center.y), size = 3.5.dp.toPx(), color = goldPrimary)

            // ── 7. Center Zenith Star (Radiant Core) ──
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        goldPrimary.copy(alpha = 0.85f),
                        goldPrimary.copy(alpha = 0.2f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = 8.dp.toPx() * pulseAlpha
                ),
                radius = 8.dp.toPx() * pulseAlpha,
                center = center
            )
            drawCircle(
                color = starlightColor,
                radius = 2.dp.toPx(),
                center = center
            )
        }
    }
}

private fun DrawScope.drawCardinalDiamond(
    center: Offset,
    size: Float,
    color: Color
) {
    val path = Path().apply {
        moveTo(center.x, center.y - size)
        lineTo(center.x + size * 0.6f, center.y)
        lineTo(center.x, center.y + size)
        lineTo(center.x - size * 0.6f, center.y)
        close()
    }
    drawPath(path, color = color)
}

/**
 * Handcrafted alive celestial radar beacon for astronomical city pinpointing.
 *
 * Rendered purely in Compose Canvas at 120 FPS:
 * - Dual expanding concentric ripple wave rings emanating outward as coordinates lock.
 * - Rotating astronomical reticle crosshair ticks with fine meridian notches.
 * - Pulsing central celestial coordinate pinpoint with radial glow and diamond core.
 * - High-end obsidian / deep cosmic backing capsule with polished gold hairline rim.
 */
@Composable
fun CelestialCityBeaconVisual(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    isDark: Boolean = OrbitaraTheme.colors.isDark,
) {
    val transition = rememberInfiniteTransition(label = "city_beacon")

    // Continuous 0f..1f wave progress for smooth ripple waves
    val rippleProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rippleProgress"
    )

    // Subtle continuous rotation of the astronomical reticle crosshair
    val reticleAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "reticleAngle"
    )

    // Central pinpoint starlight breathing
    val coreGlowAlpha by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "coreGlowAlpha"
    )

    val goldColor = if (isDark) Color(0xFFE5C07B) else Color(0xFFB8860B)
    val accentGoldLight = if (isDark) Color(0xFFFFE8A3) else Color(0xFFD4AF37)
    val backingColor = if (isDark) Color(0xFF161822) else Color(0xFFF3EDE2)
    val rimColor = if (isDark) Color(0x55E5C07B) else Color(0x40B8860B)

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val center = Offset(w / 2f, h / 2f)
            val maxRadius = (w.coerceAtMost(h) / 2f) - 1.5.dp.toPx()

            // 1. Subtle rounded backing disc
            drawCircle(
                color = backingColor,
                radius = maxRadius,
                center = center
            )
            // Outer precision brass boundary rim
            drawCircle(
                color = rimColor,
                radius = maxRadius,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )

            // 2. Dual expanding radar ripple rings (staggered by 0.5 cycle)
            val ripple1 = rippleProgress
            val ripple2 = (rippleProgress + 0.5f) % 1f

            val r1 = 3.dp.toPx() + (maxRadius - 3.dp.toPx()) * ripple1
            val alpha1 = ((1f - ripple1) * 0.75f).coerceIn(0f, 1f)
            drawCircle(
                color = goldColor.copy(alpha = alpha1),
                radius = r1,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )

            val r2 = 3.dp.toPx() + (maxRadius - 3.dp.toPx()) * ripple2
            val alpha2 = ((1f - ripple2) * 0.75f).coerceIn(0f, 1f)
            drawCircle(
                color = goldColor.copy(alpha = alpha2),
                radius = r2,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )

            // 3. Rotating reticle crosshairs & quadrant notches
            rotate(reticleAngle, pivot = center) {
                val crosshairLength = maxRadius * 0.85f
                val innerGap = 4.dp.toPx()

                // North & South crosshair segments
                drawLine(
                    color = goldColor.copy(alpha = 0.6f * coreGlowAlpha),
                    start = Offset(center.x, center.y - crosshairLength),
                    end = Offset(center.x, center.y - innerGap),
                    strokeWidth = 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = goldColor.copy(alpha = 0.6f * coreGlowAlpha),
                    start = Offset(center.x, center.y + innerGap),
                    end = Offset(center.x, center.y + crosshairLength),
                    strokeWidth = 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
                // East & West crosshair segments
                drawLine(
                    color = goldColor.copy(alpha = 0.6f * coreGlowAlpha),
                    start = Offset(center.x - crosshairLength, center.y),
                    end = Offset(center.x - innerGap, center.y),
                    strokeWidth = 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = goldColor.copy(alpha = 0.6f * coreGlowAlpha),
                    start = Offset(center.x + innerGap, center.y),
                    end = Offset(center.x + crosshairLength, center.y),
                    strokeWidth = 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // 4. Glowing beacon core pinpoint
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentGoldLight.copy(alpha = 0.9f * coreGlowAlpha),
                        goldColor.copy(alpha = 0.4f * coreGlowAlpha),
                        Color.Transparent
                    ),
                    center = center,
                    radius = 5.dp.toPx()
                ),
                radius = 5.dp.toPx(),
                center = center
            )
            // Tiny diamond starlight node
            drawCardinalDiamond(
                center = center,
                size = 2.5.dp.toPx(),
                color = accentGoldLight.copy(alpha = coreGlowAlpha)
            )
        }
    }
}

/**
 * Handcrafted alive celestial avatar medallion halo.
 *
 * Encircles the user's profile avatar medallion with:
 * - Rotating brass hairline orbit ring with 4 cardinal diamond starlight nodes (32s).
 * - Breathing starlight aura backdrop (2.8s cadence).
 * - 8 micro degree notches along the celestial rim.
 */
@Composable
fun CelestialAvatarHaloVisual(
    modifier: Modifier = Modifier,
    size: Dp = 104.dp,
    isDark: Boolean = OrbitaraTheme.colors.isDark,
    content: @Composable () -> Unit,
) {
    val transition = rememberInfiniteTransition(label = "avatar_halo")

    val orbitAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 32000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "haloOrbitAngle"
    )

    val haloPulse by transition.animateFloat(
        initialValue = 0.40f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "haloPulse"
    )

    val goldColor = if (isDark) Color(0xFFE5C07B) else Color(0xFFB8860B)
    val goldLight = if (isDark) Color(0xFFFFDF88) else Color(0xFFD4AF37)
    val goldHairline = if (isDark) Color(0x35E5C07B) else Color(0x30B8860B)

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val center = Offset(w / 2f, h / 2f)
            val ringRadius = (w.coerceAtMost(h) / 2f) - 3.dp.toPx()

            // 1. Soft breathing radial aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        goldColor.copy(alpha = 0.18f * haloPulse),
                        Color.Transparent
                    ),
                    center = center,
                    radius = ringRadius * 1.15f
                ),
                radius = ringRadius * 1.15f,
                center = center
            )

            // 2. Rotating orbital hairline ring
            rotate(orbitAngle, pivot = center) {
                drawCircle(
                    color = goldHairline,
                    radius = ringRadius,
                    center = center,
                    style = Stroke(width = 0.9.dp.toPx())
                )

                // 4 Cardinal diamond stars
                for (i in 0 until 4) {
                    val angleRad = Math.toRadians((i * 90.0)).toFloat()
                    val starCenter = Offset(
                        center.x + ringRadius * cos(angleRad),
                        center.y + ringRadius * sin(angleRad)
                    )
                    drawCardinalDiamond(
                        center = starCenter,
                        size = 2.4.dp.toPx(),
                        color = goldLight.copy(alpha = 0.85f * haloPulse)
                    )
                }

                // 8 Micro notch ticks
                for (i in 0 until 8) {
                    val angleRad = Math.toRadians((i * 45.0 + 22.5)).toFloat()
                    val tickLen = 2.dp.toPx()
                    drawLine(
                        color = goldHairline,
                        start = Offset(
                            center.x + (ringRadius - tickLen) * cos(angleRad),
                            center.y + (ringRadius - tickLen) * sin(angleRad)
                        ),
                        end = Offset(
                            center.x + ringRadius * cos(angleRad),
                            center.y + ringRadius * sin(angleRad)
                        ),
                        strokeWidth = 0.8.dp.toPx()
                    )
                }
            }
        }

        // Inner avatar content
        content()
    }
}


