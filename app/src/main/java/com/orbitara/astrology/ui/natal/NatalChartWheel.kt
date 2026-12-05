package com.orbitara.astrology.ui.natal

import androidx.compose.runtime.key
import android.graphics.Typeface
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.orbitara.astrology.R
import com.orbitara.astrology.data.NatalChartData
import com.orbitara.astrology.data.PaywallContext
import com.orbitara.astrology.data.PlanetPosition
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.VimshottariDasha
import com.orbitara.astrology.data.VargaCharts
import com.orbitara.astrology.data.ascendantLongitudeOrNull
import com.orbitara.astrology.data.hasReaderHouses
import com.orbitara.astrology.data.plottableBodies
import com.orbitara.astrology.data.westernView
import com.orbitara.astrology.data.reports.NatalSigns
import com.orbitara.astrology.data.withinSignDegreeLabel
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.ui.components.NorthIndianKundaliChart
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.home.today.TodaySecondaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberTodayKey
import com.orbitara.astrology.utils.LocalMotionPolicy
import com.orbitara.astrology.utils.NatalWheelRenderer
import com.orbitara.astrology.utils.rememberHapticFeedback
import com.orbitara.astrology.ui.components.OrbitaraIcons
import com.orbitara.astrology.ui.components.sheetMaxHeight

/**
 * Which parts of the chart read in full for free.
 *
 * Every placement is shown to everyone: where a planet sits is a fact of the reader's own
 * sky, and hiding it would read as a trick. What Pro opens is the written reading of the
 * outer placements and houses. The personal planets people ask about first (Sun, Moon,
 * Mercury, Venus) and the first four houses are open to all, so everyone gets real value
 * before being asked for anything.
 */
object ChartAccess {
    private val policy = com.orbitara.astrology.data.ChartReadingAccess
    const val FREE_HOUSES = com.orbitara.astrology.data.ChartReadingAccess.FREE_HOUSES

    /** Pro, or the one-time birth chart unlock. Read inside composition so it recomposes. */
    val unlocked: Boolean
        get() = policy.unlocked(SubscriptionManager.isPremiumUser.value, SubscriptionManager.natalChartUnlocked.value)

    fun planetOpen(name: String, unlocked: Boolean = this.unlocked): Boolean =
        policy.planetOpen(name, unlocked)

    fun houseOpen(house: Int, unlocked: Boolean = this.unlocked): Boolean =
        policy.houseOpen(house, unlocked)

    fun lockedBodies(chart: NatalChartData, unlocked: Boolean = this.unlocked): Set<String> =
        if (unlocked) emptySet()
        else chart.plottableBodies().map { it.name }.filterNot { planetOpen(it, false) }.toSet()
}

/** English sign name for a placement, whatever language the chart service used. */
internal fun PlanetPosition.englishSign(): String =
    NatalSigns.signOf(this) ?: rasiName

/**
 * The natal wheel on screen: [NatalWheelRenderer] drawn through Compose's native canvas,
 * with its own tap handling and a staged draw-in the first time it appears.
 */
