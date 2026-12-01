package com.orbitara.astrology.ui.explore

import androidx.compose.foundation.background
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.AccountScopedData
import com.orbitara.astrology.data.AuthManager
import com.orbitara.astrology.data.LocalNatalChart
import com.orbitara.astrology.data.PaywallContext
import com.orbitara.astrology.data.SkyAhead
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.WeeklyMoonPlan
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.ui.components.OrbitaraIcons
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.home.today.TodayReading
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.data.GeoLocationProvider
import com.orbitara.astrology.data.parseBirthTimeTo24Hour
import com.orbitara.astrology.utils.rememberTodayKey
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone

/**
 * "Your sky ahead", "Your week" and the Moon ritual (iOS: SkyAheadViews.swift), from the shared
 * [SkyAhead]. Houses are whole-sign from the sidereal rising sign, as in Ask.
 */

/** The reader's sidereal rising sign 0–11, or null when the birth time or place is unknown. */
suspend fun risingSignOf(profile: UserProfile): Int? = withContext(Dispatchers.Default) {
    val time = parseBirthTimeTo24Hour(profile.birthTime) ?: return@withContext null
    val year = profile.birthYear.toIntOrNull() ?: return@withContext null
    if (profile.birthPlace.isBlank()) return@withContext null
    val date = runCatching { LocalDate.of(year, profile.birthMonth, profile.birthDay) }.getOrNull() ?: return@withContext null
    val fromEphemeris = runCatching { com.orbitara.astrology.data.getNatalChartData(profile) }.getOrNull()
        ?.getPlanet("Ascendant")?.longitude?.takeIf { it != 0.0 && it.isFinite() }
    val ascendant = fromEphemeris ?: run {
        val at = LocalDateTime.of(date, runCatching { LocalTime.parse(time) }.getOrNull() ?: return@withContext null)
        val geo = runCatching { GeoLocationProvider.getCoordinates(profile.birthPlace, at) }.getOrNull() ?: return@withContext null
        val offset = runCatching { ZoneOffset.of(geo.timezoneOffset) }.getOrNull() ?: return@withContext null
        LocalNatalChart.cast(date, time, offset, geo.latitude, geo.longitude)
            ?.getPlanet("Ascendant")?.longitude?.takeIf { it.isFinite() }
    } ?: return@withContext null
    (kotlin.math.floor((((ascendant % 360.0) + 360.0) % 360.0) / 30.0).toInt()).coerceIn(0, 11)
}

private val dayFormat = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US)
private val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)

private fun javaDate(item: SkyAhead.Item): LocalDate = LocalDate.parse(item.on.toString())

private val HeroStyle = TextStyle(fontFamily = OrbitaraSerifFamily, fontWeight = FontWeight.Normal, fontSize = 34.sp, lineHeight = 40.sp)
private val TitleStyle = TextStyle(fontFamily = OrbitaraSerifFamily, fontWeight = FontWeight.Normal, fontSize = 21.sp, lineHeight = 30.sp)
private val RitualStyle = TextStyle(fontFamily = OrbitaraSerifFamily, fontWeight = FontWeight.Medium, fontSize = 21.sp, lineHeight = 30.sp, fontStyle = FontStyle.Italic)

/** The frame every page here shares: canvas, close button, scrolling column. */
@Composable
private fun SkyPage(onBack: () -> Unit, content: @Composable () -> Unit) {
    val c = rememberTodayColors()
    Box(
        Modifier
            .fillMaxSize()
            .background(OrbitaraTheme.colors.canvas)
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
        ) {
            IconButton(onClick = onBack, modifier = Modifier.offset(x = (-12).dp).padding(top = 4.dp)) {
                Icon(OrbitaraIcons.Close, contentDescription = "Close", tint = c.inkSecondary, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.height(8.dp))
            content()
            Spacer(Modifier.height(56.dp))
        }
    }
}

@Composable
private fun BirthTimeNote() {
    val c = rememberTodayColors()
    Text(
        "Add your birth time and place in Profile, and each date will name the part of your life it touches.",
        style = TodayBody.copy(fontSize = 14.sp, lineHeight = 20.sp),
        color = c.inkSecondary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 18.dp)
            .border(0.8.dp, c.hairline, RoundedCornerShape(14.dp))
            .padding(14.dp),
    )
}

@Composable
private fun ProContinuation(title: String, line: String, feature: String) {
    val c = rememberTodayColors()
    val epoch = remember { AccountScopedData.epoch.intValue }
    Column(Modifier.padding(top = 8.dp)) {
        TodayHairline()
        Text(title, style = TitleStyle, color = c.ink, modifier = Modifier.padding(top = 18.dp))
        Text(line, style = TodayBody, color = c.inkSecondary, modifier = Modifier.padding(top = 8.dp))
        TodayPrimaryPill("Open with Pro", onClick = {
            if (AccountScopedData.epoch.intValue == epoch) SubscriptionManager.showPaywall(PaywallContext.FeatureGate(feature))
        }, modifier = Modifier.fillMaxWidth().padding(top = 16.dp))
    }
}

