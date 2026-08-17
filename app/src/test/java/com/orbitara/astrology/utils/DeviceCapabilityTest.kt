package com.orbitara.astrology.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceCapabilityTest {

    @Test
    fun `modern flagship receives high tier`() {
        assertEquals(
            DeviceCapabilityTier.High,
            classifyDeviceTier(
                totalMemory = 8_000_000_000L,
                cores = 8,
                api = 34,
                isLowRamDevice = false,
            )
        )
    }

    @Test
    fun `2021 class four gigabyte device receives medium tier`() {
        assertEquals(
            DeviceCapabilityTier.Medium,
            classifyDeviceTier(
                totalMemory = 4_000_000_000L,
                cores = 8,
                api = 30,
                isLowRamDevice = false,
            )
        )
    }

    @Test
    fun `platform low ram flag always wins`() {
        assertEquals(
            DeviceCapabilityTier.Low,
            classifyDeviceTier(
                totalMemory = 12_000_000_000L,
                cores = 8,
                api = 35,
                isLowRamDevice = true,
            )
        )
    }

    @Test
    fun `unknown memory fails to tested medium path`() {
        assertEquals(
            DeviceCapabilityTier.Medium,
            classifyDeviceTier(
                totalMemory = 0L,
                cores = 1,
                api = 24,
                isLowRamDevice = false,
            )
        )
    }
}
