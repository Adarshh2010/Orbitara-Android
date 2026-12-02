package com.orbitara.astrology.ui.profile

import androidx.compose.ui.draw.drawBehind
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.PaywallContext
import com.orbitara.astrology.data.PreGeneratedContent
import com.orbitara.astrology.data.StreakManager
import com.orbitara.astrology.data.StreakMilestone
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.UserManager
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.ShimmerTextBlock
import com.orbitara.astrology.ui.home.today.PageEndMark
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.home.today.TodayReading
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.ReviewPrompter
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.launch
import java.time.LocalDate
import com.orbitara.astrology.ui.components.OrbitaraIcons

/**
 * Earliest streak milestone allowed to ask for a store review.
 *
 * Day 3 is the first claimable one, but three days is barely an opinion — a rating asked for
 * there is a rating given on first impressions. Day 7 is the first milestone that required
 * the user to come back after the novelty wore off.
 */
private const val REVIEW_PROMPT_FROM_DAY = 7

/**
 * The streak screen, built around one idea: the user should always see what they
 * stand to lose and what they gain next.
 *
 * Every figure here is derived from [StreakManager] — rewards come from
 * `milestonesFor`, and the recovery offer is the one `restoreStreak` actually
 * honours. No advertised number is written locally.
 */
@Composable
fun StreakRoadmapScreen(
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()
    val streakState by StreakManager.streakState.collectAsState()
    val userProfile = remember { UserManager.loadProfile(context) }
    val scope = rememberCoroutineScope()

    // System back closes this overlay.
    //
    // Declared here rather than at each call site because this screen is opened from two
    // places — the Home streak chip and the Profile stats row — and a handler added per host
    // is one a third host will forget. Living inside the overlay means it is registered
    // exactly when the overlay is on screen and cannot be omitted.
    //
    // What it fixes differs by host, and both were wrong:
    //
    //  - From Home (tab 0), MainScreen's own BackHandler is disabled because it only routes
    //    non-Home tabs back to Home. So back fell through to NavDisplay, which at the root
    //    has a single backstack entry and does nothing — the system then closed the app with
    //    this screen still open. Back appeared to quit from a subscreen.
    //
    //  - From Profile (tab 4), MainScreen's handler *was* enabled, so back jumped to Home.
    //    That skipped this overlay and destroyed the Profile tab's state on the way out, so
    //    returning to Profile showed the base screen rather than where the user had been.
    //
    // Registered after MainScreen's, so it wins: BackHandler resolves to the most recently
    // registered enabled handler, and this composable enters composition later.
    BackHandler {
        haptic.play(HapticFeedbackType.Light)
        onClose()
    }

    var showMysteryDialog by remember { mutableStateOf(false) }
    var openedMilestone by remember { mutableStateOf<StreakMilestone?>(null) }
    val claimNotice by StreakManager.claimNotice.collectAsState()
    LaunchedEffect(claimNotice) {
        claimNotice?.let {
            android.widget.Toast.makeText(context, it, android.widget.Toast.LENGTH_LONG).show()
            StreakManager.claimNotice.value = null
        }
    }
    var mysteryText by remember { mutableStateOf("") }
    var isFetchingMystery by remember { mutableStateOf(false) }
    var restoreError by remember { mutableStateOf<String?>(null) }

    val currentStreak = streakState.currentStreak
    var showShareStudio by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    if (showShareStudio) com.orbitara.astrology.ui.components.ShareStudio(
        title = "Look how far you've come", subtitle = "Small rituals feel even better together.",
        cardType = "streak", caption = "$currentStreak days of showing up for myself. Join me?",
        renderKey = currentStreak to streakState.longestStreak, onDismiss = { showShareStudio = false },
        allowNames = true, render = { names -> com.orbitara.astrology.utils.ShareCards.streak(
            context, if (names) userProfile?.name.orEmpty() else "", currentStreak, streakState.longestStreak,
        ) },
    )

    // Reward schedule comes from StreakManager so the advertised reward and the granted
    // reward are the same value. Do not reintroduce a local table here.
    val milestones = remember(currentStreak) { StreakManager.milestonesFor(currentStreak) }
    val nextMilestone = remember(currentStreak, milestones) {
        milestones.firstOrNull { it.day > currentStreak } ?: milestones.last()
    }
    val previousDay = remember(currentStreak, milestones) {
        milestones.lastOrNull { it.day <= currentStreak }?.day ?: 0
    }

    // The day-30 reveal is reachable twice — once when the milestone is claimed and
    // again from "View Treasury Box" afterwards — so the fetch lives in one place.
    val revealMystery: () -> Unit = {
        isFetchingMystery = true
        showMysteryDialog = true
        scope.launch {
            if (userProfile != null) {
                val prompt = "Thirty days in a row: write ${userProfile.name.ifBlank { "this reader" }} a short reward reading from their chart. " +
                    "Three short paragraphs: a strength they probably underuse, a pattern worth noticing in how they handle people, " +
                    "and one thing to try this month. Warm, specific to their placements, plain words, no mystical filler."
                mysteryText = runCatching {
                    com.orbitara.astrology.data.CosmicOracleManager.generateAskResponse(
                        prompt,
                        userProfile,
                        "streak_reveal",
                        false,
                        "",
                        metered = false,
                    )
                }.getOrNull()?.takeIf { it.isNotBlank() }
                    ?: "We couldn't reach Orbitara just now. Open this again in a moment and your reading will be here."
            }
            isFetchingMystery = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(OrbitaraTheme.colors.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        StreakTopBar(
            onClose = {
                haptic.play(HapticFeedbackType.Light)
                onClose()
            },
            onShare = {
                haptic.play(HapticFeedbackType.Medium)
                showShareStudio = true
            },
        )

        // One page in Today's own language: open type on the canvas, hairlines between
        // sections, gold words for actions. It was a stack of bordered cards, icon tiles,
        // stat boxes and teal chips, the one screen in the app that looked like a different app.
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
        ) {
            StreakHero(
                currentStreak = currentStreak,
                nextDay = nextMilestone.day,
                previousDay = previousDay,
            )

            if (streakState.recoverableStreak > 0) {
                Spacer(modifier = Modifier.height(28.dp))
                StreakRecovery(
                    lostStreak = streakState.recoverableStreak,
                    isPremium = SubscriptionManager.isPremiumUser.value,
                    errorMessage = restoreError,
                    onRestore = {
                        if (StreakManager.restoreStreak(context)) {
                            haptic.play(HapticFeedbackType.Success)
                            restoreError = null
                        } else {
                            haptic.play(HapticFeedbackType.Error)
                            restoreError =
                                "You need ${StreakManager.RESTORE_COST} questions to bring it back."
                        }
                    },
                    // Someone who just lost a long streak and cannot afford the buy-back is
                    // at the highest-intent moment the app ever gets. Offering the upgrade
                    // that makes recovery free answers the problem they already have,
                    // instead of leaving them on an error message with nowhere to go.
                    onUpgrade = {
                        haptic.play(HapticFeedbackType.Medium)
                        SubscriptionManager.showPaywall(
                            PaywallContext.StreakRisk(streakState.recoverableStreak)
                        )
                    },
                )
            }

            Spacer(modifier = Modifier.height(28.dp))
            val remaining = (nextMilestone.day - currentStreak).coerceAtLeast(0)
            val questionsLeft = SubscriptionManager.questionsRemaining.intValue
            StreakLedger(
                rows = listOf(
                    "Next reward" to when (remaining) {
                        0 -> "${nextMilestone.rewardLabel}, ready to claim"
                        1 -> "${nextMilestone.rewardLabel} tomorrow"
                        else -> "${nextMilestone.rewardLabel} in $remaining days"
                    },
                    "Best" to if (streakState.longestStreak == 1) "1 day" else "${streakState.longestStreak} days",
                    "Questions" to "$questionsLeft left",
                ),
            )

            Spacer(modifier = Modifier.height(36.dp))
            StreakMonth(activeDays = streakState.monthActiveDays)

            StreakSectionBreak()
            StreakProtection(
                freezesAvailable = streakState.freezesAvailable,
                freezesJustUsed = streakState.freezesJustUsed,
                vacationUntil = streakState.vacationUntil,
                isPremium = SubscriptionManager.isPremiumUser.value,
                onStartVacation = { days ->
                    haptic.play(HapticFeedbackType.Success)
                    StreakManager.startVacation(context, days)
                },
                onEndVacation = {
                    haptic.play(HapticFeedbackType.Light)
                    StreakManager.endVacation(context)
                },
                onSeePro = {
                    haptic.play(HapticFeedbackType.Medium)
                    SubscriptionManager.showPaywall(PaywallContext.Generic)
                },
            )

            StreakSectionBreak()
            val claimMilestone: (StreakMilestone) -> Unit = { milestone ->
                haptic.play(HapticFeedbackType.Success)
                // The credit amount is not passed in: StreakManager looks it up from
                // the same table this page rendered, so what was advertised is what
                // gets granted.
                // The day-30 reading opens once the server confirms the reward, not before:
                // a refused claim used to show the reading and "Almost" together.
                StreakManager.claimMilestone(
                    context, milestone.day,
                    onGranted = if (milestone.day == 30) revealMystery else null,
                )
                if (milestone.day != 30 && milestone.day >= REVIEW_PROMPT_FROM_DAY) {
                    // The best moment this app ever gets to ask for a rating: a reward
                    // just landed, on a screen the user opened themselves, on the
                    // strength of a week-plus habit they chose to keep. Day 30 is
                    // excluded because it opens the reveal dialog, and two dialogs
                    // racing for the same screen is how a good moment becomes an
                    // annoying one. ReviewPrompter owns every other guard.
                    ReviewPrompter.requestReview(context, "streak_milestone_${milestone.day}")
                }
            }
            openedMilestone?.let { m ->
                MilestoneDialog(
                    milestone = m,
                    currentStreak = currentStreak,
                    isUnlocked = streakState.unlockedMilestones.contains(m.day),
                    onClaim = {
                        openedMilestone = null
                        claimMilestone(m)
                    },
                    onDismiss = { openedMilestone = null },
                )
            }
            StreakMilestones(
                milestones = milestones,
                currentStreak = currentStreak,
                unlockedMilestones = streakState.unlockedMilestones,
                onOpen = { milestone ->
                    haptic.play(HapticFeedbackType.Selection)
                    openedMilestone = milestone
                },
                onClaim = claimMilestone,
                onViewTreasury = {
                    haptic.play(HapticFeedbackType.Medium)
                    revealMystery()
                },
            )

            Spacer(modifier = Modifier.height(56.dp))
            PageEndMark()
            Spacer(modifier = Modifier.height(40.dp))
        }
    }

    if (showMysteryDialog) {
        MysteryDialog(
            isFetching = isFetchingMystery,
            text = mysteryText,
            onDismiss = { showMysteryDialog = false },
        )
    }
}

/** Space, a hairline, space: the same break Today puts between its sections. */
@Composable
private fun StreakSectionBreak() {
    Spacer(modifier = Modifier.height(36.dp))
    TodayHairline()
    Spacer(modifier = Modifier.height(30.dp))
}

/** A gold word that does something: the page's only kind of secondary action. */
@Composable
private fun StreakLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, description: String = text) {
    val c = rememberTodayColors()
    Text(
        text = text,
        style = TodayCaption.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
        color = c.gold,
        modifier = modifier
            .heightIn(min = 48.dp)
            .pressable(onClick = onClick)
            .semantics { contentDescription = description }
            .padding(vertical = 14.dp),
    )
}