@Composable
fun NatalChartWheel(
    chart: NatalChartData,
    modifier: Modifier = Modifier,
    selected: String? = null,
    locked: Set<String> = emptySet(),
    onPlanetTap: (PlanetPosition) -> Unit = {},
    onHouseTap: (Int) -> Unit = {},
) {
    val context = LocalContext.current
    val motion = LocalMotionPolicy.current
    val palette = OrbitaraTheme.colors
    val colors = remember(palette.isDark) {
        if (palette.isDark) NatalWheelRenderer.Colors.dark() else NatalWheelRenderer.Colors.light()
    }
    val labelFace = remember {
        runCatching { ResourcesCompat.getFont(context, R.font.dmsans_regular) }.getOrNull() ?: Typeface.SANS_SERIF
    }
    // Nine small pictures, decoded once for the whole app.
    val discs = remember { com.orbitara.astrology.utils.PlanetDiscs.load(context.applicationContext) }
    val reveal = remember(chart) { Animatable(if (motion.reduceMotion) 1f else 0f) }
    LaunchedEffect(chart, motion.reduceMotion) {
        if (motion.reduceMotion) reveal.snapTo(1f)
        else reveal.animateTo(1f, tween(1500, easing = FastOutSlowInEasing))
    }

    // Layout depends on size; the tap handler reads the latest one.
    // A plain holder, not state: it is written while drawing and must not trigger recomposition.
    val layoutHolder = remember(chart) { arrayOfNulls<NatalWheelRenderer.Layout>(1) }
    val planetTap by rememberUpdatedState(onPlanetTap)
    val houseTap by rememberUpdatedState(onHouseTap)

    val sun = chart.plottableBodies().firstOrNull { it.name.equals("Sun", true) }
    val moon = chart.plottableBodies().firstOrNull { it.name.equals("Moon", true) }
    val description = buildString {
        append("Birth chart wheel.")
        sun?.let { append(" Sun in ${it.englishSign()}.") }
        moon?.let { append(" Moon in ${it.englishSign()}.") }
        append(if (chart.ascendantLongitudeOrNull() != null) " Tap a planet or a house to read it." else " Tap a planet to read it.")
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .semantics { contentDescription = description }
            .pointerInput(chart) {
                detectTapGestures { offset ->
                    val layout = layoutHolder[0] ?: return@detectTapGestures
                    val body = layout.bodyAt(offset.x, offset.y)
                    if (body != null) {
                        planetTap(body)
                    } else {
                        layout.houseAt(offset.x, offset.y)?.let { houseTap(it) }
                    }
                }
            }
    ) {
        // Room outside the wheel for the AC and DC labels.
        val radius = size.minDimension / 2f / 1.17f
        val layout = layoutHolder[0]?.takeIf {
            it.cx == size.width / 2f && it.cy == size.height / 2f && it.radius == radius
        } ?: NatalWheelRenderer.layout(chart, size.width / 2f, size.height / 2f, radius).also { layoutHolder[0] = it }
        drawIntoCanvas { canvas ->
            NatalWheelRenderer.draw(
                canvas = canvas.nativeCanvas,
                layout = layout,
                colors = colors,
                reveal = reveal.value,
                selected = selected,
                locked = locked,
                typeface = Typeface.DEFAULT,
                labelTypeface = labelFace,
                discs = discs,
            )
        }
    }
}

