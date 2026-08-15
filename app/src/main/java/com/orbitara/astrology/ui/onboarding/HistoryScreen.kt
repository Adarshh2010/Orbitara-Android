package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.data.astrologyHistory
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.ui.components.StarfieldBackground
import kotlinx.coroutines.delay

@Composable
fun HistoryScreen(
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var visibleItems by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        for (i in 1..astrologyHistory.size) {
            delay(250)
            visibleItems = i
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        StarfieldBackground()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            Spacer(modifier = Modifier.height(72.dp))

            // Header
            Text(
                text = "5,000 Years of\nCosmic Wisdom",
                style = MaterialTheme.typography.displaySmall,
                color = LabelPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "The stars have guided humanity's greatest minds",
                style = MaterialTheme.typography.bodyMedium,
                color = LabelSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Timeline
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                astrologyHistory.forEachIndexed { index, era ->
                    AnimatedVisibility(
                        visible = index < visibleItems,
                        enter = fadeIn(tween(400)) + slideInVertically(
                            initialOffsetY = { it / 4 },
                            animationSpec = tween(400, easing = FastOutSlowInEasing),
                        ),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(CardBackground)
                                .padding(16.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                            ) {
                                // Year as visual anchor instead of emoji
                                Text(
                                    text = era.year,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AccentIvory,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.widthIn(min = 64.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = era.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = LabelPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = era.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = LabelSecondary,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            // CTA
            AnimatedVisibility(
                visible = visibleItems >= astrologyHistory.size,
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
