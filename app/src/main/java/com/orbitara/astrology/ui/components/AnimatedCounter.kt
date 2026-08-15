package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.orbitara.astrology.theme.StardustGold
import com.orbitara.astrology.theme.tabular

@Composable
fun AnimatedCounter(
    targetValue: Int,
    suffix: String = "",
    prefix: String = "",
    modifier: Modifier = Modifier,
    color: Color = StardustGold,
    durationMs: Int = 2000,
    isVisible: Boolean = true,
) {
    val animatedValue by animateIntAsState(
        targetValue = if (isVisible) targetValue else 0,
        animationSpec = tween(
            durationMillis = durationMs,
            easing = FastOutSlowInEasing,
        ),
        label = "counter",
    )

    Text(
        text = "$prefix$animatedValue$suffix",
        // Tabular figures. Inter's default digits are proportionally spaced, so "1" is
        // narrower than "8" — and this Text changes its digits up to sixty times a second
        // for two seconds. With proportional figures the string's width changes on almost
        // every frame, so the number visibly shudders and anything laid out beside it slides
        // back and forth. tnum gives every digit the same advance width, so only the glyphs
        // change and the counter counts in place.
        style = MaterialTheme.typography.displayMedium.tabular(),
        fontWeight = FontWeight.Bold,
        color = color,
        textAlign = TextAlign.Center,
        modifier = modifier,
    )
}

@Composable
fun AnimatedFloatCounter(
    targetValue: Float,
    suffix: String = "",
    prefix: String = "",
    modifier: Modifier = Modifier,
    color: Color = StardustGold,
    durationMs: Int = 2000,
    isVisible: Boolean = true,
) {
    val animatedValue by animateFloatAsState(
        targetValue = if (isVisible) targetValue else 0f,
        animationSpec = tween(
            durationMillis = durationMs,
            easing = FastOutSlowInEasing,
        ),
        label = "float_counter",
    )

    Text(
        text = "$prefix${"%.1f".format(animatedValue)}$suffix",
        // Same reason as above, and more acute here: a decimal point plus a fractional digit
        // means the integer part shifts sideways every time the tenths tick over.
        style = MaterialTheme.typography.displayMedium.tabular(),
        fontWeight = FontWeight.Bold,
        color = color,
        textAlign = TextAlign.Center,
        modifier = modifier,
    )
}