/**
 * The whole chart experience shared by Profile and the chart screen: the wheel (or the
 * North Indian chart), the placements under it, and the reading sheets, with the free and
 * Pro split applied in one place.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NatalChartExplorer(
    chart: NatalChartData,
    birthDate: java.time.LocalDate?,
    onAskOracle: (String) -> Unit,
    modifier: Modifier = Modifier,
    showPlacements: Boolean = true,
    vedic: Boolean = false,
    onVedicSelected: ((Boolean) -> Unit)? = null,
    externalSelection: PlanetPosition? = null,
    externalSelectionKey: Int = 0,
    startVarga: VargaCharts.Kind = VargaCharts.Kind.BIRTH,
) {
    val haptic = rememberHapticFeedback()
    val c = rememberTodayColors()
    val unlocked = ChartAccess.unlocked
    val western = remember(chart, birthDate) { chart.westernView(birthDate) }
    // The Vedic side can show the birth chart, the Moon chart, the Navamsa or the Dashamsa.
    var varga by rememberSaveable { mutableStateOf(startVarga) }
    val vargas = remember(chart) { VargaCharts.Kind.entries.filter { VargaCharts.of(chart, it) != null } }
    if (varga !in vargas) varga = VargaCharts.Kind.BIRTH
    val divided = vedic && (varga == VargaCharts.Kind.NAVAMSA || varga == VargaCharts.Kind.DASHAMSA)
    val frame = if (vedic) remember(chart, varga) { VargaCharts.of(chart, varga) ?: chart } else western
    val hasHouses = frame.hasReaderHouses()
    val activeVedic by rememberUpdatedState(vedic)
    val bodies = remember(frame) { frame.plottableBodies().filter { it.longitude.isFinite() && it.longitude != 0.0 } }
    val locked = remember(frame, unlocked) { ChartAccess.lockedBodies(frame, unlocked) }
    val frameAskSuffix = if (!vedic) " Please use my Western tropical chart."
        else when (varga) {
            VargaCharts.Kind.MOON -> " Please use my Vedic sidereal chart (Lahiri), with houses counted from my Moon."
            VargaCharts.Kind.NAVAMSA -> " Please use my Vedic Navamsa (D9), Lahiri."
            VargaCharts.Kind.DASHAMSA -> " Please use my Vedic Dashamsa (D10), Lahiri."
            VargaCharts.Kind.BIRTH -> " Please use my Vedic sidereal chart with the Lahiri ayanamsa."
        }

    val birthMoonAngle = remember(chart) {
        val sun = chart.getPlanet("Sun")?.longitude; val moon = chart.getPlanet("Moon")?.longitude
        if (sun != null && moon != null && sun != 0.0 && moon != 0.0) (((moon - sun) % 360 + 360) % 360).toFloat() else null
    }
    var selectedName by remember(frame, vedic) { mutableStateOf<String?>(null) }
    var openPlanet by remember(frame, vedic) { mutableStateOf<PlanetPosition?>(null) }
    var openHouse by remember(frame, vedic) { mutableStateOf<Int?>(null) }
    var lockedPlanet by remember(frame, vedic) { mutableStateOf<PlanetPosition?>(null) }
    var lockedHouse by remember(frame, vedic) { mutableStateOf<Int?>(null) }
    var housesExpanded by rememberSaveable(vedic) { mutableStateOf(false) }

    val onPlanet: (PlanetPosition) -> Unit = { p ->
        haptic.play(HapticFeedbackType.Selection)
        selectedName = p.name
        if (ChartAccess.planetOpen(p.name, unlocked)) openPlanet = p else lockedPlanet = p
    }
    val onHouse: (Int) -> Unit = { h ->
        haptic.play(HapticFeedbackType.Selection)
        selectedName = null
        if (ChartAccess.houseOpen(h, unlocked)) openHouse = h else lockedHouse = h
    }

    LaunchedEffect(externalSelection, externalSelectionKey) {
        val wanted = externalSelection ?: return@LaunchedEffect
        if (!vedic) bodies.firstOrNull { it.name.equals(wanted.name, true) }?.let(onPlanet)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (onVedicSelected != null) {
            com.orbitara.astrology.ui.home.today.TodayWordTabs(
                labels = listOf("Western", "Vedic"),
                selectedIndex = if (vedic) 1 else 0,
                onSelect = {
                    haptic.play(HapticFeedbackType.Light)
                    onVedicSelected(it == 1)
                },
            )
            Spacer(modifier = Modifier.height(10.dp))
        }
        if (vedic && vargas.size > 1) {
            com.orbitara.astrology.ui.home.today.TodayWordTabs(
                labels = vargas.map { it.short },
                selectedIndex = vargas.indexOf(varga).coerceAtLeast(0),
                onSelect = { haptic.play(HapticFeedbackType.Selection); varga = vargas[it] },
                description = { vargas[it].label },
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        AnimatedContent(
            targetState = vedic,
            transitionSpec = { fadeIn(tween(280)) togetherWith fadeOut(tween(200)) },
            label = "chartFrame",
        ) { showVedic ->
            if (showVedic) Column {
                if (chart.hasReaderHouses()) {
                    key(varga) {
                        NorthIndianKundaliChart(chartData = frame, showKey = varga == VargaCharts.Kind.BIRTH, birthNote = varga == VargaCharts.Kind.BIRTH, onHouseSelected = { if (activeVedic) onHouse(it) })
                    }
                    if (varga != VargaCharts.Kind.BIRTH) {
                        val (title, about) = VargaCharts.about(varga)
                        Column(Modifier.padding(horizontal = 4.dp, vertical = 10.dp)) {
                            Text(title, style = TodayBody.copy(fontFamily = OrbitaraSerifFamily, fontSize = 21.sp), color = c.ink)
                            Text(about, style = TodayBody, color = c.inkSecondary, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                } else {
                    Text(
                        text = "Add a confirmed birth time and birth place to see your kundali with its lagna.",
                        style = TodayBody,
                        color = c.inkSecondary,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    )
                }
            } else {
                NatalChartWheel(
                    chart = western,
                    selected = selectedName,
                    locked = locked,
                    onPlanetTap = { if (!activeVedic) onPlanet(it) },
                    onHouseTap = { if (!activeVedic) onHouse(it) },
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }

        if (!vedic || hasHouses) {
            val system = if (vedic) "Vedic (sidereal Lahiri)" else NatalSigns.SYSTEM_WESTERN
            val label = (if (hasHouses) "$system zodiac · whole-sign houses" else "$system zodiac") +
                if (vedic && varga == VargaCharts.Kind.MOON) " from your Moon" else if (divided) " · ${varga.label}" else ""
            Text(
                text = label,
                style = TodayCaption.copy(fontSize = 12.sp),
                color = c.inkSecondary,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
            )
            if (!vedic) WheelLegend()
        }
        if (vedic && varga == VargaCharts.Kind.BIRTH && hasHouses && birthDate != null) {
            VimshottariPeriods(chart, birthDate)
        }
        if (!vedic && showPlacements) {
            Spacer(modifier = Modifier.height(24.dp))
            ChartBalance(western, onAsk = { onAskOracle(it) }, modifier = Modifier.padding(horizontal = 4.dp))
        }

        if ((!vedic || hasHouses) && showPlacements && bodies.isNotEmpty()) {
            Spacer(modifier = Modifier.height(28.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                TodayEyebrow(text = if (!vedic) "Western placements" else if (varga == VargaCharts.Kind.BIRTH) "Vedic placements" else "${varga.label} placements")
                Spacer(modifier = Modifier.weight(1f))
                if (!unlocked) {
                    Text(
                        text = "${bodies.count { it.name !in locked }} of ${bodies.size} open",
                        style = TodayCaption.copy(fontSize = 12.sp),
                        color = c.inkMuted,
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            TodayHairline()
            bodies.forEach { planet ->
                PlacementRow(
                    planet = planet,
                    locked = planet.name in locked,
                    showHouse = hasHouses,
                    showDegree = !divided,
                    moonAngle = birthMoonAngle,
                    onClick = { onPlanet(planet) },
                )
                TodayHairline()
            }
            if (hasHouses) {
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = { housesExpanded = !housesExpanded }) {
                    val system = if (vedic) "Vedic" else "Western"
                    Text(if (housesExpanded) "Hide $system houses" else "Show $system houses")
                }
                if (housesExpanded) {
                    (1..12).forEach { house ->
                        val overview = com.orbitara.astrology.data.PlanetHouseInterpretations.getHouseOverview(house)
                        val title = if (vedic) overview.sanskrit else overview.title
                        TextButton(onClick = { onHouse(house) }, modifier = Modifier.fillMaxWidth()) {
                            Text("House $house · $title", modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
    }

    // ── Sheets ──
    openPlanet?.let { planet ->
        ModalBottomSheet(
            contentWindowInsets = { com.orbitara.astrology.ui.components.stableSheetInsets() },
            onDismissRequest = { openPlanet = null; selectedName = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = OrbitaraTheme.colors.cardElevated,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            dragHandle = null,
        ) {
            if (divided) VargaPlanetSheet(
                kind = varga, planet = planet, birth = chart.getPlanet(planet.name),
                onAsk = { prompt -> openPlanet = null; onAskOracle(prompt + frameAskSuffix) },
                onDismiss = { openPlanet = null; selectedName = null },
            ) else PlanetPlacementSheet(
                planet = planet,
                onAskOracle = { prompt -> openPlanet = null; onAskOracle(prompt + frameAskSuffix) },
                onDismiss = { openPlanet = null; selectedName = null },
                vedic = vedic,
            )
        }
    }
    openHouse?.let { house ->
        ModalBottomSheet(
            contentWindowInsets = { com.orbitara.astrology.ui.components.stableSheetInsets() },
            onDismissRequest = { openHouse = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = OrbitaraTheme.colors.cardElevated,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            dragHandle = null,
        ) {
            if (divided) VargaHouseSheet(
                kind = varga, house = house, planets = bodies.filter { it.house == house },
                onPlanet = { openHouse = null; onPlanet(it) },
                onAsk = { prompt -> openHouse = null; onAskOracle(prompt + frameAskSuffix) },
                onDismiss = { openHouse = null },
            ) else HousePlacementSheet(
                house = house,
                planetsInHouse = bodies.filter { it.house == house },
                onSelectPlanet = { openHouse = null; onPlanet(it) },
                onAskOracle = { prompt -> openHouse = null; onAskOracle(prompt + frameAskSuffix) },
                onDismiss = { openHouse = null },
                vedic = vedic,
            )
        }
    }
    val lockedSubject = lockedPlanet?.let { LockedSubject.Planet(it) } ?: lockedHouse?.let { LockedSubject.House(it) }
    lockedSubject?.let { subject ->
        ModalBottomSheet(
            contentWindowInsets = { com.orbitara.astrology.ui.components.stableSheetInsets() },
            onDismissRequest = { lockedPlanet = null; lockedHouse = null; selectedName = null },
            containerColor = OrbitaraTheme.colors.cardElevated,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            dragHandle = null,
        ) {
            LockedPlacementSheet(
                subject = subject,
                onUnlockPro = {
                    lockedPlanet = null; lockedHouse = null; selectedName = null
                    SubscriptionManager.showPaywall(PaywallContext.FeatureGate(subject.featureName))
                },
                onUnlockChart = {
                    lockedPlanet = null; lockedHouse = null; selectedName = null
                    SubscriptionManager.showNatalChartUnlock.value = true
                },
                onDismiss = { lockedPlanet = null; lockedHouse = null; selectedName = null },
            )
        }
    }
}

@Composable
private fun VimshottariPeriods(chart: NatalChartData, birthDate: java.time.LocalDate) {
    val today = rememberTodayKey()
    val reading = remember(chart, birthDate, today) {
        VimshottariDasha.reading(chart, birthDate.year, birthDate.monthValue, birthDate.dayOfMonth, today)
    } ?: return
    val c = rememberTodayColors()
    Column(
        modifier = Modifier.fillMaxWidth()
            .background(c.hairline.copy(alpha = 0.28f), RoundedCornerShape(16.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TodayEyebrow("Planetary periods")
        Text("Vimshottari dasha · Birth Moon in ${reading.nakshatra}", style = TodayCaption, color = c.inkSecondary)
        listOfNotNull(
            "Current mahadasha" to reading.main,
            reading.sub?.let { "Current antardasha" to it },
            reading.next?.let { "Next mahadasha" to it },
        ).forEach { (label, value) ->
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                Text(label, style = TodayCaption, color = c.inkSecondary)
                Text(value, style = TodayBody, color = c.ink)
            }
        }
    }
}

/** A one-line key for the aspect colours, so the web in the middle means something. */
@Composable
private fun WheelLegend() {
    val c = rememberTodayColors()
    val colors = if (c.isDark) NatalWheelRenderer.Colors.dark() else NatalWheelRenderer.Colors.light()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LegendSwatch(Color(colors.harmonious), "Flowing angles")
        Spacer(modifier = Modifier.width(18.dp))
        LegendSwatch(Color(colors.tense), "Tense angles")
        Spacer(modifier = Modifier.width(18.dp))
        LegendSwatch(Color(colors.accent), "Horizon")
    }
}

