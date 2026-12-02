package com.orbitara.astrology.ui.home.today

import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.Role
import com.orbitara.astrology.theme.pressable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.R
import com.orbitara.astrology.data.LocalMoonSky
import com.orbitara.astrology.theme.OrbitaraHeroHeadline
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberOnScreen
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.abs
import kotlin.math.roundToInt
import com.orbitara.astrology.ui.components.OrbitaraIcons

private val EaseSettle = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/**
 * Tonight's Moon, read from the sky above the user rather than from a table.
 *
 * [sky] is null while it is being computed; [hasLocalHorizon] is false when no real location
 * is known, in which case rise and set times are hidden rather than shown for somewhere else.
 */
@Composable
fun MoonCard(
    sky: LocalMoonSky?,
    modifier: Modifier = Modifier,
    onOpenHistory: () -> Unit = {},
    onAskImpact: (String) -> Unit = {},
    /** The minute the Moon leaves its sign; null leaves the line as phase, sign and rise. */
    stay: com.orbitara.astrology.data.SkyToday.MoonStay? = null,
) {
    val c = rememberTodayColors()
    Column(modifier.fillMaxWidth()) {
        if (sky == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(112.dp)
                        .clip(CircleShape)
                        .background(c.inkMuted.copy(alpha = 0.14f)),
                )
                Spacer(Modifier.width(20.dp))
                SkeletonLines(lines = 3, modifier = Modifier.weight(1f))
            }
            return@Column
        }

        // One idea, said once: tonight's Moon, then two places to go from it. The facts sit on
        // one line under the name of the phase, separated by dots, with no notes beneath.
        val timeFormat = remember { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT) }
        val rises = sky.moonrise?.takeIf { sky.placeLabel.isNotBlank() }?.format(timeFormat)
        val phase = sky.phaseName.lowercase().replaceFirstChar { it.uppercase() }
        // "in Capricorn until 4:12 PM tomorrow": the sign with the minute it ends.
        val inSign = sky.moonSignWestern.takeIf { it.isNotBlank() }?.let { moonSign ->
            "In $moonSign" + (stay?.takeIf { it.sign == moonSign }
                ?.let { " " + com.orbitara.astrology.data.SkyToday.untilPhrase(it.leaves) } ?: "")
        }
        val facts = listOfNotNull("${sky.illuminatedPercent}% lit", rises?.let { "rises $it" })
            .joinToString("  ·  ")
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.semantics(mergeDescendants = true) {
                contentDescription = "Tonight's moon: $phase, ${sky.illuminatedPercent} percent lit" +
                    (inSign?.let { ". $it" } ?: "") + (rises?.let { ". Rises at $it" } ?: "")
            },
        ) {
            MoonTonight(sky)
            Spacer(Modifier.width(22.dp))
            Column(Modifier.weight(1f)) {
                TodayEyebrow("Tonight")
                Spacer(Modifier.height(6.dp))
                Text(
                    text = phase,
                    style = OrbitaraHeroHeadline.copy(fontSize = 30.sp, lineHeight = 34.sp),
                    color = c.ink,
                )
                if (inSign != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = inSign,
                        style = com.orbitara.astrology.theme.OrbitaraRitual.copy(fontSize = 18.sp, lineHeight = 24.sp),
                        color = c.ink,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = facts,
                    style = TodayCaption.copy(fontSize = 15.sp, lineHeight = 21.sp, fontFeatureSettings = "lnum, tnum"),
                    color = c.inkSecondary,
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        MoonLinkRow("What tonight means for you") { onAskImpact(moonImpactQuestion(sky)) }
        MoonLinkRow("The Moon, night by night", onClick = onOpenHistory)
    }
}

/** Tonight's Moon in NASA's own frames: the light crosses the disc once, then rests. */
@Composable
private fun MoonTonight(sky: LocalMoonSky) {
    val reduce = LocalMotionPreferences.current.reduceMotion
    val onScreen = rememberOnScreen()
    val target = sky.filmAngle
    val angle = remember { Animatable(if (reduce || onScreen.seen) target else 0f) }
    LaunchedEffect(target, reduce, onScreen.seen) {
        if (reduce) angle.snapTo(target) else if (onScreen.seen) angle.animateTo(target, tween(2200, easing = EaseSettle))
    }
    MoonFilm(elongation = { angle.value }, size = 112.dp, modifier = onScreen.modifier)
}

/** One way on from the Moon: its name and a chevron, between hairlines. */
@Composable
private fun MoonLinkRow(title: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    TodayHairline()
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .pressable(role = Role.Button, onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { MoonLinkLabel(title) }
}

@Composable
private fun RowScope.MoonLinkLabel(title: String) {
    val c = rememberTodayColors()
    Text(
        title,
        style = com.orbitara.astrology.theme.OrbitaraTitle.copy(fontSize = 21.sp, lineHeight = 27.sp),
        color = c.ink,
        modifier = Modifier.weight(1f),
    )
    Spacer(Modifier.width(12.dp))
    Icon(OrbitaraIcons.ChevronRight, contentDescription = null, tint = c.gold, modifier = Modifier.size(18.dp))
}

/** The question sent to the astrologer, in the words a person would use. */
fun moonImpactQuestion(sky: LocalMoonSky): String = buildString {
    append("Tonight's Moon is ${sky.phaseName.lowercase()}")
    if (sky.moonSignWestern.isNotBlank()) append(" in ${sky.moonSignWestern}")
    append(". How does it affect me, and what should I do with it?")
}
