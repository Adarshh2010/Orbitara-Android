package com.orbitara.astrology.ui.profile

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.Image
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import com.orbitara.astrology.ui.natal.PlanetPlacementSheet
import com.orbitara.astrology.ui.natal.HousePlacementSheet
import com.orbitara.astrology.ui.components.ImageCreditsSheet
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.*
import com.orbitara.astrology.notifications.DailyNotificationManager
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.*
import com.orbitara.astrology.ui.partner.SetPartnerScreen
import com.orbitara.astrology.ui.explore.BigThree
import com.orbitara.astrology.ui.explore.BigThreeRow
import com.orbitara.astrology.ui.explore.ExploreToolPage
import com.orbitara.astrology.ui.explore.computeBigThree
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.home.today.TodaySecondaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.ui.journal.JournalScreen
import com.orbitara.astrology.ui.premium.design.PaywallPalette
import com.orbitara.astrology.ui.premium.design.TermsAndPrivacySheet
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback
import com.orbitara.astrology.utils.rememberEntranceProgress
import com.orbitara.astrology.utils.entrance
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraSansFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    userProfile: UserProfile,
    onLogout: () -> Unit = {},
    onNavigateToAsk: () -> Unit = {},
    /** Opens the Journal tab. When not supplied, Profile shows the journal over itself. */
    onNavigateToJournal: (() -> Unit)? = null,
    /** Opens the full birth chart screen (the one Explore opens). */
    onOpenBirthChart: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val liveProfileUpdates by UserManager.profileFlow.collectAsState()
    var localProfile by remember(userProfile) { mutableStateOf(userProfile) }
    val effectiveUserProfile = liveProfileUpdates ?: localProfile

    val context = LocalContext.current
    val haptic = rememberHapticFeedback()
    val coroutineScope = rememberCoroutineScope()
    val entrance = rememberEntranceProgress()
    val sign = effectiveUserProfile.zodiacSign
    // Shared with the data layer so the avatar cannot disagree with the header about how a name
    // is read. The inline version here silently produced one initial for "Adarsh  upadhyay".
    val initials = com.orbitara.astrology.data.initialsFor(effectiveUserProfile.name)
        
    var chartData by remember { mutableStateOf<NatalChartData?>(null) }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var showAvatarPickerSheet by remember { mutableStateOf(false) }
    var currentAvatarId by remember(effectiveUserProfile.avatarId) { mutableStateOf(effectiveUserProfile.avatarId) }

    /**
     * Why there is no chart, when there is no chart.
     *
     * Null while a cast is in flight and once one has succeeded. This screen used to
     * respond to a failed cast by calling `generateFallbackNatalChartData`, which built a
     * complete kundali out of the sun sign alone — invented degrees, invented nakshatras,
     * an ascendant that was simply the sun sign plus eight — and rendered it with no
     * indication that anything had gone wrong. The chart is a paid lifetime unlock and can
     * be printed and shared, so that was a fabricated document handed to a paying user. A
     * missing chart is recoverable; a wrong one that looks right is not.
     */
    var chartFailure by remember { mutableStateOf<NatalChartResult?>(null) }

    /**
     * Which step of the cast is running, for the loading caption.
     *
     * Starts at [NatalChartPhase.CheckingSaved] so the placeholder has something honest to say
     * on its very first frame, before `getNatalChart` has reported anything.
     */
    var chartPhase by remember { mutableStateOf(NatalChartPhase.CheckingSaved) }
    var chartAttempt by remember { mutableIntStateOf(0) }
    var isSyncing by remember { mutableStateOf(false) }

    var adminTapCount by remember { mutableIntStateOf(0) }
    var lastAdminTapTime by remember { mutableLongStateOf(0L) }
    val avatarTapScope = rememberCoroutineScope()
    var avatarTapJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var showAdminPanel by remember { mutableStateOf(false) }
    var showStreakRoadmap by remember { mutableStateOf(false) }
    var showPrintStudio by remember { mutableStateOf(false) }
    var selectedChartStyle by remember { mutableStateOf("cosmic") }
    var showMethodology by remember { mutableStateOf(false) }
    var showImageCredits by remember { mutableStateOf(false) }
    var showAboutAndPoliciesSheet by remember { mutableStateOf(false) }

    /**
     * Confirmed coordinates for the birth place, or null if it never resolved.
     *
     * [GeoLocationProvider.searchCities] rather than getCoordinates because this needs the
     * display name as well as the numbers, and the print carries both as printed fact — an
     * unresolved place has to read as absent, never as somewhere else.
     */
    var birthCoordinates by remember { mutableStateOf<CitySuggestion?>(null) }
    LaunchedEffect(effectiveUserProfile.birthPlace) {
        birthCoordinates = runCatching {
            GeoLocationProvider.searchCities(effectiveUserProfile.birthPlace, limit = 1).firstOrNull()
        }.getOrNull()
    }

    // Dialog state controllers
    // Opens the birth-details editor. The name is kept from when this row showed a
    // "details are fixed" refusal, so every existing call site keeps working.
    var showFixedBirthDetailsAlert by remember { mutableStateOf(false) }

    /** Shown after a successful correction, since the change is not instantly visible here. */
    var birthDetailsSavedNotice by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var pendingLanguageToConfirm by remember { mutableStateOf<String?>(null) }
    var showSetPartnerScreen by remember { mutableStateOf(false) }
    var showSupportDialog by remember { mutableStateOf(false) }
    var showMakeItMakeSense by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var showDeleteAccountConfirm by remember { mutableStateOf(false) }
    var partnerRefreshTrigger by remember { mutableIntStateOf(0) }
    var selectedPlanet by remember { mutableStateOf<PlanetPosition?>(null) }
    var selectedHouse by remember { mutableStateOf<Int?>(null) }
    var isDeletingAccount by remember { mutableStateOf(false) }
    var deleteAccountError by remember { mutableStateOf<String?>(null) }

    // Selected settings state
    //
    // How many notification slots are currently on, for the settings row's subtitle. Read
    // from the persisted preference rather than held as UI state — the two booleans this
    // replaced were local-only and controlled nothing at all.
    val enabledSlotCount = DailyNotificationManager.SLOTS.count {
        DailyNotificationManager.isSlotEnabled(context, it.type)
    }
    var selectedLanguage by remember { mutableStateOf(UserManager.getSelectedLanguage(context)) }

    var isRefreshing by remember { mutableStateOf(false) }
    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            kotlinx.coroutines.delay(1000)
            isRefreshing = false
        }
    }

    LaunchedEffect(Unit) {
        CloudBackupManager.autoSync(context)
    }

    LaunchedEffect(effectiveUserProfile, chartAttempt) {
        // Cleared up front rather than left in place: keyed on effectiveUserProfile, so anything
        // still on screen here belongs to a different set of birth details.
        chartData = null
        chartFailure = null
        chartPhase = NatalChartPhase.CheckingSaved

        val cached = ChartCacheManager.getChart(context, effectiveUserProfile)
        if (cached != null && cached.planets.isNotEmpty() && cached.ascendant != "Unknown") {
            chartData = cached
            return@LaunchedEffect
        }

        // A thrown exception is a failed cast like any other, and is reported as one. It
        // must never be answered with a chart.
        val result = runCatching { getNatalChart(effectiveUserProfile) { phase -> chartPhase = phase } }
            .getOrElse { NatalChartResult.ServiceUnavailable }

        if (result is NatalChartResult.Success) {
            chartData = result.chart
            ChartCacheManager.saveChart(context, effectiveUserProfile, result.chart)
        } else {
            chartFailure = result
        }
    }

    val streakState by StreakManager.streakState.collectAsState()
    val currentStreak = streakState.currentStreak
    val longestStreak = streakState.longestStreak
    val tc = rememberTodayColors()
    val isPremiumMember = SubscriptionManager.isPremiumUser.value
    val hasForecast2027 = SubscriptionManager.hasForecast2027Access

    // Western Sun, Moon and Rising, from the same computation Explore uses. Null until it
    // resolves, and stays null when the birth details cannot support it.
    val bigThree by produceState<BigThree?>(initialValue = null, effectiveUserProfile) {
        value = runCatching { computeBigThree(effectiveUserProfile) }.getOrNull()
    }
    val birthDateText = remember(effectiveUserProfile.birthDay, effectiveUserProfile.birthMonth, effectiveUserProfile.birthYear) {
        val y = effectiveUserProfile.birthYear.toIntOrNull()
        if (y == null) {
            null
        } else {
            runCatching {
                java.time.LocalDate.of(y, effectiveUserProfile.birthMonth, effectiveUserProfile.birthDay)
                    .format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.LONG))
            }.getOrNull()
        }
    }
    val birthTimeKnown = !effectiveUserProfile.hasUnknownBirthTime()
    val missingBirthDetails: List<String> = buildList {
        if (birthDateText == null) add("date of birth")
        if (!birthTimeKnown) add("birth time")
        if (effectiveUserProfile.birthPlace.isBlank()) add("birth place")
    }
    var showCompatibilityOverlay by remember { mutableStateOf(false) }
    var showSavedCompatibilityOverlay by remember { mutableStateOf(false) }
    var showJournalOverlay by remember { mutableStateOf(false) }
    // Re-read when an overlay closes, so a reading saved or an entry written there is counted.
    val savedCompatibilityCount = remember(showCompatibilityOverlay, showSavedCompatibilityOverlay) {
        runCatching { CompatibilityReportService.loadReports(context).size }.getOrDefault(0)
    }
    val journalEntryCount = remember(showJournalOverlay) {
        runCatching { JournalManager.getEntries(context).size }.getOrDefault(0)
    }

    var showPlacements by rememberSaveable { mutableStateOf(false) }
    val profileScrollState = rememberScrollState()

    val hasActiveProfileOverlay = showAdminPanel ||
        showStreakRoadmap ||
        showSetPartnerScreen ||
        showPrintStudio ||
        showAboutAndPoliciesSheet ||
        showMethodology ||
        showImageCredits ||
        showMakeItMakeSense ||
        selectedPlanet != null ||
        selectedHouse != null ||
        showPlacements ||
        showCompatibilityOverlay ||
        showSavedCompatibilityOverlay ||
        showJournalOverlay

    BackHandler(enabled = hasActiveProfileOverlay) {
        when {
            showSavedCompatibilityOverlay -> showSavedCompatibilityOverlay = false
            showCompatibilityOverlay -> showCompatibilityOverlay = false
            showJournalOverlay -> showJournalOverlay = false
            selectedPlanet != null -> selectedPlanet = null
            selectedHouse != null -> selectedHouse = null
            showMakeItMakeSense -> showMakeItMakeSense = false
            showPrintStudio -> showPrintStudio = false
            showAboutAndPoliciesSheet -> showAboutAndPoliciesSheet = false
            showMethodology -> showMethodology = false
            showImageCredits -> showImageCredits = false
            showSetPartnerScreen -> showSetPartnerScreen = false
            showAdminPanel -> showAdminPanel = false
            showStreakRoadmap -> showStreakRoadmap = false
            showPlacements -> showPlacements = false
        }
    }

    Box(modifier = modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas)) {
        com.orbitara.astrology.ui.components.sky.EngravedSky(
            plate = com.orbitara.astrology.ui.components.sky.SkyPlate.CASSIOPEIA,
            placement = com.orbitara.astrology.ui.components.sky.SkyPlacement.HeaderEnd,
            intensity = 0.9f,
            scrollPx = { profileScrollState.value },
        )
        if (showAdminPanel) {
            AdminPanelScreen(onBack = { showAdminPanel = false }, modifier = Modifier.fillMaxSize())
        } else if (showStreakRoadmap) {
            StreakRoadmapScreen(onClose = { showStreakRoadmap = false }, modifier = Modifier.fillMaxSize())
        } else if (showPrintStudio && chartData != null) {
            val printChart = chartData
            if (printChart != null) {
                ChartPrintStudioSheet(
                    userProfile = userProfile,
                    chart = printChart,
                    chartStyle = selectedChartStyle,
                    latitude = birthCoordinates?.latitude,
                    longitude = birthCoordinates?.longitude,
                    onDismissRequest = { showPrintStudio = false },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        } else {
            com.orbitara.astrology.ui.components.OrbitaraPullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = { isRefreshing = true },
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding(),
                ) {
                    // ── iOS Navigation Header with small 3-line details action ──
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Profile",
                            style = OrbitaraRitual.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.2).sp,
                            ),
                            color = tc.inkSecondary,
                        )
                        IconButton(
                            onClick = {
                                haptic.play(HapticFeedbackType.Selection)
                                showAboutAndPoliciesSheet = true
                            },
                            modifier = Modifier.size(38.dp),
                        ) {
                            ThreeLinesVerticalIcon(tint = tc.gold)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(profileScrollState),
                    ) {
                // ── Hero: who this is, and what they hold ──
                Spacer(modifier = Modifier.height(24.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .entrance(0, entrance),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        // A slow gold arc around the portrait: the one moving thing in the hero.
                        ProfilePortraitRing(isPro = isPremiumMember) {
                            UserAvatarView(
                                avatarId = currentAvatarId,
                                size = 88.dp,
                                userName = userProfile.name,
                                onClick = {
                                    val now = System.currentTimeMillis()
                                    if (now - lastAdminTapTime > 1800L) {
                                        adminTapCount = 1
                                    } else {
                                        adminTapCount++
                                    }
                                    lastAdminTapTime = now

                                    avatarTapJob?.cancel()
                                    if (adminTapCount >= 5 && com.orbitara.astrology.utils.AdminAccess.allowed()) {
                                        adminTapCount = 0
                                        haptic.play(HapticFeedbackType.Success)
                                        android.widget.Toast.makeText(context, "Admin Mode Unlocked", android.widget.Toast.LENGTH_SHORT).show()
                                        showAdminPanel = true
                                    } else {
                                        haptic.play(HapticFeedbackType.Selection)
                                        if (adminTapCount == 1) {
                                            avatarTapJob = avatarTapScope.launch {
                                                kotlinx.coroutines.delay(550)
                                                if (adminTapCount == 1) {
                                                    showAvatarPickerSheet = true
                                                    adminTapCount = 0
                                                }
                                            }
                                        }
                                    }
                                }
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(OrbitaraTheme.colors.canvas)
                                .border(0.8.dp, tc.gold, CircleShape)
                                .pressable(scaleTo = 0.9f) {
                                    showAvatarPickerSheet = true
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            OrbitaraIcon(
                                icon = OrbitaraIcons.Edit,
                                tint = tc.gold,
                                size = 14.dp,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .padding(horizontal = 24.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .pressable(scaleTo = 0.98f) {
                                showEditNameDialog = true
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = effectiveUserProfile.name.ifBlank { "Add your name" },
                            style = OrbitaraRitual.copy(
                                fontSize = 32.sp,
                                lineHeight = 38.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.3).sp,
                            ),
                            color = if (effectiveUserProfile.name.isBlank()) tc.inkMuted else tc.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        OrbitaraIcon(
                            icon = OrbitaraIcons.Edit,
                            tint = tc.gold.copy(alpha = 0.85f),
                            size = 16.dp,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    MembershipChip(
                        isPro = isPremiumMember,
                        onClick = {
                            haptic.play(HapticFeedbackType.Light)
                            if (!isPremiumMember) {
                                SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Profile Insights"))
                            }
                        },
                    )
                    if (bigThree == null && sign != null) {
                        // Until the big three below can be worked out.
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "${sign.name} Sun",
                            style = TodayCaption,
                            color = tc.inkSecondary,
                        )
                    }
                }

                // ── Big three ──
                bigThree?.let { b ->
                    Spacer(modifier = Modifier.height(8.dp))
                    BigThreeRow(bigThree = b, modifier = Modifier.entrance(1, entrance))
                }

                // ── At a glance: streak, readings, journal ──
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .entrance(2, entrance),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ProfileStatTile(
                        value = currentStreak.toString(),
                        label = "day streak",
                        caption = "Best $longestStreak",
                        leading = { CosmicStreakFlame(size = 18.dp, isActive = currentStreak > 0) },
                        onClick = {
                            haptic.play(HapticFeedbackType.Medium)
                            showStreakRoadmap = true
                        },
                        modifier = Modifier.weight(1f),
                    )
                    ProfileStatTile(
                        value = savedCompatibilityCount.toString(),
                        label = if (savedCompatibilityCount == 1) "match read" else "matches read",
                        caption = if (savedCompatibilityCount == 0) "Try one" else "Open",
                        onClick = {
                            haptic.play(HapticFeedbackType.Light)
                            if (savedCompatibilityCount == 0) showCompatibilityOverlay = true
                            else showSavedCompatibilityOverlay = true
                        },
                        modifier = Modifier.weight(1f),
                    )
                    ProfileStatTile(
                        value = journalEntryCount.toString(),
                        label = if (journalEntryCount == 1) "journal entry" else "journal entries",
                        caption = if (journalEntryCount == 0) "Write one" else "Open",
                        onClick = {
                            haptic.play(HapticFeedbackType.Light)
                            val openJournal = onNavigateToJournal
                            if (openJournal != null) openJournal() else showJournalOverlay = true
                        },
                        modifier = Modifier.weight(1f),
                    )
                }

                // ── Birth chart iOS Card ──
                Spacer(modifier = Modifier.height(28.dp))
                if (sign != null) {
                    Column(modifier = Modifier.entrance(3, entrance)) {
                        ProfileSectionHeader(
                            title = "Your birth chart",
                            caption = "Astrological placements calculated from your exact birth instant.",
                        )
                        val chart = chartData
                        val failure = chartFailure
                        val isDark = OrbitaraTheme.colors.isDark
                        val cardBg = if (isDark) Color(0xFF18181C) else Color(0xFFFFFFFF)
                        val cardBorder = if (isDark) Color(0x18FFFFFF) else Color(0x12000000)

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(cardBg)
                                .border(0.8.dp, cardBorder, RoundedCornerShape(16.dp))
                        ) {
                            when {
                                chart != null -> {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(18.dp)
                                    ) {
                                        // Header row with title, share button
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Planetary Placements",
                                                    style = OrbitaraRitual.copy(
                                                        fontSize = 20.sp,
                                                        lineHeight = 24.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                    ),
                                                    color = tc.ink,
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = if (effectiveUserProfile.hasUnknownBirthTime())
                                                        "Sun & Moon exact • Noon ascendant"
                                                    else
                                                        "Ascendant, 12 planets & 12 houses mapped",
                                                    style = TodayCaption,
                                                    color = tc.inkSecondary,
                                                )
                                            }

                                            val shareableChart = chartData
                                            if (shareableChart != null) {
                                                IconButton(
                                                    onClick = {
                                                        haptic.play(HapticFeedbackType.Medium)
                                                        coroutineScope.launch {
                                                            com.orbitara.astrology.utils.ShareUtils.shareNatalChart(
                                                                context, userProfile.name, shareableChart, selectedChartStyle
                                                            )
                                                        }
                                                    },
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    OrbitaraIcon(
                                                        icon = OrbitaraIcons.Share,
                                                        tint = tc.gold,
                                                        size = 18.dp,
                                                        contentDescription = "Share your chart",
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(14.dp))

                                        // Big Three Preview Badges
                                        bigThree?.let { b ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(tc.gold.copy(alpha = if (isDark) 0.08f else 0.05f))
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column {
                                                    Text(
                                                        text = "SUN",
                                                        style = OrbitaraEyebrow.copy(fontSize = 10.sp, letterSpacing = 1.sp),
                                                        color = tc.gold,
                                                    )
                                                    Text(
                                                        text = b.sun,
                                                        style = TodayBody.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                                                        color = tc.ink,
                                                    )
                                                }
                                                Box(modifier = Modifier.width(1.dp).height(24.dp).background(tc.hairline))
                                                Column {
                                                    Text(
                                                        text = "MOON",
                                                        style = OrbitaraEyebrow.copy(fontSize = 10.sp, letterSpacing = 1.sp),
                                                        color = tc.gold,
                                                    )
                                                    Text(
                                                        text = b.moon,
                                                        style = TodayBody.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                                                        color = tc.ink,
                                                    )
                                                }
                                                Box(modifier = Modifier.width(1.dp).height(24.dp).background(tc.hairline))
                                                Column {
                                                    Text(
                                                        text = "RISING",
                                                        style = OrbitaraEyebrow.copy(fontSize = 10.sp, letterSpacing = 1.sp),
                                                        color = tc.gold,
                                                    )
                                                    Text(
                                                        text = b.rising ?: "Unknown",
                                                        style = TodayBody.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                                                        color = tc.ink,
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(14.dp))
                                        }

                                        // Primary Action Button: "View Full Birth Chart"
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(tc.gold)
                                                .pressable(haptic = HapticFeedbackType.Medium) {
                                                    if (onOpenBirthChart != null) {
                                                        onOpenBirthChart()
                                                    } else {
                                                        showPrintStudio = true
                                                    }
                                                }
                                                .padding(vertical = 12.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center
                                            ) {
                                                OrbitaraIcon(
                                                    icon = OrbitaraIcons.Compass,
                                                    tint = if (isDark) Color(0xFF0D0D0D) else Color.White,
                                                    size = 18.dp,
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = "View Full Birth Chart",
                                                    style = TodayBody.copy(
                                                        fontSize = 15.sp,
                                                        fontWeight = FontWeight.Bold,
                                                    ),
                                                    color = if (isDark) Color(0xFF0D0D0D) else Color.White,
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                OrbitaraIcon(
                                                    icon = OrbitaraIcons.ArrowRight,
                                                    tint = if (isDark) Color(0xFF0D0D0D) else Color.White,
                                                    size = 16.dp,
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(8.dp))

                                        // Secondary Action Button: "Print Studio & PDF Report"
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (isDark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.04f))
                                                .border(0.8.dp, tc.hairline, RoundedCornerShape(12.dp))
                                                .pressable(haptic = HapticFeedbackType.Light) {
                                                    showPrintStudio = true
                                                }
                                                .padding(vertical = 11.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center
                                            ) {
                                                OrbitaraIcon(
                                                    icon = OrbitaraIcons.Document,
                                                    tint = tc.inkSecondary,
                                                    size = 16.dp,
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = "Print Studio & PDF Report",
                                                    style = TodayCaption.copy(
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                    ),
                                                    color = tc.inkSecondary,
                                                )
                                            }
                                        }
                                    }
                                }

                                failure != null -> ChartUnavailableCallout(
                                    failure = failure,
                                    onRetry = {
                                        haptic.play(HapticFeedbackType.Medium)
                                        chartAttempt++
                                    },
                                    onContactSupport = {
                                        haptic.play(HapticFeedbackType.Medium)
                                        showSupportDialog = true
                                    },
                                )

                                else -> ChartCastingPlaceholder(phase = chartPhase)
                            }
                        }
                    }
                }

                // ── Birth details (iOS Grouped Card) ──
                Spacer(modifier = Modifier.height(28.dp))
                Column(modifier = Modifier.entrance(4, entrance)) {
                    ProfileSectionHeader(title = "Your birth details")
                    ProfileGroupedCard {
                        ProfileRow(
                            title = "Date of birth",
                            value = birthDateText ?: "Not added",
                            showChevron = false,
                            enabled = birthDateText == null,
                            onClick = { if (birthDateText == null) showFixedBirthDetailsAlert = true },
                            showDivider = true,
                        )
                        ProfileRow(
                            title = "Time of birth",
                            value = if (birthTimeKnown) effectiveUserProfile.birthTime.trim() else "Not added",
                            showChevron = false,
                            enabled = !birthTimeKnown,
                            onClick = { if (!birthTimeKnown) showFixedBirthDetailsAlert = true },
                            showDivider = true,
                        )
                        ProfileRow(
                            title = "Place of birth",
                            value = effectiveUserProfile.birthPlace.trim().ifEmpty { "Not added" },
                            showChevron = false,
                            enabled = effectiveUserProfile.birthPlace.isBlank(),
                            onClick = { if (effectiveUserProfile.birthPlace.isBlank()) showFixedBirthDetailsAlert = true },
                            showDivider = false,
                        )
                    }
                    if (missingBirthDetails.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Add your ${joinWithAnd(missingBirthDetails)}. " +
                                "It makes every reading more exact, and your rising sign needs the time.",
                            style = TodayBody.copy(fontSize = 14.sp, lineHeight = 20.sp),
                            color = tc.inkSecondary,
                            modifier = Modifier.padding(horizontal = 24.dp),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        TodayPrimaryPill(
                            text = "Add birth details",
                            onClick = { showFixedBirthDetailsAlert = true },
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                    } else {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.padding(horizontal = 24.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OrbitaraIcon(
                                icon = OrbitaraIcons.Lock,
                                tint = tc.inkMuted,
                                size = 13.dp,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Locked to ensure chart calculations stay consistent",
                                style = TodayCaption.copy(fontSize = 12.sp),
                                color = tc.inkMuted,
                            )
                        }
                    }
                }

                // ── Your library (iOS Grouped Card) ──
                Spacer(modifier = Modifier.height(28.dp))
                Column(modifier = Modifier.entrance(5, entrance)) {
                    ProfileSectionHeader(
                        title = "Your library",
                        caption = "Readings and reports you have saved.",
                    )
                    val savedReports = remember(showCompatibilityOverlay, showSavedCompatibilityOverlay) {
                        CompatibilityReportService.loadReports(context)
                    }
                    ProfileGroupedCard {
                        ProfileRow(
                            title = "Compatibility readings",
                            value = when (savedReports.size) {
                                0 -> "None yet"
                                1 -> "1 saved"
                                else -> "${savedReports.size} saved"
                            },
                            onClick = {
                                if (savedReports.isEmpty()) {
                                    showCompatibilityOverlay = true
                                } else {
                                    showSavedCompatibilityOverlay = true
                                }
                            },
                            showDivider = true,
                        )
                        val yourPerson by com.orbitara.astrology.data.partner.YourPerson.current
                        ProfileRow(
                            title = "Your person",
                            value = yourPerson?.name?.takeIf { it.isNotBlank() } ?: "Not added",
                            onClick = { com.orbitara.astrology.data.partner.YourPerson.openEditor("profile") },
                            showDivider = true,
                        )
                        ProfileRow(
                            title = "Your 2027 report",
                            value = if (hasForecast2027) "Owned" else "Not purchased",
                            onClick = { SubscriptionManager.showForecast2027Paywall.value = true },
                            showDivider = true,
                        )
                        ProfileRow(
                            title = "Journal",
                            value = when (journalEntryCount) {
                                0 -> "No entries yet"
                                1 -> "1 entry"
                                else -> "$journalEntryCount entries"
                            },
                            onClick = {
                                val openJournal = onNavigateToJournal
                                if (openJournal != null) openJournal() else showJournalOverlay = true
                            },
                            showDivider = false,
                        )
                    }
                }

                // ── Membership (iOS Grouped Card) ──
                Spacer(modifier = Modifier.height(28.dp))
                Column(modifier = Modifier.entrance(6, entrance)) {
                    ProfileSectionHeader(title = "Membership")
                    ProfileGroupedCard {
                        ProfileRow(
                            title = if (isPremiumMember) "Orbitara Pro" else "Free plan",
                            subtitle = if (isPremiumMember) "Manage or cancel your subscription" else "Upgrade to Pro",
                            value = if (isPremiumMember) "Active" else null,
                            onClick = {
                                if (isPremiumMember) {
                                    val intent = Intent(Intent.ACTION_VIEW).apply {
                                        data = Uri.parse(
                                            "https://play.google.com/store/account/subscriptions" +
                                                "?package=${context.packageName}"
                                        )
                                    }
                                    runCatching { context.startActivity(intent) }
                                } else {
                                    SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Profile Insights"))
                                }
                            },
                            showDivider = true,
                        )
                        ProfileRow(
                            title = "Questions",
                            value = if (isPremiumMember) {
                                "Up to ${SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} a day"
                            } else {
                                val left = SubscriptionManager.questionsRemaining.intValue
                                if (left == 1) "1 left" else "$left left"
                            },
                            showChevron = !isPremiumMember,
                            enabled = !isPremiumMember,
                            onClick = { SubscriptionManager.showWalletDialog.value = true },
                            showDivider = true,
                        )
                        ProfileRow(
                            title = "Birth chart reading",
                            value = if (SubscriptionManager.hasNatalChartAccess) "Owned" else "Not purchased",
                            showChevron = !SubscriptionManager.hasNatalChartAccess,
                            enabled = !SubscriptionManager.hasNatalChartAccess,
                            onClick = { SubscriptionManager.showNatalChartUnlock.value = true },
                            showDivider = true,
                        )
                        val unusedCompatibility = SubscriptionManager.compatibilityExtraCredits.intValue
                        if (unusedCompatibility > 0) {
                            ProfileRow(
                                title = "Compatibility reports",
                                value = "$unusedCompatibility unused",
                                onClick = { showCompatibilityOverlay = true },
                                showDivider = true,
                            )
                        }
                        ProfileRow(
                            title = "Invite friends",
                            subtitle = "You both get ${ReferralManager.rewardQuestions} free questions",
                            onClick = { com.orbitara.astrology.utils.ShareUtils.shareInvite(context) },
                            showDivider = false,
                        )
                    }
                }

                // ── Settings (iOS Grouped Card) ──
                Spacer(modifier = Modifier.height(28.dp))
                Column(modifier = Modifier.entrance(7, entrance)) {
                    ProfileSectionHeader(title = "Settings")
                    ProfileGroupedCard {
                        ProfileRow(
                            title = "Notifications",
                            value = when (enabledSlotCount) {
                                0 -> "All off"
                                DailyNotificationManager.SLOTS.size -> "All on"
                                else -> "$enabledSlotCount of ${DailyNotificationManager.SLOTS.size} on"
                            },
                            onClick = { showNotificationsDialog = true },
                            showDivider = true,
                        )
                        ProfileRow(
                            title = "Appearance",
                            subtitle = "Follows the time of day. Tap to switch until the next change.",
                            value = if (tc.isDark) "Dark" else "Light",
                            showChevron = false,
                            onClick = {
                                ThemePreferences.toggleFromUser(context, !tc.isDark)
                            },
                            showDivider = true,
                        )
                        ProfileRow(
                            title = "Reading language",
                            value = selectedLanguage,
                            onClick = { showLanguageDialog = true },
                            showDivider = true,
                        )
                        ProfileRow(
                            title = "About & Legal",
                            subtitle = "Methodology, image credits, terms and privacy",
                            onClick = { showAboutAndPoliciesSheet = true },
                            trailingContent = {
                                ThreeLinesVerticalIcon(tint = tc.gold.copy(alpha = 0.85f))
                            },
                            showDivider = true,
                        )
                        ProfileRow(
                            title = "Restore purchases",
                            onClick = {
                                SubscriptionManager.billingManager?.restorePurchases()
                                coroutineScope.launch {
                                    runCatching { BackendApiClient.refreshAccountState(reconcilePurchases = true) }
                                }
                                android.widget.Toast.makeText(
                                    context,
                                    "Checking Google Play for your purchases",
                                    android.widget.Toast.LENGTH_SHORT,
                                ).show()
                            },
                            showDivider = true,
                        )
                        ProfileRow(
                            title = "Help and support",
                            onClick = { showSupportDialog = true },
                            showDivider = false,
                        )
                    }
                }

                if (showAboutAndPoliciesSheet) {
                    AboutAndPoliciesSheet(
                        onDismiss = { showAboutAndPoliciesSheet = false },
                        onOpenMethodology = { showMethodology = true },
                        onOpenCredits = { showImageCredits = true },
                        onOpenPrivacy = { showPrivacyDialog = true },
                    )
                }
                if (showMethodology) {
                    CalculationMethodologySheet(onDismiss = { showMethodology = false })
                }
                if (showImageCredits) {
                    ImageCreditsSheet(onDismiss = { showImageCredits = false })
                }

                // ── Account (iOS Grouped Card) ──
                Spacer(modifier = Modifier.height(28.dp))
                Column(modifier = Modifier.entrance(8, entrance)) {
                    ProfileSectionHeader(title = "Account")
                    ProfileGroupedCard {
                        ProfileRow(
                            title = "Log out",
                            showChevron = false,
                            onClick = { showLogoutConfirm = true },
                            showDivider = true,
                        )
                        ProfileRow(
                            title = "Delete account",
                            subtitle = "Permanently erases your readings and chart",
                            destructive = true,
                            showChevron = false,
                            onClick = { showDeleteAccountConfirm = true },
                            showDivider = false,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(120.dp))
            }
            }
        }
    }
}

    // ── 1. BIRTH DETAILS EDITOR ──
    //
    // This row used to open an alert titled "Birth Details Are Fixed", explaining that the
    // date could not be changed "to preserve cosmic chart alignment". That reasoning does not
    // survive contact with how the app works: the chart is recomputed from the stored values
    // on demand and cached under a hash of exactly those values (see ChartCacheManager), so
    // correcting them produces a correct chart — the cache key changes and the old entry is
    // simply never hit again.
    //
    // What the dialog actually protected was a data-entry mistake. Onboarding auto-advances
    // the moment a gender is tapped, hides its progress bar on some steps, and asks for the
    // birth date on screen six of fourteen. Typos happen there, and a typo in the birth date
    // is not a cosmetic defect — it silently invalidates every reading, every transit and
    // every compatibility score the user will ever see, and the only remedy on offer was to
    // delete the account and start over.
    //
    // The warning is kept, because a *casual* change is worth discouraging: recomputing
    // invalidates cached readings and the natal chart PDF. It is now a warning attached to
    // an action, rather than a refusal.
    if (showFixedBirthDetailsAlert) {
        BirthDetailsEditorDialog(
            userProfile = effectiveUserProfile,
            onDismiss = { showFixedBirthDetailsAlert = false },
            onSave = { day, month, year, time, place ->
                val newZodiac = if (month in 1..12 && day in 1..31) {
                    com.orbitara.astrology.data.getZodiacByMonth(month, day)
                } else null
                // Fills only what was missing. A value already given is never replaced.
                val current = effectiveUserProfile
                val dateMissing = current.birthDay !in 1..31 || current.birthMonth !in 1..12 ||
                    current.birthYear.isBlank()
                val updated = current.copy(
                    birthDay = if (dateMissing) day else current.birthDay,
                    birthMonth = if (dateMissing) month else current.birthMonth,
                    birthYear = if (dateMissing) year else current.birthYear,
                    birthTime = current.birthTime.ifBlank { time },
                    birthPlace = current.birthPlace.ifBlank { place },
                    zodiacSign = if (dateMissing) newZodiac else current.zodiacSign,
                )
                localProfile = updated
                UserManager.saveProfile(context, updated)
                AnalyticsManager.logFeatureUsed("birth_details_corrected")
                showFixedBirthDetailsAlert = false
                birthDetailsSavedNotice = true
            }
        )
    }

    // Confirmation that the correction landed, and that readings will refresh.
    if (birthDetailsSavedNotice) {
        OrbitaraDialog(
            onDismissRequest = { birthDetailsSavedNotice = false },
            title = "Birth details updated",
            message = "Your birth details have been updated. Your chart and daily horoscope have been refreshed.",
            actions = listOf(
                OrbitaraDialogAction(
                    label = "Done",
                    onClick = { birthDetailsSavedNotice = false },
                ),
            ),
        )
    }

    if (showEditNameDialog) {
        var editedName by remember(effectiveUserProfile.name) { mutableStateOf(effectiveUserProfile.name) }
        OrbitaraDialog(
            onDismissRequest = { showEditNameDialog = false },
            title = "Edit Name",
            message = "Your name is used for your charts, relationship readings, and daily horoscope.",
            actions = listOf(
                OrbitaraDialogAction(
                    label = "Save",
                    onClick = {
                        val trimmed = editedName.trim()
                        if (trimmed.isNotEmpty() && trimmed != effectiveUserProfile.name) {
                            val updated = effectiveUserProfile.copy(name = trimmed)
                            localProfile = updated
                            UserManager.saveProfile(context, updated)
                            AnalyticsManager.logFeatureUsed("name_updated")
                        }
                        showEditNameDialog = false
                    },
                ),
                OrbitaraDialogAction(
                    label = "Cancel",
                    role = ActionRole.Cancel,
                    onClick = { showEditNameDialog = false },
                ),
            ),
        ) {
            OutlinedTextField(
                value = editedName,
                onValueChange = { editedName = it.take(30) },
                singleLine = true,
                placeholder = { Text("Your name", color = LabelTertiary) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = LabelPrimary,
                    unfocusedTextColor = LabelPrimary,
                    focusedBorderColor = AccentGold,
                    unfocusedBorderColor = SeparatorColor,
                    cursorColor = AccentGold,
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    // ── 1.5 CELESTIAL AVATAR PICKER SHEET ──
    if (showAvatarPickerSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAvatarPickerSheet = false },
            containerColor = SystemDarkElevated,
            dragHandle = {
                Box(
                    modifier = Modifier
                        .padding(vertical = 10.dp)
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(SeparatorColor)
                )
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 36.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Choose a portrait",
                            style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = (-0.3).sp),
                            fontWeight = FontWeight.Bold,
                            color = LabelPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "This picture appears on your profile.",
                            style = TodayBody.copy(fontSize = 14.sp, lineHeight = 20.sp),
                            color = LabelSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(SeparatorColor)
                            .clickable { showAvatarPickerSheet = false },
                        contentAlignment = Alignment.Center,
                    ) {
                        OrbitaraIcon(
                            icon = OrbitaraIcons.Close,
                            tint = LabelSecondary,
                            size = 14.dp,
                            contentDescription = "Close",
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))

                val effectiveAvatarId = currentAvatarId.ifEmpty {
                    com.orbitara.astrology.data.AvatarCatalog.getRandomAvatarId(userProfile.gender)
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(com.orbitara.astrology.data.AvatarCatalog.allAvatars) { avatar ->
                        val isSelected = effectiveAvatarId == avatar.id
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    haptic.play(HapticFeedbackType.Selection)
                                    com.orbitara.astrology.data.UserManager.updateAvatarId(context, avatar.id)
                                    currentAvatarId = avatar.id
                                    showAvatarPickerSheet = false
                                }
                                .padding(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = if (isSelected) 2.5.dp else 0.8.dp,
                                        color = if (isSelected) AccentGold else SeparatorColor,
                                        shape = CircleShape
                                    )
                            ) {
                                Image(
                                    painter = painterResource(id = avatar.drawableRes),
                                    contentDescription = avatar.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(AccentGold),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        OrbitaraIcon(
                                            icon = OrbitaraIcons.Check,
                                            tint = Color.Black,
                                            size = 12.dp,
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = avatar.title,
                                style = TodayCaption,
                                fontSize = 11.sp,
                                color = if (isSelected) AccentGold else LabelSecondary,
                                maxLines = 1,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }

    // ── 2. NOTIFICATIONS DIALOG ──
    //
    // This dialog previously held two switches — "Daily Horoscopes" and "Planetary
    // Transits" — backed by `var x by remember { mutableStateOf(true) }` and nothing else.
    // They persisted nothing, were read by nothing, and cancelled no alarm. A user who
    // turned notifications off watched the switch move and then kept receiving all five

    // daily pushes. A control that visibly does nothing is worse than no control: it spends
    // the user's trust and then leaves them with no remaining option but the OS-level mute,
    // which takes the 9pm streak warning with it.
    //
    // These switches are real: each writes a preference and immediately schedules or cancels
    // that slot's alarm. Per-slot rather than all-or-nothing, because the interruption budget
    // is five a day and the reader who dislikes the 5.30pm nudge should not have to silence
    // the morning reading to escape it.
    if (showNotificationsDialog) {
        NotificationSettingsSheet(
            onDismissRequest = { showNotificationsDialog = false }
        )
    }


    // ── 3. LANGUAGE DIALOG & CONFIRMATION ──
    if (showLanguageDialog) {
        val languages = listOf("English", "Hindi", "Spanish", "French", "German", "Portuguese")
        OrbitaraDialog(
            onDismissRequest = { showLanguageDialog = false },
            title = "Select Language",
            message = "Selecting a new language will instruct your Orbitara Astrologer to generate all horoscopes, readings, and chat responses in that language. Navigation remains in English.",
            actions = listOf(
                OrbitaraDialogAction(
                    label = "Close",
                    role = ActionRole.Cancel,
                    onClick = { showLanguageDialog = false },
                ),
            ),
        ) {
            Spacer(modifier = Modifier.height(4.dp))
            languages.forEach { lang ->
                val isActive = selectedLanguage == lang
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isActive) AccentGold.copy(alpha = 0.10f) else Color.Transparent)
                        .clickable {
                            haptic.play(HapticFeedbackType.Light)
                            showLanguageDialog = false
                            if (lang != selectedLanguage) {
                                pendingLanguageToConfirm = lang
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = lang,
                        color = if (isActive) AccentGold else LabelPrimary,
                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                        style = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 15.sp),
                    )
                    if (isActive) {
                        Canvas(modifier = Modifier.size(8.dp)) {
                            drawCircle(color = AccentGold)
                        }
                    }
                }
            }
        }
    }

    pendingLanguageToConfirm?.let { newLang ->
        OrbitaraDialogInline(
            onDismissRequest = { pendingLanguageToConfirm = null },
            title = "Change Language",
            message = "Switch your Orbitara Astrologer to $newLang? All chat answers, horoscopes, and predictions will be generated in $newLang.",
            primaryAction = OrbitaraDialogAction(
                label = "Confirm",
                onClick = {
                    haptic.play(HapticFeedbackType.Success)
                    selectedLanguage = newLang
                    UserManager.setSelectedLanguage(context, newLang)
                    pendingLanguageToConfirm = null
                },
            ),
            secondaryAction = OrbitaraDialogAction(
                label = "Cancel",
                role = ActionRole.Cancel,
                onClick = { pendingLanguageToConfirm = null },
            ),
        )
    }

    // ── 4. HELP & SUPPORT DIALOG ──
    if (showSupportDialog) {
        OrbitaraDialog(
            onDismissRequest = { showSupportDialog = false },
            title = "Help & Support",
            message = "Need help with your readings, questions, or account? Contact our support team directly.",
            actions = listOf(
                OrbitaraDialogAction(
                    label = "Email support@orbitara.app",
                    onClick = {
                        haptic.play(HapticFeedbackType.Medium)
                        val intent = Intent(Intent.ACTION_SENDTO).apply {
                            data = Uri.parse("mailto:support@orbitara.app")
                            putExtra(Intent.EXTRA_SUBJECT, "Orbitara Support Request - ${userProfile.name}")
                        }
                        try {
                            context.startActivity(intent)
                        } catch (e: Exception) {
                        }
                        showSupportDialog = false
                    },
                ),
                OrbitaraDialogAction(
                    label = "Close",
                    role = ActionRole.Cancel,
                    onClick = { showSupportDialog = false },
                ),
            ),
        )
    }

    // ── MAKE IT MAKE SENSE DECODED SHEET ──
    if (showMakeItMakeSense) {
        com.orbitara.astrology.ui.components.MakeItMakeSenseSheet(
            chartData = chartData,
            onDismiss = { showMakeItMakeSense = false }
        )
    }

    // ── 5. TERMS & PRIVACY ──
    //
    // The same sheet the paywalls link to, rather than a second copy of the policy text.
    //
    // The wording used to live inline here, in an AlertDialog, and that is the only reason the
    // purchase surfaces had no Terms link at all: adding one would have meant pasting these two
    // paragraphs into three more files, and three divergent copies of a policy statement is worse
    // than none. It now also covers billing terms, which a purchase surface has to disclose and
    // which this dialog never mentioned.
    if (showPrivacyDialog) {
        TermsAndPrivacySheet(
            palette = PaywallPalette.Pro,
            onDismiss = { showPrivacyDialog = false },
        )
    }

    // ── 6. REAL WORKING LOGOUT CONFIRMATION DIALOG ──
    if (showLogoutConfirm) {
        OrbitaraDialogInline(
            onDismissRequest = { showLogoutConfirm = false },
            title = "Log Out",
            message = "Are you sure you want to log out of your Orbitara account?",
            primaryAction = OrbitaraDialogAction(
                label = "Log Out",
                role = ActionRole.Destructive,
                onClick = {
                    haptic.play(HapticFeedbackType.Warning)
                    showLogoutConfirm = false
                    coroutineScope.launch {
                        AuthManager.logout(context)
                        onLogout()
                    }
                },
            ),
            secondaryAction = OrbitaraDialogAction(
                label = "Cancel",
                role = ActionRole.Cancel,
                onClick = { showLogoutConfirm = false },
            ),
        )
    }

    // ── 7. DELETE ACCOUNT ──
    // Names what actually goes, and says plainly that it cannot be undone. A vague
    // "are you sure?" on an irreversible action is how people delete things by accident.
    if (showDeleteAccountConfirm) {
        OrbitaraDialog(
            onDismissRequest = { if (!isDeletingAccount) showDeleteAccountConfirm = false },
            dismissOnOutsideTouch = !isDeletingAccount,
            title = "Delete Account",
            message = "This permanently deletes your Orbitara account, your birth " +
                "details and natal chart, your saved readings and journal, and " +
                "your cloud backup. It cannot be undone.\n\n" +
                "Any active subscription is billed by Google Play and is not " +
                "cancelled by this. Cancel it in the Play Store to stop renewals.",
            actions = listOf(
                OrbitaraDialogAction(
                    label = "Delete Forever",
                    role = ActionRole.Destructive,
                    enabled = !isDeletingAccount,
                    loading = isDeletingAccount,
                    onClick = {
                        haptic.play(HapticFeedbackType.Warning)
                        isDeletingAccount = true
                        deleteAccountError = null
                        coroutineScope.launch {
                            when (val result = AuthManager.deleteAccount(context)) {
                                is DeleteAccountResult.Success -> {
                                    // Straight back to onboarding: there is no account left
                                    // for this screen to describe.
                                    (context as? Activity)?.recreate()
                                }
                                is DeleteAccountResult.RequiresRecentLogin -> {
                                    isDeletingAccount = false
                                    deleteAccountError = "For your security, please log out, " +
                                        "sign in again, and then delete your account."
                                }
                                is DeleteAccountResult.Error -> {
                                    isDeletingAccount = false
                                    deleteAccountError = result.message
                                }
                            }
                        }
                    },
                ),
                OrbitaraDialogAction(
                    label = "Cancel",
                    role = ActionRole.Cancel,
                    enabled = !isDeletingAccount,
                    onClick = { showDeleteAccountConfirm = false },
                ),
            ),
        ) {
            deleteAccountError?.let { message ->
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = message,
                    color = DestructiveRed,
                    style = TextStyle(
                        fontFamily = OrbitaraSansFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                    ),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }

        if (showSetPartnerScreen) {
            // A sibling drawn over Profile: it has to claim taps on its blank areas, or they
            // reach the Profile rows underneath.
            Box(modifier = Modifier.fillMaxSize().blockTouchesBelow()) {
                SetPartnerScreen(
                    onNavigateBack = { showSetPartnerScreen = false },
                    onPartnerLockedIn = {
                        partnerRefreshTrigger++
                        showSetPartnerScreen = false
                    }
                )
            }
        }

        AnimatedVisibility(
            visible = showCompatibilityOverlay,
            enter = slideInVertically(initialOffsetY = { it / 8 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 8 }) + fadeOut(),
        ) {
            // ExploreToolPage blocks touches to the page underneath on its own.
            ExploreToolPage(title = "Compatibility", onClose = { showCompatibilityOverlay = false }) {
                CompatibilityMatcher(
                    userProfile = effectiveUserProfile,
                    onNavigateToAsk = {
                        showCompatibilityOverlay = false
                        onNavigateToAsk()
                    },
                )
            }
        }

        AnimatedVisibility(
            visible = showSavedCompatibilityOverlay,
            enter = slideInVertically(initialOffsetY = { it / 8 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 8 }) + fadeOut(),
        ) {
            SavedCompatibilityScreen(
                userProfile = effectiveUserProfile,
                onClose = { showSavedCompatibilityOverlay = false },
                onAddNewReading = {
                    showSavedCompatibilityOverlay = false
                    showCompatibilityOverlay = true
                },
            )
        }

        AnimatedVisibility(
            visible = showJournalOverlay,
            enter = slideInVertically(initialOffsetY = { it / 8 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 8 }) + fadeOut(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(OrbitaraTheme.colors.canvas)
                    .blockTouchesBelow()
            ) {
                JournalScreen(
                    onNavigateBack = { showJournalOverlay = false },
                    onNavigateToAsk = {
                        showJournalOverlay = false
                        onNavigateToAsk()
                    },
                )
            }
        }

        // Planet Detail Modal Bottom Sheet
        selectedPlanet?.let { planet ->
            val chart = chartData
            if (chart != null) {
                ModalBottomSheet(
                    onDismissRequest = { selectedPlanet = null },
                    containerColor = SystemDarkGrouped,
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    dragHandle = null
                ) {
                    PlanetPlacementSheet(
                        planet = planet,
                        onAskOracle = { prompt ->
                            selectedPlanet = null
                            SubscriptionManager.autoSubmitQuestion.value = prompt
                            onNavigateToAsk()
                        },
                        onDismiss = { selectedPlanet = null }
                    )
                }
            }
        }

        // House Detail Modal Bottom Sheet
        selectedHouse?.let { house ->
            val isPro = SubscriptionManager.isProUser.value || SubscriptionManager.hasNatalChartAccess
            if (!com.orbitara.astrology.ui.natal.ChartAccess.houseOpen(house, isPro)) {
                LaunchedEffect(house) {
                    selectedHouse = null
                    SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("House $house Analysis"))
                }
            } else {
                val chart = chartData
                if (chart != null) {
                    val plottedPlanets = remember(chart) { chart.plottableBodies() }
                    val planetsInHouse = remember(plottedPlanets, house) {
                        plottedPlanets.filter { it.house == house }
                    }
                    ModalBottomSheet(
                        onDismissRequest = { selectedHouse = null },
                        containerColor = SystemDarkGrouped,
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                        dragHandle = null
                    ) {
                        HousePlacementSheet(
                            house = house,
                            planetsInHouse = planetsInHouse,
                            onSelectPlanet = {
                                selectedHouse = null
                                selectedPlanet = it
                            },
                            onAskOracle = { prompt ->
                                selectedHouse = null
                                SubscriptionManager.autoSubmitQuestion.value = prompt
                                onNavigateToAsk()
                            },
                            onDismiss = { selectedHouse = null }
                        )
                    }
                }
            }
        }
    }

/**
 * The portrait frame: a hairline ring with one slow gold arc turning around it. Pro members
 * get a full gold ring; the motion stops when the reader has asked for less movement.
 */
@Composable
private fun ProfilePortraitRing(isPro: Boolean, content: @Composable () -> Unit) {
    val tc = rememberTodayColors()
    val reduceMotion = LocalMotionPreferences.current.reduceMotion
    val spin = if (reduceMotion) {
        remember { mutableFloatStateOf(0f) }
    } else {
        rememberInfiniteTransition(label = "portraitRing").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Restart),
            label = "portraitSpin",
        )
    }
    Box(modifier = Modifier.size(108.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 1.dp.toPx()
            val inset = stroke * 2
            val arcSize = androidx.compose.ui.geometry.Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)
            drawArc(
                color = if (isPro) tc.gold.copy(alpha = 0.55f) else tc.hairline,
                startAngle = 0f, sweepAngle = 360f, useCenter = false,
                topLeft = topLeft, size = arcSize, style = Stroke(width = stroke),
            )
            drawArc(
                brush = Brush.sweepGradient(listOf(Color.Transparent, tc.gold, Color.Transparent)),
                startAngle = spin.value, sweepAngle = 70f, useCenter = false,
                topLeft = topLeft, size = arcSize, style = Stroke(width = stroke * 2.2f),
            )
        }
        content()
    }
}

/** iOS-style membership pill: "Pro member" in gold glass, or "Free" with an upgrade prompt. */
@Composable
private fun MembershipChip(isPro: Boolean, onClick: () -> Unit) {
    val tc = rememberTodayColors()
    val isDark = OrbitaraTheme.colors.isDark
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(
                if (isPro) tc.gold.copy(alpha = 0.12f)
                else if (isDark) Color.White.copy(alpha = 0.05f)
                else Color.Black.copy(alpha = 0.03f)
            )
            .border(
                0.8.dp,
                if (isPro) tc.gold.copy(alpha = 0.45f)
                else if (isDark) Color.White.copy(alpha = 0.08f)
                else Color.Black.copy(alpha = 0.06f),
                shape,
            )
            .clickable(enabled = !isPro, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isPro) {
            Icon(
                imageVector = OrbitaraGlyphs.Orbit,
                contentDescription = null,
                tint = tc.gold,
                modifier = Modifier.size(13.dp),
            )
            Spacer(modifier = Modifier.width(5.dp))
        }
        Text(
            text = if (isPro) "ORBITARA PRO" else "FREE PLAN",
            style = OrbitaraEyebrow,
            color = if (isPro) tc.gold else tc.inkMuted,
        )
        if (!isPro) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = "Upgrade", style = TodayCaption.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = tc.gold)
        }
    }
}

