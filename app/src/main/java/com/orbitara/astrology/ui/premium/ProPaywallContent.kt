package com.orbitara.astrology.ui.premium

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.CinzelFamily
import com.orbitara.astrology.theme.CosmicMotion
import com.orbitara.astrology.theme.pressable
import androidx.compose.animation.animateContentSize
import com.orbitara.astrology.theme.OrbitaraSansFamily
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.TodayColors
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback
import com.orbitara.astrology.ui.explore.SanctuaryTones

private val ProBody = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 15.sp, lineHeight = 21.sp)
private val ProSmall = ProBody.copy(fontSize = 12.sp, lineHeight = 17.sp)
private val ProLabel = ProBody.copy(fontWeight = FontWeight.SemiBold)

/**
 * Everything Pro opens, as it is sold. Each line is enforced by a gate in the app — see
 * PAYWALL_COMPARISON_FEATURES for where. If a gate is removed, remove its line.
 */
/**
 * Everything Pro unlocks, one line per gate, and nothing a free reader already has. The owner
 * asked for the whole of it to be named (16 Nov 2026): a reader who pays should see every door
 * it opens, down to the sound tones. Where each is enforced:
 *  - questions a day: SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS, server metering
 *  - no wait, longer questions: AskViewModel.COOLDOWN_SECONDS, FREE_WORD_LIMIT
 *  - Deep Readings and Intimacy: AskScreen
 *  - birth chart: ChartAccess (NatalChartWheel)
 *  - tarot: TarotScreen; palm: PalmReadingAccess; numerology: SoulMetricsScreen
 *  - sound: SanctuaryFreeTones; streak: StreakManager.restoreStreak
 * If a gate is removed, remove its line. Today's reading is free for everyone, so it is not here.
 */
internal val proInventory: List<ProBenefit>
    get() = listOf(
        ProBenefit("${SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} questions every day", ""),
        ProBenefit("No wait between questions", ""),
        ProBenefit("No word limit on your questions", ""),
        ProBenefit("Deep Readings", ""),
        ProBenefit("Intimacy questions", ""),
        ProBenefit("Your whole birth chart, every planet and house", ""),
        ProBenefit("Three-card tarot", ""),
        ProBenefit("Full palm reading: life line and mounts", ""),
        ProBenefit("Numerology: Life Path, Soul Urge and Destiny", ""),
        ProBenefit("All ${SanctuaryTones.size} sound frequencies", ""),
        ProBenefit("Your sky ahead: the next two years in your chart", ""),
        ProBenefit("Your full week and every New and Full Moon ritual", ""),
        ProBenefit("A lost streak back for free", ""),
        // The owner asked for this closing line (17 Nov 2026), over the earlier no-catch-all rule.
        ProBenefit("And many more", ""),
    )

/**
 * What the paywall and the trial promo show first: the five things Pro is bought for. Five read
 * at a glance; fourteen read as a feature dump. "And many more" (the owner's closing line) opens
 * [proMore], the rest of [proInventory], in place.
 */
internal val proHighlights: List<ProBenefit>
    get() = listOf(
        ProBenefit("${SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} questions every day, no wait", ""),
        ProBenefit("Deep Readings", ""),
        ProBenefit("Your whole birth chart, every planet and house", ""),
        ProBenefit("Your sky ahead: the next two years in your chart", ""),
        ProBenefit("Tarot, palm reading and numerology in full", ""),
    )

/** Everything in [proInventory] the five above do not already say. */
internal val proMore: List<ProBenefit>
    get() = listOf(
        ProBenefit("No word limit on your questions", ""),
        ProBenefit("Intimacy questions", ""),
        ProBenefit("Your full week and every New and Full Moon ritual", ""),
        ProBenefit("All ${SanctuaryTones.size} sound frequencies", ""),
        ProBenefit("A lost streak back for free", ""),
    )

/**
 * The five, then "And many more" as a row that opens the rest where it stands and closes again
 * with "Show less". [row] draws one benefit in the host page's own style.
 */
