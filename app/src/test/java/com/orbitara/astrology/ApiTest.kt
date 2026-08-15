package com.orbitara.astrology

import kotlinx.coroutines.runBlocking
import org.junit.Test
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.getNatalChartData
import org.junit.Assert.assertNull

class ApiTest {
    @Test
    fun natalChartRequiresBirthTimeAndPlace() = runBlocking {
        val result = getNatalChartData(UserProfile(name = "Sample User"))

        assertNull(result)
    }
}
