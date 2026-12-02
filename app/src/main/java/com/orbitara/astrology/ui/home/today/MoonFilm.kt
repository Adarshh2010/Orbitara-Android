package com.orbitara.astrology.ui.home.today

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import com.orbitara.astrology.data.LocalMoonSky
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext
import kotlin.math.floor

/**
 * One whole lunation in 72 frames, a frame every five degrees of elongation: NASA's Scientific
 * Visualization Studio, September 2026 (public domain, credited in ImageCreditsSheet), turned to
 * lunar north and cropped to the disc. The shadow along the terminator is the real one, craters
 * and all.
 */
internal object MoonFrames {
    const val COUNT = 72
    const val DEGREES = 360f / COUNT
    private val cache = object : LruCache<Int, ImageBitmap>(24 * 1024) {
        override fun sizeOf(key: Int, value: ImageBitmap) = value.width * value.height * 4 / 1024
    }

    fun cached(frame: Int, sample: Int): ImageBitmap? = cache.get(frame * 10 + sample)

    fun load(context: Context, frame: Int, sample: Int): ImageBitmap? = cached(frame, sample) ?: runCatching {
        context.assets.open("moon/%02d.webp".format(java.util.Locale.ROOT, frame)).use { input ->
            BitmapFactory.decodeStream(input, null, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
        }
    }.getOrNull()?.also { cache.put(frame * 10 + sample, it) }
}

/**
 * The Moon at [elongation] degrees past new, blended between its two nearest frames so that
 * moving the angle moves the light across the disc without a step. Frames are decoded off the
 * main thread; until one is ready the last one drawn stays, so the disc never blinks.
 */
@Composable
internal fun MoonFilm(elongation: () -> Float, size: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current.applicationContext
    val px = with(LocalDensity.current) { size.roundToPx() }
    val sample = when { px <= 160 -> 4; px <= 330 -> 2; else -> 1 }
    fun frameAt(angle: Float): Int = Math.floorMod(floor(angle / MoonFrames.DEGREES).toInt(), MoonFrames.COUNT)
    val frames = remember(sample) {
        mutableStateMapOf<Int, ImageBitmap>().apply {
            val first = frameAt(elongation())
            MoonFrames.load(context, first, sample)?.let { put(first, it) }
        }
    }
    val last = remember { arrayOfNulls<ImageBitmap>(1) }
    LaunchedEffect(sample) {
        snapshotFlow { frameAt(elongation()) }.distinctUntilChanged().collectLatest { at ->
            for (step in intArrayOf(0, 1, 2, -1, 3, -2)) {
                val n = Math.floorMod(at + step, MoonFrames.COUNT)
                if (n !in frames) withContext(Dispatchers.IO) { MoonFrames.load(context, n, sample) }?.let { frames[n] = it }
            }
            val near = (-4..5).map { Math.floorMod(at + it, MoonFrames.COUNT) }.toSet()
            frames.keys.toList().forEach { if (it !in near) frames.remove(it) }
        }
    }
    Canvas(modifier.size(size).clearAndSetSemantics { }) {
        val angle = elongation() / MoonFrames.DEGREES
        val at = frameAt(elongation())
        val base = frames[at] ?: last[0] ?: return@Canvas
        last[0] = base
        val whole = IntSize(this.size.width.toInt(), this.size.height.toInt())
        // A hair inside the edge, so no black from outside the disc shows on paper.
        val r = this.size.minDimension / 2f - 0.5f
        clipPath(Path().apply { addOval(Rect(center, r)) }) {
            drawImage(base, dstSize = whole, filterQuality = FilterQuality.High)
            val next = frames[(at + 1) % MoonFrames.COUNT]
            if (frames[at] != null && next != null) {
                drawImage(next, dstSize = whole, alpha = (angle - floor(angle)).coerceIn(0f, 1f), filterQuality = FilterQuality.High)
            }
        }
    }
}

/** The Moon's angle past new for a computed sky. */
internal val LocalMoonSky.filmAngle: Float get() = elongationDeg.toFloat()
