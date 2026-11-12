package com.orbitara.astrology.data

import java.io.File
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import kotlin.test.*

class NatalCachePolicyTest {
    private val json = Json { encodeDefaults = true }
    private val input = buildJsonObject {
        put("name", "Mira Example"); put("year", "1994"); put("month", 5); put("day", 14)
        put("time", "08:45"); put("zone", "Asia/Kolkata"); put("latitude", 28.6); put("longitude", 77.2)
    }
    private fun change(key: String, value: JsonElement) = JsonObject(input.toMutableMap().apply { put(key, value) })
    private fun chart(value: JsonObject = input): NatalExplorerSnapshot = NatalExplorer.chart(
        value["name"]!!.jsonPrimitive.content, value["year"]!!.jsonPrimitive.int,
        value["month"]!!.jsonPrimitive.int, value["day"]!!.jsonPrimitive.int,
        value["time"]!!.jsonPrimitive.contentOrNull, value["zone"]?.jsonPrimitive?.contentOrNull,
        value["latitude"]?.jsonPrimitive?.doubleOrNull, value["longitude"]?.jsonPrimitive?.doubleOrNull)!!
    private fun accepts(value: JsonObject, snapshot: NatalExplorerSnapshot) = NatalCachePolicy.reusable(value.toString(), json.encodeToString(snapshot))

    @Test fun identityIncludesEverySnapshotInputAndEngineRevision() {
        val key = NatalCachePolicy.identityJson(input.toString(), "core-one")!!
        for ((field, value) in listOf("name" to JsonPrimitive("Other"), "year" to JsonPrimitive("1995"),
            "month" to JsonPrimitive(6), "day" to JsonPrimitive(15), "time" to JsonPrimitive("08:46"),
            "zone" to JsonPrimitive("UTC"), "latitude" to JsonPrimitive(0), "longitude" to JsonPrimitive(0))) {
            assertNotEquals(key, NatalCachePolicy.identityJson(change(field, value).toString(), "core-one"), field)
        }
        assertNotEquals(key, NatalCachePolicy.identityJson(input.toString(), "core-two"))
        assertEquals(key, NatalCachePolicy.identityJson(change("time", JsonPrimitive("8:45 AM")).toString(), "core-one"))
        assertNull(NatalCachePolicy.identityJson(input.toString(), ""))
        assertNull(NatalCachePolicy.identityJson(change("month", JsonPrimitive(13)).toString(), "core-one"))
        assertNull(NatalCachePolicy.identityJson(change("year", JsonPrimitive("0")).toString(), "core-one"))
        assertNull(NatalCachePolicy.identityJson("{}", "core-one"))
    }

    @Test fun missingInputChartsAreReusableOnlyWithHonestKnownPositions() {
        val cases = listOf(input, change("time", JsonPrimitive("unknown")), change("zone", JsonNull),
            change("zone", JsonPrimitive("bad/zone")), change("latitude", JsonNull), change("longitude", JsonPrimitive(181)),
            JsonObject(input.toMutableMap().apply { put("latitude", JsonPrimitive(0)); put("longitude", JsonPrimitive(0)) }))
        val output = buildJsonArray {
            for (value in cases) {
                val snapshot = chart(value)
                assertTrue(accepts(value, snapshot), value.toString())
                // Native JSONEncoder omits nil optional fields, including nested ones.
                fun withoutNulls(v: JsonElement): JsonElement = when (v) {
                    is JsonObject -> JsonObject(v.filterValues { it != JsonNull }.mapValues { withoutNulls(it.value) })
                    is JsonArray -> JsonArray(v.map { withoutNulls(it) })
                    else -> v
                }
                val native = withoutNulls(json.encodeToJsonElement(snapshot))
                val nativeInput = withoutNulls(value)
                assertTrue(NatalCachePolicy.reusable(nativeInput.toString(), native.toString()))
                add(buildJsonObject { put("input", value); put("snapshot", json.encodeToJsonElement(snapshot)) })
            }
        }
        File("build/chart-cache-fixtures").mkdirs()
        File("build/chart-cache-fixtures/cases.json").writeText(output.toString())
    }

    @Test fun malformedOrPlaceholderSnapshotsAreNeverReused() {
        val snapshot = chart()
        val calculation = assertNotNull(snapshot.calculation)
        assertTrue(accepts(input, snapshot.copy(calculation = null)), "Older snapshots have no provenance")
        assertFalse(accepts(input, snapshot.copy(calculation = calculation.copy(referenceFrame = "sidereal_lahiri"))))
        assertFalse(accepts(input, snapshot.copy(calculation = calculation.copy(calculatedAtMs = -1))))
        assertFalse(accepts(input, snapshot.copy(calculation = calculation.copy(engineVersion = "older-engine"))))
        assertFalse(accepts(input, snapshot.copy(calculation = ChartCalculation.ephemeris())))
        assertFalse(accepts(input, snapshot.copy(planets = emptyList())))
        assertFalse(accepts(input, snapshot.copy(planets = snapshot.planets + snapshot.planets.first())))
        assertFalse(accepts(input, snapshot.copy(planets = snapshot.planets.map { it.copy(longitude = 0.0, sign = "Aries") })))
        assertFalse(accepts(input, snapshot.copy(planets = snapshot.planets.map { it.copy(longitude = 360.0) })))
        assertFalse(accepts(input, snapshot.copy(planets = snapshot.planets.map { it.copy(sign = "invalid") })))
        assertFalse(accepts(input, snapshot.copy(houses = snapshot.houses.dropLast(1))))
        assertFalse(accepts(input, snapshot.copy(ascendant = null)))
        assertFalse(accepts(input, snapshot.copy(hasHouses = false)))
        assertFalse(accepts(input, snapshot.copy(timeUnknown = true)))
        assertFalse(accepts(input, snapshot.copy(introduction = emptyList())))
        assertFalse(accepts(input, snapshot.copy(story = null)))
        assertFalse(accepts(change("name", JsonPrimitive("Different Reader")), snapshot))
        assertFalse(NatalCachePolicy.reusable(input.toString(), "{}"))
    }
}
