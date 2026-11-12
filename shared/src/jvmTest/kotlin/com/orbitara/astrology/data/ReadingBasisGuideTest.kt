package com.orbitara.astrology.data

import com.orbitara.astrology.reference.today.DailyReadingBasis
import com.orbitara.astrology.reference.today.basisNote
import com.orbitara.astrology.data.readables.Readables
import java.io.File
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.*

class ReadingBasisGuideTest {
    @Test fun explanationsMatchActiveAndroidForEverySignAndDecodeAcrossNativeBoundary() {
        val fixtures = DailyReadingBasis.entries.flatMap { basis ->
            zodiacSigns.map { sign ->
                val expected = basisNote(basis, sign.name)
                val raw = assertNotNull(ReadingBasisGuide.presentJson(basis.name, sign.name.lowercase()))
                val actual = Json.decodeFromString<ReadingBasisGuideData>(raw)
                assertEquals(expected.first, actual.title)
                assertEquals(expected.second, actual.sections.map { it.title to it.body })
                assertNotNull(Readables.get(actual.guideID))
                actual
            }
        }
        assertEquals(36, fixtures.size)
        File("build/basis-guide-fixtures/cases.json").apply { parentFile.mkdirs(); writeText(Json.encodeToString(fixtures)) }
    }

    @Test fun unavailableOrInvalidPlacementsNeverGetAnInventedExplanation() {
        assertNull(ReadingBasisGuide.presentJson("MIDHEAVEN", "Aries"))
        assertNull(ReadingBasisGuide.presentJson("MOON", ""))
        assertNull(ReadingBasisGuide.presentJson("RISING", "unknown"))
    }
}
