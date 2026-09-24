package com.orbitara.astrology.ui.ask

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.orbitara.astrology.data.AskQuestionBank
import com.orbitara.astrology.data.AskQuestionBank.Topic
import com.orbitara.astrology.theme.OrbitaraEyebrow
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.blockTouchesBelow
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodaySecondaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.LocalMotionPreferences
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch


/** Questions per topic in the popup, before the "More questions" row. */
private const val POPUP_QUESTIONS = 5

/** Questions per topic on the full library page. */
private const val LIBRARY_QUESTIONS = 15

/**
 * "Not sure what to ask?": a small card that rises above the composer.
 *
 * Swipe or tap between topics; five questions each and a way into the full library. A tap
 * anywhere outside the card closes it, and nothing underneath receives that tap.
 *
 * The popup only reports what was tapped. Routing, the Love and Pro gates and sending all live
 * in AskScreen, so the popup and the library can never disagree about them.
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
internal fun AskNotSurePopup(
    visible: Boolean,
    personName: String?,
    isPremium: Boolean,
    initialTopic: Topic?,
    bottomPadding: Dp,
    onDismiss: () -> Unit,
    onPick: (question: String, topic: Topic) -> Unit,
    onMore: (topic: Topic) -> Unit,
) {
    val motion = LocalMotionPreferences.current
    val colors = OrbitaraTheme.colors
    val scrimInteraction = remember { MutableInteractionSource() }

    AnimatedVisibility(
        visible = visible,
        enter = if (motion.reduceMotion) EnterTransition.None else fadeIn(tween(220)),
        exit = if (motion.reduceMotion) ExitTransition.None else fadeOut(tween(160)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .blockTouchesBelow()
                .background(colors.canvas.copy(alpha = if (colors.isDark) 0.62f else 0.5f))
                .clickable(interactionSource = scrimInteraction, indication = null, onClick = onDismiss),
            contentAlignment = Alignment.BottomCenter,
        ) {
            NotSureCard(
                personName = personName,
                isPremium = isPremium,
                initialTopic = initialTopic,
                onDismiss = onDismiss,
                onPick = onPick,
                onMore = onMore,
                modifier = Modifier
                    .animateEnterExit(
                        enter = if (motion.reduceMotion) EnterTransition.None
                        else slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it / 6 },
                        exit = if (motion.reduceMotion) ExitTransition.None
                        else slideOutVertically(tween(180)) { it / 8 },
                    )
                    .padding(start = 16.dp, end = 16.dp, bottom = bottomPadding),
            )
        }
    }
}

@Composable
private fun NotSureCard(
    personName: String?,
    isPremium: Boolean,
    initialTopic: Topic?,
    onDismiss: () -> Unit,
    onPick: (String, Topic) -> Unit,
    onMore: (Topic) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    val colors = OrbitaraTheme.colors
    val topics = AskQuestionBank.topics
    // A fresh handful each time the card opens.
    val questions = remember(personName) {
        topics.associateWith { AskQuestionBank.shuffled(it, personName, POPUP_QUESTIONS) }
    }
    val startPage = (initialTopic?.let { topics.indexOf(it) } ?: 0).coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = startPage) { topics.size }
    val shape = RoundedCornerShape(26.dp)
    val cardInteraction = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 540.dp)
            .clip(shape)
            .background(if (colors.isDark) colors.cardElevated else colors.card)
            .border(0.8.dp, c.hairline, shape)
            // Taps on the card's own blank space stop here instead of closing it.
            .clickable(interactionSource = cardInteraction, indication = null) { }
            .padding(top = 18.dp, bottom = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Not sure what to ask?",
                    style = TextStyle(
                        fontFamily = OrbitaraSerifFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 23.sp,
                        lineHeight = 29.sp,
                    ),
                    color = c.ink,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "Start with one of these. Tap and we'll ask it.",
                    style = TodayCaption,
                    color = c.inkSecondary,
                )
            }
            CloseButton(onClick = onDismiss)
        }

        Spacer(Modifier.height(14.dp))
        TopicTabs(
            topics = topics,
            pager = pager,
            isPremium = isPremium,
            onLockedTopicTap = null,
            horizontalPadding = 20.dp,
        )
        TodayHairline(Modifier.padding(horizontal = 20.dp))

        HorizontalPager(
            state = pager,
            verticalAlignment = Alignment.Top,
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            val topic = topics[page]
            val locked = topic.isPro && !isPremium
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                if (locked) {
                    Text(
                        text = "Intimacy is part of Orbitara Pro.",
                        style = TodayCaption,
                        color = c.gold,
                        modifier = Modifier.padding(top = 12.dp, bottom = 2.dp),
                    )
                } else if (topic == Topic.LOVE && personName == null) {
                    Text(
                        text = "Add your person and these become about the two of you.",
                        style = TodayCaption,
                        color = c.inkMuted,
                        modifier = Modifier.padding(top = 12.dp, bottom = 2.dp),
                    )
                }
                (questions[topic] ?: emptyList()).forEach { q ->
                    Text(
                        text = q,
                        style = TodayBody.copy(fontSize = 15.sp, lineHeight = 21.sp),
                        color = if (locked) c.inkSecondary else c.ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .pressable { onPick(q, topic) }
                            .padding(vertical = 12.dp),
                    )
                    TodayHairline()
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressable { onMore(topic) }
                        .padding(vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "More questions",
                        style = TodayBody.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                        color = c.ink,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = c.gold,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

/**
 * The full question library. A separate window, so it covers the tab bar too and nothing
 * behind it can be tapped. Shuffled every time it opens.
 */