@Composable
private fun AheadRow(item: SkyAhead.Item, onAsk: (String) -> Unit) {
    val c = rememberTodayColors()
    Column(Modifier.fillMaxWidth().padding(vertical = 18.dp)) {
        TodayEyebrow(javaDate(item).format(dayFormat))
        Text(item.title, style = TitleStyle, color = c.ink, modifier = Modifier.padding(top = 6.dp))
        Text(item.body, style = TodayBody, color = c.inkSecondary, modifier = Modifier.padding(top = 6.dp))
        Text(
            "Ask about this",
            style = TodayBody.copy(fontWeight = FontWeight.SemiBold, textDecoration = TextDecoration.Underline),
            color = c.ink,
            modifier = Modifier.padding(top = 8.dp).clickable { onAsk("What will ${item.title.lowercase(Locale.US)} mean for me?") },
        )
    }
}

/** "Your sky ahead" (Pro past the first two dates). */
@Composable
fun SkyAheadScreen(profile: UserProfile, onBack: () -> Unit, onAsk: (String) -> Unit) {
    val c = rememberTodayColors()
    val isPro by SubscriptionManager.isPremiumUser
    var items by remember { mutableStateOf<List<SkyAhead.Item>>(emptyList()) }
    var rising by remember { mutableIntStateOf(-2) }
    LaunchedEffect(profile) {
        val sign = risingSignOf(profile)
        items = withContext(Dispatchers.Default) { SkyAhead.ahead(sign, System.currentTimeMillis()) }
        rising = sign ?: -1
    }
    SkyPage(onBack) {
        TodayEyebrow("Your sky ahead")
        Text("What’s coming\nfor you", style = HeroStyle, color = c.ink, modifier = Modifier.padding(top = 10.dp))
        Text(
            "The planets that matter most, moving through your chart. Each one changes a part of your life for weeks, months or years.",
            style = TodayBody, color = c.inkSecondary, modifier = Modifier.padding(top = 12.dp),
        )
        if (rising == -1) BirthTimeNote()
        val shown = if (isPro) items else items.take(2)
        shown.forEachIndexed { index, item ->
            val month = javaDate(item).format(monthFormat)
            if (index == 0 || month != javaDate(shown[index - 1]).format(monthFormat)) {
                Text(month, style = RitualStyle, color = c.ink, modifier = Modifier.padding(top = 26.dp, bottom = 8.dp))
            }
            TodayHairline()
            AheadRow(item, onAsk)
        }
        if (!isPro && items.size > 2) {
            ProContinuation("${items.size - 2} more dates ahead",
                "See every change in your chart for the next two years, and ask about any of them.", "Your sky ahead")
        }
        Text("Dates from the planets’ real positions, in your whole-sign houses.", style = TodayBody.copy(fontSize = 13.sp),
            color = c.inkMuted, modifier = Modifier.padding(top = 36.dp))
    }
}

private data class YourWeekReading(val week: SkyAhead.Week, val rising: Int?, val days: List<WeeklyMoonPlan.Day>) {
    val journalPrompt: String
        get() = if (week.items.isNotEmpty()) week.prompt
        else days.lastOrNull()?.house?.let { SkyAhead.HOUSE_PROMPTS[it - 1] }
            ?: "What would I like to make time for over the next seven days?"
}

