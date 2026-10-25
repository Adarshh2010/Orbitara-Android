package com.orbitara.astrology.data

import com.orbitara.astrology.reference.RetrogradeGuide as AndroidGuide
import com.orbitara.astrology.reference.PalmReadingAccess as AndroidAccess
import com.orbitara.astrology.reference.CosmicEventsRepository as AndroidEvents
import kotlinx.serialization.json.*
import java.io.File
import kotlin.test.*

class PalmAndRetrogradeTest {
    private val base = """{"isValidPalm":true,"lifeLine":"A visible curve.","heartLine":"A shallow crease.","headLine":"Not clear in this photo.","mounts":"The base of the thumb is visible."}"""

    @Test fun palmParserNeverInventsTextScoresOrLines() {
        for (raw in listOf("bad JSON", "null", "{}", base.replace("true", "\"true\""), base.replace("A visible curve.", ""))) {
            assertNull(PalmReadingContract.normalize(raw))
        }
        val basic = Json.parseToJsonElement(PalmReadingContract.normalize(base)!!).jsonObject
        assertEquals(emptyMap(), basic.getValue("metrics").jsonObject)
        assertTrue(basic.getValue("traces").jsonArray.isEmpty())
        val invalid = Json.parseToJsonElement(PalmReadingContract.normalize("""{"isValidPalm":false,"heartLine":"fake"}""")!!).jsonObject
        assertEquals("", invalid.getValue("heartLine").jsonPrimitive.content)
        val malformed = Json.parseToJsonElement(base).jsonObject.toMutableMap()
        malformed["metrics"] = Json.parseToJsonElement("""{"heart":{"clarity":12,"strength":90},"head":{"clarity":82.4,"strength":71,"length":"long"},"life":{"clarity":140},"mounts":{"clarity":"70"}}""")
        malformed["traces"] = Json.parseToJsonElement("""[{"id":"life","points":[[0.2,0.3],[0.3,0.4],[0.4,0.5]]},{"id":"life","points":[[0.2,0.3],[0.3,0.4],[0.4,0.5]]},{"id":"head","points":[[0,0],[2,0],[1,1]]},{"id":"heart","points":[[0,0],[0,0],[0,0]]}]""")
        val normalized = Json.parseToJsonElement(PalmReadingContract.normalize(JsonObject(malformed).toString())!!).jsonObject
        assertEquals(1, normalized.getValue("traces").jsonArray.size)
        assertEquals(Json.parseToJsonElement("""{"heart":{"clarity":12},"head":{"clarity":82,"strength":71,"length":"long"}}"""), normalized.getValue("metrics"))
        val cases = listOf(base, JsonObject(malformed).toString(), "{}", "null", """{"isValidPalm":false}""", base.replace("true", "\"true\""), base.replace("A visible curve.", "x".repeat(2801)))
        val fixtures = buildJsonArray { cases.forEach { raw -> add(buildJsonObject {
            put("input", Json.parseToJsonElement(raw)); put("output", PalmReadingContract.normalize(raw)?.let(Json::parseToJsonElement) ?: JsonNull)
        }) } }
        File("build/palm-fixtures").mkdirs()
        File("build/palm-fixtures/contract.json").writeText(fixtures.toString())
        File("build/palm-fixtures/reading.json").writeText(normalized.toString())
    }

    @Test fun paidAreaAccessMatchesAndroid() {
        for (area in listOf("heart", "head", "life", "mounts", "unknown", "")) for (pro in listOf(false, true)) {
            assertEquals(AndroidAccess.canRead(area, pro), PalmReadingAccess.canRead(area, pro))
        }
    }

    @Test fun retrogradeCopyAndPersonalHousesMatchAndroid() {
        val signs = listOf("Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo", "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces")
        for (event in CosmicEventsRepository.allEvents) {
            val reference = AndroidEvents.allEvents.first { it.id == event.id }
            val actual = RetrogradeGuide.forEvent(event)
            val expected = AndroidGuide.forEvent(reference)
            assertEquals(expected?.toString(), actual?.toString())
            if (actual != null && expected != null) {
                for (sun in signs) for (rising in signs + listOf(null)) {
                    assertEquals(AndroidGuide.forYou(expected, reference, sun, rising), RetrogradeGuide.forYou(actual, event, sun, rising))
                }
            }
        }
    }
}