/** One number that matters, what it counts, and where tapping it goes. iOS frosted glass tile. */
@Composable
private fun ProfileStatTile(
    value: String,
    label: String,
    caption: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
) {
    val tc = rememberTodayColors()
    val isDark = OrbitaraTheme.colors.isDark
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(
                if (isDark) Color.White.copy(alpha = 0.05f)
                else Color.White.copy(alpha = 0.92f)
            )
            .border(
                0.8.dp,
                if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.04f),
                shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = value,
                style = TextStyle(
                    fontFamily = com.orbitara.astrology.theme.OrbitaraSansFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                    lineHeight = 30.sp,
                    letterSpacing = (-0.3).sp,
                ),
                color = tc.ink,
                maxLines = 1,
            )
            if (leading != null) {
                Spacer(modifier = Modifier.width(6.dp))
                leading()
            }
        }
        Text(
            text = label,
            style = TodayCaption.copy(fontSize = 12.sp, lineHeight = 15.sp),
            color = tc.inkSecondary,
            maxLines = 2,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(text = caption, style = TodayCaption.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold), color = tc.gold, maxLines = 1)
    }
}

/**
 * Entry point to the chart studio, where the chart is downloaded as a PDF.
 *
 * Deliberately quiet — a gold-bordered row rather than a promotional banner. The chart
 * directly above it has already done the selling; a loud ad here would cheapen the
 * thing being sold.
 */
