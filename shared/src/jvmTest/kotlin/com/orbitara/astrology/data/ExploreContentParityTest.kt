package com.orbitara.astrology.data

import com.orbitara.astrology.data.readables.Readables
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import com.orbitara.astrology.reference.SignReadings as AndroidSignReadings
import com.orbitara.astrology.reference.getZodiacByMonth as androidZodiacByMonth
import com.orbitara.astrology.reference.readables.ReadableAngles as AndroidReadableAngles
import com.orbitara.astrology.reference.readables.Readables as AndroidReadables
import com.orbitara.astrology.reference.zodiacSigns as androidZodiacSigns
import com.orbitara.astrology.data.readables.ReadableAngles

/**
 * Explore's words on iOS against the Android app's own copies: the twelve signs, the Sun, Moon
 * and Rising readings and every long read, field by field. Data classes print the same on both
 * sides (only the package differs), so their text is compared.
 */
class ExploreContentParityTest {

    @Test
    fun theTwelveSignsMatch() {
        assertEquals(androidZodiacSigns.map { it.toString() }, zodiacSigns.map { it.toString() })
        for (month in 1..12) for (day in 1..31) {
            assertEquals(androidZodiacByMonth(month, day).name, getZodiacByMonth(month, day).name, "$month/$day")
        }
    }

    @Test
    fun signReadingsMatchForEveryPointAndSign() {
        val signs = zodiacSigns.map { it.name } + listOf("", " libra ", "PISCES", "Ophiuchus")
        for (point in SignReadings.Point.entries) {
            val androidPoint = AndroidSignReadings.Point.valueOf(point.name)
            assertEquals(androidPoint.label, point.label)
            assertEquals(androidPoint.meaning, point.meaning)
            for (sign in signs) {
                assertEquals(
                    AndroidSignReadings.of(androidPoint, sign)?.toString(),
                    SignReadings.of(point, sign)?.toString(),
                    "$point in '$sign'",
                )
            }
        }
    }

    @Test
    fun everyLongReadMatches() {
        assertEquals(AndroidReadables.ids(), Readables.ids())
        assertTrue(Readables.ids().size >= 30)
        for (id in Readables.ids()) {
            val android = AndroidReadables.get(id)!!
            val shared = Readables.get(id)!!
            assertEquals(android.toString(), shared.toString(), id)
            assertEquals(android.shortName, shared.shortName, id)
            assertEquals(android.minutes, shared.minutes, id)
            assertEquals(android.kind.label, shared.kind.label, id)
        }
        val names = listOf(null, "", "Libra", " venus ", "Ascendant", "North Node", "trine", "Square", "quincunx")
        for (name in names) {
            assertEquals(AndroidReadables.signId(name), Readables.signId(name))
            assertEquals(AndroidReadables.planetId(name), Readables.planetId(name))
            assertEquals(AndroidReadables.angleId(name), Readables.angleId(name))
        }
        for (house in -1..14) assertEquals(AndroidReadables.houseId(house), Readables.houseId(house))
    }

    @Test
    fun aspectLeadsMatchIncludingTheOrb() {
        val types = listOf("Conjunction", "sextile", "Square", "trine", "Opposition", "Quincunx")
        val bodies = listOf("Sun", "Moon", "Venus", "Mars", "Saturn", "Chiron", "Ascendant")
        val orbs = listOf(0.0, 0.04, 0.05, 0.15, 0.25, 0.95, 1.05, 1.249, 1.25, 1.449, 1.45, 1.4999, 2.0, 7.3)
        for (type in types) for (a in bodies) for (b in bodies) for (orb in orbs) {
            if (a == b) continue
            assertEquals(
                AndroidReadableAngles.pairLead(type, a, b, orb),
                ReadableAngles.pairLead(type, a, b, orb),
                "$type $a $b $orb",
            )
        }
    }
}
