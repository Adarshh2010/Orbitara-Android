package com.orbitara.astrology.ui.premium

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.OrbitaraEyebrow
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.ui.components.iosPressable
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.ui.premium.design.PaywallPalette
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * What was just bought, as the success screen describes it.
 *
 * Every purchase in the app ends on [PremiumUnlockSuccess] with one of these: Pro, the natal
 * chart, Your 2027, a compatibility report, a question pack, and a partner change. Each says
 * what is unlocked *now*, in two or three short lines, and names one action that goes straight
 * to the thing that was bought.
 */
sealed interface UnlockedProduct {

    val palette: PaywallPalette

    /** Small all-caps line above the headline. */
    val eyebrow: String

    /** The one sentence. Present tense, second person, no exclamation mark. */
    val headline: String

    /** What is now true: two or three short lines. */
    val lines: List<String>

    /** The action that takes them into the thing they bought. */
    val primaryAction: String

    data object NatalChart : UnlockedProduct {
        override val palette = PaywallPalette.Chart
        override val eyebrow = "Birth chart · yours for life"
        override val headline = "Your whole chart\nis open"
        override val lines = listOf(
            "Every planet and all twelve houses, read in full",
            "Your written reading and print-ready poster as a PDF",
            "On every device you sign in to",
        )
        override val primaryAction = "See my chart"
    }

    data class Pro(val planTitle: String = "Orbitara Pro") : UnlockedProduct {
        override val palette = PaywallPalette.Pro
        override val eyebrow = "Welcome to ${planTitle.trim().ifBlank { "Orbitara Pro" }}"
        override val headline = "The whole sky\nis open"
        // Every line is true of Pro today. It has a disclosed daily cap, and the free tier
        // has no ads, so "ask as much as you like" and "no ads" were both claims it can't make.
        override val lines = listOf(
            "Up to ${com.orbitara.astrology.data.SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} personal questions a day, read against your chart",
            "All twelve houses, Deep Readings and every daily reading in full",
            "On every device you sign in to",
        )
        override val primaryAction = "Start asking"
    }

    data object Year2027 : UnlockedProduct {
        override val palette = PaywallPalette.Chart
        override val eyebrow = "Your 2027 · unlocked"
        override val headline = "Your year ahead\nis ready"
        override val lines = listOf(
            "Twelve months read against your own chart",
            "Best days, care days and what to do with each",
            "Yours to keep as a PDF",
        )
        override val primaryAction = "Open my 2027"
    }

    data object CompatibilityReport : UnlockedProduct {
        override val palette = PaywallPalette.Relationship
        override val eyebrow = "Compatibility report · unlocked"
        override val headline = "The full report\nis yours"
        // What the report really reads: both charts, calculated from the two birth dates.
        override val lines = listOf(
            "Every chapter on the two of you, from both birth dates",
            "Attraction, talking, friction and repair, the long run",
            "Yours to reopen and keep as a PDF",
        )
        override val primaryAction = "Open the report"
    }

    data object PartnerChange : UnlockedProduct {
        override val palette = PaywallPalette.Relationship
        override val eyebrow = "Change unlocked"
        override val headline = "You can change\nyour person now"
        override val lines = listOf(
            "One extra change, ready to use",
            "Their chart and daily readings update when you save",
        )
        override val primaryAction = "Change my person"
    }

