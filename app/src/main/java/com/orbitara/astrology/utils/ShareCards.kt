package com.orbitara.astrology.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import com.orbitara.astrology.utils.ShareCardKit.BODY_BOTTOM
import com.orbitara.astrology.utils.ShareCardKit.BODY_TOP
import com.orbitara.astrology.utils.ShareCardKit.CONTENT_W
import com.orbitara.astrology.utils.ShareCardKit.MARGIN
import com.orbitara.astrology.utils.ShareCardKit.Mood
import com.orbitara.astrology.utils.ShareCardKit.W
import kotlin.math.cos
import kotlin.math.sin

/**
 * Every shareable card, rendered on [ShareCardKit].
 *
 * Each card is built around one thing worth reposting — a sentence, a number, a chart — set
 * large, with the evidence for it set small underneath. That is the whole composition rule:
 * a story card gets about a second of attention, so it has to make one point, and the
 * receipt underneath is what makes this one ours (BRAND.md §2).
 *
 * Pure rendering: no share sheet, no IO, safe to call off the main thread.
 */
internal object ShareCards {

    private val CENTER = Layout.Alignment.ALIGN_CENTER

    fun invitation(context: Context, partner: Boolean = false, sign: String? = null): Bitmap {
        val f = ShareCardKit.fonts(context)
        val m = if (partner) ShareCardKit.Love else ShareCardKit.Night
        val (bitmap, canvas) = ShareCardKit.newCard()
        // A friend gets the sender's own constellation; a partner gets the Twins.
        val plate = if (partner) com.orbitara.astrology.ui.components.sky.SkyPlate.GEMINI else sign?.let { com.orbitara.astrology.ui.components.sky.SkyPlate.forSign(it) } ?: com.orbitara.astrology.ui.components.sky.SkyPlate.CYGNUS
        ShareCardKit.paintStock(canvas, m, 73, context, plate, plateTop = 330f, plateWidth = W * 0.78f,
            foot = com.orbitara.astrology.ui.components.sky.SkyPlate.PEGASUS)
        ShareCardKit.masthead(canvas, f, m, if (partner) "You + me" else "An invitation")
        val headline = if (partner) "Two charts.\nOne conversation." else "Ask the sky\nanything."
        var y = ShareCardKit.draw(canvas, ShareCardKit.fit(headline, f.display, m.ink,
            CONTENT_W, 270f, 112f, 74f, 3, align = CENTER), MARGIN, 1040f)
        y += 36f
        ShareCardKit.draw(canvas, ShareCardKit.fit(
            if (partner) "Let's see how we fit.\nCompare our charts with me."
            else "Love, work, your ex, what's next.\nAsk your own chart, with me.",
            f.sans, m.muted, CONTENT_W, 140f, 32f, 28f, 3, align = CENTER, spacing = 1.3f), MARGIN, y)
        ShareCardKit.footer(canvas, f, m, if (partner) "Compare your charts free" else "Ask your chart free")
        return bitmap
    }

    // ── Reading ──────────────────────────────────────────────────────────────

    /**
     * Any written reading: the daily horoscope on Today, an Ask answer.
     *
     * The opening sentence is the headline, set in the display face; the rest follows small.
     * A short reading is set entirely as the headline.
     */
    fun reading(
        context: Context,
        eyebrow: String,
        body: String,
        forName: String = "",
        label: String = "Reading",
        provenance: List<String> = emptyList(),
        cta: String = "Read yours free",
        seed: Long = 11L,
        mood: Mood = ShareCardKit.Night,
        sign: String? = null,
    ): Bitmap {
        val f = ShareCardKit.fonts(context)
        val m = mood
        val (bitmap, canvas) = ShareCardKit.newCard()
        val short = ShareCardKit.plain(body).length <= 200
        // The reader's own constellation: above a short reading, faint behind a long one.
        ShareCardKit.paintStock(canvas, m, seed, context,
            sign?.let { com.orbitara.astrology.ui.components.sky.SkyPlate.forSign(it) } ?: com.orbitara.astrology.ui.components.sky.SkyPlate.CASSIOPEIA,
            plateTop = if (short) 370f else 520f, plateWidth = if (short) W * 0.56f else W * 0.9f,
            intensity = if (short) 1f else 0.55f, foot = com.orbitara.astrology.ui.components.sky.SkyPlate.ORION)
        ShareCardKit.masthead(canvas, f, m, label)

        var y = BODY_TOP + 30f
        val eyebrowText = listOf(eyebrow.trim(), forName.takeIf { it.isNotBlank() }?.let { "for $it" })
            .filterNot { it.isNullOrBlank() }
            .joinToString("  ·  ")
        if (eyebrowText.isNotBlank()) {
            ShareCardKit.eyebrow(canvas, f, ShareCardKit.ellipsize(eyebrowText, ShareCardKit.textPaint(f.sans, 23f, 0, 0.22f), CONTENT_W.toFloat()), MARGIN, y, m.accent)
            y += 56f
        }

        val receipt = provenance.map { ShareCardKit.plain(it) }.filter { it.isNotBlank() }.take(3)
        val floor = if (receipt.isEmpty()) BODY_BOTTOM - 20f else BODY_BOTTOM - 70f - receipt.size * 52f

        val clean = ShareCardKit.plain(body)
        if (clean.length <= 200) y += 560f
        val (lead, rest) = if (clean.length <= 200) clean to "" else ShareCardKit.splitLead(clean)
        val leadLayout = ShareCardKit.fit(
            lead, f.display, m.ink, CONTENT_W,
            maxHeight = if (rest.isEmpty()) floor - y else (floor - y) * 0.58f,
            maxSize = 104f, minSize = 58f, maxLines = 9, spacing = 1.02f,
        )
        y = ShareCardKit.draw(canvas, leadLayout, MARGIN, y)

        if (rest.isNotBlank()) {
            y += 40f
            val restPaint = ShareCardKit.textPaint(f.sans, 32f, m.muted)
            val lines = ((floor - y) / (32f * 1.42f * 1.17f)).toInt()
            if (lines > 0) {
                ShareCardKit.draw(canvas, ShareCardKit.layout(rest, restPaint, CONTENT_W, spacing = 1.42f, maxLines = lines), MARGIN, y)
            }
        }

        if (receipt.isNotEmpty()) drawReceipt(canvas, context, m, receipt)
        ShareCardKit.footer(canvas, f, m, cta)
        return bitmap
    }

