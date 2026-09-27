package com.orbitara.astrology.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.R
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.OrbitaraTheme
import kotlinx.coroutines.delay

private val thinkingPhrases = listOf(
    "Reading your chart\u2026",
    "Looking into your chart with soft eyes\u2026",
    "Noticing the patterns you keep repeating\u2026",
    "Connecting the dots of who you are\u2026",
    "Ah\u2026 there\u2019s a whole story here\u2026",
    "One sec, checking your transits\u2026",
    "Pulling up the details\u2026",
)

/**
 * Minimal thinking indicator with cycling text and a subtle pen-stroke
 * underline that extends and retracts. Feels editorial and human.
 * No dots, no bubbles, no scale effects.
 */
@Composable
fun CosmicThinkingIndicator(modifier: Modifier = Modifier) {
    var phraseIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(2800)
            phraseIndex = (phraseIndex + 1) % thinkingPhrases.size
        }
    }

    // Simple fade entrance
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, tween(400, easing = FastOutSlowInEasing))
    }

    // Pen stroke line that extends and retracts slowly
    val lineTransition = rememberInfiniteTransition(label = "penLine")
    val lineFraction by lineTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "lineWidth"
    )

    val lineColor = OrbitaraTheme.colors.accentGold.copy(alpha = 0.35f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = entrance.value.coerceIn(0f, 1f) },
    ) {
        AnimatedContent(
            targetState = phraseIndex,
            transitionSpec = {
                fadeIn(tween(350)) togetherWith fadeOut(tween(250))
            },
            label = "thinkingPhrase"
        ) { index ->
            Text(
                text = thinkingPhrases[index],
                style = MaterialTheme.typography.bodySmall,
                color = LabelSecondary,
                fontSize = 14.sp,
                letterSpacing = 0.15.sp,
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Subtle extending pen line — like a hand drawing a mark
        Canvas(
            modifier = Modifier
                .fillMaxWidth(0.35f)
                .height(1.5.dp)
        ) {
            val lineEnd = size.width * lineFraction
            drawLine(
                color = lineColor,
                start = Offset(0f, size.height / 2f),
                end = Offset(lineEnd, size.height / 2f),
                strokeWidth = size.height,
                cap = StrokeCap.Round
            )
        }
    }
}

/**
 * A rotating moon loader used for screen transitions and app initialization.
 */
@Composable
fun CosmicEarthLoader(
    modifier: Modifier = Modifier,
    label: String = "Loading your chart\u2026"
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AuthenticMoonLoader(size = 88.dp)
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = LabelSecondary,
            letterSpacing = 0.5.sp
        )
    }
}

@Composable
fun AuthenticMoonLoader(size: Dp = 40.dp) {
    val infiniteTransition = rememberInfiniteTransition(label = "moonRotation")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "moonRotationAnim"
    )

    Image(
        painter = painterResource(id = R.drawable.planet_moon),
        contentDescription = "Loading...",
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .rotate(rotation),
        colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    )
}
