package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.BigThreeReading
import com.orbitara.astrology.data.ChartRevealFacts
import com.orbitara.astrology.data.ReaderFocus
import com.orbitara.astrology.theme.OrbitaraSansFamily
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.utils.LocalMotionPreferences

/** Where the hand-off lands: the gold rule and the ring emblem, in root coordinates. */
data class BigThreeAnchors(val rule: Rect, val emblem: Rect)

private val EmblemSize = 104.dp

/**
 * The Big Three, read as one story in three chapters: Rising, Moon, Sun.
 *
 * Every sign and degree is the cast chart's ([ChartRevealFacts]); every sentence comes from
 * [BigThreeReading], which sources Orbitara's own interpretation libraries. Each chapter opens
 * into its longer read in place and closes again with "Show less". After the three, [focusLine]
 * reads one placement for what the reader said is on their mind, before anything is sold.
 *
 * During the hand-off from the film, [contentAlpha] fades the page in while the film's ring
 * flies into the emblem; [anchorsAlpha] keeps the emblem and the rule hidden until it lands, so
 * the ring and hairline are never drawn twice.
 */
@Composable
fun BigThreeRevealView(
    reading: BigThreeReading,
    facts: ChartRevealFacts,
    onComplete: () -> Unit,
    focusLine: ReaderFocus.Line? = null,
    modifier: Modifier = Modifier,
    contentAlpha: () -> Float = { 1f },
    anchorsAlpha: () -> Float = { 1f },
    onAnchorsPlaced: (BigThreeAnchors) -> Unit = {},
) {
    val c = OrbitaraTheme.colors
    val ink = rememberRevealInk()
    var rule by remember { mutableStateOf(Rect.Zero) }
    var emblem by remember { mutableStateOf(Rect.Zero) }
    val placed by rememberUpdatedState(onAnchorsPlaced)
    LaunchedEffect(rule, emblem) {
        if (!rule.isEmpty && !emblem.isEmpty) placed(BigThreeAnchors(rule, emblem))
    }
    val fade = Modifier.graphicsLayer { alpha = contentAlpha() }

    Box(modifier.fillMaxSize()) {
        Box(Modifier.matchParentSize().then(fade).background(c.canvas))
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            RevealTopBar(fade)
            RevealInputsLine(facts, Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(BandHeight).then(fade))
            RevealRule(Modifier.onGloballyPositioned { rule = it.boundsInRoot() }, alpha = anchorsAlpha)
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                Spacer(Modifier.height(14.dp))
                Spacer(Modifier.size(EmblemSize).align(Alignment.CenterHorizontally)
                    .onGloballyPositioned { emblem = it.boundsInRoot() }
                    .clearAndSetSemantics {}
                    .graphicsLayer { alpha = anchorsAlpha() }
                    .drawBehind {
                        drawResolvedRing(center, size.minDimension / 2f * RING_FACTOR, facts, ink,
                            markerRadius = EmblemMarkerDp * density)
                    })
                Column(fade.fillMaxWidth()) {
                    Spacer(Modifier.height(14.dp))
                    Text("Your Big Three", fontFamily = OrbitaraSerifFamily, fontSize = 40.sp, lineHeight = 44.sp,
                        color = c.textPrimary, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).semantics { heading() })
                    Spacer(Modifier.height(8.dp))
                    Text("How you arrive, what you keep to yourself, and what drives you. Read them in that order.",
                        fontFamily = OrbitaraSansFamily, fontSize = 15.sp, lineHeight = 23.sp, color = c.textSecondary,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp))
                    Spacer(Modifier.height(28.dp))
                    reading.chapters.forEachIndexed { index, chapter ->
                        if (index > 0) {
                            Box(Modifier.padding(horizontal = 24.dp, vertical = 28.dp).fillMaxWidth().height(.7.dp).background(c.separator))
                        }
                        BigThreeChapter(chapter, index)
                    }
                    focusLine?.let { line ->
                        Box(Modifier.padding(horizontal = 24.dp, vertical = 28.dp).fillMaxWidth().height(.7.dp).background(c.separator))
                        FocusPlacement(line)
                    }
                    Spacer(Modifier.height(28.dp))
                    Spacer(Modifier.height(24.dp))
                }
            }
            Box(fade.fillMaxWidth().background(c.canvas).padding(horizontal = 24.dp, vertical = 12.dp)) {
                TodayPrimaryPill("Continue", onComplete, Modifier.fillMaxWidth())
            }
        }
    }
}

/** One placement for the reader's chosen topic, in the chapters' own type. */
@Composable
private fun FocusPlacement(line: ReaderFocus.Line) {
    val c = OrbitaraTheme.colors
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Text("ON YOUR MIND · ${line.topic.label.uppercase()}",
            fontFamily = OrbitaraSansFamily, fontSize = 12.sp, letterSpacing = 1.6.sp, color = c.accentGold,
            modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(12.dp))
        Text(line.placement, fontFamily = OrbitaraSerifFamily, fontSize = 34.sp, lineHeight = 40.sp, color = c.textPrimary)
        Spacer(Modifier.height(16.dp))
        Text(line.lead, fontFamily = OrbitaraSerifFamily, fontSize = 24.sp, lineHeight = 31.sp, color = c.textPrimary)
        Spacer(Modifier.height(10.dp))
        Text(line.body, fontFamily = com.orbitara.astrology.theme.OrbitaraNoteFamily, fontSize = 18.sp, lineHeight = 28.sp, color = c.textPrimary)
    }
}