@Composable
private fun PrintStudioCallout(onClick: () -> Unit) {
    ReportCallout(
        title = "Download this chart as a PDF",
        subtitle = "A print-ready poster and your written reading",
        onClick = onClick,
    )
}

@Composable
private fun YearForecastCallout(onClick: () -> Unit) {
    ReportCallout(
        title = "2027 Celestial Year-Ahead Dossier",
        subtitle = "Your year, month by month, from the real sky",
        onClick = onClick,
    )
}

@Composable
private fun CompatibilityReportCallout(onClick: () -> Unit) {
    ReportCallout(
        title = "Compatibility Field Guide",
        subtitle = "Two charts read together, as a keepsake PDF",
        onClick = onClick,
    )
}

/**
 * One quiet, theme-adaptive report entry: the Orbitara mark, a semibold title, a muted line,
 * and a chevron. Shared by every report callout so they read as one family, in light and dark.
 */
@Composable
private fun ReportCallout(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val tc = rememberTodayColors()
    val isDark = OrbitaraTheme.colors.isDark
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(shape)
            .background(if (isDark) tc.gold.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.92f))
            .border(0.8.dp, tc.gold.copy(alpha = if (isDark) 0.32f else 0.28f), shape)
            .pressable(scaleTo = 0.985f, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = OrbitaraGlyphs.Orbit,
            contentDescription = null,
            tint = tc.gold,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = TodayBody.copy(fontSize = 15.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.1).sp),
                color = tc.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = TodayCaption.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                color = tc.inkSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        OrbitaraIcon(
            icon = OrbitaraIcons.ChevronRight,
            tint = tc.gold,
            size = 18.dp,
        )
    }
}


