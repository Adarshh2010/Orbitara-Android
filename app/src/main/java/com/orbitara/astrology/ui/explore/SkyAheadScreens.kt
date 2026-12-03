package com.orbitara.astrology.ui.explore

import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.home.today.TodayCaption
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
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

private val HeroStyle = TextStyle(fontFamily = OrbitaraSerifFamily, fontWeight = FontWeight.Normal, fontSize = 30.sp, lineHeight = 40.sp, lineBreak = androidx.compose.ui.text.style.LineBreak.Heading)
private val TitleStyle = TextStyle(fontFamily = OrbitaraSerifFamily, fontWeight = FontWeight.Normal, fontSize = 21.sp, lineHeight = 30.sp)
private val RitualStyle = TextStyle(fontFamily = OrbitaraSerifFamily, fontWeight = FontWeight.Medium, fontSize = 21.sp, lineHeight = 30.sp, fontStyle = FontStyle.Italic)

/** The frame every page here shares: canvas, close button, scrolling column. */
@Composable
private fun SkyPage(onBack: () -> Unit, photo: String? = null, content: @Composable () -> Unit) {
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
            if (photo != null) com.orbitara.astrology.ui.components.SkyPhoto(photo, Modifier.padding(bottom = 18.dp))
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
        style = TodayBody.copy(fontSize = 13.sp, lineHeight = 20.sp),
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                TodayEyebrow(javaDate(item).format(dayFormat))
                Text(item.title, style = TitleStyle, color = c.ink, modifier = Modifier.padding(top = 6.dp))
            }
            val body = item.planet.lowercase()
            if (item.kind != SkyAhead.Kind.NEW_MOON && com.orbitara.astrology.ui.components.hasSkyBody(body)) {
                val angle = when (item.kind) {
                    SkyAhead.Kind.FULL_MOON -> 180f
                    else -> null
                }
                com.orbitara.astrology.ui.components.SkyThumb(
                    body, 40.dp, Modifier.padding(start = 20.dp, end = 8.dp), moonAngle = angle,
                )
            }
        }
        Text(item.body, style = TodayBody, color = c.inkSecondary, modifier = Modifier.padding(top = 6.dp))
        Text(
            "Ask about this",
            style = TodayCaption.copy(fontSize = 15.sp),
            color = c.gold,
            modifier = Modifier.heightIn(min = 44.dp).pressable(role = androidx.compose.ui.semantics.Role.Button) { onAsk("What will ${item.title.lowercase(Locale.US)} mean for me?") }.padding(vertical = 12.dp))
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
    SkyPage(onBack, photo = "cliffs") {
        TodayEyebrow("Your sky ahead")
        Text("What’s coming\nfor you", style = HeroStyle, color = c.ink, modifier = Modifier.padding(top = 10.dp))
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
    SkyPage(onBack, photo = "earthset") {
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
        if (loaded.days.isNotEmpty()) {
            WeekDays(
                days = loaded.days,
                events = w.items,
                profile = profile,
                zone = plan.zone,
                isPro = isPro,
                canAsk = canAsk,
                onAsk = { day -> if (epoch == AccountScopedData.epoch.intValue) onAsk(plan.dayQuestion(day)) },
            )
        }
        if (canAsk) androidx.compose.material3.TextButton(onClick = {
            if (epoch == AccountScopedData.epoch.intValue) onAsk(plan.weekQuestion(w.headline.takeIf { w.items.isNotEmpty() }))
        }) {
            Text("Ask about this week", style = TodayBody, color = c.gold)
        }
        Spacer(Modifier.height(24.dp))
        TodayHairline()
        TodayEyebrow("This week’s practice", modifier = Modifier.padding(top = 22.dp))
        Text(w.practice, style = TodayBody, color = c.ink, modifier = Modifier.padding(top = 8.dp))
        TodayPrimaryPill("Begin", onClick = { onPractice(w.practicePage) }, modifier = Modifier.padding(top = 14.dp))
        if (isPro) {
            TodayEyebrow("A question to write about", modifier = Modifier.padding(top = 30.dp))
            Text(loaded.journalPrompt, style = RitualStyle, color = c.ink, modifier = Modifier.padding(top = 8.dp))
            Text("Write about it", style = TodayCaption.copy(fontSize = 15.sp),
                color = c.gold,
                modifier = Modifier.heightIn(min = 44.dp).pressable(role = androidx.compose.ui.semantics.Role.Button) { onWrite(loaded.journalPrompt) }.padding(vertical = 12.dp))
        } else {
            Spacer(Modifier.height(22.dp))
            ProContinuation("The rest of your week",
                "See every day in detail, ask about the dates that matter to you, and get a journal prompt for your week.", "Your week")
        }
        YearAheadInvite()
    }
}

