package com.orbitara.astrology.ui.ask

import androidx.compose.ui.semantics.heading
import com.orbitara.astrology.ui.components.sheetMaxHeight

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.orbitara.astrology.data.FeaturedQuestions
import com.orbitara.astrology.data.UserManager
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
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
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.blockTouchesBelow
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberTodayKey
import java.text.Normalizer
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.orbitara.astrology.ui.components.OrbitaraIcons

/*
 * "Where should we begin?" and the question library.
 *
 * Redesigned (Sep 2026) as a deck of doors rather than a list of strings: each topic is a card
 * with its own engraved constellation and a line that says what it is good for, questions are
 * set in the reading serif, and "Surprise me" hands the choice to chance, which is often the
 * most fun way to start. The popup and the library only report what was tapped; routing, the
 * Love and Pro gates and sending all live in AskScreen.
 */

/** Questions per topic in the popup. */
private const val POPUP_QUESTIONS = 4

/** What each topic is for, and the engraving that stands for it. */
private data class TopicLook(val plate: SkyPlate, val tagline: String)

private fun lookOf(topic: Topic): TopicLook = when (topic) {
    Topic.SELF -> TopicLook(SkyPlate.SAGITTARIUS, "What you want, and what keeps stopping you")
    Topic.LOVE -> TopicLook(SkyPlate.LIBRA, "Who it is, when it happens, whether it lasts")
    Topic.WORK -> TopicLook(SkyPlate.CAPRICORN, "The job, the money, the right month to move")
    Topic.SOCIAL -> TopicLook(SkyPlate.AQUARIUS, "Friends, family, who is really on your side")
}

