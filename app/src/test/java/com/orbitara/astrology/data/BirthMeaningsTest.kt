package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BirthMeaningsTest {
    @Test fun everyStarMatchesTheDashaOrderByNameAndByDegree() {
        assertEquals(VimshottariDasha.NAKSHATRAS, BirthStars.stars.map { it.name })
        BirthStars.stars.forEachIndexed { i, star ->
            assertEquals(star, BirthStars.named(star.name))
            assertEquals(star, BirthStars.at((i + 0.5) * 360.0 / 27.0))
        }
        assertEquals(27, BirthStars.stars.map { it.you }.toSet().size)
    }

    @Test fun otherSpellingsAreUnderstoodAndUnknownOnesAreNotGuessed() {
        for ((spelt, name) in listOf(
            "Aswini" to "Ashwini", "Mrigasira" to "Mrigashira", "Pushyami" to null, "Jyestha" to "Jyeshtha", "Moola" to "Mula",
            "Dhanishtha" to "Dhanishta", "Poorva Phalguni" to "Purva Phalguni", "Sravana" to "Shravana", "Shatabhisha" to "Shatabhisha",
            "Revathi" to "Revati", "" to null, "Leo" to null,
        )) assertEquals(spelt, name, BirthStars.named(spelt)?.name)
        assertNull(BirthStars.at(Double.NaN))
    }

    @Test fun everyBirthdayAndEveryRetrogradePlanetHasItsOwnWords() {
        assertEquals(31, (1..31).mapNotNull(BirthdayNumbers::meaning).toSet().size)
        assertNull(BirthdayNumbers.meaning(0)); assertNull(BirthdayNumbers.meaning(32))
        for (p in listOf("Mercury", "Venus", "Mars", "Jupiter", "Saturn")) assertNotNull(BirthRetrogrades.meaning(p))
        assertNull(BirthRetrogrades.meaning("Sun")); assertNull(BirthRetrogrades.meaning("Rahu"))
    }
}