@Composable
internal fun ProBenefitList(colors: TodayColors, row: @Composable (String) -> Unit) {
    var open by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().animateContentSize(tween(CosmicMotion.Standard, easing = CosmicMotion.Emphasized))) {
        proHighlights.forEach { row(it.title) }
        if (open) proMore.forEach { row(it.title) }
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .pressable(role = Role.Button, onClick = { open = !open })
                .semantics { contentDescription = if (open) "Show fewer" else "Show everything Pro includes" }
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.width(32.dp))
            Text(
                if (open) "Show less" else "And many more",
                style = ProLabel.copy(fontSize = 17.sp, lineHeight = 22.sp),
                color = colors.gold,
            )
            Spacer(Modifier.width(6.dp))
            androidx.compose.material3.Icon(
                if (open) com.orbitara.astrology.ui.components.OrbitaraIcons.ChevronUp else com.orbitara.astrology.ui.components.OrbitaraIcons.ChevronDown,
                contentDescription = null,
                tint = colors.gold,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun ProIncludedRow(item: ProBenefit, colors: TodayColors) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.Icon(
            com.orbitara.astrology.ui.components.OrbitaraIcons.Check, contentDescription = null,
            tint = colors.gold, modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(14.dp))
        Text(item.title, style = ProLabel.copy(fontSize = 18.sp, lineHeight = 23.sp), color = colors.ink)
    }
}

/**
 * Orbitara Pro, in the app's own editorial voice: a serif promise over the person's own
 * constellation, the plans straight after it so the price is never a scroll away, then the
 * full inventory in three short chapters. No icon tiles, countdowns, invented reviews or user
 * counts; every figure is a live store price or an enforced limit.
 */
