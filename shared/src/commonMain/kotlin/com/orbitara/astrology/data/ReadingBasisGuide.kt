package com.orbitara.astrology.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable data class ReadingBasisSection(val title: String, val body: String)
@Serializable data class ReadingBasisGuideData(val title: String, val sections: List<ReadingBasisSection>, val guideID: String)

/** Authored explanation from Android's active basisNote; native platforms render their own sheet. */
object ReadingBasisGuide {
    fun presentJson(basis: String, sign: String): String? {
        if (basis !in listOf("SUN", "MOON", "RISING")) return null
        val name = zodiacSigns.firstOrNull { it.name.equals(sign, ignoreCase = true) }?.name ?: return null
        val (title, parts) = basisNote(basis, name)
        return Json.encodeToString(ReadingBasisGuideData(title, parts.map { ReadingBasisSection(it.first, it.second) }, "guide_sun_moon_rising"))
    }
}

private fun basisNote(basis: String, sign: String): Pair<String, List<Pair<String, String>>> =
    when (basis) {
        "SUN" -> "Your Sun sign, $sign" to listOf(
            "What it is" to "The sign the Sun was moving through on the day you were born. It is the sign most people know, because the Sun spends about a month in each one: the dates printed beside every horoscope.",
            "What it shows" to "Your direction. What you are building, what makes you feel most like yourself, where you want to be seen. Think of it as the character you grow into over a lifetime.",
            "How often it changes" to "About once a month, through all twelve signs in a year. Everyone born in the same few weeks shares it, which is why your Moon and Rising are what make a reading yours.",
            "Reading today by it" to "Best for the big picture: work, choices and how you want to show up today.",
        )
        "MOON" -> "Your Moon sign, $sign" to listOf(
            "What it is" to "The sign the Moon was in when you were born. The Moon is the fastest mover in the sky, so it tells apart people born only days apart.",
            "What it shows" to "Your inner weather. What you need to feel safe, how you react before you think, what home means to you. The you that only close people see.",
            "How often it changes" to "Every two to two and a half days. On some birthdays it changed sign during the day, which is why your birth time matters for it.",
            "Reading today by it" to "Best for moods, love and family: how today will feel, more than what it holds. What to wear, try and do stays the same whichever sign you read by.",
        )
        "RISING" -> "Your Rising sign, $sign" to listOf(
            "What it is" to "The sign coming up over the eastern horizon at the minute and place you were born, also called the Ascendant. It also sets where the twelve houses of your chart begin.",
            "What it shows" to "How you meet the world: first impressions, your manner and style, how a new room reads you. The front door to the rest of your chart.",
            "How often it changes" to "Roughly every two hours, so it needs an accurate birth time. Two people born on the same day in the same city can rise in different signs.",
            "Reading today by it" to "Many astrologers read the day by the rising sign, because it lines today's sky up with your houses: the parts of life it actually touches. What to wear, try and do stays the same whichever sign you read by.",
        )
        else -> error("Unsupported reading basis")
    }

