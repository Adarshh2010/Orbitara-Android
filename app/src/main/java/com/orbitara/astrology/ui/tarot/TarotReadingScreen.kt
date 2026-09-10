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
            TarotManager.consumeDailyDraw(context, drawnCards[0])
        }
    }

    val flippedStates = remember { mutableStateListOf(*Array(cardCount) { false }) }
    val allFlipped = flippedStates.all { it }

    var readingText by remember { mutableStateOf<String?>(null) }
    var isLoadingReading by remember { mutableStateOf(false) }

    LaunchedEffect(allFlipped) {
        if (allFlipped && readingText == null) {
            com.orbitara.astrology.utils.SoundEffectEngine.playUnlock()
            haptic.play(HapticFeedbackType.CelestialResonance)
            isLoadingReading = true
            try {
                val res = kotlinx.coroutines.withTimeoutOrNull(8000L) {
                    CosmicOracleManager.generateTarotReading(
                        userProfile, drawnCards, spreadType, context
                    )
                }
                readingText = res ?: if (spreadType == "daily") {
                    "Today: ${drawnCards[0].name}\n\n${drawnCards[0].detailedMeaning}\n\nThis card invites mindfulness in your interactions today."
                } else {
                    "Past: ${drawnCards[0].name}\n${drawnCards[0].detailedMeaning}\n\nPresent: ${drawnCards[1].name}\n${drawnCards[1].detailedMeaning}\n\nFuture: ${drawnCards[2].name}\n${drawnCards[2].detailedMeaning}\n\nTogether: These cards align with your planetary energies to highlight growth and clarity."
                }
            } catch (_: Exception) {
                readingText = if (spreadType == "daily") {
                    "Today: ${drawnCards[0].name}\n\n${drawnCards[0].detailedMeaning}"
                } else {
                    "Past: ${drawnCards[0].name}\n${drawnCards[0].detailedMeaning}\n\nPresent: ${drawnCards[1].name}\n${drawnCards[1].detailedMeaning}\n\nFuture: ${drawnCards[2].name}\n${drawnCards[2].detailedMeaning}"
                }
            } finally {
                isLoadingReading = false
                haptic.play(HapticFeedbackType.Success)
            }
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
        com.orbitara.astrology.ui.components.StarfieldBackground(modifier = Modifier.fillMaxSize())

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
            if (allFlipped) {
                if (isLoadingReading) {
                    CosmicThinkingIndicator(modifier = Modifier.size(56.dp))
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        // "The Oracle channels the cosmic energies..." claimed a process that is
                        // not happening and set the same theatrical register the reading prompt
                        // was rewritten to remove. This says what is actually going on.
                        text = "Reading your cards against your chart\u2026",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LabelSecondary,
                        letterSpacing = 0.3.sp
                    )
                } else if (readingText != null) {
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
                    Spacer(modifier = Modifier.height(20.dp))

                    // ── Celestial Synthesis Provenance Badge ──
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color(0xFF1B1430),
                                        Color(0xFF110C22)
                                    )
                                )
                            )
                            .border(
                                1.dp,
                                Brush.horizontalGradient(
                                    listOf(
                                        AccentGold.copy(alpha = 0.45f),
                                        AccentPurple.copy(alpha = 0.35f)
                                    )
                                ),
                                RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(AccentGold.copy(alpha = 0.15f))
                                    .border(1.dp, AccentGold.copy(alpha = 0.35f), androidx.compose.foundation.shape.CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Style,
                                    contentDescription = null,
                                    tint = LabelPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "CELESTIAL SYNTHESIS",
                                    style = OrbitaraEyebrow,
                                    color = AccentGold,
                                    fontSize = 10.sp
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Synthesized against your ${userProfile.zodiacSign?.name ?: "Natal"} chart & active planetary transits",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LabelSecondary,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))

                    // Structured sections rather than a typewriter over the whole string.
                    TarotReadingBody(
                        reading = readingText!!,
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
                CardFrontFace(card, rotation)
            } else {
                // ── CARD BACK — Sacred Geometry ──
                CardBackFace()
            }
            } // Close inner Box
        }
    }
}

@Composable
private fun CardFrontFace(card: TarotCard, rotation: Float = 180f) {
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
            .padding(10.dp)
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
                letterSpacing = 2.sp,
                fontWeight = FontWeight.Light
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Golden divider
            Box(
                modifier = Modifier
                    .width(24.dp)
                    .height(0.5.dp)
                    .background(AccentGold.copy(alpha = 0.5f))
            )

            Spacer(modifier = Modifier.weight(1f))

            // Card sigil — Esoteric gold-leaf archetype artwork
            TarotCardArtwork(
                card = card,
                size = 68.dp,
                modifier = Modifier.padding(vertical = 4.dp)
            )

            Spacer(modifier = Modifier.weight(1f))

            // Card name
            Text(
                text = card.name.uppercase(),
                style = MaterialTheme.typography.serifHeadline,
                color = AccentIvory,
                textAlign = TextAlign.Center,
                letterSpacing = 0.8.sp,
                lineHeight = 16.sp,
                maxLines = 3
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Short meaning
            Text(
                text = card.shortMeaning,
                style = MaterialTheme.typography.labelSmall,
                color = LabelSecondary,
                textAlign = TextAlign.Center,
                lineHeight = 13.sp,
                maxLines = 2,
                fontSize = 9.sp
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
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))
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
            listOf(
                Offset(16f, 16f), Offset(size.width - 16f, 16f),
                Offset(16f, size.height - 16f), Offset(size.width - 16f, size.height - 16f)
            ).forEach { pos ->
                drawCircle(color = gold.copy(alpha = 0.3f), radius = ornR, center = pos, style = Stroke(width = 0.6f))
                drawCircle(color = gold.copy(alpha = 0.15f), radius = ornR * 0.4f, center = pos)
            }
        }
    }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// TYPEWRITER TEXT
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

@Composable
fun TypewriterText(text: String, modifier: Modifier = Modifier) {
    var displayedText by remember { mutableStateOf("") }

    LaunchedEffect(text) {
        displayedText = ""
        for (i in text.indices) {
            displayedText += text[i]
            delay(18)
        }
    }

    Text(
        text = displayedText,
        style = MaterialTheme.typography.serifBody.copy(
            color = LabelPrimary,
            lineHeight = 28.sp,
            letterSpacing = 0.2.sp
        ),
        modifier = modifier
    )
}
