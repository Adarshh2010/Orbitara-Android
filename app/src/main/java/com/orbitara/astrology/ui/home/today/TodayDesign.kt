package com.orbitara.astrology.ui.home.today

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.OrbitaraEyebrow
import com.orbitara.astrology.theme.OrbitaraSansFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.utils.LocalMotionPreferences
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The Today screen's visual language, resolved once per theme.
 *
 * Every colour on Home comes from here, and everything here comes from the active palette.
 * Nothing on the Today surface is allowed a literal colour of its own — that is how the old
 * Home ended up with 43 of them and a light mode that drifted from the dark one.
 *
 * Light is not the dark theme inverted: cards are opaque vellum with a warm shadow instead of
 * translucent glass, and the ambient glow is gold and rose instead of gold and blue.
 */
@Immutable
data class TodayColors(
    val cardTop: Color,
    val cardBottom: Color,
    val hairline: Color,
    val ink: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val gold: Color,
    val glowA: Color,
    val glowB: Color,
    /** Background of the "window" the moon is seen through in the light theme. */
    val night: Color,
    val primaryFill: Color,
    val primaryInk: Color,
    val isDark: Boolean,
)

@Composable
fun rememberTodayColors(): TodayColors {
    val p = OrbitaraTheme.colors
    return remember(p) {
        if (p.isDark) {
            TodayColors(
                cardTop = p.cardElevated.copy(alpha = 0.88f),
                cardBottom = p.card.copy(alpha = 0.80f),
                hairline = Color(0xFFEDE3D0).copy(alpha = 0.12f),
                ink = p.textPrimary,
                inkSecondary = p.textSecondary,
                inkMuted = p.textMuted,
                gold = p.accentGold,
                glowA = p.accentGold.copy(alpha = 0.15f),
                glowB = p.accentBlue.copy(alpha = 0.13f),
                night = Color(0xFF07070B),
                primaryFill = Color(0xFFF6F0E7),
                primaryInk = Color(0xFF0F0E12),
                isDark = true,
            )
        } else {
            TodayColors(
                cardTop = p.card,
                cardBottom = p.card,
                hairline = p.separator,
                ink = p.textPrimary,
                inkSecondary = p.textSecondary,
                inkMuted = p.textMuted,
                gold = p.accentGold,
                glowA = p.accentGold.copy(alpha = 0.13f),
                glowB = Color(0xFFD9A7A0).copy(alpha = 0.10f),
                night = Color(0xFF111219),
                primaryFill = Color(0xFF181615),
                primaryInk = Color(0xFFFAF7F2),
                isDark = false,
            )
        }
    }
}

/** Body copy on Today. One size, used everywhere a paragraph appears. */
val TodayBody: TextStyle = TextStyle(
    fontFamily = OrbitaraSansFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 16.sp,
    lineHeight = 25.sp,
    letterSpacing = 0.1.sp,
)

/**
 * The reading itself: Newsreader, a text face drawn for long reading, a size up from body so
 * the day's words read like a printed page rather than interface copy.
 */
val TodayReading: TextStyle = TextStyle(
    fontFamily = com.orbitara.astrology.theme.OrbitaraNoteFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 18.sp,
    lineHeight = 28.sp,
    letterSpacing = 0.sp,
)

/** Secondary lines: metadata, captions, the reading's receipt. */
val TodayCaption: TextStyle = TextStyle(
    fontFamily = OrbitaraSansFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 13.sp,
    lineHeight = 19.sp,
    letterSpacing = 0.1.sp,
)

/**
 * The one surface Home is built from.
 *
 * 28dp continuous-looking corners, a hairline instead of a heavy border, and depth that
 * differs by theme: a translucent gradient over the sky in dark, an opaque card with a warm,
 * low shadow in light. [ambientGlow] adds two slow light sources that drift across the card —
 * reserved for the hero, so only one thing on screen is alive at a time.
 */