/**
 * "Where should we begin?" as an iOS sheet.
 *
 * It used to be a card floating above the composer at a fixed offset, without scrolling. With
 * the header, the topic doors, four questions and the buttons it was taller than the space
 * above the composer on most phones, so the last questions slid under the tab bar. A modal
 * sheet is its own window: it covers the tab bar, scrolls, and drags down to dismiss.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun AskNotSurePopup(
    visible: Boolean,
    personName: String?,
    isPremium: Boolean,
    initialTopic: Topic?,
    @Suppress("UNUSED_PARAMETER") bottomPadding: Dp,
    onDismiss: () -> Unit,
    onPick: (question: String, topic: Topic) -> Unit,
    onMore: (topic: Topic) -> Unit,
) {
    if (!visible) return
    val a = rememberAskPalette()
    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = a.surfaceRaised,
        scrimColor = Color.Black.copy(alpha = if (a.isDark) 0.55f else 0.32f),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        contentWindowInsets = { com.orbitara.astrology.ui.components.stableSheetInsets() },
        dragHandle = { com.orbitara.astrology.ui.components.OrbitaraSheetHandle() },
    ) {
        BeginCard(
            personName = personName,
            isPremium = isPremium,
            initialTopic = initialTopic,
            onDismiss = onDismiss,
            onPick = onPick,
            onMore = onMore,
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight().verticalScroll(rememberScrollState())
                .padding(bottom = 8.dp),
        )
    }
}

@Composable
private fun BeginCard(
    personName: String?,
    isPremium: Boolean,
    initialTopic: Topic?,
    onDismiss: () -> Unit,
    onPick: (String, Topic) -> Unit,
    onMore: (Topic) -> Unit,
    modifier: Modifier = Modifier,
) {
    val a = rememberAskPalette()
    val topics = AskQuestionBank.topics
    var selected by remember { mutableStateOf(initialTopic ?: topics.first()) }
    // A fresh handful every time the card opens, and a fresh one when "Shuffle" is tapped.
    var shuffleSeed by remember { mutableStateOf(0) }
    val language = UserManager.getSelectedLanguage(LocalContext.current)
    val day = java.time.LocalDate.now().dayOfYear
    val questions = remember(personName, selected, shuffleSeed, language, day) {
        FeaturedQuestions.fresh(selected, personName, language, day + shuffleSeed, POPUP_QUESTIONS)
    }
    val totalQuestions = remember(personName) {
        topics.sumOf { FeaturedQuestions.discovery(it, personName, language, day).size }
    }
    val locked = selected.isPro && !isPremium

    Column(
        modifier = modifier.padding(top = 6.dp, bottom = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 22.dp, end = 10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "ASK", style = OrbitaraEyebrow.copy(fontSize = 12.sp), color = a.gold)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "What's on your mind?",
                    style = AskSerif.copy(fontSize = 24.sp, lineHeight = 29.sp),
                    color = a.ink,
                )
            }
            CloseButton(onClick = onDismiss)
        }

        Spacer(Modifier.height(18.dp))
        TopicDoors(
            topics = topics,
            selected = selected,
            isPremium = isPremium,
            onSelect = { selected = it },
        )
        Spacer(Modifier.height(14.dp))
        AnimatedContent(
            targetState = selected,
            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) },
            label = "topic_tagline",
        ) { topic ->
            Text(
                text = lookOf(topic).tagline,
                style = AskSans.copy(fontSize = 13.sp, lineHeight = 18.sp),
                color = a.inkSecondary,
                modifier = Modifier.padding(horizontal = 22.dp),
            )
        }
        Spacer(Modifier.height(4.dp))

        AnimatedContent(
            targetState = Triple(selected, questions, locked),
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) },
            label = "begin_questions",
        ) { (topic, list, isLocked) ->
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp)) {
                if (isLocked) {
                    Text(
                        text = "The questions people rarely say out loud. Part of Orbitara Pro.",
                        style = AskSans.copy(fontSize = 13.sp, lineHeight = 18.sp),
                        color = a.gold,
                        modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
                    )
                } else if (topic == Topic.LOVE && personName == null) {
                    Text(
                        text = "Add someone and these become about the two of you.",
                        style = AskSans.copy(fontSize = 13.sp, lineHeight = 18.sp),
                        color = a.inkMuted,
                        modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
                    )
                }
                list.forEachIndexed { index, q ->
                    QuestionLine(
                        index = index,
                        text = q,
                        dim = isLocked,
                        compact = true,
                        onClick = { onPick(q, topic) },
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PillButton(
                text = "Surprise me",
                icon = null,
                filled = true,
                onClick = {
                    // A locked topic still routes through onPick, which opens the Pro gate.
                    val q = if (!locked) FeaturedQuestions.fresh(selected, personName, language, day + shuffleSeed).randomOrNull()
                    else questions.firstOrNull()
                    if (q != null) onPick(q, selected)
                },
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "New questions",
                style = AskSans.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                color = a.inkSecondary,
                modifier = Modifier.pressable(haptic = HapticFeedbackType.Selection) { shuffleSeed++ }.padding(vertical = 8.dp, horizontal = 6.dp),
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "See all $totalQuestions",
                style = AskSans.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                color = a.gold,
                modifier = Modifier
                    .pressable { onMore(selected) }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
            )
        }
    }
}

/** The topics as small engraved doors. The chosen one lifts and takes the gold edge. */
@Composable
private fun TopicDoors(
    topics: List<Topic>,
    selected: Topic,
    isPremium: Boolean,
    onSelect: (Topic) -> Unit,
) {
    val a = rememberAskPalette()
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            topics.forEach { topic ->
                val isSelected = topic == selected
                val ink by animateColorAsState(if (isSelected) a.ink else a.inkMuted, tween(180), label = "tab_ink")
                val rule by animateColorAsState(if (isSelected) a.gold else Color.Transparent, tween(180), label = "tab_rule")
                Column(
                    modifier = Modifier.pressable(haptic = HapticFeedbackType.Selection, scaleTo = 0.97f) { onSelect(topic) },
                    horizontalAlignment = Alignment.Start,
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = topic.label,
                            style = AskSerif.copy(fontSize = 21.sp, lineHeight = 27.sp, fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal),
                            color = ink,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        if (topic.isPro && !isPremium) {
                            Text("PRO", style = OrbitaraEyebrow.copy(fontSize = 12.sp), color = a.gold, modifier = Modifier.padding(start = 3.dp, top = 2.dp))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.width(24.dp).height(2.dp).clip(RoundedCornerShape(1.dp)).background(rule))
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(0.8.dp).background(a.hairline))
    }
}