/** The close of Your week: the year ahead, as the report it is (bought once). */
@Composable
internal fun YearAheadInvite() {
    val c = rememberTodayColors()
    val enabled = com.orbitara.astrology.data.RemoteAppConfig.isEnabled("forecast2027") || SubscriptionManager.hasForecast2027Access
    if (!enabled) return
    val owned = SubscriptionManager.hasForecast2027Access
    Column(Modifier.padding(top = 40.dp)) {
        TodayHairline()
        TodayEyebrow("The year ahead", modifier = Modifier.padding(top = 22.dp))
        Text("Your 2027, month by month", style = TitleStyle, color = c.ink, modifier = Modifier.padding(top = 8.dp))
        Text(
            "Know which months to push, which to rest, and the dates that matter most to your own chart. Love, work and money, in a book you keep.",
            style = TodayBody, color = c.inkSecondary, modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            if (owned) "Open your 2027" else "See your 2027",
            style = TodayBody.copy(fontWeight = FontWeight.SemiBold),
            color = c.gold,
            modifier = Modifier.padding(top = 4.dp).heightIn(min = 48.dp)
                .clickable(role = Role.Button) { SubscriptionManager.showForecast2027Paywall.value = true }
                .padding(vertical = 14.dp),
        )
    }
}

/**
 * The week as a strip of seven days the thumb slides along, and the chosen day in full: the
 * Moon's sign and the part of the reader's life it lights, its phase, any change in the sky that
 * day and what the day is good for. Free readers see today in full; the other days are Pro.
 */