@Composable
internal fun AskQuestionLibrary(
    personName: String?,
    isPremium: Boolean,
    initialTopic: Topic,
    onDismiss: () -> Unit,
    onPick: (question: String, topic: Topic) -> Unit,
    onLockedTopic: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val colors = OrbitaraTheme.colors
        val c = rememberTodayColors()
        val topics = AskQuestionBank.topics
        val questions = remember(personName) {
            topics.associateWith { AskQuestionBank.shuffled(it, personName, LIBRARY_QUESTIONS) }
        }
        val pager = rememberPagerState(initialPage = topics.indexOf(initialTopic).coerceAtLeast(0)) { topics.size }
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .blockTouchesBelow()
                .background(colors.canvas),
        ) {
            EngravedSky(
                plate = SkyPlate.CASSIOPEIA,
                placement = SkyPlacement.HeaderEnd,
                intensity = 0.6f,
            )
            Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TodayEyebrow("Questions", modifier = Modifier.weight(1f))
                    CloseButton(onClick = onDismiss)
                }
                Text(
                    text = "What do you want to know?",
                    style = TextStyle(
                        fontFamily = OrbitaraSerifFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 34.sp,
                        lineHeight = 40.sp,
                    ),
                    color = c.ink,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 6.dp),
                )
                Text(
                    text = "Pick one. We'll take it to the right place and ask it for you.",
                    style = TodayCaption,
                    color = c.inkSecondary,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp),
                )
                Spacer(Modifier.height(22.dp))
                TopicTabs(
                    topics = topics,
                    pager = pager,
                    isPremium = isPremium,
                    onLockedTopicTap = onLockedTopic,
                    horizontalPadding = 24.dp,
                )
                TodayHairline(Modifier.padding(horizontal = 24.dp))

                HorizontalPager(
                    state = pager,
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) { page ->
                    val topic = topics[page]
                    val locked = topic.isPro && !isPremium
                    val list = questions[topic] ?: emptyList()
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 4.dp, bottom = navBottom + 40.dp),
                    ) {
                        if (locked) {
                            item(key = "locked") {
                                Column(modifier = Modifier.padding(top = 18.dp, bottom = 10.dp)) {
                                    Text(
                                        text = "The questions people rarely say out loud. Part of Orbitara Pro.",
                                        style = TodayCaption,
                                        color = c.inkSecondary,
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    TodaySecondaryPill(text = "See Pro", onClick = onLockedTopic)
                                }
                            }
                        } else if (topic == Topic.LOVE && personName == null) {
                            item(key = "no_person") {
                                Text(
                                    text = "Add your person and these become about the two of you.",
                                    style = TodayCaption,
                                    color = c.inkMuted,
                                    modifier = Modifier.padding(top = 18.dp, bottom = 6.dp),
                                )
                            }
                        }
                        itemsIndexed(list, key = { _, q -> q }) { index, q ->
                            LibraryLine(
                                index = index,
                                text = q,
                                dim = locked,
                                onClick = { onPick(q, topic) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryLine(index: Int, text: String, dim: Boolean, onClick: () -> Unit) {
    val c = rememberTodayColors()
    val motion = LocalMotionPreferences.current
    // A calm, short settle for the first lines on screen; later lines simply appear.
    val animate = !motion.reduceMotion && index < 10
    val appear = remember { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (animate) {
            delay(index * 40L)
            appear.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        }
    }
    Column(
        modifier = Modifier.graphicsLayer {
            alpha = appear.value
            translationY = (1f - appear.value) * 10.dp.toPx()
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pressable(onClick = onClick)
                .padding(vertical = 18.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                text = (index + 1).toString().padStart(2, '0'),
                style = OrbitaraEyebrow,
                color = c.gold,
                modifier = Modifier.width(34.dp).padding(top = 7.dp),
            )
            Text(
                text = text,
                style = TextStyle(
                    fontFamily = OrbitaraSerifFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 22.sp,
                    lineHeight = 29.sp,
                ),
                color = if (dim) c.inkSecondary else c.ink,
                modifier = Modifier.weight(1f),
            )
        }
        TodayHairline()
    }
}

/**
 * Topic labels as quiet text tabs with a short gold rule under the current one. Follows the
 * pager both ways: tap to jump, swipe and the rule moves.
 */
@Composable
private fun TopicTabs(
    topics: List<Topic>,
    pager: PagerState,
    isPremium: Boolean,
    onLockedTopicTap: (() -> Unit)?,
    horizontalPadding: Dp,
) {
    val c = rememberTodayColors()
    val motion = LocalMotionPreferences.current
    val scope = rememberCoroutineScope()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = horizontalPadding),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        topics.forEachIndexed { index, topic ->
            val selected = pager.currentPage == index
            val locked = topic.isPro && !isPremium
            Column(
                modifier = Modifier
                    .pressable {
                        if (locked && onLockedTopicTap != null) {
                            onLockedTopicTap()
                        } else {
                            scope.launch {
                                if (motion.reduceMotion) pager.scrollToPage(index)
                                else pager.animateScrollToPage(index)
                            }
                        }
                    }
                    .padding(top = 4.dp),
                horizontalAlignment = Alignment.Start,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = topic.label,
                        style = TodayBody.copy(
                            fontSize = 15.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                        color = if (selected) c.ink else c.inkMuted,
                    )
                    if (topic.isPro) {
                        Spacer(Modifier.width(5.dp))
                        Text(text = "PRO", style = OrbitaraEyebrow.copy(fontSize = 9.sp), color = c.gold)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .width(22.dp)
                        .height(1.5.dp)
                        .background(if (selected) c.gold else Color.Transparent),
                )
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun CloseButton(onClick: () -> Unit) {
    val c = rememberTodayColors()
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .pressable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Close",
            tint = c.inkMuted,
            modifier = Modifier.size(20.dp),
        )
    }
}