@Composable
private fun BigThreeChapter(chapter: BigThreeReading.Chapter, index: Int) {
    val c = OrbitaraTheme.colors
    val reduceMotion = LocalMotionPreferences.current.reduceMotion
    var expanded by rememberSaveable(chapter.point) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Text("${listOf("I", "II", "III")[index.coerceIn(0, 2)]}   ${chapter.point.label.uppercase()}",
            fontFamily = OrbitaraSansFamily, fontSize = 12.sp, letterSpacing = 1.6.sp, color = c.accentGold,
            modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(4.dp))
        Text(chapter.role, fontFamily = OrbitaraSansFamily, fontSize = 15.sp, lineHeight = 22.sp, color = c.textSecondary)
        Spacer(Modifier.height(12.dp))
        if (chapter.sign != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Text(chapter.sign, fontFamily = OrbitaraSerifFamily, fontSize = 44.sp, lineHeight = 48.sp, color = c.textPrimary)
                chapter.secondaryName?.let {
                    Text("  ·  $it", fontFamily = OrbitaraSerifFamily, fontSize = 21.sp, lineHeight = 29.sp,
                        color = c.textSecondary, modifier = Modifier.padding(bottom = 5.dp))
                }
                Spacer(Modifier.weight(1f))
                chapter.degree?.let {
                    Text(it, style = RevealTabular.copy(fontSize = 15.sp), color = c.textSecondary, modifier = Modifier.padding(bottom = 8.dp))
                }
            }
        } else {
            Text("Not yet known", fontFamily = OrbitaraSerifFamily, fontSize = 30.sp, lineHeight = 35.sp, color = c.textSecondary)
        }
        Spacer(Modifier.height(4.dp))
        Text(chapter.mechanism, fontFamily = OrbitaraSansFamily, fontSize = 15.sp, lineHeight = 22.sp, color = c.textSecondary)
        Spacer(Modifier.height(16.dp))
        Text(chapter.lead, fontFamily = OrbitaraSerifFamily, fontSize = 24.sp, lineHeight = 31.sp, color = c.textPrimary)
        if (chapter.summary.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(chapter.summary, fontFamily = com.orbitara.astrology.theme.OrbitaraNoteFamily, fontSize = 18.sp, lineHeight = 28.sp, color = c.textPrimary)
        }
        chapter.notes.forEach { note ->
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.Top) {
                Box(Modifier.padding(top = 4.dp).width(2.dp).height(14.dp).background(c.accentGold))
                Spacer(Modifier.width(10.dp))
                Text(note, fontFamily = OrbitaraSansFamily, fontSize = 15.sp, lineHeight = 22.sp, color = c.textSecondary)
            }
        }
        if (chapter.hasDetails) {
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = { expanded = !expanded }, contentPadding = PaddingValues(horizontal = 0.dp),
                modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (expanded) "Show less" else "Read more about your ${chapter.point.label}",
                    fontFamily = OrbitaraSansFamily, fontSize = 15.sp, color = c.accentGold)
            }
            AnimatedVisibility(
                visible = expanded,
                enter = if (reduceMotion) EnterTransition.None else expandVertically(tween(420)) + fadeIn(tween(320, delayMillis = 100)),
                exit = if (reduceMotion) ExitTransition.None else shrinkVertically(tween(320)) + fadeOut(tween(180)),
            ) {
                Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    chapter.details.forEach { section ->
                        Spacer(Modifier.height(16.dp))
                        Text(section.heading.uppercase(), fontFamily = OrbitaraSansFamily, fontSize = 12.sp,
                            letterSpacing = 1.3.sp, color = c.accentGold, modifier = Modifier.semantics { heading() })
                        if (section.body.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(section.body, fontFamily = com.orbitara.astrology.theme.OrbitaraNoteFamily, fontSize = 18.sp, lineHeight = 28.sp, color = c.textPrimary)
                        }
                        section.bullets.forEach { bullet ->
                            Spacer(Modifier.height(6.dp))
                            Row {
                                Text("—", fontFamily = OrbitaraSansFamily, fontSize = 16.sp, lineHeight = 25.sp, color = c.accentGold)
                                Spacer(Modifier.width(10.dp))
                                Text(bullet, fontFamily = OrbitaraSansFamily, fontSize = 16.sp, lineHeight = 25.sp, color = c.textPrimary)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    TextButton(onClick = { expanded = false }, contentPadding = PaddingValues(horizontal = 0.dp),
                        modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Show less", fontFamily = OrbitaraSansFamily, fontSize = 15.sp, color = c.accentGold)
                    }
                }
            }
        }
    }
}