@Composable
private fun StreakTopBar(onClose: () -> Unit, onShare: () -> Unit) {
    val c = rememberTodayColors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 24.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClose) {
            Icon(OrbitaraIcons.Close, contentDescription = "Close", tint = c.ink)
        }
        Spacer(modifier = Modifier.weight(1f))
        StreakLink(text = "Share", onClick = onShare, description = "Share your streak")
    }
}

/**
 * Hero: the flame, the count as a sentence, and a rule that fills between the last milestone
 * and the next.
 *
 * The rule is deliberately segment-relative rather than absolute: at day 42 of a 50-day
 * target an absolute one looks nearly full and stops motivating, while the segment shows
 * real movement every single day.
 */
@Composable
private fun StreakHero(
    currentStreak: Int,
    nextDay: Int,
    previousDay: Int,
) {
    val c = rememberTodayColors()
    val reduce = com.orbitara.astrology.utils.LocalMotionPreferences.current.reduceMotion
    val span = (nextDay - previousDay).coerceAtLeast(1)
    val share = (currentStreak - previousDay).coerceIn(0, span).toFloat() / span
    // The Moon is the progress: it was new at the last milestone and will be full at the next.
    val grown = remember { androidx.compose.animation.core.Animatable(if (reduce) 1f else 0f) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (!reduce) grown.animateTo(1f, tween(3200, 200, easing = androidx.compose.animation.core.CubicBezierEasing(0.3f, 0.1f, 0.15f, 1f)))
    }
    Column(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        com.orbitara.astrology.ui.home.today.MoonFilm(
            // A little light from the first day, so a new streak is never a black disc.
            elongation = { (28f + 152f * share) * grown.value },
            size = 196.dp,
        )
        Spacer(modifier = Modifier.height(16.dp))
        // The flame keeps its fire: it burns in place and needs nothing drawn around it.
        com.orbitara.astrology.ui.components.CosmicStreakFlame(
            size = 36.dp,
            isActive = currentStreak > 0,
            emberCount = 6,
        )
        Spacer(modifier = Modifier.height(10.dp))
        val shown = (currentStreak * grown.value + 0.5f).toInt()
        Text(
            text = when {
                currentStreak == 0 -> "Your streak starts today"
                currentStreak == 1 -> "1 day in a row"
                else -> "$shown days in a row"
            },
            // Lining figures: the serif's old-style "1" reads as a capital I at this size.
            style = OrbitaraHeroHeadline.copy(fontSize = 40.sp, lineHeight = 46.sp, letterSpacing = (-0.4).sp, fontFeatureSettings = "lnum, tnum"),
            color = c.ink,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.semantics { contentDescription = if (currentStreak == 1) "1 day in a row" else "$currentStreak days in a row" },
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            "Your Moon is full on day $nextDay",
            style = com.orbitara.astrology.theme.OrbitaraRitual.copy(fontSize = 18.sp, lineHeight = 24.sp, fontFeatureSettings = "lnum"),
            color = c.gold,
        )
    }
}

