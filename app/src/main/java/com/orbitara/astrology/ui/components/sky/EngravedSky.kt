package com.orbitara.astrology.ui.components.sky

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.R
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.utils.LocalMotionPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Orbitara's background: a real piece of sky, engraved.
 *
 * Three things, drawn as one print:
 *  1. The actual stars (to magnitude 5.2) and constellation lines around a constellation,
 *     from the Yale Bright Star catalogue via d3-celestial (BSD). Hairline, one ink colour.
 *  2. That constellation's figure from Hevelius's atlas (1690, public domain), placed exactly
 *     on its own stars. The alignment uses the three anchor stars Stellarium publishes for
 *     each plate; see design_assets/CREDITS.md.
 *  3. The constellation's own lines, a little stronger than the rest of the sky.
 *
 * Motion, each piece of it with a reason:
 *  - Once per plate per app session, the constellation draws itself: its lines are traced,
 *    the stars come on brightest first, then the engraving settles in under them.
 *  - Always, when ambient motion is allowed: the whole sky swings through a shallow arc
 *    around a point far above the screen, the way the real sky turns. About two degrees
 *    over a minute. Nothing twinkles, nothing glows, nothing is random.
 *  - With [scrollPx], the sky moves at a third of the page speed and fades as you read.
 *
 * Ink follows the theme: ivory on the night page, sepia on the day page, each with its own
 * plate (a night plate tinted dark would print as a photographic negative).
 */
