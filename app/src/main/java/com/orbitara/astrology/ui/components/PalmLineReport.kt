package com.orbitara.astrology.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.PalmReadingResult
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.ui.home.today.*
import com.orbitara.astrology.utils.LocalMotionPreferences

/** The photo and annotation share the same aspect ratio and bounds, with no crop or mirroring. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PalmLineReport(result: PalmReadingResult, photo: Bitmap?, modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    val reducedMotion = LocalMotionPreferences.current.reduceMotion
    val labels = listOf("Life line", "Heart line", "Head line", "Mounts")
    val ids = listOf("life", "heart", "head", "mounts")
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var showLines by rememberSaveable { mutableStateOf(true) }
    val trace = result.traces.firstOrNull { it.id == ids[selected] }
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(trace, showLines, reducedMotion) {
        reveal.snapTo(if (reducedMotion) 1f else 0f)
        if (!reducedMotion) reveal.animateTo(1f, tween(650))
    }
    Column(modifier.fillMaxWidth().background(OrbitaraTheme.colors.canvas), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        TodayEyebrow("Your palm, in detail")
        if (photo != null) {
            Box(Modifier.fillMaxWidth().aspectRatio(photo.width.toFloat() / photo.height)
                .clip(RoundedCornerShape(24.dp))) {
                Image(photo.asImageBitmap(), "Your palm photograph", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                if (showLines && trace != null) {
                    Canvas(Modifier.matchParentSize()) {
                        val path = Path().apply {
                            trace.points.forEachIndexed { i, point ->
                                if (i == 0) moveTo(point[0] * size.width, point[1] * size.height)
                                else lineTo(point[0] * size.width, point[1] * size.height)
                            }
                        }
                        val measure = PathMeasure().apply { setPath(path, false) }
                        val visible = Path()
                        measure.getSegment(0f, measure.length * reveal.value, visible, true)
                        // A fine dark keyline preserves contrast on every skin tone.
                        drawPath(visible, androidx.compose.ui.graphics.Color.Black.copy(alpha = .65f), style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
                        drawPath(visible, c.gold, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                    }
                }
            }
            if (result.traces.isNotEmpty()) {
                TodaySecondaryPill(if (showLines) "View original photo" else "Show line guide", onClick = { showLines = !showLines })
            }
        }
        FlowRow(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            labels.forEachIndexed { index, label ->
                val active = selected == index
                Text(label, style = TodayCaption, color = if (active) OrbitaraTheme.colors.canvas else c.ink,
                    modifier = Modifier.clip(RoundedCornerShape(50))
                        .background(if (active) c.ink else c.ink.copy(alpha = .06f))
                        .selectable(active, role = Role.Tab, onClick = { selected = index })
                        .heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 15.dp))
            }
        }
        Text(labels[selected], style = com.orbitara.astrology.theme.OrbitaraRitual.copy(fontSize = 28.sp, lineHeight = 34.sp), color = c.ink)
        Text(listOf(result.lifeLine, result.heartLine, result.headLine, result.mounts)[selected],
            style = TodayBody.copy(fontSize = 18.sp, lineHeight = 28.sp), color = c.ink)
        Text(if (trace != null) "The line guide is an approximate AI annotation of your photo. The reading is a traditional interpretation."
            else "No line guide is available for this area. The reading describes what could be seen in your photo.",
            style = TodayCaption, color = c.inkSecondary)
        TodayHairline()
        OrbitaraLockup(iconSize = 14.dp, textColor = c.inkMuted, markColor = c.gold)
    }
}