/**
 * Shown in place of the chart while the cast is in flight.
 *
 * ### Why this is not a spinner
 *
 * It was: a 24dp `CircularProgressIndicator` and the words "Casting your chart", held for the
 * entire duration of a Firestore read, a geocode and a metered ephemeris call in series. On a
 * cold start over mobile data that is several seconds of an indeterminate spinner, which is
 * indistinguishable from a hang — and the natal chart is a paid product, so a user who concludes
 * it has stalled is a user who leaves before seeing what they bought.
 *
 * What replaces it does two things a spinner cannot. It **reserves the chart's own geometry**, so
 * the wheel arrives into the space it already occupies rather than making the card jump. And it
 * **names the step actually running**, from [NatalChartPhase] — a real boundary in
 * `getNatalChart`, not a timer. The steps are listed in order with the current one lit, so
 * progress is visible without claiming a percentage none of the three steps can supply.
 *
 * If the cast resolves from cache in ten milliseconds this is on screen for one frame. Nothing
 * is delayed to make the sequence legible; a loading state that outlives its work is a worse lie
 * than a spinner.
 */
@Composable
private fun ChartCastingPlaceholder(phase: NatalChartPhase) {
    val motion = LocalMotionPreferences.current

    // The ring sweeps only if ambient motion is allowed. Gated at the transition's creation, not
    // on its value: a created-and-ignored infinite transition invalidates its scope every frame
    // for as long as the screen lives.
    val sweep = if (motion.allowAmbientMotion) {
        val transition = rememberInfiniteTransition(label = "chart_casting")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(2600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "sweep",
        ).value
    } else {
        0f
    }

    val steps = listOf(
        NatalChartPhase.CheckingSaved to "Checking your saved chart",
        NatalChartPhase.LocatingBirthPlace to "Placing your birth location",
        NatalChartPhase.CalculatingPositions to "Calculating planetary positions",
    )
    val currentIndex = steps.indexOfFirst { it.first == phase }.coerceAtLeast(0)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            // The height the chart will occupy, so nothing reflows when it lands.
            .height(220.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // An empty chart frame: the rings and cusps of the wheel, with no placements on them.
        // Deliberately empty — this app deleted a function that invented a whole kundali from the
        // sun sign, and a loading state that drew plausible planets would be the same mistake in
        // a smaller place.
        Canvas(modifier = Modifier.size(104.dp)) {
            val centre = Offset(size.width / 2f, size.height / 2f)
            val outer = size.minDimension / 2f

            drawCircle(
                color = AccentGold.copy(alpha = 0.22f),
                radius = outer,
                center = centre,
                style = Stroke(width = 1.dp.toPx()),
            )
            drawCircle(
                color = AccentGold.copy(alpha = 0.12f),
                radius = outer * 0.68f,
                center = centre,
                style = Stroke(width = 1.dp.toPx()),
            )
            for (i in 0 until 12) {
                val angle = Math.toRadians(i * 30.0)
                drawLine(
                    color = AccentGold.copy(alpha = 0.10f),
                    start = Offset(
                        centre.x + outer * 0.68f * cos(angle).toFloat(),
                        centre.y + outer * 0.68f * sin(angle).toFloat(),
                    ),
                    end = Offset(
                        centre.x + outer * cos(angle).toFloat(),
                        centre.y + outer * sin(angle).toFloat(),
                    ),
                    strokeWidth = 0.8.dp.toPx(),
                )
            }
            // One bright arc travelling the outer ring: the only moving part, and it reads as
            // work in progress without implying a fraction complete.
            drawArc(
                brush = Brush.sweepGradient(
                    listOf(
                        Color.Transparent,
                        Color.Transparent,
                        AccentGold.copy(alpha = 0.85f),
                    ),
                    center = centre,
                ),
                startAngle = sweep,
                sweepAngle = 84f,
                useCenter = false,
                topLeft = Offset(centre.x - outer, centre.y - outer),
                size = androidx.compose.ui.geometry.Size(outer * 2, outer * 2),
                style = Stroke(width = 1.6.dp.toPx()),
            )
        }

        Spacer(modifier = Modifier.height(CosmicSpacing.Medium.dp))

        steps.forEachIndexed { index, (_, label) ->
            val done = index < currentIndex
            val active = index == currentIndex
            Row(
                modifier = Modifier.padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                done -> AccentGold.copy(alpha = 0.55f)
                                active -> AccentGold
                                else -> LabelQuaternary
                            }
                        )
                )
                Spacer(modifier = Modifier.width(CosmicSpacing.XSmall.dp))
                Text(
                    text = label,
                    style = TodayCaption,
                    color = when {
                        active -> LabelPrimary
                        done -> LabelSecondary
                        else -> LabelTertiary
                    },
                )
            }
        }
    }
}