@Composable
fun EngravedSky(
    plate: SkyPlate?,
    modifier: Modifier = Modifier,
    placement: SkyPlacement = SkyPlacement.HeaderEnd,
    intensity: Float = 1f,
    scrollPx: (() -> Int)? = null,
    fadeOutAfterDp: Int = 620,
    wash: Color? = null,
    grain: Boolean = true,
    dark: Boolean = OrbitaraTheme.colors.isDark,
) {
    val context = LocalContext.current
    val motion = LocalMotionPreferences.current
    val field = plate ?: SkyPlate.ORION
    val chart by produceState<SkyChart?>(initialValue = SkyCharts.cached(field.key), field) {
        if (value == null) value = SkyCharts.load(context)[field.key]
    }

    // The one-time reveal.
    val reveal = remember(field) {
        Animatable(if (motion.reduceMotion || SkyCharts.hasRevealed(field.key)) 1f else 0f)
    }
    LaunchedEffect(chart, field) {
        if (chart != null && reveal.value < 1f) {
            SkyCharts.markRevealed(field.key)
            reveal.animateTo(1f, tween(2800, easing = LinearEasing))
        }
    }

    val swing: State<Float> = if (motion.allowAmbientMotion) {
        rememberInfiniteTransition(label = "sky_swing").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(60_000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "sky_swing_phase",
        )
    } else {
        remember { mutableFloatStateOf(0.5f) }
    }

    // Breathing: a slow seven-second swell in brightness and a few pixels of drift, so the
    // sky feels like air, not print. Uniform across the plate (no per-star twinkle), and still
    // when the reader has asked for less motion.
    val breath: State<Float> = if (motion.allowAmbientMotion) {
        rememberInfiniteTransition(label = "sky_breath").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(7_000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "sky_breath_phase",
        )
    } else {
        remember { mutableFloatStateOf(0.5f) }
    }
    val header = placement == SkyPlacement.HeaderEnd || placement == SkyPlacement.HeaderStart
    val lower = placement == SkyPlacement.FooterStart || placement == SkyPlacement.FooterEnd || placement == SkyPlacement.Low

    val ink = if (dark) Color(0xFFEDE3D0) else Color(0xFF4A3828)
    val image: ImageBitmap? = plate?.let { ImageBitmap.imageResource(if (dark) it.night else it.day) }
    val grainImage = if (grain) ImageBitmap.imageResource(R.drawable.paper_grain) else null
    val grainBrush = remember(grainImage) {
        grainImage?.let { ShaderBrush(ImageShader(it, TileMode.Repeated, TileMode.Repeated)) }
    }
    val tint = remember(ink) { ColorFilter.tint(ink) }

    Box(modifier = modifier.fillMaxSize()) {
        if (wash != null || grainBrush != null) {
            Canvas(Modifier.fillMaxSize()) {
                if (wash != null) {
                    drawRect(
                        Brush.verticalGradient(
                            0f to wash,
                            0.42f to wash.copy(alpha = wash.alpha * 0.35f),
                            0.75f to Color.Transparent,
                        ),
                    )
                }
                grainBrush?.let {
                    drawRect(it, alpha = if (dark) 0.035f else 0.05f, blendMode = if (dark) BlendMode.Screen else BlendMode.Multiply)
                }
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val scrolled = scrollPx?.invoke() ?: 0
                    // The lower plate breathes out of step with the top one.
                    val b = if (lower) 1f - breath.value else breath.value
                    translationY = -scrolled * 0.33f + (b - 0.5f) * 8.dp.toPx()
                    val scrollFade = if (scrollPx == null) 1f
                    else (1f - scrolled / fadeOutAfterDp.dp.toPx()).coerceIn(0f, 1f)
                    alpha = scrollFade * (0.84f + 0.16f * b)
                    // Pivot far above and to the left: a small rotation reads as the sky turning.
                    transformOrigin = TransformOrigin(-0.4f, -0.9f)
                    rotationZ = -1f + 2f * swing.value
                },
        ) {
            val c = chart ?: return@Canvas
        val p = reveal.value
        val w = size.width
        val pw = w * placement.widthFraction
        val left = placement.alignX * (w - pw) + placement.offsetX * pw
        val top = placement.topFraction * size.height + placement.topDp.dp.toPx()
        fun x(u: Float) = left + u * pw
        fun y(v: Float) = top + v * pw
        val k = intensity.coerceIn(0f, 1.5f)
        // A header plate dissolves into the paper instead of running on under the words: full
        // strength at the top, gone before the reading begins. Applied per line, star and
        // slice of the engraving, so it needs no offscreen layer.
        val fadeFrom = HeaderDissolveFromDp.dp.toPx()
        val fadeTo = HeaderDissolveDp.dp.toPx()
        fun fade(py: Float): Float = if (!header) 1f else ease(clamp01((fadeTo - py) / (fadeTo - fadeFrom)))

        // 1. The rest of the sky, fading in.
        val fieldA = (if (dark) 0.15f else 0.13f) * k * ease(clamp01(p / 0.6f))
        val hair = 0.7.dp.toPx()
        val l = c.lines
        var i = 0
        while (i < l.size) {
            val fl = fade(maxOf(y(l[i + 1]), y(l[i + 3])))
            if (fl > 0.001f) drawLine(ink, Offset(x(l[i]), y(l[i + 1])), Offset(x(l[i + 2]), y(l[i + 3])), hair, alpha = fieldA * fl)
            i += 4
        }

        // 2. The engraving.
        if (image != null) {
            val plateA = (if (dark) 0.24f else 0.27f) * k * ease(clamp01((p - 0.35f) / 0.65f))
            if (plateA > 0.001f) {
                val ph = pw * image.height / image.width
                if (!header) {
                    drawImage(
                        image = image,
                        dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                        dstSize = IntSize(pw.roundToInt(), ph.roundToInt()),
                        alpha = plateA,
                        colorFilter = tint,
                    )
                } else {
                    // In thin horizontal slices, each at its own strength, so the engraving
                    // dissolves smoothly into the paper.
                    val slices = 48
                    for (k2 in 0 until slices) {
                        val srcTop = image.height * k2 / slices
                        val srcBottom = image.height * (k2 + 1) / slices
                        val dstTop = (top + ph * k2 / slices).roundToInt()
                        val dstBottom = (top + ph * (k2 + 1) / slices).roundToInt()
                        val a = plateA * fade((dstTop + dstBottom) / 2f)
                        if (a <= 0.001f || srcBottom <= srcTop || dstBottom <= dstTop) continue
                        drawImage(
                            image = image,
                            srcOffset = IntOffset(0, srcTop),
                            srcSize = IntSize(image.width, srcBottom - srcTop),
                            dstOffset = IntOffset(left.roundToInt(), dstTop),
                            dstSize = IntSize(pw.roundToInt(), dstBottom - dstTop),
                            alpha = a,
                            colorFilter = tint,
                        )
                    }
                }
            }
        }

        // 3. The constellation's own lines, traced.
        // Behind a header the traced lines run through the greeting and the date, so they sit a
        // step quieter there: still drawn, never competing with the words.
        val ownA = (if (header) (if (dark) 0.32f else 0.28f) else (if (dark) 0.44f else 0.40f)) * k
        val traced = c.ownTotal * ease(clamp01(p / 0.7f))
        val o = c.own
        var walked = 0f
        var j = 0
        val stroke = 1.1.dp.toPx()
        while (j < o.size && walked < traced) {
            val sx = x(o[j]); val sy = y(o[j + 1]); val ex = x(o[j + 2]); val ey = y(o[j + 3])
            val len = c.ownLengths[j / 4]
            val f = ((traced - walked) / len).coerceAtMost(1f)
            val fo = fade(maxOf(sy, ey))
            if (fo > 0.001f) drawLine(ink, Offset(sx, sy), Offset(sx + (ex - sx) * f, sy + (ey - sy) * f), stroke, StrokeCap.Round, alpha = ownA * fo)
            walked += len
            j += 4
        }

        // 4. Stars, brightest first.
        val s = c.stars
        val unit = 1.dp.toPx()
        var n = 0
        while (n < s.size) {
            val m = s[n + 2]
            val appear = clamp01((p * 1.5f - (m + 1.5f) / 7f) * 3f)
            if (appear > 0f) {
                val r = maxOf(0.55f, (5.6f - m) * 0.42f) * unit
                val a = (0.30f + 0.45f * clamp01((5.2f - m) / 4f)) * k * appear
                val fs = fade(y(s[n + 1]))
                if (fs > 0.001f) drawCircle(ink, r, Offset(x(s[n]), y(s[n + 1])), alpha = a * fs)
            }
            n += 3
        }

        }
    }
}