    /**
     * A question pack.
     *
     * The only variant that carries data, because the number is the point, and it is the
     * number the *server* granted, read back after reconciliation, not the amount printed on
     * the card.
     */
    data class Credits(
        val granted: Int,
        val balance: Int,
        /**
         * True when the receipt is verified but the questions have not arrived yet: no balance
         * is quoted then, because the one held locally is the pre-purchase figure.
         */
        val deliveryPending: Boolean = false,
    ) : UnlockedProduct {
        override val palette = PaywallPalette.Credits
        override val eyebrow = if (deliveryPending) "Payment confirmed" else "Questions added"
        override val headline: String = when {
            granted == 1 -> "One more\nquestion"
            granted > 0 -> "$granted more\nquestions"
            deliveryPending -> "Payment\nreceived"
            else -> "You're\ntopped up"
        }
        override val lines: List<String> = when {
            granted > 0 -> listOf(
                "Your balance is now ${if (balance == 1) "1 question" else "$balance questions"}",
                "Each one is answered against your own chart",
            )
            deliveryPending -> listOf(
                "Your questions arrive as soon as you're back online",
                "Nothing more to do",
            )
            else -> listOf(
                "Your balance is ${if (balance == 1) "1 question" else "$balance questions"}",
                "Each one is answered against your own chart",
            )
        }
        override val primaryAction = "Ask a question"
    }
}

/**
 * The moment after money changes hands: one success screen for every purchase.
 *
 * Callers show it only once the entitlement is live, so it is evidence rather than decoration.
 *
 * The celebration is drawn on one Canvas from a single timeline: three gold orbits, tilted and
 * loose, slow down and settle into the concentric rings of a seal; the seal's tick ring and
 * mark are inked in last, under one soft glow. No particles, no confetti, no sparkle. Under
 * reduced motion the timeline snaps to its final frame. A success haptic plays on appear.
 *
 * Works on both themes: the ground is the app's own canvas, and the accent is deepened on the
 * light theme so text and the button keep their contrast.
 */
@Composable
fun PremiumUnlockSuccess(
    product: UnlockedProduct,
    onPrimaryAction: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = rememberHapticFeedback()
    val motion = LocalMotionPreferences.current
    val tc = rememberTodayColors()
    val isDark = OrbitaraTheme.colors.isDark
    val canvasColor = OrbitaraTheme.colors.canvas

    // Accent for ink and strokes: the palette colour on dark, deepened on light for contrast.
    val accent = if (isDark) product.palette.accent else lerp(product.palette.accent, Color(0xFF1E1408), 0.42f)
    val buttonFill = accent
    val buttonInk = if (isDark) product.palette.onAccent else Color.White

    val timeline = remember(product) { Animatable(if (motion.reduceMotion) 1f else 0f) }
    LaunchedEffect(product) {
        // The one place a heavier haptic is warranted: this confirms a payment.
        haptic.play(HapticFeedbackType.Success)
        if (motion.reduceMotion) {
            timeline.snapTo(1f)
        } else {
            timeline.animateTo(1f, tween(1250, easing = CubicBezierEasing(0.22f, 0.8f, 0.24f, 1f)))
        }
    }
    val t = timeline.value

    // Back confirms rather than cancels: the purchase has completed.
    BackHandler { onDismiss() }

    Box(
        modifier = modifier
            .fillMaxSize()
            // Opaque almost at once: the paywall stays mounted underneath, and a price list
            // showing through a confirmation is not a confirmation.
            .background(canvasColor.copy(alpha = (0.35f + t * 4f).coerceAtMost(1f))),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp)
                .padding(top = 48.dp, bottom = 132.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            OrbitSeal(
                accent = accent,
                isDark = isDark,
                progress = t,
                modifier = Modifier
                    .size(196.dp)
                    .semantics { contentDescription = "Purchase complete" },
            )

            Spacer(modifier = Modifier.height(30.dp))

            // Copy follows once the rings have settled.
            val copyAlpha = ((t - 0.5f) / 0.35f).coerceIn(0f, 1f)
            val copyLift = (1f - copyAlpha) * 10f
            Column(
                modifier = Modifier.graphicsLayer {
                    alpha = copyAlpha
                    translationY = copyLift * density
                },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = product.eyebrow.uppercase(),
                    style = OrbitaraEyebrow,
                    color = accent,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = product.headline,
                    style = TodayBody.copy(
                        fontFamily = OrbitaraSerifFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 34.sp,
                        lineHeight = 40.sp,
                    ),
                    color = tc.ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics {
                        heading()
                        // Announced without the user having to find it: the screen appears on
                        // its own after a purchase.
                        liveRegion = LiveRegionMode.Assertive
                    },
                )
                Spacer(modifier = Modifier.height(22.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(0.92f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    product.lines.take(2).forEach { line ->
                        UnlockedLine(text = line, accent = accent, ink = tc.inkSecondary)
                    }
                }
            }
        }

        // One action, straight to the thing that was bought. Live once the copy is readable.
        val ctaAlpha = ((t - 0.55f) / 0.3f).coerceIn(0f, 1f)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 24.dp, vertical = 22.dp)
                .graphicsLayer { alpha = ctaAlpha },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(buttonFill)
                    .semantics { role = Role.Button }
                    .iosPressable(
                        enabled = t > 0.6f,
                        hapticType = HapticFeedbackType.Medium,
                        onClick = onPrimaryAction,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = product.primaryAction,
                    style = TodayBody.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
                    color = buttonInk,
                )
            }
        }
    }
}

