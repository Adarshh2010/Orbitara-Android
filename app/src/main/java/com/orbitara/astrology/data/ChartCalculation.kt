package com.orbitara.astrology.data

import kotlinx.serialization.Serializable

/** Origin survives caching: a saved service chart must never become a local calculation. */
@Serializable
data class ChartCalculation(
    val origin: String = "unknown",
    val calculatedAtMs: Long = 0,
    val referenceFrame: String = "sidereal_lahiri",
    val engineVersion: String = "",
    // The resolved inputs of this cast, retained with its provenance for the calculation story.
    val birthJulianDay: Double? = null,
    val birthUtcOffset: String? = null,
    val birthLatitude: Double? = null,
    val birthLongitude: Double? = null,
    val usedNoonReference: Boolean? = null,
    val birthZoneId: String? = null,
) {
    fun isReusable(): Boolean = origin != "local" || engineVersion == LOCAL_ENGINE_VERSION
    val sourceLabel: String get() = when (origin) {
        "local" -> "Mathematical calculation"
        "ephemeris" -> "Ephemeris calculation"
        else -> "Saved chart"
    }

    companion object {
        const val LOCAL_ENGINE_VERSION = "kepler-meeus-2"
        fun local(now: Long = System.currentTimeMillis()) =
            ChartCalculation("local", now, engineVersion = LOCAL_ENGINE_VERSION)
        fun ephemeris(now: Long = System.currentTimeMillis()) =
            ChartCalculation("ephemeris", now, engineVersion = "ephemeris-service")
    }
}
