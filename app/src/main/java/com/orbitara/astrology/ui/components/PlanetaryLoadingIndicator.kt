package com.orbitara.astrology.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.CosmicMotion
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.LabelSecondary
import kotlinx.coroutines.delay

private val calculationPhrases = listOf(
    "Reading your chart\u2026",
    "Computing the current sky\u2026",
    "Comparing today against your placements\u2026",
    "Writing your reading\u2026",
)

@Composable
fun PlanetaryLoadingIndicator(modifier: Modifier = Modifier) {
    var currentIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(2500)
            currentIndex = (currentIndex + 1) % calculationPhrases.size
        }
    }

    val currentPhrase = calculationPhrases[currentIndex]

    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        com.orbitara.astrology.ui.components.ActivityIndicator(
            color = LabelPrimary,
            modifier = Modifier.size(48.dp),
            strokeWidth = 2.dp
        )
        
        Spacer(modifier = Modifier.height(24.dp))

        AnimatedContent(
            targetState = currentPhrase,
            transitionSpec = {
                fadeIn(animationSpec = tween(CosmicMotion.Standard)) togetherWith fadeOut(animationSpec = tween(CosmicMotion.Standard))
            },
            label = "planet_phrase_transition"
        ) { phrase ->
            Text(
                text = phrase,
                style = MaterialTheme.typography.bodyMedium,
                color = LabelSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}
