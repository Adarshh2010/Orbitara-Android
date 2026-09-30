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
 * Black and white on purpose: the selected topic is a solid ink pill, everything else is
 * outlined type. The page's colour comes from the sky behind it, not from the controls.
 */
@Composable
fun DailyQuestionCard(
    questions: List<RecommendedQuestions.QuestionCard>,
    onAsk: (String) -> Unit,
    modifier: Modifier = Modifier,
    gender: String = "",
    dayOfYear: Int = LocalDate.now().dayOfYear,
    /** The onboarding goal; the topic list opens on the area it matches. */
    goal: String = "",
) {
    val c = rememberTodayColors()
    val motion = LocalMotionPreferences.current
    val isPremium = SubscriptionManager.isPremiumUser.value

    // A new order every time Home is opened, every time a topic is chosen, and on the button.
    // Plain remember, not rememberSaveable: coming back to the tab should feel fresh.
    var shuffle by remember { mutableIntStateOf(Random.nextInt(0, 997)) }
    var topicSeed by remember { mutableIntStateOf(Random.nextInt(0, 997)) }
    var spins by remember { mutableIntStateOf(0) }
    var topic by rememberSaveable { mutableStateOf(RecommendedQuestions.categoryForGoal(goal)) }
    var expanded by remember(topic, topicSeed) { mutableStateOf(false) }

    val featured = questions.getOrNull(if (questions.isEmpty()) 0 else shuffle % questions.size)
    val topics = remember { InsightCategory.entries.toList() }
    val topicQuestions = remember(topic, topicSeed, gender, dayOfYear) {
        RecommendedQuestions.questionsForCategory(
            category = topic,
            dayOfYear = dayOfYear + topicSeed * 53,
            gender = gender,
        ).take(10)
    }

    val sendNow: (String, InsightCategory) -> Unit = { question, category ->
        SubscriptionManager.autoSubmitQuestion.value = question
        SubscriptionManager.autoCategory.value = when (category) {
            // Tab names from AskQuestionBank.askTabs, so the question lands on a real tab.
            // Intimacy has its own (Pro) tab and never asks for "your person".
            InsightCategory.LOVE -> "Love"
            InsightCategory.INTIMACY -> "Intimacy"
            InsightCategory.WORK, InsightCategory.PRESSURE -> "Career"
            else -> "Growth"
        }
        onAsk("")
    }

    val spin by animateFloatAsState(
        targetValue = spins * 360f,
        animationSpec = if (motion.reduceMotion) tween(0) else spring(Spring.DampingRatioNoBouncy, Spring.StiffnessLow),
        label = "shuffle_spin",
    )

    // A quiet prompt on the open page, not a boxed widget.
    Column(modifier = modifier.fillMaxWidth()) {
        // ── Header: title and shuffle ──
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { TodayEyebrow("Ask the astrologer") }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .pressable(role = Role.Button, onClick = {
                        shuffle = (shuffle + 1 + Random.nextInt(0, 5)) % 997
                        topicSeed = (topicSeed + 1 + Random.nextInt(0, 5)) % 997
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
                        style = OrbitaraRitual.copy(fontSize = 26.sp, lineHeight = 35.sp),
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
                            topicSeed = Random.nextInt(0, 997)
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
                            tint = c.inkMuted,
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

/** Which part of life the featured question is about. */
@Composable
private fun TopicTag(category: InsightCategory) {
    val c = rememberTodayColors()
    Text(
        text = category.displayName.lowercase().replaceFirstChar { it.uppercase() },
        style = TodayCaption.copy(fontWeight = FontWeight.Medium, fontSize = 13.sp),
        color = c.inkMuted,
    )
}

/**
 * Black and white only. The selected topic is printed solid (ink fill, paper text), the
 * rest are outlined: the same pill language as the primary button, so the card has one
 * vocabulary instead of a rainbow.
 */
@Composable
private fun TopicChip(
    category: InsightCategory,
    selected: Boolean,
    locked: Boolean,
    onClick: () -> Unit,
) {
    val c = rememberTodayColors()
    val fill by animateColorAsState(
        if (selected) c.primaryFill else androidx.compose.ui.graphics.Color.Transparent,
        tween(220),
        label = "chip_fill",
    )
    val text by animateColorAsState(if (selected) c.primaryInk else c.inkSecondary, tween(220), label = "chip_text")
    Row(
        modifier = Modifier
            .height(38.dp)
            .clip(CircleShape)
            .background(fill)
            .border(0.8.dp, if (selected) androidx.compose.ui.graphics.Color.Transparent else c.hairline.copy(alpha = if (c.isDark) 0.8f else 1f), CircleShape)
            .pressable(role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = category.displayName,
            style = TodayBody.copy(fontSize = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
            color = text,
        )
        if (locked) {
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "Pro",
                tint = c.inkMuted,
                modifier = Modifier.size(12.dp),
            )
        }
    }
}

/** Matches Today's page inset (TodayHomeScreen pads the flow by 24dp). */
private val CardInset = 24.dp

/** Lets the topic row scroll under the page's side padding, out to the screen edges. */
private fun Modifier.bleed(inset: Dp): Modifier = layout { measurable, constraints ->
    val px = inset.roundToPx()
    val placeable = measurable.measure(constraints.copy(maxWidth = constraints.maxWidth + px * 2))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-px, 0) }
}
