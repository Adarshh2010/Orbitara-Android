package com.orbitara.astrology.ui.partner

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import com.orbitara.astrology.data.AuthManager
import com.orbitara.astrology.data.RemoteAppConfig
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.ui.components.CompatibilityMatcher
import com.orbitara.astrology.ui.explore.ExploreToolPage
import com.orbitara.astrology.data.partner.YourPerson
import com.orbitara.astrology.data.reports.WesternCharts
import com.orbitara.astrology.theme.OrbitaraSansFamily
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.blockTouchesBelow
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayColors
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.home.today.TodaySecondaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.abs
import com.orbitara.astrology.ui.components.OrbitaraIcons

/**
 * "Your person", registered once in MainScreen. Shows the page over any tab while
 * [YourPerson.editorOpen] is true, and claims every touch so nothing below is tapped.
 */
@Composable
fun YourPersonOverlay(userProfile: UserProfile, onAsk: () -> Unit) {
    val context = LocalContext.current
    remember(context) { YourPerson.load(context); true }
    val open by YourPerson.editorOpen
    val motion = LocalMotionPreferences.current

    AnimatedVisibility(
        visible = open,
        enter = slideInVertically(tween(motion.duration(340))) { it / 10 } + fadeIn(tween(motion.duration(260))),
        exit = slideOutVertically(tween(motion.duration(260))) { it / 10 } + fadeOut(tween(motion.duration(200))),
        modifier = Modifier
            .fillMaxSize()
            .zIndex(90f)
            .blockTouchesBelow(),
    ) {
        YourPersonScreen(
            userProfile = userProfile,
            onClose = { YourPerson.closeEditor() },
            onAsk = {
                YourPerson.closeEditor()
                onAsk()
            },
        )
    }
}

private val SerifHeadline = TextStyle(
    fontFamily = OrbitaraSerifFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 40.sp,
    lineHeight = 46.sp,
)

private val SerifItalic = TextStyle(
    fontFamily = OrbitaraSerifFamily,
    fontWeight = FontWeight.Light,
    fontStyle = FontStyle.Italic,
    fontSize = 21.sp,
    lineHeight = 30.sp,
)

private fun formatDate(date: LocalDate): String =
    date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(Locale.getDefault()))

internal fun formatPartnerMillis(ms: Long): String =
    formatDate(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate())

/** A warm line about the two Suns, from their elements only. No scores. */
private fun pairingLine(userSun: String, theirSun: String, name: String): String {
    val a = WesternCharts.elementOf(userSun)
    val b = WesternCharts.elementOf(theirSun)
    val pair = setOf(a, b)
    val opener = "Your Sun is in $userSun. $name's is in $theirSun."
    val line = when {
        a == b -> "You're both ${a.lowercase()} signs. With $name, a lot goes without saying."
        pair == setOf("Fire", "Air") -> "Fire and air. You and $name feed each other's spark."
        pair == setOf("Earth", "Water") -> "Earth and water. One of you steadies, the other softens."
        pair == setOf("Fire", "Water") -> "Fire and water. Big feelings on both sides, so go gently with each other."
        pair == setOf("Fire", "Earth") -> "Fire and earth. One of you rushes, the other waits. Patience makes it work."
        pair == setOf("Air", "Water") -> "Air and water. One of you thinks it through, the other feels it through."
        else -> "Air and earth. Ideas meet plans. Talk it out before you decide."
    }
    return "$opener $line"
}

