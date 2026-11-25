package com.orbitara.astrology.ui.premium

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.OrbitaraEyebrow
import com.orbitara.astrology.theme.OrbitaraSansFamily
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.LocalMotionPreferences
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * The shared paywall kit: one hero, one feature list, one plan card and one button, used by
 * Pro and by the three one-time reports so every purchase in Orbitara feels like the same
 * product. Nothing here glitters: the motion is an orrery keeping real time, a gold rule
 * drawing in, and one slow band of light across the button.
 */

// ─────────────────────────────────────────────────────────────── hero

private data class OrreryBody(val periodDays: Float, val orbit: Float, val size: Float, val phase: Float)

/** Mercury to Saturn, on orbits spaced for legibility and moving at their true relative rates. */
private val ORRERY = listOf(
    OrreryBody(88f, 0.22f, 2.4f, 0.4f),
    OrreryBody(225f, 0.34f, 3.4f, 2.1f),
    OrreryBody(365f, 0.47f, 3.6f, 4.0f),
    OrreryBody(687f, 0.60f, 3.0f, 1.2f),
    OrreryBody(4333f, 0.76f, 6.0f, 5.3f),
    OrreryBody(10759f, 0.93f, 5.2f, 3.3f),
)

/**
 * A living orrery drawn in hairlines: six planets on tilted orbits around a gold Sun, each
 * moving at its real speed relative to the others (one Mercury year is about seven seconds
 * here), inside a zodiac ruler that turns once a minute. The reader sees the actual sky
 * machinery the app computes, not decoration.
 */
@Composable
fun PaywallOrrery(modifier: Modifier = Modifier, heightDp: Float = 220f) {
    val c = rememberTodayColors()
    val reduceMotion = LocalMotionPreferences.current.reduceMotion
    val clock = if (reduceMotion) {
        remember { mutableFloatStateOf(0.35f) }
    } else {
        rememberInfiniteTransition(label = "orrery").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(600_000, easing = LinearEasing), RepeatMode.Restart),
            label = "orreryClock",
        )
    }
    val appear = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduceMotion) appear.animateTo(1f, tween(1400, easing = FastOutSlowInEasing)) }

    val gold = c.gold
    val line = c.ink.copy(alpha = if (c.isDark) 0.16f else 0.14f)
    val body = c.ink.copy(alpha = if (c.isDark) 0.85f else 0.75f)

    Canvas(modifier = modifier.fillMaxWidth().height(heightDp.dp)) {
        // 600 s loop; Mercury (88 d) completes ~85 laps per loop, about 7 s each.
        val days = clock.value * 600f / 7f * 88f
        val a = appear.value
        val cx = size.width / 2f
        val cy = size.height / 2f
        val rx = size.minDimension * 0.62f * (0.85f + 0.15f * a)
        val tilt = 0.40f

        // Zodiac ruler: 72 ticks on the outer ellipse, turning slowly.
        val rulerTurn = clock.value * 360f * 10f
        for (i in 0 until 72) {
            val ang = Math.toRadians((i * 5f + rulerTurn).toDouble())
            val len = if (i % 6 == 0) 0.07f else 0.035f
            val r1 = rx * 1.04f
            val r2 = rx * (1.04f + len)
            drawLine(
                color = if (i % 6 == 0) gold.copy(alpha = 0.55f * a) else line.copy(alpha = line.alpha * a),
                start = Offset(cx + (r1 * cos(ang)).toFloat(), cy + (r1 * tilt * sin(ang)).toFloat()),
                end = Offset(cx + (r2 * cos(ang)).toFloat(), cy + (r2 * tilt * sin(ang)).toFloat()),
                strokeWidth = 1.dp.toPx() * 0.8f,
            )
        }

        // Orbits.
        ORRERY.forEach { o ->
            val r = rx * o.orbit
            drawOval(
                color = line.copy(alpha = line.alpha * a),
                topLeft = Offset(cx - r, cy - r * tilt),
                size = Size(r * 2f, r * 2f * tilt),
                style = Stroke(width = 0.8.dp.toPx()),
            )
        }

        val positions = ORRERY.map { o ->
            val ang = o.phase + (days / o.periodDays) * 2f * PI.toFloat()
            val r = rx * o.orbit
            Triple(o, Offset(cx + r * cos(ang), cy + r * tilt * sin(ang)), sin(ang))
        }

        // Far side first, then the Sun, then the near side, so the Sun sits among them.
        positions.filter { it.third < 0f }.forEach { (o, p, _) -> drawPlanet(p, o.size, body, a, near = false) }

        val sunR = rx * 0.075f
        drawCircle(color = gold.copy(alpha = a), radius = sunR, center = Offset(cx, cy))

        positions.filter { it.third >= 0f }.forEach { (o, p, _) -> drawPlanet(p, o.size, body, a, near = true) }
    }
}

