package com.orbitara.astrology.ui.components

import android.content.Context
import android.graphics.Bitmap
import com.orbitara.astrology.data.CompatibilityEngine
import com.orbitara.astrology.data.CompatibilityReading
import com.orbitara.astrology.data.CosmicOracleManager
import com.orbitara.astrology.data.TarotType
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.utils.ShareCards

/**
 * Story-card entry points used by Home, Tarot and Compatibility.
 *
 * Kept as the public seam those screens already call; the drawing itself lives in
 * [ShareCards] so every card in the app is set on the same system.
 */
object ShareableDailyStoryCard {

    fun createStoryBitmap(
        context: Context,
        userProfile: UserProfile,
        horoscope: CosmicOracleManager.DailyHoroscopeResult,
        dateString: String,
    ): Bitmap = ShareCards.daily(
        context = context,
        name = userProfile.name,
        sign = userProfile.zodiacSign?.name,
        dateLabel = dateString,
        text = horoscope.text,
        focus = horoscope.focus,
        love = horoscope.loveScore,
        mind = horoscope.mindScore,
        career = horoscope.careerScore,
        luckyColor = horoscope.luckyColor,
        luckyNumber = horoscope.luckyNumber,
    )

    fun createTarotStoryBitmap(
        context: Context,
        userProfile: UserProfile,
        card: com.orbitara.astrology.data.TarotCard,
        readingExcerpt: String,
    ): Bitmap {
        val major = card.type == TarotType.MAJOR
        return ShareCards.tarot(
            context = context,
            forName = userProfile.name,
            cardName = card.name,
            numeral = if (major) toRoman(card.number) else "",
            arcana = if (major) "Major Arcana" else card.suit?.name?.lowercase()?.replaceFirstChar { it.uppercase() }?.let { "Suit of $it" }.orEmpty(),
            meaning = card.shortMeaning,
            guidance = readingExcerpt.ifBlank { card.howToUseToday.ifBlank { card.detailedMeaning } },
        )
    }

    fun createCompatibilityStoryBitmap(
        context: Context,
        userProfile: UserProfile,
        partnerName: String,
        partnerSign: String,
        score: Int,
        bondArchetype: String,
        reading: CompatibilityReading? = null,
    ): Bitmap {
        val userSign = userProfile.zodiacSign?.name
        val insight = reading?.let {
            runCatching {
                CompatibilityEngine.generateDeterministicInsight(
                    userSign = userSign ?: "",
                    partnerSign = partnerSign,
                    userName = userProfile.name.ifBlank { "You" },
                    partnerName = partnerName,
                    reading = it,
                )
            }.getOrNull()
        }
        return ShareCards.synastry(
            context = context,
            userName = userProfile.name,
            userSign = userSign,
            partnerName = partnerName,
            partnerSign = partnerSign,
            score = score,
            aspect = reading?.aspect,
            aspectDegrees = reading?.aspect?.let { CompatibilityEngine.separationDegrees(it) },
            verdict = reading?.verdict ?: bondArchetype,
            // Only facets the engine actually scored. The old card invented four from the
            // headline number when there was no reading, which is exactly the kind of figure
            // this brand promises not to print.
            facets = reading?.facets.orEmpty().map { it.label to it.score },
            insight = insight ?: reading?.aspectNote,
        )
    }

    private fun toRoman(num: Int): String {
        if (num == 0) return "0"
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
        return sb.toString()
    }
}
