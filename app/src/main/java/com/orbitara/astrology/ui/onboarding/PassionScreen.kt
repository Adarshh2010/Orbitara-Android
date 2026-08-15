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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.zodiacSigns
import com.orbitara.astrology.ui.components.ZodiacWheel
import com.orbitara.astrology.data.ZodiacSign
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.LiquidGlassCard
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.ui.components.StarfieldBackground
import kotlinx.coroutines.delay

@Composable
fun PassionScreen(
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showTitle by remember { mutableStateOf(false) }
    var showGrid by remember { mutableStateOf(false) }
    var showQuote by remember { mutableStateOf(false) }
    var showButton by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(200)
        showTitle = true
        delay(300)
        showGrid = true
        delay(800)
        showQuote = true
        delay(300)
        showButton = true
    }

    Box(modifier = modifier.fillMaxSize()) {
        StarfieldBackground()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            // Scrollable content area
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                Spacer(modifier = Modifier.height(72.dp))

                // Header
                AnimatedVisibility(
                    visible = showTitle,
                    enter = fadeIn(tween(600)) + slideInVertically(
                        initialOffsetY = { -it / 4 },
                        animationSpec = tween(600, easing = FastOutSlowInEasing),
                    ),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Your Stars Know\nYour True Calling",
                            style = MaterialTheme.typography.displaySmall,
                            color = LabelPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Every sign carries unique cosmic talents",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LabelSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Interactive Zodiac Wheel
                AnimatedVisibility(
                    visible = showGrid,
                    enter = fadeIn(tween(600)),
                ) {
                    var selectedSign by remember { mutableStateOf<ZodiacSign?>(null) }
                    
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ZodiacWheel(
                            onSignSelected = { selectedSign = it },
                            modifier = Modifier.padding(vertical = 16.dp)
                        )
                        
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Quote
                AnimatedVisibility(
                    visible = showQuote,
                    enter = fadeIn(tween(400)),
                ) {
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 12.dp,
                    ) {
                        // Was: "Steve Jobs, Oprah, Einstein — all aligned their life's work with
                        // their cosmic strengths."
                        //
                        // Three real, named, identifiable people asserted to have organised their
                        // careers around astrology. None of them are on record doing so, and
                        // Einstein is the subject of a long-running fabricated pro-astrology quote
                        // that this sentence echoes. Using a real person's name to endorse a
                        // product they have no association with is a misrepresentation whether or
                        // not they are alive to object, and this sits four screens before a price.
                        //
                        // Replaced with a statement about what the app computes. Deliberately not
                        // "what you choose here shapes your readings" — this screen's zodiac wheel
                        // is exploratory and stores nothing (`selectedSign` never leaves local
                        // state; `coreFocus` is collected by CosmicFocusScreen), so that would
                        // have swapped one false claim for another.
                        Text(
                            text = "Your sun sign is the surface. Orbitara reads your ascendant, " +
                                "your moon and all twelve houses — which is where the specifics are.",
                            style = MaterialTheme.typography.bodySmall,
                            color = LabelSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            // CTA — fixed at bottom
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
