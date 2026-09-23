package com.orbitara.astrology.ui.home.today

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.RecommendedQuestions
import com.orbitara.astrology.data.RecommendedQuestions.InsightCategory
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.utils.LocalMotionPreferences
import java.time.LocalDate
import kotlin.random.Random

/**
 * Ask the astrologer: one featured question, then every area of life with its own set.
 *
 * - The featured question changes daily and on shuffle.
 * - Topics (Self, Love, Work, Pressure, Communication, Creativity, Spirituality, Intimacy)
 *   each carry 8 to 10 questions, written separately for men and women where it matters
 *   (RecommendedQuestions.questionsForCategory). Five show; the rest are one tap away.
 * - The order shuffles on every visit and again on the refresh button, so the list never
 *   reads as the same menu twice.
 * - Every question is sent straight to the astrologer, no retyping. Intimacy is Pro.
 *
 * Each topic has its own pigment (TodayPalette): a dot on its chip and the arrow on its
 * questions. That is the only colour on the card, which is what keeps it from looking loud.
 */
@Composable
fun DailyQuestionCard(
    questions: List<RecommendedQuestions.QuestionCard>,
    onAsk: (String) -> Unit,
    modifier: Modifier = Modifier,
    gender: String = "",
    dayOfYear: Int = LocalDate.now().dayOfYear,
) {
    val c = rememberTodayColors()
    val motion = LocalMotionPreferences.current
    val isPremium = SubscriptionManager.isPremiumUser.value

    // A new order every visit; the button reshuffles on demand.
    var shuffle by rememberSaveable { mutableIntStateOf(Random.nextInt(0, 997)) }
    var spins by remember { mutableIntStateOf(0) }
    var topic by rememberSaveable { mutableStateOf(InsightCategory.SELF) }
    var expanded by rememberSaveable(topic, shuffle) { mutableStateOf(false) }

    val featured = questions.getOrNull(if (questions.isEmpty()) 0 else shuffle % questions.size)
    val topics = remember { InsightCategory.entries.toList() }
    val topicQuestions = remember(topic, shuffle, gender, dayOfYear) {
        RecommendedQuestions.questionsForCategory(
            category = topic,
            dayOfYear = dayOfYear + shuffle * 53,
            gender = gender,
        ).take(10)
    }

    val sendNow: (String, InsightCategory) -> Unit = { question, category ->
        SubscriptionManager.autoSubmitQuestion.value = question
        SubscriptionManager.autoCategory.value = when (category) {
            InsightCategory.LOVE, InsightCategory.INTIMACY -> "Love"
            InsightCategory.WORK, InsightCategory.PRESSURE -> "Career"
            InsightCategory.SPIRITUALITY -> "Spirituality"
            else -> "Astrology"
        }
        onAsk("")
    }

    val spin by animateFloatAsState(
        targetValue = spins * 360f,
        animationSpec = if (motion.reduceMotion) tween(0) else spring(Spring.DampingRatioNoBouncy, Spring.StiffnessLow),
        label = "shuffle_spin",
    )

    TodayCard(modifier = modifier) {
        // ── Header: title and shuffle ──
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { TodayEyebrow("Ask the astrologer") }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .pressable(role = Role.Button, onClick = {
                        shuffle = (shuffle + 1 + Random.nextInt(0, 5)) % 997
                        spins += 1
                    })
                    .semantics { contentDescription = "Shuffle questions" },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .border(0.8.dp, c.hairline.copy(alpha = if (c.isDark) 0.7f else 1f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = c.inkSecondary,
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer { rotationZ = spin },
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        // ── Featured question ──
        if (featured != null) {
            AnimatedContent(
                targetState = featured,
                transitionSpec = {
                    if (motion.reduceMotion) fadeIn(tween(120)) togetherWith fadeOut(tween(90))
                    else (fadeIn(tween(300, delayMillis = 80)) + slideInVertically(tween(380)) { it / 8 }) togetherWith
                        fadeOut(tween(140))
                },
                label = "featured_question",
            ) { card ->
                Column {
                    Text(
                        text = "“${card.question}”",
                        style = OrbitaraRitual.copy(fontSize = 22.sp, lineHeight = 31.sp),
                        color = c.ink,
                    )
                    Spacer(Modifier.height(10.dp))
                    TopicTag(card.category)
                }
            }
            Spacer(Modifier.height(18.dp))
            TodayPrimaryPill(text = "Ask this", onClick = { sendNow(featured.question, featured.category) })
        }

        // ── Topics ──
        Spacer(Modifier.height(26.dp))
        Text(
            text = "Explore by topic",
            style = TodayBody.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
            color = c.ink,
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .bleed(CardInset)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = CardInset),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            topics.forEach { category ->
                val locked = category.isPremiumOnly && !isPremium
                TopicChip(
                    category = category,
                    selected = category == topic,
                    locked = locked,
                    onClick = {
                        if (locked) {
                            SubscriptionManager.showPaywall(
                                com.orbitara.astrology.data.PaywallContext.FeatureGate("Intimacy Questions")
                            )
                        } else {
                            topic = category
                        }
                    },
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        AnimatedContent(
            targetState = Triple(topic, topicQuestions, expanded),
            transitionSpec = {
                if (motion.reduceMotion || initialState.first == targetState.first && initialState.second == targetState.second) {
                    fadeIn(tween(160)) togetherWith fadeOut(tween(90))
                } else {
                    (fadeIn(tween(260, delayMillis = 60)) + slideInVertically(tween(320)) { it / 14 }) togetherWith
                        fadeOut(tween(120))
                }
            },
            label = "topic_questions",
        ) { (category, list, open) ->
            val tint = TodayPalette.category(category, c.isDark)
            Column {
                val shown = if (open) list else list.take(5)
                shown.forEachIndexed { i, question ->
                    if (i > 0) TodayHairline()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pressable(role = Role.Button, onClick = { sendNow(question, category) })
                            .semantics { contentDescription = "Ask: $question" }
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = question,
                            style = TodayBody.copy(fontSize = 16.sp, lineHeight = 23.sp),
                            color = c.ink,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(14.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
                if (list.size > 5) {
                    TodayHairline()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pressable(role = Role.Button, onClick = { expanded = !open })
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (open) "Show fewer" else "${list.size - 5} more about ${category.displayName.lowercase()}",
                            style = TodayCaption.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                            color = c.inkSecondary,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = c.inkSecondary,
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer { rotationZ = if (open) 180f else 0f },
                        )
                    }
                }
            }
        }

        // ── Anything else ──
        Spacer(Modifier.height(10.dp))
        TodayHairline()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pressable(role = Role.Button, onClick = { onAsk("") })
                .padding(top = 16.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Or ask about anything on your mind",
                style = TodayBody.copy(fontSize = 15.sp),
                color = c.inkSecondary,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = c.gold,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** Topic name with its pigment dot, under the featured question. */
@Composable
private fun TopicTag(category: InsightCategory) {
    val c = rememberTodayColors()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(TodayPalette.category(category, c.isDark)),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = category.displayName,
            style = TodayCaption.copy(fontWeight = FontWeight.Medium),
            color = c.inkMuted,
        )
    }
}

@Composable
private fun TopicChip(
    category: InsightCategory,
    selected: Boolean,
    locked: Boolean,
    onClick: () -> Unit,
) {
    val c = rememberTodayColors()
    val tint = TodayPalette.category(category, c.isDark)
    val fill by animateColorAsState(
        if (selected) tint.copy(alpha = if (c.isDark) 0.20f else 0.13f) else androidx.compose.ui.graphics.Color.Transparent,
        label = "chip_fill",
    )
    val edge by animateColorAsState(
        if (selected) tint.copy(alpha = if (c.isDark) 0.75f else 0.65f) else c.hairline.copy(alpha = if (c.isDark) 0.7f else 1f),
        label = "chip_edge",
    )
    Row(
        modifier = Modifier
            .height(38.dp)
            .clip(CircleShape)
            .background(fill)
            .border(0.8.dp, edge, CircleShape)
            .pressable(role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(tint),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = category.displayName,
            style = TodayBody.copy(fontSize = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
            color = if (selected) c.ink else c.inkSecondary,
        )
        if (locked) {
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "Pro",
                tint = c.gold,
                modifier = Modifier.size(12.dp),
            )
        }
    }
}

/** Matches TodayCard's default content padding. */
private val CardInset = 22.dp

/** Lets a scrolling row run under the card's padding to its edges. */
private fun Modifier.bleed(inset: Dp): Modifier = layout { measurable, constraints ->
    val px = inset.roundToPx()
    val placeable = measurable.measure(constraints.copy(maxWidth = constraints.maxWidth + px * 2))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-px, 0) }
}
