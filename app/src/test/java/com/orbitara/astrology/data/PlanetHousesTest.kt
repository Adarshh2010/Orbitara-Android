package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanetHousesTest {
    @Test fun everyBodyHasItsOwnLineInEveryHouse() {
        val bodies = listOf("sun", "moon", "mercury", "venus", "mars", "jupiter", "saturn", "rahu", "ketu")
        val all = bodies.flatMap { b -> (1..12).map { h -> requireNotNull(PlanetHouses.meaning(b, h)) { "$b $h" } } }
        assertEquals(108, all.distinct().size)
        all.forEach { assertTrue(it, it.split(" ").size in 8..32 && it.endsWith(".")) }
        assertNull(PlanetHouses.meaning("sun", 13))
    }

    @Test fun housesCountFromTheRisingSign() {
        assertEquals(1, PlanetHouses.house(6, 6))
        assertEquals(6, PlanetHouses.house(11, 6))
        assertEquals(12, PlanetHouses.house(5, 6))
    }
}