/** Pro includes the full Moon calendar and this week's journal prompt. */
@Composable
fun YourWeekScreen(
    profile: UserProfile,
    onBack: () -> Unit,
    onPractice: (String) -> Unit,
    onWrite: (String) -> Unit,
    onAsk: (String) -> Unit,
) {
    val c = rememberTodayColors()
    val isPro by SubscriptionManager.isPremiumUser
    val today = rememberTodayKey()
    val epoch = AccountScopedData.epoch.intValue
    val canAsk = AuthManager.getCurrentUser()?.isAnonymous == false
    val plan = WeeklyMoonPlan(LocalDate.parse(today), ZoneId.systemDefault())
    var reading by remember(profile, plan, epoch) { mutableStateOf<YourWeekReading?>(null) }
    LaunchedEffect(profile, plan, epoch) {
        val sign = risingSignOf(profile)
        reading = withContext(Dispatchers.Default) {
            val start = plan.start.atStartOfDay(plan.zone).toInstant().toEpochMilli()
            val week = SkyAhead.week(sign, start, TimeZone.of(plan.zone.id))
            YourWeekReading(week, sign, plan.days(sign))
        }
    }
    SkyPage(onBack) {
        TodayEyebrow("Your week")
        val loaded = reading ?: return@SkyPage
        val w = loaded.week
        val headline = if (w.items.isEmpty() && loaded.days.isNotEmpty()) "The Moon through your week" else w.headline
        Text(headline, style = HeroStyle, color = c.ink, modifier = Modifier.padding(top = 10.dp))
        if (loaded.rising == null) BirthTimeNote()
        Spacer(Modifier.height(20.dp))
        val lead = w.items.indexOfFirst { it.title == w.headline }.coerceAtLeast(0)
        (if (isPro) w.lines else w.lines.drop(lead).take(1)).forEach { line ->
            TodayHairline()
            Text(line, style = TodayReading, color = c.ink, modifier = Modifier.padding(vertical = 16.dp))
        }
        val periods = plan.periods(loaded.days)
        if (periods.isNotEmpty()) {
            WeeklyMoonRows(periods, isPro = isPro, canAsk = canAsk) { period ->
                if (epoch == AccountScopedData.epoch.intValue) onAsk(plan.periodQuestion(period))
            }
        }
        if (canAsk) androidx.compose.material3.TextButton(onClick = {
            if (epoch == AccountScopedData.epoch.intValue) onAsk(plan.weekQuestion(w.headline.takeIf { w.items.isNotEmpty() }))
        }) {
            Text("Ask about this week", style = TodayBody, color = c.gold)
        }
        TodayHairline()
        TodayEyebrow("This week’s practice", modifier = Modifier.padding(top = 22.dp))
        Text(w.practice, style = TodayBody, color = c.ink, modifier = Modifier.padding(top = 8.dp))
        TodayPrimaryPill("Begin", onClick = { onPractice(w.practicePage) }, modifier = Modifier.padding(top = 14.dp))
        if (isPro) {
            TodayEyebrow("A question to write about", modifier = Modifier.padding(top = 30.dp))
            Text(loaded.journalPrompt, style = RitualStyle, color = c.ink, modifier = Modifier.padding(top = 8.dp))
            Text("Write about it", style = TodayBody.copy(fontWeight = FontWeight.SemiBold, textDecoration = TextDecoration.Underline),
                color = c.ink, modifier = Modifier.padding(top = 12.dp).clickable { onWrite(loaded.journalPrompt) })
        } else {
            Spacer(Modifier.height(22.dp))
            ProContinuation("The rest of your week",
                "See all seven days, ask about the dates that matter to you, and get a journal prompt for your week.", "Your week")
        }
    }
}

private val weekDayFormat: DateTimeFormatter
    get() = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())

/**
 * The week, day by day, as the Moon moves: each stretch its dates, its sign and house, what the
 * days are like, what they suit and what to go easy on. Free readers see the first stretch in
 * full and the rest of the week's dates and signs, the detail of each behind Pro.
 */
@Composable
private fun WeeklyMoonRows(periods: List<WeeklyMoonPlan.Period>, isPro: Boolean, canAsk: Boolean, onAsk: (WeeklyMoonPlan.Period) -> Unit) {
    val c = rememberTodayColors()
    Spacer(Modifier.height(12.dp))
    TodayEyebrow("The Moon day by day")
    val dates = weekDayFormat
    val runIn = TodayBody.copy(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
    periods.forEachIndexed { index, period ->
        val day = period.first
        val date = dates.format(day.date)
        val label = if (day == period.last) date else "$date to ${dates.format(period.last.date)}"
        val open = isPro || index == 0
        val moon = SkyAhead.MOON_DAYS.getOrNull(day.sign)
        TodayHairline()
        val action = when {
            !open -> Modifier.clickable(role = Role.Button, onClickLabel = "Open with Pro") {
                SubscriptionManager.showPaywall(PaywallContext.FeatureGate("Your week"))
            }
            canAsk -> Modifier.clickable(role = Role.Button, onClickLabel = "Open a draft in Ask") { onAsk(period) }
            else -> Modifier
        }
        Row(Modifier.fillMaxWidth().then(action).heightIn(min = 48.dp).padding(vertical = 14.dp),
            verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(label, style = TodayBody, color = c.gold)
                Text("Moon in ${SkyAhead.SIGNS[day.sign]}", style = TitleStyle, color = c.ink)
                if (open) {
                    day.house?.let { house ->
                        Text("Your ${SkyAhead.ordinal(house)} house: ${SkyAhead.HOUSE_THEMES[house - 1]}.", style = TodayBody, color = c.inkSecondary)
                    }
                    if (moon != null) {
                        Text("${if (day == period.last) "A" else "Days that are"} ${moon.mood}.", style = TodayReading, color = c.ink, modifier = Modifier.padding(top = 4.dp))
                        Text(androidx.compose.ui.text.buildAnnotatedString {
                            withStyle(runIn.toSpanStyle().copy(color = c.gold)) { append("Good for  ") }
                            append(moon.goodFor)
                        }, style = TodayBody, color = c.ink, modifier = Modifier.padding(top = 2.dp))
                        Text(androidx.compose.ui.text.buildAnnotatedString {
                            withStyle(runIn.toSpanStyle().copy(color = c.gold)) { append("Go easy on  ") }
                            append(moon.goEasyOn)
                        }, style = TodayBody, color = c.ink)
                    }
                } else {
                    Text("See what these days hold with Pro", style = TodayBody.copy(fontWeight = FontWeight.SemiBold), color = c.gold, modifier = Modifier.padding(top = 2.dp))
                }
            }
            if (open && canAsk) Icon(OrbitaraIcons.ChevronRight, contentDescription = null, tint = c.gold, modifier = Modifier.size(16.dp).padding(top = 4.dp))
            if (!open) Text("PRO", style = TodayBody.copy(fontSize = 12.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.SemiBold), color = c.gold)
        }
    }
    Spacer(Modifier.height(8.dp))
}

