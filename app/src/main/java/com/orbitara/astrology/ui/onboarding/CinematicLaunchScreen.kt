package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import kotlinx.coroutines.delay

/**
 * An haute-couture editorial launch entrance inspired by classical astronomy
 * and quiet luxury.
 *
 * Choreography:
 * 1. The editorial title "Orbitara" glides upward with luminous opacity.
 * 2. Two delicate golden hairline strokes glide in from opposite sides and join
 *    seamlessly at the center beneath the title.
 * 3. The poetic manifesto "The sky above your first breath." softly reveals.
 * 4. The scene holds with serene starlight aura, then dissolves smoothly.
 */
@Composable
fun CinematicLaunchScreen(
    onIntroComplete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var animationStage by remember { mutableIntStateOf(1) }
    var isFadingOut by remember { mutableStateOf(false) }

    // Phase 1: Name emergence (0ms -> 700ms)
    val titleProgress by animateFloatAsState(
        targetValue = if (animationStage >= 1) 1f else 0f,
        animationSpec = tween(durationMillis = 700, easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)),
        label = "titleProgress"
    )

    // Phase 2: Dual hairlines gliding in and joining at center (250ms -> 750ms)
    val lineProgress by animateFloatAsState(
        targetValue = if (animationStage >= 2) 1f else 0f,
        animationSpec = tween(durationMillis = 500, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)),
        label = "lineProgress"
    )

    // Phase 3: Manifesto subtitle revealing below joined lines (500ms -> 1050ms)
    val subtitleProgress by animateFloatAsState(
        targetValue = if (animationStage >= 3) 1f else 0f,
        animationSpec = tween(durationMillis = 550, easing = LinearOutSlowInEasing),
        label = "subtitleProgress"
    )

    // Phase 4: Final seamless crossfade out
    val exitAlpha by animateFloatAsState(
        targetValue = if (isFadingOut) 1f else 0f,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "exitAlpha"
    )

    LaunchedEffect(Unit) {
        delay(250)
        animationStage = 2 // Two lines join below it

        delay(250)
        animationStage = 3 // Subtitle illuminates

        // Hold the tranquil luxury moment
        delay(1100)

        isFadingOut = true
        delay(400)
        onIntroComplete()
    }

    val isDark = OrbitaraTheme.colors.isDark
    val bgCanvas = if (isDark) Color(0xFF0B0B10) else Color(0xFFFAF7F2)
    val textColor = if (isDark) Color(0xFFF5EFE6) else Color(0xFF1C1917)
    val goldAccent = if (isDark) Color(0xFFC8A96E) else Color(0xFF9A7B38)
    val subtitleColor = if (isDark) Color(0xFF9E9EA8) else Color(0xFF57534E)

    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onIntroComplete() }
            .graphicsLayer { alpha = (1f - exitAlpha).coerceIn(0f, 1f) }
            .background(bgCanvas)
    ) {
        // Subtle ambient cosmic background with deep starlight gradient
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        goldAccent.copy(alpha = if (isDark) 0.08f else 0.04f),
                        goldAccent.copy(alpha = if (isDark) 0.02f else 0.01f),
                        Color.Transparent
                    ),
                    center = Offset(size.width / 2f, size.height * 0.45f),
                    radius = size.maxDimension * 0.65f
                )
            )
        }

        // Foreground Editorial Choreography
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // ── 0. Luminous Moon & Orbiting Planets Illustration ──
            Box(
                modifier = Modifier.graphicsLayer {
                    alpha = titleProgress
                    translationY = (1f - titleProgress) * 16.dp.toPx()
                    scaleX = 0.94f + (0.06f * titleProgress)
                    scaleY = 0.94f + (0.06f * titleProgress)
                }
            ) {
                com.orbitara.astrology.ui.components.CelestialMoonPlanetsVisual(
                    size = 140.dp,
                    isDark = isDark,
                    animated = true
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // ── 1. The Name: Comes in motionfully ──
            Text(
                text = "Orbitara",
                style = androidx.compose.ui.text.TextStyle(
                    fontFamily = OrbitaraSerifFamily,
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 1.6.sp,
                    color = textColor
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    alpha = titleProgress
                    translationY = (1f - titleProgress) * 16.dp.toPx()
                    scaleX = 0.96f + (0.04f * titleProgress)
                    scaleY = 0.96f + (0.04f * titleProgress)
                }
            )

            Spacer(modifier = Modifier.height(18.dp))

            // ── 2. The Two Luxury Lines Below ──
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Primary Line (72dp)
                Box(
                    modifier = Modifier
                        .height(1.2.dp)
                        .width(72.dp * lineProgress)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    goldAccent.copy(alpha = 0.1f),
                                    goldAccent.copy(alpha = 0.9f),
                                    goldAccent.copy(alpha = 0.1f)
                                )
                            )
                        )
                )
                // Secondary Line (40dp)
                Box(
                    modifier = Modifier
                        .height(0.9.dp)
                        .width(40.dp * lineProgress)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    goldAccent.copy(alpha = 0.05f),
                                    goldAccent.copy(alpha = 0.65f),
                                    goldAccent.copy(alpha = 0.05f)
                                )
                            )
                        )
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // ── 3. Poetic Manifesto: Illuminates once lines join ──
            Text(
                text = "The sky above your first breath.",
                style = androidx.compose.ui.text.TextStyle(
                    fontFamily = OrbitaraSerifFamily,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 0.6.sp,
                    lineHeight = 24.sp,
                    color = subtitleColor
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    alpha = subtitleProgress
                    translationY = (1f - subtitleProgress) * 10.dp.toPx()
                }
            )
        }
    }
}