@Composable
fun YourPersonScreen(userProfile: UserProfile, onClose: () -> Unit, onAsk: (() -> Unit)? = null) {
    val context = LocalContext.current
    val c = rememberTodayColors()
    val palette = OrbitaraTheme.colors
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current

    val person by YourPerson.current
    val changesLeft by YourPerson.changesLeft
    val credits by YourPerson.credits
    val nextFree by YourPerson.nextFreeChangeAt
    val lookup by YourPerson.lookup
    val signedIn = runCatching { AuthManager.isLoggedIn() }.getOrDefault(false)
    val editorSession = remember { YourPerson.editorSession() }
    var editBase by remember { mutableStateOf(YourPerson.current.value) }
    var checkingAgain by remember { mutableStateOf(false) }

    var editing by remember { mutableStateOf(YourPerson.current.value == null) }
    var draftName by remember { mutableStateOf(YourPerson.current.value?.name ?: "") }
    var draftDate by remember { mutableStateOf(YourPerson.current.value?.birthDate) }
    var draftTime by remember { mutableStateOf(YourPerson.current.value?.birthTime ?: "") }
    var draftPlace by remember { mutableStateOf(YourPerson.current.value?.birthPlace ?: "") }
    var showDateSheet by remember { mutableStateOf(false) }
    var showConfirm by remember { mutableStateOf(false) }
    var showPaywall by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var matchPerson by remember { mutableStateOf<YourPerson.Person?>(null) }
    val appConfig by RemoteAppConfig.state.collectAsState()
    val compatibilityEnabled = appConfig.isEnabled("compatibility")
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { YourPerson.refresh(context) }
    LaunchedEffect(person) {
        if (person == null) editing = true
        else if (editing && editBase == null && !saving) {
            editing = false
            if (YourPerson.editorReason.value == "love") onClose()
        }
        if (matchPerson != person) matchPerson = null
    }

    fun beginEdit() {
        editBase = person
        draftName = person?.name ?: ""
        draftDate = person?.birthDate
        draftTime = person?.birthTime ?: ""
        draftPlace = person?.birthPlace ?: ""
        error = null
        editing = true
    }

    fun stopEdit() {
        editing = false
        error = null
    }

    fun save() {
        if (saving) return
        val date = draftDate
        val name = YourPerson.cleanName(draftName)
        if (name.isEmpty()) { error = "Add their name."; return }
        if (date == null) { error = "Choose their birthday."; return }
        val invalid = YourPerson.validate(name, date.dayOfMonth, date.monthValue, date.year)
        if (invalid != null) { error = invalid; return }
        focus.clearFocus()
        error = null
        saving = true
        scope.launch {
            val r = YourPerson.save(
                context,
                YourPerson.Person(name, date.dayOfMonth, date.monthValue, date.year, draftTime, draftPlace),
                expectedPerson = editBase,
                expectedSession = editorSession,
            )
            saving = false
            when (r) {
                YourPerson.SaveResult.Saved -> {
                    editing = false
                    if (YourPerson.editorReason.value == "love") onClose()
                }
                is YourPerson.SaveResult.LimitReached -> showPaywall = true
                is YourPerson.SaveResult.Failed -> error = r.message
            }
        }
    }

    val requestedMatch = matchPerson
    if (compatibilityEnabled && requestedMatch != null && requestedMatch == person) {
        BackHandler { matchPerson = null }
        ExploreToolPage(title = "Your match", onClose = { matchPerson = null }) {
            CompatibilityMatcher(
                userProfile = userProfile,
                initialPerson = requestedMatch,
                onNavigateToAsk = { onAsk?.invoke() },
            )
        }
        return
    }

    BackHandler(enabled = true) {
        when {
            showPaywall -> showPaywall = false
            showDateSheet -> showDateSheet = false
            showConfirm -> showConfirm = false
            editing && person != null -> stopEdit()
            else -> onClose()
        }
    }

    // Their fullest chart: cast for the minute and place when both are known (rising, exact
    // Moon), from the date alone until then. The date-only chart shows at once.
    val theirChart by key(person) {
        val dateChart = remember { YourPerson.chartOf(person) }
        produceState(dateChart) {
            if (person?.hasMoment == true) value = YourPerson.fullChartOf(person) ?: dateChart
        }
    }
    val theirSun = theirChart?.sun?.sign
    val userSun by produceState<String?>(initialValue = null, userProfile) {
        value = runCatching { WesternCharts.castProfile(userProfile)?.sun?.sign }.getOrNull()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        EngravedSky(
            plate = theirSun?.let { SkyPlate.forSign(it) } ?: SkyPlate.CYGNUS,
            placement = SkyPlacement.HeaderEnd,
            intensity = 0.6f,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            // Back on the left; the pencil on the right once a person is saved.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .pressable(onClick = {
                            if (editing && person != null) stopEdit() else onClose()
                        }),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = OrbitaraIcons.ChevronLeft,
                        contentDescription = "Back",
                        tint = c.ink,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                if (!editing && person != null) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .pressable(onClick = {
                                if (YourPerson.canChangeNow) showConfirm = true else showPaywall = true
                            }),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = OrbitaraIcons.Edit,
                            contentDescription = "Change your person",
                            tint = c.inkSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 28.dp),
            ) {
                Spacer(Modifier.height(28.dp))
                val shown = person
                if (shown == null && signedIn && lookup != YourPerson.Lookup.READY) {
                    TodayEyebrow("Your person")
                    Spacer(Modifier.height(16.dp))
                    if (lookup == YourPerson.Lookup.CHECKING || checkingAgain) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = c.gold)
                            Text("Checking for saved details…", style = TodayBody, color = c.inkSecondary)
                        }
                    } else {
                        Text("Couldn't check for saved details.", style = TodayBody, color = c.inkSecondary)
                        Spacer(Modifier.height(14.dp))
                        TodaySecondaryPill("Try again", onClick = {
                            checkingAgain = true
                            scope.launch {
                                try {
                                    YourPerson.refresh(context)
                                } finally {
                                    checkingAgain = false
                                }
                            }
                        })
                    }
                } else if (editing || shown == null) {
                    EditBody(
                        c = c,
                        isChange = shown != null,
                        name = draftName,
                        onNameChange = { draftName = it.take(YourPerson.NAME_MAX + 5); error = null },
                        date = draftDate,
                        onPickDate = { focus.clearFocus(); showDateSheet = true },
                        error = error,
                        saving = saving,
                        onSave = { save() },
                        onKeep = { stopEdit() },
                        keepName = shown?.name,
                        birthTime = draftTime,
                        birthPlace = draftPlace,
                        onBirthTime = { draftTime = it },
                        onBirthPlace = { draftPlace = it },
                    )
                } else {
                    SavedBody(
                        c = c,
                        person = shown,
                        sun = theirSun,
                        moon = theirChart?.moon?.sign,
                        rising = theirChart?.rising?.sign,
                        userSun = userSun,
                        onAsk = onAsk?.let { navigate ->
                            { if (YourPerson.prepareAskDraft(shown)) navigate() }
                        },
                        onReadMatch = if (compatibilityEnabled) ({ matchPerson = shown }) else null,
                        error = error,
                        changesLeft = changesLeft,
                        credits = credits,
                        nextFree = nextFree,
                        // Adding or correcting their time and place is not a change of person:
                        // it saves straight away, with no confirmation and no change used.
                        onMoment = { time, place ->
                            if (!saving && YourPerson.current.value == shown) {
                                saving = true
                                error = null
                                scope.launch {
                                    val result = YourPerson.save(
                                        context, shown.copy(birthTime = time, birthPlace = place),
                                        expectedPerson = shown,
                                        expectedSession = editorSession,
                                    )
                                    saving = false
                                    when (result) {
                                        YourPerson.SaveResult.Saved -> Unit
                                        is YourPerson.SaveResult.LimitReached -> {
                                            error = "Your person changed while you edited these details. Try again."
                                        }
                                        is YourPerson.SaveResult.Failed -> error = result.message
                                    }
                                }
                            }
                        },
                    )
                }
                Spacer(Modifier.height(48.dp))
            }
        }

        if (showDateSheet) {
            BirthdayWheelSheet(
                initial = draftDate,
                onDismiss = { showDateSheet = false },
                onDone = { picked ->
                    draftDate = picked
                    error = null
                    showDateSheet = false
                },
            )
        }

        if (showConfirm) {
            ChangeConfirmDialog(
                c = c,
                name = person?.name ?: "",
                changesLeft = changesLeft,
                credits = credits,
                onKeep = { showConfirm = false },
                onChange = {
                    showConfirm = false
                    beginEdit()
                },
            )
        }

        if (showPaywall) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(10f)
                    .blockTouchesBelow(),
            ) {
                PartnerChangePaywall(
                    personName = person?.name,
                    nextFreeChangeAt = nextFree,
                    onDismiss = { showPaywall = false },
                    onPurchased = {
                        showPaywall = false
                        if (!editing) beginEdit()
                    },
                )
            }
        }
    }
}

