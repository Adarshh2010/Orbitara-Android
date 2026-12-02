package com.orbitara.astrology.ui.compatibility

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.LocalMotionPreferences

private val Settle = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/**
 * The two of them, before the reading: the reader's constellation on the left, and an empty
 * circle that becomes the other person's the moment their birthday is chosen, with a gold thread
 * drawn between. The heights never change, so the form under it does not move.
 */
@Composable
internal fun MatchPair(
    yourSign: String,
    theirSign: String?,
    modifier: Modifier = Modifier,
    yourName: String? = null,
    theirName: String? = null,
) {
    val c = rememberTodayColors()
    val reduce = LocalMotionPreferences.current.reduceMotion
    // Starts from nothing every time, so on the result the thread is drawn in front of the reader.
    val drawn = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(if (reduce && theirSign != null) 1f else 0f) }
    androidx.compose.runtime.LaunchedEffect(theirSign) {
        val to = if (theirSign == null) 0f else 1f
        if (reduce) drawn.snapTo(to) else drawn.animateTo(to, tween(1600, 350, Settle))
    }
    val thread = drawn.value
    Row(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            contentDescription = if (theirSign == null) "You, $yourSign" else "You, $yourSign, and them, $theirSign"
        },
        verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Plate(yourSign)
            Caption(yourSign, yourName)
        }
        Canvas(Modifier.width(44.dp).height(132.dp).clearAndSetSemantics { }) {
            val y = size.height / 2f
            drawLine(c.hairline, Offset(0f, y), Offset(size.width, y), 0.8.dp.toPx())
            if (thread > 0f) drawLine(c.gold, Offset(0f, y), Offset(size.width * thread, y), 1.4.dp.toPx(), StrokeCap.Round)
        }
        AnimatedContent(
            targetState = theirSign,
            transitionSpec = {
                if (reduce) fadeIn(snap()) togetherWith fadeOut(snap())
                else (fadeIn(tween(700, 120)) + scaleIn(tween(900, 120, Settle), initialScale = 0.94f)) togetherWith fadeOut(tween(220))
            },
            modifier = Modifier.weight(1f),
            label = "match_their_sign",
        ) { sign ->
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                if (sign == null) {
                    Canvas(Modifier.fillMaxWidth().height(132.dp)) {
                        drawCircle(c.hairline, radius = 46.dp.toPx(), center = center, style = Stroke(1.dp.toPx()))
                    }
                    Caption("Them")
                } else {
                    Plate(sign)
                    Caption(sign, theirName)
                }
            }
        }
    }
}

@Composable
private fun Plate(sign: String) {
    val c = rememberTodayColors()
    val plate = SkyPlate.forSign(sign)
    Box(Modifier.fillMaxWidth().height(132.dp), contentAlignment = Alignment.Center) {
        if (plate != null) Image(
            painter = painterResource(if (c.isDark) plate.night else plate.day),
            contentDescription = null,
            colorFilter = ColorFilter.tint(c.ink),
            contentScale = ContentScale.Fit,
            alpha = 0.9f,
            modifier = Modifier.fillMaxSize().padding(4.dp),
        )
    }
}

@Composable
private fun Caption(text: String, name: String? = null) {
    val c = rememberTodayColors()
    Spacer(Modifier.height(8.dp))
    if (name != null) Text(
        name,
        style = com.orbitara.astrology.theme.OrbitaraTitle.copy(fontSize = 21.sp, lineHeight = 27.sp),
        color = c.ink,
        maxLines = 1,
        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
    )
    Text(text, style = OrbitaraRitual.copy(fontSize = 18.sp, lineHeight = 24.sp), color = c.inkSecondary, maxLines = 1)
}