@Composable
private fun QuestionLine(index: Int, text: String, dim: Boolean, compact: Boolean, onClick: () -> Unit) {
    val a = rememberAskPalette()
    val motion = LocalMotionPreferences.current
    val animate = !motion.reduceMotion && index < 10
    val appear = remember(text) { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(text) {
        if (animate) {
            delay(index * 45L)
            appear.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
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
                .pressable(haptic = HapticFeedbackType.Light, scaleTo = 0.98f, onClick = onClick)
                .padding(vertical = if (compact) 13.dp else 17.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                text = text,
                style = com.orbitara.astrology.theme.ReadingTypography.forText(text, AskSerif.copy(
                    fontSize = if (compact) 18.sp else 21.sp,
                    lineHeight = if (compact) 26.sp else 30.sp,
                )),
                color = if (dim) a.inkSecondary else a.ink,
                modifier = Modifier.weight(1f),
            )
            Icon(
                OrbitaraIcons.ArrowUpRight,
                contentDescription = null,
                tint = a.gold.copy(alpha = 0.8f),
                modifier = Modifier.padding(start = 8.dp, top = if (compact) 4.dp else 6.dp).size(15.dp),
            )
        }
        Box(Modifier.fillMaxWidth().height(0.8.dp).background(a.hairline))
    }
}

@Composable
private fun PillButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    filled: Boolean,
    onClick: () -> Unit,
) {
    val a = rememberAskPalette()
    val onGold = if (a.isDark) Color(0xFF14120F) else Color(0xFFFFFCF5)
    val fill = a.ink
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (filled) fill else Color.Transparent)
            .border(0.8.dp, if (filled) fill else a.hairline, RoundedCornerShape(50))
            .pressable(haptic = HapticFeedbackType.Light, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = if (filled) onGold else a.gold, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = AskSans.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
            color = if (filled) onGold else a.ink,
        )
    }
}

private val libraryWordSeparator = Regex("[\\s\\p{Z}]+")
private val latinAccents = Regex("([a-z])\\p{M}+")

private fun librarySearchText(text: String): String =
    Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
        .replace(latinAccents) { it.groupValues[1] }

internal fun searchQuestionLibrary(
    query: String,
    questions: Map<Topic, List<String>>,
    activeTopic: Topic,
    isPremium: Boolean,
): List<Pair<Topic, String>> {
    val words = librarySearchText(query.trim()).split(libraryWordSeparator).filter { it.length >= 2 }
    if (words.isEmpty()) return emptyList()
    val orderedTopics = listOf(activeTopic) + questions.keys.filterNot { it == activeTopic }
    return orderedTopics.asSequence()
        .filter { isPremium || !it.isPro }
        .flatMap { topic -> questions[topic].orEmpty().asSequence().map { topic to it } }
        .filter { (_, question) ->
            val searchable = librarySearchText(question)
            words.all { it in searchable }
        }
        .take(40)
        .toList()
}