/** The next New or Full Moon and its ritual (Pro past the first step). */
@Composable
fun MoonRitualScreen(profile: UserProfile, onBack: () -> Unit, onPractice: (String) -> Unit, onWrite: (String) -> Unit) {
    val c = rememberTodayColors()
    val isPro by SubscriptionManager.isPremiumUser
    var ritual by remember { mutableStateOf<SkyAhead.Ritual?>(null) }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(profile) {
        val sign = risingSignOf(profile)
        ritual = withContext(Dispatchers.Default) { SkyAhead.nextRitual(sign, System.currentTimeMillis()) }
        loaded = true
    }
    SkyPage(onBack) {
        val r = ritual
        if (r == null) {
            if (loaded) Text("The next Moon could not be found. Please try again later.", style = TodayBody, color = c.inkSecondary)
            return@SkyPage
        }
        val item = r.item
        val isNew = item.kind == SkyAhead.Kind.NEW_MOON
        TodayEyebrow(javaDate(item).format(dayFormat))
        Text(item.title, style = HeroStyle, color = c.ink, modifier = Modifier.padding(top = 10.dp))
        Text(item.body, style = TodayReading, color = c.ink, modifier = Modifier.padding(top = 14.dp))
        if (item.needsBirthTime) BirthTimeNote()
        TodayEyebrow("The ritual", modifier = Modifier.padding(top = 30.dp, bottom = 10.dp))
        (if (isPro) r.steps else r.steps.take(1)).forEachIndexed { index, step ->
            TodayHairline()
            Row(Modifier.padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
                Text("${index + 1}", style = RitualStyle, color = c.gold)
                Text(step, style = TodayBody, color = c.ink)
            }
        }
        TodayPrimaryPill(if (isNew) "Begin the meditation" else "Play a calm sound", onClick = { onPractice(r.practicePage) },
            modifier = Modifier.padding(top = 16.dp))
        if (isPro) {
            Text(if (isNew) "Write your intention" else "Write what you’re letting go",
                style = TodayBody.copy(fontWeight = FontWeight.SemiBold, textDecoration = TextDecoration.Underline),
                color = c.ink, modifier = Modifier.padding(top = 14.dp).clickable { onWrite(item.prompt) })
        } else {
            Spacer(Modifier.height(22.dp))
            ProContinuation("The full ritual", "All three steps for every New and Full Moon, written for your chart.", "Moon ritual")
        }
        Text("A New Moon and a Full Moon every month.", style = TodayBody.copy(fontSize = 13.sp), color = c.inkMuted, modifier = Modifier.padding(top = 36.dp))
    }
}

/** Three ways into the reader's own sky, on Explore (iOS: YourSkySection). */
@Composable
fun YourSkySection(onOpen: (String) -> Unit) {
    val c = rememberTodayColors()
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Text("Your sky", style = TitleStyle.copy(fontSize = 22.sp, lineHeight = 28.sp), color = c.ink)
        Spacer(Modifier.height(14.dp))
        listOf(
            Triple("week", "Your week", "What the next seven days bring, one practice and one question"),
            Triple("skyAhead", "Your sky ahead", "The next two years of planets moving through your chart"),
            Triple("moonRitual", "Moon ritual", "The next New or Full Moon in your chart, and what to do with it"),
        ).forEachIndexed { index, (id, title, line) ->
            if (index > 0) TodayHairline()
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable { onOpen(id) }
                    .padding(vertical = 16.dp)
            ) {
                // The name alone; what it holds is read to screen readers.
                Text(title, style = TitleStyle, color = c.ink, modifier = Modifier.semantics { contentDescription = "$title. $line" })
            }
        }
    }
}
