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
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.*
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
    val isDaily = spreadType == "daily"
    val day = com.orbitara.astrology.utils.rememberTodayKey()
    val epoch = AccountScopedData.epoch.intValue
    val session = remember(day, epoch) { TarotManager.session() }
    val hasAccess = isDaily || SubscriptionManager.isPremiumUser.value
    val catalog = remember { FULL_TAROT_DECK.associateBy(TarotCard::id) }
    var storedSpread by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var draft by remember(session.spreadKey) { mutableStateOf("") }
    val spread = if (hasAccess && !isDaily) TarotSpreadDraft.restore(storedSpread, session.spreadKey, catalog.keys) else null
    var daily by remember(session) { mutableStateOf<TarotManager.DailyDraw?>(null) }
    var dailyRevealed by remember(session) { mutableStateOf(false) }
    var dailyFailed by remember(session) { mutableStateOf(false) }
    var requestedDay by remember(session.spreadKey) { mutableStateOf(session.day) }
    var attempt by remember(session) { mutableIntStateOf(0) }
    LaunchedEffect(session.spreadKey, hasAccess) {
        if (!hasAccess || storedSpread.firstOrNull() != session.spreadKey) storedSpread = arrayListOf()
    }
    LaunchedEffect(session, isDaily, attempt, requestedDay) {
        if (!isDaily || requestedDay != session.day) return@LaunchedEffect
        dailyFailed = false
        val resolved = withContext(Dispatchers.IO) { runCatching { TarotManager.drawDaily(context, session) }.getOrNull() }
        if (TarotManager.session() == session) {
            daily = resolved
            dailyRevealed = resolved?.restored == true
            dailyFailed = resolved == null
        }
    }
    val drawnCards = if (isDaily) listOfNotNull(daily?.card) else spread?.cardIDs?.mapNotNull(catalog::get).orEmpty()
    val revealMask = if (isDaily) (if (dailyRevealed) 1 else 0) else spread?.revealMask ?: 0
    val allFlipped = drawnCards.isNotEmpty() && revealMask == (1 shl drawnCards.size) - 1
    val question = spread?.question.orEmpty()
    val motion = LocalMotionPreferences.current
    val c = rememberTodayColors()

    // The spread is shown as three labelled sections, each headed by its card.
    val spreadSections = remember(drawnCards) {
        drawnCards.mapIndexed { index, card ->
            val position = listOf("Past", "Present", "Future")[index]
            ReadingSection(
                label = position,
                body = TarotReadingsDatabase.getSpreadReading(card.id, position.lowercase()),
                title = card.name,
            )
        }
    }

    val readingText = if (isDaily && allFlipped) daily?.let { TarotReadingsDatabase.getReading(it.card.id) } else null
    val synthesis = remember(drawnCards, question, spread?.moonSign, allFlipped) {
        if (isDaily || !allFlipped) "" else TarotSynthesis.synthesize(question, drawnCards, spread?.moonSign)
    }
    var showShareStudio by remember(session) { mutableStateOf(false) }
    if (showShareStudio && isDaily && allFlipped && drawnCards.isNotEmpty()) com.orbitara.astrology.ui.components.ShareStudio(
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

    // Readings are pre-generated for all 78 cards in TarotReadingsDatabase.
    LaunchedEffect(allFlipped) {
        if (allFlipped) {
            com.orbitara.astrology.data.AnalyticsManager.logFeatureUsed("tarot")
            val isFreshReveal = daily?.restored != true
            if (isFreshReveal) {
                com.orbitara.astrology.utils.SoundEffectEngine.playUnlock()
                haptic.play(HapticFeedbackType.CelestialResonance)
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

            if (!hasAccess) {
                Text("Three-card Tarot is part of Pro.", style = TodayBody, color = c.inkSecondary)
                TodaySecondaryPill("Return to Tarot", onClick = onNavigateBack)
            } else if (isDaily && drawnCards.isEmpty()) {
                if (requestedDay != session.day) {
                    TodaySecondaryPill("Draw today's card", onClick = { requestedDay = session.day })
                } else if (dailyFailed) {
                    Text("Couldn't keep today's card. Please try again.", style = TodayBody, color = c.inkSecondary)
                    TodaySecondaryPill("Try drawing today's card again", onClick = { attempt++ })
                } else {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), color = c.gold)
                }
            } else if (!isDaily && spread == null) {
                TarotQuestionStep(
                    question = draft,
                    onQuestionChange = { draft = it.take(200) },
                    onDraw = {
                        if (TarotManager.session() == session && SubscriptionManager.isPremiumUser.value &&
                            TarotSpreadDraft.restore(storedSpread, session.spreadKey, catalog.keys) == null) {
                            val moon = PlanetaryTransitEngine.tropicalLongitudeOf("Moon", PlanetaryTransitEngine.julianDay())
                                ?.let(com.orbitara.astrology.data.reports.WesternCharts::signOf)
                            val ids = TarotManager.drawRandomCards(3).map(TarotCard::id)
                            storedSpread = TarotSpreadDraft(draft.trim(), ids, moon).save(session.spreadKey)
                            haptic.play(HapticFeedbackType.Medium)
                            com.orbitara.astrology.utils.SoundEffectEngine.playCardFlip()
                        }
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
            val stacked = LocalDensity.current.fontScale >= 1.5f && !isDaily
            val cardViews: @Composable (Modifier) -> Unit = { cardModifier ->
                drawnCards.forEachIndexed { index, card ->
                    val revealed = revealMask and (1 shl index) != 0
                    val rotation by animateFloatAsState(
                        targetValue = if (revealed) 180f else 0f,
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
                            if (!revealed && TarotManager.session() == session &&
                                (isDaily || SubscriptionManager.isPremiumUser.value)) {
                                com.orbitara.astrology.utils.HapticManager.performTarotDraw(context)
                                com.orbitara.astrology.utils.SoundEffectEngine.playCardFlip()
                                if (isDaily) {
                                    dailyRevealed = true
                                } else {
                                    TarotSpreadDraft.restore(storedSpread, session.spreadKey, catalog.keys)?.let { current ->
                                        storedSpread = current.copy(revealMask = current.revealMask or (1 shl index)).save(session.spreadKey)
                                    }
                                }
                            }
                        },
                        modifier = cardModifier.padding(horizontal = 6.dp),
                        revealed = revealed,
                    )
                    if (stacked && revealed) {
                        Text(card.name, style = TodayBody, color = c.ink, textAlign = TextAlign.Center)
                        Text(card.shortMeaning, style = OrbitaraRitual, color = c.inkSecondary, textAlign = TextAlign.Center)
                    }
                }
            }
            if (stacked) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    cardViews(Modifier.widthIn(max = 240.dp))
                }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    cardViews(Modifier.weight(1f))
                }
            }

            Spacer(modifier = Modifier.height(40.dp))

            // ── Reading Reveal ──
            if (allFlipped) {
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
                    val card = drawnCards.first()
                    if (card.howToUseToday.isNotBlank()) {
                        Spacer(Modifier.height(22.dp))
                        Text("Today", style = OrbitaraEyebrow, color = c.gold, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))
                        Text(card.howToUseToday, style = com.orbitara.astrology.ui.home.today.TodayReading, color = c.ink,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))
                    }
                    if (card.questionToSitWith.isNotBlank()) {
                        Spacer(Modifier.height(22.dp))
                        Text(card.questionToSitWith, style = OrbitaraRitual, color = c.ink,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))
                    }
                    if (onAskOracle != null) {
                        Spacer(Modifier.height(22.dp))
                        TodaySecondaryPill("Ask about it", onClick = {
                            if (TarotManager.session() == session) {
                                onAskOracle("I drew ${card.name} as my card for today. ${card.shortMeaning}. What does it bring up for me right now, based on my chart?")
                            }
                        })
                    }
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
                            onAsk = onAskOracle?.let { ask -> {
                                if (TarotManager.session() == session && SubscriptionManager.isPremiumUser.value) {
                                    ask(TarotSynthesis.askPrompt(question, drawnCards))
                                }
                            } },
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
                        onClick = { if (TarotManager.session() == session) showShareStudio = true },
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
    modifier: Modifier = Modifier,
    revealed: Boolean = rotation > 90f,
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
                .semantics(mergeDescendants = true) {
                    contentDescription = if (revealed) "${card.name}. ${card.shortMeaning}"
                    else "${positionLabel?.lowercase()?.replaceFirstChar(Char::uppercase) ?: "Daily"} card, face down"
                }
                .then(if (revealed) Modifier else Modifier.clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClickLabel = "Reveal card",
                    onClick = onClick,
                )),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clearAndSetSemantics { }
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
                style = com.orbitara.astrology.theme.OrbitaraTitle.copy(fontSize = 21.sp, lineHeight = 26.sp),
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
