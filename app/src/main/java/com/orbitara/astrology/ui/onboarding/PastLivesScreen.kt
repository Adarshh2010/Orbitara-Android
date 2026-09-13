package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.LiquidGlassCard
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.ui.components.StarfieldBackground
import com.orbitara.astrology.ui.components.CelestialKarmicWheelVisual
import kotlinx.coroutines.delay

@Composable
fun PastLivesScreen(
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showTitle by remember { mutableStateOf(false) }
    var showCards by remember { mutableStateOf(false) }
    var showButton by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(200)
        showTitle = true
        delay(300)
        showCards = true
        delay(600)
        showButton = true
    }

    val pastLiveInsights = listOf(
        Pair(
            "Your Blueprint Across Time",
            "Your birth chart reflects a cosmic story that spans across lifetimes, not just this one."
        ),
        Pair(
            "Echoes of Past Lives",
            "The talents you have, the fears you carry, the people you're drawn to — patterns that repeat through lives."
        ),
        Pair(
            "Your Karmic Map",
            "Vedic astrology maps karmic patterns, revealing lessons your soul chose to complete this time."
        ),
    )

    Box(modifier = modifier.fillMaxSize()) {
        StarfieldBackground()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            Spacer(modifier = Modifier.height(24.dp))

            AnimatedVisibility(
                visible = showTitle,
                enter = fadeIn(tween(600)) + slideInVertically(
                    initialOffsetY = { it / 4 },
                    animationSpec = tween(600, easing = FastOutSlowInEasing),
                ),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    // Alive Karmic Wheel & Rebirth Cycle Illustration
                    CelestialKarmicWheelVisual(
                        size = 126.dp,
                        modifier = Modifier.padding(bottom = 14.dp)
                    )

                    Text(
                        text = "Your Soul's\nAncient Journey",
                        style = MaterialTheme.typography.displaySmall,
                        color = LabelPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Connected through lifetimes",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LabelSecondary,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Insight cards
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                pastLiveInsights.forEachIndexed { index, (title, description) ->
                    AnimatedVisibility(
                        visible = showCards,
                        enter = fadeIn(
                            tween(400, delayMillis = index * 200),
                        ) + slideInVertically(
                            initialOffsetY = { it / 3 },
                            animationSpec = tween(400, delayMillis = index * 200),
                        ),
                    ) {
                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                color = LabelPrimary,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = LabelSecondary,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            // CTA
            AnimatedVisibility(
                visible = showButton,
                enter = fadeIn(tween(400)) + slideInVertically(
                    initialOffsetY = { it / 2 },
                    animationSpec = tween(400),
                ),
            ) {
                Column {
                    GoldenButton(
                        text = "Continue",
                        onClick = onNext,
                    )
                    Spacer(modifier = Modifier.height(32.dp))
                }
            }
        }
    }
}
