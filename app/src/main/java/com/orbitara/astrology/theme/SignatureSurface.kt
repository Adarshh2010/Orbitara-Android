package com.orbitara.astrology.theme

import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.max
import kotlin.random.Random

/**
 * The app's signature ground: a dark field with film grain and a soft vignette.
 *
 * ## Why grain, and why this is the whole trick
 *
 * The brief was "3D visuals, realistic graphics, something signature". The reference given was
 * Co-Star — which has no 3D at all. Its identity is monochrome restraint, one serif, brutal
 * spacing, and a texture over a flat ground; design critiques of it keep landing on the same
 * point, that the *absence* of visual noise is what lets the content read as considered.
 * Co-Star's only real motion moment is a single orbiting-planets animation.
 *
 * Texture is what separates "a dark screen" from "an object". A flat #0A0A12 fill reads as an
 * unstyled default no matter what is placed on it, because real surfaces are never perfectly
 * uniform — the eye reads uniformity as absence of material. A few percent of luminance noise
 * is enough to make the same colour read as paper, film or ink.
 *
 * ## Why it costs nothing
 *
 * The alternative to this — and what the codebase was doing elsewhere — is generating noise per
 * frame in a draw block. Instead the grain is one small bitmap, generated once from a *seeded*
 * generator and tiled by the GPU through an [ImageShader]. Per frame this is a single
 * `drawRect` against a cached shader: no allocation, no per-pixel work on the CPU, no
 * invalidation. It is affordable on the low-end devices that made the app feel slow, which is
 * the reason it is a texture and not a particle field.
 *
 * The seed is fixed so the grain is identical on every launch and every device. Random noise
 * that re-rolls would shimmer between frames — the one thing that would make this expensive to
 * look at as well as to draw.
 */
private const val GRAIN_TILE_PX = 128
private const val GRAIN_SEED = 0x0B17A2AL

/**
 * A tiled noise bitmap, built once per process.
 *
 * 128x128 is the smallest tile where repetition is not visible at arm's length: below about
 * 64px the eye starts to find the seam, and above 256 the allocation stops being free for no
 * further benefit. Alpha-only variation — the colour is always black — so the grain darkens
 * rather than tinting, and can sit over any ground colour without shifting its hue.
 */
private val grainTile: ImageBitmap by lazy {
    val random = Random(GRAIN_SEED)
    val pixels = IntArray(GRAIN_TILE_PX * GRAIN_TILE_PX) {
        // Alpha in a narrow band. Above roughly 40/255 the texture stops reading as grain and
        // starts reading as dirt on the screen.
        val alpha = random.nextInt(0, 26)
        alpha shl 24
    }
    android.graphics.Bitmap
        .createBitmap(pixels, GRAIN_TILE_PX, GRAIN_TILE_PX, android.graphics.Bitmap.Config.ARGB_8888)
        .asImageBitmap()
}

/**
 * The signature ground treatment: base colour, grain, then vignette.
 *
 * Order matters. Grain sits *under* the vignette so the corners darken the texture along with
 * everything else — grain painted on top of a vignette reads as an overlay effect rather than
 * as a property of the surface.
 *
 * @param base the ground colour. Defaults to [DeepSpace], the app's deep-space value.
 * @param grainAlpha strength of the texture. The default is deliberately low; it should be
 *   invisible as an effect and only noticeable if you remove it.
 * @param vignette how much the edges fall off. Zero disables it.
 */
fun Modifier.orbitaraGround(
    base: Color = DeepSpace,
    grainAlpha: Float = 0.055f,
    vignette: Float = 0.38f,
): Modifier = composed {
    // The shader is remembered rather than rebuilt: an ImageShader wraps a native object, and
    // constructing one per draw would undo the entire point of caching the tile.
    val grainBrush = remember {
        ShaderBrush(ImageShader(grainTile, TileMode.Repeated, TileMode.Repeated))
    }

    drawWithCache {
        // Radial falloff sized to the diagonal so the corners are reached on any aspect ratio.
        // Built here, not per frame — this block re-runs only when the size changes.
        val edge = Brush.radialGradient(
            colors = listOf(Color.Transparent, Color.Black.copy(alpha = vignette)),
            center = Offset(size.width / 2f, size.height / 2f),
            radius = max(size.width, size.height) * 0.72f,
        )

        onDrawBehind {
            drawRect(color = base)
            drawRect(brush = grainBrush, alpha = grainAlpha)
            if (vignette > 0f) drawRect(brush = edge)
        }
    }
}

/**
 * Grain on its own, for surfaces that already own their background.
 *
 * Used where a card or sheet has its own fill and only needs the material, not the ground —
 * applying the full [orbitaraGround] there would paint over the fill it is meant to sit on.
 */
fun Modifier.orbitaraGrain(alpha: Float = 0.045f): Modifier = composed {
    val grainBrush = remember {
        ShaderBrush(ImageShader(grainTile, TileMode.Repeated, TileMode.Repeated))
    }
    drawWithCache {
        onDrawWithContent {
            drawContent()
            drawRect(brush = grainBrush, alpha = alpha)
        }
    }
}