/**
 * The full question library: search across every topic, or browse topic by topic. A separate
 * window, so it covers the tab bar and nothing behind it can be tapped.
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
        val a = rememberAskPalette()
        val topics = AskQuestionBank.topics
        val language = UserManager.getSelectedLanguage(LocalContext.current)
        val day = LocalDate.parse(rememberTodayKey()).dayOfYear
        val questions = remember(personName, language, day) {
            topics.associateWith { FeaturedQuestions.discovery(it, personName, language, day) }
        }
        val sectionStarts = remember { com.orbitara.astrology.data.QuestionLibrary.sections.associate { it.questions.first() to it.title } }
        val pager = rememberPagerState(initialPage = topics.indexOf(initialTopic).coerceAtLeast(0)) { topics.size }
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        var query by remember { mutableStateOf("") }
        val activeTopic = topics[pager.currentPage]
        val results = remember(query, questions, activeTopic, isPremium) {
            searchQuestionLibrary(query, questions, activeTopic, isPremium)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .blockTouchesBelow()
                .background(a.canvas),
        ) {
            AskLivingSky(thinking = false)
            Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "THE QUESTION LIBRARY",
                        style = OrbitaraEyebrow.copy(fontSize = 12.sp),
                        color = a.gold,
                        modifier = Modifier.weight(1f),
                    )
                    CloseButton(onClick = onDismiss)
                }
                Text(
                    text = "What do you want to know?",
                    style = AskSerif.copy(fontSize = 30.sp, lineHeight = 35.sp),
                    color = a.ink,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 2.dp),
                )
                Spacer(Modifier.height(16.dp))
                SearchField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
                Spacer(Modifier.height(14.dp))

                if (query.isNotBlank()) {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 4.dp, bottom = navBottom + 40.dp),
                    ) {
                        if (results.isEmpty()) {
                            item(key = "none") {
                                Text(
                                    text = "No matching questions. Try a shorter search or ask in your own words.",
                                    style = AskSans.copy(fontSize = 15.sp, lineHeight = 21.sp),
                                    color = a.inkSecondary,
                                    modifier = Modifier.padding(top = 12.dp),
                                )
                            }
                        }
                        itemsIndexed(results, key = { _, r -> r.first.name + r.second }) { index, (topic, q) ->
                            Column {
                                Text(
                                    text = topic.label.uppercase(),
                                    style = OrbitaraEyebrow.copy(fontSize = 12.sp),
                                    color = a.inkMuted,
                                    modifier = Modifier.padding(top = 10.dp),
                                )
                                QuestionLine(index = index, text = q, dim = false, compact = false, onClick = { onPick(q, topic) })
                            }
                        }
                    }
                } else {
                    LibraryTabs(topics = topics, pager = pager, isPremium = isPremium, onLockedTopicTap = onLockedTopic)
                    Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(0.8.dp).background(a.hairline))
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
                            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 4.dp, bottom = navBottom + 110.dp),
                        ) {
                            item(key = "intro_${topic.name}") {
                                Text(
                                    text = lookOf(topic).tagline + ".",
                                    style = AskSerif.copy(fontSize = 18.sp, fontStyle = FontStyle.Italic),
                                    color = a.inkSecondary,
                                    modifier = Modifier.padding(top = 14.dp, bottom = 4.dp),
                                )
                            }
                            if (locked) {
                                item(key = "locked") {
                                    Column(modifier = Modifier.padding(top = 10.dp, bottom = 10.dp)) {
                                        Text(
                                            text = "The questions people rarely say out loud. Part of Orbitara Pro.",
                                            style = AskSans.copy(fontSize = 13.sp, lineHeight = 18.sp),
                                            color = a.inkSecondary,
                                        )
                                        Spacer(Modifier.height(12.dp))
                                        PillButton(text = "See Pro", icon = null, filled = true, onClick = onLockedTopic)
                                    }
                                }
                            } else if (topic == Topic.LOVE && personName == null) {
                                item(key = "no_person") {
                                    Text(
                                        text = "Add someone and these become about the two of you.",
                                        style = AskSans.copy(fontSize = 13.sp, lineHeight = 18.sp),
                                        color = a.inkMuted,
                                        modifier = Modifier.padding(top = 8.dp, bottom = 6.dp),
                                    )
                                }
                            }
                            itemsIndexed(list, key = { _, q -> q }) { index, q ->
                                // A short heading where a new part of the topic begins, so a long
                                // list can be scanned instead of read.
                                val sectionTitle = if (locked) null else sectionStarts[q]
                                if (sectionTitle != null) {
                                    Text(
                                        text = sectionTitle,
                                        style = AskSerif.copy(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Medium),
                                        color = a.ink,
                                        modifier = Modifier.padding(top = 34.dp, bottom = 6.dp).semantics { this.heading() },
                                    )
                                }
                                QuestionLine(
                                    index = index,
                                    text = q,
                                    dim = locked,
                                    compact = false,
                                    onClick = { if (locked) onLockedTopic() else onPick(q, topic) },
                                )
                            }
                        }
                    }
                }
            }

            // Pick a question the reader can edit in the composer.
            if (query.isBlank()) {
                val current = topics[pager.currentPage.coerceIn(0, topics.lastIndex)]
                val currentLocked = current.isPro && !isPremium
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = navBottom + 24.dp),
                ) {
                    PillButton(
                        text = if (currentLocked) "See Pro" else "Surprise me",
                        icon = if (currentLocked) null else OrbitaraIcons.Shuffle,
                        filled = true,
                        onClick = {
                            if (currentLocked) {
                                onLockedTopic()
                            } else {
                                val q = FeaturedQuestions.fresh(current, personName, language, day).randomOrNull()
                                if (q != null) onPick(q, current)
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchField(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val a = rememberAskPalette()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(a.surfaceRaised)
            .border(0.8.dp, a.hairline, RoundedCornerShape(50))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(OrbitaraIcons.Search, contentDescription = null, tint = a.inkMuted, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = AskSans.copy(fontSize = 15.sp, color = a.ink),
            cursorBrush = SolidColor(a.gold),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) {
                        Text(
                            text = "Search: marriage, job, money, sleep…",
                            style = AskSans.copy(fontSize = 15.sp),
                            color = a.inkMuted,
                        )
                    }
                    inner()
                }
            },
        )
        if (value.isNotEmpty()) {
            // A 48 dp target around the 18 dp mark, so the clear button is easy to hit.
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .pressable(role = Role.Button) { onValueChange("") }
                    .semantics { contentDescription = "Clear search" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(OrbitaraIcons.Close, contentDescription = null, tint = a.inkMuted, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** Topic labels with a gold rule that follows the pager both ways. */