@Composable
internal fun WeekDays(
    days: List<WeeklyMoonPlan.Day>,
    events: List<SkyAhead.Item>,
    profile: UserProfile,
    zone: ZoneId,
    isPro: Boolean,
    canAsk: Boolean,
    onAsk: (WeeklyMoonPlan.Day) -> Unit,
) {
    val c = rememberTodayColors()
    var selected by remember(days) { mutableIntStateOf(0) }
    val phases = remember(days, zone) {
        days.map { day ->
            com.orbitara.astrology.data.LocalMoon.at(
                profile.latitude ?: 0.0, profile.longitude ?: 0.0, zone,
                day.date.atTime(12, 0).atZone(zone).toInstant(),
            )
        }
    }
    Spacer(Modifier.height(12.dp))
    TodayEyebrow("Day by day")
    Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        days.forEachIndexed { i, day ->
            val chosen = i == selected
            val open = isPro || i == 0
            Column(
                Modifier.weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (chosen) c.ink.copy(alpha = if (c.isDark) 0.10f else 0.06f) else androidx.compose.ui.graphics.Color.Transparent)
                    .border(1.dp, if (chosen) c.gold else c.hairline, RoundedCornerShape(14.dp))
                    .clickable(role = Role.Tab, onClickLabel = "Show this day") { selected = i }
                    .semantics { contentDescription = day.date.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault())) + if (open) "" else ", part of Pro" }
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(day.date.format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault())), style = TodayBody.copy(fontSize = 12.sp, lineHeight = 15.sp),
                    color = if (chosen) c.gold else c.inkMuted)
                Text(day.date.dayOfMonth.toString(), style = TitleStyle.copy(fontSize = 21.sp, lineHeight = 26.sp),
                    color = if (open) c.ink else c.inkMuted, modifier = Modifier.padding(top = 2.dp))
                // That day's own Moon, in place of a cut-off sign name; the sign is spelled out below.
                com.orbitara.astrology.ui.components.SkyThumb(
                    "moon", 20.dp, Modifier.padding(top = 6.dp),
                    moonAngle = phases[i].elongationDeg.toFloat(),
                )
            }
        }
    }
    val day = days[selected.coerceIn(days.indices)]
    val open = isPro || selected == 0
    val sky = phases[selected.coerceIn(phases.indices)]
    val happening = events.filter { it.on.toString() == day.date.toString() }
    val change = remember(day, zone) { WeeklyMoonPlan.laterSign(day, zone) }
    Spacer(Modifier.height(18.dp))
    // Choosing a day moves the light across the Moon from the last day to this one.
    val reduce = com.orbitara.astrology.utils.LocalMotionPreferences.current.reduceMotion
    val angles = remember(phases) {
        FloatArray(phases.size).also { out ->
            phases.forEachIndexed { i, p ->
                var a = p.elongationDeg.toFloat()
                if (i > 0) while (a < out[i - 1]) a += 360f
                out[i] = a
            }
        }
    }
    val angle = androidx.compose.animation.core.animateFloatAsState(
        angles[selected.coerceIn(angles.indices)],
        if (reduce) androidx.compose.animation.core.snap()
        else androidx.compose.animation.core.tween(1100, easing = androidx.compose.animation.core.CubicBezierEasing(0.4f, 0f, 0.2f, 1f)),
        label = "week_moon",
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            TodayEyebrow(if (selected == 0) "Today" else day.date.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault())))
            Text("Moon in ${SkyAhead.SIGNS[day.sign]}", style = TitleStyle, color = c.ink, modifier = Modifier.padding(top = 6.dp))
        }
        com.orbitara.astrology.ui.home.today.MoonFilm(elongation = { angle.value }, size = 60.dp)
    }
    val detail: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp)) {
            val house = day.house?.let { com.orbitara.astrology.data.MoonHouses.day(it) }
            val moon = SkyAhead.MOON_DAYS.getOrNull(day.sign)
            if (house != null) {
                Text(house.feels, style = RitualStyle, color = c.ink)
                Text(house.shows, style = TodayReading, color = c.ink)
            }
            // One voice a day: the house when it is known, the Moon's sign only when it is not,
            // so a quiet day is never also called a day to be seen.
            if (house == null && moon != null) Text("The mood is ${moon.mood}.", style = TodayReading, color = c.ink)
            Spacer(Modifier.height(2.dp))
            (house?.goodFor ?: moon?.goodFor)?.let { WeekLine("Good for", it) }
            (house?.goEasyOn ?: moon?.goEasyOn)?.let { WeekLine("Go easy on", it) }
            happening.forEach { item -> WeekLine("Also", item.title) }
            change?.let { WeekLine("Later", "The Moon moves into ${SkyAhead.SIGNS[it]}, so tomorrow’s mood begins.") }
            Text(
                listOfNotNull(
                    day.house?.let { "The Moon is in your ${SkyAhead.ordinal(it)} house: ${SkyAhead.HOUSE_THEMES[it - 1]}." },
                    "${sky.phaseName}, ${sky.illuminatedPercent}% lit.",
                ).joinToString(" "),
                style = TodayCaption, color = c.inkSecondary, modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
    if (open) {
        detail()
        if (canAsk) Text(
            "Ask about this day",
            style = TodayBody.copy(fontWeight = FontWeight.SemiBold),
            color = c.gold,
            modifier = Modifier.heightIn(min = 48.dp).clickable(role = Role.Button) { onAsk(day) }.padding(vertical = 14.dp),
        )
    } else {
        Box(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "The detail for this day is part of Pro" }) {
            Box(if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S)
                Modifier.blur(7.dp, androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded) else Modifier.graphicsLayer { alpha = 0.08f }) { detail() }
        }
        Text(
            "See every day with Pro",
            style = TodayBody.copy(fontWeight = FontWeight.SemiBold),
            color = c.gold,
            modifier = Modifier.heightIn(min = 48.dp).clickable(role = Role.Button) {
                SubscriptionManager.showPaywall(PaywallContext.FeatureGate("Your week"))
            }.padding(vertical = 14.dp),
        )
    }
}