/**
 * Shown in place of the chart when it could not be cast.
 *
 * This exists so the screen has somewhere honest to go. The alternative it replaced was
 * `generateFallbackNatalChartData`, which answered every failure with an invented kundali
 * built from the sun sign — the user could not tell the difference, and neither could the
 * print and share paths downstream.
 *
 * The copy is split by cause because the cause determines what the user can do. A
 * transient service failure is worth retrying; birth details that cannot produce a chart
 * are not, and since birth details are immutable after onboarding, support is the only
 * real route.
 */
@Composable
private fun ChartUnavailableCallout(
    failure: NatalChartResult,
    onRetry: () -> Unit,
    onContactSupport: () -> Unit,
) {
    val (headline, detail) = when (failure) {
        is NatalChartResult.IncompleteBirthData ->
            "We need your full birth details" to
                "A natal chart is cast from an exact date and place of birth. Yours are " +
                    "incomplete, so there is nothing we can calculate honestly. Support " +
                    "can correct them for you."

        is NatalChartResult.UnresolvedBirthPlace ->
            "We could not locate your birth place" to
                "Your houses and ascendant are calculated from the coordinates of the " +
                    "place you were born. We would rather show you nothing than cast your " +
                    "chart for the wrong city."

        else ->
            "Your chart could not be calculated" to
                "We could not connect to the planetary calculation service. Nothing is lost. Your birth " +
                    "details are saved, and the chart will be cast as soon as connection is restored."
    }

    val retryable = failure !is NatalChartResult.IncompleteBirthData
    val shape = RoundedCornerShape(CosmicRadius.Large.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CardBackground)
            .border(1.dp, AccentGold.copy(alpha = 0.25f), shape)
            .padding(CosmicSpacing.Medium.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        OrbitaraIcon(
            icon = OrbitaraIcons.Alert,
            tint = AccentGold,
            size = CosmicIconSize.Large.dp,
        )
        Spacer(modifier = Modifier.height(CosmicSpacing.Small.dp))
        Text(
            text = headline,
            style = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.1.sp),
            color = LabelPrimary,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = detail,
            style = TodayCaption,
            color = LabelSecondary,
            lineHeight = 18.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(CosmicSpacing.Medium.dp))
        if (retryable) {
            GoldenButton(text = "Try again", onClick = onRetry)
            Spacer(modifier = Modifier.height(CosmicSpacing.XSmall.dp))
        }
        TextButton(onClick = onContactSupport) {
            Text(
                text = "Contact support",
                style = TodayCaption.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp),
                color = AccentGold,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/**
 * The noon-chart disclosure, shown under a chart cast without a known birth time.
 */
@Composable
private fun UnknownBirthTimeNotice() {
    val shape = RoundedCornerShape(CosmicRadius.Medium.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(AccentGold.copy(alpha = 0.07f))
            .padding(horizontal = CosmicSpacing.Small.dp, vertical = CosmicSpacing.XSmall.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OrbitaraIcon(
            icon = OrbitaraIcons.Info,
            tint = AccentGold,
            size = CosmicIconSize.XSmall.dp,
        )
        Spacer(modifier = Modifier.width(CosmicSpacing.XSmall.dp))
        Text(
            text = "Cast for 12:00, as no birth time was recorded. Your sign placements " +
                "are exact; your ascendant and houses are approximate.",
            style = TodayCaption,
            color = LabelSecondary,
            lineHeight = 16.sp,
        )
    }
}


/**
 * The unlock pitch, shown in place of the placements button for users who have not
 * bought the chart.
 *
 * Deliberately placed below the wheel rather than over it. Blurring or covering the
 * chart would hide the one thing that proves the calculation was done for this person
 * specifically — and a teaser that shows nothing converts worse than one that shows the
 * real thing and withholds its meaning.
 */
@Composable
private fun NatalReadingLockedCallout(onClick: () -> Unit) {
    val shape = RoundedCornerShape(CosmicRadius.Large.dp)
    val chartPackage by SubscriptionManager.billingManager?.natalChartPackage
        ?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val unlockCta = PricingFormatter.ctaWithPrice("Unlock", chartPackage)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(StardustGold.copy(alpha = 0.07f))
            .border(1.dp, StardustGold.copy(alpha = 0.35f), shape)
            .clickable(onClick = onClick)
            .padding(CosmicSpacing.Medium.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OrbitaraIcon(
                icon = OrbitaraIcons.Lock,
                tint = StardustGold,
                size = CosmicIconSize.Small.dp,
            )
            Spacer(modifier = Modifier.width(CosmicSpacing.XSmall.dp))
            Text(
                text = "Read your full chart",
                style = TodayBody.copy(fontSize = 14.sp, lineHeight = 20.sp),
                color = LabelPrimary,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Every planet and all twelve houses read in full, plus a multi-page PDF " +
                "reading written from your exact chart. Pay once, keep it for life.",
            style = TodayCaption,
            color = LabelSecondary,
            lineHeight = 18.sp,
        )
        Spacer(modifier = Modifier.height(CosmicSpacing.Small.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = unlockCta,
                style = TodayBody.copy(fontSize = 14.sp, lineHeight = 20.sp),
                color = StardustGold,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.width(2.dp))
            OrbitaraIcon(
                icon = OrbitaraIcons.ChevronRight,
                tint = StardustGold,
                size = CosmicIconSize.Small.dp,
            )
        }
    }
}

private fun android.content.Context.findActivity(): android.app.Activity? {
    var currentContext = this
    while (currentContext is android.content.ContextWrapper) {
        if (currentContext is android.app.Activity) {
            return currentContext
        }
        currentContext = currentContext.baseContext
    }
    return null
}

/**
 * Lets the reader correct the birth details every reading is derived from.
 *
 * ## Validation
 *
 * Save is blocked until the date is genuinely valid, not merely non-empty. The check uses
 * [java.time.LocalDate.of], which rejects 31 February and 29 February in a common year —
 * both of which a range check on day and month would happily accept, producing a profile
 * that looks fine and yields no zodiac sign. That state is exactly what left the Home tab
 * blank before it was given a recovery screen.
 *
 * Time and place stay optional, matching onboarding, which allows both to be skipped. An
 * empty time is handled downstream by the documented noon fallback and the notice that
 * explains it, so requiring one here would be stricter than the app itself.
 */
@Composable
private fun BirthDetailsEditorDialog(
    userProfile: UserProfile,
    onDismiss: () -> Unit,
    onSave: (day: Int, month: Int, year: String, time: String, place: String) -> Unit,
) {
    var day by remember { mutableStateOf(userProfile.birthDay.takeIf { it > 0 }?.toString() ?: "") }
    var month by remember { mutableStateOf(userProfile.birthMonth.takeIf { it > 0 }?.toString() ?: "") }
    var year by remember { mutableStateOf(userProfile.birthYear) }
    var time by remember { mutableStateOf(userProfile.birthTime) }
    var place by remember { mutableStateOf(userProfile.birthPlace) }

    val dayInt = day.toIntOrNull() ?: 0
    val monthInt = month.toIntOrNull() ?: 0
    val rawYearInt = year.toIntOrNull() ?: 0
    val fullYearInt = if (rawYearInt in 20..99 && year.length <= 2) 1900 + rawYearInt
        else if (rawYearInt in 0..19 && year.length == 2) 2000 + rawYearInt
        else rawYearInt

    // A real calendar date, not three numbers in plausible ranges.
    val isDateValid = remember(dayInt, monthInt, fullYearInt) {
        if (fullYearInt < 1900 || fullYearInt > java.time.LocalDate.now().year) {
            false
        } else {
            try {
                java.time.LocalDate.of(fullYearInt, monthInt, dayInt)
                true
            } catch (e: Exception) {
                false
            }
        }
    }

    OrbitaraDialog(
        onDismissRequest = onDismiss,
        title = "Edit birth details",
        message = "These are the values your whole chart is calculated from. " +
            "Correcting them recalculates your chart and clears cached readings.",
        actions = listOf(
            OrbitaraDialogAction(
                label = "Save",
                enabled = isDateValid,
                onClick = { onSave(dayInt, monthInt, fullYearInt.toString(), time.trim(), place.trim()) },
            ),
            OrbitaraDialogAction(
                label = "Cancel",
                role = ActionRole.Cancel,
                onClick = onDismiss,
            ),
        ),
    ) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            Text(
                text = "DATE OF BIRTH",
                style = TextStyle(
                    fontFamily = OrbitaraSansFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.sp,
                    letterSpacing = 1.sp,
                ),
                color = LabelSecondary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = day,
                    onValueChange = { if (it.length <= 2 && it.all(Char::isDigit)) day = it },
                    label = { Text("Day") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = month,
                    onValueChange = { if (it.length <= 2 && it.all(Char::isDigit)) month = it },
                    label = { Text("Month") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = year,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) year = it },
                    label = { Text("Year") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1.3f),
                )
            }

            // Says which value is wrong rather than only disabling the button.
            if (day.isNotEmpty() && month.isNotEmpty() && year.isNotEmpty() && !isDateValid) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "That is not a real date. Check the day, month, and year.",
                    style = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 11.sp),
                    color = DestructiveRed,
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = time,
                onValueChange = { time = it },
                label = { Text("Birth time (HH:mm, optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Leave empty if you do not know it. Noon is assumed, which keeps " +
                    "planets accurate but makes the ascendant approximate.",
                style = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 11.sp, lineHeight = 15.sp),
                color = LabelTertiary,
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = place,
                onValueChange = { place = it },
                label = { Text("Birth place") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * Clean, high-contrast astrological placements list matching modern editorial apps.
 */
@Composable
private fun PlacementsListDetailedView(
    natalChart: NatalChartData,
    onSelectPlanet: (PlanetPosition?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val bodies = remember(natalChart) { natalChart.plottableBodies() }
    val ascendant = remember(natalChart) { natalChart.ascendant }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (ascendant.isNotBlank()) {
            SignRowItem(
                role = "ASCENDANT",
                glyph = "AC",
                signName = ascendant,
                details = "Rising Point · 1st House",
                onClick = {}
            )
        }

        bodies.forEach { planet ->
            SignRowItem(
                role = planet.name.uppercase(),
                glyph = getPlanetSymbol(planet.name),
                signName = planet.rasiName,
                details = "${planet.house}th House" + if (planet.degree.isNotBlank()) " · ${planet.degree}" else "",
                onClick = { onSelectPlanet(planet) }
            )
        }
    }
}

@Composable
private fun SignRowItem(
    role: String,
    glyph: String,
    signName: String,
    details: String,
    onClick: () -> Unit,
) {
    val isDark = OrbitaraTheme.colors.isDark
    val cardBg = if (isDark) Color(0xF018171E) else Color(0xF8F7F4EE)
    val cardBorder = if (isDark) Color(0x28C8A96E) else Color(0x359A7B38)
    val goldColor = OrbitaraTheme.colors.accentGold
    val textColor = OrbitaraTheme.colors.textPrimary
    val subtextColor = OrbitaraTheme.colors.textSecondary

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(cardBg)
            .border(0.8.dp, cardBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(goldColor.copy(alpha = if (isDark) 0.12f else 0.08f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = glyph,
                        fontSize = 15.sp,
                        color = goldColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Column {
                    Text(
                        text = role,
                        style = OrbitaraEyebrow,
                        fontSize = 10.5.sp,
                        color = textColor,
                        letterSpacing = 1.2.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = details,
                        style = TodayCaption.copy(fontSize = 11.sp, letterSpacing = 0.5.sp),
                        fontSize = 10.sp,
                        color = subtextColor
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = signName,
                    style = androidx.compose.ui.text.TextStyle(
                        fontFamily = OrbitaraSerifFamily,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = goldColor
                    )
                )
                Text(
                    text = "›",
                    fontSize = 16.sp,
                    color = subtextColor
                )
            }
        }
    }
}

private fun getPlanetSymbol(name: String): String = when (name.lowercase().trim()) {
    "sun" -> "☉"
    "moon" -> "☽"
    "mercury" -> "☿"
    "venus" -> "♀"
    "mars" -> "♂"
    "jupiter" -> "♃"
    "saturn" -> "♄"
    "uranus" -> "♅"
    "neptune" -> "♆"
    "pluto" -> "♇"
    "chiron" -> "⚷"
    "northnode", "rahu" -> "☊"
    "southnode", "ketu" -> "☋"
    else -> "•"
}

/**
 * A Profile section title: iOS-style section header with uppercase label and optional caption.
 * Uses the iOS grouped list header styling — small, uppercase, secondary color.
 */
@Composable
private fun ProfileSectionHeader(
    title: String,
    caption: String? = null,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, top = 26.dp, bottom = 8.dp),
    ) {
        Text(
            text = title.uppercase(java.util.Locale.US),
            style = TodayCaption.copy(
                fontSize = 12.5.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
            ),
            color = c.inkMuted,
        )
        if (caption != null) {
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = caption,
                style = TodayCaption.copy(fontSize = 12.sp),
                color = c.inkMuted,
            )
        }
    }
}

/**
 * iOS-style Grouped Inset Card container.
 * Groups related settings rows into an elevated card with subtle hairline borders.
 */
@Composable
private fun ProfileGroupedCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isDark = OrbitaraTheme.colors.isDark
    val bg = if (isDark) Color(0xFF18181C) else Color(0xFFFFFFFF)
    val border = if (isDark) Color(0x18FFFFFF) else Color(0x12000000)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(0.8.dp, border, RoundedCornerShape(16.dp)),
        content = content,
    )
}