@Composable
private fun LibraryTabs(
    topics: List<Topic>,
    pager: PagerState,
    isPremium: Boolean,
    onLockedTopicTap: () -> Unit,
) {
    val a = rememberAskPalette()
    val motion = LocalMotionPreferences.current
    val scope = rememberCoroutineScope()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        topics.forEachIndexed { index, topic ->
            val bringIntoView = remember { BringIntoViewRequester() }
            LaunchedEffect(pager.currentPage == index) {
                if (pager.currentPage == index) {
                    androidx.compose.runtime.withFrameNanos { }
                    bringIntoView.bringIntoView()
                }
            }
            val isSelected = pager.currentPage == index
            val locked = topic.isPro && !isPremium
            Column(
                modifier = Modifier
                    .bringIntoViewRequester(bringIntoView)
                    .pressable(haptic = HapticFeedbackType.Selection) {
                        if (locked) {
                            onLockedTopicTap()
                        } else {
                            scope.launch {
                                if (motion.reduceMotion) pager.scrollToPage(index) else pager.animateScrollToPage(index)
                            }
                        }
                    }
                    .padding(top = 4.dp),
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        text = topic.label,
                        style = AskSans.copy(fontSize = 15.sp, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal),
                        color = if (isSelected) a.ink else a.inkMuted,
                    )
                    if (topic.isPro) {
                        Spacer(Modifier.width(3.dp))
                        Text(text = "PRO", style = OrbitaraEyebrow.copy(fontSize = 12.sp), color = a.gold)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .width(if (isSelected) 22.dp else 0.dp)
                        .height(1.5.dp)
                        .background(a.gold),
                )
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun CloseButton(onClick: () -> Unit) {
    val a = rememberAskPalette()
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .pressable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = OrbitaraIcons.Close,
            contentDescription = "Close",
            tint = a.inkMuted,
            modifier = Modifier.size(20.dp),
        )
    }
}