@Composable
private fun LegendSwatch(color: Color, label: String) {
    val c = rememberTodayColors()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.width(14.dp).height(2.dp).background(color))
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = label, style = TodayCaption.copy(fontSize = 12.sp), color = c.inkMuted)
    }
}

@Composable
private fun PlacementRow(
    planet: PlanetPosition,
    locked: Boolean,
    showHouse: Boolean,
    onClick: () -> Unit,
    moonAngle: Float? = null,
    /** A divided chart has a sign for each planet but no real degree within it. */
    showDegree: Boolean = true,
) {
    val c = rememberTodayColors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .border(0.8.dp, if (locked) c.hairline else c.gold.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            // The real planet where there is a picture of it (the Moon in its birth phase); the
            // glyph for the rest (the nodes, the rising sign).
            val body = planet.name.lowercase()
            if (com.orbitara.astrology.ui.components.hasSkyBody(body)) {
                com.orbitara.astrology.ui.components.SkyThumb(body, if (body == "saturn") 26.dp else 30.dp,
                    moonAngle = moonAngle ?: 180f, still = true)
            } else Text(
                text = NatalWheelRenderer.glyphFor(planet.name),
                style = TodayBody.copy(fontSize = 18.sp, lineHeight = 20.sp),
                color = if (locked) c.inkMuted else c.ink,
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${planet.name} in ${planet.englishSign()}",
                style = TodayBody.copy(fontFamily = OrbitaraSerifFamily, fontSize = 18.sp, lineHeight = 23.sp),
                color = c.ink,
            )
            val meta = listOfNotNull(
                planet.withinSignDegreeLabel?.takeIf { showDegree },
                if (showHouse && planet.house in 1..12) "House ${planet.house}" else null,
                if (planet.isRetrograde && planet.name.lowercase() !in setOf("rahu", "ketu")) "Retrograde" else null,
            ).joinToString(" · ")
            if (meta.isNotEmpty()) {
                Text(text = meta, style = TodayCaption.copy(fontSize = 12.sp), color = c.inkMuted)
            }
        }
        if (locked) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .border(0.8.dp, c.gold.copy(alpha = 0.4f), RoundedCornerShape(50))
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(OrbitaraIcons.Lock, contentDescription = null, tint = c.gold, modifier = Modifier.size(11.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = "Pro", style = TodayCaption.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = c.gold)
            }
        } else {
            Text(text = "Read", style = TodayCaption.copy(fontSize = 12.sp), color = c.gold)
        }
    }
}

