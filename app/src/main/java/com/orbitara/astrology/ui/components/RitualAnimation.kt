package com.orbitara.astrology.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun RitualAnimation(
    signName: String,
    onCompleted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var stepIndex by remember { mutableIntStateOf(0) }
    val steps = listOf(
        "Aligning planetary positions",
        "Cross-referencing $signName transits",
        "Reading Nakshatra influence",
        "Preparing your guidance"
    )

    // Infinite orbit rotation
    val infiniteTransition = rememberInfiniteTransition(label = "orbit")

    val orbit1Angle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orbit1",
    )
    val orbit2Angle by infiniteTransition.animateFloat(
        initialValue = 120f,
        targetValue = 480f,
        animationSpec = infiniteRepeatable(
            animation = tween(8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orbit2",
    )
    val orbit3Angle by infiniteTransition.animateFloat(
        initialValue = 240f,
        targetValue = 600f,
        animationSpec = infiniteRepeatable(
            animation = tween(4500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orbit3",
    )

    // Center pulse
    val centerPulse by infiniteTransition.animateFloat(
        initialValue = 0.6f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )

    // Step progression
    LaunchedEffect(Unit) {
        for (i in steps.indices) {
            stepIndex = i
            delay(2000)
        }
        onCompleted()
    }

    // Progress animation
    val progress by animateFloatAsState(
        targetValue = (stepIndex + 1f) / steps.size,
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "progress",
    )

    val planetColors = listOf(
        Color(0xFFF5E6D3), // Warm ivory — Venus
        Color(0xFF6E8EF0), // Celestial blue — Neptune
        Color(0xFF30D158), // Green — Earth
    )

    val orbitRadii = listOf(0.28f, 0.38f, 0.48f)
    val planetSizes = listOf(5f, 4f, 3.5f)
    val orbitAngles = listOf(orbit1Angle, orbit2Angle, orbit3Angle)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardBackground)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Sacred Celestial Invocation Portal
            Box(
                modifier = Modifier.size(160.dp),
                contentAlignment = Alignment.Center,
            ) {
                CosmicPortalMandala(size = 150.dp)
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Title
            Text(
                text = "Consulting the Cosmos",
                style = MaterialTheme.typography.titleMedium,
                color = LabelPrimary,
                fontWeight = FontWeight.SemiBold,
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Current step text — clean, no symbols
            AnimatedContent(
                targetState = stepIndex,
                transitionSpec = {
                    (fadeIn(tween(250)) + slideInVertically { it / 3 }) togetherWith
                            (fadeOut(tween(150)) + slideOutVertically { -it / 3 })
                },
                label = "step_text",
            ) { currentStep ->
                Text(
                    text = steps.getOrElse(currentStep) { "" },
                    style = MaterialTheme.typography.bodySmall,
                    color = LabelTertiary,
                    fontSize = 12.sp,
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Thin progress bar
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.6f)
                    .height(2.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(SeparatorColor.copy(alpha = 0.2f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fraction = progress)
                        .clip(RoundedCornerShape(1.dp))
                        .background(AccentIvory),
                )
            }
        }
    }
}
