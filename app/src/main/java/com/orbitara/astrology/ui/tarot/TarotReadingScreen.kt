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
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlin.math.cos
import kotlin.math.sin
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodaySecondaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.LocalMotionPreferences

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
    onNavigateBack: () -> Unit,
    onAskOracle: ((String) -> Unit)? = null,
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
    val alreadyDrawnToday = remember(spreadType) {
        if (spreadType == "daily") {
            // Restore today's saved card even when this screen is opened without passing
            // through TarotScreen first, so a re-open never draws a second daily card.
            TarotManager.initialize(context)
            TarotManager.lastDrawnCard.value
        } else {
            null
        }
    }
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

    val flippedStates = remember {
        mutableStateListOf(*Array(drawnCards.size) { alreadyDrawnToday != null })
    }
    val allFlipped = flippedStates.all { it }
    val motion = LocalMotionPreferences.current
    val c = rememberTodayColors()

    // The spread is shown as three labelled sections, each headed by its card.
    val spreadSections = remember(drawnCards) {
        drawnCards.mapIndexed { index, card ->
            ReadingSection(
                label = when (index) {
                    0 -> "Past"
                    1 -> "Present"
                    else -> "Future"
                },
                body = TarotReadingsDatabase.getReading(card.id),
                title = card.name,
            )
        }
    }

    var readingText by remember { mutableStateOf<String?>(null) }

    // Three cards start with the reader's question; the daily card needs none.
    var question by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var asked by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(spreadType == "daily") }
    val moonSign = remember {
        runCatching {
            PlanetaryTransitEngine.tropicalLongitudes(PlanetaryTransitEngine.julianDay())["Moon"]
                ?.let { com.orbitara.astrology.data.reports.WesternCharts.signOf(it) }
        }.getOrNull()
    }
    val synthesis = remember(drawnCards, question, asked) {
        if (spreadType == "daily") "" else TarotSynthesis.synthesize(question, drawnCards, moonSign)
    }
    var showShareStudio by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    if (showShareStudio && drawnCards.isNotEmpty()) com.orbitara.astrology.ui.components.ShareStudio(
        title = "A card worth keeping", subtitle = "Send a little perspective to someone you love.",
        cardType = "tarot_story", caption = "My card today. What does it bring to mind for you?",
        renderKey = drawnCards.first().id to readingText, onDismiss = { showShareStudio = false },
        allowNames = true, render = { names ->
            com.orbitara.astrology.ui.components.ShareableDailyStoryCard.createTarotStoryBitmap(
                context, userProfile.copy(name = if (names) userProfile.name else ""),
                drawnCards.first(), readingText.orEmpty(),
            )
        },
    )

    // Instant local reading — no network call, no loading spinner, no 8-second timeout.
    // Readings are pre-generated for all 78 cards in TarotReadingsDatabase.
    LaunchedEffect(allFlipped) {
        if (allFlipped && readingText == null) {
            com.orbitara.astrology.data.AnalyticsManager.logFeatureUsed("tarot")
            val isFreshReveal = alreadyDrawnToday == null
            if (isFreshReveal) {
                com.orbitara.astrology.utils.SoundEffectEngine.playUnlock()
                haptic.play(HapticFeedbackType.CelestialResonance)
            }
            readingText = if (spreadType == "daily") {
                drawnCards.firstOrNull()?.let { TarotReadingsDatabase.getReading(it.id) } ?: ""
            } else {
                spreadSections.joinToString("\n\n") { "${it.label}: ${it.title}\n${it.body}" }
            }
            if (isFreshReveal) haptic.play(HapticFeedbackType.Success)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OrbitaraTheme.colors.canvas)
    ) {
        EngravedSky(
            plate = com.orbitara.astrology.ui.components.sky.rememberSkyPlate("tarot"),
            modifier = Modifier.fillMaxSize(),
            // At the head of the page, above the cards: the reading below sits on plain paper.
            placement = SkyPlacement.HeaderEnd,
            intensity = 0.4f,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            com.orbitara.astrology.ui.components.IosNavigationBar(
                title = if (spreadType == "daily") "Card of the day" else "Three cards",
                onBack = onNavigateBack,
                modifier = Modifier.fillMaxWidth()
            )

            if (!asked) {
                TarotQuestionStep(
                    question = question,
                    onQuestionChange = { question = it.take(200) },
                    onDraw = {
                        haptic.play(HapticFeedbackType.Medium)
                        com.orbitara.astrology.utils.SoundEffectEngine.playCardFlip()
                        asked = true
                    },
                )
            } else {

            Spacer(modifier = Modifier.height(32.dp))

            if (spreadType != "daily" && question.isNotBlank()) {
                Text(
                    text = "\u201C${question.trim()}\u201D",
                    style = OrbitaraRitual.copy(fontSize = 21.sp, lineHeight = 27.sp),
                    color = c.inkSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 24.dp),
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
                        targetValue = if (flippedStates.getOrElse(index) { true }) 180f else 0f,
                        animationSpec = tween(
                            durationMillis = motion.duration(700),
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
                            if (index < flippedStates.size && !flippedStates[index]) {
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
                    val card = drawnCards[0]
                    Text(
                        text = card.name,
                        style = MaterialTheme.typography.serifDisplayMedium,
                        color = c.ink,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = card.shortMeaning,
                        style = OrbitaraRitual,
                        color = c.inkSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                    Spacer(modifier = Modifier.height(28.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TodayHairline(modifier = Modifier.weight(1f))
                    com.orbitara.astrology.ui.components.DataInfoButton(
                        com.orbitara.astrology.ui.components.DataInfos.tarot
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))

                if (spreadType == "daily") {
                    TarotReadingBody(
                        reading = readingText ?: "",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    )
                } else {
                    TarotReadingSections(
                        sections = spreadSections,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    )
                    if (synthesis.isNotBlank()) {
                        TarotTogether(
                            synthesis = synthesis,
                            onAsk = onAskOracle?.let { ask -> { ask(TarotSynthesis.askPrompt(question, drawnCards)) } },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        )
                    }
                }

                // Sharing makes a single-card story image, so it is offered for the daily card
                // only; on a spread it would share one card out of three.
                if (spreadType == "daily" && drawnCards.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(32.dp))
                    com.orbitara.astrology.ui.components.ShareMomentCard(
                        title = "Who needs these words today?",
                        body = "Your card might start the conversation they needed. Make it a story or send it just to them.",
                        action = "Share a little perspective",
                        onClick = { showShareStudio = true },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                Spacer(modifier = Modifier.height(80.dp))
            }
            }
        }
    }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// TAROT CARD — engraved back, serif front, theme colours in both modes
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
                color = OrbitaraTheme.colors.accentGold,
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

        val palette = OrbitaraTheme.colors
        Box(
            modifier = Modifier
                .widthIn(max = 240.dp)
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationY = rotation
                        cameraDistance = 14f * density
                    }
                    .clip(RoundedCornerShape(10.dp))
                    .border(
                        width = 1.dp,
                        color = palette.accentGold.copy(alpha = if (isFlipped) 0.70f else 0.45f),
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
                // ── CARD BACK ──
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
    val palette = OrbitaraTheme.colors

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { rotationY = 180f }
            .background(palette.cardElevated)
            .padding(if (isCompact) 6.dp else 12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Roman numeral
            Text(
                text = if (card.type == TarotType.MAJOR) toRoman(card.number) else card.number.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = palette.accentGold,
                letterSpacing = if (isCompact) 1.sp else 2.sp,
                fontSize = if (isCompact) 8.5.sp else 12.sp,
                fontWeight = FontWeight.Light,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(if (isCompact) 2.dp else 4.dp))

            // Golden divider
            Box(
                modifier = Modifier
                    .width(if (isCompact) 16.dp else 24.dp)
                    .height(0.5.dp)
                    .background(palette.accentGold.copy(alpha = 0.5f))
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
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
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
                color = palette.textPrimary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(if (isCompact) 2.dp else 4.dp))

            // Short meaning
            Text(
                text = card.shortMeaning,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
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
    val palette = OrbitaraTheme.colors
    val gold = palette.accentGold

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.cardElevated)
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val minDim = minOf(size.width, size.height)
            val inset = 4.dp.toPx()
            val innerInset = 9.dp.toPx()

            // Outer frame
            drawRoundRect(
                color = gold.copy(alpha = 0.40f),
                topLeft = Offset(inset, inset),
                size = androidx.compose.ui.geometry.Size(size.width - inset * 2f, size.height - inset * 2f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx()),
                style = Stroke(width = 0.8.dp.toPx())
            )

            // Inner frame
            drawRoundRect(
                color = gold.copy(alpha = 0.20f),
                topLeft = Offset(innerInset, innerInset),
                size = androidx.compose.ui.geometry.Size(size.width - innerInset * 2f, size.height - innerInset * 2f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()),
                style = Stroke(width = 0.5.dp.toPx())
            )

            // Concentric rings, still
            drawCircle(
                color = gold.copy(alpha = 0.30f),
                radius = minDim * 0.32f,
                center = Offset(cx, cy),
                style = Stroke(width = 0.7.dp.toPx())
            )
            drawCircle(
                color = gold.copy(alpha = 0.45f),
                radius = minDim * 0.20f,
                center = Offset(cx, cy),
                style = Stroke(width = 0.7.dp.toPx())
            )

            // Central diamond
            val dSize = minDim * 0.06f
            val diamondPath = androidx.compose.ui.graphics.Path().apply {
                moveTo(cx, cy - dSize)
                lineTo(cx + dSize, cy)
                lineTo(cx, cy + dSize)
                lineTo(cx - dSize, cy)
                close()
            }
            drawPath(diamondPath, color = gold.copy(alpha = 0.55f), style = Stroke(width = 0.8.dp.toPx()))
        }
    }
}

/** Before three cards: what the reader wants to ask, typed or picked from a few common ones. */
@Composable
internal fun TarotQuestionStep(question: String, onQuestionChange: (String) -> Unit, onDraw: () -> Unit) {
    val c = rememberTodayColors()
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        Spacer(Modifier.height(32.dp))
        com.orbitara.astrology.ui.home.today.TodayEyebrow("Three cards")
        Spacer(Modifier.height(10.dp))
        Text("What's on your mind?", style = MaterialTheme.typography.serifDisplayMedium, color = c.ink)
        Spacer(Modifier.height(22.dp))
        androidx.compose.foundation.text.BasicTextField(
            value = question,
            onValueChange = onQuestionChange,
            textStyle = OrbitaraRitual.copy(fontSize = 21.sp, lineHeight = 28.sp, color = c.ink),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(c.gold),
            maxLines = 4,
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            decorationBox = { field ->
                Box {
                    if (question.isEmpty()) {
                        Text("Love, work, or a choice you're facing", style = OrbitaraRitual.copy(fontSize = 21.sp, lineHeight = 28.sp), color = c.inkMuted)
                    }
                    field()
                }
            },
        )
        TodayHairline()
        Spacer(Modifier.height(28.dp))
        com.orbitara.astrology.ui.home.today.TodayEyebrow("Or begin with", color = c.inkMuted)
        Spacer(Modifier.height(10.dp))
        TodayHairline()
        TarotSynthesis.SUGGESTIONS.forEach { idea ->
            Text(
                idea,
                style = TodayBody.copy(fontSize = 16.sp),
                color = c.ink,
                modifier = Modifier.fillMaxWidth().pressable { onQuestionChange(idea) }.padding(vertical = 14.dp),
            )
            TodayHairline()
        }
        Spacer(Modifier.height(32.dp))
        com.orbitara.astrology.ui.home.today.TodayPrimaryPill(
            text = if (question.isBlank()) "Draw without a question" else "Shuffle and draw",
            onClick = onDraw,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(40.dp))
    }
}

/** After three cards: the paragraph that reads them together, and a way to take it to Ask. */
@Composable
internal fun TarotTogether(synthesis: String, onAsk: (() -> Unit)?, modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    Column(modifier) {
        Spacer(Modifier.height(32.dp))
        TodayHairline()
        Spacer(Modifier.height(22.dp))
        com.orbitara.astrology.ui.home.today.TodayEyebrow("The three together")
        Spacer(Modifier.height(10.dp))
        Text(
            synthesis,
            style = androidx.compose.ui.text.TextStyle(fontFamily = OrbitaraNoteFamily, fontSize = 18.sp, lineHeight = 29.sp),
            color = c.ink,
        )
        if (onAsk != null) {
            Spacer(Modifier.height(24.dp))
            com.orbitara.astrology.ui.home.today.TodayPrimaryPill("Read it against my chart", onClick = onAsk, modifier = Modifier.fillMaxWidth())
        }
    }
}
