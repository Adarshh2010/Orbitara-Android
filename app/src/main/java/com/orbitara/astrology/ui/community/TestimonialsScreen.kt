package com.orbitara.astrology.ui.community

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.ui.components.OrbitaraComparisonContent
import com.orbitara.astrology.ui.components.StarfieldBackground
import com.orbitara.astrology.ui.components.iosPressable
import com.orbitara.astrology.ui.onboarding.cinematic.CinematicContinueButton
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlin.math.cos
import kotlin.math.sin
import com.orbitara.astrology.ui.components.OrbitaraIcons
import com.orbitara.astrology.ui.components.sheetMaxHeight

private val WHAT_ORBITARA_READS = listOf(
    "Your exact chart" to "Sun, Moon and Rising from your birth date, time and place, not a column for everyone born in the same month.",
    "Today's real sky" to "Where the planets are right now, calculated on your phone, and what that means for your chart.",
    "Answers that use it" to "Ask anything and the reply starts from your placements, in plain words, without hedging.",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TestimonialsScreen(
    onNavigateBack: () -> Unit,
    onContinue: (() -> Unit)? = null,
    onUnlockPro: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val haptic = rememberHapticFeedback()
    var showComparisonSheet by remember { mutableStateOf(false) }

    val isDark = OrbitaraTheme.colors.isDark

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OrbitaraTheme.colors.canvas)
    ) {
        if (isDark) {
            StarfieldBackground(modifier = Modifier.fillMaxSize())
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (onContinue != null) {
                // Clear the top Onboarding progress bar (height ~52.dp below status bar)
                Spacer(modifier = Modifier.height(58.dp))
                Text(
                    text = "WHY ORBITARA",
                    style = OrbitaraEyebrow,
                    color = AccentGold.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    letterSpacing = 1.4.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(6.dp))
            } else {
                // ── Top Navigation Bar for Standalone invocation ──
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            haptic.play(HapticFeedbackType.Selection)
                            onNavigateBack()
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = OrbitaraIcons.ChevronLeft,
                            contentDescription = "Back",
                            tint = LabelPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    Text(
                        text = "WHY ORBITARA",
                        style = OrbitaraEyebrow,
                        color = AccentGold.copy(alpha = 0.85f),
                        fontSize = 12.sp,
                        letterSpacing = 1.4.sp
                    )

                    Spacer(modifier = Modifier.weight(1f))

                    Spacer(modifier = Modifier.size(36.dp))
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            // ── Editorial Headline ──
            Text(
                text = "Written for your chart,\nnot just your sign",
                fontFamily = OrbitaraSerifFamily,
                fontSize = 24.sp,
                fontWeight = FontWeight.Normal,
                color = LabelPrimary,
                lineHeight = 30.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            // What the app actually does, in place of stories nobody told us. The invented
            // testimonials ("Sarah Mitchell, University Professor…") and the "4.95 Rating ·
            // Verified Real Stories" pill described people and ratings that do not exist.
            // Real reviews appear below once there are any; until then, nothing is claimed.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 18.dp),
            ) {
                WHAT_ORBITARA_READS.forEachIndexed { i, (title, body) ->
                    if (i > 0) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp)
                                .height(0.6.dp)
                                .background(if (isDark) Color.White.copy(alpha = 0.10f) else SeparatorColor)
                        )
                    }
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = "${i + 1}",
                            fontFamily = OrbitaraSerifFamily,
                            fontSize = 21.sp,
                            color = AccentGold,
                            modifier = Modifier.width(30.dp),
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = title,
                                fontFamily = OrbitaraSansFamily,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                color = LabelPrimary,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = body,
                                fontFamily = OrbitaraSansFamily,
                                fontSize = 15.sp,
                                lineHeight = 21.sp,
                                color = LabelSecondary,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                com.orbitara.astrology.ui.components.VerifiedReviewsPanel(limit = 2)
            }

            Spacer(modifier = Modifier.height(12.dp))

            // ── Primary Action Button ──
            CinematicContinueButton(
                text = if (onContinue != null) "See what the stars say about me" else "Explore my chart",
                onClick = {
                    haptic.play(HapticFeedbackType.Selection)
                    if (onContinue != null) onContinue() else onUnlockPro()
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Subtle comparison bottom line
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .iosPressable(hapticType = HapticFeedbackType.Light) {
                        showComparisonSheet = true
                    }
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Why Orbitara understands you better than generic horoscopes",
                    style = MaterialTheme.typography.labelSmall,
                    color = LabelTertiary,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = OrbitaraIcons.ChevronRight,
                    contentDescription = null,
                    tint = LabelTertiary,
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        if (showComparisonSheet) {
            ModalBottomSheet(
                contentWindowInsets = { com.orbitara.astrology.ui.components.stableSheetInsets() },
                onDismissRequest = { showComparisonSheet = false },
                containerColor = OrbitaraTheme.colors.canvas,
                dragHandle = { com.orbitara.astrology.ui.components.OrbitaraSheetHandle(roomy = true) },
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            ) {
                Box(modifier = Modifier.sheetMaxHeight().fillMaxHeight()) {
                    OrbitaraComparisonContent(
                        isEmbeddedInSheet = true,
                        onCloseSheet = { showComparisonSheet = false },
                        onContinue = { showComparisonSheet = false },
                        continueButtonText = "Dismiss",
                    )
                }
            }
        }
    }
}

/**
 * Bottom Sheet version for modal invocation anywhere in the app.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TestimonialsSheet(
    onDismiss: () -> Unit,
    onUnlockPro: () -> Unit = {},
) {
    ModalBottomSheet(
        contentWindowInsets = { com.orbitara.astrology.ui.components.stableSheetInsets() },
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = OrbitaraTheme.colors.card,
        dragHandle = { com.orbitara.astrology.ui.components.OrbitaraSheetHandle(roomy = true) },
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Box(modifier = Modifier.sheetMaxHeight().fillMaxHeight()) {
            TestimonialsScreen(
                onNavigateBack = onDismiss,
                onUnlockPro = onUnlockPro
            )
        }
    }
}
