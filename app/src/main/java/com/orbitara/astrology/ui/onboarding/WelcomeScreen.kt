package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Color
import com.orbitara.astrology.R
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.GoldenButton
import kotlinx.coroutines.delay

@Composable
fun WelcomeScreen(
    onNext: () -> Unit,
    onLoginClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showLogo by remember { mutableStateOf(false) }
    var showTitle by remember { mutableStateOf(false) }
    var showSubtitle by remember { mutableStateOf(false) }
    var showButton by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(150)
        showLogo = true
        delay(350)
        showTitle = true
        delay(300)
        showSubtitle = true
        delay(220)
        showButton = true
    }

    Box(modifier = modifier.fillMaxSize().background(SystemDarkBackground)) {
        // Alive Ambient Celestial Orbit System Ground (120 FPS single-pass starfield & slow planets)
        com.orbitara.astrology.ui.components.CelestialOrbitSystem(
            modifier = Modifier.fillMaxSize(),
            intensity = 0.88f
        )

        // Dark gradient overlay to ensure text legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        colors = listOf(
                            SystemBlack.copy(alpha = 0.25f),
                            SystemBlack.copy(alpha = 0.70f),
                            SystemBlack.copy(alpha = 0.95f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(36.dp))

            // Premium Editorial Logo Block
            AnimatedVisibility(
                visible = showLogo,
                enter = fadeIn(tween(800)) + slideInVertically(
                    initialOffsetY = { 30 },
                    animationSpec = tween(800, easing = FastOutSlowInEasing),
                ),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    com.orbitara.astrology.ui.components.CelestialMoonPlanetsVisual(
                        size = 132.dp,
                        isDark = true,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    Text(
                        text = "Orbitara",
                        style = androidx.compose.ui.text.TextStyle(
                            fontFamily = OrbitaraSerifFamily,
                            fontSize = 38.sp,
                            fontWeight = FontWeight.Normal,
                            letterSpacing = 1.2.sp,
                            color = AccentIvory
                        ),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.semantics {
                            contentDescription = "Orbitara"
                        },
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(64.dp)
                                .height(1.2.dp)
                                .background(
                                    androidx.compose.ui.graphics.Brush.horizontalGradient(
                                        listOf(
                                            Color.Transparent,
                                            AccentGold,
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(0.9.dp)
                                .background(
                                    androidx.compose.ui.graphics.Brush.horizontalGradient(
                                        listOf(
                                            Color.Transparent,
                                            AccentGold.copy(alpha = 0.7f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(36.dp))

            // Authentic Typography Headers
            AnimatedVisibility(
                visible = showTitle,
                enter = fadeIn(tween(800)) + slideInVertically(
                    initialOffsetY = { 30 },
                    animationSpec = tween(800, easing = FastOutSlowInEasing),
                ),
            ) {
                Text(
                    text = "The last astrology app\nyou'll ever need.",
                    style = MaterialTheme.typography.serifDisplayMedium,
                    color = LabelPrimary,
                    textAlign = TextAlign.Center,
                    lineHeight = 42.sp,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            AnimatedVisibility(
                visible = showSubtitle,
                enter = fadeIn(tween(800)),
            ) {
                Text(
                    text = "Your definitive celestial super-app. High-precision birth charts, real-time planetary transits, synastry, and live consultations — unified.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LabelSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 22.sp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            Spacer(modifier = Modifier.height(48.dp))

            // CTA Block
            AnimatedVisibility(
                visible = showButton,
                enter = fadeIn(tween(600)),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth(0.92f)
                ) {
                    GoldenButton(
                        text = "Begin your blueprint →",
                        onClick = onNext,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Takes 60 seconds · NASA JPL & Swiss Ephemeris Precision",
                        style = MaterialTheme.typography.labelSmall,
                        color = LabelTertiary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    androidx.compose.material3.TextButton(onClick = onLoginClick) {
                        Text(
                            text = "Already have an account? Log in",
                            style = MaterialTheme.typography.labelLarge,
                            color = LabelSecondary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(36.dp))
        }
    }
}
