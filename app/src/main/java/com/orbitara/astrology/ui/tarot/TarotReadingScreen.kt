package com.orbitara.astrology.ui.tarot

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.*
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.CosmicThinkingIndicator
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlin.math.cos
import kotlin.math.sin
import com.orbitara.astrology.ui.components.AnimatedCosmicAura
import com.orbitara.astrology.ui.components.VideoBackground

// ── Roman numeral conversion ────────────────────────────────────────────
private fun toRoman(num: Int): String = buildString {
    val values = intArrayOf(10, 9, 5, 4, 1)
    val symbols = arrayOf("X", "IX", "V", "IV", "I")
    var n = num
    for (i in values.indices) {
        while (n >= values[i]) { append(symbols[i]); n -= values[i] }
    }
}

@Composable
fun TarotReadingScreen(
    userProfile: UserProfile,
    spreadType: String,
    onNavigateBack: () -> Unit
) {
    val haptic = rememberHapticFeedback()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val cardCount = if (spreadType == "daily") 1 else 3

    // Today's card, not a new one.
    //
    // The daily spread is one pull per day. That rule used to be enforced on the *tap* in
    // TarotScreen, which simply did nothing once the card was drawn — so the card was
    // unreachable for the rest of the day and the screen looked broken. The tap now always
    // navigates, which means the limit has to be enforced here, where the draw actually
    // happens.
    //
    // TarotManager.initialize has already restored lastDrawnCard for today if there is one, so
    // re-entering shows the same card with the same reading rather than silently replacing it.
    // Without this the fix to the tap would have been a regression: every re-open would draw a
    // fresh card and overwrite the one the user was told was theirs for the day.
    val alreadyDrawnToday = if (spreadType == "daily") TarotManager.lastDrawnCard.value else null
    val drawnCards = remember {
        alreadyDrawnToday?.let { listOf(it) } ?: TarotManager.drawRandomCards(cardCount)
    }

    LaunchedEffect(Unit) {
        // Only consume when this is genuinely a new pull. Re-recording an existing card would
        // roll its date forward and hand out an extra pull tomorrow.
        if (spreadType == "daily" && alreadyDrawnToday == null) {
            drawnCards.firstOrNull()?.let { card ->
                TarotManager.consumeDailyDraw(context, card)
            }
        }
    }

    val flippedStates = remember { mutableStateListOf(*Array(cardCount) { false }) }
    val allFlipped = flippedStates.all { it }

    var readingText by remember { mutableStateOf<String?>(null) }

    // Instant local reading — no network call, no loading spinner, no 8-second timeout.
    // Readings are pre-generated for all 78 cards in TarotReadingsDatabase.
    LaunchedEffect(allFlipped) {
        if (allFlipped && readingText == null) {
            com.orbitara.astrology.utils.SoundEffectEngine.playUnlock()
            haptic.play(HapticFeedbackType.CelestialResonance)
            readingText = if (spreadType == "daily") {
                drawnCards.firstOrNull()?.let { TarotReadingsDatabase.getReading(it.id) } ?: ""
            } else {
                drawnCards.mapIndexed { index, card ->
                    val position = when (index) {
                        0 -> "past"
                        1 -> "present"
                        else -> "future"
                    }
                    TarotReadingsDatabase.getSpreadReading(card.id, position)
                }.joinToString("\n\n─────\n\n")
            }
            haptic.play(HapticFeedbackType.Success)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SystemDarkBackground)
    ) {
        VideoBackground(
            rawResId = CosmicVideo.COSMIC_DEEP,
            modifier = Modifier.fillMaxSize(),
            overlayColor = CosmicVideo.COSMIC_DEEP_SCRIM
        )
        com.orbitara.astrology.ui.components.StarfieldBackground(modifier = Modifier.fillMaxSize(), plate = com.orbitara.astrology.ui.components.sky.SkyPlate.DRACO)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            com.orbitara.astrology.ui.components.IosNavigationBar(
                title = if (spreadType == "daily") "Card of the Day" else "Three-Card Spread",
                onBack = onNavigateBack,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(32.dp))

            if (!allFlipped) {
                Text(
                    text = "Touch the cards to unveil your reading",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LabelSecondary,
                    letterSpacing = 0.5.sp
                )
                Spacer(modifier = Modifier.height(24.dp))
            }

            // ── Cards ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                drawnCards.forEachIndexed { index, card ->
                    val rotation by animateFloatAsState(
                        targetValue = if (flippedStates[index]) 180f else 0f,
                        animationSpec = tween(
                            durationMillis = 700,
                            easing = FastOutSlowInEasing
                        ),
                        label = "cardFlip"
                    )

                    PremiumTarotCard(
                        card = card,
                        rotation = rotation,
                        positionLabel = when {
                            spreadType == "daily" -> null
                            index == 0 -> "PAST"
                            index == 1 -> "PRESENT"
                            else -> "FUTURE"
                        },
                        onClick = {
                            if (!flippedStates[index]) {
                                com.orbitara.astrology.utils.HapticManager.performTarotDraw(context)
                                com.orbitara.astrology.utils.SoundEffectEngine.playCardFlip()
                                flippedStates[index] = true
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(40.dp))

            // ── Reading Reveal ──
            if (allFlipped && readingText != null) {
                    if (spreadType == "daily" && drawnCards.isNotEmpty()) {
                        val seekerName = remember(userProfile.name) {
                            userProfile.name.split(" ").firstOrNull()?.trim()?.ifBlank { "Seeker" } ?: "Seeker"
                        }
                        Text(
                            text = "${drawnCards[0].name} chose you,\n$seekerName",
                            fontFamily = OrbitaraSerifFamily,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Normal,
                            color = AccentIvory,
                            textAlign = TextAlign.Center,
                            lineHeight = 36.sp,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "\"${drawnCards[0].shortMeaning}\"",
                            fontFamily = OrbitaraSerifFamily,
                            fontSize = 16.sp,
                            color = LabelSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                    }

                    // Divider line
                    Box(
                        modifier = Modifier
                            .width(60.dp)
                            .height(1.dp)
                            .background(AccentGold.copy(alpha = 0.4f))
                    )
                    Spacer(modifier = Modifier.height(24.dp))

                    // Structured sections rather than a typewriter over the whole string.
                    TarotReadingBody(
                        reading = readingText ?: "",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    // 1-Tap Viral Instagram / Social Story Export
                    OutlinedButton(
                        onClick = {
                            haptic.play(HapticFeedbackType.Medium)
                            scope.launch(Dispatchers.IO) {
                                val primaryCard = drawnCards.firstOrNull() ?: return@launch
                                val storyBmp = com.orbitara.astrology.ui.components.ShareableDailyStoryCard.createTarotStoryBitmap(
                                    context = context,
                                    userProfile = userProfile,
                                    card = primaryCard,
                                    readingExcerpt = readingText?.take(280) ?: primaryCard.detailedMeaning
                                )
                                com.orbitara.astrology.ui.components.ImageShareHelper.shareBitmap(
                                    context = context,
                                    bitmap = storyBmp,
                                    cardType = "tarot_story",
                                    shareText = "My sacred Tarot reading for today, cast by Orbitara.",
                                    chooserTitle = "Share Your Tarot Reading"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(50.dp),
                        shape = RoundedCornerShape(25.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, AccentGold.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AccentGold)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.IosShare,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Share Sacred Reading to Story",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.5.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(80.dp))
            }
        }
    }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// PREMIUM TAROT CARD — Sacred Geometry Back, Serif-Style Front
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

@Composable
fun PremiumTarotCard(
    card: TarotCard,
    rotation: Float,
    positionLabel: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isFlipped = rotation > 90f

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Position label (Past / Present / Future)
        if (positionLabel != null) {
            Text(
                text = positionLabel.uppercase(),
                style = OrbitaraEyebrow,
                color = AccentGold.copy(alpha = 0.9f),
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        val scale by animateFloatAsState(
            targetValue = if (isPressed) 0.95f else 1f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
            label = "cardScale"
        )

        Box(
            modifier = Modifier
                .aspectRatio(0.58f)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clickable(
                    interactionSource = interactionSource, 
                    indication = null, 
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            // Magical aura that appears when the card is revealed
            if (isFlipped) {
                AnimatedCosmicAura(
                    modifier = Modifier.matchParentSize(),
                    color1 = AccentGold.copy(alpha = 0.3f),
                    color2 = AccentBlue.copy(alpha = 0.2f),
                    durationMillis = 3500
                )
            }
            
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationY = rotation
                        cameraDistance = 14f * density
                    }
                    .clip(RoundedCornerShape(10.dp))
                    .border(
                        width = 1.5.dp,
                        brush = Brush.verticalGradient(
                            colors = if (isFlipped) listOf(
                                AccentGold.copy(alpha = 0.8f),
                                AccentGold.copy(alpha = 0.3f),
                                AccentGold.copy(alpha = 0.8f)
                            ) else listOf(
                                Color(0xFF3A2D5C),
                                Color(0xFF1E1535)
                            )
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
            if (isFlipped) {
                // ── CARD FRONT ──
                CardFrontFace(
                    card = card,
                    rotation = rotation,
                    isCompact = positionLabel != null
                )
            } else {
                // ── CARD BACK — Sacred Geometry ──
                CardBackFace()
            }
            } // Close inner Box
        }
    }
}

@Composable
private fun CardFrontFace(
    card: TarotCard,
    rotation: Float = 180f,
    isCompact: Boolean = false
) {
    val sheenProgress = ((rotation - 90f) / 90f).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { rotationY = 180f }
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF1A1228),
                        Color(0xFF0F0B1A),
                        Color(0xFF1A1228)
                    )
                )
            )
            .padding(if (isCompact) 6.dp else 12.dp)
    ) {
        // Specular gold leaf sweep overlay
        if (sheenProgress < 0.98f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                AccentGold.copy(alpha = 0.25f * (1f - sheenProgress)),
                                Color.White.copy(alpha = 0.40f * (1f - sheenProgress)),
                                Color.Transparent
                            ),
                            start = Offset(sheenProgress * 250f, 0f),
                            end = Offset((sheenProgress + 0.35f) * 250f, 400f)
                        )
                    )
            )
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Roman numeral
            Text(
                text = if (card.type == TarotType.MAJOR) toRoman(card.number) else card.number.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = AccentGold,
                letterSpacing = if (isCompact) 1.sp else 2.sp,
                fontSize = if (isCompact) 8.5.sp else 12.sp,
                fontWeight = FontWeight.Light,
                maxLines = 1
            )

            Spacer(modifier = Modifier.height(if (isCompact) 2.dp else 4.dp))

            // Golden divider
            Box(
                modifier = Modifier
                    .width(if (isCompact) 16.dp else 24.dp)
                    .height(0.5.dp)
                    .background(AccentGold.copy(alpha = 0.5f))
            )

            Spacer(modifier = Modifier.weight(1f))

            // Card sigil — Esoteric gold-leaf archetype artwork
            TarotCardArtwork(
                card = card,
                size = if (isCompact) 36.dp else 64.dp,
                modifier = Modifier.padding(vertical = if (isCompact) 2.dp else 4.dp)
            )

            Spacer(modifier = Modifier.weight(1f))

            // Card name
            Text(
                text = card.name.uppercase(),
                style = if (isCompact) {
                    MaterialTheme.typography.labelSmall.copy(
                        fontFamily = OrbitaraSerifFamily,
                        fontSize = 9.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.4.sp
                    )
                } else {
                    MaterialTheme.typography.serifHeadline.copy(
                        fontSize = 18.sp,
                        lineHeight = 22.sp,
                        letterSpacing = 0.8.sp
                    )
                },
                color = AccentIvory,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(if (isCompact) 2.dp else 4.dp))

            // Short meaning
            Text(
                text = card.shortMeaning,
                style = MaterialTheme.typography.labelSmall,
                color = LabelSecondary,
                textAlign = TextAlign.Center,
                lineHeight = if (isCompact) 9.5.sp else 14.sp,
                maxLines = if (isCompact) 1 else 2,
                fontSize = if (isCompact) 7.5.sp else 10.sp,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CardBackFace() {
    val infiniteTransition = rememberInfiniteTransition(label = "card_back")
    val rotAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(30000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "back_rot"
    )
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(4f, 4f)) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF1B1130),
                        Color(0xFF0D0820),
                        Color(0xFF1B1130)
                    )
                )
            )
    ) {
        // Sacred geometry Canvas
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val minDim = minOf(size.width, size.height)
            val gold = Color(0xFFD4A843)
            val dimGold = gold.copy(alpha = 0.15f)
            val midGold = gold.copy(alpha = 0.25f)

            // Outer frame border
            drawRoundRect(
                color = gold.copy(alpha = 0.35f),
                topLeft = Offset(4f, 4f),
                size = androidx.compose.ui.geometry.Size(size.width - 8f, size.height - 8f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f),
                style = Stroke(width = 1f)
            )

            // Inner frame
            drawRoundRect(
                color = gold.copy(alpha = 0.15f),
                topLeft = Offset(10f, 10f),
                size = androidx.compose.ui.geometry.Size(size.width - 20f, size.height - 20f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f),
                style = Stroke(
                    width = 0.5f,
                    pathEffect = dashEffect
                )
            )

            // Concentric rings
            rotate(rotAngle, Offset(cx, cy)) {
                drawCircle(
                    color = dimGold,
                    radius = minDim * 0.35f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 0.8f)
                )
                drawCircle(
                    color = midGold,
                    radius = minDim * 0.22f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 0.6f)
                )
                drawCircle(
                    color = dimGold,
                    radius = minDim * 0.12f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 0.5f)
                )

                // Starburst rays
                val rayCount = 12
                for (i in 0 until rayCount) {
                    val angle = (i * 360f / rayCount) * (Math.PI / 180f)
                    val innerR = minDim * 0.12f
                    val outerR = minDim * 0.35f
                    drawLine(
                        color = dimGold,
                        start = Offset(
                            cx + innerR * cos(angle).toFloat(),
                            cy + innerR * sin(angle).toFloat()
                        ),
                        end = Offset(
                            cx + outerR * cos(angle).toFloat(),
                            cy + outerR * sin(angle).toFloat()
                        ),
                        strokeWidth = 0.4f
                    )
                }
            }

            // Central diamond
            val dSize = minDim * 0.06f
            val diamondPath = androidx.compose.ui.graphics.Path().apply {
                moveTo(cx, cy - dSize)
                lineTo(cx + dSize, cy)
                lineTo(cx, cy + dSize)
                lineTo(cx - dSize, cy)
                close()
            }
            drawPath(diamondPath, color = gold.copy(alpha = 0.4f), style = Stroke(width = 0.8f))

            // Corner ornaments
            val ornR = 6f
            val ornOuter = gold.copy(alpha = 0.3f)
            val ornInner = gold.copy(alpha = 0.15f)
            val left = 16f
            val right = size.width - 16f
            val top = 16f
            val bottom = size.height - 16f

            drawCircle(color = ornOuter, radius = ornR, center = Offset(left, top), style = Stroke(width = 0.6f))
            drawCircle(color = ornInner, radius = ornR * 0.4f, center = Offset(left, top))
            drawCircle(color = ornOuter, radius = ornR, center = Offset(right, top), style = Stroke(width = 0.6f))
            drawCircle(color = ornInner, radius = ornR * 0.4f, center = Offset(right, top))
            drawCircle(color = ornOuter, radius = ornR, center = Offset(left, bottom), style = Stroke(width = 0.6f))
            drawCircle(color = ornInner, radius = ornR * 0.4f, center = Offset(left, bottom))
            drawCircle(color = ornOuter, radius = ornR, center = Offset(right, bottom), style = Stroke(width = 0.6f))
            drawCircle(color = ornInner, radius = ornR * 0.4f, center = Offset(right, bottom))
        }
    }
}