@Composable
internal fun ProPaywallContent(
    headline: String,
    @Suppress("UNUSED_PARAMETER") subtitle: String,
    benefits: List<ProBenefit>,
    options: List<ProPlanOption>,
    selected: ProPlan,
    loaded: Boolean,
    busy: Boolean,
    processingLabel: String,
    entitled: Boolean,
    message: String?,
    isError: Boolean,
    onSelect: (ProPlan) -> Unit,
    onPurchase: () -> Unit,
    onRetry: () -> Unit,
    onTerms: () -> Unit,
    onClose: () -> Unit,
    closeEnabled: Boolean,
    modifier: Modifier = Modifier,
    firstName: String? = null,
    signName: String? = null,
) {
    val colors = rememberTodayColors()
    val selectedOption = options.first { it.plan == selected }
    val haptic = rememberHapticFeedback()
    val reduceMotion = LocalMotionPreferences.current.reduceMotion
    val entrance = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduceMotion) entrance.animateTo(1f, tween(800, easing = FastOutSlowInEasing)) }
    val plate = remember(signName) { signName?.let { s -> SkyPlate.entries.firstOrNull { it.key.equals(s, ignoreCase = true) } } ?: SkyPlate.ORION }

    BoxWithConstraints(modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas)) {
        // The reader's sign behind the headline, kept soft so the words read first.
        EngravedSky(plate = plate, placement = SkyPlacement.HeaderEnd, intensity = 0.5f)
        val inlineFooter = maxHeight < 560.dp || LocalDensity.current.fontScale > 1.35f
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            Row(
                Modifier.align(Alignment.CenterHorizontally).widthIn(max = 560.dp).fillMaxWidth().padding(start = 24.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text("Orbitara", style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 24.sp), color = colors.ink)
                    Spacer(Modifier.width(9.dp))
                    Text("PRO", style = ProSmall.copy(fontSize = 12.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold),
                        color = colors.gold, modifier = Modifier.border(1.dp, colors.gold.copy(alpha = 0.45f), RoundedCornerShape(5.dp)).padding(horizontal = 7.dp, vertical = 3.dp))
                }
                TextButton(onClick = onClose, enabled = closeEnabled, contentPadding = PaddingValues(horizontal = 12.dp)) {
                    Text("Stay on free", style = ProSmall, color = colors.inkSecondary)
                }
            }
            val footer: @Composable () -> Unit = {
                ProPurchaseFooter(
                    options, selectedOption, busy, processingLabel, entitled, message, isError, loaded, colors,
                    onSelect = { plan -> haptic.play(HapticFeedbackType.Selection); onSelect(plan) },
                    onRetry, onPurchase, onTerms, onClose,
                )
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 24.dp)) {
                    Column(Modifier.graphicsLayer { alpha = entrance.value; translationY = (1f - entrance.value) * 14.dp.toPx() }) {
                        Spacer(Modifier.height(26.dp))
                        if (!firstName.isNullOrBlank()) {
                            com.orbitara.astrology.ui.home.today.TodayEyebrow("For $firstName")
                            Spacer(Modifier.height(10.dp))
                        }
                        Text(
                            buildAnnotatedString {
                                val lines = headline.split('\n', limit = 2)
                                append(lines[0])
                                if (lines.size == 2) {
                                    append('\n')
                                    withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = colors.gold)) { append(lines[1]) }
                                }
                            },
                            style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 44.sp, lineHeight = 47.sp, letterSpacing = (-0.7).sp),
                            color = colors.ink, modifier = Modifier.semantics { heading() },
                        )
                    }
                    Spacer(Modifier.height(30.dp))
                    Text("What Pro opens", style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 24.sp, lineHeight = 29.sp), color = colors.ink)
                    Spacer(Modifier.height(8.dp))
                    ProBenefitList(colors) { title -> ProIncludedRow(ProBenefit(title, ""), colors) }
                    // Real readers' words, when there are any (the rating sits by the plans).
                    com.orbitara.astrology.ui.components.ReaderVoices(
                        topic = com.orbitara.astrology.data.ReviewTopic.GENERAL,
                        limit = 3,
                        showRating = false,
                        modifier = Modifier.padding(top = 26.dp),
                    )
                    Spacer(Modifier.height(34.dp))
                    // The one worry left before paying, answered plainly. A price comparison
                    // ("less than your weekly takeout") read as a sales line.
                    Text(
                        "Cancel anytime.",
                        style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 30.sp, lineHeight = 35.sp, letterSpacing = (-0.4).sp),
                        color = colors.ink,
                    )
                    Spacer(Modifier.height(24.dp))
                }
                if (inlineFooter) footer()
            }
            if (!inlineFooter) footer()
        }
    }
}

/**
 * The trial as three dates under one hairline, like a line of an almanac: the first in gold
 * (it is now), the date small above what happens, the last with its price in the price face.
 */
@Composable
private fun TrialTimeline(steps: List<Pair<String, String>>, colors: TodayColors, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) {
        contentDescription = steps.joinToString(". ") { (d, w) -> "$d: $w" }
    }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            steps.forEachIndexed { i, _ ->
                Box(Modifier.size(7.dp).clip(androidx.compose.foundation.shape.CircleShape).background(if (i == 0) colors.gold else colors.inkMuted.copy(alpha = 0.5f)))
                if (i < steps.lastIndex) Box(Modifier.weight(1f).height(1.dp).background(colors.hairline))
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth()) {
            steps.forEachIndexed { i, (date, what) ->
                Column(
                    Modifier.weight(1f),
                    horizontalAlignment = when (i) { 0 -> Alignment.Start; steps.lastIndex -> Alignment.End; else -> Alignment.CenterHorizontally },
                ) {
                    Text(date.uppercase(), style = ProSmall.copy(fontSize = 11.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.SemiBold), color = if (i == 0) colors.gold else colors.inkSecondary, maxLines = 1)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        what,
                        style = TextStyle(fontFamily = com.orbitara.astrology.theme.OrbitaraNoteFamily, fontSize = 14.sp, lineHeight = 19.sp, fontFeatureSettings = "lnum"),
                        color = colors.ink,
                        textAlign = when (i) { 0 -> TextAlign.Start; steps.lastIndex -> TextAlign.End; else -> TextAlign.Center },
                        maxLines = 2,
                    )
                }
            }
        }
    }
}

