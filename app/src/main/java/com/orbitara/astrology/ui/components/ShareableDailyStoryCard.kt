package com.orbitara.astrology.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.CompatibilityEngine
import com.orbitara.astrology.data.CompatibilityReading
import com.orbitara.astrology.data.CosmicOracleManager
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.theme.*

object ShareableDailyStoryCard {

    /**
     * Renders an ultra-luxurious 1080x1920 (9:16) Instagram/Snapchat story card directly to a Bitmap.
     */
    fun createStoryBitmap(
        context: Context,
        userProfile: UserProfile,
        horoscope: CosmicOracleManager.DailyHoroscopeResult,
        dateString: String
    ): Bitmap {
        val width = 1080
        val height = 1920
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 1. Midnight Dark Gradient Background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.RadialGradient(
                width * 0.5f, height * 0.35f, width * 0.85f,
                intArrayOf(
                    android.graphics.Color.parseColor("#1C1A2E"),
                    android.graphics.Color.parseColor("#0D0C15"),
                    android.graphics.Color.parseColor("#050508")
                ),
                floatArrayOf(0f, 0.6f, 1f),
                android.graphics.Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // 2. Gold Border Frame
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#D4AF37")
            alpha = 60
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRoundRect(RectF(40f, 40f, width - 40f, height - 40f), 32f, 32f, borderPaint)

        // 3. Top App Header / Watermark
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#D4AF37")
            textSize = 34f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.25f
        }
        canvas.drawText("O R B I T A R A", width / 2f, 150f, brandPaint)

        val subBrandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#8E8E93")
            textSize = 22f
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.15f
        }
        canvas.drawText("CELESTIAL BLUEPRINT & DAILY FORECAST", width / 2f, 175f, subBrandPaint)

