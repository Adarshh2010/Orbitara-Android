package com.orbitara.astrology.ui.explore

import com.orbitara.astrology.ui.components.sheetMaxHeight

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.R
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.OrbitaraIcons
import com.orbitara.astrology.utils.LocalMotionPreferences
import kotlin.math.PI
import kotlin.math.sin

private enum class SanctuaryPanel { Timer, Volume, Guide, Needs }
private val ToneTitles = listOf("Rest", "Unwind", "Connection", "Focus", "Let go", "Stillness", "Reset")

/** A quiet player first; the library and explanations are secondary, reachable without losing playback. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SoundSanctuaryContent(
    selected: Int, timer: Int, elapsed: Int, playing: Boolean, finished: Boolean,
    phase: Int, breath: () -> Float, volume: Float, premium: Boolean,
    onClose: () -> Unit, onSelect: (Int) -> Unit, onPlayPause: () -> Unit,
    onTimer: (Int) -> Unit, onVolume: (Float) -> Unit, modifier: Modifier = Modifier,
    playbackError: String? = null,
) {
    val c = OrbitaraTheme.colors
    val tone = SanctuaryTones[selected]
    val reduced = LocalMotionPreferences.current.reduceMotion
    val largeText = LocalDensity.current.fontScale > 1.35f
    val configuration = LocalConfiguration.current
    val coverHeight = when {
        configuration.screenHeightDp < 600 -> 112.dp
        configuration.screenWidthDp >= 600 -> 216.dp
        else -> 168.dp
    }
    var panel by rememberSaveable { mutableStateOf<SanctuaryPanel?>(null) }
    // Which tone the guide is about: the playing one, or the one whose ⓘ was tapped.
    var guideIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    LaunchedEffect(panel) { if (panel != SanctuaryPanel.Guide) guideIndex = null }
    val locked = selected >= SanctuaryFreeTones && !premium
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    CompositionLocalProvider(LocalTextStyle provides LocalTextStyle.current.copy(textDirection = TextDirection.Content)) {
    Surface(modifier.fillMaxSize(), color = c.canvas) {
    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClose) { Icon(if (rtl) OrbitaraIcons.ChevronRight else OrbitaraIcons.ChevronLeft, "Back", tint = c.textPrimary, modifier = Modifier.size(21.dp)) }
            Text("Sound Sanctuary", fontFamily = OrbitaraSansFamily, fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp, color = c.textPrimary, modifier = Modifier.weight(1f))
            IconButton({ panel = SanctuaryPanel.Guide }) {
                Icon(OrbitaraIcons.Info, "Listening guide", tint = c.textSecondary, modifier = Modifier.size(21.dp))
            }
        }
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 24.dp)) {
                Spacer(Modifier.height(12.dp))
                Image(painterResource(R.drawable.sanctuary_water), contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(coverHeight).clip(RoundedCornerShape(24.dp)))
                Spacer(Modifier.height(20.dp))
                AnimatedContent(selected, transitionSpec = {
                    if (reduced) EnterTransition.None togetherWith ExitTransition.None
                    else fadeIn(tween(320, delayMillis = 90)) togetherWith fadeOut(tween(180)) using SizeTransform(clip = false)
                }, label = "sanctuary_tone") { index ->
                    Column {
                        if (largeText) Column {
                            Text(ToneTitles[index], fontFamily = OrbitaraSerifFamily, fontSize = 30.sp, lineHeight = 36.sp,
                                color = c.textPrimary)
                            Spacer(Modifier.height(5.dp))
                            Text("${SanctuaryTones[index].hz} Hz", fontFamily = OrbitaraMonoFamily, fontSize = 15.sp, color = c.accentGold)
                        } else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(ToneTitles[index], fontFamily = OrbitaraSerifFamily, fontSize = 30.sp, lineHeight = 34.sp,
                                color = c.textPrimary, modifier = Modifier.weight(1f))
                            Text("${SanctuaryTones[index].hz} Hz", fontFamily = OrbitaraMonoFamily,
                                fontSize = 15.sp, color = c.accentGold)
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(SanctuaryTones[index].oneLine, fontFamily = OrbitaraSansFamily, fontSize = 15.sp,
                            lineHeight = 22.sp, color = c.textSecondary)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton({ panel = SanctuaryPanel.Timer }, modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(OrbitaraIcons.Clock, null, tint = c.textSecondary, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.height(5.dp))
                            Text(if (timer == 0) "No timer" else "$timer min", color = c.textPrimary,
                                fontFamily = OrbitaraSansFamily, fontSize = 13.sp)
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.size(64.dp).clip(CircleShape).background(c.textPrimary)
                        .pressable(haptic = null, debounceMs = 0L, onClick = onPlayPause), contentAlignment = Alignment.Center) {
                        Icon(if (locked) OrbitaraIcons.Lock else if (playing) OrbitaraIcons.Pause else OrbitaraIcons.Play,
                            contentDescription = when {
                                locked -> "Open this tone with Pro"
                                playing -> "Pause sound"
                                finished -> "Start again"
                                elapsed > 0 -> "Resume sound"
                                else -> "Play sound"
                            }, tint = c.canvas, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    TextButton({ panel = SanctuaryPanel.Volume }, modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(if (volume == 0f) OrbitaraIcons.VolumeOff else OrbitaraIcons.Volume, null,
                                tint = c.textSecondary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.height(5.dp))
                            Text("Volume", color = c.textPrimary, fontFamily = OrbitaraSansFamily, fontSize = 13.sp)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                val status = when {
                        playbackError != null -> playbackError
                        finished -> "Session complete"
                        playing -> SanctuaryBreathPhases[phase]
                        elapsed > 0 -> "Paused"
                        else -> "Ready to listen"
                    }
                val clock = if (timer == 0) sanctuaryClock(elapsed) else "${sanctuaryClock(timer * 60 - elapsed)} remaining"
                if (largeText) Column(Modifier.fillMaxWidth()) {
                    Text(status, fontFamily = OrbitaraSansFamily, fontSize = 12.sp, color = c.textSecondary,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    Spacer(Modifier.height(6.dp))
                    Text(clock, fontFamily = OrbitaraMonoFamily, fontSize = 12.sp, color = c.textSecondary)
                } else Row(Modifier.fillMaxWidth().heightIn(min = 30.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(status, fontFamily = OrbitaraSansFamily, fontSize = 12.sp, color = c.textSecondary,
                        modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite })
                    Text(clock,
                        fontFamily = OrbitaraMonoFamily, fontSize = 12.sp, color = c.textSecondary)
                }
                // A single line follows the breathing exercise. It is not a simulated audio spectrum.
                if (playing) BreathingTrace(breath, true, Modifier.fillMaxWidth().height(32.dp))
                else Spacer(Modifier.height(32.dp))
                Spacer(Modifier.height(18.dp))
                if (largeText) Column(Modifier.fillMaxWidth()) {
                    Text("Choose a tone", fontFamily = OrbitaraSansFamily, fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                    TextButton({ panel = SanctuaryPanel.Needs }, contentPadding = PaddingValues(horizontal = 0.dp)) {
                        Text("Find a tone", fontFamily = OrbitaraSansFamily, fontSize = 13.sp, color = c.accentGold)
                    }
                } else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Choose a tone", fontFamily = OrbitaraSansFamily, fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold, color = c.textPrimary, modifier = Modifier.weight(1f))
                    TextButton({ panel = SanctuaryPanel.Needs }, contentPadding = PaddingValues(horizontal = 0.dp),
                        modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Find a tone", fontFamily = OrbitaraSansFamily, fontSize = 13.sp, color = c.accentGold)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.card).selectableGroup()) {
                    SanctuaryTones.forEachIndexed { index, item ->
                        val active = index == selected
                        val requiresPro = index >= SanctuaryFreeTones && !premium
                        Row(Modifier.fillMaxWidth()
                            .background(if (active) c.accentGold.copy(alpha = .06f) else c.card)
                            .selectable(active, role = Role.RadioButton, onClick = { onSelect(index) })
                            .semantics { if (requiresPro) stateDescription = "Requires Pro" }
                            .padding(start = 16.dp, end = 6.dp, top = 9.dp, bottom = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${item.hz}", fontFamily = OrbitaraMonoFamily, fontSize = 15.sp,
                                color = if (active) c.accentGold else c.textSecondary, modifier = Modifier.widthIn(min = 48.dp))
                            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(ToneTitles[index], fontFamily = OrbitaraSansFamily, fontSize = 16.sp,
                                        lineHeight = 21.sp, fontWeight = FontWeight.Medium, color = c.textPrimary,
                                        modifier = Modifier.weight(1f, fill = false))
                                    // Pro sits with the name, the same on every locked row.
                                    if (requiresPro) {
                                        Spacer(Modifier.width(8.dp))
                                        Text("PRO", fontFamily = OrbitaraSansFamily, fontSize = 12.sp, lineHeight = 16.sp,
                                            fontWeight = FontWeight.SemiBold, letterSpacing = .8.sp, color = c.accentGold,
                                            modifier = Modifier.border(.8.dp, c.accentGold.copy(alpha = .5f), RoundedCornerShape(4.dp))
                                                .padding(horizontal = 5.dp, vertical = 1.dp))
                                    }
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(item.moments.first(), fontFamily = OrbitaraSansFamily, fontSize = 12.sp,
                                    lineHeight = 17.sp, color = c.textSecondary)
                            }
                            // One trailing slot, the same width on every row: the tick on the
                            // tone that is on, an ⓘ for the guide on every other one.
                            Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                                if (active) {
                                    Icon(OrbitaraIcons.Check, "Selected tone", tint = c.accentGold, modifier = Modifier.size(18.dp))
                                } else {
                                    IconButton(onClick = { guideIndex = index; panel = SanctuaryPanel.Guide }, modifier = Modifier.size(44.dp)) {
                                        Icon(OrbitaraIcons.Info, "About ${item.hz} Hz", tint = c.textSecondary, modifier = Modifier.size(19.dp))
                                    }
                                }
                            }
                        }
                        if (index < SanctuaryTones.lastIndex) HorizontalDivider(Modifier.padding(start = 74.dp), thickness = .5.dp, color = c.separator)
                    }
                }
                Spacer(Modifier.height(20.dp))
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { panel = SanctuaryPanel.Guide }
                    .padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(OrbitaraIcons.Headphones, null, tint = c.textSecondary, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("About your listening session", fontFamily = OrbitaraSansFamily, fontSize = 15.sp,
                        color = c.textSecondary, modifier = Modifier.weight(1f))
                    Icon(if (rtl) OrbitaraIcons.ChevronLeft else OrbitaraIcons.ChevronRight, null, tint = c.textSecondary, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.height(32.dp))
            }
        }
    }
    }
    panel?.let { shown ->
        ModalBottomSheet(dragHandle = { com.orbitara.astrology.ui.components.OrbitaraSheetHandle(roomy = true) }, onDismissRequest = { panel = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = c.card, contentColor = c.textPrimary, shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(when (shown) {
                        SanctuaryPanel.Timer -> "Sleep timer"
                        SanctuaryPanel.Volume -> "Listening volume"
                        SanctuaryPanel.Guide -> "Your listening guide"
                        SanctuaryPanel.Needs -> "What do you need?"
                    }, fontFamily = OrbitaraSansFamily, fontWeight = FontWeight.SemiBold, fontSize = 21.sp,
                        color = c.textPrimary, modifier = Modifier.weight(1f))
                    TextButton({ panel = null }) { Text("Done", fontFamily = OrbitaraSansFamily, color = c.accentGold) }
                }
                Spacer(Modifier.height(12.dp))
                Column(Modifier.fillMaxWidth().sheetMaxHeight().verticalScroll(rememberScrollState()).padding(bottom = 28.dp)) {
                when (shown) {
                    SanctuaryPanel.Timer -> {
                        Text("The tone stops when your time is up.", fontFamily = OrbitaraSansFamily, fontSize = 15.sp,
                            lineHeight = 22.sp, color = c.textSecondary)
                        Spacer(Modifier.height(14.dp))
                        Column(Modifier.selectableGroup()) {
                            SanctuaryTimers.forEach { minutes ->
                                SheetChoice(if (minutes == 0) "No timer" else "$minutes minutes", minutes == timer) {
                                    onTimer(minutes); panel = null
                                }
                            }
                        }
                    }
                    SanctuaryPanel.Volume -> {
                        Text("Start low and find a comfortable level.", fontFamily = OrbitaraSansFamily,
                            fontSize = 15.sp, lineHeight = 22.sp, color = c.textSecondary)
                        Spacer(Modifier.height(20.dp))
                        Slider(volume, onVolume, modifier = Modifier.semantics { contentDescription = "Sound volume" },
                            colors = SliderDefaults.colors(thumbColor = c.textPrimary, activeTrackColor = c.textPrimary,
                                inactiveTrackColor = c.separatorOpaque))
                        Spacer(Modifier.height(12.dp))
                    }
                    SanctuaryPanel.Needs -> {
                        SanctuaryNeeds.forEach { (need, hz) ->
                            val index = SanctuaryTones.indexOfFirst { it.hz == hz }
                            Row(Modifier.fillMaxWidth().clickable { onSelect(index); panel = null }
                                .heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(need, fontFamily = OrbitaraSansFamily, fontSize = 16.sp,
                                    color = c.textPrimary, modifier = Modifier.weight(1f))
                                Text(if (index >= SanctuaryFreeTones && !premium) "$hz Hz · Pro" else "$hz Hz",
                                    fontFamily = OrbitaraSansFamily, fontSize = 12.sp, color = c.textSecondary)
                            }
                            HorizontalDivider(color = c.separator, thickness = .5.dp)
                        }
                    }
                    SanctuaryPanel.Guide -> {
                        val tone = SanctuaryTones[guideIndex ?: selected]
                        GuideSection("${tone.hz} Hz · ${tone.name}", tone.ritual)
                        GuideSection("Good moments for this tone", tone.moments.joinToString("\n"))
                        GuideSection("The breathing rhythm", "Four seconds in, hold, out, rest. Follow the line while you listen, or simply breathe at your own pace.")
                        GuideSection("Where it comes from", tone.story)
                        GuideSection(tone.evidence.label, tone.evidenceNote)
                        Text("Cover: NASA Earth Observatory / ocean surface, Red Sea.", fontFamily = OrbitaraSansFamily,
                            fontSize = 12.sp, lineHeight = 19.sp, color = c.textSecondary)
                    }
                }
                }
            }
        }
    }
}
}

@Composable
private fun SheetChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = OrbitaraTheme.colors
    Row(Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton, onClick = onClick)
        .heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontFamily = OrbitaraSansFamily, fontSize = 16.sp, color = c.textPrimary, modifier = Modifier.weight(1f))
        if (selected) Icon(OrbitaraIcons.Check, "Selected", tint = c.accentGold, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun GuideSection(title: String, body: String) {
    val c = OrbitaraTheme.colors
    Text(title, fontFamily = OrbitaraSansFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 23.sp, color = c.textPrimary)
    Spacer(Modifier.height(8.dp))
    Text(body, fontFamily = OrbitaraSansFamily, fontSize = 15.sp, lineHeight = 25.sp, color = c.textSecondary)
    Spacer(Modifier.height(24.dp))
}

@Composable
private fun BreathingTrace(breath: () -> Float, playing: Boolean, modifier: Modifier) {
    val c = OrbitaraTheme.colors
    Canvas(modifier.clearAndSetSemantics {}) {
        val amplitude = if (playing) (3f + 8f * breath()).dp.toPx() else 2.dp.toPx()
        val path = Path()
        for (i in 0..100) {
            val t = i / 100f
            val x = size.width * t
            val y = size.height / 2 + sin(t * 2 * PI).toFloat() * amplitude * sin(t * PI).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, c.accentGold.copy(alpha = if (playing) .65f else .22f), style = Stroke(.8.dp.toPx(), cap = StrokeCap.Round))
    }
}
