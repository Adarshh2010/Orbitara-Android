package com.orbitara.astrology.ui.natal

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
import com.orbitara.astrology.utils.LocalMotionPolicy
import com.orbitara.astrology.utils.NatalWheelRenderer
import com.orbitara.astrology.utils.rememberHapticFeedback
import com.orbitara.astrology.ui.components.OrbitaraIcons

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
        append(" Tap a planet or a house to read it.")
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
    birthTimeUnknown: Boolean,
    onAskOracle: (String) -> Unit,
    modifier: Modifier = Modifier,
    showStyleToggle: Boolean = true,
    showPlacements: Boolean = true,
    externalSelection: PlanetPosition? = null,
    externalSelectionKey: Int = 0,
) {
    val haptic = rememberHapticFeedback()
    val c = rememberTodayColors()
    val unlocked = ChartAccess.unlocked
    // The wheel, the list and the reading sheets use the seasonal zodiac, so their signs
    // match the rest of the app; the North Indian chart keeps the frame it is drawn in.
    val western = remember(chart, birthDate) { chart.westernView(birthDate) }
    val bodies = remember(western) { western.plottableBodies().filter { it.longitude != 0.0 } }
    val kundaliBodies = remember(chart) { chart.plottableBodies().filter { it.longitude != 0.0 } }
    val locked = remember(western, unlocked) { ChartAccess.lockedBodies(western, unlocked) }

    var style by rememberSaveable { mutableStateOf("wheel") }
    var selectedName by remember { mutableStateOf<String?>(null) }
    var openPlanet by remember { mutableStateOf<PlanetPosition?>(null) }
    var openHouse by remember { mutableStateOf<Int?>(null) }
    var lockedPlanet by remember { mutableStateOf<PlanetPosition?>(null) }
    var lockedHouse by remember { mutableStateOf<Int?>(null) }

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
        style = "wheel"
        onPlanet(bodies.firstOrNull { it.name.equals(wanted.name, true) } ?: wanted)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (showStyleToggle) {
            ChartStyleToggle(style = style, onStyle = {
                haptic.play(HapticFeedbackType.Light)
                style = it
            })
            Spacer(modifier = Modifier.height(10.dp))
        }

        AnimatedContent(
            targetState = style,
            transitionSpec = { fadeIn(tween(280)) togetherWith fadeOut(tween(200)) },
            label = "chartStyle",
        ) { s ->
            if (s == "kundali") {
                NorthIndianKundaliChart(
                    chartData = chart,
                    ascendantIsApproximate = birthTimeUnknown,
                    onHouseSelected = onHouse,
                )
            } else {
                NatalChartWheel(
                    chart = western,
                    selected = selectedName,
                    locked = locked,
                    onPlanetTap = onPlanet,
                    onHouseTap = onHouse,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        // Name the zodiac: the kundali is sidereal and usually sits about one sign earlier
        // than the wheel, which would otherwise read as the app contradicting itself.
        Text(
            text = if (style == "kundali") {
                "${NatalSigns.SYSTEM_VEDIC} signs. Often one sign earlier than Western."
            } else {
                "${NatalSigns.SYSTEM_WESTERN} signs, the ones you already know."
            },
            style = TodayCaption.copy(fontSize = 12.sp),
            color = c.inkSecondary,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        )
        Spacer(modifier = Modifier.height(6.dp))
        WheelLegend()

        if (showPlacements && bodies.isNotEmpty()) {
            Spacer(modifier = Modifier.height(28.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                TodayEyebrow(text = "Your placements")
                Spacer(modifier = Modifier.weight(1f))
                if (!unlocked) {
                    Text(
                        text = "${bodies.size - locked.size} of ${bodies.size} open",
                        style = TodayCaption.copy(fontSize = 12.sp),
                        color = c.inkMuted,
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            TodayHairline()
            bodies.forEach { p ->
                PlacementRow(
                    planet = p,
                    locked = p.name in locked,
                    showHouse = !birthTimeUnknown,
                    onClick = { onPlanet(p) },
                )
                TodayHairline()
            }
        }
    }

    // ── Sheets ──
    openPlanet?.let { planet ->
        ModalBottomSheet(
            onDismissRequest = { openPlanet = null; selectedName = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = OrbitaraTheme.colors.cardElevated,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            dragHandle = null,
        ) {
            PlanetPlacementSheet(
                planet = planet,
                onAskOracle = { prompt -> openPlanet = null; onAskOracle(prompt) },
                onDismiss = { openPlanet = null; selectedName = null },
            )
        }
    }
    openHouse?.let { house ->
        ModalBottomSheet(
            onDismissRequest = { openHouse = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = OrbitaraTheme.colors.cardElevated,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            dragHandle = null,
        ) {
            HousePlacementSheet(
                house = house,
                planetsInHouse = (if (style == "kundali") kundaliBodies else bodies).filter { it.house == house },
                onSelectPlanet = { openHouse = null; onPlanet(it) },
                onAskOracle = { prompt -> openHouse = null; onAskOracle(prompt) },
                onDismiss = { openHouse = null },
            )
        }
    }
    val lockedSubject = lockedPlanet?.let { LockedSubject.Planet(it) } ?: lockedHouse?.let { LockedSubject.House(it) }
    lockedSubject?.let { subject ->
        ModalBottomSheet(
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
private fun ChartStyleToggle(style: String, onStyle: (String) -> Unit) {
    val c = rememberTodayColors()
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.ink.copy(alpha = if (c.isDark) 0.05f else 0.04f))
            .border(0.8.dp, c.hairline, shape)
            .padding(3.dp),
    ) {
        listOf("wheel" to "Wheel", "kundali" to "North Indian").forEach { (key, label) ->
            val on = key == style
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(shape)
                    .background(if (on) OrbitaraTheme.colors.card else Color.Transparent)
                    .then(if (on) Modifier.border(0.8.dp, c.gold.copy(alpha = 0.45f), shape) else Modifier)
                    .clickable { onStyle(key) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = TodayBody.copy(fontSize = 14.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal),
                    color = if (on) c.ink else c.inkMuted,
                )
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
        Text(text = label, style = TodayCaption.copy(fontSize = 11.sp), color = c.inkMuted)
    }
}

@Composable
private fun PlacementRow(
    planet: PlanetPosition,
    locked: Boolean,
    showHouse: Boolean,
    onClick: () -> Unit,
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
            Text(
                text = NatalWheelRenderer.glyphFor(planet.name),
                style = TodayBody.copy(fontSize = 18.sp, lineHeight = 20.sp),
                color = if (locked) c.inkMuted else c.ink,
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${planet.name} in ${planet.englishSign()}",
                style = TodayBody.copy(fontFamily = OrbitaraSerifFamily, fontSize = 19.sp, lineHeight = 23.sp),
                color = c.ink,
            )
            val meta = listOfNotNull(
                planet.withinSignDegreeLabel,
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
                Text(text = "Pro", style = TodayCaption.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold), color = c.gold)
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

        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .border(1.dp, c.gold.copy(alpha = 0.6f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = glyph,
                style = TodayBody.copy(fontFamily = OrbitaraSerifFamily, fontSize = 34.sp, lineHeight = 38.sp),
                color = c.ink,
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = TodayBody.copy(fontFamily = OrbitaraSerifFamily, fontSize = 28.sp, lineHeight = 32.sp),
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
                Row(modifier = Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
                    Box(
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(c.gold),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(text = item, style = TodayBody.copy(fontSize = 15.sp, lineHeight = 21.sp), color = c.ink)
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
