package com.orbitara.astrology.data

import kotlin.test.Test
import kotlin.test.assertEquals
import com.orbitara.astrology.reference.CompatibilityEngine as AndroidCompatibility
import com.orbitara.astrology.reference.CompatibilityPoetry as AndroidPoetry
import com.orbitara.astrology.reference.CompatibilitySynastryEngine as AndroidSynastry

/**
 * Compatibility on iOS against the Android app's own engines: the sun-sign reading for every
 * pair of signs over a spread of birthdays, its teaser and insight, the poetry, and the full
 * synastry profile for many pairs of birth dates.
 */
class CompatibilityParityTest {

    private val signs = listOf("Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo", "Libra", "Scorpio",
        "Sagittarius", "Capricorn", "Aquarius", "Pisces", "", "Ophiuchus")
    private val days = listOf(1 to 1, 14 to 1, 29 to 2, 21 to 6, 9 to 11, 31 to 12)

    @Test
    fun everySignPairReadsTheSame() {
        for (a in signs) for (b in signs) for ((ud, um) in days) for ((pd, pm) in days.take(3)) {
            val android = AndroidCompatibility.read(a, b, ud, um, pd, pm)
            val shared = CompatibilityEngine.read(a, b, ud, um, pd, pm)
            assertEquals(android.toString(), shared.toString(), "$a $b $ud/$um $pd/$pm")
            assertEquals(AndroidCompatibility.teaser("Sam", android), CompatibilityEngine.teaser("Sam", shared))
            assertEquals(
                AndroidCompatibility.generateDeterministicInsight(a, b, "Asha", "Sam", android),
                CompatibilityEngine.generateDeterministicInsight(a, b, "Asha", "Sam", shared),
            )
        }
    }

    @Test
    fun thePoetryMatches() {
        val aspects = listOf("Conjunction", "Sextile", "Square", "Trine", "Opposition", "Semi-sextile", "Quincunx", "Other")
        val elements = listOf("Fire", "Earth", "Air", "Water", "")
        for (aspect in aspects) {
            assertEquals(AndroidPoetry.aspectNarrative(aspect), CompatibilityPoetry.aspectNarrative(aspect))
            for (score in listOf(0, 40, 60, 75, 85, 92, 100)) {
                assertEquals(AndroidPoetry.holdAndWatch(aspect, score).toString(), CompatibilityPoetry.holdAndWatch(aspect, score).toString())
            }
        }
        for (a in elements) for (b in elements) assertEquals(AndroidPoetry.elementStory(a, b), CompatibilityPoetry.elementStory(a, b))
        for (score in 0..100) {
            assertEquals(AndroidPoetry.closingBlessing(score), CompatibilityPoetry.closingBlessing(score))
            assertEquals(AndroidPoetry.titleLine(score), CompatibilityPoetry.titleLine(score))
        }
    }

    @Test
    fun synastryProfilesMatch() {
        val dates = listOf(Triple(1999, 1, 14), Triple(1990, 7, 4), Triple(2001, 12, 31), Triple(1985, 3, 21), Triple(1975, 10, 9))
        for ((uy, um, ud) in dates) for ((py, pm, pd) in dates) {
            val android = AndroidSynastry.buildProfile("Asha", "Sam", uy, um, ud, py, pm, pd)
            val shared = CompatibilitySynastryEngine.buildProfile("Asha", "Sam", uy, um, ud, py, pm, pd)
            assertEquals(android.toString(), shared.toString(), "$uy-$um-$ud with $py-$pm-$pd")
        }
    }
}
