package com.orbitara.astrology.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieComposition
import com.orbitara.astrology.R
import com.orbitara.astrology.theme.LabelSecondary

/**
 * A highly-premium compressed vector loading animation (Lottie).
 * Delivers hyper-complex After Effects quality in a tiny JSON format.
 */
@Composable
fun CosmicThinkingIndicator(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Reading your chart",
            style = MaterialTheme.typography.bodySmall,
            color = LabelSecondary,
        )
        Spacer(modifier = Modifier.width(10.dp))
        
        val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.loading))
        LottieAnimation(
            composition = composition,
            iterations = LottieConstants.IterateForever,
            modifier = Modifier.size(24.dp)
        )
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
        val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.loading))
        LottieAnimation(
            composition = composition,
            iterations = LottieConstants.IterateForever,
            modifier = Modifier.size(90.dp)
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = LabelSecondary,
            letterSpacing = 0.5.sp
        )
    }
}
