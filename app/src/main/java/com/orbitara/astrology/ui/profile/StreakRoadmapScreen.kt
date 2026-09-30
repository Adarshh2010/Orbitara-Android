package com.orbitara.astrology.ui.profile

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.PaywallContext
import com.orbitara.astrology.data.PreGeneratedContent
import com.orbitara.astrology.data.StreakManager
import com.orbitara.astrology.data.StreakMilestone
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.UserManager
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.ui.components.LiquidGlassCard
import com.orbitara.astrology.ui.components.ShimmerTextBlock
import com.orbitara.astrology.ui.components.iosPressable
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.deviceTiltParallax
import com.orbitara.astrology.utils.ReviewPrompter
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.launch
import java.time.LocalDate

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
            .background(SystemDarkBackground)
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
                com.orbitara.astrology.utils.ShareUtils.shareStreak(
                    context = context,
                    userName = userProfile?.name ?: "",
                    currentStreak = currentStreak,
                    longestStreak = streakState.longestStreak,
                )
            },
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = CosmicSpacing.Medium.dp),
        ) {
            StreakHero(
                currentStreak = currentStreak,
                nextDay = nextMilestone.day,
                previousDay = previousDay,
                longestStreak = streakState.longestStreak,
                rewardName = nextMilestone.rewardLabel,
            )

            if (streakState.recoverableStreak > 0) {
                Spacer(modifier = Modifier.height(16.dp))
                RecoveryCard(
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

            Spacer(modifier = Modifier.height(16.dp))
            StreakStatsRow(
                longestStreak = streakState.longestStreak,
                questions = SubscriptionManager.questionsRemaining.intValue,
                daysThisMonth = streakState.monthActiveDays.size,
            )

            Spacer(modifier = Modifier.height(16.dp))
            NextRewardCard(milestone = nextMilestone, currentStreak = currentStreak)

            Spacer(modifier = Modifier.height(16.dp))
            MonthProgressCard(activeDays = streakState.monthActiveDays)

            Spacer(modifier = Modifier.height(16.dp))
            StreakProtectionCard(
                freezesAvailable = streakState.freezesAvailable,
                freezesJustUsed = streakState.freezesJustUsed,
                vacationUntil = streakState.vacationUntil,
                onStartVacation = { days ->
                    haptic.play(HapticFeedbackType.Success)
                    StreakManager.startVacation(context, days)
                },
                onEndVacation = {
                    haptic.play(HapticFeedbackType.Light)
                    StreakManager.endVacation(context)
                },
            )

            Spacer(modifier = Modifier.height(16.dp))
            PremiumPerkCard(isPremium = SubscriptionManager.isPremiumUser.value)

            Spacer(modifier = Modifier.height(28.dp))
            val claimMilestone: (StreakMilestone) -> Unit = { milestone ->
                haptic.play(HapticFeedbackType.Success)
                // The credit amount is not passed in: StreakManager looks it up from
                // the same table this card rendered, so what was advertised is what
                // gets granted.
                StreakManager.claimMilestone(context, milestone.day)
                if (milestone.day == 30) {
                    revealMystery()
                } else if (milestone.day >= REVIEW_PROMPT_FROM_DAY) {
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
            MilestoneTimeline(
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

            Spacer(modifier = Modifier.height(120.dp))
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
@Composable
private fun StreakTopBar(onClose: () -> Unit, onShare: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClose) {
            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = LabelPrimary)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "DAILY RITUAL",
                style = OrbitaraEyebrow,
                color = AccentOrange,
            )
            Text(
                text = "Your Streak",
                style = MaterialTheme.typography.titleLarge,
                color = LabelPrimary,
                fontWeight = FontWeight.Bold,
            )
        }
        IconButton(onClick = onShare) {
            Icon(Icons.Rounded.Share, contentDescription = "Share streak", tint = AccentOrange)
        }
    }
}

/**
 * Hero: a flame inside a ring that fills between the last milestone and the next.
 *
 * The ring is deliberately segment-relative rather than absolute — at day 42 of a
 * 50-day target an absolute ring looks nearly full and stops motivating, while the
 * segment ring shows real movement every single day.
 */
@Composable
private fun StreakHero(
    currentStreak: Int,
    nextDay: Int,
    previousDay: Int,
    longestStreak: Int = 0,
    rewardName: String = "",
) {
    val span = (nextDay - previousDay).coerceAtLeast(1)
    val done = (currentStreak - previousDay).coerceIn(0, span)
    val target = done.toFloat() / span.toFloat()

    val progress by animateFloatAsState(
        targetValue = target,
        // 420ms, down from 1400. A progress bar the user is actively looking at, filling to a value
        // they already know — a second and a half of travel adds no information and delays the one
        // number the screen exists to show. Pulled onto the shared scale; see CosmicMotion.
        animationSpec = tween(CosmicMotion.Deliberate, easing = FastOutSlowInEasing),
        label = "heroProgress",
    )

    // Two out-of-phase waves so scale and alpha never peak together, which reads as
    // fire rather than a uniform throb.
    val flame = rememberInfiniteTransition(label = "flame")
    val flameScale by flame.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(
            animation = tween(720, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "flameScale",
    )
    val flameAlpha by flame.animateFloat(
        initialValue = 0.8f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "flameAlpha",
    )
    val halo by flame.animateFloat(
        initialValue = 0.12f,
        targetValue = 0.26f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "halo",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(208.dp)
                .deviceTiltParallax(depthX = 8.dp, depthY = 8.dp, rotationMaxDeg = 3f),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(176.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                AccentOrange.copy(alpha = halo),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )
            val trackColor = SystemDarkGrouped
            Canvas(modifier = Modifier.size(208.dp)) {
                val stroke = 12.dp.toPx()
                val inset = stroke / 2f
                val arcSize = androidx.compose.ui.geometry.Size(
                    size.width - stroke,
                    size.height - stroke,
                )
                drawArc(
                    color = trackColor,
                    startAngle = 130f,
                    sweepAngle = 280f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
                if (progress > 0f) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(AccentOrange, AccentGold, AccentOrange),
                        ),
                        startAngle = 130f,
                        sweepAngle = 280f * progress,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                com.orbitara.astrology.ui.components.CosmicStreakFlame(
                    size = 54.dp,
                    isActive = currentStreak > 0,
                    emberCount = 6,
                    modifier = Modifier.graphicsLayer {
                        scaleX = flameScale
                        scaleY = flameScale
                        alpha = flameAlpha
                    }
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "$currentStreak",
                    fontSize = 68.sp,
                    lineHeight = 72.sp,
                    color = LabelPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (currentStreak == 1) "DAY" else "DAYS",
                    style = MaterialTheme.typography.labelMedium,
                    color = LabelSecondary,
                    letterSpacing = 3.sp,
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Days in a row you opened your reading",
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = LabelSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(2.dp))
        val remaining = (nextDay - currentStreak).coerceAtLeast(0)
        val bestText = if (longestStreak > currentStreak) " · Best: $longestStreak days" else " · Your personal best"
        val rewardNotice = if (rewardName.isNotBlank()) {
            when {
                remaining == 0 -> "Next reward: $rewardName · Ready to claim below"
                remaining == 1 -> "Next reward: $rewardName in 1 day"
                else -> "Next reward: $rewardName in $remaining days"
            }
        } else {
            when {
                remaining == 0 -> "Milestone reached. Claim your reward below."
                remaining == 1 -> "1 day to your next reward"
                else -> "$remaining days to your next reward"
            }
        }
        Text(
            text = "$rewardNotice$bestText",
            style = MaterialTheme.typography.bodySmall,
            color = LabelTertiary,
            textAlign = TextAlign.Center,
        )
    }
}
/**
 * Shown only on the day a break is noticed, because that is the only day
 * [StreakManager.restoreStreak] will honour the offer. Premium restores free.
 */
@Composable
private fun RecoveryCard(
    lostStreak: Int,
    isPremium: Boolean,
    errorMessage: String?,
    onRestore: () -> Unit,
    onUpgrade: () -> Unit,
) {
    LiquidGlassCard(modifier = Modifier.fillMaxWidth(), borderAlpha = 0.22f) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(AccentOrange.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.HistoryToggleOff,
                        contentDescription = null,
                        tint = AccentOrange,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Streak recovery",
                        style = MaterialTheme.typography.titleMedium,
                        color = LabelPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Your $lostStreak-day streak can be restored today.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LabelSecondary,
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = if (isPremium) {
                    "Your subscription covers this. Restore it at no cost — today only."
                } else {
                    "Bring back your $lostStreak-day streak for ${StreakManager.RESTORE_COST} questions. Available today only."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = LabelSecondary,
                lineHeight = 20.sp,
            )
            Spacer(modifier = Modifier.height(14.dp))
            GoldenButton(
                text = if (isPremium) "Restore Free" else "Restore for ${StreakManager.RESTORE_COST} Questions",
                onClick = onRestore,
                modifier = Modifier.fillMaxWidth().height(44.dp),
            )
            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = AccentOrange,
                )
                Spacer(modifier = Modifier.height(10.dp))
                TextButton(
                    onClick = onUpgrade,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Go Pro and restore it free",
                        style = MaterialTheme.typography.labelLarge,
                        color = AccentGold,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun StreakStatsRow(longestStreak: Int, questions: Int, daysThisMonth: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        StatTile(
            icon = Icons.Rounded.EmojiEvents,
            tint = AccentGold,
            value = "$longestStreak",
            label = "BEST",
            modifier = Modifier.weight(1f),
        )
        StatTile(
            icon = Icons.Rounded.ChatBubbleOutline,
            tint = AccentPurple,
            value = "$questions",
            label = "QUESTIONS",
            modifier = Modifier.weight(1f),
        )
        StatTile(
            icon = Icons.Rounded.CalendarMonth,
            tint = AccentTeal,
            value = "$daysThisMonth",
            label = "THIS MONTH",
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun StatTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(CosmicRadius.Medium.dp))
            .background(CardBackgroundSubtle)
            .border(1.dp, SeparatorColor.copy(alpha = 0.5f), RoundedCornerShape(CosmicRadius.Medium.dp))
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = LabelPrimary,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LabelTertiary,
            letterSpacing = 0.8.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun NextRewardCard(milestone: StreakMilestone, currentStreak: Int) {
    val remaining = (milestone.day - currentStreak).coerceAtLeast(0)
    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(AccentGold.copy(alpha = 0.24f), AccentOrange.copy(alpha = 0.10f)),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (milestone.perk != null) Icons.Rounded.CardGiftcard
                    else Icons.Rounded.GeneratingTokens,
                    contentDescription = null,
                    tint = AccentGold,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "NEXT REWARD",
                    style = MaterialTheme.typography.labelSmall,
                    color = LabelTertiary,
                    letterSpacing = 1.4.sp,
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = milestone.rewardLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = LabelPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = if (remaining == 0) {
                        "${milestone.title} — ready to claim"
                    } else {
                        "${milestone.title} on day ${milestone.day}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = LabelSecondary,
                )
            }
        }
    }
}
/**
 * Calendar grid of the current month. Active days come from [StreakManager], which
 * records them on every launch, so the grid is a record of real opens rather than a
 * back-calculation from the streak count (which would wrongly fill in missed days).
 */
@Composable
private fun MonthProgressCard(activeDays: Set<Int>) {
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

    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = monthName.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = LabelTertiary,
                    letterSpacing = 1.4.sp,
                )
                Text(
                    text = "${effectiveActiveDays.size} of $daysInMonth days",
                    style = MaterialTheme.typography.labelSmall,
                    color = AccentTeal,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(modifier = Modifier.height(14.dp))

            // 7 per row keeps the grid reading as a calendar week.
            val rows = (daysInMonth + 6) / 7
            for (row in 0 until rows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (col in 0 until 7) {
                        val day = row * 7 + col + 1
                        if (day > daysInMonth) {
                            Spacer(modifier = Modifier.weight(1f))
                            continue
                        }
                        val isActive = effectiveActiveDays.contains(day)
                        val isToday = day == today.dayOfMonth
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    if (isActive) AccentOrange.copy(alpha = 0.22f)
                                    else SystemDarkGrouped.copy(alpha = 0.5f),
                                )
                                .then(
                                    if (isToday) Modifier.border(
                                        1.5.dp,
                                        AccentOrange,
                                        RoundedCornerShape(9.dp),
                                    ) else Modifier,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "$day",
                                fontSize = 11.sp,
                                color = when {
                                    isActive -> AccentOrange
                                    isToday -> LabelPrimary
                                    else -> LabelQuaternary
                                },
                                fontWeight = if (isActive || isToday) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }
                if (row < rows - 1) Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

/**
 * Earned freezes and the vacation hold — the protection that acts *before* a break.
 *
 * Deliberately above [PremiumPerkCard], because this is the mechanic that keeps a streak
 * alive and that one only describes buying it back afterwards. Showing the paid recovery
 * first framed the streak as something you insure rather than something you keep.
 *
 * The banked count is stated as "n of 3" rather than a bare number so the cap is legible
 * without tapping anything: a user who does not know freezes are finite will not think to
 * spend the days carefully, and one who does not know they exist gets no reassurance from
 * holding them.
 */
@Composable
private fun StreakProtectionCard(
    freezesAvailable: Int,
    freezesJustUsed: Int,
    vacationUntil: java.time.LocalDate?,
    onStartVacation: (Long) -> Unit,
    onEndVacation: () -> Unit,
) {
    val onVacation = vacationUntil != null
    LiquidGlassCard(modifier = Modifier.fillMaxWidth(), borderAlpha = 0.18f) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(AccentTeal.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (onVacation) Icons.Rounded.BeachAccess else Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = AccentTeal,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (onVacation) "Streak on hold" else "Streak freezes",
                        style = MaterialTheme.typography.titleSmall,
                        color = LabelPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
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
                        style = MaterialTheme.typography.bodySmall,
                        color = LabelSecondary,
                        lineHeight = 18.sp,
                    )
                }
            }

            // Shown only on the open that actually spent one, so the user learns why their
            // streak survived a day they know they missed. Without this the freeze is
            // invisible and reads as a bug in the streak counter.
            if (freezesJustUsed > 0) {
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(CosmicRadius.Medium.dp))
                        .background(AccentTeal.copy(alpha = 0.12f))
                        .padding(12.dp),
                ) {
                    Text(
                        text = if (freezesJustUsed == 1) {
                            "A freeze covered the day you missed. Your streak is intact."
                        } else {
                            "$freezesJustUsed freezes covered the days you missed. Your streak is intact."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = AccentTeal,
                        lineHeight = 18.sp,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (onVacation) {
                Text(
                    text = "End hold",
                    style = MaterialTheme.typography.labelLarge,
                    color = AccentTeal,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(CosmicRadius.Small.dp))
                        .iosPressable(hapticType = HapticFeedbackType.Medium) { onEndVacation() }
                        .padding(vertical = 6.dp, horizontal = 4.dp)
                        .semantics { contentDescription = "End the streak hold early" },
                )
            } else {
                Text(
                    text = "GOING AWAY?",
                    style = MaterialTheme.typography.labelSmall,
                    color = LabelTertiary,
                    letterSpacing = 1.4.sp,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Free and unmetered on purpose. Charging to pause a number the app
                    // invented monetises anxiety, and a user who cannot pause abandons the
                    // streak the first time life makes it impossible — taking the daily
                    // open with it.
                    listOf(3L, 7L, 14L).forEach { days ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(CosmicRadius.Full.dp))
                                .background(AccentTeal.copy(alpha = 0.12f))
                                .iosPressable(hapticType = HapticFeedbackType.Selection) { onStartVacation(days) }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                                .semantics {
                                    contentDescription = "Hold my streak for $days days"
                                },
                        ) {
                            Text(
                                text = "$days days",
                                style = MaterialTheme.typography.labelMedium,
                                color = AccentTeal,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

private val HOLD_DATE_FORMAT: java.time.format.DateTimeFormatter =
    java.time.format.DateTimeFormatter.ofPattern("d MMM")

/**
 * States the premium streak benefit. The copy names free recovery specifically
 * because that is the behaviour [StreakManager.restoreStreak] implements for
 * subscribers — nothing here is aspirational.
 */
@Composable
private fun PremiumPerkCard(isPremium: Boolean) {
    LiquidGlassCard(modifier = Modifier.fillMaxWidth(), borderAlpha = 0.18f) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(AccentPurple.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isPremium) Icons.Rounded.WorkspacePremium else Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = AccentPurple,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isPremium) "Premium streak shield active" else "Premium streak shield",
                    style = MaterialTheme.typography.titleSmall,
                    color = LabelPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = if (isPremium) {
                        "Miss a day and you can restore your streak for free."
                    } else {
                        "Subscribers restore a lost streak for free instead of ${StreakManager.RESTORE_COST} questions."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = LabelSecondary,
                    lineHeight = 18.sp,
                )
            }
        }
    }
}

@Composable
private fun MilestoneTimeline(
    milestones: List<StreakMilestone>,
    currentStreak: Int,
    unlockedMilestones: Set<Int>,
    onOpen: (StreakMilestone) -> Unit,
    onClaim: (StreakMilestone) -> Unit,
    onViewTreasury: () -> Unit,
) {
    Text(
        text = "MILESTONES",
        // Shared eyebrow style. This was labelSmall plus a hand-written letterSpacing, one of
        // roughly a dozen such pairs across the app that each picked their own tracking
        // between 1.sp and 1.6.sp — the inconsistency being invisible per screen and obvious
        // when scrolling between them.
        style = OrbitaraEyebrow,
        color = LabelTertiary,
        modifier = Modifier.padding(bottom = 14.dp),
    )

    milestones.forEachIndexed { index, milestone ->
        val isReached = currentStreak >= milestone.day
        val isUnlocked = unlockedMilestones.contains(milestone.day)
        val isClaimable = isReached && !isUnlocked

        // Rows settle in top-down so the list assembles rather than snapping in. This was a
        // local Animatable with its own delay and spring; it is now the shared primitive, which
        // fixes two things beyond the duplication:
        //
        //   - `translationY = (1f - v) * 18f` was raw pixels, not dp. On a 3x-density phone that
        //     is a 6dp rise, on a 1.5x tablet 12dp — the same code producing a different motion
        //     on every device. StaggeredReveal converts through `.dp.toPx()`.
        //   - Reduce-motion was ignored here entirely.
        StaggeredReveal(index = index, modifier = Modifier.fillMaxWidth()) {
            // Every box opens: tap to see what is inside and how far away it is.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onOpen(milestone) },
            ) {
                // Rail: node plus the connector to the next milestone.
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(40.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(
                                if (isReached) AccentOrange.copy(alpha = 0.18f)
                                else SystemDarkGrouped,
                            )
                            .border(
                                width = if (isReached) 1.5.dp else 1.dp,
                                color = if (isReached) AccentOrange else SeparatorColor,
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = when {
                                isUnlocked -> Icons.Rounded.Check
                                milestone.perk != null -> Icons.Rounded.CardGiftcard
                                isReached -> Icons.Rounded.LocalFireDepartment
                                else -> Icons.Rounded.Lock
                            },
                            contentDescription = null,
                            tint = if (isReached) AccentOrange else LabelTertiary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    if (index < milestones.lastIndex) {
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .height(if (isClaimable) 96.dp else 62.dp)
                                .background(if (isReached) AccentOrange.copy(alpha = 0.45f) else SeparatorColor),
                        )
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f).padding(bottom = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = milestone.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isReached) LabelPrimary else LabelSecondary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Day ${milestone.day}",
                            style = MaterialTheme.typography.labelSmall,
                            color = LabelTertiary,
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = milestone.rewardLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isUnlocked) LabelTertiary else AccentGold,
                    )

                    if (isClaimable) {
                        Spacer(modifier = Modifier.height(10.dp))
                        GoldenButton(
                            text = if (milestone.day == 30) "Open Treasury Box" else "Claim Reward",
                            onClick = { onClaim(milestone) },
                            modifier = Modifier.height(38.dp),
                        )
                    } else if (milestone.day == 30 && isUnlocked) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onViewTreasury,
                            modifier = Modifier.height(38.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AccentPurple),
                            border = androidx.compose.foundation.BorderStroke(1.dp, AccentPurple),
                        ) {
                            Icon(
                                Icons.Rounded.CardGiftcard,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("View Treasury Box", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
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
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SystemDarkElevated,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = when {
                        isUnlocked -> Icons.Rounded.Check
                        isReached -> Icons.Rounded.CardGiftcard
                        else -> Icons.Rounded.Lock
                    },
                    contentDescription = null,
                    tint = AccentGold,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Day ${milestone.day} · ${milestone.title}", color = LabelPrimary)
            }
        },
        text = {
            Column {
                Text(
                    text = milestone.rewardLabel,
                    color = AccentGold,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = when {
                        isUnlocked -> "Opened. It's already in your account."
                        isReached -> "Ready to open."
                        daysLeft == 1 -> "1 more day. Come back tomorrow."
                        else -> "$daysLeft more days. You're on day $currentStreak."
                    },
                    color = LabelSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        },
        confirmButton = {
            if (isReached && !isUnlocked) {
                TextButton(onClick = onClaim) {
                    Text("Open it", color = AccentGold, fontWeight = FontWeight.SemiBold)
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("Close", color = AccentGold, fontWeight = FontWeight.SemiBold)
                }
            }
        },
    )
}

@Composable
private fun MysteryDialog(isFetching: Boolean, text: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SystemDarkElevated,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Visibility, contentDescription = null, tint = AccentGold)
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Celestial Revelation", color = LabelPrimary)
            }
        },
        text = {
            if (isFetching) {
                // Paragraph-shaped placeholder rather than a spinner: the dialog keeps
                // roughly the height of the finished text, so it does not jump when the
                // revelation arrives.
                Column(modifier = Modifier.fillMaxWidth()) {
                    ShimmerTextBlock(lines = 5, lineHeight = 16.dp)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "The cosmos is gathering your secrets...",
                        color = LabelSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            } else {
                Text(
                    text = text,
                    color = LabelPrimary,
                    style = MaterialTheme.typography.bodyLarge,
                    lineHeight = 24.sp,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = AccentGold, fontWeight = FontWeight.SemiBold)
            }
        },
    )
}
