package com.orbitara.astrology.utils

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.data.KundaliChartLayout
import com.orbitara.astrology.data.ReferralManager
import com.orbitara.astrology.data.ascendantLongitudeOrNull
import com.orbitara.astrology.data.plottableBodies
import com.orbitara.astrology.data.birthDateOrNull
import com.orbitara.astrology.data.westernView
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Ink colours for the chart renderers.
 *
 * The wheel is drawn on two very different stocks: a black story card and, for the
 * print export, ivory paper. Glyph colours that read well on one are invisible on the
 * other — [getPlanetColor] returns gold and silver for the Sun and Moon, which vanish
 * on cream — so the palette travels with the draw call instead of being hardcoded.
 *
 * @param frame rings, spokes and house divisions
 * @param glyph zodiac symbols and house numbers
 * @param onLight true when painting on paper: planet colours are darkened for contrast
 */
internal data class ChartPalette(
    val frame: Int,
    val glyph: Int,
    val onLight: Boolean = false,
) {
    /**
     * Planet colour adjusted for the stock.
     *
     * On paper the hue is kept but the value is capped and saturation lifted, so
     * Mercury stays recognisably green while gaining enough density to survive
     * being printed on cream. Untouched on dark, where the originals are tuned.
     */
    fun planetColor(name: String): Int {
        val base = com.orbitara.astrology.data.getPlanetColor(name).toInt()
        if (!onLight) return base
        val hsv = FloatArray(3)
        Color.colorToHSV(base, hsv)
        hsv[1] = (hsv[1] * 1.35f).coerceAtMost(1f)
        hsv[2] = hsv[2].coerceAtMost(0.55f)
        return Color.HSVToColor(hsv)
    }

    companion object {
        /** The story-card palette. Values match what the cards drew before the palette existed. */
        val Midnight = ChartPalette(
            frame = Color.parseColor(ShareUtils.GOLD),
            glyph = Color.parseColor(ShareUtils.MUTED),
        )
    }
}

/** One planet abbreviation, already fitted to its kundali compartment. */
private class KundaliGlyph(
    val body: com.orbitara.astrology.data.PlanetPosition,
    val label: String,
    val x: Float,
    val centerY: Float,
    val textSize: Float,
)

/** Glyph sizes tried in order, largest first, before a compartment is declared too tight. */
private val KUNDALI_GLYPH_SCALES = listOf(1f, 0.92f, 0.84f, 0.76f, 0.68f, 0.6f, 0.52f)

object ShareUtils {
    private const val CARD_W = 1080
    private const val CARD_H = 1920

    // Brand palette. Internal rather than private so ChartPrintRenderer paints the
    // fine-art poster from the same four values — a poster that drifted from the
    // share card would read as a different product.
    //
    // GOLD is the guideline-sheet gold, matching StardustGold in the theme. It used to be
    // #D4AF37, a third gold on top of the theme's and the brand mark's. These cards are
    // the most public thing the app produces — they get posted where the logo isn't — so
    // an off-brand gold here is the version of it that actually costs something.
    internal const val GOLD = "#C6A76A"
    internal const val CYAN = "#66FCF1"
    internal const val MUTED = "#C5C6C7"
    internal const val BG_DARK = "#0B0C10"

    // Card ids. Each one is three things at once — the cached file name, the analytics
    // content type, and the link's utm_medium — so they are named once and reused rather
    // than retyped at every call.
    private const val CARD_MATCH = "match_card"
    private const val CARD_NATAL = "natal_chart"
    private const val CARD_READING = "reading"
    private const val CARD_STREAK = "streak"

    /**
     * The invitation printed on the card and repeated beside the link in the message.
     *
     * One string per card, used in both places: a recipient who reads "start your streak"
     * on the image and something unrelated in the chat bubble is being asked two different
     * questions, and answers neither.
     */
    private fun cardInvitation(cardType: String): String = when (cardType) {
        CARD_MATCH -> "Check your compatibility on Orbitara"
        CARD_NATAL -> "Get your free birth chart on Orbitara"
        CARD_READING -> "Read yours on Orbitara"
        CARD_STREAK -> "Start your streak on Orbitara"
        else -> "Read yours on Orbitara"
    }

