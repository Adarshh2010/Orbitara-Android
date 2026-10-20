package com.orbitara.astrology.ui.home

import androidx.compose.foundation.layout.heightIn
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.CosmicStreakFlame
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.profile.StreakRoadmapScreen
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.data.CosmicOracleManager
import com.orbitara.astrology.data.DailyHoroscopeRepository
import com.orbitara.astrology.data.LocalMoon
import com.orbitara.astrology.data.LocalMoonSky
import com.orbitara.astrology.data.ObserverLocation
import com.orbitara.astrology.data.PreGeneratedContent
import com.orbitara.astrology.data.RecommendedQuestions
import com.orbitara.astrology.data.StreakManager
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.StaggeredReveal
import com.orbitara.astrology.ui.components.OrbitaraPullToRefreshBox
import com.orbitara.astrology.ui.home.today.DailyQuestionCard
import com.orbitara.astrology.ui.home.today.HoroscopeCard
import com.orbitara.astrology.ui.home.today.MoonCard
import com.orbitara.astrology.ui.home.today.TodayCompactBar
import com.orbitara.astrology.ui.home.today.TodayLargeHeader
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.rememberTodayKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Today — the screen people open every day.
 *
 * Three things, in the order a person wants them:
 *   1. Today's reading for their sign, with the placement it came from.
 *   2. Tonight's Moon, computed on the device for where they are.
 *   3. One question worth asking, and a way into Ask for anything else.
 *
 * Everything else the old Home carried — streak roadmap, notification centre, insight banners,
 * category grids — competed with those three for the same ten seconds of attention and has
 * been taken off this surface. The behaviour behind it stays: streaks still tick, the
 * notification permission is still requested, and all twelve signs are still pre-warmed so
 * the reading turns over at local midnight with no wait.
 */