/**
 * Shown only on the day a break is noticed, because that is the only day
 * [StreakManager.restoreStreak] will honour the offer. Premium restores free.
 */
@Composable
private fun StreakRecovery(
    lostStreak: Int,
    isPremium: Boolean,
    errorMessage: String?,
    onRestore: () -> Unit,
    onUpgrade: () -> Unit,
) {
    val c = rememberTodayColors()
    Column(modifier = Modifier.fillMaxWidth()) {
        TodayHairline()
        Spacer(modifier = Modifier.height(22.dp))
        Text(
            text = "Your $lostStreak-day streak can come back",
            style = OrbitaraTitle.copy(fontSize = 24.sp, lineHeight = 30.sp),
            color = c.ink,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (isPremium) {
                "Pro covers this. Restore it at no cost, today only."
            } else {
                "Bring it back for ${StreakManager.RESTORE_COST} questions, today only."
            },
            style = TodayReading,
            color = c.inkSecondary,
        )
        Spacer(modifier = Modifier.height(18.dp))
        TodayPrimaryPill(
            text = if (isPremium) "Restore free" else "Restore for ${StreakManager.RESTORE_COST} questions",
            onClick = onRestore,
        )
        if (errorMessage != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = errorMessage, style = TodayCaption, color = c.inkSecondary)
            StreakLink(text = "Go Pro and restore it free", onClick = onUpgrade)
        }
    }
}

