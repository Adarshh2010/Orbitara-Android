package com.orbitara.astrology.ui.explore

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.CosmicEventsRepository
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.iosPressable
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors

/**
 * Full-screen bottom sheet showing details of a celestial event.
 *
 * Engraved sky behind a plain, editorial page: what the event is, when, what is happening
 * astronomically, and what astrology makes of it. The one action routes to Ask with a
 * pre-filled question. Event data comes from [CosmicEventsRepository] unchanged.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CelestialEventDetailSheet(
    event: CosmicEventsRepository.CelestialEvent,
    onDismiss: () -> Unit,
    onAskAboutImpact: (String) -> Unit,
) {
    val haptic = rememberHapticFeedback()
    val c = rememberTodayColors()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scrollState = rememberScrollState()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = OrbitaraTheme.colors.canvas,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = null,
        modifier = Modifier.fillMaxHeight(0.92f),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            EngravedSky(
                plate = SkyPlate.ORION,
                placement = SkyPlacement.HeaderEnd,
                intensity = 0.6f,
                scrollPx = { scrollState.value },
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp)
                    .padding(top = 10.dp, bottom = 44.dp)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .width(36.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(c.inkMuted.copy(alpha = 0.35f))
                    )
                    IconButton(
                        onClick = {
                            haptic.play(HapticFeedbackType.Selection)
                            onDismiss()
                        },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = c.inkMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                val status = when {
                    event.isActive -> "Happening now"
                    event.isUpcoming -> event.statusLabel.lowercase().replaceFirstChar { it.uppercase() }
                    else -> "Past"
                }
                Text(
                    text = "${event.type.label} · $status",
                    style = TodayCaption.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                    color = c.inkSecondary,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.serifDisplayMedium,
                    color = c.ink,
                )
                if (event.subtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = event.subtitle,
                        style = TodayBody,
                        color = c.inkSecondary,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = event.displayDate,
                    style = TodayCaption,
                    color = c.inkMuted,
                )

                Spacer(modifier = Modifier.height(24.dp))
                TodayHairline()
                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "What's happening",
                    style = TodayBody.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                    color = c.ink,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = event.description,
                    style = TodayBody,
                    color = c.ink,
                )

                if (event.impact.isNotBlank()) {
                    Spacer(modifier = Modifier.height(24.dp))
                    Text(
                        text = "In astrology",
                        style = TodayBody.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                        color = c.ink,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = event.impact,
                        style = TodayBody,
                        color = c.ink,
                    )
                }

                Spacer(modifier = Modifier.height(32.dp))

                TodayPrimaryPill(
                    text = "Ask how it affects you",
                    onClick = {
                        haptic.play(HapticFeedbackType.Medium)
                        val timing = when {
                            event.isActive -> "is happening now"
                            event.isUpcoming -> "is coming on ${event.displayDate}"
                            else -> "was on ${event.displayDate}"
                        }
                        val question = "The ${event.title} $timing. " +
                            "How does this ${event.type.label.lowercase()} affect me, based on my birth chart? " +
                            "What should I keep in mind?"
                        onAskAboutImpact(question)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