/** One unlocked line: a small seal-like diamond, then the text. */
@Composable
private fun UnlockedLine(text: String, accent: Color, ink: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(modifier = Modifier.size(10.dp)) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension * 0.36f
            val diamond = Path().apply {
                moveTo(c.x, c.y - r); lineTo(c.x + r, c.y); lineTo(c.x, c.y + r); lineTo(c.x - r, c.y); close()
            }
            drawPath(diamond, accent)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = text,
            style = TodayBody.copy(fontSize = 15.sp, lineHeight = 21.sp),
            color = ink,
        )
    }
}

/**
 * Three orbits resolving into a seal.
 *
 * [progress] 0..1 drives everything. Early on the orbits are wide ellipses at three different
 * tilts, slowly turning; as progress rises each one rounds into a circle, its tilt eases to
 * nothing and it contracts onto its radius in the seal, so the motion reads as orbits coming
 * to rest rather than as a spinner. Then the tick ring is inked in, and finally the mark.
 */
@Composable
private fun OrbitSeal(
    accent: Color,
    isDark: Boolean,
    progress: Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val p = progress.coerceIn(0f, 1f)
        val centre = Offset(size.width / 2f, size.height / 2f)
        val maxR = size.minDimension / 2f
        val hair = 1.dp.toPx()

        // One soft glow, which stays so the seal has weight. No bloom pulses.
        val glow = ((p - 0.2f) / 0.6f).coerceIn(0f, 1f)
        drawCircle(
            brush = Brush.radialGradient(
                0f to accent.copy(alpha = (if (isDark) 0.24f else 0.14f) * glow),
                0.55f to accent.copy(alpha = (if (isDark) 0.07f else 0.04f) * glow),
                1f to Color.Transparent,
                center = centre,
                radius = maxR,
            ),
            radius = maxR,
            center = centre,
        )

        // Orbits: final radius, starting tilt, starting flattening, spin offset.
        val orbits = listOf(
            OrbitSpec(finalR = 0.86f, startScale = 1.18f, tilt = -28f, flat = 0.38f, spin = 0f, width = 1.1f),
            OrbitSpec(finalR = 0.70f, startScale = 1.30f, tilt = 34f, flat = 0.30f, spin = 120f, width = 1.6f),
            OrbitSpec(finalR = 0.56f, startScale = 1.42f, tilt = 82f, flat = 0.46f, spin = 240f, width = 1.1f),
        )
        val settle = (p / 0.72f).coerceIn(0f, 1f)
        val ease = 1f - (1f - settle) * (1f - settle) * (1f - settle)
        orbits.forEachIndexed { i, o ->
            val r = maxR * o.finalR * (o.startScale + (1f - o.startScale) * ease)
            val squash = o.flat + (1f - o.flat) * ease
            val angle = o.tilt * (1f - ease) + o.spin * (1f - ease) * 0.35f
            val alpha = (0.25f + 0.75f * ((p - i * 0.06f) / 0.3f).coerceIn(0f, 1f)) *
                (if (i == 1) 1f else 0.62f)
            rotate(degrees = angle, pivot = centre) {
                drawOval(
                    color = accent.copy(alpha = alpha),
                    topLeft = Offset(centre.x - r, centre.y - r * squash),
                    size = Size(r * 2f, r * 2f * squash),
                    style = Stroke(width = o.width * hair),
                )
            }
            // A small body riding each orbit until it comes to rest on the seal's edge.
            val bodyAlpha = (1f - ((p - 0.62f) / 0.25f).coerceIn(0f, 1f)) * 0.9f
            if (bodyAlpha > 0.02f) {
                val theta = ((o.spin + 300f * (1f - ease)) * PI / 180.0)
                val bx = r * cos(theta).toFloat()
                val by = r * squash * sin(theta).toFloat()
                val rad = angle * PI / 180.0
                val rx = (bx * cos(rad) - by * sin(rad)).toFloat()
                val ry = (bx * sin(rad) + by * cos(rad)).toFloat()
                drawCircle(accent.copy(alpha = bodyAlpha), radius = 2.4f * hair, center = Offset(centre.x + rx, centre.y + ry))
            }
        }

        // The seal: a tick ring inked in around the middle orbit.
        val ticks = ((p - 0.55f) / 0.3f).coerceIn(0f, 1f)
        if (ticks > 0f) {
            val count = 48
            val shown = (count * ticks).toInt()
            val inner = maxR * 0.60f
            val outer = maxR * 0.655f
            for (k in 0 until shown) {
                val a = (k * 360.0 / count - 90.0) * PI / 180.0
                val long = k % 4 == 0
                val o = if (long) outer + 1.5f * hair else outer
                drawLine(
                    color = accent.copy(alpha = if (long) 0.85f else 0.45f),
                    start = Offset(centre.x + inner * cos(a).toFloat(), centre.y + inner * sin(a).toFloat()),
                    end = Offset(centre.x + o * cos(a).toFloat(), centre.y + o * sin(a).toFloat()),
                    strokeWidth = hair,
                    cap = StrokeCap.Round,
                )
            }
        }

        // The disc and the mark, last.
        val mark = ((p - 0.72f) / 0.28f).coerceIn(0f, 1f)
        if (mark > 0f) {
            val discR = maxR * 0.44f
            drawCircle(accent.copy(alpha = (if (isDark) 0.10f else 0.07f) * mark), radius = discR, center = centre)
            drawCircle(accent.copy(alpha = 0.9f * mark), radius = discR, center = centre, style = Stroke(width = 1.8f * hair))
            drawCheck(centre, discR * 0.46f, accent.copy(alpha = mark), mark, 2.6f * hair)
        }
    }
}

private data class OrbitSpec(
    val finalR: Float,
    val startScale: Float,
    val tilt: Float,
    val flat: Float,
    val spin: Float,
    val width: Float,
)

/** A check drawn as one stroke, revealed along its length by [reveal]. */
private fun DrawScope.drawCheck(centre: Offset, r: Float, color: Color, reveal: Float, width: Float) {
    val a = Offset(centre.x - r * 0.95f, centre.y + r * 0.02f)
    val b = Offset(centre.x - r * 0.25f, centre.y + r * 0.68f)
    val c = Offset(centre.x + r * 1.0f, centre.y - r * 0.62f)
    val first = (b - a).getDistance()
    val second = (c - b).getDistance()
    val drawn = (first + second) * reveal.coerceIn(0f, 1f)
    val path = Path().apply {
        moveTo(a.x, a.y)
        if (drawn <= first) {
            val f = drawn / first
            lineTo(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f)
        } else {
            lineTo(b.x, b.y)
            val f = (drawn - first) / second
            lineTo(b.x + (c.x - b.x) * f, b.y + (c.y - b.y) * f)
        }
    }
    drawPath(path, color, style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}
