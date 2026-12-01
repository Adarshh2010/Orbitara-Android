package com.orbitara.astrology.data

import com.orbitara.astrology.data.reports.NatalSigns
import java.time.LocalDate
import java.util.Locale

/** Calculated inputs only. A reference chart cannot support moment-specific facts. */
internal fun askNatalChartFacts(
    chart: NatalChartData,
    birthDate: LocalDate,
    dateOnly: Boolean,
): String {
    val bodies = chart.plottableBodies().filterNot { dateOnly && it.name.equals("Moon", ignoreCase = true) }
    val rising = if (dateOnly || !chart.hasReaderHouses()) null else KundaliChartLayout.ascendantRashi(chart)
    val western = chart.westernView(birthDate)
    val westernHouses = rising != null && western.hasReaderHouses()

    return buildString {
        appendLine(if (dateOnly) {
            "Natal reference: Vedic (sidereal Lahiri), calculated for the birth date only. Signs near boundaries may vary. Moon, degrees, houses, aspects and dasha unavailable."
        } else "Verified Natal Chart: Vedic (sidereal, Lahiri):")

        if (rising != null) {
            val risingDegree = chart.getPlanet("Ascendant")?.withinSignDegreeLabel?.let { " $it" }.orEmpty()
            appendLine("Ascendant: ${KundaliChartLayout.signLabel(rising)}$risingDegree")
        }
        for (body in bodies) {
            val sign = NatalSigns.signOf(body) ?: continue
            append("${body.name}: $sign")
            if (!dateOnly) {
                body.withinSignDegreeLabel?.let { append(" $it") }
                if (body.longitude.isFinite() && body.longitude != 0.0) {
                    val nakshatra = body.nakshatraName.ifBlank { VimshottariDasha.nakshatraName(body.longitude) }
                    val lord = body.nakshatraLord.ifBlank { VimshottariDasha.nakshatraLord(body.longitude) }
                    append(", $nakshatra (lord $lord)")
                }
            }
            if (rising != null && body.house in 1..12) append(", house ${body.house}")
            if (body.isRetrograde) append(", retrograde")
            appendLine()
        }
        if (rising != null) {
            appendLine("Vedic whole-sign house signs and traditional rulers:")
            appendLine((1..12).joinToString("; ") { house ->
                val sign = KundaliChartLayout.signInHouse(rising, house)
                "$house ${KundaliChartLayout.signLabel(sign)} — ${LocalNatalChart.signRuler(sign)}"
            })
        }

        val westernBodies = bodies.mapNotNull { body ->
            val placement = western.getPlanet(body.name) ?: return@mapNotNull null
            if (placement.longitude == 0.0 || !placement.longitude.isFinite()) return@mapNotNull null
            val degree = if (dateOnly) "" else placement.withinSignDegreeLabel?.let { " $it" }.orEmpty()
            val house = if (westernHouses && placement.house in 1..12) " (house ${placement.house})" else ""
            "${placement.name} ${placement.rasiName}$degree$house"
        }
        if (westernBodies.isNotEmpty()) {
            append(if (dateOnly) "Western birth-date reference (tropical): " else "Western natal placements (tropical): ")
            append(westernBodies.joinToString("; "))
            if (westernHouses) {
                append("; Rising ${western.ascendant}")
                western.getPlanet("Ascendant")?.withinSignDegreeLabel?.let { append(" $it") }
            }
            appendLine()
        }
        if (!dateOnly) {
            val positionedBodies = bodies.filter { it.longitude.isFinite() && it.longitude in 0.0..<360.0 && it.longitude != 0.0 }
            val aspects = AspectEngine.calculateAspects(positionedBodies).filterNot {
                setOf(it.planet1.name.lowercase(), it.planet2.name.lowercase()) == setOf("rahu", "ketu")
            }
            if (aspects.isNotEmpty()) {
                appendLine("Calculated natal angular aspects (conjunction, sextile, square, trine or opposition):")
                appendLine(aspects.joinToString("; ") {
                    "${it.planet1.name} ${it.type.label.lowercase(Locale.ROOT)} ${it.planet2.name} (${String.format(Locale.US, "%.1f", it.orb)}° orb)"
                })
            }
        }
    }.trimEnd()
}