    /**
     * "Why this reading": the placements behind the words, printed like a receipt. It is the
     * one thing on the card no other astrology share carries, so it gets real type, not a
     * disclaimer-sized footnote.
     */
    private fun drawReceipt(canvas: Canvas, context: Context, m: Mood, lines: List<String>) {
        val f = ShareCardKit.fonts(context)
        var y = BODY_BOTTOM - 30f - lines.size * 52f
        ShareCardKit.eyebrow(canvas, f, "Why this reading", MARGIN, y, m.accent)
        y += 52f
        val p = ShareCardKit.textPaint(f.sans, 28f, m.ink)
        val dash = ShareCardKit.textPaint(f.sans, 28f, m.accent)
        lines.forEach { line ->
            canvas.drawText("—", MARGIN, y, dash)
            canvas.drawText(ShareCardKit.ellipsize(line, p, CONTENT_W - 50f), MARGIN + 46f, y, p)
            y += 52f
        }
    }

    // ── Today's card (for a story) ───────────────────────────────────────────

    /** One headline, the same picks as Today, and the placement behind the reading. */
    fun dayCard(
        context: Context,
        sign: String,
        dateLabel: String,
        headline: String,
        embrace: List<String>,
        release: List<String>,
        colour: String = "",
        why: String = "",
        focus: String = "",
        date: java.time.LocalDate? = null,
    ): Bitmap {
        val f = ShareCardKit.fonts(context)
        val m = ShareCardKit.Night
        val (bitmap, canvas) = ShareCardKit.newCard()
        ShareCardKit.paintStock(canvas, m, 23L, context,
            com.orbitara.astrology.ui.components.sky.SkyPlate.forSign(sign)
                ?: com.orbitara.astrology.ui.components.sky.SkyPlate.CYGNUS,
            plateTop = 370f, plateWidth = W * 0.28f)
        ShareCardKit.masthead(canvas, f, m, dateLabel.ifBlank { "Today" })
        ShareCardKit.eyebrow(canvas, f, "${sign.ifBlank { "Your sign" }} today", W / 2f, 700f, m.accent, Paint.Align.CENTER)
        ShareCardKit.draw(canvas,
            ShareCardKit.fit(ShareCardKit.plain(headline), f.display, m.ink, CONTENT_W,
                230f, 82f, 54f, 3, CENTER, 1.04f), MARGIN, 740f)

        val picks = com.orbitara.astrology.data.DailyReadingPresentation.picks(colour, embrace, release, date)
        var y = 1040f
        if (focus.isNotBlank()) {
            ShareCardKit.draw(canvas, ShareCardKit.fit(ShareCardKit.plain(focus), f.sans, m.muted,
                CONTENT_W, 40f, 26f, 24f, 1, CENTER), MARGIN, 990f)
        }
        if (picks.isNotEmpty()) {
            ShareCardKit.hairline(canvas, m, y)
            picks.forEach { pick ->
                ShareCardKit.eyebrow(canvas, f, pick.label, MARGIN, y + 45f, m.accent)
                ShareCardKit.draw(canvas,
                    ShareCardKit.fit(ShareCardKit.plain(pick.value), f.display, m.ink,
                        CONTENT_W - 240, 65f, 36f, 28f, 2), MARGIN + 240f, y + 12f)
                y += 75f
            }
        }
        if (why.isNotBlank()) {
            ShareCardKit.draw(canvas,
                ShareCardKit.fit(ShareCardKit.plain(why), f.sans, m.muted, CONTENT_W,
                    90f, 28f, 24f, 3, CENTER, 1.12f), MARGIN, 1360f)
        }
        ShareCardKit.footer(canvas, f, m, "Your day, in a few words")
        return bitmap
    }

    // ── The Moon when they were born ─────────────────────────────────────────

