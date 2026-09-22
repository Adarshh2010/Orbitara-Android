package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.R
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.CelestialOrbitSystem
import com.orbitara.astrology.ui.components.CelestialThemeSwitch
import com.orbitara.astrology.ui.components.SwipeToUnlockSlider
import kotlinx.coroutines.delay

/**
 * The Flagship Orbitara Opening & Welcome Screen.
 *
 * Restored features:
 * 1. Interactive Celestial Day/Night Theme Switch toggle directly on the opening screen.
 * 2. Authentic, animated real HD moon (R.drawable.real_moon_hd) with luminous starlight halo & floating motion.
 * 3. Editorial typography, brand mark, and dual gold joined hairlines.
 * 4. Value proposition pillars highlighting Tarot, Palmistry, Compatibility, Birth Chart & Daily Horoscope.
 * 5. Apple-grade "Slide to Begin" swipe-to-unlock signup slider.
 */
@Composable
fun WelcomeScreen(
    onNext: () -> Unit,
    onLoginClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isDark = OrbitaraTheme.colors.isDark
    val palette = OrbitaraTheme.colors
    val goldAccent = palette.accentGold

    var showContent by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(100)
        showContent = true
    }

    // Dynamic Moon Floating & Breathing Animations
    val infiniteTransition = rememberInfiniteTransition(label = "moonAtmosphere")
    val floatY by infiniteTransition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(3800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "moonFloatY"
    )
    val floatRot by infiniteTransition.animateFloat(
        initialValue = -2.5f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(5500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "moonFloatRot"
    )
    val auraScale by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "moonAuraScale"
    )

    val bgCanvas = if (isDark) SystemDarkBackground else Color(0xFFF9F7F2)
    val textColor = if (isDark) AccentIvory else Color(0xFF1D1B20)
    val subtitleColor = if (isDark) LabelSecondary else Color(0xFF5A5862)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgCanvas)
    ) {
        // Celestial Starfield & Orbit Ground (Active in dark mode)
        if (isDark) {
            CelestialOrbitSystem(
                modifier = Modifier.fillMaxSize(),
                intensity = 0.82f
            )
        }

        // Atmospheric vignette gradient
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = if (isDark) {
                            listOf(
                                SystemBlack.copy(alpha = 0.35f),
                                SystemBlack.copy(alpha = 0.65f),
                                SystemBlack.copy(alpha = 0.95f)
                            )
                        } else {
                            listOf(
                                Color(0xFFFAF8F5).copy(alpha = 0.15f),
                                Color(0xFFF4EDE2).copy(alpha = 0.50f),
                                Color(0xFFECE4D6).copy(alpha = 0.85f)
                            )
                        }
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
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // ── Top Bar: Day / Night Theme Changing Toggle ──
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 4.dp)
            ) {
                CelestialThemeSwitch(
                    isDark = isDark,
                    onToggle = { newIsDark ->
                        val targetMode = if (newIsDark) ThemeMode.CELESTIAL_OBSIDIAN else ThemeMode.SOLAR_PARCHMENT
                        ThemePreferences.setThemeMode(context, targetMode)
                    },
                    showLabel = true,
                    showReflection = true,
                    width = 200.dp,
                    height = 62.dp
                )
            }

            // ── Center Block: Real Animated Moon + Typography + Value Pillars ──
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            ) {
                // Real Moon Animated Visual with Radiant Atmospheric Aura
                Box(
                    modifier = Modifier
                        .size(150.dp)
                        .padding(bottom = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Radiant Moon Starlight Halo
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val haloRadius = (size.minDimension / 2f) * auraScale
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    if (isDark) Color(0xFFE2EDFB).copy(alpha = 0.28f)
                                    else Color(0xFFE5B760).copy(alpha = 0.25f),
                                    if (isDark) Color(0xFFB0C8E8).copy(alpha = 0.08f)
                                    else Color(0xFFD49E35).copy(alpha = 0.06f),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = haloRadius * 1.35f
                            ),
                            radius = haloRadius * 1.35f,
                            center = center
                        )
                    }

                    // Authentic HD Real Moon (Photo-realistic texture with float & tilt)
                    Image(
                        painter = painterResource(id = R.drawable.real_moon_hd),
                        contentDescription = "Cosmic Moon",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(118.dp)
                            .graphicsLayer {
                                translationY = floatY.dp.toPx()
                                rotationZ = floatRot
                            }
                    )
                }

                // Brand Name
                Text(
                    text = "Orbitara",
                    style = androidx.compose.ui.text.TextStyle(
                        fontFamily = OrbitaraSerifFamily,
                        fontSize = 38.sp,
                        fontWeight = FontWeight.Normal,
                        letterSpacing = 1.4.sp,
                        color = textColor
                    ),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics {
                        contentDescription = "Orbitara"
                    }
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Dual Luxury Joined Hairlines
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(64.dp)
                            .height(1.2.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color.Transparent,
                                        goldAccent,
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
                                Brush.horizontalGradient(
                                    listOf(
                                        Color.Transparent,
                                        goldAccent.copy(alpha = 0.7f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Authentic Headline
                Text(
                    text = "The sky knows\nall your secrets",
                    style = MaterialTheme.typography.serifDisplayMedium.copy(
                        fontSize = 32.sp,
                        lineHeight = 38.sp,
                        letterSpacing = (-0.5).sp
                    ),
                    color = textColor,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Editorial Subtitle
                Text(
                    text = "Your definitive celestial companion. High-precision birth charts, daily horoscopes, Vedic wisdom, Tarot, and Palmistry — unified.",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        lineHeight = 21.sp,
                        letterSpacing = 0.2.sp
                    ),
                    color = subtitleColor,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp)
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Featured Capabilities Writing Tags: Tarot, Palmistry, Compatibility, Birth Chart
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    listOf("Birth Chart", "Tarot", "Palmistry", "Compatibility").forEach { label ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .border(
                                    width = 1.dp,
                                    color = if (isDark) goldAccent.copy(alpha = 0.35f) else Color(0x301D1B20),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .background(
                                    if (isDark) Color(0x18FFFFFF) else Color(0x101D1B20)
                                )
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = 0.4.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 10.5.sp
                                ),
                                color = if (isDark) AccentIvory.copy(alpha = 0.9f) else Color(0xFF2C2A30)
                            )
                        }
                    }
                }
            }

            // ── Bottom CTA Block with iOS Slide-to-Unlock Slider ──
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp, top = 8.dp)
            ) {
                SwipeToUnlockSlider(
                    text = "Slide to Begin",
                    onUnlock = onNext,
                    modifier = Modifier.fillMaxWidth(0.94f)
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Takes 60 seconds · NASA JPL & Swiss Ephemeris Precision",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isDark) LabelTertiary else Color(0xFF7A7880),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(12.dp))

                TextButton(onClick = onLoginClick) {
                    Text(
                        text = "Already have an account? Log in",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isDark) LabelSecondary else Color(0xFF4A4850),
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}