/**
 * One settings or library row: iOS-style grouped list row with title, optional subtitle,
 * optional trailing value, optional custom trailing icon or chevron, and inset separator.
 */
@Composable
private fun ProfileRow(
    title: String,
    onClick: () -> Unit,
    value: String? = null,
    subtitle: String? = null,
    destructive: Boolean = false,
    showChevron: Boolean = true,
    enabled: Boolean = true,
    showDivider: Boolean = true,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    val c = rememberTodayColors()
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pressable(enabled = enabled, scaleTo = 0.985f, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = TodayBody.copy(fontSize = 15.5.sp, lineHeight = 21.sp),
                    color = if (destructive) DestructiveRed else c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = TodayCaption.copy(fontSize = 12.sp),
                        color = c.inkMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (value != null) {
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = value,
                    style = TodayCaption.copy(fontSize = 14.sp),
                    color = c.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.widthIn(max = 180.dp),
                )
            }
            if (trailingContent != null) {
                Spacer(modifier = Modifier.width(8.dp))
                trailingContent()
            } else if (showChevron) {
                Spacer(modifier = Modifier.width(6.dp))
                OrbitaraIcon(
                    icon = OrbitaraIcons.ChevronRight,
                    tint = c.inkMuted.copy(alpha = 0.5f),
                    size = 18.dp,
                )
            }
        }
        if (showDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .padding(start = 16.dp)
                    .background(c.hairline)
            )
        }
    }
}