    /** One large real Moon, its phase, and nothing else: no name, date or place unless typed. */
    fun birthMoon(context: Context, moon: com.orbitara.astrology.data.BirthMoon): Bitmap {
        val f = ShareCardKit.fonts(context)
        val m = ShareCardKit.Night
        val (bitmap, canvas) = ShareCardKit.newCard()
        canvas.drawColor(m.base)
        ShareCardKit.masthead(canvas, f, m, "")
        drawMoon(canvas, context, moon, W / 2f, 765f, W * 0.335f)
        ShareCardKit.eyebrow(canvas, f, "The Moon when I was born", W / 2f, 1215f, m.accent, Paint.Align.CENTER)
        val y = ShareCardKit.draw(canvas, ShareCardKit.fit(moon.phase, f.display, m.ink, CONTENT_W, 150f, 110f, 72f, 1, CENTER), MARGIN, 1240f)
        ShareCardKit.draw(canvas, ShareCardKit.fit("${moon.percent}% lit", f.sans, m.muted, CONTENT_W, 50f, 34f, 28f, 1, CENTER), MARGIN, y + 14f)
        ShareCardKit.footer(canvas, f, m, "See yours in Orbitara")
        return bitmap
    }

    /** Two real Moons, one for each of them. Names only when the sender chooses to show them. */
    fun twoMoons(
        context: Context,
        yourName: String,
        yours: com.orbitara.astrology.data.BirthMoon,
        theirName: String,
        theirs: com.orbitara.astrology.data.BirthMoon,
    ): Bitmap {
        val f = ShareCardKit.fonts(context)
        val m = ShareCardKit.Night
        val (bitmap, canvas) = ShareCardKit.newCard()
        canvas.drawColor(m.base)
        ShareCardKit.masthead(canvas, f, m, "")
        ShareCardKit.eyebrow(canvas, f, "The Moons we were born under", W / 2f, 500f, m.accent, Paint.Align.CENTER)
        val half = CONTENT_W / 2
        listOf(yourName to yours, theirName to theirs).forEachIndexed { n, (name, moon) ->
            val left = MARGIN + n * half
            drawMoon(canvas, context, moon, left + half / 2f, 800f, W * 0.185f)
            val y = ShareCardKit.draw(canvas, ShareCardKit.fit(ShareCardKit.plain(name), f.display, m.ink, half - 24, 90f, 66f, 40f, 1, CENTER), left + 12f, 1050f)
            ShareCardKit.draw(canvas, ShareCardKit.fit(moon.phase, f.sans, m.muted, half - 24, 60f, 34f, 26f, 1, CENTER), left + 12f, y + 12f)
        }
        ShareCardKit.footer(canvas, f, m, "See yours in Orbitara")
        return bitmap
    }

