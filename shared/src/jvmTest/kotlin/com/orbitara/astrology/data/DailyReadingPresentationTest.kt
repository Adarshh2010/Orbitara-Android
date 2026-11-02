package com.orbitara.astrology.data

import com.orbitara.astrology.reference.today.DailyReadingPresentation as AndroidPresentation
import com.orbitara.astrology.reference.today.LuckyWhy as AndroidLuckyWhy
import java.io.File
import java.time.LocalDate as JavaDate
import kotlinx.datetime.LocalDate
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlin.test.*

class DailyReadingPresentationTest {
    @Test fun currentAndroidPicksAndExplanationsMatchAcrossWeekdaysAndWeekBoundaries() {
        val cases = listOf(
            Triple("  sage green ", listOf("", "  give the answer space  ", "Second option"), listOf(" ", "rushing it")),
            Triple("", emptyList(), emptyList()),
            Triple("赤", listOf("聴いてみる"), listOf("無理をする")),
            Triple("नीला", listOf("थोड़ा समय दें"), listOf("जल्दबाज़ी")),
        )
        val nativeCases = mutableListOf<String>()
        for (offset in 0 until 800) {
            val actualDate = JavaDate.of(1969, 12, 14).plusDays(offset.toLong())
            val date = LocalDate.parse(actualDate.toString())
            for ((colour, embrace, release) in cases) {
                val expected = AndroidPresentation.picks(colour, embrace, release, actualDate)
                assertEquals(expected.map { it.label to it.value }, DailyReadingPresentation.picks(colour, embrace, release, date).map { it.label to it.value })
                assertEquals(AndroidLuckyWhy.carryFor(actualDate), LuckyWhy.carryFor(date))
                assertEquals(AndroidLuckyWhy.carry(actualDate), LuckyWhy.carry(date))
                assertEquals(AndroidLuckyWhy.colour(colour, actualDate), LuckyWhy.colour(colour, date))
                val raw = DailyReadingPresentation.presentJson("A short day.\n\nMake space for it.", colour, embrace, release, date.toString())
                val value = Json.decodeFromString<DailyReadingViewData>(raw)
                assertTrue(value.shortReading)
                assertEquals(expected.map { it.label }, value.picks.map { it.label })
                assertEquals(expected.map { it.value.replaceFirstChar { it.uppercase() } }, value.picks.map { it.value })
                for (row in value.picks) {
                    val why = when(row.label) {
                        "Wear" -> AndroidLuckyWhy.colour(colour, actualDate)
                        "Carry" -> AndroidLuckyWhy.carry(actualDate)
                        else -> null
                    }
                    assertEquals(why?.first, row.explanation?.title)
                    assertEquals(why?.second, row.explanation?.body)
                }
                if (offset in 0..13) nativeCases += raw
            }
        }
        File("build/daily-reading-fixtures").mkdirs()
        File("build/daily-reading-fixtures/cases.json").writeText(nativeCases.joinToString(",", "[", "]"))
    }
    @Test fun shortReadingBoundaryAndMissingInputsAreNotInvented() {
        for (text in listOf("", "   ", "word ".repeat(75), "word\n\t".repeat(76), "हिन्दी ".repeat(80), "漢字".repeat(100))) {
            assertEquals(AndroidPresentation.isShort(text), DailyReadingPresentation.isShort(text))
        }
        assertTrue(DailyReadingPresentation.isShort("word ".repeat(75)))
        assertFalse(DailyReadingPresentation.isShort("word ".repeat(76)))
        for (badDay in listOf("", "not-a-date", "2026-02-30", "2026-13-01")) {
            val result = Json.decodeFromString<DailyReadingViewData>(DailyReadingPresentation.presentJson("", "", emptyList(), emptyList(), badDay))
            assertTrue(result.picks.isEmpty())
        }
        val noDate = Json.decodeFromString<DailyReadingViewData>(DailyReadingPresentation.presentJson("", " navy ", listOf("", "ask once"), listOf("guessing"), ""))
        assertEquals(listOf("Wear", "Try", "Not today"), noDate.picks.map { it.label })
        assertTrue(noDate.picks.all { it.explanation == null })
    }
}
