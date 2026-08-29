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
import com.orbitara.astrology.R
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.ui.components.StarfieldBackground
import com.orbitara.astrology.ui.components.VideoBackground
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
        VideoBackground(
            rawResId = CosmicVideo.EARTH_GLOBE,
            modifier = Modifier.fillMaxSize(),
            overlayColor = CosmicVideo.EARTH_GLOBE_SCRIM
        )
        StarfieldBackground()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp)
                .statusBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.weight(0.25f))

            // Premium iOS style Logo Block
            AnimatedVisibility(
                visible = showLogo,
                enter = fadeIn(tween(800)) + slideInVertically(
                    initialOffsetY = { 40 },
                    animationSpec = tween(800, easing = FastOutSlowInEasing),
                ),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(contentAlignment = Alignment.Center) {
                        com.orbitara.astrology.ui.components.LivingCosmicAura(
                            auraSize = 160.dp,
                            primaryColor = AccentGold,
                            secondaryColor = AccentPurple,
                            cycleDurationMs = 7000
                        )
                        Image(
                            painter = painterResource(id = R.drawable.ic_splash_mark),
                            contentDescription = null,
                            modifier = Modifier.size(96.dp),
                            contentScale = ContentScale.Fit,
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "ORBITARA",
                        style = OrbitaraWordmark,
                        color = AccentIvory,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.semantics {
                            contentDescription = "Orbitara"
                        },
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    // Subtle precision trust badge
                    Box(
                        modifier = Modifier
                            .background(
                                color = SystemDarkElevated.copy(alpha = 0.7f),
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(CosmicRadius.Full.dp)
                            )
                            .border(
                                0.5.dp,
                                GlassThin,
                                androidx.compose.foundation.shape.RoundedCornerShape(CosmicRadius.Full.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "NASA JPL EPHEMERIS PRECISION · VEDIC SYNTHESIS",
                            style = com.orbitara.astrology.theme.OrbitaraEyebrow,
                            color = AccentGold,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(40.dp))

            // Premium Typography Headers
            AnimatedVisibility(
                visible = showTitle,
                enter = fadeIn(tween(800)) + slideInVertically(
                    initialOffsetY = { 30 },
                    animationSpec = tween(800, easing = FastOutSlowInEasing),
                ),
            ) {
                Text(
                    text = "Your Final\nCosmic Sanctuary",
                    style = MaterialTheme.typography.serifDisplayMedium,
                    color = LabelPrimary,
                    textAlign = TextAlign.Center,
                    lineHeight = 38.sp,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            AnimatedVisibility(
                visible = showSubtitle,
                enter = fadeIn(tween(800)),
            ) {
                Text(
                    text = "The definitive celestial super-app. High-precision mathematical calculations, 24/7 contextual oracle, and living transits unified in one compass.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LabelSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 22.sp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            Spacer(modifier = Modifier.weight(0.4f))

            // CTA Block
            AnimatedVisibility(
                visible = showButton,
                enter = fadeIn(tween(600)),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth(0.9f)
                ) {
                    com.orbitara.astrology.ui.components.SwipeToUnlockSlider(
                        text = "Swipe to Begin",
                        onUnlock = onNext,
                    )
                    Spacer(modifier = Modifier.height(20.dp))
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

            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}
