package com.orbitara.astrology.utils.report

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.Log
import androidx.core.content.res.ResourcesCompat
import com.orbitara.astrology.R
import com.orbitara.astrology.utils.PosterStock

/**
 * The printed-keepsake artwork shared by both paid reports: the Hevelius engraving plates,
 * the paper surface, and the three typefaces.
 *
 * ## Assets
 *
 * Every engraving ships twice in `drawable-nodpi`, both as alpha masks with white RGB:
 * - `engraving_<key>` is the figure itself, used on the dark Midnight stock, tinted a warm
 *   ivory-gold as if printed in metallic ink on black board;
 * - `engraving_<key>_ink` is the engraved line work, used on the light Ivory stock, tinted a
 *   dark sepia as if printed from the original copper plate.
 *
 * ## Memory
 *
 * Masks are decoded once, reduced to `ALPHA_8` (about 0.4 MB each at 720 px) and kept in a
 * small LRU. Evicted bitmaps are never recycled — a page being drawn on another thread may
 * still hold one — they are simply released to the GC. Nothing is decoded per page.
 *
 * ## Without a context
 *
 * [init] stores the application context (from `CosmicApplication.onCreate`). Until it runs —
 * in JVM unit tests, for instance — every loader returns null and every drawer draws nothing,
 * and the typefaces fall back to the platform serif and sans. Nothing here throws.
 */
object ReportArt {

    private const val TAG = "ReportArt"

    /** Figure mask tint on Midnight: warm ivory-gold. */
    private const val TINT_NIGHT = 0xFFE4D2A6.toInt()

    /** Ink mask tint on Ivory: dark sepia. */
    private const val TINT_SEPIA = 0xFF3B2F22.toInt()

    /** Keys with shipped engravings. Anything else draws nothing. */
    val KEYS: Set<String> = setOf(
        "aries", "taurus", "gemini", "cancer", "leo", "virgo",
        "libra", "scorpio", "sagittarius", "capricorn", "aquarius", "pisces",
        "argo", "cassiopeia", "cygnus", "dolphin", "dove", "draco", "hercules",
        "hounds", "lyra", "orion", "pegasus", "phoenix", "unicorn",
    )

    @Volatile
    private var appContext: Context? = null

    private val lock = Any()

