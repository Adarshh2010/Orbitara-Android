package com.orbitara.astrology.data

import kotlin.test.*

class ChartReadingAccessTest {
    @Test fun introductoryReadingsRemainFree() {
        for (name in listOf("Sun", "Moon", "Mercury", "Venus", "Ascendant", "  mOoN  ")) {
            assertTrue(ChartReadingAccess.planetOpen(name, false), name)
        }
        for (name in listOf("Mars", "Jupiter", "Saturn", "Uranus", "Neptune", "Pluto", "Rahu", "Ketu", "")) {
            assertFalse(ChartReadingAccess.planetOpen(name, false), name)
        }
        for (house in -1..13) {
            assertEquals(house in 1..4, ChartReadingAccess.houseOpen(house, false), "House $house")
        }
    }

    @Test fun eitherEntitlementOpensTheReadingAndRevocationClosesOnlyPaidChapters() {
        for (isPro in listOf(false, true)) for (natal in listOf(false, true)) {
            val unlocked = ChartReadingAccess.unlocked(isPro, natal)
            assertEquals(isPro || natal, unlocked)
            for (name in listOf("Mars", "Jupiter", "Saturn", "Uranus", "Neptune", "Pluto", "Rahu", "Ketu")) {
                assertEquals(isPro || natal, ChartReadingAccess.planetOpen(name, unlocked), name)
            }
            for (house in 1..12) {
                assertEquals(isPro || natal || house <= 4, ChartReadingAccess.houseOpen(house, unlocked))
            }
        }
        // The same view can stay open through renewal, expiry or a restored one-time purchase.
        for ((pro, natal) in listOf(true to false, false to false, false to true, false to false)) {
            val unlocked = ChartReadingAccess.unlocked(pro, natal)
            assertEquals(pro || natal, ChartReadingAccess.planetOpen("Saturn", unlocked))
            assertEquals(pro || natal, ChartReadingAccess.houseOpen(10, unlocked))
            assertTrue(ChartReadingAccess.planetOpen("Venus", unlocked))
            assertTrue(ChartReadingAccess.houseOpen(4, unlocked))
        }
    }
}