/** One plan as a column in the pinned selector: its name, local price and a daily figure. */
@Composable
private fun ProPlanColumn(option: ProPlanOption, selected: Boolean, loaded: Boolean, enabled: Boolean, colors: TodayColors, modifier: Modifier, onClick: () -> Unit) {
    val border by animateColorAsState(if (selected) colors.gold else colors.hairline, label = "plan_border")
    val fill by animateColorAsState(if (selected) colors.gold.copy(alpha = if (colors.isDark) 0.12f else 0.08f) else Color.Transparent, label = "plan_fill")
    // No lift: the three plans share one baseline; the border and tint carry the choice.
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(fill)
            .border(if (selected) 1.5.dp else 1.dp, border, RoundedCornerShape(14.dp))
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The yearly plan is the one to choose: it alone wears a label, its real saving against twelve
        // monthly payments in the store's own prices, or "Best value" while that cannot be worked out.
        Text(option.saving?.let { "SAVE $it%" } ?: if (option.plan == ProPlan.Annual) "BEST VALUE" else " ", style = ProSmall.copy(fontSize = 12.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.Bold), color = colors.gold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(option.plan.title, style = ProLabel.copy(fontSize = 13.sp), color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        Text(option.price?.substringBefore('/') ?: if (loaded) "—" else "…", style = TextStyle(fontFamily = com.orbitara.astrology.theme.OrbitaraPriceFamily, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 27.sp, fontFeatureSettings = "lnum, tnum"),
            color = colors.ink, textAlign = TextAlign.Center)
        Text("per ${option.plan.period}", style = ProSmall.copy(fontSize = 12.sp), color = colors.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        // The store's own price over the plan's days, in the reader's currency.
        option.perDay?.let {
            Spacer(Modifier.height(4.dp))
            Text("$it a day", style = ProSmall.copy(fontFamily = com.orbitara.astrology.theme.OrbitaraNoteFamily, fontSize = 13.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "lnum"), color = if (selected) colors.gold else colors.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        option.trial?.let {
            Spacer(Modifier.height(4.dp))
            Text(it, style = ProSmall.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = colors.gold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ProPurchaseFooter(
    options: List<ProPlanOption>, option: ProPlanOption, busy: Boolean, processingLabel: String, entitled: Boolean,
    message: String?, isError: Boolean, loaded: Boolean, colors: TodayColors,
    onSelect: (ProPlan) -> Unit, onRetry: () -> Unit,
    onPurchase: () -> Unit, onTerms: () -> Unit, onClose: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().background(OrbitaraTheme.colors.canvas).windowInsetsPadding(WindowInsets.navigationBars), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalDivider(color = colors.hairline)
        Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (!entitled) {
                // What Orbitara's own early readers rated it, said as theirs: never a store rating.
                com.orbitara.astrology.ui.components.EarlyReaderRating(
                    centered = true,
                    modifier = Modifier.padding(top = 2.dp, bottom = 4.dp),
                )
                // Pinned with the button, as the large subscription apps do: the price is always
                // in view, but the page leads with what it buys.
                if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.35f) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp).selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        options.forEach { plan ->
                            ProPlanColumn(plan, plan.plan == option.plan, loaded, !busy && plan.price != null, colors, Modifier.fillMaxWidth()) { onSelect(plan.plan) }
                        }
                    }
                } else Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(top = 6.dp, bottom = 12.dp).selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { plan ->
                        ProPlanColumn(plan, plan.plan == option.plan, loaded, !busy && plan.price != null, colors, Modifier.weight(1f).fillMaxHeight()) { onSelect(plan.plan) }
                    }
                }
                if (loaded && options.none { it.price != null }) {
                    TextButton(onClick = onRetry, enabled = !busy) { Text("Couldn’t load prices · Try again", style = ProSmall, color = colors.gold) }
                }
            }
            AnimatedVisibility(!message.isNullOrBlank(), enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                Text(message.orEmpty(), style = ProSmall,
                    color = if (isError) MaterialTheme.colorScheme.error else colors.inkSecondary, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 8.dp).semantics { liveRegion = LiveRegionMode.Polite })
            }
            // The yearly plan's trial as three dates on one line, the way an almanac sets a
            // week: today Pro opens, the day before it ends we remind you, then the first charge.
            // Every date is worked out from the trial Play offers this account.
            val trial = option.trial
            val trialPrice = option.price?.substringBefore('/')
            if (!entitled && trial != null && trialPrice != null) {
                val parts = trial.removeSuffix(" free").split(' ')
                val days = parts.firstOrNull()?.toIntOrNull()?.let { n -> if (parts.getOrNull(1)?.startsWith("week") == true) n * 7 else n }
                if (days != null && days >= 2) {
                    val fmt = java.time.format.DateTimeFormatter.ofPattern("d MMM", java.util.Locale.getDefault())
                    val today = java.time.LocalDate.now()
                    TrialTimeline(
                        steps = listOf(
                            "Today" to "Everything in Pro",
                            today.plusDays((days - 1).toLong()).format(fmt) to "A reminder from us",
                            today.plusDays(days.toLong()).format(fmt) to "$trialPrice for the year",
                        ),
                        colors = colors,
                        modifier = Modifier.padding(top = 16.dp, bottom = 2.dp),
                    )
                }
            }
            Button(
                onClick = if (entitled) onClose else onPurchase,
                enabled = !busy && (entitled || option.price != null),
                modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                shape = RoundedCornerShape(27.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.primaryFill, contentColor = colors.primaryInk,
                    disabledContainerColor = colors.primaryFill.copy(alpha = 0.20f), disabledContentColor = colors.inkSecondary),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 15.dp),
            ) {
                if (busy) {
                    com.orbitara.astrology.ui.components.ActivityIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = colors.inkSecondary)
                    Spacer(Modifier.width(10.dp))
                }
                val price = option.price?.substringBefore('/')
                Text(when {
                    busy -> AnnotatedString(processingLabel)
                    entitled -> AnnotatedString("Back to Orbitara")
                    price == null -> AnnotatedString(if (loaded) "Prices unavailable" else "Loading…")
                    option.trial != null -> AnnotatedString("Begin your ${option.trial.removeSuffix(" free")} of Pro")
                    // The price on the button itself, as the store will charge it: no surprise
                    // on the next screen, and the figure set like a price, not like a label.
                    else -> buildAnnotatedString {
                        append("Get Pro  ·  ")
                        withStyle(SpanStyle(fontFamily = com.orbitara.astrology.theme.OrbitaraPriceFamily, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, fontFeatureSettings = "lnum")) { append(price) }
                        append(" a ${option.plan.period}")
                    }
                }, style = ProLabel.copy(fontSize = 16.sp), textAlign = TextAlign.Center)
            }
            // One centred paragraph under the button: the renewal terms, then the link inline,
            // so it wraps as a single block at any width or text size.
            val disclosure = if (entitled) "Orbitara Pro is active on your account." else proRenewalDisclosure(option)
            Text(
                buildAnnotatedString {
                    append(disclosure)
                    if (!entitled) {
                        append("  ")
                        withLink(LinkAnnotation.Clickable("terms", TextLinkStyles(SpanStyle(color = colors.inkSecondary, textDecoration = TextDecoration.Underline))) { if (!busy) onTerms() }) {
                            append("Terms\u00A0&\u00A0Privacy")
                        }
                    }
                },
                style = ProSmall.copy(fontFamily = com.orbitara.astrology.theme.OrbitaraNoteFamily, fontSize = 13.sp, lineHeight = 18.sp, fontFeatureSettings = "lnum"),
                color = colors.inkMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp),
            )
        }
    }
}

/** Orbitarians' own rating (private beta, Nov 2026; see CalculationProvenance.FAQS). */
internal const val PRO_READER_RATING = com.orbitara.astrology.data.SocialProof.EARLY_READER_RATING
