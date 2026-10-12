package com.orbitara.astrology.ui.premium

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.CinzelFamily
import com.orbitara.astrology.theme.OrbitaraSansFamily
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.ui.premium.design.PaywallPalette
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback

/** The product that was just bought, with the next useful action attached to it. */
sealed interface UnlockedProduct {
    val palette: PaywallPalette
    val eyebrow: String
    val headline: String
    val lines: List<String>
    val primaryAction: String

    data object NatalChart : UnlockedProduct {
        override val palette = PaywallPalette.Chart
        override val eyebrow = "Birth chart report · unlocked"
        override val headline = "Your whole chart\nis open"
        override val lines = listOf("Every planet and all twelve houses, read in full", "Your written reading and print-ready poster as a PDF", "On every device you sign in to")
        override val primaryAction = "See my chart"
    }

    data class Pro(val planTitle: String = "Orbitara Pro") : UnlockedProduct {
        override val palette = PaywallPalette.Pro
        override val eyebrow = "Welcome to ${planTitle.trim().ifBlank { "Orbitara Pro" }}"
        override val headline = "The whole sky\nis open"
        override val lines = listOf(
            "Up to ${SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} personal questions a day, read against your chart",
            "Your whole birth chart: every planet and all twelve houses",
            "Deep Readings, palm reading, three-card tarot and numerology",
            "Every daily reading, planet story and sound tone in full",
            "On every device you sign in to",
        )
        override val primaryAction = "Start asking"
    }

    data object Year2027 : UnlockedProduct {
        override val palette = PaywallPalette.Chart
        override val eyebrow = "Your 2027 · unlocked"
        override val headline = "Your year ahead\nis ready"
        override val lines = listOf("Twelve months read against your own chart", "Best days, care days and what to do with each", "Yours to keep as a PDF")
        override val primaryAction = "Open my 2027"
    }

    data object CompatibilityReport : UnlockedProduct {
        override val palette = PaywallPalette.Relationship
        override val eyebrow = "Compatibility report · unlocked"
        override val headline = "The full report\nis yours"
        override val lines = listOf("Every chapter on the two of you, from both birth dates", "Attraction, talking, friction and repair, the long run", "Yours to reopen and keep as a PDF")
        override val primaryAction = "Open the report"
    }

    data object PartnerChange : UnlockedProduct {
        override val palette = PaywallPalette.Relationship
        override val eyebrow = "Change unlocked"
        override val headline = "You can change\nyour person now"
        override val lines = listOf("One extra change, ready to use", "Their chart and daily readings update when you save")
        override val primaryAction = "Change my person"
    }

    data class Credits(val granted: Int, val balance: Int, val deliveryPending: Boolean = false) : UnlockedProduct {
        override val palette = PaywallPalette.Credits
        override val eyebrow = if (deliveryPending) "Payment confirmed" else "Questions added"
        override val headline = when { granted == 1 -> "One more\nquestion"; granted > 0 -> "$granted more\nquestions"; deliveryPending -> "Payment\nreceived"; else -> "You're\ntopped up" }
        override val lines = when {
            granted > 0 -> listOf("Your balance is now ${if (balance == 1) "1 question" else "$balance questions"}", "Each one is answered against your own chart")
            deliveryPending -> listOf("Your questions arrive as soon as you're back online", "Nothing more to do")
            else -> listOf("Your balance is ${if (balance == 1) "1 question" else "$balance questions"}", "Each one is answered against your own chart")
        }
        override val primaryAction = "Ask a question"
    }
}