/**
 * Three small horizontal lines stacked in vertical order with rounded caps,
 * providing the authentic iOS details / menu disclosure icon.
 */
@Composable
private fun ThreeLinesVerticalIcon(
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified,
) {
    Canvas(modifier = modifier.size(20.dp)) {
        val stroke = 1.8.dp.toPx()
        val spacing = size.height / 4f
        drawLine(
            color = tint,
            start = Offset(x = 2.5.dp.toPx(), y = spacing),
            end = Offset(x = size.width - 2.5.dp.toPx(), y = spacing),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(x = 2.5.dp.toPx(), y = spacing * 2),
            end = Offset(x = size.width - 2.5.dp.toPx(), y = spacing * 2),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(x = 2.5.dp.toPx(), y = spacing * 3),
            end = Offset(x = size.width - 2.5.dp.toPx(), y = spacing * 3),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AboutAndPoliciesSheet(
    onDismiss: () -> Unit,
    onOpenMethodology: () -> Unit,
    onOpenCredits: () -> Unit,
    onOpenPrivacy: () -> Unit,
) {
    val tc = rememberTodayColors()
    val isDark = OrbitaraTheme.colors.isDark
    val bg = OrbitaraTheme.colors.canvas
    val cardBg = if (isDark) Color(0xFF18181C) else Color(0xFFFFFFFF)
    val cardBorder = if (isDark) Color(0x18FFFFFF) else Color(0x12000000)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = bg,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(tc.inkMuted.copy(alpha = 0.3f)),
            )
        },
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 36.dp, top = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            OrbitaraIcon(
                icon = OrbitaraIcons.Sparkles,
                tint = tc.gold,
                size = 36.dp,
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "About & Methodology",
                style = OrbitaraRitual.copy(
                    fontSize = 24.sp,
                    lineHeight = 30.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = tc.ink,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Calculation methodology, credits, and legal policies",
                style = TodayCaption,
                color = tc.inkSecondary,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(24.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardBg)
                    .border(0.8.dp, cardBorder, RoundedCornerShape(16.dp))
            ) {
                AboutPolicyRow(
                    icon = OrbitaraIcons.Compass,
                    title = "How your chart is calculated",
                    subtitle = "Planetary algorithms, ephemeris data & houses",
                    onClick = {
                        onDismiss()
                        onOpenMethodology()
                    }
                )
                Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).padding(start = 52.dp).background(tc.hairline))

                AboutPolicyRow(
                    icon = OrbitaraIcons.Award,
                    title = "Image & asset credits",
                    subtitle = "Artworks, astronomical plates & typography",
                    onClick = {
                        onDismiss()
                        onOpenCredits()
                    }
                )
                Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).padding(start = 52.dp).background(tc.hairline))

                AboutPolicyRow(
                    icon = OrbitaraIcons.Shield,
                    title = "Terms & privacy policy",
                    subtitle = "Data handling, subscriptions & privacy rights",
                    onClick = {
                        onDismiss()
                        onOpenPrivacy()
                    }
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Orbitara Astrology • Version 2.1.5 (Build 75)",
                style = TodayCaption.copy(fontSize = 11.5.sp),
                color = tc.inkMuted,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun AboutPolicyRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val tc = rememberTodayColors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressable(scaleTo = 0.985f, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(tc.gold.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            OrbitaraIcon(
                icon = icon,
                tint = tc.gold,
                size = 18.dp,
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = TodayBody.copy(fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold),
                color = tc.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = TodayCaption.copy(fontSize = 12.sp),
                color = tc.inkMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        OrbitaraIcon(
            icon = OrbitaraIcons.ChevronRight,
            tint = tc.inkMuted.copy(alpha = 0.5f),
            size = 18.dp,
        )
    }
}

/** "a", "a and b", "a, b and c". */
private fun joinWithAnd(items: List<String>): String = when (items.size) {
    0 -> ""
    1 -> items[0]
    else -> items.dropLast(1).joinToString(", ") + " and " + items.last()
}

@Composable
private fun SavedCompatibilityScreen(
    userProfile: UserProfile,
    onClose: () -> Unit,
    onAddNewReading: () -> Unit,
) {
    val context = LocalContext.current
    val c = rememberTodayColors()
    val haptic = rememberHapticFeedback()
    var savedReports by remember {
        mutableStateOf(CompatibilityReportService.loadReports(context))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OrbitaraTheme.colors.canvas)
            .blockTouchesBelow(),
    ) {
        com.orbitara.astrology.ui.components.sky.EngravedSky(
            plate = com.orbitara.astrology.ui.components.sky.SkyPlate.ARGO,
            placement = com.orbitara.astrology.ui.components.sky.SkyPlacement.Low,
            intensity = 0.5f,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Header Bar with Back button, Title, and Right Plus (+) Icon
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    OrbitaraIcon(
                        icon = OrbitaraIcons.ChevronLeft,
                        tint = c.ink,
                        size = 24.dp,
                        contentDescription = "Back",
                    )
                }
                Text(
                    text = "Compatibility readings",
                    style = OrbitaraRitual.copy(fontSize = 22.sp, lineHeight = 28.sp),
                    color = c.ink,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                )
                // Plus (+) icon in the top right corner
                IconButton(
                    onClick = {
                        haptic.play(HapticFeedbackType.Medium)
                        onAddNewReading()
                    },
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(c.ink.copy(alpha = 0.08f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        OrbitaraIcon(
                            icon = OrbitaraIcons.Plus,
                            tint = c.ink,
                            size = 20.dp,
                            contentDescription = "New compatibility reading",
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (savedReports.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = "No saved readings yet",
                        style = OrbitaraRitual.copy(fontSize = 20.sp),
                        color = c.ink,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Match your chart with someone to see chemistry, trust, and your keepsake PDF report.",
                        style = TodayBody,
                        color = c.inkSecondary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    TodayPrimaryPill(
                        text = "Calculate compatibility",
                        onClick = onAddNewReading,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp),
                    contentPadding = PaddingValues(bottom = 120.dp),
                ) {
                    item {
                        Text(
                            text = "SAVED REPORTS & KEEPSAKE PDFS",
                            style = TodayCaption.copy(fontSize = 11.sp, letterSpacing = 0.5.sp),
                            color = c.inkMuted,
                            letterSpacing = 1.2.sp,
                            modifier = Modifier.padding(top = 12.dp, bottom = 16.dp),
                        )
                    }

                    items(savedReports, key = { "${it.partnerName}_${it.generatedAt}" }) { report ->
                        SavedCompatibilityReportRow(
                            report = report,
                            onOpen = {
                                val parts = report.partnerBirthDate.split(" ")
                                val pDay = parts.firstOrNull()?.toIntOrNull() ?: 1
                                val monthsList = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
                                val pMonthName = parts.getOrNull(1) ?: "Jan"
                                val idx = monthsList.indexOfFirst { pMonthName.startsWith(it, ignoreCase = true) }.coerceAtLeast(0)
                                val pYear = parts.getOrNull(2)?.toIntOrNull() ?: 2000
                                CompatibilityReportSubject.set(report.partnerName, pDay, idx + 1, pYear)
                                SubscriptionManager.showCompatibilityPaywall.value = true
                            },
                            onDelete = {
                                CompatibilityReportService.deleteReport(context, report)
                                savedReports = CompatibilityReportService.loadReports(context)
                                if (savedReports.isEmpty()) {
                                    onAddNewReading()
                                }
                            },
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    item {
                        Spacer(modifier = Modifier.height(20.dp))
                        TodaySecondaryPill(
                            text = "+ New compatibility reading",
                            onClick = onAddNewReading,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedCompatibilityReportRow(
    report: SavedReport,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val c = rememberTodayColors()
    val dateStr = remember(report.generatedAt) {
        if (report.generatedAt > 0) {
            java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale.getDefault())
                .format(java.util.Date(report.generatedAt))
        } else ""
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(c.ink.copy(alpha = 0.04f))
            .border(1.dp, c.hairline, RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen)
            .padding(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${report.userName.ifBlank { "You" }} & ${report.partnerName.ifBlank { "Partner" }}",
                    style = TodayBody.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${report.userSign} + ${report.partnerSign} · ${report.aspect}" +
                        if (dateStr.isNotBlank()) " · $dateStr" else "",
                    style = TodayCaption.copy(fontSize = 12.sp),
                    color = c.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(c.gold.copy(alpha = 0.15f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = "PDF REPORT",
                            style = TodayCaption.copy(fontSize = 11.sp, letterSpacing = 0.5.sp).copy(fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                            color = c.gold,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Tap to view & export",
                        style = TodayCaption.copy(fontSize = 11.sp),
                        color = c.inkSecondary,
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${report.overall}",
                    style = TextStyle(fontFamily = OrbitaraSerifFamily, fontWeight = FontWeight.Normal, fontSize = 28.sp),
                    color = c.gold,
                )
                Text(
                    text = "SCORE",
                    style = TodayCaption.copy(fontSize = 11.sp, letterSpacing = 0.5.sp).copy(fontSize = 9.sp, letterSpacing = 1.sp),
                    color = c.inkMuted,
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(32.dp),
            ) {
                OrbitaraIcon(
                    icon = OrbitaraIcons.Close,
                    tint = c.inkMuted.copy(alpha = 0.6f),
                    size = 16.dp,
                    contentDescription = "Delete report",
                )
            }
        }
    }
}