/**
 * The lower half of a page: a quieter companion constellation near the foot, over a faint warm
 * glow rising from the bottom edge, so a tall screen never ends in bare paper. Fixed in place
 * (it does not scroll), drawn under the content, in both themes.
 */
@Composable
fun LowerSky(
    plate: SkyPlate,
    modifier: Modifier = Modifier,
    placement: SkyPlacement = SkyPlacement.FooterStart,
    wash: Color? = null,
    intensity: Float = 0.55f,
    dark: Boolean = OrbitaraTheme.colors.isDark,
) {
    val glow = wash ?: if (dark) Color(0xFF3A3122).copy(alpha = 0.32f) else Color(0xFFE4D3B3).copy(alpha = 0.38f)
    Box(modifier = modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(
                Brush.verticalGradient(
                    0.48f to Color.Transparent,
                    0.82f to glow.copy(alpha = glow.alpha * 0.55f),
                    1f to glow,
                ),
            )
        }
        EngravedSky(
            plate = plate,
            modifier = Modifier.fillMaxSize(),
            placement = placement,
            intensity = intensity,
            wash = null,
            grain = false,
            dark = dark,
        )
    }
}

/** Where a header plate starts to dissolve into the paper, and where it is gone. */
private const val HeaderDissolveFromDp = 190
private const val HeaderDissolveDp = 420

/** Where the plate sits. Offsets are in plate widths; the sky around it follows. */
enum class SkyPlacement(
    val widthFraction: Float,
    val alignX: Float,
    val offsetX: Float,
    val topFraction: Float,
    val topDp: Int,
) {
    /** Top right, behind a large title, cropped by the edge. Home, Journal, Profile. */
    HeaderEnd(0.80f, 1f, 0.14f, 0f, 30),

    /** Top left, mirrored composition. Explore. */
    HeaderStart(0.80f, 0f, -0.16f, 0f, 40),

    /** Middle of the page, where an empty conversation or a centred title sits. */
    Center(0.86f, 0.5f, 0f, 0.24f, 0),

    /** The whole figure, small and centred, for a short strip such as an offer sheet's art. */
    Vignette(0.40f, 0.5f, 0f, 0f, 6),

    /** The whole figure, large and centred from the top of its box: a page's one picture. */
    Feature(0.74f, 0.5f, 0f, 0f, 4),

    /** Lower half: for screens whose top is busy. */
    Low(0.90f, 0.5f, 0.06f, 0.48f, 0),

    /** Bottom left, cropped by the edge: the quieter second plate of a page. */
    FooterStart(0.72f, 0f, -0.20f, 0.56f, 0),

    /** Bottom right, mirrored. */
    FooterEnd(0.72f, 1f, 0.18f, 0.56f, 0),
}

