package com.orbitara.astrology.ui.components

import androidx.compose.ui.util.lerp
import kotlin.math.floor
import kotlinx.coroutines.launch
import com.orbitara.astrology.utils.rememberOnScreen
import com.orbitara.astrology.utils.rememberHapticFeedback
import com.orbitara.astrology.utils.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.animateFloatAsState
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas as NativeCanvas
import android.graphics.Paint
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import com.orbitara.astrology.utils.LocalMotionPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * A planet as a real globe: its surface map (Solar System Scope, CC BY 4.0, from NASA data)
 * wrapped on a sphere that turns slowly, with light from the upper left. Saturn wears its rings,
 * drawn behind and in front of it. Still under Reduce Motion.
 */
internal object PlanetMaps {
    private val globes = setOf("sun", "mercury", "venus", "mars", "jupiter", "saturn", "uranus", "neptune")

    /** Textured vertices draw on the GPU from Android 10; earlier phones keep the still picture. */
    fun has(id: String): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && id in globes

    /** Tilt of the axis, in degrees, as each planet leans. */
    fun tilt(id: String): Float = when (id) {
        "sun" -> 7f; "mars" -> 25f; "jupiter" -> 3f; "saturn" -> 14f; "uranus" -> 82f; "neptune" -> 28f; else -> 2f
    }

    internal fun shader(context: Context, name: String, wrap: Shader.TileMode, sample: Int = 1): Pair<BitmapShader, Int>? = runCatching {
        context.assets.open("planets/$name.webp").use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        }
            ?.let { BitmapShader(it, wrap, Shader.TileMode.CLAMP) to it.width }
    }.getOrNull()
}

/** The last few maps stay ready, so paging back and forth never blinks. */
private val loadedGlobes = android.util.LruCache<String, Globe>(14)

private val GlobeSettle = CubicBezierEasing(0.22f, 0.61f, 0.2f, 1f)

/** Gathers speed gently, then glides for most of the way. */
private val GlobeTurn = CubicBezierEasing(0.45f, 0.05f, 0.15f, 1f)

private val SandRing = android.graphics.LightingColorFilter(0xFFD9CBB0.toInt(), 0)

private class Globe(val surface: Paint, val mapWidth: Float, val ring: Paint?, val ringWidth: Float)

@Composable
internal fun PlanetGlobe(id: String, size: Dp, modifier: Modifier = Modifier, turnMillis: Int? = 70_000,
    /** A large globe: it arrives with the sunrise, and a tap turns it once. */
    playful: Boolean = false,
    /** Extra turn, in whole revolutions, from whatever is being dragged around it. */
    nudge: () -> Float = { 0f },
) {
    val context = LocalContext.current.applicationContext
    val motion = LocalMotionPreferences.current
    val reduce = motion.reduceMotion
    // A thumbnail needs a quarter of the map; a full page needs all of it.
    val sample = if (size.value <= 64f) 4 else 1
    val key = "$id@$sample"
    val globe by produceState(loadedGlobes[key], key) {
        if (value == null) value = withContext(Dispatchers.IO) {
            val map = PlanetMaps.shader(context, id, Shader.TileMode.REPEAT, sample) ?: return@withContext null
            val ring = if (id == "saturn") PlanetMaps.shader(context, "saturn_ring", Shader.TileMode.CLAMP) else null
            fun paint(s: BitmapShader) = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { shader = s }
            Globe(paint(map.first), map.second.toFloat(), ring?.let { paint(it.first) }, ring?.second?.toFloat() ?: 0f)
        }?.also { loadedGlobes.put(key, it) }
    }
    val arrived by animateFloatAsState(if (globe == null) 0f else 1f, if (reduce) snap() else tween(700), label = "globe_arrives")
    val turn: State<Float> = if (!motion.allowAmbientMotion || turnMillis == null) remember { mutableFloatStateOf(0.2f) } else {
        rememberInfiniteTransition(label = "globe").animateFloat(
            0f, 1f, infiniteRepeatable(tween(turnMillis, easing = LinearEasing), RepeatMode.Restart), label = "globe_turn",
        )
    }
    // A large globe arrives as a sunrise: a thin lit edge that widens to day while the planet
    // drifts to its place. A tap gives one calm turn. Nothing springs or swings back.
    val scope = rememberCoroutineScope()
    val haptic = rememberHapticFeedback()
    val onScreen = rememberOnScreen()
    val spin = remember { Animatable(0f) }
    val dawn = remember { Animatable(if (playful && !reduce) 0f else 1f) }
    LaunchedEffect(globe != null, onScreen.seen, reduce) {
        if (globe != null && onScreen.seen && playful && !reduce) {
            launch { spin.snapTo(-0.12f); spin.animateTo(0f, tween(3600, easing = GlobeSettle)) }
            dawn.animateTo(1f, tween(3200, 150, GlobeSettle))
        } else if (reduce) dawn.snapTo(1f)
    }
    // The ring's brightest band is nearly white and would vanish on paper: sand there, ice at night.
    val paper = !com.orbitara.astrology.theme.OrbitaraTheme.colors.isDark
    val mesh = remember(sample) { SphereMesh(if (sample > 1) 12 else 28) }
    val rings = remember { RingMesh() }
    Canvas(
        modifier.requiredSize(size).then(onScreen.modifier).graphicsLayer { alpha = arrived }
            .then(
                if (!playful || reduce) Modifier else Modifier.pointerInput(id) {
                    detectTapGestures {
                        haptic.play(HapticFeedbackType.Light)
                        scope.launch { if (!spin.isRunning) spin.animateTo(spin.value + 0.5f, tween(4200, easing = GlobeTurn)) }
                    }
                },
            )
            .clearAndSetSemantics { },
    ) {
        val g = globe ?: return@Canvas
        g.ring?.colorFilter = if (paper) SandRing else null
        val r = this.size.minDimension / 2f / if (g.ring != null) 2.3f else 1.02f
        val cx = center.x
        val cy = center.y
        withTransform({ rotate(PlanetMaps.tilt(id), center) }) {
            drawIntoCanvas { canvas ->
                g.ring?.let { rings.draw(canvas.nativeCanvas, cx, cy, r, g.ringWidth, it, front = false) }
                // The mesh runs a pixel past the disc and is cut by a smooth circle.
                clipPath(Path().apply { addOval(Rect(center, r)) }) {
                    mesh.draw(canvas.nativeCanvas, cx, cy, r + 1.5f, turn.value + spin.value + nudge(), g.mapWidth, g.surface)
                }
            }
        }
        // Light. The Sun only darkens at its edge; everything else is lit from the upper left.
        val shade = if (id == "sun") {
            Brush.radialGradient(0.55f to Color.Transparent, 1f to Color(0xFF3A1400).copy(alpha = 0.5f), center = center, radius = r)
        } else {
            Brush.radialGradient(
                0f to Color.Transparent, 0.3f to Color.Black.copy(alpha = 0.04f), 0.55f to Color.Black.copy(alpha = 0.2f),
                0.78f to Color.Black.copy(alpha = 0.55f), 1f to Color.Black.copy(alpha = 0.86f),
                center = Offset(cx - r * lerp(1.25f, 0.42f, dawn.value), cy - r * lerp(0.75f, 0.38f, dawn.value)),
                radius = r * lerp(1.05f, 1.62f, dawn.value),
            )
        }
        drawCircle(shade, radius = r, center = center)
        g.ring?.let { ring ->
            withTransform({ rotate(PlanetMaps.tilt(id), center) }) {
                drawIntoCanvas { rings.draw(it.nativeCanvas, cx, cy, r, g.ringWidth, ring, front = true) }
            }
        }
    }
}