/** A short label and what it says, the same on every day of the week. */
@Composable
private fun WeekLine(label: String, text: String) {
    val c = rememberTodayColors()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(label, style = TodayBody, color = c.gold, modifier = Modifier.weight(0.3f))
        Text(text.replaceFirstChar { it.uppercase() }, style = TodayBody, color = c.ink, modifier = Modifier.weight(0.7f))
    }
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
    // A New Moon is dark; what it looks like is the Sun's light around it.
    SkyPage(onBack, photo = "eclipse".takeIf { ritual?.item?.kind == SkyAhead.Kind.NEW_MOON }) {
        val r = ritual
        if (r == null) {
            if (loaded) Text("The next Moon could not be found. Please try again later.", style = TodayBody, color = c.inkSecondary)
            return@SkyPage
        }
        val item = r.item
        val isNew = item.kind == SkyAhead.Kind.NEW_MOON
        if (!isNew) {
            com.orbitara.astrology.ui.components.SkyBody("moon", moonAngle = 180f)
            Spacer(Modifier.height(12.dp))
        }
        TodayEyebrow(javaDate(item).format(dayFormat))
        Text(item.title, style = HeroStyle, color = c.ink, modifier = Modifier.padding(top = 10.dp))
        Text(item.body, style = TodayReading, color = c.ink, modifier = Modifier.padding(top = 14.dp))
        item.house?.let { com.orbitara.astrology.data.MoonHouses.day(it) }?.let { day ->
            Text("How it may feel", style = TodayCaption, color = c.gold, modifier = Modifier.padding(top = 18.dp))
            Text("${day.feels} ${day.shows}", style = TodayReading, color = c.ink, modifier = Modifier.padding(top = 6.dp))
        }
        if (item.needsBirthTime) BirthTimeNote()
        TodayEyebrow("The ritual", modifier = Modifier.padding(top = 30.dp, bottom = 10.dp))
        (if (isPro) r.steps else r.steps.take(1)).forEachIndexed { index, step ->
            TodayHairline()
            Row(Modifier.padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
                if (isPro) Text("${index + 1}", style = RitualStyle, color = c.gold)
                Text(step, style = TodayBody, color = c.ink)
            }
        }
        TodayPrimaryPill(if (isNew) "Begin the meditation" else "Play a calm sound", onClick = { onPractice(r.practicePage) },
            modifier = Modifier.padding(top = 16.dp))
        if (isPro) {
            Text(if (isNew) "Write your intention" else "Write what you’re letting go",
                style = TodayCaption.copy(fontSize = 15.sp),
                color = c.gold,
                modifier = Modifier.heightIn(min = 44.dp).pressable(role = androidx.compose.ui.semantics.Role.Button) { onWrite(item.prompt) }.padding(vertical = 12.dp))
        } else {
            Spacer(Modifier.height(22.dp))
            ProContinuation("The full ritual", "All three steps for every New and Full Moon, written for your chart.", "Moon ritual")
        }
    }
}

/** Three ways into the reader's own sky, on Explore (iOS: YourSkySection). */
@Composable
fun YourSkySection(onOpen: (String) -> Unit) {
    val c = rememberTodayColors()
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Text("Your sky", style = TitleStyle.copy(fontSize = 21.sp, lineHeight = 28.sp), color = c.ink)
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
