package com.orbitara.astrology.ui.home

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material3.TextButton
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
import com.orbitara.astrology.utils.revealOnView
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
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
import com.orbitara.astrology.data.LocalMoonSky
import com.orbitara.astrology.data.PreGeneratedContent
import com.orbitara.astrology.data.RecommendedQuestions
import com.orbitara.astrology.data.StreakManager
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.SkyHorizon
import com.orbitara.astrology.data.TodayMoonPlan
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.partner.YourPerson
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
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
 * notification permission is still requested, and the reader’s signs are pre-warmed.
 */
@Composable
fun HomeScreen(
    userProfile: UserProfile,
    onAskQuestion: () -> Unit,
    onNavigateToVoid: () -> Unit,
    onNavigateToTarot: () -> Unit = {},
    onNavigateToProfile: () -> Unit = {},
    modifier: Modifier = Modifier,
    onContinueAsk: (() -> Unit)? = null,
) {
    val sign = userProfile.zodiacSign
    if (sign == null) {
        MissingBirthDateRecovery(modifier = modifier, onAdd = onNavigateToProfile)
        return
    }

    val context = LocalContext.current
    val colors = rememberTodayColors()
    val motion = LocalMotionPreferences.current
    val streak by StreakManager.streakState.collectAsState()
    var showRoadmap by remember { mutableStateOf(false) }
    var shareDraft by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<com.orbitara.astrology.ui.components.ReadingShareDraft?>(null) }
    shareDraft?.let { com.orbitara.astrology.ui.components.ReadingShareSheet(it, onDismiss = { shareDraft = null }) }
    val dateKey = rememberTodayKey()
    val today = remember(dateKey) { LocalDate.parse(dateKey) }
    val localNow = com.orbitara.astrology.ui.components.rememberMomentClock()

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

    // The reader's Sun, Moon or Rising, all using the same sign/day reading cache.
    val readingSigns = remember(userProfile) {
        com.orbitara.astrology.data.DailyReadingSelection.signs(context, userProfile)
    }
    var readingBasis by remember {
        mutableStateOf(com.orbitara.astrology.data.DailyReadingSelection.load(context))
    }
    val effectiveBasis = readingBasis.takeIf { it in readingSigns }
        ?: com.orbitara.astrology.data.DailyReadingBasis.SUN
    val readSign = readingSigns[effectiveBasis] ?: sign
    val readProfile = remember(userProfile, readSign) { userProfile.copy(zodiacSign = readSign) }
    var showDayCard by androidx.compose.runtime.saveable.rememberSaveable(dateKey, readSign.name) { mutableStateOf(false) }
    // The Moon and Rising readings are fetched as soon as Home opens, not when their tab is
    // tapped, so switching to either shows the reading at once instead of a wait.
    LaunchedEffect(readingSigns, dateKey) {
        readingSigns.values.distinctBy { it.name }.filter { it.name != readSign.name }.forEach { other ->
            launch(Dispatchers.IO) {
                if (DailyHoroscopeRepository.cached(context, other.name, dateKey) == null) {
                    loadDailyReading(context, userProfile.copy(zodiacSign = other), today)
                }
            }
        }
    }

    // ── Today's reading ──
    // Starts from the local cache, so a returning user sees today's reading on the first frame.
    var reading by remember(readSign.name, dateKey) {
        mutableStateOf<CosmicOracleManager.DailyHoroscopeResult?>(
            DailyHoroscopeRepository.cached(context, readSign.name, dateKey)
        )
    }
    LaunchedEffect(readSign.name, dateKey) {
        if (reading == null) {
            val fetched = withTimeoutOrNull(9_000) { loadDailyReading(context, readProfile, today) }
            // Never leave the hero empty: the curated general reading is the last resort, and it
            // is labelled as general on the card.
            reading = fetched
                ?: DailyHoroscopeRepository.cached(context, readSign.name, dateKey)
                ?: PreGeneratedContent.dailyHoroscope(readProfile, today).copy(isGeneralGuidance = true)
        }
        // Tomorrow's shared reading, fetched once now so the card turns over at local midnight
        // with nothing to wait for. Served from cache on every later visit.
        launch(Dispatchers.IO) {
            loadDailyReading(context, readProfile, today.plusDays(1))
        }
    }

    // The day's practical picks always come from the Sun reading, so switching to Moon or Rising
    // changes how the day is read but never what to wear or try. Usually already cached.
    val picksSign = remember(userProfile) { com.orbitara.astrology.data.DailyReadingSelection.picksSign(context, userProfile) ?: sign }
    var picksReading by remember(picksSign.name, dateKey) {
        mutableStateOf(DailyHoroscopeRepository.cached(context, picksSign.name, dateKey))
    }
    LaunchedEffect(picksSign.name, readSign.name, dateKey) {
        if (picksSign.name == readSign.name || picksReading != null) return@LaunchedEffect
        picksReading = withTimeoutOrNull(9_000) {
            loadDailyReading(context, userProfile.copy(zodiacSign = picksSign), today)
        }?.takeUnless { it.isGeneralGuidance }
    }
    val dayPicks = (if (picksSign.name == readSign.name) reading else picksReading)
        ?.takeUnless { it.isGeneralGuidance }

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

    // ── Tonight's Moon ──
    val zone = localNow.zone
    val moonDay = remember(today, zone) { LocalDate.now(zone) }
    var eveningMoon by remember(moonDay, zone) {
        mutableStateOf<Pair<TodayMoonPlan, LocalMoonSky>?>(null)
    }
    var moonHistory by remember(userProfile) {
        mutableStateOf<Pair<TodayMoonPlan, LocalMoonSky>?>(null)
    }
    val moonSky = eveningMoon?.second
    LaunchedEffect(moonDay, zone, context.assets) {
        eveningMoon = withContext(Dispatchers.IO) {
            val horizon = SkyHorizon.catalog(context.assets)[zone.id]
            val plan = TodayMoonPlan(moonDay, zone, horizon)
            runCatching { plan to plan.sky() }.getOrNull()
        }
    }

    // The published reading refers to the current Moon. The standalone card describes the
    // evening, so it can share the current sign's exit time only if both are in the same sign.
    val moonStay = remember(zone, localNow.toEpochSecond() / 60, sign) {
        com.orbitara.astrology.data.SkyToday.moon(localNow.toInstant().toEpochMilli(), zone, sign.name)
    }
    val readingCarriesWindow = moonStay != null && reading?.isGeneralGuidance == false &&
        reading?.why.orEmpty().contains("Moon in ${moonStay.sign}", ignoreCase = true)

    // ── Pull to refresh ──
    var isRefreshing by remember { mutableStateOf(false) }
    LaunchedEffect(isRefreshing, dateKey, readSign, picksSign) {
        if (!isRefreshing) return@LaunchedEffect
        val fresh = withTimeoutOrNull(9_000) { loadDailyReading(context, readProfile, today) }
        if (fresh != null && (!fresh.isGeneralGuidance || reading == null)) reading = fresh
        if (picksSign != readSign && picksReading == null) {
            picksReading = withTimeoutOrNull(9_000) {
                loadDailyReading(context, userProfile.copy(zodiacSign = picksSign), today)
            }?.takeUnless { it.isGeneralGuidance }
        }
        isRefreshing = false
    }

    // ── Today's question ──
    val isPremium = SubscriptionManager.isPremiumUser.value
    // A different set of questions every time Home opens, not only a new order: whenever this
    // page is created (a tab switch recreates it) and whenever the app returns to the
    // foreground, each topic picks a fresh question from its whole pool. It used to pick by the
    // date, so the same eight came back all day.
    var questionShuffle by remember { mutableStateOf(kotlin.random.Random.nextInt(1, 1_000_000)) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        questionShuffle = kotlin.random.Random.nextInt(1, 1_000_000)
    }
    val askedKeys = com.orbitara.astrology.data.AskedQuestions.keys
    val questions = remember(questionShuffle, askedKeys, isPremium, userProfile.gender, userProfile.coreFocus, userProfile.lifeScore, userProfile.birthYear, userProfile.birthMonth, userProfile.birthDay) {
        RecommendedQuestions.forToday(
            dayOfYear = questionShuffle,
            isPremium = isPremium,
            count = 8,
            gender = userProfile.gender,
            goal = userProfile.coreFocus,
            age = com.orbitara.astrology.data.moments.MomentEngine.ageOn(today.year, today.monthValue, today.dayOfMonth, userProfile.birthYear.toIntOrNull(), userProfile.birthMonth, userProfile.birthDay),
            language = com.orbitara.astrology.data.UserManager.getSelectedLanguage(context),
            lifeScore = userProfile.lifeScore,
        )
    }
    val shuffledQuestions = remember(questions, questionShuffle) { questions.shuffled(kotlin.random.Random(questionShuffle)) }
    val ask: (String) -> Unit = { question ->
        if (question.isNotBlank()) SubscriptionManager.prefillQuestion.value = question.take(300)
        onAskQuestion()
    }

    // ── Header ──
    val firstName = remember(userProfile.name) {
        userProfile.name.split(" ").firstOrNull()?.takeIf { it.isNotBlank() }
    }
    val salutation = when (localNow.hour) {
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
    val moonTarget = remember { BringIntoViewRequester() }
    var moonPlaced by remember { mutableStateOf(false) }
    val moonLink by com.orbitara.astrology.data.DeepLinkRouter.openMoon
    LaunchedEffect(moonLink, moonPlaced) {
        if (moonLink && moonPlaced) {
            moonTarget.bringIntoView()
            com.orbitara.astrology.data.DeepLinkRouter.openMoon.value = false
        }
    }
    com.orbitara.astrology.ui.main.OnTabReselected(com.orbitara.astrology.ui.main.MainDestination.Home) { scroll.animateScrollTo(0) }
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
                // On tablets and unfolded phones the page keeps a reading width, centred.
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(20.dp))
                StaggeredReveal(index = 0) {
                  Box(Modifier.widthIn(max = TodayPageMaxWidth).fillMaxWidth()) {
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
                        streak = {
                            HomeStreakMark(
                                current = streak.currentStreak,
                                recoverable = streak.recoverableStreak,
                                onClick = { showRoadmap = true },
                            )
                        },
                        isPro = isPremium,
                    )
                  }
                }
                Spacer(Modifier.height(24.dp))
                // One continuous page, not a stack of boxes: each section is open type on the
                // canvas, separated by a hairline and generous space.
                Column(
                    modifier = Modifier.widthIn(max = TodayPageMaxWidth).fillMaxWidth().padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.Top,
                ) {
                    // Control Center announcement; renders nothing when there is none.
                    ControlCenterAnnouncement(modifier = Modifier.padding(bottom = 28.dp))
                    // Your person, on the main page rather than in a sub-screen: straight under the
                    // reading for a reader who came for love and has not added anyone yet, otherwise
                    // further down the page.
                    val person by com.orbitara.astrology.data.partner.YourPerson.current
                    LaunchedEffect(Unit) { com.orbitara.astrology.data.partner.YourPerson.load(context) }
                    val personFirst = person == null &&
                        com.orbitara.astrology.data.ReaderFocus.primary(userProfile.coreFocus) == com.orbitara.astrology.data.ReaderFocus.Topic.Love
                    val personCard: @Composable () -> Unit = {
                        Spacer(Modifier.height(24.dp))
                        com.orbitara.astrology.ui.home.today.YourPersonCard(
                            yourSign = sign.name,
                            yourName = firstName,
                            person = person,
                            onAsk = { saved: YourPerson.Person ->
                                if (YourPerson.prepareAskDraft(saved)) onAskQuestion()
                            },
                            onAdd = { com.orbitara.astrology.data.partner.YourPerson.openEditor("today") },
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    com.orbitara.astrology.ui.home.today.ReadingSignChoice(
                        selected = effectiveBasis,
                        available = readingSigns.keys,
                        onSelect = { basis ->
                            readingBasis = basis
                            com.orbitara.astrology.data.DailyReadingSelection.save(context, basis)
                        },
                        modifier = Modifier.padding(bottom = 22.dp),
                    )
                    val noticeNow by androidx.compose.runtime.produceState<Pair<com.orbitara.astrology.data.SkyNotices.Notice, Boolean>?>(null, userProfile, today) {
                        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                            val sky = com.orbitara.astrology.data.YourSkyToday
                            val rising = sky.rising(context, userProfile)
                            if (rising != null) sky.notice(rising, today)?.let { it to false }
                            else sky.solarNotice(sign.name, today)?.let { it to true }
                        }
                    }
                    val askOwner = com.orbitara.astrology.data.AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous }?.uid
                    val askWhy: (() -> Unit)? = noticeNow?.let { (n, _) ->
                        askOwner?.let { owner ->
                            {
                                com.orbitara.astrology.data.AskDraftHandoff.offer(owner, n.ask)
                                onAskQuestion()
                            }
                        }
                    }
                    StaggeredReveal(index = 1) {
                        HoroscopeCard(
                            personal = noticeNow?.let { (n, solar) -> com.orbitara.astrology.data.YourSkyToday.paragraph(n, firstName, today, solar) },
                            onAskWhy = askWhy,
                            signName = readSign.name,
                            basis = effectiveBasis,
                            dateLabel = shortDate,
                            date = today,
                            reading = reading,
                            picksFrom = dayPicks,
                            moonWindow = moonStay?.takeIf { readingCarriesWindow }?.let(::moonWindowLine),
                            onShareStory = if (dayPicks != null) ({ showDayCard = true }) else null,
                            onShare = {
                                reading?.let { r ->
                                    shareDraft = com.orbitara.astrology.ui.components.ReadingShareDraft(
                                        title = r.headline.ifBlank { "${readSign.name} today" }, body = r.text,
                                        name = userProfile.name.substringBefore(' '),
                                        provenance = listOfNotNull(r.why.takeIf { it.isNotBlank() }),
                                        sign = readSign.name,
                                    )
                                }
                            },
                        )
                    }
                    if (reading?.isGeneralGuidance == true || (reading != null && dayPicks == null)) {
                        TextButton(onClick = { isRefreshing = true }, enabled = !isRefreshing) {
                            Text(
                                when {
                                    isRefreshing -> "Checking for today’s forecast…"
                                    reading?.isGeneralGuidance == true -> "Check for today’s forecast"
                                    else -> "Check for your daily picks"
                                },
                                color = colors.gold,
                            )
                        }
                    }
                    if (onContinueAsk != null) {
                        TextButton(onClick = onContinueAsk) {
                            Text("Continue in Ask", color = colors.gold)
                        }
                    }
                    if (personFirst) personCard()
                    // A tense sky: one quiet line and a way to put it down, only on days that are.
                    val tension = remember(dateKey) { com.orbitara.astrology.data.SkyTension.today() }
                    if (tension != null) {
                        Spacer(Modifier.height(28.dp))
                        com.orbitara.astrology.ui.home.today.TodayHairline()
                        Spacer(Modifier.height(18.dp))
                        Text("A tense sky today", style = com.orbitara.astrology.theme.OrbitaraRitual.copy(fontSize = 21.sp), color = colors.ink)
                        Spacer(Modifier.height(4.dp))
                        Text(tension, style = com.orbitara.astrology.ui.home.today.TodayCaption, color = colors.inkSecondary)
                        Text(
                            "Take three quiet minutes in Orba",
                            style = com.orbitara.astrology.ui.home.today.TodayCaption.copy(fontSize = 15.sp),
                            color = colors.gold,
                            modifier = Modifier.heightIn(min = 44.dp).pressable(onClick = onNavigateToVoid).padding(vertical = 10.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                    }

                    // Where to go next, straight under the reading: the week, the chart, a match,
                    // the sky. The quieter things (record, widget, method) close the page instead.
                    SectionBreak()
                    // The season of life this is: Saturn and Jupiter in the reader's chart, with
                    // their real dates. Changes every year or two; the thing readers come back to check.
                    com.orbitara.astrology.ui.home.today.YourChapters(
                        profile = userProfile,
                        onAsk = ask,
                        modifier = Modifier.revealOnView(),
                    )
                    SectionBreak()
                    com.orbitara.astrology.ui.home.today.TodayContents(
                        isPro = isPremium,
                    )
                    SectionBreak()
                    // Below the fold, sections arrive as the thumb brings them up, not while
                    // the page is still opening above them.
                    MoonCard(
                        sky = moonSky,
                        modifier = Modifier.bringIntoViewRequester(moonTarget)
                            .onGloballyPositioned { moonPlaced = true }
                            .revealOnView(),
                        onOpenHistory = { moonHistory = eveningMoon },
                        onAskImpact = ask,
                        // Said once on the page: here, unless the reading above already carries it.
                        stay = moonStay.takeUnless { readingCarriesWindow },
                    )
                    SectionBreak()
                    DailyQuestionCard(
                        questions = shuffledQuestions,
                        onAsk = ask,
                        modifier = Modifier.revealOnView(),
                    )
                    if (!personFirst) personCard()
                    com.orbitara.astrology.ui.home.today.OnRecordStrip(
                        today = today,
                        modifier = Modifier.padding(top = 32.dp),
                        signName = sign.name,
                    )
                    Spacer(Modifier.height(32.dp))
                    TodayHairline()
                    com.orbitara.astrology.ui.home.today.AddWidgetLink(
                        kind = com.orbitara.astrology.widget.OrbitaraWidgets.Kind.TODAY,
                        label = "Put today's reading on your home screen",
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    com.orbitara.astrology.ui.components.ObservatorySignature(
                        calculation = com.orbitara.astrology.data.NatalChartCache.get(userProfile)?.calculation,
                    )
                    // The page closes like a printed one instead of running out into blank canvas.
                    Spacer(Modifier.height(64.dp))
                    Box(Modifier.revealOnView()) {
                        com.orbitara.astrology.ui.home.today.TodayColophon(
                            firstName = firstName.orEmpty(),
                            moonAgeDays = moonSky?.ageDays,
                        )
                    }
                }
                // Clearance for the floating tab bar.
                Spacer(Modifier.height(com.orbitara.astrology.ui.main.mainDockClearance()))
            }
        }
        TodayCompactBar(progress = compactProgress, modifier = Modifier.align(Alignment.TopCenter))

        // Today's card as a story: the sign's constellation, the headline, Lean into and Let go of.
        val dayReading = reading
        val storyPicks = dayPicks
        if (showDayCard && dayReading?.isGeneralGuidance == false && storyPicks != null) {
            com.orbitara.astrology.ui.components.ShareStudio(
                title = "Today's card",
                subtitle = "For your story",
                cardType = "daily_card",
                caption = "${dayReading.headline} — ${readSign.name}, $shortDate. Orbitara.",
                renderKey = Triple(readSign.name, dayReading to dayPicks, dateKey),
                onDismiss = { showDayCard = false },
                render = {
                    com.orbitara.astrology.utils.ShareCards.dayCard(
                        context, readSign.name, shortDate,
                        dayReading.headline.ifBlank { "${readSign.name} today" },
                        storyPicks.embrace, storyPicks.release,
                        colour = storyPicks.luckyColor,
                        why = dayReading.why,
                        focus = dayReading.focus,
                        date = today,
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

    moonHistory?.let { (plan, tonight) ->
        com.orbitara.astrology.ui.home.today.MoonNightsPage(
            plan = plan,
            tonight = tonight,
            onDismiss = { moonHistory = null },
            onAskImpact = { question ->
                moonHistory = null
                ask(question)
            },
        )
    }
}

/** "In Virgo until 4:12 PM tomorrow, then Libra." */
private fun moonWindowLine(stay: com.orbitara.astrology.data.SkyToday.MoonStay): String =
    "In ${stay.sign} ${com.orbitara.astrology.data.SkyToday.untilPhrase(stay.leaves)}, then ${stay.nextSign}."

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

/** The reading width plus Today's gutters, so lines stay readable on tablets. */
private val TodayPageMaxWidth = com.orbitara.astrology.theme.ReadingLayout.MaxWidth + 48.dp


private suspend fun loadDailyReading(
    context: android.content.Context,
    profile: UserProfile,
    date: LocalDate,
): CosmicOracleManager.DailyHoroscopeResult? = try {
    DailyHoroscopeRepository.reading(context, profile, date)
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    null
}
