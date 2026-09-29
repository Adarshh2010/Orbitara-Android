package com.orbitara.astrology.ui.profile

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.MysteryBoxKind
import com.orbitara.astrology.data.MysteryBoxReading
import com.orbitara.astrology.data.MysteryBoxes
import com.orbitara.astrology.data.StreakManager
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.home.today.TodaySecondaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Where the box is in its life. */
private enum class BoxPhase { Sealed, Ready, Opening, Revealed, Problem }

/**
 * A streak mystery box.
 *
 * A lacquered casket drawn in perspective on a canvas, with a gold clasp and an engraved orbit
 * on its lid. While the streak is short it sits sealed with the days still to go around the
 * clasp. Once earned, the reader presses and holds the clasp: a gold ring fills, the clasp
 * parts, the lid swings back on its hinge and warm light rises from inside while the server
 * writes the reading. Then a letter rises out of the box and the three secrets arrive one at a
 * time. Opened again later, it goes straight to the letter.
 *
 * Nothing here unlocks anything. The server decides whether the box opens and what it says.
 */
@Composable
fun MysteryBoxScreen(
    kind: MysteryBoxKind,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()
    val c = rememberTodayColors()
    val scope = rememberCoroutineScope()
    val reduceMotion = LocalMotionPreferences.current.reduceMotion
    val streak = StreakManager.streakState.value.currentStreak

    BackHandler(onBack = onClose)

    val cached = remember(kind) { MysteryBoxes.cached(context, kind) }
    var reading by remember { mutableStateOf(cached) }
    var phase by remember {
        mutableStateOf(
            when {
                cached != null -> BoxPhase.Revealed
                streak >= kind.day -> BoxPhase.Ready
                else -> BoxPhase.Sealed
            }
        )
    }
    var problem by remember { mutableStateOf("") }

    // Animation state for the casket.
    val hold = remember { Animatable(0f) }
    val lid = remember { Animatable(if (cached != null) 1f else 0f) }
    val glow = remember { Animatable(if (cached != null) 1f else 0f) }
    val boxLift = remember { Animatable(if (cached != null) 1f else 0f) }
    val appear = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduceMotion) appear.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }

    val breathe = if (reduceMotion) {
        remember { mutableFloatStateOf(0.5f) }
    } else {
        rememberInfiniteTransition(label = "breathe").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "breatheValue",
        )
    }
    val turn = if (reduceMotion) {
        remember { mutableFloatStateOf(0f) }
    } else {
        rememberInfiniteTransition(label = "chart").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(240_000, easing = LinearEasing), RepeatMode.Restart),
            label = "chartTurn",
        )
    }

    fun startOpening() {
        phase = BoxPhase.Opening
        haptic.play(HapticFeedbackType.Heavy)
        scope.launch {
            // The lid opens partway at once so the press feels answered; it finishes, and the
            // light settles, when the reading is actually here.
            launch { lid.animateTo(0.55f, tween(if (reduceMotion) 0 else 900, easing = FastOutSlowInEasing)) }
            launch { glow.animateTo(0.6f, tween(if (reduceMotion) 0 else 1200)) }
            when (val r = MysteryBoxes.open(context, kind, streak)) {
                is MysteryBoxes.OpenResult.Opened -> {
                    reading = r.reading
                    // Day 15's only reward is this box. Day 30 also pays the compatibility
                    // report, which stays claimable on the roadmap until it is claimed.
                    if (kind == MysteryBoxKind.PERSONALITY) {
                        StreakManager.markMilestonesUnlocked(context, listOf(kind.day))
                    }
                    haptic.play(HapticFeedbackType.Success)
                    launch { glow.animateTo(1f, tween(if (reduceMotion) 0 else 700)) }
                    lid.animateTo(1f, tween(if (reduceMotion) 0 else 800, easing = FastOutSlowInEasing))
                    boxLift.animateTo(1f, tween(if (reduceMotion) 0 else 900, easing = FastOutSlowInEasing))
                    phase = BoxPhase.Revealed
                }
                else -> {
                    problem = when (r) {
                        is MysteryBoxes.OpenResult.Locked ->
                            if (r.daysToGo == 1) "One more day and this box is yours."
                            else "${r.daysToGo} more days and this box is yours."
                        MysteryBoxes.OpenResult.Busy -> "Your box is already opening. Give it a moment."
                        MysteryBoxes.OpenResult.TryTomorrow -> "The box would not open today. It stays yours; try again tomorrow."
                        MysteryBoxes.OpenResult.NeedsChart -> "Add your birth details in Profile first. The box is written from your chart."
                        else -> "The box could not open just now. It stays sealed and yours; try again in a moment."
                    }
                    haptic.play(HapticFeedbackType.Warning)
                    launch { glow.animateTo(0f, tween(500)) }
                    lid.animateTo(0f, tween(if (reduceMotion) 0 else 600, easing = FastOutSlowInEasing))
                    hold.snapTo(0f)
                    phase = BoxPhase.Problem
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OrbitaraTheme.colors.canvas)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = c.inkSecondary)
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "DAY ${kind.day}",
                    style = TextStyle(fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Medium),
                    color = c.gold,
                    modifier = Modifier.padding(end = 20.dp),
                )
            }

            if (phase == BoxPhase.Revealed && reading != null) {
                RevealedLetter(kind = kind, reading = reading!!, animate = cached == null && !reduceMotion, onDone = onClose)
            } else {
                BoxWithConstraints(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    val canHold = phase == BoxPhase.Ready || phase == BoxPhase.Problem && streak >= kind.day
                    Casket(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = appear.value }
                            .semantics {
                                role = Role.Button
                                contentDescription = if (canHold) "Mystery box. Press and hold the seal to open." else "Mystery box, still sealed."
                                if (canHold) onClick(label = "Open the box") { startOpening(); true }
                            }
                            .pointerInput(canHold) {
                                if (!canHold) return@pointerInput
                                detectTapGestures(onPress = {
                                    val job = scope.launch {
                                        haptic.play(HapticFeedbackType.Light)
                                        hold.animateTo(1f, tween(1400, easing = LinearEasing))
                                    }
                                    val released = tryAwaitRelease()
                                    if (hold.value >= 0.999f) {
                                        startOpening()
                                    } else {
                                        job.cancel()
                                        if (released) scope.launch { hold.animateTo(0f, tween(300)) }
                                    }
                                })
                            },
                        gold = c.gold,
                        ink = c.ink,
                        isDark = c.isDark,
                        progress = (streak.toFloat() / kind.day).coerceIn(0f, 1f),
                        sealed = phase == BoxPhase.Sealed,
                        hold = hold.value,
                        lid = lid.value,
                        glow = glow.value,
                        breathe = breathe.value,
                        chartTurn = turn.value,
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp)
                        .padding(bottom = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = kind.label.uppercase(),
                        style = TextStyle(fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Medium),
                        color = c.gold,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = when (phase) {
                            BoxPhase.Sealed -> "Sealed until day ${kind.day}"
                            BoxPhase.Opening -> "Reading your chart…"
                            BoxPhase.Problem -> "Still sealed"
                            else -> "It's yours to open"
                        },
                        style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 30.sp, lineHeight = 36.sp),
                        color = c.ink,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = when (phase) {
                            BoxPhase.Sealed -> {
                                val left = (kind.day - streak).coerceAtLeast(1)
                                "${kind.promise} Keep your streak for ${if (left == 1) "one more day" else "$left more days"}."
                            }
                            BoxPhase.Opening -> "Written once, from your own chart, and kept for you."
                            BoxPhase.Problem -> problem
                            else -> "${kind.promise} Press and hold the seal."
                        },
                        style = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
                        color = c.inkSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(max = 420.dp),
                    )
                    if (phase == BoxPhase.Problem && streak >= kind.day) {
                        Spacer(modifier = Modifier.height(18.dp))
                        TodaySecondaryPill(text = "Try again", onClick = { startOpening() })
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────── the casket

/**
 * The casket, in one-point perspective. World units: x across the front (-1..1), z from the
 * front (0) to the back (1), up from the box's mouth. The lid is a plate hinged on the back
 * edge; [lid] 0..1 swings it from shut to about 110 degrees open.
 */
@Composable
private fun Casket(
    modifier: Modifier,
    gold: Color,
    ink: Color,
    isDark: Boolean,
    progress: Float,
    sealed: Boolean,
    hold: Float,
    lid: Float,
    glow: Float,
    breathe: Float,
    chartTurn: Float,
) {
    val lacquer = Color(0xFF15131B)
    val lacquerLight = Color(0xFF221F2A)
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val halfW = size.minDimension * 0.30f
        val frontH = halfW * 0.78f
        val depthPx = halfW * 0.42f
        val unitUp = halfW * 0.95f
        val lidT = 0.13f
        val mouthY = size.height * 0.50f + (if (sealed) 0f else -breathe * 3f)

        // Star-chart ring behind the box, turning very slowly.
        rotate(chartTurn, Offset(cx, mouthY)) {
            val r = size.minDimension * 0.46f
            drawCircle(ink.copy(alpha = 0.06f), r, Offset(cx, mouthY), style = Stroke(1.dp.toPx()))
            drawCircle(ink.copy(alpha = 0.05f), r * 0.86f, Offset(cx, mouthY), style = Stroke(0.8.dp.toPx()))
            for (i in 0 until 72) {
                val a = i * 5.0 * PI / 180.0
                val len = if (i % 6 == 0) 0.07f else 0.03f
                drawLine(
                    ink.copy(alpha = if (i % 6 == 0) 0.10f else 0.05f),
                    Offset(cx + (r * cos(a)).toFloat(), mouthY + (r * sin(a)).toFloat()),
                    Offset(cx + (r * (1 - len) * cos(a)).toFloat(), mouthY + (r * (1 - len) * sin(a)).toFloat()),
                    0.8.dp.toPx(),
                )
            }
        }

        fun p(x: Float, z: Float, up: Float): Offset {
            val f = 1f - 0.22f * z
            return Offset(cx + x * halfW * f, mouthY - z * depthPx - up * unitUp)
        }

        fun quad(a: Offset, b: Offset, cc: Offset, d: Offset) = Path().apply {
            moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(cc.x, cc.y); lineTo(d.x, d.y); close()
        }

        // Soft floor shadow.
        drawOval(
            brush = Brush.radialGradient(
                listOf(Color.Black.copy(alpha = if (isDark) 0.55f else 0.18f), Color.Transparent),
                center = Offset(cx, mouthY + frontH + 6.dp.toPx()),
                radius = halfW * 1.3f,
            ),
            topLeft = Offset(cx - halfW * 1.3f, mouthY + frontH - halfW * 0.12f),
            size = Size(halfW * 2.6f, halfW * 0.34f),
        )

        // Warm light rising from inside, behind everything else above the mouth.
        if (glow > 0f) {
            val beamTop = mouthY - unitUp * 2.2f
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color.Transparent, gold.copy(alpha = 0.22f * glow)),
                    startY = beamTop,
                    endY = mouthY,
                ),
                topLeft = Offset(cx - halfW * 0.78f, beamTop),
                size = Size(halfW * 1.56f, mouthY - beamTop),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(gold.copy(alpha = 0.45f * glow), Color.Transparent),
                    center = Offset(cx, mouthY - depthPx * 0.5f),
                    radius = halfW * 1.25f,
                ),
                radius = halfW * 1.25f,
                center = Offset(cx, mouthY - depthPx * 0.5f),
            )
        }

        val angle = (lid.coerceIn(0f, 1f) * 110f) * (PI / 180f).toFloat()
        val ca = cos(angle)
        val sa = sin(angle)
        // Lid corners, rotated about the hinge at (z = 1, up = 0).
        fun lidPoint(x: Float, dz: Float, dup: Float): Offset {
            val rz = dz * ca - dup * sa
            val ru = -dz * sa + dup * ca
            return p(x, 1f + rz, ru)
        }

        fun drawLid() {
            val fl = lidPoint(-1f, -1f, lidT); val fr = lidPoint(1f, -1f, lidT)
            val bl = lidPoint(-1f, 0f, lidT); val br = lidPoint(1f, 0f, lidT)
            val fbl = lidPoint(-1f, -1f, 0f); val fbr = lidPoint(1f, -1f, 0f)
            // The lining shows once the front edge rises above the hinge on screen, which is
            // when the plate's winding flips.
            val area = (fr.x - fl.x) * (bl.y - fl.y) - (bl.x - fl.x) * (fr.y - fl.y)
            val insideShowing = area > 0f
            // Top plate: the engraved outer face, or the lining once it faces us.
            drawPath(quad(fl, fr, br, bl), if (insideShowing) lacquerLight else lacquer)
            drawPath(quad(fl, fr, br, bl), gold.copy(alpha = 0.75f), style = Stroke(1.2.dp.toPx()))
            if (insideShowing) {
                val lining = quad(
                    lidPoint(-0.86f, -0.9f, lidT), lidPoint(0.86f, -0.9f, lidT),
                    lidPoint(0.86f, -0.1f, lidT), lidPoint(-0.86f, -0.1f, lidT),
                )
                drawPath(lining, gold.copy(alpha = 0.10f * (0.4f + glow)))
                drawPath(lining, gold.copy(alpha = 0.45f), style = Stroke(0.8.dp.toPx()))
            }
            if (!insideShowing) {
                // Engraved orbit on the lid, projected onto the plate.
                for (ring in listOf(0.55f, 0.36f)) {
                    val path = Path()
                    for (i in 0..64) {
                        val t = i / 64f * 2f * PI.toFloat()
                        val x = ring * cos(t)
                        val dz = -0.5f + ring * 0.9f * sin(t)
                        val pt = lidPoint(x, dz, lidT)
                        if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                    }
                    drawPath(path, gold.copy(alpha = 0.45f), style = Stroke(0.9.dp.toPx()))
                }
                val centre = lidPoint(0f, -0.5f, lidT)
                drawCircle(gold.copy(alpha = 0.8f), 2.6.dp.toPx(), centre)
                val planet = lidPoint(0.55f * cos(0.8f), -0.5f + 0.55f * 0.9f * sin(0.8f), lidT)
                drawCircle(gold, 3.2.dp.toPx(), planet)
            }
            // Front band of the lid.
            drawPath(quad(fbl, fbr, fr, fl), lacquerLight)
            drawPath(quad(fbl, fbr, fr, fl), gold.copy(alpha = 0.75f), style = Stroke(1.2.dp.toPx()))
        }

        val lidBehind = angle > (70f * PI / 180f).toFloat()
        if (lidBehind) drawLid()

        // The mouth, lit from inside once the lid lifts.
        if (lid > 0.02f) {
            val m = quad(p(-1f, 0f, 0f), p(1f, 0f, 0f), p(1f, 1f, 0f), p(-1f, 1f, 0f))
            drawPath(m, Color(0xFF0B0A0F))
            drawPath(
                m,
                Brush.verticalGradient(
                    listOf(gold.copy(alpha = 0.55f * glow), gold.copy(alpha = 0.15f * glow)),
                    startY = mouthY - depthPx,
                    endY = mouthY,
                ),
            )
        }

        // Front of the body, on a slightly wider plinth.
        val fTL = p(-1f, 0f, 0f); val fTR = p(1f, 0f, 0f)
        val fBL = Offset(fTL.x, fTL.y + frontH); val fBR = Offset(fTR.x, fTR.y + frontH)
        val plinthH = frontH * 0.11f
        val plinthOut = halfW * 0.05f
        drawRect(
            lacquer,
            topLeft = Offset(fBL.x - plinthOut, fBL.y - plinthH * 0.2f),
            size = Size(fBR.x - fBL.x + plinthOut * 2, plinthH),
        )
        drawRect(
            gold.copy(alpha = 0.7f),
            topLeft = Offset(fBL.x - plinthOut, fBL.y - plinthH * 0.2f),
            size = Size(fBR.x - fBL.x + plinthOut * 2, plinthH),
            style = Stroke(1.dp.toPx()),
        )
        drawPath(quad(fTL, fTR, fBR, fBL), Brush.verticalGradient(listOf(lacquerLight, lacquer), startY = fTL.y, endY = fBL.y))
        drawPath(quad(fTL, fTR, fBR, fBL), gold.copy(alpha = 0.8f), style = Stroke(1.3.dp.toPx()))
        val inset = 7.dp.toPx()
        drawRect(
            gold.copy(alpha = 0.35f),
            topLeft = Offset(fTL.x + inset, fTL.y + inset),
            size = Size(fTR.x - fTL.x - inset * 2, frontH - inset * 2),
            style = Stroke(0.8.dp.toPx()),
        )
        // An engraved constellation across the front: fixed stars joined by hairlines.
        val stars = listOf(0.12f to 0.70f, 0.24f to 0.52f, 0.36f to 0.64f, 0.64f to 0.60f, 0.76f to 0.48f, 0.88f to 0.66f)
        val starPts = stars.map { (sx, sy) -> Offset(fTL.x + (fTR.x - fTL.x) * sx, fTL.y + frontH * sy) }
        starPts.zipWithNext().forEachIndexed { i, (a, b) ->
            if (i != 2) drawLine(gold.copy(alpha = 0.35f), a, b, 0.8.dp.toPx())
        }
        starPts.forEach { drawCircle(gold.copy(alpha = 0.7f), 1.8.dp.toPx(), it) }

        if (!lidBehind) drawLid()

        // The clasp: a gold seal with the Orbitara orbit, across the lid and the body.
        val clasp = Offset(cx, fTL.y + frontH * 0.08f)
        val r = halfW * 0.17f
        val part = (lid * 2.2f).coerceIn(0f, 1f)
        if (part < 1f) {
            val shift = part * r * 1.6f
            val a = 1f - part
            for (side in listOf(-1f, 1f)) {
                val centre = Offset(clasp.x + side * shift, clasp.y)
                drawArc(
                    color = lacquer.copy(alpha = a),
                    startAngle = if (side < 0) 90f else -90f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(centre.x - r, centre.y - r),
                    size = Size(r * 2, r * 2),
                )
                drawArc(
                    color = gold.copy(alpha = a),
                    startAngle = if (side < 0) 90f else -90f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(centre.x - r, centre.y - r),
                    size = Size(r * 2, r * 2),
                    style = Stroke(1.6.dp.toPx()),
                )
            }
            if (part == 0f) {
                drawCircle(gold.copy(alpha = 0.7f), r * 0.55f, clasp, style = Stroke(1.dp.toPx()))
                drawCircle(gold, r * 0.16f, clasp)
                drawCircle(gold, r * 0.1f, Offset(clasp.x + r * 0.55f * 0.7f, clasp.y - r * 0.55f * 0.7f))
                // Days earned, or the press-and-hold progress, as a ring around the seal.
                val ringR = r * 1.32f
                drawCircle(gold.copy(alpha = 0.18f), ringR, clasp, style = Stroke(2.dp.toPx()))
                val sweep = 360f * if (sealed) progress else hold
                if (sweep > 0f) {
                    drawArc(
                        color = gold,
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(clasp.x - ringR, clasp.y - ringR),
                        size = Size(ringR * 2, ringR * 2),
                        style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
                if (!sealed && hold == 0f) {
                    drawCircle(gold.copy(alpha = 0.10f + 0.12f * breathe), ringR * (1.15f + 0.08f * breathe), clasp, style = Stroke(1.dp.toPx()))
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────── the letter

@Composable
private fun RevealedLetter(kind: MysteryBoxKind, reading: MysteryBoxReading, animate: Boolean, onDone: () -> Unit) {
    val c = rememberTodayColors()
    val rise = remember { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(Unit) { if (animate) rise.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
    val shape = RoundedCornerShape(22.dp)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = rise.value
                    translationY = (1f - rise.value) * 140.dp.toPx()
                    scaleX = 0.96f + 0.04f * rise.value
                    scaleY = 0.96f + 0.04f * rise.value
                }
                .clip(shape)
                .background(OrbitaraTheme.colors.card)
                .border(1.dp, c.gold.copy(alpha = 0.55f), shape)
                .padding(horizontal = 24.dp, vertical = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LetterSeal(gold = c.gold)
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "DAY ${kind.day} · UNSEALED",
                style = TextStyle(fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Medium),
                color = c.gold,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = reading.title.ifBlank { "Unsealed" },
                style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 30.sp, lineHeight = 36.sp),
                color = c.ink,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(14.dp))
            Staggered(index = 0, animate = animate) {
                Text(
                    text = reading.opening,
                    style = TextStyle(fontSize = 16.sp, lineHeight = 25.sp),
                    color = c.inkSecondary,
                    textAlign = TextAlign.Center,
                )
            }
            reading.secrets.forEachIndexed { i, s ->
                Spacer(modifier = Modifier.height(26.dp))
                Staggered(index = i + 1, animate = animate) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = listOf("I", "II", "III", "IV")[i.coerceAtMost(3)],
                            style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 18.sp),
                            color = c.gold,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(modifier = Modifier.width(28.dp).height(1.dp).background(c.gold.copy(alpha = 0.6f)))
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = s.heading,
                            style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 23.sp, lineHeight = 28.sp),
                            color = c.ink,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = s.text,
                            style = TextStyle(fontSize = 15.5.sp, lineHeight = 24.sp),
                            color = c.ink,
                            textAlign = TextAlign.Start,
                        )
                    }
                }
            }
            reading.closing?.let { closing ->
                Spacer(modifier = Modifier.height(26.dp))
                Staggered(index = reading.secrets.size + 1, animate = animate) {
                    Text(
                        text = closing,
                        style = TextStyle(fontFamily = OrbitaraSerifFamily, fontStyle = FontStyle.Italic, fontSize = 19.sp, lineHeight = 26.sp),
                        color = c.gold,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(22.dp))
        TodayPrimaryPill(text = "Keep it", onClick = onDone, modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth())
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Written once from your chart. It stays here, in your streak.",
            style = TextStyle(fontSize = 12.sp),
            color = c.inkMuted,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Staggered(index: Int, animate: Boolean, content: @Composable () -> Unit) {
    val shown = remember { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (animate) {
            delay(700L + index * 650L)
            shown.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        }
    }
    Box(
        modifier = Modifier.graphicsLayer {
            alpha = shown.value
            translationY = (1f - shown.value) * 14.dp.toPx()
        }
    ) { content() }
}

/** A small wax-seal mark at the head of the letter: the clasp, pressed flat. */
@Composable
private fun LetterSeal(gold: Color) {
    Canvas(modifier = Modifier.size(46.dp)) {
        val ctr = Offset(size.width / 2f, size.height / 2f)
        val r = size.minDimension / 2f
        drawCircle(gold.copy(alpha = 0.14f), r, ctr)
        drawCircle(gold, r - 1.dp.toPx(), ctr, style = Stroke(1.2.dp.toPx()))
        drawCircle(gold.copy(alpha = 0.7f), r * 0.55f, ctr, style = Stroke(1.dp.toPx()))
        drawCircle(gold, r * 0.14f, ctr)
        drawCircle(gold, r * 0.09f, Offset(ctr.x + r * 0.39f, ctr.y - r * 0.39f))
    }
}