    /** Access-ordered LRU of decoded masks, keyed by resource suffix ("leo", "leo_ink"). */
    private val masks = object : LinkedHashMap<String, Bitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean =
            size > MAX_CACHED_MASKS
    }
    private const val MAX_CACHED_MASKS = 16
    private val missing = HashSet<String>()

    private var grain: Bitmap? = null
    private var grainTried = false

    private var fontDisplay: Typeface? = null
    private var fontSans: Typeface? = null
    private var fontBody: Typeface? = null
    private var fontsTried = false

    fun init(context: Context) {
        appContext = context.applicationContext ?: context
    }

    // ── Typefaces ─────────────────────────────────────────────────────────────

    private fun loadFonts() {
        synchronized(lock) {
            if (fontsTried) return
            val ctx = appContext ?: return // retry once a context exists
            fontsTried = true
            fontDisplay = try {
                ResourcesCompat.getFont(ctx, R.font.cormorantgaramond_regular)
            } catch (t: Throwable) {
                Log.w(TAG, "Cormorant Garamond unavailable", t); null
            }
            fontSans = try {
                ResourcesCompat.getFont(ctx, R.font.dmsans_regular)
            } catch (t: Throwable) {
                Log.w(TAG, "DM Sans unavailable", t); null
            }
            fontBody = try {
                ResourcesCompat.getFont(ctx, R.font.newsreader_variable)
            } catch (t: Throwable) {
                Log.w(TAG, "Newsreader unavailable", t); null
            }
        }
    }

    /** Cormorant Garamond: titles, section headings, pull quotes. Falls back to the platform serif. */
    fun display(): Typeface {
        loadFonts()
        return fontDisplay ?: platform(Typeface.SERIF)
    }

    /** DM Sans: eyebrows, labels, folios. Falls back to the platform sans. */
    fun sans(): Typeface {
        loadFonts()
        return fontSans ?: platform(Typeface.SANS_SERIF)
    }

    /**
     * Newsreader: the reading face, the same one Orbitara's info sheets use. A text face drawn
     * for long reading on screens and paper. Falls back to the platform serif.
     */
    fun body(): Typeface {
        loadFonts()
        return fontBody ?: platform(Typeface.SERIF)
    }

    private fun platform(face: Typeface?): Typeface = face ?: Typeface.DEFAULT

    // ── Engraving plates ──────────────────────────────────────────────────────

    private fun resFor(name: String): Int? = when (name) {
        "aries" -> R.drawable.engraving_aries
        "aries_ink" -> R.drawable.engraving_aries_ink
        "taurus" -> R.drawable.engraving_taurus
        "taurus_ink" -> R.drawable.engraving_taurus_ink
        "gemini" -> R.drawable.engraving_gemini
        "gemini_ink" -> R.drawable.engraving_gemini_ink
        "cancer" -> R.drawable.engraving_cancer
        "cancer_ink" -> R.drawable.engraving_cancer_ink
        "leo" -> R.drawable.engraving_leo
        "leo_ink" -> R.drawable.engraving_leo_ink
        "virgo" -> R.drawable.engraving_virgo
        "virgo_ink" -> R.drawable.engraving_virgo_ink
        "libra" -> R.drawable.engraving_libra
        "libra_ink" -> R.drawable.engraving_libra_ink
        "scorpio" -> R.drawable.engraving_scorpio
        "scorpio_ink" -> R.drawable.engraving_scorpio_ink
        "sagittarius" -> R.drawable.engraving_sagittarius
        "sagittarius_ink" -> R.drawable.engraving_sagittarius_ink
        "capricorn" -> R.drawable.engraving_capricorn
        "capricorn_ink" -> R.drawable.engraving_capricorn_ink
        "aquarius" -> R.drawable.engraving_aquarius
        "aquarius_ink" -> R.drawable.engraving_aquarius_ink
        "pisces" -> R.drawable.engraving_pisces
        "pisces_ink" -> R.drawable.engraving_pisces_ink
        "argo" -> R.drawable.engraving_argo
        "argo_ink" -> R.drawable.engraving_argo_ink
        "cassiopeia" -> R.drawable.engraving_cassiopeia
        "cassiopeia_ink" -> R.drawable.engraving_cassiopeia_ink
        "cygnus" -> R.drawable.engraving_cygnus
        "cygnus_ink" -> R.drawable.engraving_cygnus_ink
        "dolphin" -> R.drawable.engraving_dolphin
        "dolphin_ink" -> R.drawable.engraving_dolphin_ink
        "dove" -> R.drawable.engraving_dove
        "dove_ink" -> R.drawable.engraving_dove_ink
        "draco" -> R.drawable.engraving_draco
        "draco_ink" -> R.drawable.engraving_draco_ink
        "hercules" -> R.drawable.engraving_hercules
        "hercules_ink" -> R.drawable.engraving_hercules_ink
        "hounds" -> R.drawable.engraving_hounds
        "hounds_ink" -> R.drawable.engraving_hounds_ink
        "lyra" -> R.drawable.engraving_lyra
        "lyra_ink" -> R.drawable.engraving_lyra_ink
        "orion" -> R.drawable.engraving_orion
        "orion_ink" -> R.drawable.engraving_orion_ink
        "pegasus" -> R.drawable.engraving_pegasus
        "pegasus_ink" -> R.drawable.engraving_pegasus_ink
        "phoenix" -> R.drawable.engraving_phoenix
        "phoenix_ink" -> R.drawable.engraving_phoenix_ink
        "unicorn" -> R.drawable.engraving_unicorn
        "unicorn_ink" -> R.drawable.engraving_unicorn_ink
        else -> null
    }

    /** Normalise "Leo", " leo " → "leo". */
    fun normaliseKey(key: String): String = key.trim().lowercase()

    /** True when [key] names a shipped engraving. */
    fun hasPlate(key: String?): Boolean = key != null && normaliseKey(key) in KEYS

    /** The mask for [key] on [stock], decoded once and cached; null when unavailable. */
    fun mask(key: String, stock: PosterStock): Bitmap? {
        val base = normaliseKey(key)
        if (base !in KEYS) return null
        val name = if (stock == PosterStock.Ivory) "${base}_ink" else base
        synchronized(lock) {
            masks[name]?.let { return it }
            if (name in missing) return null
            val ctx = appContext ?: return null
            val res = resFor(name)
            if (res == null) { missing.add(name); return null }
            val bmp = try {
                val opts = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.ALPHA_8
                    inScaled = false
                }
                val decoded = BitmapFactory.decodeResource(ctx.resources, res, opts)
                when {
                    decoded == null -> null
                    decoded.config == Bitmap.Config.ALPHA_8 -> decoded
                    else -> {
                        // Decoders often ignore ALPHA_8 for WebP; keep only the alpha channel,
                        // which is both the mask and a quarter of the memory.
                        val alpha = decoded.extractAlpha()
                        if (alpha !== decoded) decoded.recycle()
                        alpha
                    }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Could not decode engraving $name", t)
                null
            }
            if (bmp == null) missing.add(name) else masks[name] = bmp
            return bmp
        }
    }

    /** Height / width of the plate for [key] on [stock], or null when it cannot be drawn. */
    fun plateAspect(key: String, stock: PosterStock): Float? {
        val m = mask(key, stock) ?: return null
        if (m.width <= 0) return null
        return m.height.toFloat() / m.width.toFloat()
    }

    /**
     * Draw the engraving for [key], [width] wide with its aspect ratio preserved, its top-left
     * at ([left], [top]). Midnight uses the figure mask in ivory-gold, Ivory the line-ink mask in
     * sepia; [alpha] is 0..1. [mirror] flips it horizontally (for a facing pair).
     *
     * @return the height drawn, or 0 when the plate is unavailable (nothing is drawn).
     */
    fun drawPlate(
        canvas: Canvas,
        key: String,
        stock: PosterStock,
        left: Float,
        top: Float,
        width: Float,
        alpha: Float,
        mirror: Boolean = false,
    ): Float {
        if (width <= 0f || alpha <= 0f) return 0f
        val m = mask(key, stock) ?: return 0f
        val height = width * m.height / m.width.toFloat()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            color = if (stock == PosterStock.Ivory) TINT_SEPIA else TINT_NIGHT
            this.alpha = (alpha.coerceIn(0f, 1f) * 255f).toInt()
        }
        val dst = RectF(left, top, left + width, top + height)
        try {
            if (mirror) {
                canvas.save()
                canvas.scale(-1f, 1f, left + width / 2f, top + height / 2f)
                canvas.drawBitmap(m, null, dst, paint)
                canvas.restore()
            } else {
                canvas.drawBitmap(m, null, dst, paint)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Could not draw engraving $key", t)
            return 0f
        }
        return height
    }

    // ── Paper ─────────────────────────────────────────────────────────────────

    private fun grainTile(): Bitmap? {
        synchronized(lock) {
            if (grainTried) return grain
            val ctx = appContext ?: return null
            grainTried = true
            grain = try {
                BitmapFactory.decodeResource(
                    ctx.resources, R.drawable.paper_grain,
                    BitmapFactory.Options().apply { inScaled = false },
                )
            } catch (t: Throwable) {
                Log.w(TAG, "Could not decode paper grain", t); null
            }
            return grain
        }
    }

    /**
     * Fill the whole page with the stock's paper: flat colour, a fine tiled grain, and on
     * Midnight a barely perceptible darkening toward the corners, as on a real sheet of
     * dyed board under a lamp. No glow, no gradient anyone should consciously see.
     */
    fun drawPaper(canvas: Canvas, theme: ReportTheme) {
        val w = theme.page.widthPt
        val h = theme.page.heightPt
        canvas.drawRect(0f, 0f, w, h, Paint().apply { color = theme.paper; style = Paint.Style.FILL })

        // No grain. A bitmap grain tiled over every page printed as grey static on ivory,
        // looked like noise on screen, and added megabytes to each file. The paper colour
        // alone reads as paper.

        if (!theme.onLight) {
            try {
                val r = kotlin.math.hypot(w / 2f, h / 2f)
                val vignette = RadialGradient(
                    w / 2f, h * 0.46f, r,
                    intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.argb(46, 0, 0, 0)),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, w, h, Paint().apply { shader = vignette })
            } catch (t: Throwable) {
                Log.w(TAG, "Vignette draw failed", t)
            }
        }
    }
}