@Composable
fun HomeScreen(
    userProfile: UserProfile,
    onAskQuestion: () -> Unit,
    onNavigateToVoid: () -> Unit,
    onNavigateToTarot: () -> Unit = {},
    onNavigateToProfile: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val sign = userProfile.zodiacSign
    if (sign == null) {
        MissingBirthDateRecovery(modifier = modifier)
        return
    }

    val context = LocalContext.current
    val colors = rememberTodayColors()
    val motion = LocalMotionPreferences.current
    val streak by StreakManager.streakState.collectAsState()
    var showRoadmap by remember { mutableStateOf(false) }
    var shareDraft by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<com.orbitara.astrology.ui.components.ReadingShareDraft?>(null) }
    shareDraft?.let { com.orbitara.astrology.ui.components.ReadingShareSheet(it, onDismiss = { shareDraft = null }) }
    var showDayCard by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val dateKey = rememberTodayKey()
    val today = remember(dateKey) { LocalDate.now() }

    // ── Retention plumbing carried over from the previous Home ──
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            com.orbitara.astrology.notifications.DailyNotificationManager.scheduleAllNotifications(context)
            com.orbitara.astrology.notifications.CosmicEventNotificationScheduler.scheduleAllEventNotifications(context)
        }
    }
    LaunchedEffect(Unit) { StreakManager.initialize(context) }

    // ── Sun or Rising ──
    // Many readers read their horoscope for their rising sign. With a known birth time the
    // reading can be for either; both are shared readings, cached per sign, so switching is free.
    val risingSign = remember(userProfile) {
        runCatching { com.orbitara.astrology.data.WesternBigThree.of(context, userProfile)?.rising }.getOrNull()
            ?.let { r -> com.orbitara.astrology.data.zodiacSigns.firstOrNull { it.name.equals(r, ignoreCase = true) } }
            ?.takeIf { it.name != sign.name }
    }
    val readPrefs = remember { context.getSharedPreferences("orbitara_today", android.content.Context.MODE_PRIVATE) }
    var readRising by remember { mutableStateOf(readPrefs.getBoolean("read_rising", false)) }
    val readSign = if (readRising && risingSign != null) risingSign else sign
    val readProfile = remember(userProfile, readSign) { userProfile.copy(zodiacSign = readSign) }

    // ── Today's reading ──
    // Starts from the local cache, so a returning user sees today's reading on the first frame.
    var reading by remember(readSign.name, dateKey) {
        mutableStateOf<CosmicOracleManager.DailyHoroscopeResult?>(
            DailyHoroscopeRepository.cached(context, readSign.name, dateKey)
        )
    }
    LaunchedEffect(readSign.name, dateKey) {
        if (reading == null) {
            val fetched = withTimeoutOrNull(9_000) {
                runCatching { DailyHoroscopeRepository.reading(context, readProfile) }.getOrNull()
            }
            // Never leave the hero empty: the curated general reading is the last resort, and it
            // is labelled as general on the card.
            reading = fetched
                ?: DailyHoroscopeRepository.cached(context, readSign.name, dateKey)
                ?: PreGeneratedContent.dailyHoroscope(readProfile, today).copy(isGeneralGuidance = true)
        }
        // Tomorrow's shared reading, fetched once now so the card turns over at local midnight
        // with nothing to wait for. Served from cache on every later visit.
        launch(Dispatchers.IO) {
            runCatching { DailyHoroscopeRepository.reading(context, readProfile, today.plusDays(1)) }
        }
    }

    // Keep the words of the reading the reader actually saw, dated, for "On record".
    // The general fallback is not today's reading, so it is never recorded as one.
    LaunchedEffect(reading, dateKey) {
        val shown = reading ?: return@LaunchedEffect
        if (shown.isGeneralGuidance) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            runCatching { com.orbitara.astrology.data.ReadingRecord.record(context, dateKey, shown.headline, shown.text) }
            // The Today widget shows exactly this reading; update it now, not at midnight.
            runCatching { com.orbitara.astrology.widget.OrbitaraWidgets.refreshAll(context) }
        }
    }

    // The daily reading reached the screen: the "daily_card" step (OpsTelemetry dedupes per day).
    LaunchedEffect(reading != null, dateKey) {
        if (reading != null) com.orbitara.astrology.data.AnalyticsManager.logHoroscopeViewed(readSign.name)
    }

    // If today's shared reading was not ready, look again a few times in the background and
    // swap it in when it lands. Bounded: three tries per visit, spaced out.
    LaunchedEffect(reading?.isGeneralGuidance, dateKey) {
        if (reading?.isGeneralGuidance != true) return@LaunchedEffect
        repeat(3) { attempt ->
            delay(20_000L * (attempt + 1))
            val fresh = runCatching { DailyHoroscopeRepository.reading(context, readProfile) }.getOrNull()
            if (fresh != null && !fresh.isGeneralGuidance) {
                reading = fresh
                return@LaunchedEffect
            }
        }
    }

    // ── Tonight's Moon ──
    var refreshToken by remember { mutableIntStateOf(0) }
    var moonSky by remember(dateKey) { mutableStateOf<LocalMoonSky?>(null) }
    var hasLocalHorizon by remember { mutableStateOf(false) }
    var moonLat by remember { mutableStateOf(0.0) }
    var moonLon by remember { mutableStateOf(0.0) }
    var showMoonHistory by remember { mutableStateOf(false) }
    LaunchedEffect(dateKey, refreshToken) {
        val located = withTimeoutOrNull(4_000) {
            runCatching { ObserverLocation.current(userProfile.birthPlace) }.getOrNull()
        }
        val latitude = located?.latitude ?: userProfile.latitude
        val longitude = located?.longitude ?: userProfile.longitude
        hasLocalHorizon = latitude != null && longitude != null
        moonLat = latitude ?: 0.0
        moonLon = longitude ?: 0.0
        moonSky = withContext(Dispatchers.Default) {
            // Phase and illumination are the same everywhere on Earth; only rise and set need
            // a real horizon, and those are hidden when there isn't one.
            runCatching { LocalMoon.at(latitude ?: 0.0, longitude ?: 0.0) }.getOrNull()
        }
    }

    // ── Pull to refresh ──
    var isRefreshing by remember { mutableStateOf(false) }
    LaunchedEffect(isRefreshing) {
        if (!isRefreshing) return@LaunchedEffect
        val fresh = withTimeoutOrNull(12_000) {
            runCatching {
                DailyHoroscopeRepository.reading(context, readProfile, forceRefresh = true)
            }.getOrNull()
        }
        if (fresh != null) reading = fresh
        refreshToken += 1
        isRefreshing = false
    }

    // ── Today's question ──
    val isPremium = SubscriptionManager.isPremiumUser.value
    val questions = remember(dateKey, isPremium, userProfile.gender, userProfile.coreFocus, userProfile.birthYear) {
        RecommendedQuestions.forToday(
            dayOfYear = today.dayOfYear,
            isPremium = isPremium,
            count = 8,
            gender = userProfile.gender,
            goal = userProfile.coreFocus,
            age = userProfile.birthYear.trim().toIntOrNull()?.let { today.year - it }?.takeIf { it in 10..110 },
        )
    }
    val ask: (String) -> Unit = { question ->
        if (question.isNotBlank()) SubscriptionManager.prefillQuestion.value = question.take(300)
        onAskQuestion()
    }

    // ── Header ──
    val firstName = remember(userProfile.name) {
        userProfile.name.split(" ").firstOrNull()?.takeIf { it.isNotBlank() }
    }
    val salutation = when (LocalTime.now().hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Still up"
    }
    val greeting = if (firstName != null) "$salutation, $firstName" else salutation
    val dateLine = remember(today) {
        today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()))
    }
    val shortDate = remember(today) {
        today.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))
    }

    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val compactProgress by remember {
        derivedStateOf {
            val start = with(density) { 56.dp.toPx() }
            val span = with(density) { 36.dp.toPx() }
            ((scroll.value - start) / span).coerceIn(0f, 1f)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            // Always the opaque canvas, in both themes. Dark mode used to leave this
            // transparent and rely on whatever was drawn underneath.
            .background(OrbitaraTheme.colors.canvas),
    ) {
        com.orbitara.astrology.ui.home.today.HomeBackdrop(signName = sign.name, scroll = scroll)
        OrbitaraPullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { isRefreshing = true },
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .statusBarsPadding(),
            ) {
                Spacer(Modifier.height(20.dp))
                StaggeredReveal(index = 0) {
                  Box(Modifier.fillMaxWidth()) {
                    TodayLargeHeader(
                        dateLine = dateLine,
                        greeting = greeting,
                        avatarId = userProfile.avatarId,
                        userName = userProfile.name,
                        isDark = colors.isDark,
                        onToggleTheme = { dark ->
                            com.orbitara.astrology.theme.ThemePreferences.toggleFromUser(context, dark)
                        },
                        onProfile = onNavigateToProfile,
                    )
                    // The streak sits centred on the switch/avatar row (40dp tall).
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .height(40.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        HomeStreakMark(
                            current = streak.currentStreak,
                            recoverable = streak.recoverableStreak,
                            onClick = { showRoadmap = true },
                        )
                    }
                  }
                }
                Spacer(Modifier.height(28.dp))
                // One continuous page, not a stack of boxes: each section is open type on the
                // canvas, separated by a hairline and generous space.
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.Top,
                ) {
                    // Control Center announcement; renders nothing when there is none.
                    ControlCenterAnnouncement(modifier = Modifier.padding(bottom = 28.dp))
                    if (risingSign != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Read for", style = com.orbitara.astrology.ui.home.today.TodayCaption, color = colors.inkMuted)
                            Spacer(Modifier.width(14.dp))
                            com.orbitara.astrology.ui.components.ShareWordChoice(
                                options = listOf("Sun", "Rising"),
                                selected = if (readRising) 1 else 0,
                                onSelect = {
                                    readRising = it == 1
                                    readPrefs.edit().putBoolean("read_rising", readRising).apply()
                                },
                            )
                        }
                    }
                    StaggeredReveal(index = 1) {
                        HoroscopeCard(
                            signName = readSign.name,
                            dateLabel = shortDate,
                            reading = reading,
                            onShareStory = { showDayCard = true },
                            onShare = {
                                reading?.let { r ->
                                    shareDraft = com.orbitara.astrology.ui.components.ReadingShareDraft(
                                        title = com.orbitara.astrology.ui.home.today.sentenceCase(r.headline.ifBlank { "${readSign.name} today" }), body = r.text,
                                        name = userProfile.name.substringBefore(' '),
                                        provenance = listOfNotNull(r.why.takeIf { it.isNotBlank() }),
                                        sign = readSign.name,
                                    )
                                }
                            },
                        )
                    }
                    reading?.let { r ->
                        com.orbitara.astrology.ui.components.ShareMomentCard(
                            title = "Did this sound like you?",
                            body = "Let a friend be the judge. Turn today's reading into a story worth replying to.",
                            action = "Make my story card",
                            onClick = {
                                shareDraft = com.orbitara.astrology.ui.components.ReadingShareDraft(
                                    title = com.orbitara.astrology.ui.home.today.sentenceCase(r.headline.ifBlank { "${readSign.name} today" }), body = r.text,
                                    name = userProfile.name.substringBefore(' '),
                                    provenance = listOfNotNull(r.why.takeIf { it.isNotBlank() }),
                                    sign = readSign.name,
                                )
                            },
                            plate = com.orbitara.astrology.ui.components.sky.SkyPlate.forSign(sign.name)
                                ?: com.orbitara.astrology.ui.components.sky.SkyPlate.CYGNUS,
                            modifier = Modifier.padding(top = 24.dp, bottom = 12.dp),
                        )
                    }
                    // A tense sky: one quiet line and a way to put it down, only on days that are.
                    val tension = remember(dateKey) { com.orbitara.astrology.data.SkyTension.today() }
                    if (tension != null) {
                        com.orbitara.astrology.ui.home.today.TodayHairline()
                        Spacer(Modifier.height(18.dp))
                        Text("A tense sky today", style = com.orbitara.astrology.theme.OrbitaraRitual.copy(fontSize = 22.sp), color = colors.ink)
                        Spacer(Modifier.height(4.dp))
                        Text(tension, style = com.orbitara.astrology.ui.home.today.TodayCaption, color = colors.inkSecondary)
                        Text(
                            "Take three quiet minutes in Orba",
                            style = com.orbitara.astrology.ui.home.today.TodayCaption.copy(fontSize = 14.sp),
                            color = colors.gold,
                            modifier = Modifier.heightIn(min = 44.dp).pressable(onClick = onNavigateToVoid).padding(vertical = 10.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                    }

                    // Your person, on the main page rather than in a sub-screen.
                    val person by com.orbitara.astrology.data.partner.YourPerson.current
                    LaunchedEffect(Unit) { com.orbitara.astrology.data.partner.YourPerson.load(context) }
                    com.orbitara.astrology.ui.home.today.TodayHairline()
                    Spacer(Modifier.height(18.dp))
                    com.orbitara.astrology.ui.home.today.TodayEyebrow("Your person")
                    Spacer(Modifier.height(8.dp))
                    val who = person
                    if (who != null) {
                        Text("You and ${who.name}", style = com.orbitara.astrology.theme.OrbitaraRitual.copy(fontSize = 26.sp), color = colors.ink)
                        Spacer(Modifier.height(4.dp))
                        Text("Every love answer reads the two of you together.", style = com.orbitara.astrology.ui.home.today.TodayCaption, color = colors.inkSecondary)
                        Spacer(Modifier.height(14.dp))
                        com.orbitara.astrology.ui.home.today.TodaySecondaryPill(
                            text = "Ask about the two of you",
                            onClick = { ask("How are things between me and ${who.name} right now?") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        Text("Someone on your mind?", style = com.orbitara.astrology.theme.OrbitaraRitual.copy(fontSize = 26.sp), color = colors.ink)
                        Spacer(Modifier.height(4.dp))
                        Text("Add their birthday once. Every love answer then reads the two of you.", style = com.orbitara.astrology.ui.home.today.TodayCaption, color = colors.inkSecondary)
                        Spacer(Modifier.height(14.dp))
                        com.orbitara.astrology.ui.home.today.TodaySecondaryPill(
                            text = "Add your person",
                            onClick = { com.orbitara.astrology.data.partner.YourPerson.openEditor("today") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(Modifier.height(22.dp))

                    com.orbitara.astrology.ui.home.today.AddWidgetLink(
                        kind = com.orbitara.astrology.widget.OrbitaraWidgets.Kind.TODAY,
                        label = "Put today's reading on your home screen",
                        modifier = Modifier.padding(top = 10.dp),
                    )
                    com.orbitara.astrology.ui.home.today.OnRecordStrip(
                        today = today,
                        modifier = Modifier.padding(top = 32.dp),
                        signName = sign.name,
                    )
                    SectionBreak()
                    StaggeredReveal(index = 2) {
                        MoonCard(
                            sky = moonSky,
                            hasLocalHorizon = hasLocalHorizon,
                            onOpenHistory = { showMoonHistory = true },
                            onAskImpact = ask,
                        )
                    }
                    SectionBreak()
                    StaggeredReveal(index = 3) {
                        DailyQuestionCard(
                            questions = questions,
                            onAsk = ask,
                            gender = userProfile.gender,
                            dayOfYear = today.dayOfYear,
                            goal = userProfile.coreFocus,
                        )
                    }
                }
                // Clearance for the floating tab bar.
                Spacer(Modifier.height(140.dp))
            }
        }
        TodayCompactBar(progress = compactProgress, modifier = Modifier.align(Alignment.TopCenter))

        // One offer sheet on a random second to fourth open, only for what this reader does not
        // already have (notifications, Pro, packs, the chart PDF, compatibility, an invite).
        // Today's card as a story: the sign's constellation, the headline, Lean into and Let go of.
        val dayReading = reading
        if (showDayCard && dayReading != null) {
            com.orbitara.astrology.ui.components.ShareStudio(
                title = "Today's card",
                subtitle = "For your story",
                cardType = "daily_card",
                caption = "My day, by the stars. What does yours say? Read yours on Orbitara.",
                renderKey = Triple(readSign.name, dayReading.headline, dateKey),
                onDismiss = { showDayCard = false },
                render = {
                    com.orbitara.astrology.utils.ShareCards.dayCard(
                        context, readSign.name, shortDate,
                        dayReading.headline.ifBlank { "${readSign.name} today" },
                        dayReading.embrace, dayReading.release,
                    )
                },
            )
        }
        com.orbitara.astrology.ui.home.today.OfferHost(signName = sign.name, onNotificationsGranted = {
            com.orbitara.astrology.notifications.DailyNotificationManager.scheduleAllNotifications(context)
            com.orbitara.astrology.notifications.CosmicEventNotificationScheduler.scheduleAllEventNotifications(context)
            kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch { runCatching { com.orbitara.astrology.notifications.DailyLoop.ensurePlanned(context, force = true) } }
        })

        // The streak roadmap, as the old Home opened it: a full-screen sheet from below.
        // It registers its own BackHandler.
        AnimatedVisibility(
            visible = showRoadmap,
            enter = if (motion.reduceMotion) fadeIn(tween(120)) else slideInVertically(tween(360)) { it } + fadeIn(tween(200)),
            exit = if (motion.reduceMotion) fadeOut(tween(90)) else slideOutVertically(tween(280)) { it } + fadeOut(tween(200)),
            modifier = Modifier.fillMaxSize(),
        ) {
            StreakRoadmapScreen(onClose = { showRoadmap = false })
        }
    }

    if (showMoonHistory) {
        com.orbitara.astrology.ui.home.today.MoonHistorySheet(
            latitude = moonLat,
            longitude = moonLon,
            onDismiss = { showMoonHistory = false },
            onAskImpact = { question ->
                showMoonHistory = false
                ask(question)
            },
        )
    }
}

/** Space, a hairline, space: the only thing between sections on Today. */
@Composable
private fun SectionBreak() {
    Spacer(Modifier.height(40.dp))
    TodayHairline()
    Spacer(Modifier.height(32.dp))
}

/**
 * The streak at the top of Today: the flame and the day count from StreakManager, nothing
 * else. Tapping it opens the streak roadmap. When a broken streak can still be restored, the
 * count reads "Restore N" in gold so the offer is visible without an alert.
 */
@Composable
private fun HomeStreakMark(
    current: Int,
    recoverable: Int,
    onClick: () -> Unit,
) {
    val c = rememberTodayColors()
    val canRestore = recoverable > 0
    val label = if (canRestore) "Restore $recoverable" else current.toString()
    val description = when {
        canRestore -> "Restore your $recoverable day streak"
        current == 1 -> "1 day streak. Open your streak"
        else -> "$current day streak. Open your streak"
    }
    Row(
        modifier = Modifier
            .pressable(scaleTo = 0.92f, haptic = HapticFeedbackType.Light, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CosmicStreakFlame(size = 22.dp, isActive = current > 0 || canRestore)
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = TodayBody.copy(
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = if (canRestore) c.gold else c.ink,
        )
    }
}