/** The half of a sphere that faces the reader, as a fixed grid; only the map slides under it. */
private class SphereMesh(private val rows: Int) {
    private val cols = rows
    private val count = (rows + 1) * (cols + 1)
    private val unitX = FloatArray(count)
    private val unitY = FloatArray(count)
    private val xy = FloatArray(count * 2)
    private val uv = FloatArray(count * 2)
    private val order = ShortArray(rows * cols * 6)

    init {
        var n = 0
        for (i in 0..rows) for (j in 0..cols) {
            val lat = PI * (i.toDouble() / rows - 0.5)
            val lon = PI * (j.toDouble() / cols - 0.5)
            unitX[n] = (cos(lat) * sin(lon)).toFloat()
            unitY[n] = sin(lat).toFloat()
            n++
        }
        var k = 0
        for (i in 0 until rows) for (j in 0 until cols) {
            val a = i * (cols + 1) + j
            val b = a + cols + 1
            for (v in intArrayOf(a, b, a + 1, a + 1, b, b + 1)) order[k++] = v.toShort()
        }
    }

    fun draw(canvas: NativeCanvas, cx: Float, cy: Float, r: Float, turn: Float, mapWidth: Float, paint: Paint) {
        val mapHeight = mapWidth / 2f
        val whole = turn - floor(turn)
        for (n in 0 until count) {
            xy[n * 2] = cx + unitX[n] * r
            xy[n * 2 + 1] = cy + unitY[n] * r
            val j = n % (cols + 1)
            val i = n / (cols + 1)
            // West to east across the map; the globe turns the way planets do.
            uv[n * 2] = (j.toFloat() / cols * 0.5f + 1f - whole) * mapWidth
            uv[n * 2 + 1] = (i.toFloat() / rows).coerceIn(0.002f, 0.998f) * mapHeight
        }
        canvas.drawVertices(NativeCanvas.VertexMode.TRIANGLES, xy.size, xy, 0, uv, 0, null, 0, order, 0, order.size, paint)
    }
}

/** Half of Saturn's rings, the near side or the far side. */
private class RingMesh {
    private val steps = 72
    private val xy = FloatArray((steps + 1) * 4)
    private val uv = FloatArray((steps + 1) * 4)

    fun draw(canvas: NativeCanvas, cx: Float, cy: Float, r: Float, width: Float, paint: Paint, front: Boolean) {
        for (s in 0..steps) {
            val a = PI * s / steps + if (front) 0.0 else PI
            val x = cos(a).toFloat()
            val y = sin(a).toFloat() * 0.3f
            val at = s * 4
            xy[at] = cx + x * r * 1.24f; xy[at + 1] = cy + y * r * 1.24f
            xy[at + 2] = cx + x * r * 2.27f; xy[at + 3] = cy + y * r * 2.27f
            uv[at] = 1f; uv[at + 1] = 4f
            uv[at + 2] = width - 1f; uv[at + 3] = 4f
        }
        canvas.drawVertices(NativeCanvas.VertexMode.TRIANGLE_STRIP, xy.size, xy, 0, uv, 0, null, 0, null, 0, 0, paint)
    }
}