/** The figures as a ledger, set like Wear and Carry on Today: a gold label, the value in serif. */
@Composable
private fun StreakLedger(rows: List<Pair<String, String>>) {
    val c = rememberTodayColors()
    Column(modifier = Modifier.fillMaxWidth()) {
        TodayHairline()
        rows.forEach { (label, value) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(vertical = 12.dp)
                    .semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, style = OrbitaraRitual.copy(fontSize = 18.sp), color = c.gold, modifier = Modifier.weight(0.38f))
                Text(value, style = OrbitaraTitle.copy(fontFeatureSettings = "lnum"), color = c.ink, modifier = Modifier.weight(0.62f))
            }
        }
        TodayHairline()
    }
}

/**
 * The current month as plain numerals. Active days come from [StreakManager], which records
 * them on every launch, so this is a record of real opens rather than a back-calculation from
 * the streak count (which would wrongly fill in missed days). A day that was opened is in ink
 * in a gold disc; today wears a gold ring.
 */
@Composable
private fun StreakMonth(activeDays: Set<Int>) {
    val c = rememberTodayColors()
    val today = remember { LocalDate.now() }
    val daysInMonth = remember(today) { today.lengthOfMonth() }
    val currentStreak = StreakManager.streakState.collectAsState().value.currentStreak
    val effectiveActiveDays = remember(today, activeDays, currentStreak) {
        val streakLeadIn = (0 until currentStreak.coerceAtLeast(1).coerceAtMost(today.dayOfMonth))
            .map { today.dayOfMonth - it }
            .toSet()
        activeDays + streakLeadIn + today.dayOfMonth
    }
    val monthName = remember(today) {
        today.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())
    }

    // The opened days light one after another when the month is scrolled to.
    val reduce = com.orbitara.astrology.utils.LocalMotionPreferences.current.reduceMotion
    val onScreen = com.orbitara.astrology.utils.rememberOnScreen()
    val lit = remember { androidx.compose.animation.core.Animatable(if (reduce) 1f else 0f) }
    androidx.compose.runtime.LaunchedEffect(onScreen.seen) {
        if (!reduce && onScreen.seen) lit.animateTo(1f, tween(1800, 150, easing = androidx.compose.animation.core.LinearEasing))
    }
    val order = remember(effectiveActiveDays) { effectiveActiveDays.sorted().withIndex().associate { it.value to it.index } }

    Column(modifier = Modifier.fillMaxWidth().then(onScreen.modifier)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(monthName, style = OrbitaraTitle.copy(fontSize = 24.sp, lineHeight = 30.sp), color = c.ink)
            Text(
                if (effectiveActiveDays.size == 1) "1 day so far" else "${effectiveActiveDays.size} days so far",
                style = TodayCaption,
                color = c.inkSecondary,
                modifier = Modifier.padding(bottom = 3.dp),
            )
        }
        Spacer(modifier = Modifier.height(14.dp))

        // 7 per row keeps the grid reading as a calendar week.
        val rows = (daysInMonth + 6) / 7
        for (row in 0 until rows) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (col in 0 until 7) {
                    val day = row * 7 + col + 1
                    if (day > daysInMonth) {
                        Spacer(modifier = Modifier.weight(1f))
                        continue
                    }
                    val isActive = effectiveActiveDays.contains(day)
                    val isToday = day == today.dayOfMonth
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 4.dp)
                            .semantics(mergeDescendants = true) {
                                contentDescription = "$monthName $day" + (if (isToday) ", today" else "") + if (isActive) ", opened" else ""
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val turn = order[day]?.let { n ->
                            val step = 1f / (order.size + 3)
                            ((lit.value - n * step) / (step * 4)).coerceIn(0f, 1f)
                        } ?: 0f
                        val glow = turn * turn * (3f - 2f * turn)
                        val fill = c.gold
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .then(if (isToday) Modifier.border(1.dp, c.gold, CircleShape) else Modifier)
                                .drawBehind { if (glow > 0f) drawCircle(fill, radius = 15.dp.toPx() * (0.6f + 0.4f * glow), alpha = glow) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "$day",
                                style = OrbitaraTitle.copy(fontSize = 18.sp, lineHeight = 22.sp, fontFeatureSettings = "lnum"),
                                color = androidx.compose.ui.graphics.lerp(c.inkSecondary, OrbitaraTheme.colors.canvas, glow),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Earned freezes and the vacation hold: the protection that acts *before* a break, with what
 * Pro adds after one said in a single line under it. Keeping comes first on purpose; leading
 * with the paid recovery framed the streak as something you insure rather than something you keep.
 *
 * The banked count is stated as "n of 3" rather than a bare number so the cap is legible
 * without tapping anything: a user who does not know freezes are finite will not think to
 * spend the days carefully, and one who does not know they exist gets no reassurance from
 * holding them.
 */
@Composable
private fun StreakProtection(
    freezesAvailable: Int,
    freezesJustUsed: Int,
    vacationUntil: java.time.LocalDate?,
    isPremium: Boolean,
    onStartVacation: (Long) -> Unit,
    onEndVacation: () -> Unit,
    onSeePro: () -> Unit,
) {
    val c = rememberTodayColors()
    val onVacation = vacationUntil != null
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = if (onVacation) "Streak on hold" else "Streak freezes",
            style = OrbitaraTitle.copy(fontSize = 24.sp, lineHeight = 30.sp),
            color = c.ink,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = when {
                vacationUntil != null ->
                    "Protected through ${vacationUntil.format(HOLD_DATE_FORMAT)}. " +
                        "Missed days will not break your run."
                freezesAvailable > 0 ->
                    "$freezesAvailable of ${StreakManager.MAX_FREEZES} banked. " +
                        "One is spent automatically if you miss a day."
                else ->
                    "Keep your streak ${7} more days to earn one. " +
                        "A freeze covers a missed day automatically."
            },
            style = TodayReading,
            color = c.inkSecondary,
        )

        // Shown only on the open that actually spent one, so the user learns why their
        // streak survived a day they know they missed. Without this the freeze is
        // invisible and reads as a bug in the streak counter.
        if (freezesJustUsed > 0) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = if (freezesJustUsed == 1) {
                    "A freeze covered the day you missed. Your streak is intact."
                } else {
                    "$freezesJustUsed freezes covered the days you missed. Your streak is intact."
                },
                style = TodayReading,
                color = c.gold,
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        if (onVacation) {
            StreakLink(text = "End hold", onClick = onEndVacation, description = "End the streak hold early")
        } else {
            // Free and unmetered on purpose. Charging to pause a number the app
            // invented monetises anxiety, and a user who cannot pause abandons the
            // streak the first time life makes it impossible, taking the daily
            // open with it.
            Row(
                horizontalArrangement = Arrangement.spacedBy(22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Going away?", style = TodayCaption.copy(fontSize = 15.sp), color = c.inkSecondary)
                listOf(3L, 7L, 14L).forEach { days ->
                    StreakLink(
                        text = "$days days",
                        onClick = { onStartVacation(days) },
                        description = "Hold my streak for $days days",
                    )
                }
            }
        }

        // The Pro benefit names free recovery specifically because that is the behaviour
        // StreakManager.restoreStreak implements for subscribers; nothing here is aspirational.
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = if (isPremium) {
                "With Pro, a lost streak comes back for free."
            } else {
                "Pro brings a lost streak back for free instead of ${StreakManager.RESTORE_COST} questions."
            },
            style = TodayReading,
            color = c.inkSecondary,
        )
        if (!isPremium) StreakLink(text = "See Pro", onClick = onSeePro)
    }
}

