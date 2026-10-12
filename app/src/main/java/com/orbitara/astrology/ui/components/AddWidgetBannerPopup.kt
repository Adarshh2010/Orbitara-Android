package com.orbitara.astrology.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.R
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.data.CompatibilityReportSubject
import com.orbitara.astrology.data.DeepLinkRouter
import com.orbitara.astrology.data.DeepLinkTab
import com.orbitara.astrology.data.PaywallContext
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.OrbitaraEyebrow
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.StardustGold
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import com.orbitara.astrology.widget.WidgetPromptManager
import com.orbitara.astrology.widget.WidgetPromptManager.Offer

/** The words and picture for one spotlight. */
private data class Spotlight(
    val eyebrow: String,
    val title: String,
    val body: String,
    val cta: String,
    val art: Int,
)

/**
 * Written to be read in two seconds and to make the thing sound worth having, not to sell it.
 * No prices (the store shows the real one), no countdowns, no "only today".
 */
private fun spotlightFor(offer: Offer): Spotlight = when (offer) {
    Offer.NATAL_PDF -> Spotlight(
        eyebrow = "YOUR BIRTH CHART, BOUND",
        title = "Everything your chart says, in one place",
        body = "Every planet and house explained in plain words. 20+ pages, yours to keep as a PDF.",
        cta = "See what's inside",
        art = R.drawable.planet_saturn,
    )
    Offer.COMPATIBILITY -> Spotlight(
        eyebrow = "FOR THE TWO OF YOU",
        title = "Two birthdays. One honest answer.",
        body = "Where you click, where you clash, and what the next year holds. The first pages are free to read.",
        cta = "Check someone",
        art = R.drawable.planet_venus,
    )
    Offer.QUESTION_PACK -> Spotlight(
        eyebrow = "DON'T STOP MID-THOUGHT",
        title = "Your next answer is one tap away",
        body = "Keep asking about the job, the move, the person. A small pack, no subscription.",
        cta = "Get more questions",
        art = R.drawable.planet_mercury,
    )
    Offer.PRO -> Spotlight(
        eyebrow = "ORBITARA PRO",
        title = "Ask what's on your mind, every day",
        body = "Up to ${SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} questions a day, Deep Readings with your timing windows, and the Intimacy topic.",
        cta = "See Pro",
        art = R.drawable.planet_sun,
    )
    Offer.WIDGET -> Spotlight(
        eyebrow = "ON YOUR HOME SCREEN",
        title = "Your day, before you unlock your phone",
        body = "Tonight's Moon and your daily line, right on your home screen.",
        cta = "Add the widget",
        art = R.drawable.planet_moon,
    )
}

/**
 * The spotlight above the tab bar, every fourth open, one offer at a time
 * ([WidgetPromptManager.pickOffer] decides which). Dismissible with the cross; the card never
 * blocks the screen beneath it.
 */
@Composable
fun AddWidgetBannerPopup(
    modifier: Modifier = Modifier,
) {
    val isVisible = WidgetPromptManager.showPrompt.value
    val offer = WidgetPromptManager.offer.value
    val spotlight = remember(offer) { spotlightFor(offer) }
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()

    LaunchedEffect(isVisible, offer) {
        if (isVisible) {
            AnalyticsManager.logCustomEvent("spotlight_shown", mapOf("offer" to offer.name.lowercase()))
        }
    }

    fun act() {
        haptic.play(HapticFeedbackType.Medium)
        AnalyticsManager.logCustomEvent("spotlight_tapped", mapOf("offer" to offer.name.lowercase()))
        when (offer) {
            Offer.WIDGET -> {
                WidgetPromptManager.pinWidget(context)
                return
            }
            Offer.NATAL_PDF -> SubscriptionManager.showNatalChartUnlock.value = true
            Offer.COMPATIBILITY -> {
                // The matcher lives in Explore; open it there, as the "match" link does.
                CompatibilityReportSubject.openToolRequested.value = true
                DeepLinkRouter.pendingTab.value = DeepLinkTab.Explore
            }
            Offer.QUESTION_PACK -> SubscriptionManager.showWalletDialog.value = true
            Offer.PRO -> SubscriptionManager.showPaywall(PaywallContext.Generic)
        }
        WidgetPromptManager.dismiss()
    }

    AnimatedVisibility(
        visible = isVisible,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(elevation = 20.dp, shape = RoundedCornerShape(24.dp), spotColor = AccentGold.copy(alpha = 0.3f))
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF15172A), Color(0xFF0B0D18))))
                .border(
                    BorderStroke(
                        width = 0.8.dp,
                        brush = Brush.horizontalGradient(
                            listOf(
                                StardustGold.copy(alpha = 0.5f),
                                AccentGold.copy(alpha = 0.15f),
                                StardustGold.copy(alpha = 0.5f),
                            )
                        )
                    ),
                    shape = RoundedCornerShape(24.dp)
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { act() }
                .padding(start = 16.dp, end = 10.dp, top = 14.dp, bottom = 16.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = spotlight.eyebrow,
                        style = OrbitaraEyebrow,
                        color = StardustGold,
                        fontSize = 10.sp,
                        letterSpacing = 1.4.sp,
                    )
                    IconButton(
                        onClick = {
                            haptic.play(HapticFeedbackType.Light)
                            AnalyticsManager.logCustomEvent("spotlight_dismissed", mapOf("offer" to offer.name.lowercase()))
                            WidgetPromptManager.dismiss()
                        },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(0x1FFFFFFF)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = OrbitaraIcons.Close,
                                contentDescription = "Dismiss",
                                tint = Color(0xFFC5BFD4),
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        painter = painterResource(id = spotlight.art),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .border(BorderStroke(0.8.dp, StardustGold.copy(alpha = 0.45f)), CircleShape),
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = spotlight.title,
                            style = OrbitaraRitual.copy(fontSize = 19.sp, lineHeight = 23.sp),
                            color = Color(0xFFF5EFE3),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = spotlight.body,
                            color = Color(0xFFA89EBA),
                            fontSize = 12.5.sp,
                            lineHeight = 17.sp,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFFE5C07B), Color(0xFFC8A96E), Color(0xFFD4AF37))
                            )
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { act() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = spotlight.cta,
                        color = Color(0xFF0D0F18),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.3.sp,
                    )
                }
            }
        }
    }
}