private fun DrawScope.drawPlanet(p: Offset, sizeDp: Float, color: Color, alpha: Float, near: Boolean) {
    val r = sizeDp.dp.toPx() * (if (near) 1f else 0.82f)
    drawCircle(color = color.copy(alpha = color.alpha * alpha * (if (near) 1f else 0.6f)), radius = r, center = p)
}

// ─────────────────────────────────────────────────────────────── features

data class PaywallFeature(val glyph: String, val title: String, val line: String)

/**
 * What the purchase opens: one short strong line each, with a plain tick. No medallion and no
 * description under the line; the owner's rule for every list that sells something. Rows
 * arrive one after another. ([PaywallFeature.glyph] and [PaywallFeature.line] are kept for the
 * callers' data but are not drawn.)
 */
@Composable
fun PaywallFeatureList(features: List<PaywallFeature>, modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    val reduceMotion = LocalMotionPreferences.current.reduceMotion
    Column(modifier = modifier.fillMaxWidth()) {
        features.forEachIndexed { i, f ->
            val shown = remember { Animatable(if (reduceMotion) 1f else 0f) }
            LaunchedEffect(Unit) {
                if (!reduceMotion) {
                    delay(180L + i * 90L)
                    shown.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = shown.value
                        translationX = (1f - shown.value) * 18.dp.toPx()
                    }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                androidx.compose.material3.Icon(
                    com.orbitara.astrology.ui.components.OrbitaraIcons.Check,
                    contentDescription = null,
                    tint = c.gold,
                    modifier = Modifier.padding(top = 3.dp).size(16.dp),
                )
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    text = f.title,
                    style = TodayBody.copy(fontSize = 16.sp, lineHeight = 23.sp, fontWeight = FontWeight.Medium),
                    color = c.ink,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────── plans

/**
 * One subscription plan. The recommended plan is taller, carries a ribbon and its per-week
 * price; the others are quiet rows. Prices are the store's strings, never guessed: while
 * offerings load the price area shows a hairline placeholder instead.
 */
@Composable
fun PaywallPlanCard(
    title: String,
    price: String?,
    detail: String?,
    ribbon: String?,
    saving: String?,
    perWeek: String?,
    isSelected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    val shape = RoundedCornerShape(20.dp)
    val border by animateColorAsState(if (isSelected) c.gold else c.hairline, tween(240), label = "planBorder")
    val fill by animateColorAsState(
        if (isSelected) c.gold.copy(alpha = if (c.isDark) 0.09f else 0.07f) else Color.Transparent,
        tween(240),
        label = "planFill",
    )
    val lift by animateFloatAsState(if (isSelected) 1f else 0f, tween(260), label = "planLift")

    Box(modifier = modifier.fillMaxWidth().padding(top = if (ribbon != null) 10.dp else 0.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = 1f + lift * 0.012f
                    scaleY = 1f + lift * 0.012f
                }
                .pressable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
                .clip(shape)
                .background(fill)
                .border(if (isSelected) 1.4.dp else 0.8.dp, border, shape)
                .padding(horizontal = 16.dp, vertical = if (ribbon != null) 18.dp else 14.dp)
                .semantics(mergeDescendants = true) { selected = isSelected },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .border(1.3.dp, if (isSelected) c.gold else c.inkMuted.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size((11 * lift).dp)
                        .clip(CircleShape)
                        .background(c.gold),
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = TodayBody.copy(fontSize = 18.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold),
                        color = c.ink,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    if (saving != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = saving,
                            style = TodayCaption.copy(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold),
                            color = c.gold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(c.gold.copy(alpha = if (c.isDark) 0.18f else 0.12f))
                                .padding(horizontal = 6.dp, vertical = 1.5.dp),
                        )
                    }
                }
                if (detail != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = detail,
                        style = TodayCaption.copy(fontSize = 13.sp, lineHeight = 18.sp),
                        color = c.inkMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                if (price != null) {
                    Text(
                        text = price,
                        style = TextStyle(fontFamily = OrbitaraSerifFamily, fontWeight = FontWeight.Medium, fontSize = 21.sp, lineHeight = 25.sp),
                        color = c.ink,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .width(64.dp)
                            .height(14.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(c.hairline),
                    )
                }
                if (perWeek != null) {
                    Text(
                        text = "$perWeek / week",
                        style = TodayCaption.copy(fontSize = 12.sp, lineHeight = 16.sp),
                        color = c.inkSecondary,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (ribbon != null) {
            Text(
                text = ribbon.uppercase(),
                style = OrbitaraEyebrow.copy(fontSize = 12.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold),
                color = c.primaryInk,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = 18.dp, y = (-9).dp)
                    .clip(RoundedCornerShape(50))
                    .background(c.gold)
                    .padding(horizontal = 10.dp, vertical = 3.dp),
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────── button

/**
 * What makes a buy button the one the eye lands on: a soft gold halo that slowly breathes, and a
 * band of light that crosses the button, then rests a few seconds. Never a size change (no bounce),
 * still under Reduce Motion (the halo stays, quietly). Put it before the button's own clip and
 * background; [shape] must match the button. iOS: BuyGlow in Theme/BuyGlow.swift.
 */
@Composable
fun Modifier.buyGlow(
    shape: androidx.compose.ui.graphics.Shape = CircleShape,
    active: Boolean = true,
    sweep: Boolean = true,
): Modifier {
    if (!active) return this
    val gold = rememberTodayColors().gold
    val still = LocalMotionPreferences.current.reduceMotion
    val t = rememberInfiniteTransition(label = "buy_glow")
    val breathe by t.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "buy_glow_breathe",
    )
    // -0.6 to 3.0 of the width: the band crosses in the first third, then the button rests.
    val band by t.animateFloat(
        initialValue = -0.6f, targetValue = 3.0f,
        animationSpec = infiniteRepeatable(tween(4500, easing = LinearEasing), RepeatMode.Restart),
        label = "buy_glow_band",
    )
    val b = if (still) 0.5f else breathe
    return this
        .shadow(
            elevation = (10f + 10f * b).dp,
            shape = shape,
            clip = false,
            ambientColor = gold.copy(alpha = 0.35f + 0.35f * b),
            spotColor = gold.copy(alpha = 0.55f + 0.35f * b),
        )
        .clip(shape)
        .drawWithContent {
            drawContent()
            if (sweep && !still && band < 1.2f) {
                val w = size.width * 0.35f
                val x = size.width * band
                drawRect(
                    Brush.linearGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = 0.30f), Color.Transparent),
                        start = androidx.compose.ui.geometry.Offset(x, 0f),
                        end = androidx.compose.ui.geometry.Offset(x + w, size.height),
                    ),
                )
            }
        }
}

/**
 * The one primary action: solid ivory on dark, obsidian on light, with a single soft band of
 * light crossing it every few seconds so the eye finds it. Still when motion is reduced.
 */
@Composable
fun PaywallCtaButton(
    text: String,
    loading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val c = rememberTodayColors()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .buyGlow(CircleShape, active = enabled && !loading)
            .pressable(enabled = !loading && enabled, haptic = null, onClick = onClick)
            .graphicsLayer { alpha = if (enabled) 1f else 0.55f }
            .clip(CircleShape)
            .background(c.primaryFill),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            com.orbitara.astrology.ui.components.ActivityIndicator(color = c.primaryInk, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
        } else {
            Text(
                text = text,
                style = TextStyle(fontFamily = OrbitaraSansFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, letterSpacing = 0.2.sp),
                color = c.primaryInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
    }
}

/**
 * The buy button for a store product that may not have loaded yet.
 *
 * With the product in hand it is a normal [PaywallCtaButton]. Without it, it never sits there
 * as a dead button: it asks the store again with a short backoff and reads "Loading price…"
 * (disabled) meanwhile, then offers "Try again" if the store still has not answered.
 */
@Composable
fun StorePurchaseButton(
    available: Boolean,
    text: String,
    loading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val billing = com.orbitara.astrology.data.SubscriptionManager.billingManager
    var attempt by remember { mutableIntStateOf(0) }
    var retrying by remember { mutableStateOf(!available) }
    LaunchedEffect(available, attempt) {
        if (available || billing == null) {
            retrying = false
            return@LaunchedEffect
        }
        retrying = true
        var wait = 1_500L
        repeat(4) {
            billing.refreshOfferings()
            delay(wait)
            wait = (wait * 2).coerceAtMost(10_000L)
        }
        retrying = false
    }
    when {
        available -> PaywallCtaButton(text = text, loading = loading, onClick = onClick, modifier = modifier)
        retrying -> PaywallCtaButton(text = "Loading price…", loading = false, onClick = {}, modifier = modifier, enabled = false)
        else -> PaywallCtaButton(text = "Try again", loading = false, onClick = { attempt++ }, modifier = modifier)
    }
}

/** Three short promises in one line under the button: true for every Play purchase. */
@Composable
fun PaywallAssurances(items: List<String>, modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { i, s ->
            if (i > 0) {
                Box(modifier = Modifier.padding(horizontal = 8.dp).size(3.dp).clip(CircleShape).background(c.inkMuted.copy(alpha = 0.5f)))
            }
            Text(text = s, style = TodayCaption.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium), color = c.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** A gold hairline that draws from the centre outwards when it first appears. */
@Composable
fun PaywallRule(modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    val reduceMotion = LocalMotionPreferences.current.reduceMotion
    val grow = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduceMotion) grow.animateTo(1f, tween(900, delayMillis = 300, easing = FastOutSlowInEasing)) }
    Canvas(modifier = modifier.fillMaxWidth().height(2.dp)) {
        val half = size.width * 0.14f * grow.value
        drawLine(
            color = c.gold.copy(alpha = 0.8f),
            start = Offset(size.width / 2f - half, size.height / 2f),
            end = Offset(size.width / 2f + half, size.height / 2f),
            strokeWidth = 1.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}
