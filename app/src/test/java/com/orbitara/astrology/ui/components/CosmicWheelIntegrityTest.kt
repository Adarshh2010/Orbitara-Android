package com.orbitara.astrology.ui.components

import com.orbitara.astrology.data.NatalChartData
import com.orbitara.astrology.data.PlanetPosition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CosmicWheelIntegrityTest {

    private val noonCast = NatalChartData(
        ascendant = "Virgo",
        planets = listOf(
            PlanetPosition(name = "Ascendant", longitude = 162.5, rasiName = "Virgo"),
            PlanetPosition(name = "Sun", longitude = 48.0, rasiName = "Taurus", house = 9),
        ),
    )

    @Test
    fun `unknown birth time withholds noon-derived ascendant`() {
        assertNull(displayedAscendantLongitude(noonCast, showTimeDependentData = false))
    }

    @Test
    fun `known birth time keeps calculated ascendant`() {
        assertEquals(
            162.5,
            displayedAscendantLongitude(noonCast, showTimeDependentData = true)!!,
            0.0,
        )
    }
}
