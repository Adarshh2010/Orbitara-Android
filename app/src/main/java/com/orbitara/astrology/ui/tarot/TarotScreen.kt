package com.orbitara.astrology.ui.tarot

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.TarotManager
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.data.PaywallContext
import androidx.compose.foundation.shape.CircleShape
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.ui.components.OrbitaraIcons

@Composable
fun TarotScreen(
    onNavigateBack: () -> Unit,
    onNavigateToReading: (spreadType: String) -> Unit,
) {
    BackHandler(onBack = onNavigateBack)

    val context = LocalContext.current
    val haptic = rememberHapticFeedback()
    val isPremium = SubscriptionManager.isPremiumUser.value

    val day = com.orbitara.astrology.utils.rememberTodayKey()
    val epoch = com.orbitara.astrology.data.AccountScopedData.epoch.intValue
    val savedDaily by androidx.compose.runtime.produceState(false, day, epoch) {
        val session = TarotManager.session()
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { TarotManager.savedDaily(context, session) != null }.getOrDefault(false)
        }
    }
    val canDrawDaily = !savedDaily
    val c = rememberTodayColors()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OrbitaraTheme.colors.canvas)
    ) {
        EngravedSky(
            plate = com.orbitara.astrology.ui.components.sky.rememberSkyPlate("tarot"),
            modifier = Modifier.fillMaxSize(),
            placement = SkyPlacement.HeaderEnd,
            intensity = 0.6f,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 48.dp),
        ) {
            com.orbitara.astrology.ui.components.IosNavigationBar(
                title = "Tarot",
                onBack = onNavigateBack,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(36.dp))

            TodayEyebrow(text = "Tarot")
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Draw from the full deck",
                style = MaterialTheme.typography.serifDisplayMedium,
                color = c.ink,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "All 78 cards, shuffled fresh for every draw. Each card comes with its traditional meaning.",
                style = TodayBody,
                color = c.inkSecondary,
            )

            Spacer(modifier = Modifier.height(36.dp))
            TodayHairline()

            TarotSpreadRow(
                eyebrow = "Daily \u00B7 Free",
                title = "Card of the day",
                body = if (canDrawDaily) {
                    "One card each day, with its meaning and one thing to do with it."
                } else {
                    "Today\u2019s card is drawn and waiting for you."
                },
                cardCount = 1,
                onClick = { onNavigateToReading("daily") },
            )

            TodayHairline()

            TarotSpreadRow(
                eyebrow = if (isPremium) "Three cards" else "Three cards \u00B7 Pro",
                title = "Past, present, future",
                body = "Ask your question, draw three cards, and read them together.",
                cardCount = 3,
                onClick = {
                    if (isPremium) {
                        onNavigateToReading("3card")
                    } else {
                        SubscriptionManager.showPaywall(
                            PaywallContext.Tarot(spread = "three-card spread")
                        )
                    }
                },
            )

            TodayHairline()
        }
    }
}

/** One spread on the landing page: a quiet row between hairlines, not a boxed card. */
@Composable
private fun TarotSpreadRow(
    eyebrow: String,
    title: String,
    body: String,
    cardCount: Int,
    onClick: () -> Unit,
) {
    val c = rememberTodayColors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressable(haptic = HapticFeedbackType.Selection, onClick = onClick)
            .padding(vertical = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.width(64.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (cardCount <= 1) {
                MiniTarotCardGraphic(modifier = Modifier.size(width = 38.dp, height = 57.dp))
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy((-14).dp)) {
                    repeat(cardCount) {
                        MiniTarotCardGraphic(modifier = Modifier.size(width = 28.dp, height = 42.dp))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            TodayEyebrow(text = eyebrow)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.serifHeadline,
                color = c.ink,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = body,
                style = TodayCaption,
                color = c.inkSecondary,
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Icon(
            imageVector = OrbitaraIcons.ChevronRight,
            contentDescription = null,
            tint = c.inkMuted,
            modifier = Modifier.size(20.dp),
        )
    }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// MINI TAROT CARD — a static card back in theme colours
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

@Composable
fun MiniTarotCardGraphic(modifier: Modifier = Modifier) {
    val palette = OrbitaraTheme.colors
    val gold = palette.accentGold
    val shape = RoundedCornerShape(5.dp)

    Canvas(
        modifier = modifier
            .clip(shape)
            .background(palette.cardElevated)
            .border(0.8.dp, gold.copy(alpha = 0.55f), shape)
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val inset = 3.dp.toPx()

        // Inner frame
        drawRoundRect(
            color = gold.copy(alpha = 0.30f),
            topLeft = Offset(inset, inset),
            size = androidx.compose.ui.geometry.Size(size.width - inset * 2f, size.height - inset * 2f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),
            style = Stroke(width = 0.6.dp.toPx())
        )

        // Two quiet rings
        val r = minOf(size.width, size.height) * 0.22f
        drawCircle(
            color = gold.copy(alpha = 0.60f),
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = 0.8.dp.toPx())
        )
        drawCircle(
            color = gold.copy(alpha = 0.35f),
            radius = r * 0.45f,
            center = Offset(cx, cy),
            style = Stroke(width = 0.6.dp.toPx())
        )
    }
}
