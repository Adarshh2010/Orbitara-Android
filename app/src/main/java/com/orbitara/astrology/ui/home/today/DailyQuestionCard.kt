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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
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
import com.orbitara.astrology.theme.OrbitaraHeroHeadline
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import androidx.compose.ui.text.TextStyle
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.utils.LocalMotionPreferences
import java.time.LocalDate
import kotlin.random.Random
import com.orbitara.astrology.ui.components.OrbitaraIcons

/**
 * Ask the astrologer: one featured question, then every area of life with its own set.
 *
 * - The featured question changes daily and on shuffle.
 * - Topics (Love, Career, Money, Future, You, Family, Mind, Intimacy) each carry real-life
 *   questions from the shared Ask bank, plus lines written separately for men and women
 *   (RecommendedQuestions.questionsForCategory). Five show; the rest are one tap away.
 * - The order shuffles on every visit and again on the refresh button, so the list never
 *   reads as the same menu twice.
 * - Every question is sent straight to the astrologer, no retyping. Intimacy is Pro.
 *
 * Set like the contents page of a printed almanac, not a menu: a serif title, the day's
 * question large in italic, the topics as an index of words with the chosen one underlined in
 * gold, and the questions numbered in the serif. No chips, no arrow rows.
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
        // A tab name from AskQuestionBank.askTabs, so the question lands on a real tab.
        SubscriptionManager.autoCategory.value = category.askTab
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
            Text(
                text = "Ask the astrologer",
                style = OrbitaraHeroHeadline.copy(fontSize = 30.sp, lineHeight = 35.sp),
                color = c.ink,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .pressable(role = Role.Button, onClick = {
                        shuffle = (shuffle + 1 + Random.nextInt(0, 5)) % 997
                        topicSeed = (topicSeed + 1 + Random.nextInt(0, 5)) % 997
                        spins += 1
                    })
                    .semantics { contentDescription = "Shuffle questions" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = OrbitaraIcons.Refresh,
                    contentDescription = null,
                    tint = c.inkMuted,
                    modifier = Modifier
                        .size(19.dp)
                        .graphicsLayer { rotationZ = spin },
                )
            }
        }
        Spacer(Modifier.height(14.dp))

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
                        style = OrbitaraRitual.copy(fontSize = 28.sp, lineHeight = 36.sp),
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
        Spacer(Modifier.height(34.dp))
        Row(
            modifier = Modifier
                .bleed(CardInset)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = CardInset),
            horizontalArrangement = Arrangement.spacedBy(22.dp),
            verticalAlignment = Alignment.Bottom,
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
        Spacer(Modifier.height(6.dp))
        TodayHairline()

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
                            .padding(vertical = 16.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = "%02d".format(i + 1),
                            style = OrbitaraRitual.copy(fontSize = 16.sp, lineHeight = 26.sp, fontFeatureSettings = "lnum, tnum"),
                            color = c.gold,
                            modifier = Modifier.width(36.dp),
                        )
                        Text(
                            text = question,
                            style = TextStyle(fontFamily = OrbitaraSerifFamily, fontWeight = FontWeight.Medium, fontSize = 21.sp, lineHeight = 26.sp),
                            color = c.ink,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                if (list.size > 5) {
                    TodayHairline()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pressable(role = Role.Button, onClick = { expanded = !open })
                            .padding(start = 36.dp, top = 14.dp, bottom = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (open) "Show fewer" else "${list.size - 5} more about ${category.displayName.lowercase()}",
                            style = TodayCaption.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                            color = c.inkSecondary,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = OrbitaraIcons.ChevronDown,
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
                style = OrbitaraRitual.copy(fontSize = 19.sp, lineHeight = 24.sp),
                color = c.gold,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = OrbitaraIcons.ArrowRight,
                contentDescription = null,
                tint = c.gold,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** Which part of life the featured question is about, as a word in the margin. */
@Composable
private fun TopicTag(category: InsightCategory) {
    val c = rememberTodayColors()
    Text(
        text = "on ${category.displayName.lowercase()}",
        style = OrbitaraRitual.copy(fontSize = 16.sp, lineHeight = 20.sp),
        color = c.inkMuted,
    )
}

/**
 * A topic in the index: the word in the serif, the chosen one in ink with a gold rule under
 * it, the rest quiet. Intimacy carries a small lock for free readers.
 */
@Composable
private fun TopicChip(
    category: InsightCategory,
    selected: Boolean,
    locked: Boolean,
    onClick: () -> Unit,
) {
    val c = rememberTodayColors()
    val ink by animateColorAsState(if (selected) c.ink else c.inkMuted, tween(220), label = "topic_ink")
    val rule by animateFloatAsState(if (selected) 1f else 0f, tween(260), label = "topic_rule")
    Column(
        modifier = Modifier
            .pressable(role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(vertical = 6.dp)
            // The gold rule under the chosen word, drawn to the word's own width.
            .drawBehind {
                if (rule > 0f) {
                    val y = size.height - 1.dp.toPx()
                    drawLine(c.gold, Offset(0f, y), Offset(size.width * rule, y), strokeWidth = 1.5.dp.toPx())
                }
            },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = category.displayName,
                style = androidx.compose.ui.text.TextStyle(
                    fontFamily = com.orbitara.astrology.theme.OrbitaraSerifFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 22.sp,
                    lineHeight = 26.sp,
                ),
                color = ink,
            )
            if (locked) {
                Spacer(Modifier.width(5.dp))
                Icon(
                    imageVector = OrbitaraIcons.Lock,
                    contentDescription = "Pro",
                    tint = c.inkMuted,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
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
