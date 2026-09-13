package com.orbitara.astrology.ui.premium.design

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * High-performance, 60fps animated vector illustration router for the Premium carousel.
 * Each slide receives a completely unique, topic-specific visual narrative.
 */
@Composable
fun PaywallSlideHeroIllustration(
    slideIndex: Int,
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(210.dp)
            .clip(RoundedCornerShape(32.dp))
            .background(
                if (isDark) Color(0xFF13111C).copy(alpha = 0.85f)
                else Color(0xFFFAF6EE).copy(alpha = 0.95f)
            ),
        contentAlignment = Alignment.Center
    ) {
        when (slideIndex % 8) {
            0 -> VedicKundliHeroIllustration(isDark = isDark)
            1 -> AspectsHarmonicsHeroIllustration(isDark = isDark)
            2 -> SacredTarotHeroIllustration(isDark = isDark)
            3 -> SynastryBondsHeroIllustration(isDark = isDark)
            4 -> SoundSanctuaryHeroIllustration(isDark = isDark)
            5 -> SacredNumerologyHeroIllustration(isDark = isDark)
            6 -> PlanetaryTransitsHeroIllustration(isDark = isDark)
            else -> DashaTimelinesHeroIllustration(isDark = isDark)
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// 1. SACRED NATAL BLUEPRINT: Vedic Kundli Mandala (North Indian Kundali)
// ═════════════════════════════════════════════════════════════════════════════
@Composable
fun VedicKundliHeroIllustration(isDark: Boolean) {
    val transition = rememberInfiniteTransition(label = "kundli_anim")
    val rotationAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(36000, easing = LinearEasing), RepeatMode.Restart),
        label = "kundli_rotate"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.7f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "kundli_pulse"
    )

    val primaryGold = if (isDark) Color(0xFFE5C07B) else Color(0xFFB8860B)
    val accentSaffron = if (isDark) Color(0xFFFF9E44) else Color(0xFFD96B00)
    val gridBorder = if (isDark) Color(0x60E5C07B) else Color(0x50B8860B)
    val auraColor = if (isDark) Color(0xFFE5C07B).copy(alpha = 0.18f * pulse) else Color(0xFFB8860B).copy(alpha = 0.12f * pulse)

    val textMeasurer = rememberTextMeasurer()

    Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = min(cx, cy) * 0.78f

        // 1. Luminous background aura
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(auraColor, Color.Transparent),
                center = Offset(cx, cy),
                radius = r * 1.3f
            ),
            radius = r * 1.3f,
            center = Offset(cx, cy)
        )

        // 2. Rotating outer degree astrolabe tick ring
        rotate(rotationAngle, pivot = Offset(cx, cy)) {
            drawCircle(color = gridBorder, radius = r, center = Offset(cx, cy), style = Stroke(1.2.dp.toPx()))
            for (i in 0 until 24) {
                val angle = i * (360f / 24f) * (PI.toFloat() / 180f)
                val innerR = if (i % 6 == 0) r - 8.dp.toPx() else r - 4.dp.toPx()
                val p1 = Offset(cx + r * cos(angle), cy + r * sin(angle))
                val p2 = Offset(cx + innerR * cos(angle), cy + innerR * sin(angle))
                drawLine(
                    color = if (i % 6 == 0) primaryGold else gridBorder,
                    start = p1,
                    end = p2,
                    strokeWidth = if (i % 6 == 0) 1.5.dp.toPx() else 0.8.dp.toPx()
                )
            }
        }

        // 3. North Indian Kundali Diamond Frame
        val boxHalf = r * 0.68f
        val left = cx - boxHalf
        val right = cx + boxHalf
        val top = cy - boxHalf
        val bottom = cy + boxHalf

        // Outer square
        drawRect(
            color = gridBorder,
            topLeft = Offset(left, top),
            size = Size(boxHalf * 2, boxHalf * 2),
            style = Stroke(1.2.dp.toPx())
        )

        // Diamond (connecting midpoints of the square)
        val diamondPath = Path().apply {
            moveTo(cx, top)
            lineTo(right, cy)
            lineTo(cx, bottom)
            lineTo(left, cy)
            close()
        }
        drawPath(
            path = diamondPath,
            brush = Brush.linearGradient(
                colors = listOf(primaryGold, accentSaffron, primaryGold),
                start = Offset(left, top),
                end = Offset(right, bottom)
            ),
            style = Stroke(1.8.dp.toPx())
        )

        // Inner diagonal X-lines
        drawLine(color = gridBorder, start = Offset(left, top), end = Offset(right, bottom), strokeWidth = 1.dp.toPx())
        drawLine(color = gridBorder, start = Offset(right, top), end = Offset(left, bottom), strokeWidth = 1.dp.toPx())

        // 4. Center Glowing Bindu / Celestial Pearl
        drawCircle(
            color = primaryGold.copy(alpha = 0.35f),
            radius = 10.dp.toPx() * pulse,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = primaryGold,
            radius = 4.5.dp.toPx(),
            center = Offset(cx, cy)
        )

        // 5. Planetary glyphs in cardinal diamond houses (☉ Sun, ☽ Moon, ♃ Jupiter, ♀ Venus)
        val glyphs = listOf("☉" to Offset(cx, cy - boxHalf * 0.42f), "☽" to Offset(cx, cy + boxHalf * 0.42f), "♃" to Offset(cx - boxHalf * 0.42f, cy), "♀" to Offset(cx + boxHalf * 0.42f, cy))
        glyphs.forEach { (glyph, pos) ->
            val layout = textMeasurer.measure(
                text = glyph,
                style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = primaryGold)
            )
            drawText(
                textLayoutResult = layout,
                topLeft = Offset(pos.x - layout.size.width / 2f, pos.y - layout.size.height / 2f)
            )
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// 2. ASPECTS & HARMONICS: Sacred Geometry Aspect Grid & Harmonic Trines
// ═════════════════════════════════════════════════════════════════════════════
@Composable
fun AspectsHarmonicsHeroIllustration(isDark: Boolean) {
    val transition = rememberInfiniteTransition(label = "aspects_anim")
    val pulse by transition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "aspect_pulse"
    )
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(42000, easing = LinearEasing), RepeatMode.Restart),
        label = "aspect_rot"
    )

    val cyanAspect = if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7)
    val goldAspect = if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706)
    val magentaAspect = if (isDark) Color(0xFFF472B6) else Color(0xFFDB2777)
    val ringColor = if (isDark) Color(0x4038BDF8) else Color(0x350284C7)

    Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = min(cx, cy) * 0.75f

        // Outer glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(cyanAspect.copy(alpha = 0.15f * pulse), Color.Transparent),
                center = Offset(cx, cy),
                radius = r * 1.25f
            ),
            radius = r * 1.25f,
            center = Offset(cx, cy)
        )

        // Aspect ring with 12 Zodiac degree nodes
        drawCircle(color = ringColor, radius = r, center = Offset(cx, cy), style = Stroke(1.2.dp.toPx()))

        val nodes = (0 until 12).map { i ->
            val angle = (i * 30f) * (PI.toFloat() / 180f)
            Offset(cx + r * cos(angle), cy + r * sin(angle))
        }

        // Draw 12 nodes
        nodes.forEachIndexed { i, pt ->
            val isKeyNode = i % 4 == 0 || i % 3 == 0
            drawCircle(
                color = if (isKeyNode) cyanAspect else ringColor,
                radius = if (isKeyNode) 3.5.dp.toPx() else 2.dp.toPx(),
                center = pt
            )
        }

        // Animated Harmonic Grand Trine (Equilateral triangle 120° apart)
        rotate(rotation, pivot = Offset(cx, cy)) {
            val trinePath = Path().apply {
                val t0 = nodes[0]
                val t4 = nodes[4]
                val t8 = nodes[8]
                moveTo(t0.x, t0.y)
                lineTo(t4.x, t4.y)
                lineTo(t8.x, t8.y)
                close()
            }
            drawPath(
                path = trinePath,
                brush = Brush.linearGradient(listOf(cyanAspect, goldAspect, cyanAspect)),
                style = Stroke(2.dp.toPx())
            )

            // Grand Sextile cross-connectors
            drawLine(color = goldAspect.copy(alpha = 0.7f * pulse), start = nodes[0], end = nodes[6], strokeWidth = 1.2.dp.toPx())
            drawLine(color = magentaAspect.copy(alpha = 0.7f * pulse), start = nodes[2], end = nodes[8], strokeWidth = 1.2.dp.toPx())
            drawLine(color = cyanAspect.copy(alpha = 0.7f * pulse), start = nodes[4], end = nodes[10], strokeWidth = 1.2.dp.toPx())
        }

        // Central Aspect Nexus Core
        drawCircle(
            brush = Brush.radialGradient(
                listOf(goldAspect.copy(alpha = 0.8f), cyanAspect.copy(alpha = 0.2f), Color.Transparent),
                center = Offset(cx, cy),
                radius = 16.dp.toPx() * pulse
            ),
            radius = 16.dp.toPx() * pulse,
            center = Offset(cx, cy)
        )
        drawCircle(color = goldAspect, radius = 4.dp.toPx(), center = Offset(cx, cy))
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// 3. 78-CARD SACRED TAROT: Floating Levitation Arcana with Radiant Auric Halo
// ═════════════════════════════════════════════════════════════════════════════
@Composable
fun SacredTarotHeroIllustration(isDark: Boolean) {
    val transition = rememberInfiniteTransition(label = "tarot_anim")
    val levitateY by transition.animateFloat(
        initialValue = -7f,
        targetValue = 7f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "tarot_float"
    )
    val starGlow by transition.animateFloat(
        initialValue = 0.6f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Reverse),
        label = "tarot_glow"
    )

    val tarotGold = if (isDark) Color(0xFFF6D365) else Color(0xFFC8922A)
    val tarotPurple = if (isDark) Color(0xFF7C3AED) else Color(0xFF5B21B6)
    val cardBg = if (isDark) Color(0xFF1E1435) else Color(0xFF281C44)

    Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f + levitateY.dp.toPx()
        val cardW = 76.dp.toPx()
        val cardH = 120.dp.toPx()

        // 1. Soft purple & gold shadow/aura behind card
        drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(tarotPurple.copy(alpha = 0.45f * starGlow), Color.Transparent),
                center = Offset(cx, cy),
                radius = cardH * 0.9f
            ),
            topLeft = Offset(cx - cardW * 0.8f, cy - cardH * 0.7f),
            size = Size(cardW * 1.6f, cardH * 1.4f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(24.dp.toPx())
        )

        // 2. Card Body
        drawRoundRect(
            color = cardBg,
            topLeft = Offset(cx - cardW / 2f, cy - cardH / 2f),
            size = Size(cardW, cardH),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(10.dp.toPx())
        )

        // 3. Double Golden Border
        drawRoundRect(
            brush = Brush.linearGradient(listOf(tarotGold, tarotPurple, tarotGold)),
            topLeft = Offset(cx - cardW / 2f, cy - cardH / 2f),
            size = Size(cardW, cardH),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(10.dp.toPx()),
            style = Stroke(1.5.dp.toPx())
        )
        val innerPad = 5.dp.toPx()
        drawRoundRect(
            color = tarotGold.copy(alpha = 0.6f),
            topLeft = Offset(cx - cardW / 2f + innerPad, cy - cardH / 2f + innerPad),
            size = Size(cardW - innerPad * 2, cardH - innerPad * 2),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx()),
            style = Stroke(0.8.dp.toPx())
        )

        // 4. Sacred Eye of Providence / 8-pointed Arcanum Star
        for (i in 0 until 8) {
            val angle = i * (360f / 8f) * (PI.toFloat() / 180f)
            val rayLen = (if (i % 2 == 0) 18.dp.toPx() else 10.dp.toPx()) * starGlow
            drawLine(
                color = tarotGold,
                start = Offset(cx, cy),
                end = Offset(cx + rayLen * cos(angle), cy + rayLen * sin(angle)),
                strokeWidth = if (i % 2 == 0) 1.5.dp.toPx() else 0.8.dp.toPx()
            )
        }
        drawCircle(color = tarotGold, radius = 4.dp.toPx(), center = Offset(cx, cy))

        // 5. Floating Celestial Sparkles around the card
        val sparkles = listOf(
            Offset(cx - cardW * 0.65f, cy - cardH * 0.4f),
            Offset(cx + cardW * 0.70f, cy - cardH * 0.25f),
            Offset(cx - cardW * 0.60f, cy + cardH * 0.35f),
            Offset(cx + cardW * 0.65f, cy + cardH * 0.45f)
        )
        sparkles.forEachIndexed { i, pt ->
            val sPulse = if (i % 2 == 0) starGlow else (1.7f - starGlow)
            drawCircle(color = tarotGold, radius = 2.dp.toPx() * sPulse, center = pt)
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// 4. SYNASTRY & BONDS: Twin-Flame Cosmic Orbits & Pulsating Intertwined Halos
// ═════════════════════════════════════════════════════════════════════════════
@Composable
fun SynastryBondsHeroIllustration(isDark: Boolean) {
    val transition = rememberInfiniteTransition(label = "synastry_anim")
    val orbitAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Restart),
        label = "synastry_orbit"
    )
    val heartPulse by transition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "synastry_pulse"
    )

    val roseGold = if (isDark) Color(0xFFFB7185) else Color(0xFFE11D48)
    val amberGold = if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706)
    val rubyGlow = Color(0xFFFF2D55)

    Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val offsetDist = 28.dp.toPx()
        val orbitR = 46.dp.toPx()

        // 1. Dual Center Halos
        val c1 = Offset(cx - offsetDist * 0.7f, cy)
        val c2 = Offset(cx + offsetDist * 0.7f, cy)

        drawCircle(
            brush = Brush.radialGradient(listOf(roseGold.copy(alpha = 0.25f * heartPulse), Color.Transparent), center = c1, radius = orbitR * 1.3f),
            radius = orbitR * 1.3f,
            center = c1
        )
        drawCircle(
            brush = Brush.radialGradient(listOf(amberGold.copy(alpha = 0.25f * heartPulse), Color.Transparent), center = c2, radius = orbitR * 1.3f),
            radius = orbitR * 1.3f,
            center = c2
        )

        // 2. Intertwined Rings
        drawCircle(color = roseGold.copy(alpha = 0.65f), radius = orbitR, center = c1, style = Stroke(1.5.dp.toPx()))
        drawCircle(color = amberGold.copy(alpha = 0.65f), radius = orbitR, center = c2, style = Stroke(1.5.dp.toPx()))

        // 3. Central Harmonic Connection Nexus
        val nexusR = 12.dp.toPx() * heartPulse
        drawCircle(
            brush = Brush.radialGradient(listOf(rubyGlow.copy(alpha = 0.7f), roseGold.copy(alpha = 0.3f), Color.Transparent), center = Offset(cx, cy), radius = nexusR * 1.5f),
            radius = nexusR * 1.5f,
            center = Offset(cx, cy)
        )
        drawCircle(color = Color.White, radius = 3.dp.toPx(), center = Offset(cx, cy))

        // 4. Orbiting Celestial Lovers (Planetary Nodes)
        val rad1 = orbitAngle * (PI.toFloat() / 180f)
        val rad2 = (orbitAngle + 180f) * (PI.toFloat() / 180f)

        val planet1 = Offset(c1.x + orbitR * cos(rad1), c1.y + orbitR * sin(rad1))
        val planet2 = Offset(c2.x + orbitR * cos(rad2), c2.y + orbitR * sin(rad2))

        // Lover 1 (Rose Gold)
        drawCircle(color = roseGold, radius = 5.dp.toPx(), center = planet1)
        drawCircle(color = Color.White, radius = 1.8.dp.toPx(), center = planet1)

        // Lover 2 (Amber Gold)
        drawCircle(color = amberGold, radius = 5.dp.toPx(), center = planet2)
        drawCircle(color = Color.White, radius = 1.8.dp.toPx(), center = planet2)

        // Shimmering bond resonance chord
        drawLine(
            brush = Brush.linearGradient(listOf(roseGold, rubyGlow, amberGold)),
            start = planet1,
            end = planet2,
            strokeWidth = 1.2.dp.toPx()
        )
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// 5. SOUND SANCTUARY: Concentric Acoustic Waveforms & Solfeggio Resonance
// ═════════════════════════════════════════════════════════════════════════════
@Composable
fun SoundSanctuaryHeroIllustration(isDark: Boolean) {
    val transition = rememberInfiniteTransition(label = "sound_anim")
    val wavePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart),
        label = "sound_phase"
    )
    val barPulse by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "sound_bars"
    )

    val tealAura = if (isDark) Color(0xFF2DD4BF) else Color(0xFF0D9488)
    val cyanAccent = if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7)
    val goldTone = if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706)

    Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxR = min(cx, cy) * 0.82f

        // 1. Concentric Expanding Solfeggio Rings (432Hz / 528Hz ripples)
        for (i in 1..4) {
            val progress = (wavePhase + (i * 0.25f)) % 1f
            val ringRadius = progress * maxR
            val alpha = (1f - progress).coerceIn(0f, 1f) * 0.6f
            drawCircle(
                color = if (i % 2 == 0) tealAura.copy(alpha = alpha) else cyanAccent.copy(alpha = alpha),
                radius = ringRadius,
                center = Offset(cx, cy),
                style = Stroke(1.5.dp.toPx())
            )
        }

        // 2. Symmetric Harmonic Sound Bars across the center
        val numBars = 11
        val barSpacing = 7.dp.toPx()
        val totalWidth = numBars * barSpacing
        val startX = cx - totalWidth / 2f

        for (b in 0 until numBars) {
            val distFromCenter = kotlin.math.abs(b - numBars / 2).toFloat()
            val heightFraction = (1f - (distFromCenter / (numBars / 2f))) * barPulse
            val barH = (12.dp.toPx() + heightFraction * 36.dp.toPx())
            val x = startX + b * barSpacing
            drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(tealAura, cyanAccent, goldTone),
                    startY = cy - barH / 2f,
                    endY = cy + barH / 2f
                ),
                start = Offset(x, cy - barH / 2f),
                end = Offset(x, cy + barH / 2f),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // 3. Central Frequency Resonance Core
        drawCircle(color = tealAura, radius = 5.dp.toPx(), center = Offset(cx, cy))
        drawCircle(color = Color.White, radius = 2.dp.toPx(), center = Offset(cx, cy))
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// 6. SACRED NUMEROLOGY: Master Numbers & Sacred Fibonacci Geometry
// ═════════════════════════════════════════════════════════════════════════════
@Composable
fun SacredNumerologyHeroIllustration(isDark: Boolean) {
    val transition = rememberInfiniteTransition(label = "numerology_anim")
    val rotAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(32000, easing = LinearEasing), RepeatMode.Restart),
        label = "num_rot"
    )
    val glowPulse by transition.animateFloat(
        initialValue = 0.7f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(2000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "num_glow"
    )

    val goldPrimary = if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706)
    val amberSecondary = if (isDark) Color(0xFFF59E0B) else Color(0xFFB45309)
    val textMeasurer = rememberTextMeasurer()

    Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = min(cx, cy) * 0.74f

        // 1. Rotating Sacred Geometry Rings & Hexagram Polygon
        rotate(rotAngle, pivot = Offset(cx, cy)) {
            drawCircle(color = goldPrimary.copy(alpha = 0.25f), radius = r, center = Offset(cx, cy), style = Stroke(1.dp.toPx()))

            // Sacred Triangle 1
            val t1 = Path().apply {
                for (i in 0 until 3) {
                    val a = (i * 120f) * (PI.toFloat() / 180f)
                    val p = Offset(cx + r * cos(a), cy + r * sin(a))
                    if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                }
                close()
            }
            drawPath(path = t1, color = goldPrimary.copy(alpha = 0.45f * glowPulse), style = Stroke(1.2.dp.toPx()))

            // Inverted Sacred Triangle 2
            val t2 = Path().apply {
                for (i in 0 until 3) {
                    val a = (i * 120f + 60f) * (PI.toFloat() / 180f)
                    val p = Offset(cx + r * cos(a), cy + r * sin(a))
                    if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                }
                close()
            }
            drawPath(path = t2, color = amberSecondary.copy(alpha = 0.45f * glowPulse), style = Stroke(1.2.dp.toPx()))
        }

        // 2. Central Master Number Beacon
        drawCircle(
            brush = Brush.radialGradient(listOf(goldPrimary.copy(alpha = 0.35f * glowPulse), Color.Transparent), center = Offset(cx, cy), radius = 24.dp.toPx()),
            radius = 24.dp.toPx(),
            center = Offset(cx, cy)
        )

        // 3. Render Sacred Numbers around the nodes: 11, 22, 33, 7, 9
        val numbers = listOf("11" to Offset(cx, cy - r * 0.65f), "22" to Offset(cx + r * 0.6f, cy + r * 0.35f), "33" to Offset(cx - r * 0.6f, cy + r * 0.35f), "7" to Offset(cx, cy + r * 0.7f), "9" to Offset(cx, cy))
        numbers.forEach { (numStr, pos) ->
            val layout = textMeasurer.measure(
                text = numStr,
                style = TextStyle(
                    fontSize = if (numStr == "9") 14.sp else 12.sp,
                    fontFamily = OrbitaraSerifFamily,
                    fontWeight = FontWeight.Bold,
                    color = goldPrimary
                )
            )
            drawText(
                textLayoutResult = layout,
                topLeft = Offset(pos.x - layout.size.width / 2f, pos.y - layout.size.height / 2f)
            )
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// 7. DAILY PLANETARY TRANSITS: Solar System Orbits & Retrograde Pulse
// ═════════════════════════════════════════════════════════════════════════════
@Composable
fun PlanetaryTransitsHeroIllustration(isDark: Boolean) {
    val transition = rememberInfiniteTransition(label = "transits_anim")
    val orbit1 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(8000, easing = LinearEasing), RepeatMode.Restart),
        label = "orbit_merc"
    )
    val orbit2 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(16000, easing = LinearEasing), RepeatMode.Restart),
        label = "orbit_ven"
    )
    val orbit3 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(28000, easing = LinearEasing), RepeatMode.Restart),
        label = "orbit_sat"
    )
    val sunPulse by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "sun_pulse"
    )

    val sunGold = if (isDark) Color(0xFFF59E0B) else Color(0xFFD97706)
    val mercBlue = if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7)
    val marsRed = if (isDark) Color(0xFFF87171) else Color(0xFFDC2626)
    val saturnAmber = if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309)

    Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f

        val r1 = 30.dp.toPx()
        val r2 = 50.dp.toPx()
        val r3 = 70.dp.toPx()

        // 1. Orbital Tracks
        drawCircle(color = Color(0x3038BDF8), radius = r1, center = Offset(cx, cy), style = Stroke(0.8.dp.toPx()))
        drawCircle(color = Color(0x3038BDF8), radius = r2, center = Offset(cx, cy), style = Stroke(0.8.dp.toPx()))
        drawCircle(color = Color(0x3038BDF8), radius = r3, center = Offset(cx, cy), style = Stroke(0.8.dp.toPx()))

        // 2. Central Radiant Sun
        drawCircle(
            brush = Brush.radialGradient(
                listOf(sunGold, sunGold.copy(alpha = 0.35f), Color.Transparent),
                center = Offset(cx, cy),
                radius = 18.dp.toPx() * sunPulse
            ),
            radius = 18.dp.toPx() * sunPulse,
            center = Offset(cx, cy)
        )
        drawCircle(color = Color.White, radius = 5.dp.toPx(), center = Offset(cx, cy))

        // 3. Orbiting Planet 1 (Mercury)
        val a1 = orbit1 * (PI.toFloat() / 180f)
        val p1 = Offset(cx + r1 * cos(a1), cy + r1 * sin(a1))
        drawCircle(color = mercBlue, radius = 3.5.dp.toPx(), center = p1)

        // 4. Orbiting Planet 2 (Mars)
        val a2 = orbit2 * (PI.toFloat() / 180f)
        val p2 = Offset(cx + r2 * cos(a2), cy + r2 * sin(a2))
        drawCircle(color = marsRed, radius = 4.dp.toPx(), center = p2)

        // 5. Orbiting Planet 3 (Saturn with Tilted Ring)
        val a3 = orbit3 * (PI.toFloat() / 180f)
        val p3 = Offset(cx + r3 * cos(a3), cy + r3 * sin(a3))
        drawCircle(color = saturnAmber, radius = 5.dp.toPx(), center = p3)
        // Saturn ring ellipse
        rotate(25f, pivot = p3) {
            drawOval(
                color = saturnAmber.copy(alpha = 0.7f),
                topLeft = Offset(p3.x - 9.dp.toPx(), p3.y - 2.5.dp.toPx()),
                size = Size(18.dp.toPx(), 5.dp.toPx()),
                style = Stroke(1.dp.toPx())
            )
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// 8. DEEP VEDIC ASTROLOGY: Mahadasha Time Wheel & Cosmic Hourglass Spiral
// ═════════════════════════════════════════════════════════════════════════════
@Composable
fun DashaTimelinesHeroIllustration(isDark: Boolean) {
    val transition = rememberInfiniteTransition(label = "dasha_anim")
    val sweepAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(24000, easing = LinearEasing), RepeatMode.Restart),
        label = "dasha_sweep"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.75f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(tween(2000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "dasha_pulse"
    )

    val dashaGold = if (isDark) Color(0xFFC8A96E) else Color(0xFF9A7B38)
    val indigoAccent = if (isDark) Color(0xFF818CF8) else Color(0xFF4F46E5)

    Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = min(cx, cy) * 0.76f

        // 1. Vimshottari 9 Dasha Period Segments (Sun, Moon, Mars, Rahu, Jupiter, Saturn, Mercury, Ketu, Venus)
        val numPeriods = 9
        for (i in 0 until numPeriods) {
            val startA = i * (360f / numPeriods)
            drawArc(
                brush = Brush.radialGradient(
                    colors = if (i % 2 == 0) listOf(dashaGold.copy(alpha = 0.22f), Color.Transparent)
                    else listOf(indigoAccent.copy(alpha = 0.18f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = r
                ),
                startAngle = startA,
                sweepAngle = (360f / numPeriods) - 2f,
                useCenter = true
            )
        }

        // 2. Outer Rim Timeline Track
        drawCircle(color = dashaGold.copy(alpha = 0.5f), radius = r, center = Offset(cx, cy), style = Stroke(1.2.dp.toPx()))
        drawCircle(color = dashaGold.copy(alpha = 0.3f), radius = r * 0.75f, center = Offset(cx, cy), style = Stroke(0.8.dp.toPx()))

        // 3. Rotating Progression Pointer (Current Life Epoch Needle)
        rotate(sweepAngle, pivot = Offset(cx, cy)) {
            drawLine(
                brush = Brush.linearGradient(listOf(Color.White, dashaGold)),
                start = Offset(cx, cy),
                end = Offset(cx, cy - r),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(color = Color.White, radius = 3.5.dp.toPx(), center = Offset(cx, cy - r))
        }

        // 4. Central Hourglass / Chronos Bindu
        drawCircle(
            color = dashaGold.copy(alpha = 0.4f * pulse),
            radius = 12.dp.toPx() * pulse,
            center = Offset(cx, cy)
        )
        drawCircle(color = dashaGold, radius = 5.dp.toPx(), center = Offset(cx, cy))
    }
}
