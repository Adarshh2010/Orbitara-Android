package com.orbitara.astrology.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import com.orbitara.astrology.R
import com.orbitara.astrology.theme.LabelSecondary
import kotlinx.coroutines.delay

private val thinkingPhrases = listOf(
    "Looking into your chart with soft eyes...",
    "Consulting the stars...",
    "Noticing the patterns you keep repeating...",
    "Ah... there's a whole story here...",
    "Gathering the stars you were born under...",
    "Connecting the dots of who you are...",
)

/**
 * A highly-premium compressed vector loading animation (Lottie).
 * Delivers hyper-complex After Effects quality in a tiny JSON format.
 * Cycles through multiple cosmic phrases every 1200ms for a calm, considered rhythm.
 */
@Composable
fun CosmicThinkingIndicator(modifier: Modifier = Modifier) {
    var phraseIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1200)
            phraseIndex = (phraseIndex + 1) % thinkingPhrases.size
        }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedContent(
            targetState = phraseIndex,
            transitionSpec = {
                (fadeIn(tween(200)) + slideInVertically(tween(200)) { -it / 2 })
                    .togetherWith(fadeOut(tween(150)) + slideOutVertically(tween(150)) { it / 2 })
            },
            label = "thinkingPhrase"
        ) { index ->
            Text(
                text = thinkingPhrases[index],
                style = MaterialTheme.typography.bodySmall,
                color = LabelSecondary,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))

        AuthenticMoonLoader(size = 20.dp)
    }
}

/**
 * A rotating celestial Earth & orbit loader used for screen transitions and app initialization.
 */
@Composable
fun CosmicEarthLoader(
    modifier: Modifier = Modifier,
    label: String = "Aligning celestial coordinates\u2026"
) {
    androidx.compose.foundation.layout.Column(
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
fun AuthenticMoonLoader(size: androidx.compose.ui.unit.Dp = 40.dp) {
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
        painter = painterResource(id = R.drawable.real_moon_hd),
        contentDescription = "Loading...",
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .rotate(rotation),
        colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    )
}
