package com.orbitara.astrology.data

import com.orbitara.astrology.reference.today.AndroidReadingSelection
import com.orbitara.astrology.reference.today.DailyReadingBasis
import java.io.File
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlin.test.*

class DailyReadingSelectionPolicyTest {
    @Test fun availableSignsAndFallbackMatchCurrentAndroidIncludingCoincidingSigns() {
        val signs = zodiacSigns.map { it.name } + listOf(null, "not-a-sign")
        for (sun in signs) for (moon in signs) for (rising in listOf(null, sun, moon, "pIsCeS", "")) {
            val available = AndroidReadingSelection.availableSigns(sun, moon, rising)
            for (saved in listOf(null, "SUN", "MOON", "RISING", "bad", "moon")) for (legacy in listOf(false, true)) {
                val requested = DailyReadingBasis.entries.firstOrNull { it.name == saved } ?: if (legacy) DailyReadingBasis.RISING else DailyReadingBasis.SUN
                val expected = requested.takeIf { it in available } ?: DailyReadingBasis.SUN
                val result = DailyReadingSelectionPolicy.resolve(saved, legacy, sun, moon, rising)
                assertEquals(requested.name, result.requested)
                assertEquals(expected.name, result.selected)
                assertEquals(available[expected]?.name, result.sign)
                assertEquals(DailyReadingBasis.entries.map { it.label }, result.options.map { it.label })
                assertEquals(available.mapKeys { it.key.name }.mapValues { it.value.name }, result.options.filter { it.sign != null }.associate { it.basis to it.sign })
            }
        }
        val same = DailyReadingSelectionPolicy.resolve("MOON", false, "Pisces", "Pisces", "Pisces")
        assertEquals(3, same.options.count { it.sign == "Pisces" })
        assertEquals("MOON", same.selected)
    }
    @Test fun savedPreferenceSurvivesUnavailableSignsAndNativeJsonRoundTrips() {
        val folder = File("build/daily-reading-choice-fixtures").apply { mkdirs() }
        val cases = listOf(
            listOf(null, "Aries", null, null),
            listOf("MOON", "Aries", "Scorpio", "Leo"),
            listOf("RISING", "Aries", "Scorpio", "Leo"),
            listOf("MOON", "Aries", null, "Leo"),
            listOf("RISING", "Aries", "Scorpio", null),
            listOf("RISING", "Pisces", "Pisces", "Pisces"),
            listOf("bad", "Aries", "Scorpio", "Leo"),
            listOf("MOON", "Aries", "scorpio", "leo"),
        )
        val raw = cases.map { (saved, sun, moon, rising) ->
            DailyReadingSelectionPolicy.resolveJson(saved, false, sun, moon, rising).also {
                assertEquals(DailyReadingSelectionPolicy.resolve(saved, false, sun, moon, rising), Json.decodeFromString<DailyReadingChoice>(it))
            }
        }
        folder.resolve("cases.json").writeText(raw.joinToString(",", "[", "]"))
        val unavailable = DailyReadingSelectionPolicy.resolve("MOON", false, "Aries", null, null)
        assertEquals("MOON", unavailable.requested)
        assertEquals("SUN", unavailable.selected)
        assertEquals("MOON", DailyReadingSelectionPolicy.resolve(unavailable.requested, false, "Aries", "Scorpio", null).selected)
    }
}
