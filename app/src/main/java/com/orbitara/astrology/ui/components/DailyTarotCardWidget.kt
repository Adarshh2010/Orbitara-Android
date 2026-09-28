package com.orbitara.astrology.ui.components

import android.content.Context
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.FULL_TAROT_DECK
import com.orbitara.astrology.data.TarotCard
import com.orbitara.astrology.data.TarotType
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.tarot.TarotCardArtwork
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.SoundEffectEngine
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.random.Random

/**
 * Daily 1-Card Tarot Oracle ("Card of the Day").
 *
 * Provides a morning ritual touchpoint on the Home Screen. The card is determined
 * deterministically per day based on user identity and current date so it stays stable,
 * with a 3D flip reveal on user touch.
 */
@Composable
fun DailyTarotCardWidget(
    userProfile: UserProfile,
    onOpenFullTarot: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }
    val prefs = remember { context.getSharedPreferences("orbitara_daily_tarot", Context.MODE_PRIVATE) }

    val todayKey = "${today.year}_${today.monthValue}_${today.dayOfMonth}"
    val isRevealedInitially = remember { prefs.getBoolean("revealed_$todayKey", false) }

    var isFlipped by remember { mutableStateOf(isRevealedInitially) }

    // Deterministic daily card selection
    val dailyCard = remember(userProfile.name, todayKey) {
        val seed = (userProfile.name.hashCode().toLong() xor today.toEpochDay()).toInt()
        val random = Random(seed)
        val majorArcana = FULL_TAROT_DECK.filter { it.type == TarotType.MAJOR }
        majorArcana[random.nextInt(majorArcana.size)]
    }

    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "DailyCardFlip"
    )

    Surface(
        color = CardBackgroundElevated,
        shape = RoundedCornerShape(CosmicRadius.Large.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, AccentGold.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = OrbitaraGlyphs.Orbit,
                        contentDescription = null,
                        tint = AccentGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "CARD OF THE DAY",
                        style = OrbitaraEyebrow,
                        color = AccentGold,
                        letterSpacing = 1.6.sp
                    )
                }

                Text(
                    text = if (isFlipped) "Revealed" else "Tap to Flip",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isFlipped) AccentGold.copy(alpha = 0.8f) else LabelTertiary,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 3D Flippable Tarot Card
            Box(
                modifier = Modifier
                    .size(width = 150.dp, height = 230.dp)
                    .graphicsLayer {
                        rotationY = rotation
                        cameraDistance = 14f * density
                    }
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        haptic.play(if (!isFlipped) HapticFeedbackType.CelestialResonance else HapticFeedbackType.Light)
                        SoundEffectEngine.playCardFlip()
                        isFlipped = !isFlipped
                        if (isFlipped) {
                            prefs.edit().putBoolean("revealed_$todayKey", true).apply()
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (rotation <= 90f) {
                    // Card Back: Gold Astrolabe Mandalas
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0xFF141722), Color(0xFF0A0B10))
                                )
                            )
                            .border(1.5.dp, AccentGold.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .border(0.8.dp, AccentGold.copy(alpha = 0.25f), RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                OrbitaraAstrolabeMark(size = 48.dp)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "ORBITARA",
                                    style = OrbitaraEyebrow,
                                    color = AccentGold.copy(alpha = 0.7f),
                                    fontSize = 9.sp,
                                    letterSpacing = 2.sp
                                )
                            }
                        }
                    }
                } else {
                    // Card Front: Bespoke Vector Tarot Artwork
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { rotationY = 180f }
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0xFF1B1B26), Color(0xFF0F1018))
                                )
                            )
                            .border(1.5.dp, AccentGold, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Text(
                                text = "KEY ${dailyCard.number}",
                                style = OrbitaraEyebrow,
                                color = AccentGold,
                                fontSize = 10.sp
                            )
                            TarotCardArtwork(
                                card = dailyCard,
                                size = 80.dp,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                            Text(
                                text = dailyCard.name.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = LabelPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Interpretation & Action
            if (isFlipped) {
                Text(
                    text = dailyCard.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = AccentGold,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = dailyCard.detailedMeaning,
                    style = MaterialTheme.typography.bodySmall,
                    color = LabelSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )

                if (dailyCard.howToUseToday.isNotBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(0.6.dp)
                            .background(SeparatorColor.copy(alpha = 0.5f))
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "HOW TO USE THIS CARD TODAY",
                        style = OrbitaraEyebrow.copy(fontSize = 10.sp, letterSpacing = 1.3.sp),
                        color = AccentGold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = dailyCard.howToUseToday,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = LabelPrimary,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp)
                    )
                }

                if (dailyCard.questionToSitWith.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "QUESTION TO SIT WITH",
                        style = OrbitaraEyebrow.copy(fontSize = 10.sp, letterSpacing = 1.3.sp),
                        color = AccentGold.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = dailyCard.questionToSitWith,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                        ),
                        color = LabelSecondary,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            haptic.play(HapticFeedbackType.Selection)
                            scope.launch(Dispatchers.IO) {
                                val storyBmp = ShareableDailyStoryCard.createTarotStoryBitmap(
                                    context = context,
                                    userProfile = userProfile,
                                    card = dailyCard,
                                    readingExcerpt = dailyCard.detailedMeaning
                                )
                                ImageShareHelper.shareBitmap(
                                    context = context,
                                    bitmap = storyBmp,
                                    cardType = "tarot_story",
                                    shareText = "My sacred Tarot archetype for today: ${dailyCard.name}",
                                    chooserTitle = "Share Daily Tarot Card"
                                )
                            }
                        },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = LabelSecondary
                        ),
                        border = androidx.compose.foundation.BorderStroke(0.8.dp, SeparatorColor),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(imageVector = Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "Share Story", fontSize = 12.sp)
                    }

                    Button(
                        onClick = onOpenFullTarot,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AccentGold,
                            contentColor = SystemDarkBackground
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(text = "Full 3-Card", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            } else {
                Text(
                    text = "Draw your sacred archetype for today.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LabelSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