    fun shareMatchCard(context: Context, userName: String, partnerName: String, score: Int) {
        val bitmap = Bitmap.createBitmap(CARD_W, CARD_H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawCardBackground(canvas)

        val pct = score.coerceIn(0, 100)

        val eyebrowPaint = Paint().apply {
            color = Color.parseColor(GOLD)
            textSize = 46f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
            letterSpacing = 0.3f
        }
        canvas.drawText("COSMIC COMPATIBILITY", CARD_W / 2f, 300f, eyebrowPaint)

        // Names, auto-shrunk so long pairings never clip the edges.
        val namePaint = Paint().apply {
            color = Color.WHITE
            textSize = 76f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val u = userName.ifBlank { "You" }
        val namesText = if (partnerName.isNotBlank()) "$u  &  $partnerName" else u
        while (namePaint.measureText(namesText) > CARD_W - 160f && namePaint.textSize > 42f) {
            namePaint.textSize = namePaint.textSize - 4f
        }
        canvas.drawText(namesText, CARD_W / 2f, 440f, namePaint)

        drawScoreRing(canvas, CARD_W / 2f, 960f, 300f, pct)

        val (verdict, accent) = when {
            pct >= 90 -> "A match written in the stars" to CYAN
            pct >= 75 -> "Strong cosmic alignment" to CYAN
            pct >= 60 -> "A promising connection" to GOLD
            pct >= 45 -> "Worth the cosmic effort" to GOLD
            else -> "Karmic lessons ahead" to MUTED
        }
        val verdictPaint = Paint().apply {
            color = Color.parseColor(accent)
            textSize = 62f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        canvas.drawText(verdict, CARD_W / 2f, 1440f, verdictPaint)

        val subPaint = Paint().apply {
            color = Color.parseColor(MUTED)
            textSize = 44f
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        canvas.drawText("Compatibility score from your birth charts", CARD_W / 2f, 1520f, subPaint)

        drawCardFooter(canvas, cardInvitation(CARD_MATCH))
        shareBitmap(context, bitmap, CARD_MATCH, "My Cosmic Match", "Share Cosmic Match")
    }

    /**
     * Draws a circular avatar badge with a celestial gold border directly onto the card canvas.
     */
    private fun drawUserAvatarCircle(
        canvas: Canvas,
        context: Context,
        avatarId: String?,
        cx: Float,
        cy: Float,
        radius: Float,
        borderColor: Int = Color.parseColor(GOLD),
        borderWidth: Float = 4f,
    ) {
        try {
            val resId = com.orbitara.astrology.data.AvatarCatalog.getDrawableRes(avatarId)
            val drawable = androidx.core.content.ContextCompat.getDrawable(context, resId) ?: return
            val size = (radius * 2).toInt().coerceAtLeast(1)
            val srcBitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val srcCanvas = Canvas(srcBitmap)
            drawable.setBounds(0, 0, size, size)
            drawable.draw(srcCanvas)

            val avatarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                isFilterBitmap = true
                shader = android.graphics.BitmapShader(
                    srcBitmap,
                    android.graphics.Shader.TileMode.CLAMP,
                    android.graphics.Shader.TileMode.CLAMP
                )
            }
            canvas.save()
            canvas.translate(cx - radius, cy - radius)
            canvas.drawCircle(radius, radius, radius, avatarPaint)
            canvas.restore()

            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = borderColor
                style = Paint.Style.STROKE
                strokeWidth = borderWidth
            }
            canvas.drawCircle(cx, cy, radius + borderWidth / 2f, ringPaint)
        } catch (_: Throwable) {
            // Gracefully ignore if avatar asset cannot be decoded
        }
    }

    /**
     * Renders the user's natal chart as a 1080x1920 story card and opens the share sheet.
     *
     * The wheel is drawn directly with [Canvas] rather than captured from the on-screen
     * Composable: capture would inherit the phone's aspect ratio and theme scaling, and a
     * story-shaped card is what actually gets reposted.
     *
     * @param style "cosmic" draws the circular zodiac wheel, "vedic" draws the North Indian square.
     */
    fun shareNatalChart(
        context: Context,
        userName: String,
        chart: com.orbitara.astrology.data.NatalChartData,
        style: String = "cosmic",
        avatarId: String? = null,
    ) {
        val bitmap = Bitmap.createBitmap(CARD_W, CARD_H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawCardBackground(canvas)

        val resolvedAvatarId = avatarId ?: com.orbitara.astrology.data.UserManager.loadProfile(context)?.avatarId
        drawUserAvatarCircle(canvas, context, resolvedAvatarId, CARD_W / 2f, 150f, 52f)

        val titlePaint = Paint().apply {
            color = Color.parseColor(GOLD)
            textSize = 64f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        canvas.drawText("MY NATAL CHART", CARD_W / 2f, 255f, titlePaint)

        val namePaint = Paint().apply {
            color = Color.WHITE
            textSize = 48f
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        val displayName = userName.ifBlank { "Explorer" }
        canvas.drawText(displayName, CARD_W / 2f, 325f, namePaint)

        val centerY = 900f
        val radius = 400f
        // The wheel and its big three read the same zodiac as the app's wheel.
        val shown = if (style == "vedic") chart else chart.westernView(
            runCatching { com.orbitara.astrology.data.UserManager.loadProfile(context)?.birthDateOrNull() }.getOrNull()
        )
        if (style == "vedic") {
            drawVedicSquare(canvas, chart, CARD_W / 2f, centerY, radius)
        } else {
            val layout = NatalWheelRenderer.layout(shown, CARD_W / 2f, centerY, radius / 1.12f)
            NatalWheelRenderer.draw(canvas, layout, NatalWheelRenderer.Colors.dark())
        }

        // The big three — the part people actually screenshot.
        val bigThree = listOf(
            "☉ Sun" to shown.sunSign,
            "☽ Moon" to shown.moonSign,
            "↑ Rising" to shown.ascendant,
        )
        val labelPaint = Paint().apply {
            color = Color.parseColor(MUTED)
            textSize = 40f
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        val valuePaint = Paint().apply {
            color = Color.parseColor(CYAN)
            textSize = 54f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        bigThree.forEachIndexed { index, (label, value) ->
            val x = CARD_W * (index + 0.5f) / 3f
            canvas.drawText(label, x, 1500f, labelPaint)
            canvas.drawText(value, x, 1570f, valuePaint)
        }

        drawCardFooter(canvas, cardInvitation(CARD_NATAL))
        shareBitmap(context, bitmap, CARD_NATAL, "My Orbitara natal chart", "Share Natal Chart")
    }

    /**
     * Renders a reading (daily horoscope, oracle answer, insight) as a story card.
     * Long bodies are word-wrapped and truncated so the card never overflows.
     *
     * @param provenance the placements the reading was drawn from, already flattened to
     *   short display strings. When non-empty the card prints them as a receipt beneath
     *   the body — see the note on [drawProvenanceBlock] for why this matters more than
     *   it looks. Passed as plain strings rather than a `ReadingBasis` so this file stays
     *   free of a dependency on the viewmodel layer.
     */
    fun shareReading(
        context: Context,
        title: String,
        body: String,
        userName: String = "",
        provenance: List<String> = emptyList(),
        avatarId: String? = null,
    ) {
        val bitmap = Bitmap.createBitmap(CARD_W, CARD_H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawCardBackground(canvas)

        val resolvedAvatarId = avatarId ?: com.orbitara.astrology.data.UserManager.loadProfile(context)?.avatarId
        drawUserAvatarCircle(canvas, context, resolvedAvatarId, CARD_W / 2f, 150f, 50f)

        val titlePaint = Paint().apply {
            color = Color.parseColor(GOLD)
            textSize = 62f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        var y = 250f
        wrapText(title.uppercase(), titlePaint, CARD_W - 160f).take(3).forEach {
            canvas.drawText(it, CARD_W / 2f, y, titlePaint)
            y += 76f
        }

        if (userName.isNotBlank()) {
            val namePaint = Paint().apply {
                color = Color.parseColor(CYAN)
                textSize = 42f
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            }
            y += 16f
            canvas.drawText("for $userName", CARD_W / 2f, y, namePaint)
            y += 72f
        }

        // Divider keeps the eye moving from headline to body.
        val rulePaint = Paint().apply {
            color = Color.parseColor(GOLD)
            strokeWidth = 3f
            isAntiAlias = true
        }
        y += 32f
        canvas.drawLine(CARD_W / 2f - 90f, y, CARD_W / 2f + 90f, y, rulePaint)
        y += 90f

        val bodyPaint = Paint().apply {
            color = Color.WHITE
            textSize = 48f
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        // The receipt claims the bottom band of the card when there is one, so the body
        // has to yield the space rather than be overdrawn.
        val receipt = provenance.filter { it.isNotBlank() }.take(PROVENANCE_MAX_LINES)
        val bodyFloor = if (receipt.isEmpty()) 1620f else PROVENANCE_RULE_Y - 40f
        val maxLines = ((bodyFloor - y) / 68f).toInt().coerceAtLeast(1)
        val lines = wrapText(body.trim(), bodyPaint, CARD_W - 140f)
        lines.take(maxLines).forEachIndexed { index, line ->
            val text = if (index == maxLines - 1 && lines.size > maxLines) "$line…" else line
            canvas.drawText(text, CARD_W / 2f, y, bodyPaint)
            y += 68f
        }

        if (receipt.isNotEmpty()) drawProvenanceBlock(canvas, receipt)

        drawCardFooter(canvas, cardInvitation(CARD_READING))
        shareBitmap(context, bitmap, CARD_READING, title, "Share Reading")
    }

    /** Streak card — social proof that doubles as a retention nudge. */
    fun shareStreak(
        context: Context,
        userName: String,
        currentStreak: Int,
        longestStreak: Int,
        avatarId: String? = null,
    ) {
        val bitmap = Bitmap.createBitmap(CARD_W, CARD_H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawCardBackground(canvas)

        val resolvedAvatarId = avatarId ?: com.orbitara.astrology.data.UserManager.loadProfile(context)?.avatarId
        drawUserAvatarCircle(canvas, context, resolvedAvatarId, CARD_W / 2f, 150f, 52f)

        val titlePaint = Paint().apply {
            color = Color.parseColor(GOLD)
            textSize = 66f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        canvas.drawText("COSMIC STREAK", CARD_W / 2f, 255f, titlePaint)

        drawEmber(canvas, CARD_W / 2f, 400f, 200f)

        val bigPaint = Paint().apply {
            color = Color.parseColor("#FF9F0A")
            textSize = 300f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        canvas.drawText("$currentStreak", CARD_W / 2f, 950f, bigPaint)

        val unitPaint = Paint().apply {
            color = Color.WHITE
            textSize = 60f
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        canvas.drawText(if (currentStreak == 1) "DAY IN A ROW" else "DAYS IN A ROW", CARD_W / 2f, 1050f, unitPaint)

        val subPaint = Paint().apply {
            color = Color.parseColor(MUTED)
            textSize = 44f
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        val who = userName.ifBlank { "I" }
        canvas.drawText("$who kept the cosmos close", CARD_W / 2f, 1200f, subPaint)
        canvas.drawText("Personal best: $longestStreak days", CARD_W / 2f, 1280f, subPaint)

        drawCardFooter(canvas, cardInvitation(CARD_STREAK))
        shareBitmap(context, bitmap, CARD_STREAK, "$currentStreak day cosmic streak", "Share Streak")
    }

    /**
     * The plain invite: no card, just the offer and the link.
     *
     * Text rather than an image on purpose. The four cards above are shared because the
     * user wants to show something off; this is shared because they want the free questions, and
     * a bare message goes anywhere — SMS, email, a group chat — without a picture to
     * download first.
     *
     * The link carries the referral code when one has been registered. Without it the
     * message still installs the app and still attributes the campaign; it simply pays
     * nobody, which is the correct behaviour for the few seconds after a fresh sign-in
     * before the code comes back.
     */
    fun shareInvite(context: Context) {
        val code = ReferralManager.shareCode(context)
        val reward = ReferralManager.rewardQuestions

        val message = buildString {
            append("I've been using Orbitara for my birth chart and daily readings.")
            append("\n\n")
            append("Install it with my link and we each get $reward free questions:")
            append("\n")
            append(InviteLink.forInvite(code))
        }

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Join me on Orbitara")
            putExtra(Intent.EXTRA_TEXT, message)
        }
        // Coded vs uncoded rather than the code itself: one is a two-value dimension that
        // says whether the loop is actually wired, the other is a unique string per user
        // that would make the report unreadable and put an identifier in analytics.
        AnalyticsManager.logShare(
            contentType = "invite",
            itemId = if (code != null) "coded" else "uncoded",
        )
        context.startActivity(Intent.createChooser(intent, "Invite Friends"))
    }

    // ── Drawing helpers ──────────────────────────────────────────────────────

    /**
     * Hero compatibility dial for the match card. A soft radial glow sits behind a
     * muted full-circle track; a gradient arc sweeps [percent] of the ring from the
     * top; the score reads in the centre. Fully vector, so it stays crisp at 1080px.
     */
    private fun drawScoreRing(canvas: Canvas, cx: Float, cy: Float, radius: Float, percent: Int) {
        val glowPaint = Paint().apply {
            isAntiAlias = true
            shader = android.graphics.RadialGradient(
                cx, cy, radius * 1.5f,
                intArrayOf(Color.parseColor("#3366FCF1"), Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                android.graphics.Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(cx, cy, radius * 1.5f, glowPaint)

        val stroke = 26f
        val box = android.graphics.RectF(cx - radius, cy - radius, cx + radius, cy + radius)

        val trackPaint = Paint().apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            color = Color.parseColor(MUTED)
            alpha = 55
            isAntiAlias = true
        }
        canvas.drawCircle(cx, cy, radius, trackPaint)

        val arcPaint = Paint().apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
            isAntiAlias = true
            shader = android.graphics.SweepGradient(
                cx, cy,
                intArrayOf(Color.parseColor(GOLD), Color.parseColor(CYAN), Color.parseColor(GOLD)),
                floatArrayOf(0f, 0.5f, 1f),
            )
        }
        canvas.drawArc(box, -90f, 360f * (percent / 100f), false, arcPaint)

        val scorePaint = Paint().apply {
            color = Color.WHITE
            textSize = if (percent >= 100) 150f else 185f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        canvas.drawText("$percent%", cx, cy + 50f, scorePaint)

        val labelPaint = Paint().apply {
            color = Color.parseColor(MUTED)
            textSize = 42f
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
            letterSpacing = 0.3f
        }
        canvas.drawText("COSMIC MATCH", cx, cy + 145f, labelPaint)
    }

    /**
     * Vector ember for the streak card, drawn instead of the flame emoji.
     *
     * The emoji renders in the platform's own colour glyph set: it cannot be tinted to
     * the card's gold/amber palette, it changes shape across OEM font packs, and it
     * reads as clip art beside the vector wheel on the natal card. This is the Canvas
     * twin of the EmberMark composable used in-app.
     *
     * @param cx horizontal centre
     * @param topY y of the flame tip
     * @param height overall flame height
     */
    private fun drawEmber(canvas: Canvas, cx: Float, topY: Float, height: Float) {
        val halfW = height * 0.34f
        val bottomY = topY + height

        val outer = android.graphics.Path().apply {
            moveTo(cx, topY)
            cubicTo(cx + halfW, topY + height * 0.34f, cx + halfW * 0.86f, topY + height * 0.72f, cx, bottomY)
            cubicTo(cx - halfW * 0.86f, topY + height * 0.72f, cx - halfW, topY + height * 0.34f, cx, topY)
            close()
        }
        val outerPaint = Paint().apply {
            isAntiAlias = true
            shader = android.graphics.LinearGradient(
                cx, topY, cx, bottomY,
                Color.parseColor("#FFD60A"), Color.parseColor("#FF6B2C"),
                android.graphics.Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(outer, outerPaint)

        val coreTop = topY + height * 0.36f
        val coreHalfW = halfW * 0.46f
        val core = android.graphics.Path().apply {
            moveTo(cx, coreTop)
            cubicTo(cx + coreHalfW, coreTop + height * 0.24f, cx + coreHalfW * 0.8f, bottomY - height * 0.06f, cx, bottomY - height * 0.02f)
            cubicTo(cx - coreHalfW * 0.8f, bottomY - height * 0.06f, cx - coreHalfW, coreTop + height * 0.24f, cx, coreTop)
            close()
        }
        val corePaint = Paint().apply {
            isAntiAlias = true
            color = Color.parseColor("#FFF3C4")
            alpha = 190
        }
        canvas.drawPath(core, corePaint)
    }

    private val RASHI_SYMBOLS = listOf(
        "♈", "♉", "♊", "♋", "♌", "♍", "♎", "♏", "♐", "♑", "♒", "♓"
    )

    /**
     * Circular natal wheel: ascendant at 9 o'clock, the zodiac running counter-clockwise
     * from it, planets plotted at their true longitude.
     *
     * This is a rewrite, because what it drew before was not a natal chart. Sign sectors
     * were placed at `i * 30 - 90`, pinning 0° Aries to the top of the dial for every user,
     * so two people born a year apart got the same wheel with different glyph positions on
     * it — the ascendant, the thing the whole layout is supposed to be oriented from, was
     * plotted as a *body* on the orbit ring with an arrow for a glyph. The on-screen
     * `CosmicWheel` was fixed to the standard convention; the poster and the share card
     * kept printing the decoration. This brings them into agreement.
     *
     * Canvas measures 0° along +x and increases clockwise because y grows downward, while
     * the zodiac increases counter-clockwise, so the mapping subtracts:
     * `screen = 180 - (longitude - ascendant)`. At the ascendant that is 180° (left); at
     * ascendant + 90 it is 90° (bottom, the 4th cusp); + 180 is right (Descendant); + 270
     * is top (MC).
     *
     * Radii and type sizes stay fractions of [radius] so a 1080px story card and a poster
     * page come out of the same code.
     */
    internal fun drawCosmicWheel(
        canvas: Canvas,
        chart: com.orbitara.astrology.data.NatalChartData,
        cx: Float,
        cy: Float,
        radius: Float,
        palette: ChartPalette = ChartPalette.Midnight,
    ) {
        // Proportions carried over from the composable, expressed against its outer radius.
        val outerRadius = radius
        val innerRadius = radius * 0.826f
        val orbitRadius = radius * 0.739f
        val coreRadius = radius * 0.391f

        val ascendantLongitude = chart.ascendantLongitudeOrNull()
        // Without an ascendant there is no orientation and there are no houses. The sign
        // ring is still absolute and still correct, so it is drawn from 0° Aries and the
        // house numbers and horizon are omitted rather than invented.
        val orientation = ascendantLongitude ?: 0.0

        fun pointAt(r: Float, longitude: Double): Pair<Float, Float> {
            val rad = Math.toRadians(180.0 - (longitude - orientation))
            return (cx + r * cos(rad)).toFloat() to (cy + r * sin(rad)).toFloat()
        }

        val ring = Paint().apply {
            color = palette.frame
            style = Paint.Style.STROKE
            strokeWidth = radius * 0.008f
            isAntiAlias = true
        }
        canvas.drawCircle(cx, cy, outerRadius, ring)
        val hairline = Paint().apply {
            color = palette.frame
            style = Paint.Style.STROKE
            strokeWidth = radius * 0.004f
            alpha = 150
            isAntiAlias = true
        }
        canvas.drawCircle(cx, cy, innerRadius, hairline)
        canvas.drawCircle(cx, cy, coreRadius, hairline)

        // Degree ticks every 5°, longer every 10°. This is most of what makes a wheel read
        // as an instrument rather than a graphic: it shows the dial is a continuous 360°
        // scale and not twelve decorative wedges.
        val tick = Paint().apply {
            color = palette.frame
            isAntiAlias = true
        }
        for (degree in 0 until 360 step 5) {
            val major = degree % 10 == 0
            val length = (outerRadius - innerRadius) * if (major) 0.34f else 0.18f
            tick.strokeWidth = radius * if (major) 0.0035f else 0.002f
            tick.alpha = if (major) 130 else 80
            val (ox, oy) = pointAt(outerRadius, degree.toDouble())
            val (ix, iy) = pointAt(outerRadius - length, degree.toDouble())
            canvas.drawLine(ix, iy, ox, oy, tick)
        }

        // Sign cusps at 0° of each sign. Houses here are whole-sign, matching the Vedic
        // arithmetic in AstrologyApiClient.toNatalChart, so one set of dividers serves as
        // both the sign cusps and the house cusps.
        val cusp = Paint().apply {
            color = palette.frame
            strokeWidth = radius * 0.004f
            alpha = 120
            isAntiAlias = true
        }
        for (sign in 0 until 12) {
            val (sx, sy) = pointAt(coreRadius, sign * 30.0)
            val (ex, ey) = pointAt(outerRadius, sign * 30.0)
            canvas.drawLine(sx, sy, ex, ey, cusp)
        }

        val signPaint = Paint().apply {
            color = palette.glyph
            textSize = radius * 0.100f
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        val housePaint = Paint().apply {
            color = palette.glyph
            textSize = radius * 0.058f
            textAlign = Paint.Align.CENTER
            alpha = 170
            isAntiAlias = true
        }
        val ascendantSignIndex = ascendantLongitude
            ?.let { ((floor(it / 30.0).toInt() % 12) + 12) % 12 }
        for (sign in 0 until 12) {
            val midLongitude = sign * 30.0 + 15.0
            val (gx, gy) = pointAt((outerRadius + innerRadius) / 2f, midLongitude)
            canvas.drawText(RASHI_SYMBOLS[sign], gx, gy + signPaint.textSize / 3f, signPaint)

            if (ascendantSignIndex != null) {
                // Whole-sign houses: house 1 is the ascendant's own sign, counting forward.
                val house = ((sign - ascendantSignIndex) + 12) % 12 + 1
                val (hx, hy) = pointAt(innerRadius - radius * 0.062f, midLongitude)
                canvas.drawText("$house", hx, hy + housePaint.textSize / 3f, housePaint)
            }
        }

        // The four angles: the Ascendant–Descendant horizon and the MC–IC meridian. Without
        // them the dial has no visible "up".
        if (ascendantLongitude != null) {
            val horizon = Paint().apply {
                color = palette.glyph
                strokeWidth = radius * 0.005f
                isAntiAlias = true
            }
            listOf(0.0 to 200, 180.0 to 120, 90.0 to 120, 270.0 to 120).forEach { (offset, a) ->
                horizon.alpha = a
                val (sx, sy) = pointAt(coreRadius, ascendantLongitude + offset)
                val (ex, ey) = pointAt(outerRadius, ascendantLongitude + offset)
                canvas.drawLine(sx, sy, ex, ey, horizon)
            }
            val ascLabel = Paint().apply {
                color = palette.glyph
                textSize = radius * 0.058f
                textAlign = Paint.Align.LEFT
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val (lx, ly) = pointAt(outerRadius, ascendantLongitude)
            canvas.drawText("ASC", lx + radius * 0.026f, ly - radius * 0.026f, ascLabel)
        }

        // Planets at true longitude, angles excluded. Bodies within 8° of one another are
        // stepped inward a ring at a time: a conjunction is exactly the placement a reader
        // most wants to see, and the previous alternate-by-array-index scheme collided
        // whenever two neighbours happened to land on the same parity.
        val planetPaint = Paint().apply {
            textSize = radius * 0.120f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val retro = Paint().apply {
            color = if (palette.onLight) Color.parseColor("#B3261E") else Color.parseColor("#FF453A")
            textSize = radius * 0.060f
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        val plotted = chart.plottableBodies().sortedBy { it.longitude }
        val settled = mutableListOf<Double>()
        plotted.forEach { planet ->
            val tier = settled.count { seen ->
                val gap = abs(planet.longitude - seen).let { if (it > 180.0) 360.0 - it else it }
                gap < 8.0
            }
            settled += planet.longitude

            // Same step and same floor as the composable's bodyOrbitRadius, expressed
            // against the outer radius instead of the canvas width.
            val bodyRadius = (orbitRadius - tier * radius * 0.098f)
                .coerceAtLeast(radius * 0.467f)
            val (px, py) = pointAt(bodyRadius, planet.longitude)
            planetPaint.color = palette.planetColor(planet.name)
            canvas.drawText(
                com.orbitara.astrology.data.getPlanetSymbol(planet.name),
                px,
                py + radius * 0.042f,
                planetPaint,
            )
            if (planet.isRetrograde) {
                canvas.drawText("℞", px + radius * 0.074f, py - radius * 0.028f, retro)
            }
        }
    }

    /**
     * North Indian kundali: a fixed diamond-in-square where houses are static positions
     * and the sign numbers rotate with the ascendant.
     *
     * Geometry, abbreviations and sign arithmetic come from [KundaliChartLayout], the same
     * source the on-screen composable draws from. They used to be independent, and they
     * disagreed: this one wrote *house* numbers into the compartments — which say nothing,
     * since a North Indian chart's houses are fixed by position — while the screen wrote
     * rashi numbers rotated by the ascendant. A user comparing the poster they paid for
     * against the chart in the app was looking at two different documents.
     */
    internal fun drawVedicSquare(
        canvas: Canvas,
        chart: com.orbitara.astrology.data.NatalChartData,
        cx: Float,
        cy: Float,
        radius: Float,
        palette: ChartPalette = ChartPalette.Midnight,
    ) {
        val side = radius * 2f
        val originX = cx - radius
        val originY = cy - radius
        fun px(x: Float) = originX + x * side
        fun py(y: Float) = originY + y * side

        // As in drawCosmicWheel, metrics are radius fractions so the chart holds its
        // proportions from a 1080px story card up to a poster page.
        val frame = Paint().apply {
            color = palette.frame
            style = Paint.Style.STROKE
            strokeWidth = radius * 0.011f
            isAntiAlias = true
        }
        val divider = Paint().apply {
            color = palette.frame
            style = Paint.Style.STROKE
            strokeWidth = radius * 0.007f
            alpha = 180
            isAntiAlias = true
        }
        canvas.drawRect(originX, originY, originX + side, originY + side, frame)
        // Both diagonals and the inner diamond joining the side midpoints cut the square
        // into the twelve compartments.
        canvas.drawLine(originX, originY, originX + side, originY + side, divider)
        canvas.drawLine(originX + side, originY, originX, originY + side, divider)
        canvas.drawLine(px(0.5f), py(0f), px(1f), py(0.5f), divider)
        canvas.drawLine(px(1f), py(0.5f), px(0.5f), py(1f), divider)
        canvas.drawLine(px(0.5f), py(1f), px(0f), py(0.5f), divider)
        canvas.drawLine(px(0f), py(0.5f), px(0.5f), py(0f), divider)

        val ascendantRashi = KundaliChartLayout.ascendantRashi(chart)

        val signPaint = Paint().apply {
            color = palette.glyph
            textSize = radius * 0.072f
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
            alpha = 200
        }
        val byHouse = KundaliChartLayout.chartBodies(chart).groupBy { it.house }

        for (house in 1..12) {
            val index = house - 1

            // Rashi number against the outer boundary. Omitted, not guessed, when the
            // ascendant is unknown — every compartment's label depends on it.
            if (ascendantRashi != null) {
                val anchor = KundaliChartLayout.signAnchors[index]
                canvas.drawText(
                    KundaliChartLayout.signInHouse(ascendantRashi, house).toString(),
                    px(anchor.x),
                    py(anchor.y) - (signPaint.ascent() + signPaint.descent()) / 2f,
                    signPaint,
                )
            }

            val occupants = byHouse[house].orEmpty()
            if (occupants.isEmpty()) continue
            drawKundaliBodies(
                canvas = canvas,
                house = house,
                reserveSignSlot = ascendantRashi != null,
                bodies = occupants,
                side = side,
                originX = originX,
                originY = originY,
                baseTextSize = radius * 0.090f,
                palette = palette,
            )
        }
    }

    /**
     * Writes a house's planets into its compartment, shrinking to fit.
     *
     * Mirrors the fitting the composable does: each candidate row asks the compartment how
     * much width it offers where the row will sit, and the first size that fits wins. The
     * previous version drew a fixed 2x2 grid of glyphs at one size and silently dropped the
     * fifth planet in a house with `take(4)`, which on a printed chart is a body the reader
     * has no way to know is missing.
     */
    private fun drawKundaliBodies(
        canvas: Canvas,
        house: Int,
        reserveSignSlot: Boolean,
        bodies: List<com.orbitara.astrology.data.PlanetPosition>,
        side: Float,
        originX: Float,
        originY: Float,
        baseTextSize: Float,
        palette: ChartPalette,
    ) {
        val anchor = KundaliChartLayout.planetAnchors[house - 1]
        val padding = side * 0.014f
        val glyphPaint = Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.LEFT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val retroPaint = Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.LEFT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            color = if (palette.onLight) Color.parseColor("#B3261E") else Color.parseColor("#FF453A")
        }

        fun attempt(
            rows: List<List<com.orbitara.astrology.data.PlanetPosition>>,
            textSize: Float,
            relaxed: Boolean,
        ): List<KundaliGlyph>? {
            glyphPaint.textSize = textSize
            retroPaint.textSize = textSize * 0.66f
            val gap = textSize * 0.30f
            val rowHeight = textSize * 1.22f
            val blockTop = originY + anchor.y * side - rowHeight * rows.size / 2f
            val placed = ArrayList<KundaliGlyph>(bodies.size)

            rows.forEachIndexed { rowIndex, row ->
                val labels = row.map { KundaliChartLayout.vedicAbbreviation(it.name) }
                val widths = row.mapIndexed { i, body ->
                    glyphPaint.measureText(labels[i]) +
                        if (body.isRetrograde) retroPaint.measureText("R") else 0f
                }
                val rowWidth = widths.sum() + gap * (row.size - 1)
                val centerY = blockTop + rowHeight * (rowIndex + 0.5f)

                val span = KundaliChartLayout.availableRow(
                    house = house,
                    yTop = (centerY - rowHeight * 0.44f - originY) / side,
                    yBottom = (centerY + rowHeight * 0.44f - originY) / side,
                    reserveSignSlot = reserveSignSlot,
                ) ?: if (relaxed) 0f..1f else return null

                val low = originX + span.start * side + padding
                val high = originX + span.endInclusive * side - padding
                if (high - low < rowWidth && !relaxed) return null

                val half = rowWidth / 2f
                val centerX = if (high - low < rowWidth) {
                    (low + high) / 2f
                } else {
                    (originX + anchor.x * side).coerceIn(low + half, high - half)
                }

                var cursor = centerX - half
                row.forEachIndexed { i, body ->
                    placed += KundaliGlyph(
                        body = body,
                        label = labels[i],
                        x = cursor,
                        centerY = centerY,
                        textSize = textSize,
                    )
                    cursor += widths[i] + gap
                }
            }
            return placed
        }

        val splits = KundaliChartLayout.rowSplitCandidates(bodies.size)
        val placed = KUNDALI_GLYPH_SCALES.firstNotNullOfOrNull { scale ->
            val textSize = baseTextSize * scale
            splits.firstNotNullOfOrNull { perRow ->
                attempt(KundaliChartLayout.splitIntoRows(house, bodies, perRow), textSize, relaxed = false)
            }
        } ?: attempt(
            KundaliChartLayout.splitIntoRows(house, bodies, 2),
            baseTextSize * KUNDALI_GLYPH_SCALES.last(),
            relaxed = true,
        ).orEmpty()

        placed.forEach { glyph ->
            glyphPaint.textSize = glyph.textSize
            retroPaint.textSize = glyph.textSize * 0.66f
            glyphPaint.color = palette.planetColor(glyph.body.name)
            val baseline = glyph.centerY - (glyphPaint.ascent() + glyphPaint.descent()) / 2f
            canvas.drawText(glyph.label, glyph.x, baseline, glyphPaint)
            if (glyph.body.isRetrograde) {
                canvas.drawText(
                    "R",
                    glyph.x + glyphPaint.measureText(glyph.label),
                    baseline + glyphPaint.ascent() * 0.34f,
                    retroPaint,
                )
            }
        }
    }

    // Vertical budget for the receipt band, between the body text and the brand footer
    // at y=1760. Fixed rather than computed so the body's line allowance can be derived
    // from it without a two-pass layout.
    private const val PROVENANCE_MAX_LINES = 3
    private const val PROVENANCE_RULE_Y = 1450f

    /**
     * Prints the placements a reading was drawn from, beneath the reading.
     *
     * This is the whole reason the reading card is worth sharing. Every other astrology
     * app's share is a quotation — pretty, and completely unverifiable, so a skeptical
     * recipient has no reason to treat it as anything but a horoscope. A card that names
     * the placement behind the words is the only share in this category that carries its
     * own evidence, which makes it an argument for the product rather than a decoration.
     * It is also the cheapest possible distribution of the position (see BRAND.md §8).
     *
     * Lines are truncated rather than wrapped: the band has a fixed height, and a wrapped
     * receipt would either overflow into the footer or silently drop the last placement.
     */
    private fun drawProvenanceBlock(canvas: Canvas, lines: List<String>) {
        val rulePaint = Paint().apply {
            color = Color.parseColor(GOLD)
            strokeWidth = 2f
            alpha = 120
            isAntiAlias = true
        }
        canvas.drawLine(140f, PROVENANCE_RULE_Y, CARD_W - 140f, PROVENANCE_RULE_Y, rulePaint)

        val eyebrowPaint = Paint().apply {
            color = Color.parseColor(GOLD)
            textSize = 34f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
            letterSpacing = 0.24f
        }
        canvas.drawText("WHY THIS READING", CARD_W / 2f, PROVENANCE_RULE_Y + 62f, eyebrowPaint)

        val linePaint = Paint().apply {
            color = Color.parseColor(MUTED)
            textSize = 38f
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        var y = PROVENANCE_RULE_Y + 130f
        lines.take(PROVENANCE_MAX_LINES).forEach { line ->
            canvas.drawText(ellipsize(line, linePaint, CARD_W - 160f), CARD_W / 2f, y, linePaint)
            y += 52f
        }
    }

    /** Trims to fit a measured width, appending an ellipsis only when text was dropped. */
    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) end--
        return text.substring(0, end).trimEnd() + "…"
    }

    private fun drawCardBackground(canvas: Canvas) {
        val bgPaint = Paint().apply { color = Color.parseColor(BG_DARK) }
        canvas.drawRect(0f, 0f, CARD_W.toFloat(), CARD_H.toFloat(), bgPaint)

        // Deterministic starfield: a seeded generator keeps the card reproducible
        // so the same chart always shares the same image.
        val rng = java.util.Random(42L)
        val starPaint = Paint().apply {
            color = Color.WHITE
            isAntiAlias = true
        }
        repeat(140) {
            val x = rng.nextFloat() * CARD_W
            val y = rng.nextFloat() * CARD_H
            val r = 1.5f + rng.nextFloat() * 2.5f
            starPaint.alpha = 40 + rng.nextInt(140)
            canvas.drawCircle(x, y, r, starPaint)
        }
    }

    private fun drawCardFooter(canvas: Canvas, tagline: String) {
        val brandPaint = Paint().apply {
            color = Color.parseColor(GOLD)
            textSize = 52f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
            letterSpacing = 0.18f
        }
        canvas.drawText("ORBITARA", CARD_W / 2f, 1760f, brandPaint)

        val taglinePaint = Paint().apply {
            color = Color.parseColor(MUTED)
            textSize = 40f
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        canvas.drawText(tagline, CARD_W / 2f, 1830f, taglinePaint)
    }

    /** Greedy word wrap against a measured width. */
    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val lines = mutableListOf<String>()
        text.split("\n").forEach { paragraph ->
            var current = StringBuilder()
            paragraph.split(" ").filter { it.isNotBlank() }.forEach { word ->
                val candidate = if (current.isEmpty()) word else "$current $word"
                if (paint.measureText(candidate) <= maxWidth) {
                    current = StringBuilder(candidate)
                } else {
                    if (current.isNotEmpty()) lines.add(current.toString())
                    current = StringBuilder(word)
                }
            }
            if (current.isNotEmpty()) lines.add(current.toString())
        }
        return lines
    }

    private fun shareBitmap(
        context: Context,
        bitmap: Bitmap,
        cardType: String,
        title: String,
        chooserTitle: String,
    ) {
        val cachePath = File(context.cacheDir, "images")
        cachePath.mkdirs()
        val file = File(cachePath, "$cardType.png")
        FileOutputStream(file).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        }

        // The card is the reason someone stops scrolling; the link is the reason it earns
        // anything. Without it a recipient has to recognise the wordmark in the corner and
        // go searching, which almost nobody does — and the install that does happen arrives
        // untagged, so the card that caused it can never be identified. Attached here
        // rather than at the four call sites so no future card can ship without one.
        //
        // The referral code rides along when there is one, which turns every card that was
        // already being shared into a paid invite at no extra ask. It is null until the code
        // has been registered — see ReferralManager.shareCode — and the link still works
        // without it, so nothing here waits on the network.
        val message = buildString {
            append(title)
            append("\n\n")
            append(cardInvitation(cardType))
            append(": ")
            append(InviteLink.forShare(cardType, ReferralManager.shareCode(context)))
        }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            // TITLE stays the bare headline: it is what the chooser preview shows, and a
            // URL in it reads as clutter. TEXT is the field chat apps paste into the
            // message, so that is where the link belongs.
            putExtra(Intent.EXTRA_TITLE, title)
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, message)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        // Logged on intent creation, not on delivery: Android gives no callback for what
        // the user picks in the chooser, so "share started" is the honest event name for
        // what is actually observable here. [cardType] doubles as the content type since
        // it already identifies which of the four cards was rendered.
        AnalyticsManager.logShare(contentType = cardType, itemId = cardType)
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}