/** A receipt-like confirmation: calm, legible, and focused on what is ready now. */
@Composable
fun PremiumUnlockSuccess(
    product: UnlockedProduct,
    onPrimaryAction: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = rememberTodayColors()
    val motion = LocalMotionPreferences.current
    val haptic = rememberHapticFeedback()
    val progress = remember(product) { Animatable(if (motion.reduceMotion) 1f else 0f) }
    val settle = remember(product) { Animatable(if (motion.reduceMotion) 1f else 0f) }
    val accent = product.palette.accent
    val page = OrbitaraTheme.colors.canvas
    val panel = if (colors.isDark) Color(0xFF161513) else Color(0xFFFCF8F0)

    LaunchedEffect(product) {
        haptic.play(HapticFeedbackType.Success)
        if (motion.reduceMotion) progress.snapTo(1f)
        else {
            progress.animateTo(1f, tween(850, easing = CubicBezierEasing(0.22f, 0.8f, 0.24f, 1f)))
            settle.animateTo(1f, tween(1100, easing = CubicBezierEasing(0.2f, 0.7f, 0.3f, 1f)))
        }
    }
    BackHandler { onDismiss() }

    Box(modifier = modifier.fillMaxSize().background(page)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(start = 22.dp, end = 18.dp, top = 12.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("ORBITARA", style = TextStyle(fontFamily = CinzelFamily, fontSize = 11.sp, letterSpacing = 2.6.sp), color = accent)
                    Text("PURCHASE COMPLETE", style = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 10.sp, letterSpacing = 2.0.sp), color = colors.inkMuted)
                }
                Text("Done", style = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 13.sp, fontWeight = FontWeight.SemiBold), color = colors.inkSecondary, modifier = Modifier.clip(RoundedCornerShape(16.dp)).pressable(haptic = HapticFeedbackType.Light) { onDismiss() }.padding(horizontal = 12.dp, vertical = 8.dp))
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    ConfirmationMark(accent, progress.value, settle.value, Modifier.size(156.dp).semantics { contentDescription = "Purchase complete" })
                    Spacer(Modifier.height(24.dp))
                    Column(modifier = Modifier.graphicsLayer { alpha = progress.value; translationY = (1f - progress.value) * 8.dp.toPx() }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(product.eyebrow.uppercase(), style = TextStyle(fontFamily = CinzelFamily, fontSize = 11.sp, letterSpacing = 2.2.sp), color = accent, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(12.dp))
                        Text(product.headline, style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 35.sp, lineHeight = 39.sp, fontWeight = FontWeight.Medium), color = colors.ink, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
                        Spacer(Modifier.height(28.dp))
                        ReadyCard(product.lines, panel, accent, colors.ink, colors.inkSecondary, settle.value)
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
            Box(modifier = Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 22.dp, vertical = 14.dp).graphicsLayer { alpha = progress.value }) {
                Box(modifier = Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(18.dp)).background(accent).semantics { role = Role.Button }.pressable(enabled = progress.value > 0.6f, haptic = HapticFeedbackType.Medium, scaleTo = 0.985f, onClick = onPrimaryAction), contentAlignment = Alignment.Center) {
                    Text(product.primaryAction, style = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 16.sp, fontWeight = FontWeight.SemiBold), color = product.palette.onAccent)
                }
            }
        }
    }
}

@Composable
private fun ReadyCard(lines: List<String>, panel: Color, accent: Color, ink: Color, secondary: Color, reveal: Float) {
    Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(panel).border(1.dp, accent.copy(alpha = 0.24f), RoundedCornerShape(22.dp)).padding(horizontal = 18.dp, vertical = 17.dp)) {
        Text("WHAT'S READY", style = TextStyle(fontFamily = CinzelFamily, fontSize = 10.sp, letterSpacing = 1.8.sp), color = accent)
        lines.forEachIndexed { index, line ->
            val local = (reveal * (1f + lines.size * 0.15f) - index * 0.15f).coerceIn(0f, 1f)
            Row(modifier = Modifier.fillMaxWidth().padding(top = 15.dp).graphicsLayer { alpha = 0.35f + 0.65f * local }, verticalAlignment = Alignment.Top) {
                Box(modifier = Modifier.size(22.dp).border(1.dp, accent.copy(alpha = 0.55f), CircleShape), contentAlignment = Alignment.Center) {
                    Text("${index + 1}", style = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 10.sp, fontWeight = FontWeight.SemiBold), color = accent)
                }
                Spacer(Modifier.size(11.dp))
                Text(line, style = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 14.sp, lineHeight = 19.sp), color = if (index == 0) ink else secondary, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ConfirmationMark(accent: Color, progress: Float, settle: Float, modifier: Modifier) {
    Canvas(modifier = modifier) {
        val centre = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.34f
        // Twelve points, one per sign, drift out from the seal and fade as it settles.
        if (settle in 0.001f..0.999f) {
            for (i in 0 until 12) {
                val angle = Math.toRadians(i * 30.0 - 90.0)
                val reach = radius * (1.2f + 0.55f * settle)
                drawCircle(accent.copy(alpha = 0.8f * (1f - settle)), 1.6.dp.toPx(),
                    Offset(centre.x + (kotlin.math.cos(angle) * reach).toFloat(), centre.y + (kotlin.math.sin(angle) * reach).toFloat()))
            }
        }
        drawCircle(accent.copy(alpha = 0.10f * progress), radius * 1.48f, centre)
        drawCircle(accent.copy(alpha = 0.24f * progress), radius * 1.18f, centre, style = Stroke(1.dp.toPx()))
        drawCircle(accent, radius, centre, style = Stroke(1.8.dp.toPx()))
        drawCircle(accent.copy(alpha = 0.30f), radius * 0.72f, centre, style = Stroke(1.dp.toPx()))
        val check = Path().apply { moveTo(centre.x - radius * 0.48f, centre.y); lineTo(centre.x - radius * 0.10f, centre.y + radius * 0.35f); lineTo(centre.x + radius * 0.56f, centre.y - radius * 0.38f) }
        drawPath(check, accent, style = Stroke(3.0.dp.toPx() * progress, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