private val HOLD_DATE_FORMAT: java.time.format.DateTimeFormatter =
    java.time.format.DateTimeFormatter.ofPattern("d MMM")

/**
 * The rewards ahead, as dated lines between hairlines: the day, what it is called and what it
 * gives. Every line opens; a reached one that has not been claimed carries its claim as a
 * gold word. No rail, nodes or lock icons.
 */
@Composable
private fun StreakMilestones(
    milestones: List<StreakMilestone>,
    currentStreak: Int,
    unlockedMilestones: Set<Int>,
    onOpen: (StreakMilestone) -> Unit,
    onClaim: (StreakMilestone) -> Unit,
    onViewTreasury: () -> Unit,
) {
    val c = rememberTodayColors()
    Text(
        text = "Milestones",
        style = OrbitaraTitle.copy(fontSize = 24.sp, lineHeight = 30.sp),
        color = c.ink,
    )
    Spacer(modifier = Modifier.height(14.dp))
    TodayHairline()

    milestones.forEach { milestone ->
        val isReached = currentStreak >= milestone.day
        val isUnlocked = unlockedMilestones.contains(milestone.day)
        val isClaimable = isReached && !isUnlocked

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pressable(scaleTo = 0.99f) { onOpen(milestone) }
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                text = "DAY ${milestone.day}",
                style = OrbitaraEyebrow,
                color = if (isReached) c.gold else c.inkMuted,
                modifier = Modifier.width(76.dp).padding(top = 6.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = milestone.title,
                    style = OrbitaraTitle,
                    color = if (isReached) c.ink else c.inkSecondary,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = milestone.rewardLabel,
                    style = TodayCaption,
                    color = if (isUnlocked) c.inkMuted else c.inkSecondary,
                )
                if (isClaimable) {
                    StreakLink(
                        text = if (milestone.day == 30) "Open it" else "Claim reward",
                        onClick = { onClaim(milestone) },
                    )
                } else if (milestone.day == 30 && isUnlocked) {
                    StreakLink(text = "See what you got", onClick = onViewTreasury)
                }
            }
            if (isUnlocked) {
                Text(
                    text = "Opened",
                    style = TodayCaption,
                    color = c.inkMuted,
                    modifier = Modifier.padding(start = 12.dp, top = 5.dp),
                )
            }
        }
        TodayHairline()
    }
}