@Composable
private fun EditBody(
    c: TodayColors,
    isChange: Boolean,
    name: String,
    onNameChange: (String) -> Unit,
    date: LocalDate?,
    onPickDate: () -> Unit,
    error: String?,
    saving: Boolean,
    onSave: () -> Unit,
    onKeep: () -> Unit,
    keepName: String?,
    birthTime: String,
    birthPlace: String,
    onBirthTime: (String) -> Unit,
    onBirthPlace: (String) -> Unit,
) {
    val fieldStyle = TodayBody.copy(fontSize = 21.sp, lineHeight = 29.sp, fontFamily = OrbitaraSerifFamily)

    TodayEyebrow("Your person")
    Spacer(Modifier.height(14.dp))
    Text(
        text = if (isChange) "Who is it now?" else "Who's on your mind?",
        style = SerifHeadline,
        color = c.ink,
    )
    Spacer(Modifier.height(12.dp))
    Text(
        text = "Love questions read both your charts. Tell us who they are and we'll keep them close.",
        style = TodayBody,
        color = c.inkSecondary,
    )

    Spacer(Modifier.height(40.dp))
    Text("Their name", style = TodayCaption, color = c.inkMuted)
    Spacer(Modifier.height(8.dp))
    BasicTextField(
        value = name,
        onValueChange = onNameChange,
        singleLine = true,
        textStyle = fieldStyle.copy(color = c.ink),
        cursorBrush = SolidColor(c.gold),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Words,
            imeAction = ImeAction.Next,
        ),
        keyboardActions = KeyboardActions(onNext = { onPickDate() }),
        modifier = Modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Box(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                if (name.isEmpty()) {
                    Text("Their first name", style = fieldStyle, color = c.inkMuted.copy(alpha = 0.6f))
                }
                inner()
            }
        },
    )
    TodayHairline()

    Spacer(Modifier.height(28.dp))
    Text("Their birthday", style = TodayCaption, color = c.inkMuted)
    Spacer(Modifier.height(8.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressable(onClick = onPickDate)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = date?.let { formatDate(it) } ?: "Choose a date",
            style = fieldStyle,
            color = if (date != null) c.ink else c.inkMuted.copy(alpha = 0.6f),
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = OrbitaraIcons.ChevronDown,
            contentDescription = "Choose a date",
            tint = c.inkMuted,
            modifier = Modifier.size(24.dp),
        )
    }
    TodayHairline()
    Spacer(Modifier.height(28.dp))
    OptionalBirthMoment(
        forName = name,
        birthTime = birthTime,
        birthPlace = birthPlace,
        onBirthTime = onBirthTime,
        onBirthPlace = onBirthPlace,
        labelStyle = TodayCaption,
        valueStyle = fieldStyle,
    )

    if (error != null) {
        Spacer(Modifier.height(18.dp))
        Text(error, style = TodayCaption, color = c.ink)
    }

    Spacer(Modifier.height(36.dp))
    TodayPrimaryPill(
        text = when {
            saving -> "Saving…"
            isChange -> "Save"
            else -> "Keep them close"
        },
        onClick = onSave,
        modifier = Modifier.fillMaxWidth(),
    )
    if (isChange && keepName != null) {
        Spacer(Modifier.height(12.dp))
        TodaySecondaryPill(
            text = "Keep $keepName",
            onClick = onKeep,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SavedBody(
    c: TodayColors,
    person: YourPerson.Person,
    sun: String?,
    moon: String?,
    userSun: String?,
    changesLeft: Int,
    credits: Int,
    nextFree: Long?,
    rising: String? = null,
    onAsk: (() -> Unit)?,
    onReadMatch: (() -> Unit)?,
    error: String?,
    onMoment: (time: String, place: String) -> Unit = { _, _ -> },
) {
    TodayEyebrow("Your person")
    Spacer(Modifier.height(14.dp))
    Text(
        text = person.name,
        style = SerifHeadline.copy(fontSize = 44.sp, lineHeight = 50.sp),
        color = c.ink,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
    val born = person.birthDate
    if (born != null) {
        Spacer(Modifier.height(8.dp))
        Text("Born ${formatDate(born)}", style = TodayBody, color = c.inkSecondary)
    }

    Spacer(Modifier.height(32.dp))
    TodayHairline()
    if (sun != null) PlacementRow(c, "Sun", sun)
    if (moon != null) {
        TodayHairline()
        PlacementRow(c, "Moon", moon)
    }
    if (rising != null) {
        TodayHairline()
        PlacementRow(c, "Rising", rising)
    }
    TodayHairline()

    Spacer(Modifier.height(32.dp))
    OptionalBirthMoment(
        forName = person.name,
        birthTime = person.birthTime,
        birthPlace = person.birthPlace,
        onBirthTime = { onMoment(it, person.birthPlace) },
        onBirthPlace = { onMoment(person.birthTime, it) },
        labelStyle = TodayCaption,
        valueStyle = TodayBody.copy(fontSize = 21.sp, lineHeight = 29.sp, fontFamily = OrbitaraSerifFamily),
    )

    if (sun != null && userSun != null) {
        Spacer(Modifier.height(36.dp))
        Text(
            text = pairingLine(userSun, sun, person.name),
            style = SerifItalic,
            color = c.ink,
        )
    }

    if (error != null) {
        Spacer(Modifier.height(16.dp))
        Text(error, style = TodayCaption, color = c.inkSecondary)
    }
    if (onAsk != null || onReadMatch != null) {
        Spacer(Modifier.height(32.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (onAsk != null) {
                TodayPrimaryPill("Ask about ${person.firstName} and me", onAsk, Modifier.fillMaxWidth())
            }
            if (onReadMatch != null) {
                TodaySecondaryPill("Read your match", onReadMatch, Modifier.fillMaxWidth())
            }
        }
    }

    Spacer(Modifier.height(32.dp))
    val windowLine = when {
        changesLeft >= YourPerson.MAX_FREE_CHANGES ->
            "You can change your person twice in any ${YourPerson.WINDOW_DAYS} days."
        changesLeft == 1 -> "One free change left in these ${YourPerson.WINDOW_DAYS} days."
        nextFree != null -> "Your next free change opens on ${formatPartnerMillis(nextFree)}."
        else -> "No free changes left in these ${YourPerson.WINDOW_DAYS} days."
    }
    Text(windowLine, style = TodayCaption, color = c.inkMuted)
    if (credits > 0) {
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (credits == 1) "You also have one extra change ready." else "You also have $credits extra changes ready.",
            style = TodayCaption,
            color = c.inkMuted,
        )
    }
}

@Composable
private fun PlacementRow(c: TodayColors, label: String, sign: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = TodayBody, color = c.inkSecondary, modifier = Modifier.weight(1f))
        Text(
            sign,
            style = TodayBody.copy(fontFamily = OrbitaraSerifFamily, fontSize = 21.sp, lineHeight = 27.sp),
            color = c.ink,
        )
    }
}

@Composable
private fun ChangeConfirmDialog(
    c: TodayColors,
    name: String,
    changesLeft: Int,
    credits: Int,
    onKeep: () -> Unit,
    onChange: () -> Unit,
) {
    val palette = OrbitaraTheme.colors
    Dialog(onDismissRequest = onKeep) {
        Column(
            modifier = Modifier
                .widthIn(max = 340.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(palette.card)
                .padding(horizontal = 24.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Change your person?",
                style = SerifHeadline.copy(fontSize = 24.sp, lineHeight = 30.sp),
                color = c.ink,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            val detail = when {
                changesLeft >= YourPerson.MAX_FREE_CHANGES ->
                    "You can change your person twice in any ${YourPerson.WINDOW_DAYS} days."
                changesLeft == 1 -> "This would be your last free change for a little while."
                credits > 0 -> "This uses the extra change you bought."
                else -> ""
            }
            Text(
                text = if (name.isNotBlank()) "$name has been your person. $detail".trim() else detail,
                style = TodayBody,
                color = c.inkSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
            TodayPrimaryPill(
                text = if (name.isNotBlank()) "Keep $name" else "Keep them",
                onClick = onKeep,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Change",
                style = TodayBody.copy(fontSize = 15.sp),
                color = c.inkMuted,
                modifier = Modifier
                    .clip(CircleShape)
                    .pressable(onClick = onChange)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            )
        }
    }
}

// ── Birthday wheels ──────────────────────────────────────────────────────────────

private const val WHEEL_VISIBLE = 5
private val WHEEL_ROW = 42.dp

/**
 * iOS-style date wheels in a bottom sheet: month, day, year. Each wheel snaps to the row in
 * the middle and ticks as a new value passes the centre. Nothing is kept until Done.
 */
@Composable
private fun BirthdayWheelSheet(
    initial: LocalDate?,
    onDismiss: () -> Unit,
    onDone: (LocalDate) -> Unit,
) {
    val c = rememberTodayColors()
    val palette = OrbitaraTheme.colors
    val motion = LocalMotionPreferences.current
    val today = remember { LocalDate.now() }
    // The wheels need somewhere to start. Nothing is saved until the reader taps Done.
    val start = remember(initial) { initial ?: LocalDate.of(today.year - 25, 1, 1) }

    var month by remember { mutableIntStateOf(start.monthValue) }
    var day by remember { mutableIntStateOf(start.dayOfMonth) }
    var year by remember { mutableIntStateOf(start.year) }
    var sheetError by remember { mutableStateOf<String?>(null) }

    val years = remember(today) { (1900..today.year).toList() }
    val yearLabels = remember(years) { years.map { it.toString() } }
    val months = remember {
        (1..12).map {
            java.time.Month.of(it).getDisplayName(java.time.format.TextStyle.FULL, Locale.getDefault())
        }
    }
    val daysInMonth = YearMonth.of(year, month).lengthOfMonth()
    val dayLabels = remember(daysInMonth) { (1..daysInMonth).map { it.toString() } }
    LaunchedEffect(daysInMonth) { if (day > daysInMonth) day = daysInMonth }

    var visible by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun dismissWithSlide(action: () -> Unit = onDismiss) {
        visible = false
        scope.launch {
            kotlinx.coroutines.delay(260)
            action()
        }
    }
    LaunchedEffect(Unit) { visible = true }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(5f),
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(motion.duration(200))),
            exit = fadeOut(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (c.isDark) Color.Black.copy(alpha = 0.55f) else Color(0xFF181615).copy(alpha = 0.28f)
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { dismissWithSlide() },
                    ),
            )
        }
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(tween(motion.duration(300))) { it },
            exit = slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(palette.card)
                    .blockTouchesBelow()
                    .navigationBarsPadding()
                    .padding(bottom = 18.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Cancel",
                        style = TodayBody.copy(fontSize = 15.sp),
                        color = c.inkSecondary,
                        modifier = Modifier
                            .clip(CircleShape)
                            .pressable(onClick = { dismissWithSlide() })
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                    Text(
                        "Their birthday",
                        style = TodayBody.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                        color = c.ink,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "Done",
                        style = TodayBody.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                        color = c.gold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .pressable(onClick = {
                                val picked = runCatching {
                                    LocalDate.of(year, month, day.coerceAtMost(daysInMonth))
                                }.getOrNull()
                                when {
                                    picked == null -> sheetError = "That date doesn't exist."
                                    picked.isAfter(today) -> sheetError = "That date is still to come."
                                    else -> dismissWithSlide { onDone(picked) }
                                }
                            })
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
                TodayHairline()
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    // The selection band: two hairlines around the middle row.
                    Column(modifier = Modifier.fillMaxWidth()) {
                        TodayHairline()
                        Spacer(Modifier.height(WHEEL_ROW))
                        TodayHairline()
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        WheelColumn(
                            items = months,
                            selectedIndex = month - 1,
                            onSelected = { month = it + 1; sheetError = null },
                            modifier = Modifier.weight(1.5f),
                        )
                        WheelColumn(
                            items = dayLabels,
                            selectedIndex = (day - 1).coerceIn(0, daysInMonth - 1),
                            onSelected = { day = it + 1; sheetError = null },
                            modifier = Modifier.weight(0.7f),
                        )
                        WheelColumn(
                            items = yearLabels,
                            selectedIndex = (year - years.first()).coerceIn(0, years.lastIndex),
                            onSelected = { year = years[it]; sheetError = null },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                val message = sheetError
                if (message != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        message,
                        style = TodayCaption,
                        color = c.ink,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/**
 * One wheel. Two blank rows pad each end, so when the first visible row is `i` the value at
 * index `i` sits in the middle. Snapping is done by hand when a scroll settles, which keeps
 * this independent of the snapping API's version.
 */
@Composable
private fun WheelColumn(
    items: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    val motion = LocalMotionPreferences.current
    val haptic = rememberHapticFeedback()
    val pad = WHEEL_VISIBLE / 2
    val state = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex.coerceAtLeast(0))
    val rowPx = with(LocalDensity.current) { WHEEL_ROW.toPx() }
    val lastIndex = items.lastIndex

    val centerIndex by remember(lastIndex, rowPx) {
        derivedStateOf {
            val extra = if (state.firstVisibleItemScrollOffset > rowPx / 2f) 1 else 0
            (state.firstVisibleItemIndex + extra).coerceIn(0, lastIndex.coerceAtLeast(0))
        }
    }

    // A tick for every value that passes the middle while the reader scrolls.
    var lastTicked by remember { mutableIntStateOf(selectedIndex) }
    LaunchedEffect(centerIndex) {
        if (centerIndex != lastTicked) {
            lastTicked = centerIndex
            if (state.isScrollInProgress) haptic.play(HapticFeedbackType.Selection)
        }
    }

    // Settle on the nearest row when a scroll ends, and report it.
    LaunchedEffect(state.isScrollInProgress) {
        if (!state.isScrollInProgress) {
            val target = centerIndex
            if (state.firstVisibleItemIndex != target || state.firstVisibleItemScrollOffset != 0) {
                if (motion.reduceMotion) state.scrollToItem(target) else state.animateScrollToItem(target)
            }
            if (target != selectedIndex) onSelected(target)
        }
    }

    // Keep in step when the list shrinks (February) or the value changes from outside.
    LaunchedEffect(selectedIndex, lastIndex) {
        if (!state.isScrollInProgress && centerIndex != selectedIndex && selectedIndex in 0..lastIndex) {
            state.scrollToItem(selectedIndex)
        }
    }

    LazyColumn(
        state = state,
        modifier = modifier.height(WHEEL_ROW * WHEEL_VISIBLE),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        items(count = pad) { Spacer(Modifier.height(WHEEL_ROW)) }
        itemsIndexed(items) { index, label ->
            val distance = abs(index - centerIndex)
            val alpha = when (distance) {
                0 -> 1f
                1 -> 0.5f
                else -> 0.22f
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(WHEEL_ROW)
                    .graphicsLayer { this.alpha = alpha },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = if (distance == 0) {
                        TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 21.sp, lineHeight = 25.sp)
                    } else {
                        TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 18.sp, lineHeight = 23.sp)
                    },
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        items(count = pad) { Spacer(Modifier.height(WHEEL_ROW)) }
    }
}