internal sealed class LockedSubject {
    abstract val featureName: String

    data class Planet(val planet: PlanetPosition) : LockedSubject() {
        override val featureName: String get() = "${planet.name} reading"
    }

    data class House(val house: Int) : LockedSubject() {
        override val featureName: String get() = "House $house Analysis"
    }
}

/**
 * What a locked tap shows: the placement itself in full (it is the reader's own sky), and
 * an honest line on what the full reading adds, with the two ways to open it.
 */
@Composable
internal fun LockedPlacementSheet(
    subject: LockedSubject,
    onUnlockPro: () -> Unit,
    onUnlockChart: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = rememberTodayColors()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            // Capped, so a long reading scrolls here instead of pushing the sheet to full height.
            .sheetMaxHeight()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(top = 12.dp, bottom = 28.dp)
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SheetTopBar(onClose = onDismiss)
        Spacer(modifier = Modifier.height(8.dp))

        val (glyph, title, line) = when (subject) {
            is LockedSubject.Planet -> {
                val p = subject.planet
                Triple(
                    NatalWheelRenderer.glyphFor(p.name),
                    "${p.name} in ${p.englishSign()}",
                    listOfNotNull(
                        p.withinSignDegreeLabel,
                        if (p.house in 1..12) "House ${p.house}" else null,
                        if (p.isRetrograde && p.name.lowercase() !in setOf("rahu", "ketu")) "Retrograde" else null,
                    ).joinToString(" · "),
                )
            }
            is LockedSubject.House -> Triple(
                subject.house.toString(),
                "House ${subject.house}",
                com.orbitara.astrology.data.PlanetHouseInterpretations.getHouseOverview(subject.house).title,
            )
        }

        // The planet itself, so the reader sees what the reading is about. A birth chart's Moon is
        // shown whole, because tonight's phase is not theirs.
        val body = (subject as? LockedSubject.Planet)?.planet?.name?.lowercase()
        if (com.orbitara.astrology.ui.components.hasSkyBody(body)) {
            com.orbitara.astrology.ui.components.SkyBody(body!!, moonAngle = 180f)
        } else {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .border(0.8.dp, c.gold.copy(alpha = 0.6f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = glyph,
                    style = com.orbitara.astrology.theme.OrbitaraTitle.copy(fontSize = 40.sp, lineHeight = 46.sp),
                    color = c.ink,
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = TodayBody.copy(fontFamily = OrbitaraSerifFamily, fontSize = 30.sp, lineHeight = 34.sp),
            color = c.ink,
            textAlign = TextAlign.Center,
        )
        if (line.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = line, style = TodayCaption, color = c.inkSecondary, textAlign = TextAlign.Center)
        }

        Spacer(modifier = Modifier.height(22.dp))
        TodayHairline()
        Spacer(modifier = Modifier.height(18.dp))

        val whatYouGet = when (subject) {
            is LockedSubject.Planet -> listOf(
                "What ${subject.planet.name} in ${subject.planet.englishSign()} means for you",
                "How it shows up in work, love and daily life",
                "Its strengths, what to watch, and one thing to try",
            )
            is LockedSubject.House -> listOf(
                "What this part of life looks like for you",
                "The planets working here and how they play out",
                "Strengths, what to watch, and one piece of advice",
            )
        }
        Column(modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth()) {
            TodayEyebrow(text = "The full reading")
            Spacer(modifier = Modifier.height(10.dp))
            whatYouGet.forEach { item ->
                Row(modifier = Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.Top) {
                    Icon(
                        com.orbitara.astrology.ui.components.OrbitaraIcons.Check,
                        contentDescription = null,
                        tint = c.gold,
                        modifier = Modifier.padding(top = 3.dp).size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(text = item, style = TodayBody.copy(fontSize = 16.sp, lineHeight = 23.sp), color = c.ink)
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Sun, Moon, Mercury, Venus and the first ${ChartAccess.FREE_HOUSES} houses are always free.",
                style = TodayCaption.copy(fontSize = 12.sp),
                color = c.inkMuted,
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
        TodayPrimaryPill(text = "Read it with Pro", onClick = onUnlockPro, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(10.dp))
        TodaySecondaryPill(text = "Or buy your birth chart once", onClick = onUnlockChart, modifier = Modifier.fillMaxWidth())
    }
}