@Composable
private fun MilestoneDialog(
    milestone: StreakMilestone,
    currentStreak: Int,
    isUnlocked: Boolean,
    onClaim: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isReached = currentStreak >= milestone.day
    val daysLeft = (milestone.day - currentStreak).coerceAtLeast(0)
    com.orbitara.astrology.ui.components.OrbitaraDialog(
        onDismissRequest = onDismiss,
        title = "Day ${milestone.day} · ${milestone.title}",
        message = when {
            isUnlocked -> "Opened. It's already in your account."
            isReached -> "Ready to open."
            daysLeft == 1 -> "1 more day. Come back tomorrow."
            else -> "$daysLeft more days. You're on day $currentStreak."
        },
        actions = if (isReached && !isUnlocked) {
            listOf(com.orbitara.astrology.ui.components.OrbitaraDialogAction("Open it") { onClaim() }, com.orbitara.astrology.ui.components.OrbitaraDialogAction("Not now", role = com.orbitara.astrology.ui.components.ActionRole.Cancel) { onDismiss() })
        } else {
            listOf(com.orbitara.astrology.ui.components.OrbitaraDialogAction("Close", role = com.orbitara.astrology.ui.components.ActionRole.Cancel) { onDismiss() })
        },
    ) {
        Text(
            text = milestone.rewardLabel,
            style = com.orbitara.astrology.theme.OrbitaraTitle.copy(fontSize = 21.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center),
            color = com.orbitara.astrology.ui.home.today.rememberTodayColors().gold,
        )
    }
}

@Composable
private fun MysteryDialog(isFetching: Boolean, text: String, onDismiss: () -> Unit) {
    com.orbitara.astrology.ui.components.OrbitaraDialog(
        onDismissRequest = onDismiss,
        title = "A reading you earned",
        actions = listOf(com.orbitara.astrology.ui.components.OrbitaraDialogAction("Close", role = com.orbitara.astrology.ui.components.ActionRole.Cancel) { onDismiss() }),
    ) {
        val tc = com.orbitara.astrology.ui.home.today.rememberTodayColors()
        if (isFetching) {
            // Paragraph-shaped placeholder: the dialog keeps the finished text's height.
            Column(modifier = Modifier.fillMaxWidth()) {
                ShimmerTextBlock(lines = 5, lineHeight = 16.dp)
                Spacer(modifier = Modifier.height(12.dp))
                Text("Reading your chart for today…", color = tc.inkSecondary, style = com.orbitara.astrology.ui.home.today.TodayCaption)
            }
        } else {
            Text(
                text = text,
                color = tc.ink,
                style = com.orbitara.astrology.ui.home.today.TodayReading.copy(fontSize = 16.sp, lineHeight = 24.sp),
            )
        }
    }
}
