package com.orbitara.astrology.ui.premium

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.OrbitaraHeroHeadline
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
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
        override val eyebrow = "Birth chart report · yours"
        override val headline = "Your whole chart\nis open"
        override val lines = listOf("Every planet and all twelve houses, read in full", "Your written reading and print-ready poster as a PDF, sent to your email", "On every device you sign in to")
        override val primaryAction = "See my chart"
    }

    data class Pro(val planTitle: String = "Orbitara Pro", override val primaryAction: String = "Start asking") : UnlockedProduct {
        override val palette = PaywallPalette.Pro
        override val eyebrow = "Welcome to ${planTitle.trim().ifBlank { "Orbitara Pro" }}"
        override val headline = "The whole sky\nis open"
        override val lines = listOf(
            "Up to ${SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} personal questions a day, read against your chart",
            "Your whole birth chart: every planet and all twelve houses",
            "Deep Readings, palm reading, three-card tarot and numerology",
            "Your full seven-day forecast",
            "On every device you sign in to",
        )
    }

    data object Year2027 : UnlockedProduct {
        override val palette = PaywallPalette.Chart
        override val eyebrow = "Your 2027 · yours"
        override val headline = "Your year ahead\nis ready"
        override val lines = listOf("Twelve months read against your own chart", "Best days, care days and what to do with each", "Yours to keep as a PDF, and sent to your email")
        override val primaryAction = "Open my 2027"
    }

    data object CompatibilityReport : UnlockedProduct {
        override val palette = PaywallPalette.Relationship
        override val eyebrow = "Compatibility report · yours"
        override val headline = "The full report\nis yours"
        override val lines = listOf("Every chapter on the two of you, from both birth dates", "Attraction, talking, friction and repair, the long run", "Yours to keep as a PDF, and sent to your email")
        override val primaryAction = "Open the report"
    }

    data object PartnerChange : UnlockedProduct {
        override val palette = PaywallPalette.Relationship
        override val eyebrow = "Change added"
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

/**
 * What a reader sees the moment a purchase goes through: the mark, what they now have as a
 * headline, and the list of it in plain ticked lines over one button.
 *
 * Set like the rest of the app. It used to be a ringed check seal, a numbered list in a
 * bordered card and a bright gold slab of a button, in a brighter gold than anywhere else:
 * the first screen a paying reader saw was the one that looked least like Orbitara.
 */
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
    val page = OrbitaraTheme.colors.canvas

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
            Row(
                modifier = Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(start = 24.dp, end = 12.dp, top = 4.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                Text(
                    "Done",
                    style = TodayCaption.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                    color = colors.inkSecondary,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .pressable(haptic = HapticFeedbackType.Light) { onDismiss() }
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
            ) {
                Spacer(Modifier.height(36.dp))
                Column(modifier = Modifier.graphicsLayer { alpha = progress.value; translationY = (1f - progress.value) * 8.dp.toPx() }) {
                    if (product is UnlockedProduct.Pro) {
                        // Their golden badge, made in front of them: the first thing they own.
                        val seal = remember(product) { Animatable(if (motion.reduceMotion) 1f else 0f) }
                        LaunchedEffect(product) {
                            if (!motion.reduceMotion) {
                                seal.animateTo(1f, tween(2400, 350, CubicBezierEasing(0.4f, 0f, 0.25f, 1f)))
                                haptic.play(HapticFeedbackType.Light)
                            }
                        }
                        com.orbitara.astrology.ui.components.ProSeal(
                            size = 84.dp,
                            drawn = { seal.value },
                            modifier = Modifier.semantics { contentDescription = "Purchase complete" },
                        )
                    } else {
                        com.orbitara.astrology.ui.components.OrbitaraMark(
                            size = 30.dp,
                            strokeColor = colors.gold,
                            modifier = Modifier.semantics { contentDescription = "Purchase complete" },
                        )
                    }
                    Spacer(Modifier.height(26.dp))
                    TodayEyebrow(product.eyebrow)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        product.headline,
                        style = OrbitaraHeroHeadline.copy(fontSize = 44.sp, lineHeight = 48.sp, letterSpacing = (-0.6).sp, fontFeatureSettings = "lnum"),
                        color = colors.ink,
                        modifier = Modifier.semantics { heading() },
                    )
                }
                Spacer(Modifier.height(30.dp))
                ReadyLines(product.lines, settle.value)
                Spacer(Modifier.height(24.dp))
            }
            Box(modifier = Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 24.dp, vertical = 14.dp).graphicsLayer { alpha = progress.value }) {
                TodayPrimaryPill(
                    text = product.primaryAction,
                    onClick = onPrimaryAction,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    enabled = progress.value > 0.6f,
                )
            }
        }
    }
}

/** What is ready now: one line each with a plain tick, between two hairlines, arriving in turn. */
@Composable
private fun ReadyLines(lines: List<String>, reveal: Float) {
    val c = rememberTodayColors()
    Column(modifier = Modifier.fillMaxWidth()) {
        TodayHairline()
        Spacer(Modifier.height(8.dp))
        lines.forEachIndexed { index, line ->
            val local = (reveal * (1f + lines.size * 0.15f) - index * 0.15f).coerceIn(0f, 1f)
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp).graphicsLayer { alpha = 0.35f + 0.65f * local },
                verticalAlignment = Alignment.Top,
            ) {
                androidx.compose.material3.Icon(
                    com.orbitara.astrology.ui.components.OrbitaraIcons.Check,
                    contentDescription = null,
                    tint = c.gold,
                    modifier = Modifier.padding(top = 3.dp).size(16.dp),
                )
                Spacer(Modifier.size(14.dp))
                Text(line, style = TodayBody.copy(fontSize = 16.sp, lineHeight = 23.sp, fontWeight = FontWeight.Medium), color = c.ink, modifier = Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(8.dp))
        TodayHairline()
    }
}
