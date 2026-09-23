package com.orbitara.astrology.data.reports

import com.orbitara.astrology.data.CompatibilityEngine
import com.orbitara.astrology.data.PlanetaryTransitEngine
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.max

/**
 * The facts of the compatibility report: the free screen's score on the two Western Sun signs,
 * the elements across both charts, and the strongest contacts between them.
 *
 * Pure and deterministic. A Moon whose sign is uncertain (no birth time, and it changed sign
 * that day) is left out of every count and every contact.
 */
object CompatibilityFactsBuilder {

    private val ASPECTS: List<Pair<Double, String>> = listOf(
        0.0 to "conjunct",
        60.0 to "sextile",
        90.0 to "square",
        120.0 to "trine",
        180.0 to "opposite",
    )

    private const val MAX_ASPECTS = 12

    /** How much a body counts when ranking contacts. */
    private val WEIGHT = mapOf(
        "Sun" to 3.0, "Moon" to 3.0, "Venus" to 2.5, "Mars" to 2.5,
        "Mercury" to 1.5, "Jupiter" to 1.5, "Saturn" to 2.0,
    )

    /** Fastest first, for the fallback theme. */
    private val SPEED_ORDER = listOf("Moon", "Mercury", "Venus", "Sun", "Mars", "Jupiter", "Saturn")

    private fun orbFor(body: String): Double = when (body) {
        "Sun", "Moon" -> 8.0
        "Jupiter", "Saturn" -> 5.0
        else -> 6.0
    }

    /** The bodies of [chart] that may be used: all seven, less an uncertain Moon. */
    private fun usable(chart: WesternChart): List<WesternPlacement> =
        WesternCharts.BODIES.mapNotNull { body ->
            if (body == "Moon" && !chart.moonCertain) null else chart.placements[body]
        }

    internal fun toneFor(a: String, b: String, aspect: String): Tone = when (aspect) {
        "trine", "sextile" -> Tone.GOOD
        "square", "opposite" -> Tone.CARE
        else -> {
            val pair = setOf(a, b)
            when {
                "Saturn" in pair -> Tone.CARE
                "Mars" in pair && "Venus" !in pair -> Tone.CARE
                else -> Tone.GOOD
            }
        }
    }

    internal fun themeFor(a: String, b: String, aspect: String): String {
        val pair = setOf(a, b)
        return when {
            pair == setOf("Venus", "Mars") -> "attraction"
            a == "Mars" && b == "Mars" -> "attraction"
            a == "Venus" && b == "Venus" && aspect == "conjunct" -> "attraction"
            "Moon" in pair -> "feelings"
            "Mercury" in pair -> "talking"
            "Venus" in pair && ("Sun" in pair || "Moon" in pair) -> "love"
            aspect == "square" || aspect == "opposite" -> "friction"
            "Saturn" in pair || "Jupiter" in pair -> "long run"
            else -> {
                val faster = SPEED_ORDER.firstOrNull { it in pair } ?: a
                when (faster) {
                    "Moon" -> "feelings"
                    "Mercury" -> "talking"
                    "Mars" -> "attraction"
                    "Jupiter", "Saturn" -> "long run"
                    else -> "love"
                }
            }
        }
    }

    private data class Ranked(val aspect: CrossAspect, val strength: Double)

    fun build(user: WesternChart, partner: WesternChart, locale: String): CompatFacts {
        val reading = CompatibilityEngine.read(
            userSign = user.sun.sign,
            partnerSign = partner.sun.sign,
            userDay = user.birthDate.dayOfMonth,
            userMonth = user.birthDate.monthValue,
            partnerDay = partner.birthDate.dayOfMonth,
            partnerMonth = partner.birthDate.monthValue,
        )

        val elements = linkedMapOf("Fire" to 0, "Earth" to 0, "Air" to 0, "Water" to 0)
        for (p in usable(user) + usable(partner)) {
            val e = WesternCharts.elementOf(p.sign)
            elements[e] = (elements[e] ?: 0) + 1
        }

        val ranked = mutableListOf<Ranked>()
        for (u in usable(user)) {
            for (p in usable(partner)) {
                val sep = PlanetaryTransitEngine.angularSeparation(u.longitude, p.longitude)
                val allowed = max(orbFor(u.body), orbFor(p.body))
                val best = ASPECTS
                    .map { (angle, name) -> name to abs(sep - angle) }
                    .filter { it.second <= allowed }
                    .minByOrNull { it.second }
                    ?: continue
                val (name, orb) = best
                val strength = ((WEIGHT[u.body] ?: 1.0) + (WEIGHT[p.body] ?: 1.0)) / (orb + 0.5)
                ranked += Ranked(
                    CrossAspect(
                        userBody = u.body,
                        partnerBody = p.body,
                        aspect = name,
                        orb = Math.round(orb * 10.0) / 10.0,
                        tone = toneFor(u.body, p.body, name),
                        theme = themeFor(u.body, p.body, name),
                    ),
                    strength,
                )
            }
        }
        val aspects = ranked
            .sortedWith(
                compareByDescending<Ranked> { it.strength }
                    .thenBy { it.aspect.userBody }
                    .thenBy { it.aspect.partnerBody }
            )
            .take(MAX_ASPECTS)
            .map { it.aspect }

        return CompatFacts(
            locale = locale,
            user = user,
            partner = partner,
            score = reading.overall,
            verdict = reading.verdict,
            sunAspect = reading.aspect.lowercase(),
            elements = elements,
            aspects = aspects,
        )
    }
}

// ── JSON (the compatibility facts block of POST /report-writing) ─────────────────

private fun WesternChart.compatPersonJson(): JSONObject {
    fun body(name: String): Any = placements[name]?.sign ?: JSONObject.NULL
    return JSONObject()
        .put("name", name)
        .put("birthDate", birthDate.toString())
        .put("sun", sun.sign)
        .put("moon", if (moonCertain) body("Moon") else JSONObject.NULL)
        .put("mercury", body("Mercury"))
        .put("venus", body("Venus"))
        .put("mars", body("Mars"))
        .put("jupiter", body("Jupiter"))
        .put("saturn", body("Saturn"))
}

fun CompatFacts.toJson(): JSONObject {
    val elementsJson = JSONObject()
    for (key in listOf("Fire", "Earth", "Air", "Water")) {
        elementsJson.put(key, elements[key] ?: 0)
    }
    val aspectsJson = JSONArray()
    for (a in aspects) {
        aspectsJson.put(
            JSONObject()
                .put("user", a.userBody)
                .put("partner", a.partnerBody)
                .put("aspect", a.aspect)
                .put("orb", a.orb)
                .put("tone", a.tone.jsonName())
                .put("theme", a.theme)
        )
    }
    return JSONObject()
        .put("locale", locale)
        .put("user", user.compatPersonJson())
        .put("partner", partner.compatPersonJson())
        .put("score", score)
        .put("verdict", verdict)
        .put("sunAspect", sunAspect)
        .put("elements", elementsJson)
        .put("aspects", aspectsJson)
}
