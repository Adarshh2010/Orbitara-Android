package com.orbitara.astrology.data

import kotlinx.serialization.Serializable

// The chart types, shared with the iPhone app. On Android these still sit in KundliData.kt beside
// the Firestore cache; this is the platform-free half of that file.

/**
 * Represents a single planet's position in the natal chart.
 */
@Serializable
data class PlanetPosition(
    var id: Int = 0,
    var name: String = "",
    var longitude: Double = 0.0,
    var isRetrograde: Boolean = false,
    var rasiName: String = "",
    var rasiLord: String = "",
    var nakshatraName: String = "",
    var nakshatraLord: String = "",
    var degree: String = "",
    var house: Int = 0
)

/**
 * This body's position within its sign, in the notation an ephemeris prints — `12° 47'` —
 * or null when there is no real position to state.
 *
 * ## Why this returns null instead of a number
 *
 * [PlanetPosition] is used for two very different things. Filled from the ephemeris it
 * carries a true sidereal [PlanetPosition.longitude]; but `PreGeneratedContent.weatherPlanets`
 * also emits it as an offline placeholder, and those instances have `longitude = 0.0`, a
 * [PlanetPosition.degree] holding an English phrase rather than a number ("daily focus"), and
 * every planet stamped with the *user's own sun sign* — five bodies in one sign, which cannot
 * happen. Formatting those would print "0° 00' Aries" for the Sun, Moon, Mars, Mercury and
 * Venus simultaneously: a fabricated reading that looks exactly as authoritative as a real one.
 *
 * So a longitude of exactly 0.0 is treated as absent rather than as 0° Aries. The precision
 * loss is theoretical — a body is at 0.0000° for an instant that no fetch will land on — and
 * the alternative is inventing coordinates, which is the one thing this app must not do.
 * Callers show the sign alone when this is null.
 *
 * Degrees-and-minutes rather than a decimal because that is how every panchang and ephemeris
 * a reader might check against prints it, which is what makes the comparison possible at all.
 */
val PlanetPosition.withinSignDegreeLabel: String?
    get() {
        if (longitude == 0.0 || !longitude.isFinite()) return null
        val normalized = ((longitude % 360.0) + 360.0) % 360.0
        val withinSign = normalized % 30.0
        val degrees = kotlin.math.floor(withinSign).toInt()
        val minutes = kotlin.math.floor((withinSign - degrees) * 60.0).toInt().coerceIn(0, 59)
        return "$degrees\u00B0 ${minutes.toString().padStart(2, '0')}'"
    }

/**
 * The full natal chart data for the user.
 */
@Serializable
data class NatalChartData(
    var planets: List<PlanetPosition> = emptyList(),
    var moonSign: String = "",
    var ascendant: String = "",
    var sunSign: String = "",
    /**
     * The birth details this chart was cast from, per [birthFingerprintOf].
     *
     * Without it the cache had no way to know it was stale. The cached chart was returned
     * whenever it had any planets in it, so a user who corrected their birth time — which
     * `BirthDetailsEditorDialog` exists to let them do, and which is the single input the
     * ascendant and all twelve houses depend on — kept being shown the chart cast from the
     * wrong time, on every device, permanently. Empty on documents written before this
     * field existed, which reads as a mismatch and re-casts once.
     */
    var birthFingerprint: String = "",
    var calculation: ChartCalculation? = null,
) {
    fun getPlanet(name: String): PlanetPosition? =
        planets.firstOrNull { it.name.equals(name, ignoreCase = true) }

    fun getSummary(): String {
        val lines = mutableListOf<String>()
        lines.add("☉ Sun Sign: $sunSign")
        lines.add("☽ Moon Sign: $moonSign")
        lines.add("↑ Ascendant: $ascendant")
        planets.forEach { p ->
            val retro = if (p.isRetrograde) " ℞" else ""
            // The house clause is dropped when the house is unknown (0). This summary is fed to
            // the model as chart context, so "(House 0)" would be worse than an omission — the
            // model would read it as a real placement and interpret a house that does not exist.
            val housePart = if (p.house in 1..12) " (House ${p.house})" else ""
            lines.add("${getPlanetSymbol(p.name)} ${p.name} in ${p.rasiName}$housePart$retro")
        }
        return lines.joinToString("\n")
    }
}

/**
 * Entries in [NatalChartData.planets] that are chart angles rather than bodies.
 *
 * The ephemeris returns the Ascendant — and, depending on the endpoint, the Midheaven —
 * inside the same array as the planets. Every renderer that iterated the array without
 * filtering plotted the ascendant twice: once as a body on the orbit ring with an arrow for
 * a glyph, and once as the angle marker it actually is.
 */
val CHART_ANGLE_NAMES = setOf(
    "ascendant", "descendant", "midheaven", "mc", "imum coeli", "ic",
)

/** The bodies that belong on a chart. Angles are the reference points, not planets. */
fun NatalChartData.plottableBodies(): List<PlanetPosition> =
    planets.filterNot { it.name.trim().lowercase() in CHART_ANGLE_NAMES }

/**
 * Sidereal longitude of the ascendant, or null when the chart does not establish one.
 *
 * The ascendant body's own longitude is the precise value and the one to prefer. Failing
 * that, 0° of the ascendant *sign* orients a wheel correctly to within one sign, which is
 * what the sign-only chart data can supply. Null rather than 0.0 for the remaining case:
 * 0.0 is a real longitude — 0° Aries — and returning it silently rotates the entire chart
 * to an ascendant nobody has.
 */
fun NatalChartData.ascendantLongitudeOrNull(): Double? {
    planets.firstOrNull { it.name.equals("Ascendant", ignoreCase = true) }
        ?.longitude
        ?.takeIf { it != 0.0 }
        ?.let { return it.mod(360.0) }
    return KundaliChartLayout.ascendantRashi(this)?.let { (it - 1) * 30.0 }
}

fun getPlanetSymbol(name: String): String = when (name.lowercase()) {
    "sun" -> "☉"
    "moon" -> "☽"
    "mars" -> "♂"
    "mercury" -> "☿"
    "jupiter" -> "♃"
    "venus" -> "♀"
    "saturn" -> "♄"
    "rahu" -> "☊"
    "ketu" -> "☋"
    "uranus" -> "⛢"
    "neptune" -> "♆"
    "pluto" -> "♇"
    "ascendant" -> "↑"
    else -> "•"
}

fun getPlanetColor(name: String): Long = when (name.lowercase()) {
    "sun" -> 0xFFD4AF37       // Radiant Champagne Gold
    "moon" -> 0xFFE8E8FA      // Silver Moonbeam Pearl
    "mars" -> 0xFFC85A42      // Warm Rust Terracotta
    "mercury" -> 0xFF5E949C   // Oceanic Slate Teal
    "jupiter" -> 0xFFDCA85E   // Warm Solar Amber
    "venus" -> 0xFFE8BCA0     // Soft Rose Ivory
    "saturn" -> 0xFFC8A96E    // Antique Brass Champagne
    "rahu" -> 0xFF8E7CA6      // Ethereal Titanium Amethyst
    "ketu" -> 0xFFA6886A      // Muted Ochre Bronze
    "uranus" -> 0xFF68A6B8    // Muted Aquamarine Ice
    "neptune" -> 0xFF4A6EA8   // Deep Azure Cobalt
    "pluto" -> 0xFF8A6882     // Deep Plum Slate
    "ascendant" -> 0xFFF5EFE6 // Luminous Ivory White
    else -> 0xFFC8A96E
}