    private fun drawMoon(canvas: Canvas, context: Context, moon: com.orbitara.astrology.data.BirthMoon, cx: Float, cy: Float, r: Float) {
        val frame = Math.floorMod(Math.round(moon.angle / 5f), 72)
        val art = runCatching {
            context.assets.open("moon/%02d.webp".format(java.util.Locale.ROOT, frame)).use { android.graphics.BitmapFactory.decodeStream(it) }
        }.getOrNull() ?: return
        canvas.save()
        canvas.clipPath(android.graphics.Path().apply { addCircle(cx, cy, r, android.graphics.Path.Direction.CW) })
        canvas.drawBitmap(art, null, RectF(cx - r, cy - r, cx + r, cy + r), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        canvas.restore()
        art.recycle()
    }

    // ── Daily horoscope ──────────────────────────────────────────────────────

    fun daily(
        context: Context,
        name: String,
        sign: String?,
        dateLabel: String,
        text: String,
        focus: String,
        love: Float,
        mind: Float,
        career: Float,
        luckyColor: String,
        luckyNumber: Int,
    ): Bitmap {
        val f = ShareCardKit.fonts(context)
        val m = ShareCardKit.Night
        val (bitmap, canvas) = ShareCardKit.newCard()
        ShareCardKit.paintStock(canvas, m, 3L, context, sign?.let { com.orbitara.astrology.ui.components.sky.SkyPlate.forSign(it) } ?: com.orbitara.astrology.ui.components.sky.SkyPlate.CASSIOPEIA,
            plateTop = 560f, plateWidth = W * 0.9f, intensity = 0.55f, foot = com.orbitara.astrology.ui.components.sky.SkyPlate.ORION)
        ShareCardKit.masthead(canvas, f, m, dateLabel)

        var y = BODY_TOP + 30f
        val signLine = listOfNotNull(
            sign?.takeIf { it.isNotBlank() }?.let { "${ShareCardKit.signGlyph(it)}  $it".trim() },
            name.takeIf { it.isNotBlank() },
        ).joinToString("  ·  ").ifBlank { "Today" }
        ShareCardKit.eyebrow(canvas, f, signLine, MARGIN, y, m.accent)
        y += 56f

        val hasScores = love > 0f || mind > 0f || career > 0f
        val floor = if (hasScores) 1150f else BODY_BOTTOM - 80f
        val (lead, rest) = ShareCardKit.splitLead(text.ifBlank { focus })
        val leadLayout = ShareCardKit.fit(
            lead, f.display, m.ink, CONTENT_W,
            maxHeight = (floor - y) * 0.62f, maxSize = 108f, minSize = 60f, maxLines = 7, spacing = 1.02f,
        )
        y = ShareCardKit.draw(canvas, leadLayout, MARGIN, y)
        if (rest.isNotBlank()) {
            y += 36f
            val lines = ((floor - y) / (31f * 1.42f * 1.17f)).toInt()
            if (lines > 0) {
                ShareCardKit.draw(
                    canvas,
                    ShareCardKit.layout(rest, ShareCardKit.textPaint(f.sans, 31f, m.muted), CONTENT_W, spacing = 1.42f, maxLines = lines),
                    MARGIN, y,
                )
            }
        }

        if (hasScores) {
            val top = 1210f
            val colW = (CONTENT_W - 2 * 56f) / 3f
            listOf("Love" to love, "Mind" to mind, "Work" to career).forEachIndexed { i, (label, v) ->
                val x = MARGIN + i * (colW + 56f)
                ShareCardKit.eyebrow(canvas, f, label, x, top, m.muted)
                val num = ShareCardKit.textPaint(f.display, 92f, m.ink)
                canvas.drawText("${(v.coerceIn(0f, 1f) * 100).toInt()}", x - 4f, top + 92f, num)
                ShareCardKit.meter(canvas, m, x, top + 128f, colW, v)
            }
        }

        val lucky = listOfNotNull(
            luckyColor.takeIf { it.isNotBlank() },
            luckyNumber.takeIf { it > 0 }?.toString(),
        )
        if (lucky.isNotEmpty()) {
            val p = ShareCardKit.textPaint(f.sans, 24f, m.muted, 0.18f)
            canvas.drawText("LUCKY  ·  " + lucky.joinToString("  ·  ").uppercase(), MARGIN, BODY_BOTTOM - 10f, p)
        }

        ShareCardKit.footer(canvas, f, m, "Read your sky free")
        return bitmap
    }

    // ── Compatibility ────────────────────────────────────────────────────────

    /** Two rings and the number. The simple card: names and a score, nothing else known. */
    fun match(context: Context, userName: String, partnerName: String, score: Int): Bitmap {
        val f = ShareCardKit.fonts(context)
        val m = ShareCardKit.Love
        val (bitmap, canvas) = ShareCardKit.newCard()
        ShareCardKit.paintStock(canvas, m, 5L, context, com.orbitara.astrology.ui.components.sky.SkyPlate.GEMINI, plateTop = 420f, plateWidth = W * 0.86f, intensity = 0.6f)
        ShareCardKit.masthead(canvas, f, m, "Compatibility")

        val pct = score.coerceIn(0, 100)
        drawUnion(canvas, f, m, W / 2f, 760f, 215f, pct)

        var y = 1170f
        val names = pairNames(userName.ifBlank { "You" }, partnerName, m)
        y = ShareCardKit.draw(
            canvas,
            ShareCardKit.fit(names, f.display, m.ink, CONTENT_W, 110f, 92f, 52f, 1, CENTER),
            MARGIN, y,
        )
        y += 50f
        ShareCardKit.eyebrow(canvas, f, verdictFor(pct), W / 2f, y, m.accent, Paint.Align.CENTER)
        y += 54f
        val sub = ShareCardKit.textPaint(f.sans, 28f, m.muted).apply { textAlign = Paint.Align.CENTER }
        canvas.drawText("Scored from both birth charts", W / 2f, y, sub)

        ShareCardKit.footer(canvas, f, m, "Check your match")
        return bitmap
    }

    /** The full synastry card: rings, names, signs, the aspect, four facets, one sentence. */
    fun synastry(
        context: Context,
        userName: String,
        userSign: String?,
        partnerName: String,
        partnerSign: String,
        score: Int,
        aspect: String?,
        aspectDegrees: String?,
        verdict: String,
        facets: List<Pair<String, Int>>,
        insight: String?,
    ): Bitmap {
        val f = ShareCardKit.fonts(context)
        val m = ShareCardKit.Love
        val (bitmap, canvas) = ShareCardKit.newCard()
        // Both constellations, side by side and overlapping, behind the two rings.
        ShareCardKit.paintStock(canvas, m, 9L)
        userSign?.let { com.orbitara.astrology.ui.components.sky.SkyPlate.forSign(it) }?.let {
            ShareSky.draw(canvas, context, it, left = -W * 0.04f, top = 330f, width = W * 0.58f, ink = m.ink, dark = m.dark, intensity = 0.5f)
        }
        com.orbitara.astrology.ui.components.sky.SkyPlate.forSign(partnerSign)?.let {
            ShareSky.draw(canvas, context, it, left = W * 0.46f, top = 420f, width = W * 0.58f, ink = m.ink, dark = m.dark, intensity = 0.5f)
        }
        ShareCardKit.masthead(canvas, f, m, "Synastry")

        drawUnion(canvas, f, m, W / 2f, 640f, 150f, score.coerceIn(0, 100))

        var y = 930f
        val names = pairNames(userName.ifBlank { "You" }, partnerName, m)
        y = ShareCardKit.draw(canvas, ShareCardKit.fit(names, f.display, m.ink, CONTENT_W, 96f, 84f, 48f, 1, CENTER), MARGIN, y)

        y += 46f
        val signs = listOf(
            userSign?.takeIf { it.isNotBlank() }?.let { "${ShareCardKit.signGlyph(it)} $it".trim() },
            partnerSign.takeIf { it.isNotBlank() }?.let { "${ShareCardKit.signGlyph(it)} $it".trim() },
        ).filterNotNull().joinToString("   ×   ")
        if (signs.isNotBlank()) {
            val p = ShareCardKit.textPaint(f.sans, 27f, m.muted, 0.06f).apply { textAlign = Paint.Align.CENTER }
            canvas.drawText(signs, W / 2f, y, p)
        }

        y += 62f
        val aspectLine = listOfNotNull(
            aspect?.takeIf { it.isNotBlank() },
            aspectDegrees?.takeIf { it.endsWith("°") },
            verdict.takeIf { it.isNotBlank() },
        ).joinToString("  ·  ")
        if (aspectLine.isNotBlank()) {
            val p = ShareCardKit.textPaint(f.sans, 23f, m.accent, 0.22f).apply { textAlign = Paint.Align.CENTER }
            val text = ShareCardKit.ellipsize(aspectLine.uppercase(), p, CONTENT_W - 140f)
            canvas.drawText(text, W / 2f, y, p)
            val half = p.measureText(text) / 2f + 28f
            ShareCardKit.hairline(canvas, m, y - 8f, MARGIN, W / 2f - half)
            ShareCardKit.hairline(canvas, m, y - 8f, W / 2f + half, W - MARGIN)
        }

        // Facets in one row of four: label, number, meter.
        y += 72f
        val shown = facets.take(4)
        if (shown.isNotEmpty()) {
            val gap = 40f
            val colW = (CONTENT_W - gap * (shown.size - 1)) / shown.size
            val label = ShareCardKit.textPaint(f.sans, 19f, m.muted, 0.16f)
            val num = ShareCardKit.textPaint(f.display, 60f, m.ink)
            shown.forEachIndexed { i, (name, value) ->
                val x = MARGIN + i * (colW + gap)
                canvas.drawText(ShareCardKit.ellipsize(name.uppercase(), label, colW), x, y, label)
                canvas.drawText("$value", x - 2f, y + 64f, num)
                ShareCardKit.meter(canvas, m, x, y + 94f, colW - 8f, value / 100f)
            }
            y += 150f
        }

        val room = BODY_BOTTOM - y
        insight?.let { ShareCardKit.plain(it) }?.takeIf { it.isNotBlank() && room > 70f }?.let { text ->
            val first = ShareCardKit.splitLead(text, 160).first
            ShareCardKit.draw(
                canvas,
                ShareCardKit.fit(first, f.display, m.ink, CONTENT_W, room, 42f, 32f, 2, CENTER, 1.06f),
                MARGIN, y,
            )
        }

        ShareCardKit.footer(canvas, f, m, "Check your match")
        return bitmap
    }

    /**
     * Two overlapping rings with the score in the lens. A Venn diagram is the oldest picture
     * of "us" there is, and unlike a heart or a gauge it doesn't grade the couple.
     */
    private fun drawUnion(canvas: Canvas, f: ShareCardKit.Fonts, m: Mood, cx: Float, cy: Float, r: Float, pct: Int) {
        val offset = r * 0.52f
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = ShareCardKit.withAlpha(m.accent, 170)
        }
        canvas.drawCircle(cx - offset, cy, r, ring)
        canvas.drawCircle(cx + offset, cy, r, ring)

        // Score arc on an outer hairline: the proportion, without a speedometer.
        val outer = r + offset + 36f
        val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 1.5f; color = m.faint
        }
        canvas.drawCircle(cx, cy, outer, track)
        val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 3f; strokeCap = Paint.Cap.ROUND; color = m.accent
        }
        val sweep = 360f * pct / 100f
        canvas.drawArc(RectF(cx - outer, cy - outer, cx + outer, cy + outer), -90f, sweep, false, arc)
        val end = Math.toRadians((-90f + sweep).toDouble())
        canvas.drawCircle(cx + (outer * cos(end)).toFloat(), cy + (outer * sin(end)).toFloat(), 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = m.accent })

        val num = ShareCardKit.textPaint(f.display, r * 0.86f, m.ink).apply { textAlign = Paint.Align.CENTER }
        val numW = num.measureText("$pct")
        canvas.drawText("$pct", cx - r * 0.06f, cy + r * 0.28f, num)
        val sign = ShareCardKit.textPaint(f.display, r * 0.28f, m.accent)
        canvas.drawText("%", cx - r * 0.06f + numW / 2f + 6f, cy - r * 0.12f, sign)
    }

    private fun pairNames(a: String, b: String, m: Mood): CharSequence {
        if (b.isBlank()) return a
        val s = SpannableStringBuilder(a).append("  &  ").append(b)
        val amp = a.length + 2
        s.setSpan(ForegroundColorSpan(m.accent), amp, amp + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        return s
    }

    private fun verdictFor(pct: Int) = when {
        pct >= 90 -> "Written in the stars"
        pct >= 75 -> "Strong alignment"
        pct >= 60 -> "A real pull"
        pct >= 45 -> "Worth the effort"
        else -> "Karmic homework"
    }

    // ── Natal chart ──────────────────────────────────────────────────────────

    fun natal(
        context: Context,
        name: String,
        drawChart: (Canvas, Float, Float, Float) -> Unit,
        sun: String,
        moon: String,
        rising: String,
        label: String = "Birth chart",
    ): Bitmap {
        val f = ShareCardKit.fonts(context)
        val m = ShareCardKit.Night
        val (bitmap, canvas) = ShareCardKit.newCard()
        ShareCardKit.paintStock(canvas, m, 7L, context, com.orbitara.astrology.ui.components.sky.SkyPlate.forSign(sun) ?: com.orbitara.astrology.ui.components.sky.SkyPlate.ORION,
            plateTop = 470f, plateWidth = W * 0.96f, intensity = 0.4f)
        ShareCardKit.masthead(canvas, f, m, label)

        var y = BODY_TOP + 20f
        if (name.isNotBlank()) {
            y = ShareCardKit.draw(canvas, ShareCardKit.fit(name, f.display, m.ink, CONTENT_W, 110f, 96f, 56f, 1), MARGIN, y)
        }

        drawChart(canvas, W / 2f, 905f, 360f)

        val top = 1320f
        val colW = CONTENT_W / 3f
        listOf("Sun" to sun, "Moon" to moon, "Rising" to rising).forEachIndexed { i, (label, value) ->
            val x = MARGIN + i * colW
            ShareCardKit.eyebrow(canvas, f, label, x, top, m.muted)
            val glyph = ShareCardKit.signGlyph(value)
            val v = ShareCardKit.textPaint(f.display, 58f, m.ink)
            val text = ShareCardKit.ellipsize(value.ifBlank { "—" }, v, colW - 20f)
            canvas.drawText(text, x, top + 70f, v)
            if (glyph.isNotEmpty()) {
                val g = ShareCardKit.textPaint(android.graphics.Typeface.DEFAULT, 26f, m.accent)
                canvas.drawText(glyph, x + v.measureText(text) + 10f, top + 66f, g)
            }
        }

        ShareCardKit.footer(canvas, f, m, "Get your birth chart free")
        return bitmap
    }

    // ── Wallpaper ────────────────────────────────────────────────────────────

    /**
     * The reader's big three as a phone wallpaper: the Sun sign's constellation in the middle,
     * the top third left empty for the lock-screen clock, Sun, Moon and Rising low down, and the
     * logo small at the foot. No link and no call to action: it is theirs, not an advert.
     */
    fun wallpaper(context: Context, sun: String, moon: String?, rising: String?): Bitmap {
        val f = ShareCardKit.fonts(context)
        val m = ShareCardKit.Night
        val (bitmap, canvas) = ShareCardKit.newCard()
        ShareCardKit.paintStock(canvas, m, 41L)
        // The sky thins out above the three signs, so they always sit on clean paper.
        val skyEnd = 1330f
        val layer = canvas.saveLayer(0f, 0f, W.toFloat(), skyEnd, null)
        ShareSky.draw(canvas, context,
            com.orbitara.astrology.ui.components.sky.SkyPlate.forSign(sun) ?: com.orbitara.astrology.ui.components.sky.SkyPlate.ORION,
            left = W * 0.1f, top = 520f, width = W * 0.8f, ink = m.ink, dark = m.dark, intensity = 0.9f)
        canvas.drawRect(0f, skyEnd - 170f, W.toFloat(), skyEnd, Paint().apply {
            shader = android.graphics.LinearGradient(0f, skyEnd - 170f, 0f, skyEnd,
                android.graphics.Color.TRANSPARENT, android.graphics.Color.BLACK, android.graphics.Shader.TileMode.CLAMP)
            xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_OUT)
        })
        canvas.restoreToCount(layer)

        val placements = listOfNotNull("Sun" to sun, moon?.let { "Moon" to it }, rising?.let { "Rising" to it })
        val top = 1420f
        val colW = CONTENT_W.toFloat() / placements.size
        placements.forEachIndexed { i, (label, value) ->
            val cx = MARGIN + colW * i + colW / 2f
            ShareCardKit.eyebrow(canvas, f, label, cx, top, m.muted, Paint.Align.CENTER)
            val v = ShareCardKit.textPaint(f.display, 60f, m.ink).apply { textAlign = Paint.Align.CENTER }
            canvas.drawText(ShareCardKit.ellipsize(value, v, colW - 16f), cx, top + 74f, v)
            if (i > 0) {
                val rule = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = m.faint; strokeWidth = 1.5f }
                canvas.drawLine(MARGIN + colW * i, top - 30f, MARGIN + colW * i, top + 92f, rule)
            }
        }

        BrandLogo.draw(canvas, W / 2f, 1650f, 40f, m.accent)
        val word = ShareCardKit.textPaint(f.mark, 24f, m.accent, spacing = 0.34f).apply { textAlign = Paint.Align.CENTER }
        canvas.drawText("ORBITARA", W / 2f, 1710f, word)
        return bitmap
    }

    // ── Tarot ────────────────────────────────────────────────────────────────

    fun tarot(
        context: Context,
        forName: String,
        cardName: String,
        numeral: String,
        arcana: String,
        meaning: String,
        guidance: String,
    ): Bitmap {
        val f = ShareCardKit.fonts(context)
        val m = ShareCardKit.Tarot
        val (bitmap, canvas) = ShareCardKit.newCard()
        ShareCardKit.paintStock(canvas, m, 13L, context, com.orbitara.astrology.ui.components.sky.SkyPlate.DRACO, plateTop = 300f, plateWidth = W * 1.0f,
            intensity = 0.5f, foot = com.orbitara.astrology.ui.components.sky.SkyPlate.CASSIOPEIA)
        ShareCardKit.masthead(canvas, f, m, if (forName.isNotBlank()) "Drawn for $forName" else "Today's card")

        val cw = 420f
        val ch = 680f
        val card = RectF(W / 2f - cw / 2f, BODY_TOP + 10f, W / 2f + cw / 2f, BODY_TOP + 10f + ch)
        drawTarotFace(canvas, f, m, card, cardName, numeral, arcana)

        var y = card.bottom + 60f
        val meaningLayout = ShareCardKit.fit(ShareCardKit.plain(meaning), f.display, m.ink, CONTENT_W, 150f, 66f, 44f, 2, CENTER, 1.04f)
        y = ShareCardKit.draw(canvas, meaningLayout, MARGIN, y)

        val g = ShareCardKit.plain(guidance)
        if (g.isNotBlank()) {
            y += 30f
            val lines = ((BODY_BOTTOM - y) / (30f * 1.42f * 1.17f)).toInt().coerceAtMost(4)
            if (lines > 0) {
                ShareCardKit.draw(
                    canvas,
                    ShareCardKit.layout(g, ShareCardKit.textPaint(f.sans, 30f, m.muted), CONTENT_W, CENTER, 1.42f, lines),
                    MARGIN, y,
                )
            }
        }

        ShareCardKit.footer(canvas, f, m, "Pull your card free")
        return bitmap
    }

    /** A card face drawn as an engraving: double rule, numeral, a sun emblem, the title. */
    private fun drawTarotFace(canvas: Canvas, f: ShareCardKit.Fonts, m: Mood, r: RectF, name: String, numeral: String, arcana: String) {
        // A printed card on the page: flat stock a shade off the paper, ruled in the accent.
        val face = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (m.dark) 0xFF121218.toInt() else 0xFFF1EBDF.toInt() }
        canvas.drawRoundRect(r, 22f, 22f, face)
        val rule = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = ShareCardKit.withAlpha(m.accent, 200); strokeWidth = 2f }
        canvas.drawRoundRect(r, 22f, 22f, rule)
        val inner = RectF(r.left + 20f, r.top + 20f, r.right - 20f, r.bottom - 20f)
        rule.alpha = 90; rule.strokeWidth = 1.4f
        canvas.drawRoundRect(inner, 12f, 12f, rule)

        val cx = r.centerX()
        if (numeral.isNotBlank()) {
            val n = ShareCardKit.textPaint(f.display, 50f, m.accent, 0.12f).apply { textAlign = Paint.Align.CENTER }
            canvas.drawText(numeral, cx, r.top + 104f, n)
        }

        // Emblem: rays, two rings, an eight-point star.
        val ey = r.top + r.height() * 0.44f
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ShareCardKit.withAlpha(m.accent, 170); strokeWidth = 1.6f; style = Paint.Style.STROKE }
        for (i in 0 until 36) {
            val a = Math.toRadians(i * 10.0)
            val r0 = 100f
            val r1 = if (i % 3 == 0) 148f else 124f
            canvas.drawLine(cx + (r0 * cos(a)).toFloat(), ey + (r0 * sin(a)).toFloat(), cx + (r1 * cos(a)).toFloat(), ey + (r1 * sin(a)).toFloat(), line)
        }
        canvas.drawCircle(cx, ey, 90f, line)
        line.alpha = 110
        canvas.drawCircle(cx, ey, 64f, line)
        val star = Path()
        for (i in 0 until 16) {
            val a = Math.toRadians(i * 22.5 - 90.0)
            val rr = if (i % 2 == 0) 50f else 16f
            val px = cx + (rr * cos(a)).toFloat()
            val py = ey + (rr * sin(a)).toFloat()
            if (i == 0) star.moveTo(px, py) else star.lineTo(px, py)
        }
        star.close()
        canvas.drawPath(star, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ShareCardKit.withAlpha(m.accent, 230) })

        val title = ShareCardKit.fit(name.uppercase(), f.mark, m.ink, (r.width() - 80f).toInt(), 110f, 40f, 28f, 2, CENTER, 1.1f, 0.08f)
        ShareCardKit.draw(canvas, title, r.left + 40f, r.bottom - 92f - title.height)
        if (arcana.isNotBlank()) {
            val a = ShareCardKit.textPaint(f.sans, 19f, m.muted, 0.26f).apply { textAlign = Paint.Align.CENTER }
            canvas.drawText(arcana.uppercase(), cx, r.bottom - 58f, a)
        }
    }

    // ── Streak ───────────────────────────────────────────────────────────────

    fun streak(context: Context, name: String, current: Int, longest: Int): Bitmap {
        val f = ShareCardKit.fonts(context)
        val m = ShareCardKit.Ember
        val (bitmap, canvas) = ShareCardKit.newCard()
        ShareCardKit.paintStock(canvas, m, 17L, context, com.orbitara.astrology.ui.components.sky.SkyPlate.ORION, plateTop = 380f, plateWidth = W * 0.9f, intensity = 0.38f)
        ShareCardKit.masthead(canvas, f, m, "Daily ritual")

        drawEmber(canvas, W / 2f, BODY_TOP + 40f, 170f)

        val numSize = if (current >= 1000) 300f else if (current >= 100) 380f else 460f
        val num = ShareCardKit.textPaint(f.display, numSize, m.ink).apply {
            textAlign = Paint.Align.CENTER
            fontFeatureSettings = "lnum"
        }
        canvas.drawText("$current", W / 2f, 1060f, num)

        val unit = ShareCardKit.textPaint(f.display, 66f, m.accent).apply { textAlign = Paint.Align.CENTER }
        canvas.drawText(if (current == 1) "day in a row" else "days in a row", W / 2f, 1160f, unit)

        val sub = ShareCardKit.textPaint(f.sans, 27f, m.muted, 0.04f).apply { textAlign = Paint.Align.CENTER }
        val who = name.ifBlank { "My" }.let { if (name.isBlank()) "My" else "$it's" }
        canvas.drawText(ShareCardKit.ellipsize("$who chart, read every day", sub, CONTENT_W.toFloat()), W / 2f, 1360f, sub)
        if (longest > current) {
            canvas.drawText("Personal best  ·  $longest days", W / 2f, 1410f, sub)
        }

        ShareCardKit.footer(canvas, f, m, "Start your streak")
        return bitmap
    }

    private fun drawEmber(canvas: Canvas, cx: Float, topY: Float, height: Float) {
        val halfW = height * 0.32f
        val bottomY = topY + height
        val outer = Path().apply {
            moveTo(cx, topY)
            cubicTo(cx + halfW, topY + height * 0.34f, cx + halfW * 0.86f, topY + height * 0.72f, cx, bottomY)
            cubicTo(cx - halfW * 0.86f, topY + height * 0.72f, cx - halfW, topY + height * 0.34f, cx, topY)
            close()
        }
        canvas.drawPath(outer, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.LinearGradient(cx, topY, cx, bottomY, 0xFFF6D58C.toInt(), 0xFFD4703A.toInt(), android.graphics.Shader.TileMode.CLAMP)
        })
        val coreTop = topY + height * 0.38f
        val coreHalfW = halfW * 0.44f
        val core = Path().apply {
            moveTo(cx, coreTop)
            cubicTo(cx + coreHalfW, coreTop + height * 0.24f, cx + coreHalfW * 0.8f, bottomY - height * 0.06f, cx, bottomY - height * 0.02f)
            cubicTo(cx - coreHalfW * 0.8f, bottomY - height * 0.06f, cx - coreHalfW, coreTop + height * 0.24f, cx, coreTop)
            close()
        }
        canvas.drawPath(core, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCCFFF3D6.toInt() })
    }

    // ── Reflection ───────────────────────────────────────────────────────────

    /** The daily epigram: a quotation, and the one thing it asks of you. */
    fun reflection(context: Context, quote: String, focus: String, action: String, dateLabel: String): Bitmap {
        val f = ShareCardKit.fonts(context)
        val m = ShareCardKit.Night
        val (bitmap, canvas) = ShareCardKit.newCard()
        ShareCardKit.paintStock(canvas, m, 19L, context, com.orbitara.astrology.ui.components.sky.SkyPlate.PEGASUS, plateTop = 760f, plateWidth = W * 0.92f, intensity = 0.45f)
        ShareCardKit.masthead(canvas, f, m, dateLabel.ifBlank { "Daily reflection" })

        val mark = ShareCardKit.textPaint(f.display, 260f, m.accent)
        canvas.drawText("“", MARGIN - 12f, BODY_TOP + 190f, mark)

        var y = BODY_TOP + 230f
        val tail = if (action.isNotBlank()) 230f else 60f
        y = ShareCardKit.draw(
            canvas,
            ShareCardKit.fit(ShareCardKit.plain(quote), f.display, m.ink, CONTENT_W, BODY_BOTTOM - tail - y, 96f, 54f, 8, spacing = 1.04f),
            MARGIN, y,
        )

        if (action.isNotBlank()) {
            var by = BODY_BOTTOM - 150f
            ShareCardKit.eyebrow(canvas, f, focus.ifBlank { "Today" }, MARGIN, by, m.accent)
            by += 30f
            ShareCardKit.draw(
                canvas,
                ShareCardKit.layout(ShareCardKit.plain(action), ShareCardKit.textPaint(f.sans, 30f, m.muted), CONTENT_W, spacing = 1.36f, maxLines = 3),
                MARGIN, by,
            )
        }

        ShareCardKit.footer(canvas, f, m, "A reflection a day, free")
        return bitmap
    }
}