        // 3.5 User Avatar
        try {
            val avatarRes = com.orbitara.astrology.data.AvatarCatalog.getDrawableRes(userProfile.avatarId)
            val drawable = androidx.core.content.ContextCompat.getDrawable(context, avatarRes)
            if (drawable != null) {
                val avatarRadius = 42f
                val avatarSize = (avatarRadius * 2).toInt()
                val avatarBitmap = Bitmap.createBitmap(avatarSize, avatarSize, Bitmap.Config.ARGB_8888)
                val avatarCanvas = Canvas(avatarBitmap)
                drawable.setBounds(0, 0, avatarSize, avatarSize)
                drawable.draw(avatarCanvas)

                val avatarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    isFilterBitmap = true
                    shader = android.graphics.BitmapShader(
                        avatarBitmap,
                        android.graphics.Shader.TileMode.CLAMP,
                        android.graphics.Shader.TileMode.CLAMP
                    )
                }
                canvas.save()
                canvas.translate(width / 2f - avatarRadius, 235f - avatarRadius)
                canvas.drawCircle(avatarRadius, avatarRadius, avatarRadius, avatarPaint)
                canvas.restore()

                val avatarRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.parseColor("#D4AF37")
                    style = Paint.Style.STROKE
                    strokeWidth = 3f
                }
                canvas.drawCircle(width / 2f, 235f, avatarRadius + 1.5f, avatarRingPaint)
            }
        } catch (_: Throwable) {}

        // 4. User Name & Date
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 54f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        // Name, or the Sun sign when no name was given; never an invented placeholder.
        val userName = userProfile.name.ifBlank { userProfile.zodiacSign?.name.orEmpty() }
        if (userName.isNotBlank()) canvas.drawText(userName, width / 2f, 325f, namePaint)

        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#E5A93C")
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.1f
        }
        val signName = userProfile.zodiacSign?.name ?: "Astrology Seeker"
        canvas.drawText("$dateString • $signName", width / 2f, 375f, datePaint)

        // 5. Cosmic Mood Badge
        val moodText = horoscope.focus.ifBlank { "Daily reading" }.uppercase()
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#2A2438")
            style = Paint.Style.FILL
        }
        val pillStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#E5A93C")
            alpha = 140
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val pillRect = RectF(width / 2f - 280f, 440f, width / 2f + 280f, 510f)
        canvas.drawRoundRect(pillRect, 35f, 35f, pillPaint)
        canvas.drawRoundRect(pillRect, 35f, 35f, pillStrokePaint)

        val moodPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#FFDF73")
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.15f
        }
        canvas.drawText(moodText, width / 2f, 485f, moodPaint)

        // 6. Main Reading Card Container
        val cardRect = RectF(80f, 570f, width - 80f, 1260f)
        val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#151421")
            alpha = 240
            style = Paint.Style.FILL
        }
        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#332F4D")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRoundRect(cardRect, 28f, 28f, cardBgPaint)
        canvas.drawRoundRect(cardRect, 28f, 28f, cardBorderPaint)

        // Quote Marks
        val quoteSymbolPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#E5A93C")
            alpha = 100
            textSize = 90f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        canvas.drawText("“", 130f, 670f, quoteSymbolPaint)

        // Forecast Text (Wrapped)
        val readingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#F5F5F7")
            textSize = 34f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.LEFT
        }

        val fullText = horoscope.text.ifBlank { "Today's reading is unavailable." }
        drawMultilineText(
            canvas = canvas,
            text = fullText,
            x = 130f,
            y = 720f,
            maxWidth = width - 260,
            lineHeight = 56f,
            paint = readingPaint,
            maxLines = 8
        )

        // 7. Triple Category Alignment Rings / Scores
        val scoresY = 1370f
        val radius = 64f
        val ringCenters = listOf(
            Triple("Love", horoscope.loveScore, width * 0.25f),
            Triple("Mind", horoscope.mindScore, width * 0.50f),
            Triple("Career", horoscope.careerScore, width * 0.75f)
        )

        val ringBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#25223A")
            style = Paint.Style.STROKE
            strokeWidth = 10f
        }

        val ringFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#E5A93C")
            style = Paint.Style.STROKE
            strokeWidth = 10f
            strokeCap = Paint.Cap.ROUND
        }

        val scoreValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val scoreLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#AEAEB2")
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }

        ringCenters.forEach { (label, score, cx) ->
            val cy = scoresY
            val oval = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
            canvas.drawArc(oval, 0f, 360f, false, ringBgPaint)
            val sweep = (score.coerceIn(0.1f, 1.0f)) * 360f
            canvas.drawArc(oval, -90f, sweep, false, ringFillPaint)

            val pct = "${(score * 100).toInt()}%"
            canvas.drawText(pct, cx, cy + 10f, scoreValPaint)
            canvas.drawText(label, cx, cy + radius + 40f, scoreLabelPaint)
        }

        // 8. Lucky Elements Strip
        val luckyColor = horoscope.luckyColor.takeIf { it.isNotBlank() }
        val luckyNum = horoscope.luckyNumber.takeIf { it > 0 }
        val luckyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#D4AF37")
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.1f
        }
        val markers = listOfNotNull(
            luckyColor?.let { "Lucky Color: $it" },
            luckyNum?.let { "Lucky Number: $it" },
        ).joinToString("   •   ")
        if (markers.isNotEmpty()) {
            canvas.drawText(markers, width / 2f, 1620f, luckyPaint)
        }

        // 9. Bottom Footer
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#636366")
            textSize = 22f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Cast with verified ephemeris • myorbitara.app", width / 2f, 1820f, footerPaint)

        return bitmap
    }

    /**
     * Renders a 1080x1920 Instagram/Snapchat Story card for a drawn Tarot Card.
     */
    fun createTarotStoryBitmap(
        context: Context,
        userProfile: UserProfile,
        card: com.orbitara.astrology.data.TarotCard,
        readingExcerpt: String
    ): Bitmap {
        val width = 1080
        val height = 1920
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 1. Deep Amethyst Void Gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.RadialGradient(
                width * 0.5f, height * 0.35f, width * 0.85f,
                intArrayOf(
                    android.graphics.Color.parseColor("#221538"),
                    android.graphics.Color.parseColor("#100A1C"),
                    android.graphics.Color.parseColor("#06040C")
                ),
                floatArrayOf(0f, 0.6f, 1f),
                android.graphics.Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // 2. Gold Leaf Filigree Border
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#D4AF37")
            alpha = 70
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRoundRect(RectF(40f, 40f, width - 40f, height - 40f), 32f, 32f, borderPaint)

        // 3. Header
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#D4AF37")
            textSize = 34f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.25f
        }
        canvas.drawText("O R B I T A R A", width / 2f, 150f, brandPaint)

        val subBrandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#A89EBA")
            textSize = 22f
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.15f
        }
        canvas.drawText("DAILY SACRED TAROT TRANSMISSION", width / 2f, 195f, subBrandPaint)

        // 4. Seeker Name
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 48f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val userName = userProfile.name.ifBlank { userProfile.zodiacSign?.name.orEmpty() }
        canvas.drawText(if (userName.isNotBlank()) "Card drawn for $userName" else "Today's card", width / 2f, 300f, namePaint)

        // 5. Tarot Card Illustration Plinth Frame
        val cardFramePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#1C132B")
            style = Paint.Style.FILL
        }
        val cardRect = RectF(width * 0.22f, 360f, width * 0.78f, 1020f)
        canvas.drawRoundRect(cardRect, 28f, 28f, cardFramePaint)

        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#D4AF37")
            alpha = 180
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        canvas.drawRoundRect(cardRect, 28f, 28f, cardBorderPaint)

        // Inner Card Details
        val romanPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#D4AF37")
            textSize = 36f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.2f
        }
        val romanNum = if (card.type == com.orbitara.astrology.data.TarotType.MAJOR) {
            toRoman(card.number)
        } else card.number.toString()
        canvas.drawText(romanNum, width / 2f, 440f, romanPaint)

        // Card Title
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 52f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
        }
        canvas.drawText(card.name.uppercase(), width / 2f, 540f, titlePaint)

        // Golden Emblem Star
        val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#D4AF37")
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        canvas.drawCircle(width / 2f, 720f, 100f, starPaint)
        canvas.drawCircle(width / 2f, 720f, 60f, starPaint)

        // Card Meaning Short
        val meaningPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#E0D8EB")
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        drawMultilineText(canvas, card.shortMeaning, width / 2f, 890f, (cardRect.width() * 0.85f).toInt(), 38f, meaningPaint, maxLines = 2)

        // 6. Detailed Guidance / Interpretation Section
        val guidanceHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#D4AF37")
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.15f
        }
        canvas.drawText("CELESTIAL GUIDANCE", 120f, 1140f, guidanceHeaderPaint)

        val guidanceBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#E5E5EA")
            textSize = 36f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
        val cleanExcerpt = readingExcerpt.ifBlank { card.detailedMeaning }
        drawMultilineText(canvas, cleanExcerpt, 120f, 1210f, width - 240, 56f, guidanceBodyPaint, maxLines = 6)

        // 7. Footer
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#636366")
            textSize = 22f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Drawn from the 78-key sacred deck • myorbitara.app", width / 2f, 1820f, footerPaint)

        return bitmap
    }

    /**
     * Renders a 1080x1920 Instagram/Snapchat Story card for Synastry / Relationship Compatibility.
     * Features bold iOS typography, core facets, aspect capsule badge, and 100% deterministic accuracy.
     */
    fun createCompatibilityStoryBitmap(
        context: Context,
        userProfile: UserProfile,
        partnerName: String,
        partnerSign: String,
        score: Int,
        bondArchetype: String,
        reading: CompatibilityReading? = null,
    ): Bitmap {
        val width = 1080
        val height = 1920
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 1. Deep Obsidian / Twilight Cosmic Gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.RadialGradient(
                width * 0.5f, height * 0.35f, width * 0.95f,
                intArrayOf(
                    android.graphics.Color.parseColor("#1B1226"),
                    android.graphics.Color.parseColor("#0F0A17"),
                    android.graphics.Color.parseColor("#050308")
                ),
                floatArrayOf(0f, 0.55f, 1f),
                android.graphics.Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // 2. Gold Hairline Border
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#D4AF37")
            alpha = 50
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        canvas.drawRoundRect(RectF(40f, 40f, width - 40f, height - 40f), 36f, 36f, borderPaint)

        // 3. Header
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#D4AF37")
            textSize = 32f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.28f
        }
        canvas.drawText("O R B I T A R A", width / 2f, 140f, brandPaint)

        val subBrandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#E5A93C")
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.18f
        }
        canvas.drawText("WESTERN & HELLENISTIC SYNASTRY", width / 2f, 185f, subBrandPaint)

        // 4. Partner Names
        val pairPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 52f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val uName = userProfile.name.ifBlank { "You" }
        canvas.drawText("$uName  &  $partnerName", width / 2f, 310f, pairPaint)

        val signSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#E5A93C")
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.12f
        }
        val userSign = userProfile.zodiacSign?.name ?: "Cosmic"
        canvas.drawText("$userSign  ·  $partnerSign", width / 2f, 365f, signSubPaint)

        // 5. Hero iOS Compatibility Score Card Plinth
        val cardRect = RectF(100f, 420f, width - 100f, 850f)
        val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#171022")
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(cardRect, 32f, 32f, cardBgPaint)

        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#D4AF37")
            alpha = 80
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRoundRect(cardRect, 32f, 32f, cardBorderPaint)

        // Huge Bold iOS Numerals: score
        val scorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 140f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = -0.04f
        }
        canvas.drawText("$score", width / 2f - 40f, 590f, scorePaint)

        val maxScorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#8E8E93")
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        canvas.drawText("/ 100", width / 2f + 45f, 555f, maxScorePaint)

        val synastryTagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#D4AF37")
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
            letterSpacing = 0.18f
        }
        canvas.drawText("SYNASTRY", width / 2f + 48f, 585f, synastryTagPaint)

        // Aspect Capsule Pill Badge
        val aspectText = reading?.aspect ?: "Contact"
        val sepDeg = CompatibilityEngine.separationDegrees(aspectText)
        val aspectBadge = "${aspectText.uppercase()} ($sepDeg) · ${(reading?.verdict ?: bondArchetype).uppercase()}"

        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#261D36")
            style = Paint.Style.FILL
        }
        val pillStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#D4AF37")
            alpha = 100
            style = Paint.Style.STROKE
            strokeWidth = 1.8f
        }
        val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#E5A93C")
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
        }

        val pillWidth = pillTextPaint.measureText(aspectBadge) + 60f
        val pillRect = RectF(
            (width - pillWidth) / 2f,
            640f,
            (width + pillWidth) / 2f,
            705f
        )
        canvas.drawRoundRect(pillRect, 32f, 32f, pillPaint)
        canvas.drawRoundRect(pillRect, 32f, 32f, pillStroke)
        canvas.drawText(aspectBadge, width / 2f, 683f, pillTextPaint)

        // Aspect Note / Subtitle
        val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#AEAEB2")
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        val noteText = reading?.aspectNote ?: "Classical angular relationship between sun signs."
        drawMultilineText(canvas, noteText, width / 2f, 755f, (cardRect.width() - 80f).toInt(), 34f, notePaint, maxLines = 2)

        // 6. 4 Core Synastry Facets Section
        val facetHeadingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#8E8E93")
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
            letterSpacing = 0.15f
        }
        canvas.drawText("CORE SYNASTRY METRICS", 100f, 920f, facetHeadingPaint)

        val detSealPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#D4AF37")
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
            letterSpacing = 0.12f
        }
        canvas.drawText("100% DETERMINISTIC", width - 100f, 920f, detSealPaint)

        val facets = reading?.facets ?: listOf(
            com.orbitara.astrology.data.CompatibilityFacet("Passion", (score * 0.95).toInt().coerceIn(40, 99), ""),
            com.orbitara.astrology.data.CompatibilityFacet("Trust", (score * 1.02).toInt().coerceIn(40, 99), ""),
            com.orbitara.astrology.data.CompatibilityFacet("Communication", (score * 0.98).toInt().coerceIn(40, 99), ""),
            com.orbitara.astrology.data.CompatibilityFacet("Longevity", (score * 1.01).toInt().coerceIn(40, 99), ""),
        )

        var facetY = 970f
        val facetBarWidth = width - 200f
        facets.take(4).forEach { facet ->
            val (facetColor, facetLabel) = when (facet.label.lowercase()) {
                "passion" -> Pair("#E57373", "Passion")
                "trust" -> Pair("#64B5F6", "Trust")
                "communication" -> Pair("#BA68C8", "Communication")
                "longevity" -> Pair("#FFD54F", "Longevity")
                else -> Pair("#D4AF37", facet.label)
            }

            // Facet Title
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                textSize = 28f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.LEFT
            }
            canvas.drawText(facetLabel, 100f, facetY, titlePaint)

            // Facet Score
            val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.parseColor(facetColor)
                textSize = 28f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText("${facet.score}%", width - 100f, facetY, valuePaint)

            // Progress Bar Track
            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.parseColor("#261E33")
                style = Paint.Style.FILL
            }
            val barRect = RectF(100f, facetY + 12f, width - 100f, facetY + 26f)
            canvas.drawRoundRect(barRect, 8f, 8f, trackPaint)

            // Progress Bar Fill
            val fillWidth = facetBarWidth * (facet.score / 100f).coerceIn(0f, 1f)
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.parseColor(facetColor)
                style = Paint.Style.FILL
            }
            val fillRect = RectF(100f, facetY + 12f, 100f + fillWidth, facetY + 26f)
            canvas.drawRoundRect(fillRect, 8f, 8f, fillPaint)

            facetY += 80f
        }

        // 7. Celestial Synthesis Card
        val synthRect = RectF(100f, 1340f, width - 100f, 1680f)
        val synthBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#150E20")
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(synthRect, 28f, 28f, synthBgPaint)

        val synthBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#D4AF37")
            alpha = 60
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        canvas.drawRoundRect(synthRect, 28f, 28f, synthBorderPaint)

        val synthHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#D4AF37")
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.15f
        }
        canvas.drawText("CELESTIAL SYNTHESIS", 136f, 1400f, synthHeaderPaint)

        val synastryDesc = reading?.let {
            CompatibilityEngine.generateDeterministicInsight(
                userSign = userSign,
                partnerSign = partnerSign,
                userName = uName,
                partnerName = partnerName,
                reading = it
            )
        } ?: "A classical Hellenistic synastry reading calculated strictly from the geometric angle between your two sun signs, their elemental alchemy, and shared modality patterns."

        val summaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#E5E5EA")
            textSize = 28f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.LEFT
        }
        drawMultilineText(canvas, synastryDesc, 136f, 1450f, (synthRect.width() - 72f).toInt(), 42f, summaryPaint, maxLines = 5)

        // 8. Seal & Footer
        val sealPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#8E8E93")
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("100% Deterministic Western Synastry · Grounded in Exact Planetary Degrees", width / 2f, 1780f, sealPaint)

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#636366")
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
        }
        canvas.drawText("myorbitara.app", width / 2f, 1830f, footerPaint)

        return bitmap
    }

    private fun toRoman(num: Int): String {
        val values = intArrayOf(10, 9, 5, 4, 1)
        val symbols = arrayOf("X", "IX", "V", "IV", "I")
        var n = num
        val sb = StringBuilder()
        for (i in values.indices) {
            while (n >= values[i]) {
                sb.append(symbols[i])
                n -= values[i]
            }
        }
        return sb.toString().ifEmpty { "0" }
    }

    private fun drawMultilineText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        maxWidth: Int,
        lineHeight: Float,
        paint: Paint,
        maxLines: Int = 10
    ) {
        val words = text.split(" ")
        var currentLine = ""
        var currentY = y
        var linesDrawn = 0

        for (word in words) {
            val testLine = if (currentLine.isEmpty()) word else "$currentLine $word"
            val width = paint.measureText(testLine)
            if (width > maxWidth) {
                if (linesDrawn >= maxLines - 1) {
                    canvas.drawText("$currentLine...", x, currentY, paint)
                    return
                }
                canvas.drawText(currentLine, x, currentY, paint)
                currentLine = word
                currentY += lineHeight
                linesDrawn++
            } else {
                currentLine = testLine
            }
        }
        if (currentLine.isNotEmpty() && linesDrawn < maxLines) {
            canvas.drawText(currentLine, x, currentY, paint)
        }
    }
}