@Composable
fun TodayCard(
    modifier: Modifier = Modifier,
    ambientGlow: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(22.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = rememberTodayColors()
    val shape = RoundedCornerShape(28.dp)
    val depth = if (c.isDark) {
        Modifier
    } else {
        Modifier.shadow(
            elevation = 14.dp,
            shape = shape,
            ambientColor = Color(0x14503C28),
            spotColor = Color(0x1F503C28),
        )
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(depth)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(c.cardTop, c.cardBottom)))
            .border(0.8.dp, c.hairline, shape),
    ) {
        if (ambientGlow) AmbientGlow(Modifier.matchParentSize(), c)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content,
        )
    }
}

@Composable
private fun AmbientGlow(modifier: Modifier, c: TodayColors) {
    val motion = LocalMotionPreferences.current
    val phase: State<Float> = if (motion.allowAmbientMotion) {
        rememberInfiniteTransition(label = "today_glow").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(26_000, easing = LinearEasing)),
            label = "today_glow_phase",
        )
    } else {
        remember { mutableFloatStateOf(0.18f) }
    }
    Canvas(modifier = modifier) {
        val a = phase.value * 2f * PI.toFloat()
        val warm = Offset(size.width * (0.80f + 0.10f * cos(a)), size.height * (0.10f + 0.08f * sin(a)))
        val cool = Offset(size.width * (0.14f + 0.08f * sin(a)), size.height * (0.95f + 0.05f * cos(a)))
        val warmR = size.width * 0.78f
        val coolR = size.width * 0.72f
        drawCircle(Brush.radialGradient(listOf(c.glowA, Color.Transparent), warm, warmR), warmR, warm)
        drawCircle(Brush.radialGradient(listOf(c.glowB, Color.Transparent), cool, coolR), coolR, cool)
    }
}

/** Small tracked caps label that opens every section. */
@Composable
fun TodayEyebrow(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = rememberTodayColors().gold,
) {
    Text(text = text.uppercase(), style = OrbitaraEyebrow, color = color, modifier = modifier)
}

@Composable
fun TodayHairline(modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(0.8.dp)
            .background(c.hairline),
    )
}

/** The filled action. Same ivory/obsidian treatment as the onboarding Continue button. */
@Composable
fun TodayPrimaryPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val c = rememberTodayColors()
    Box(
        modifier = modifier
            .pressable(enabled = enabled, onClick = onClick)
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(c.primaryFill)
            .padding(horizontal = 22.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = TodayBody.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
            color = c.primaryInk,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

/** The quiet action: hairline outline, no fill. */
@Composable
fun TodaySecondaryPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    Box(
        modifier = modifier
            .pressable(onClick = onClick)
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .border(0.8.dp, c.hairline.copy(alpha = if (c.isDark) 0.5f else 1f), CircleShape)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = TodayBody.copy(fontWeight = FontWeight.Medium, fontSize = 15.sp),
            color = c.ink,
        )
    }
}

/**
 * Placeholder lines while real content loads. A soft breathing opacity rather than a sweeping
 * shimmer: a shimmer moves, and on a screen whose only motion is meant to be the sky, a moving
 * placeholder competes with it.
 */
@Composable
fun SkeletonLines(
    lines: Int,
    modifier: Modifier = Modifier,
    lastLineFraction: Float = 0.6f,
    lineHeight: Int = 12,
) {
    val c = rememberTodayColors()
    val motion = LocalMotionPreferences.current
    val pulse: State<Float> = if (!motion.reduceMotion) {
        rememberInfiniteTransition(label = "skeleton").animateFloat(
            initialValue = 0.35f,
            targetValue = 0.75f,
            animationSpec = infiniteRepeatable(tween(950, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "skeleton_alpha",
        )
    } else {
        remember { mutableFloatStateOf(0.55f) }
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(lines) { i ->
            Box(
                modifier = Modifier
                    .fillMaxWidth(if (i == lines - 1) lastLineFraction else 1f)
                    .height(lineHeight.dp)
                    .graphicsLayer { alpha = pulse.value }
                    .clip(RoundedCornerShape(6.dp))
                    .background(c.inkMuted.copy(alpha = 0.22f)),
            )
        }
    }
}