/** Every plate in the app. Explicit references so resource shrinking keeps them. */
enum class SkyPlate(val key: String, @DrawableRes val night: Int, @DrawableRes val day: Int) {
    ARIES("aries", R.drawable.engraving_aries, R.drawable.engraving_aries_ink),
    TAURUS("taurus", R.drawable.engraving_taurus, R.drawable.engraving_taurus_ink),
    GEMINI("gemini", R.drawable.engraving_gemini, R.drawable.engraving_gemini_ink),
    CANCER("cancer", R.drawable.engraving_cancer, R.drawable.engraving_cancer_ink),
    LEO("leo", R.drawable.engraving_leo, R.drawable.engraving_leo_ink),
    VIRGO("virgo", R.drawable.engraving_virgo, R.drawable.engraving_virgo_ink),
    LIBRA("libra", R.drawable.engraving_libra, R.drawable.engraving_libra_ink),
    SCORPIO("scorpio", R.drawable.engraving_scorpio, R.drawable.engraving_scorpio_ink),
    SAGITTARIUS("sagittarius", R.drawable.engraving_sagittarius, R.drawable.engraving_sagittarius_ink),
    CAPRICORN("capricorn", R.drawable.engraving_capricorn, R.drawable.engraving_capricorn_ink),
    AQUARIUS("aquarius", R.drawable.engraving_aquarius, R.drawable.engraving_aquarius_ink),
    PISCES("pisces", R.drawable.engraving_pisces, R.drawable.engraving_pisces_ink),

    /** Ask: the swan, the messenger. */
    CYGNUS("cygnus", R.drawable.engraving_cygnus, R.drawable.engraving_cygnus_ink),

    /** Journal: the winged horse of the Muses. */
    PEGASUS("pegasus", R.drawable.engraving_pegasus, R.drawable.engraving_pegasus_ink),

    /** Explore: the ship Argo. */
    ARGO("argo", R.drawable.engraving_argo, R.drawable.engraving_argo_ink),

    /** Profile: the seated queen. */
    CASSIOPEIA("cassiopeia", R.drawable.engraving_cassiopeia, R.drawable.engraving_cassiopeia_ink),

    /** Tarot: the dragon that guards the pole. */
    DRACO("draco", R.drawable.engraving_draco, R.drawable.engraving_draco_ink),

    /** Everywhere else: the hunter, the constellation most people can find. */
    ORION("orion", R.drawable.engraving_orion, R.drawable.engraving_orion_ink);

    companion object {
        fun forSign(name: String): SkyPlate? {
            val n = name.trim().lowercase()
            return entries.take(12).firstOrNull { n.startsWith(it.key.take(3)) }
        }
    }
}

@Immutable
class SkyChart(
    val stars: FloatArray,
    val lines: FloatArray,
    val own: FloatArray,
) {
    val ownLengths: FloatArray = FloatArray(own.size / 4) { i ->
        val dx = own[i * 4 + 2] - own[i * 4]
        val dy = own[i * 4 + 3] - own[i * 4 + 1]
        // Plate-width units; the drawing scales them, and only the ratios matter for tracing.
        sqrt(dx * dx + dy * dy).coerceAtLeast(1e-4f)
    }
    val ownTotal: Float = ownLengths.sum()
}

/** res/raw/sky_charts.json, parsed once per process off the main thread. */
object SkyCharts {
    @Volatile private var charts: Map<String, SkyChart>? = null
    private val revealed = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    fun cached(key: String): SkyChart? = charts?.get(key)
    fun hasRevealed(key: String) = key in revealed
    fun markRevealed(key: String) { revealed += key }

    suspend fun load(context: Context): Map<String, SkyChart> {
        charts?.let { return it }
        return withContext(Dispatchers.Default) {
            charts ?: runCatching { parse(context) }.getOrDefault(emptyMap()).also { charts = it }
        }
    }

    /** For drawing off the main thread outside Compose (share cards): parses once, then cached. */
    fun loadNow(context: Context): Map<String, SkyChart> =
        charts ?: runCatching { parse(context) }.getOrDefault(emptyMap()).also { charts = it }

    private fun parse(context: Context): Map<String, SkyChart> {
        val text = context.resources.openRawResource(R.raw.sky_charts).bufferedReader().use { it.readText() }
        val root = JSONObject(text)
        val out = HashMap<String, SkyChart>()
        root.keys().forEach { key ->
            val o = root.getJSONObject(key)
            out[key] = SkyChart(o.getJSONArray("s").floats(), o.getJSONArray("l").floats(), o.getJSONArray("p").floats())
        }
        return out
    }

    private fun JSONArray.floats() = FloatArray(length()) { getDouble(it).toFloat() }
}

private val SkyEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private fun ease(t: Float) = SkyEase.transform(t)
private fun clamp01(v: Float) = v.coerceIn(0f, 1f)
