package com.orbitara.astrology.ios

import com.orbitara.astrology.data.LocalMoon
import com.orbitara.astrology.data.LocalMoonSky
import com.orbitara.astrology.data.PlanetaryTransitEngine
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

/**
 * The engine, shaped for Swift.
 *
 * Kotlin default arguments and kotlinx-datetime types do not cross into Swift cleanly, so these
 * take epoch milliseconds and IANA zone ids (`TimeZone.current.identifier` on the Swift side) and
 * return the same engine objects the Android app works with.
 */
object Sky {

    /** Every planet's sidereal position at [epochMs]. */
    fun positions(epochMs: Long): List<PlanetaryTransitEngine.LivePlanet> =
        PlanetaryTransitEngine.currentPositions(PlanetaryTransitEngine.julianDay(epochMs))

    /** The Moon as seen from [latitude], [longitude] in [zoneId] at [epochMs]. */
    fun moon(latitude: Double, longitude: Double, zoneId: String, epochMs: Long, placeLabel: String): LocalMoonSky =
        LocalMoon.at(latitude, longitude, TimeZone.of(zoneId), Instant.fromEpochMilliseconds(epochMs), placeLabel)

    /** The phase name every surface uses, from the true elongation at [epochMs]. */
    fun moonPhaseName(epochMs: Long): String =
        PlanetaryTransitEngine.moonPhaseName(PlanetaryTransitEngine.julianDay(epochMs))
}
