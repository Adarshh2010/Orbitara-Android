package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.R
import com.orbitara.astrology.theme.CinzelFamily
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.ui.premium.design.PaywallPalette
import com.orbitara.astrology.ui.premium.design.TermsAndPrivacySheet
import com.orbitara.astrology.utils.LocalMotionPreferences

/**
 * The first screen: one picture, one line, one button.
 *
 * The picture is the Flammarion engraving (1888): a traveller who has walked to the edge of the
 * world pushes his head through the sky to see the machinery behind it. That is the app's whole
 * promise, astrology that shows its work, in an image people recognise from old books, drawn in
 * the same engraved line as every sky in the app (sepia on the day page, ivory on the night).
 * It drifts very slowly, the way a sky does. Below it: the name, the line, the terms, and the two
 * ways in.
 */
@Composable
fun WelcomeScreen(
    onNext: () -> Unit,
    onLoginClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val palette = OrbitaraTheme.colors
    val c = rememberTodayColors()
    val reduceMotion = LocalMotionPreferences.current.reduceMotion
    var showTerms by remember { mutableStateOf(false) }

    val enter = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduceMotion) enter.animateTo(1f, tween(1400, easing = FastOutSlowInEasing)) }
    val drift by if (reduceMotion) remember { mutableFloatStateOf(0f) } else rememberInfiniteTransition(label = "welcome_drift").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(24_000, easing = LinearEasing), RepeatMode.Reverse),
        label = "welcome_drift_phase",
    )

    Box(modifier.fillMaxSize().background(palette.canvas)) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            // ── The engraving ──
            Box(Modifier.fillMaxWidth().weight(1f).clipToBounds()) {
                Image(
                    painter = painterResource(R.drawable.welcome_flammarion),
                    contentDescription = "An old engraving of a traveller looking through the edge of the sky at the stars behind it",
                    contentScale = ContentScale.Crop,
                    // Anchored low and left: the traveller looking through the sky is the picture.
                    alignment = androidx.compose.ui.BiasAlignment(-0.75f, 0.55f),
                    colorFilter = ColorFilter.tint(c.ink.copy(alpha = if (c.isDark) 0.82f else 0.92f)),
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = enter.value
                            val s = 1.04f + 0.03f * drift
                            scaleX = s; scaleY = s
                            translationY = (1f - enter.value) * 24f
                        },
                )
            }

            // ── The name and the line ──
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp).graphicsLayer { alpha = enter.value },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(R.drawable.orbitara_logo_white),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(c.ink),
                        modifier = Modifier.heightIn(max = 34.dp).padding(end = 10.dp),
                    )
                    Text(
                        "ORBITARA",
                        style = TextStyle(fontFamily = CinzelFamily, fontSize = 30.sp, letterSpacing = 6.sp),
                        color = c.ink,
                        modifier = Modifier.semantics { contentDescription = "Orbitara" },
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Astrology that shows its work.",
                    style = OrbitaraRitual.copy(fontSize = 22.sp, lineHeight = 28.sp),
                    color = c.inkSecondary,
                    textAlign = TextAlign.Center,
                )
            }

            // ── The way in ──
            Column(
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp)
                    .padding(top = 22.dp, bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val legal = buildAnnotatedString {
                    append("By tapping Create account or Sign in, you agree to our ")
                    pushStringAnnotation("terms", "terms")
                    withStyle(SpanStyle(textDecoration = TextDecoration.Underline, fontWeight = FontWeight.Medium)) { append("Terms of Service") }
                    pop()
                    append(" and ")
                    pushStringAnnotation("terms", "privacy")
                    withStyle(SpanStyle(textDecoration = TextDecoration.Underline, fontWeight = FontWeight.Medium)) { append("Privacy Policy") }
                    pop()
                    append(".")
                }
                @Suppress("DEPRECATION")
                ClickableText(
                    text = legal,
                    style = TodayBody.copy(fontSize = 12.5.sp, lineHeight = 18.sp, color = c.inkMuted, textAlign = TextAlign.Center),
                    onClick = { offset ->
                        if (legal.getStringAnnotations("terms", offset, offset).isNotEmpty()) showTerms = true
                    },
                )
                Spacer(Modifier.height(16.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(CircleShape)
                        .background(c.primaryFill)
                        .pressable(onClick = onNext),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Create account", style = TodayBody.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold), color = c.primaryInk)
                }
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp).pressable(onClick = onLoginClick),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Sign in", style = TodayBody.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium), color = c.ink)
                }
            }
        }
    }
    if (showTerms) TermsAndPrivacySheet(palette = PaywallPalette.Chart, onDismiss = { showTerms = false })
}
