package com.orbitara.astrology.ui.explore

import androidx.compose.runtime.Immutable
import com.orbitara.astrology.data.LocalMoon
import com.orbitara.astrology.data.CosmicEventsRepository.CelestialEvent
import com.orbitara.astrology.data.CosmicEventsRepository.EventType
import com.orbitara.astrology.data.LocalMoonSky
import com.orbitara.astrology.data.LocalNatalChart
import com.orbitara.astrology.data.PlanetPosition
import com.orbitara.astrology.data.PlanetaryTransitEngine
import com.orbitara.astrology.data.SkyHorizon
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/*
 * Explore's clock. Everything that moves on the page moves because the real sky over the
 * reader moved: the minute changed, the horizon turned, the Moon rose. Nothing is animated
 * for its own sake.
 */

@Immutable
internal data class LiveSky(
    val clock: ZonedDateTime,
    val planets: List<PlanetPosition>,
    val horizonLabel: String?,
    /** Western longitude on the eastern horizon of the reference city. */
    val ascendant: Double?,
    val upNow: Set<String>,
    val moon: LocalMoonSky?,
) {
    val now: LocalDateTime get() = clock.toLocalDateTime()
}

internal fun sampleLiveSky(clock: ZonedDateTime, horizon: SkyHorizon?): LiveSky {
    val instant = clock.toInstant().truncatedTo(ChronoUnit.MINUTES)
    val minute = instant.atZone(clock.zone)
    val utc = instant.atOffset(ZoneOffset.UTC)
    val latitude = horizon?.latitude ?: 0.0
    val longitude = horizon?.longitude ?: 0.0
    // UTC keeps the cast on the same instant during a repeated local hour. The public
    // longitudes come from the same cast that supplies the mean North and South Nodes.
    val chart = LocalNatalChart.cast(utc.toLocalDate(), utc.toLocalTime().toString(), ZoneOffset.UTC, latitude, longitude)
    val bodies = chart?.planets.orEmpty()
    val planets = bodies.filterNot { it.name == "Ascendant" }
    val moon = runCatching { LocalMoon.at(latitude, longitude, minute.zone, instant, horizon?.label.orEmpty()) }.getOrNull()
    if (horizon == null) return LiveSky(minute, planets, null, null, emptySet(), moon)

    val jd = PlanetaryTransitEngine.julianDay(instant.toEpochMilli())
    val ayanamsa = PlanetaryTransitEngine.ayanamsaAt(jd)
    val ascendant = bodies.firstOrNull { it.name == "Ascendant" }?.let { norm(it.longitude + ayanamsa) }
    val up = buildSet {
        if (moon?.isUpNow == true) add("moon")
        // The Moon uses its true altitude. Keep a margin for bodies placed on the ecliptic.
        for (body in planets) {
            val name = body.name.lowercase()
            if (name == "moon" || name !in CLASSICAL_SKY_BODIES) continue
            val altitude = altitudeDeg(norm(body.longitude + ayanamsa), jd, latitude, longitude)
            if (altitude > if (name == "sun") 0.0 else 8.0) add(name)
        }
    }
    return LiveSky(minute, planets, horizon.label, ascendant, up, moon)
}

/** The bodies you can see with your own eyes. */
internal val CLASSICAL_SKY_BODIES = setOf("sun", "moon", "mercury", "venus", "mars", "jupiter", "saturn")

private fun norm(d: Double) = ((d % 360.0) + 360.0) % 360.0

/**
 * Altitude of a point on the ecliptic (latitude taken as zero, close enough for "is it up")
 * for an observer, from local sidereal time: the standard ecliptic → equatorial → horizon
 * conversion.
 */
private fun altitudeDeg(lambdaDeg: Double, jd: Double, latDeg: Double, lonEastDeg: Double): Double {
    val eps = Math.toRadians(PlanetaryTransitEngine.meanObliquityDeg(jd))
    val lam = Math.toRadians(lambdaDeg)
    val ra = atan2(sin(lam) * cos(eps), cos(lam))
    val dec = asin(sin(eps) * sin(lam))
    val lst = Math.toRadians(norm(PlanetaryTransitEngine.gmstDeg(jd) + lonEastDeg))
    val h = lst - ra
    val phi = Math.toRadians(latDeg)
    return Math.toDegrees(asin(sin(phi) * sin(dec) + cos(phi) * cos(dec) * cos(h)))
}

/** "This morning · 9:12 AM", in the reader's own clock format. */
internal fun momentLabel(now: LocalDateTime): String {
    val part = when (now.hour) {
        in 5..11 -> "This morning"
        in 12..16 -> "This afternoon"
        in 17..20 -> "This evening"
        else -> "Tonight"
    }
    return part + " · " + now.toLocalTime().format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
}

internal fun clock(t: LocalTime): String = t.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))

/** "Up now: Moon, Venus and Jupiter" — the planets the reader could go outside and find. */
internal fun upNowLine(up: Set<String>): String? {
    val order = listOf("sun", "moon", "mercury", "venus", "mars", "jupiter", "saturn")
    val names = order.filter { it in up }.map { WesternSky.displayName(it) }
    return when (names.size) {
        0 -> null
        1 -> "Up now: ${names[0]}"
        else -> "Up now: " + names.dropLast(1).joinToString(", ") + " and " + names.last()
    }
}

/** "64% lit, waxing · rises 9:41 PM", or whatever is true of the Moon right now. */
internal fun moonLine(m: LocalMoonSky, now: LocalTime): String {
    val lit = "${m.illuminatedPercent}% lit, " + if (m.isWaxing) "waxing" else "waning"
    if (m.placeLabel.isBlank()) return lit
    val upcomingSet = m.moonset?.takeIf { it > now }
    val upcomingRise = m.moonrise?.takeIf { it > now }
    val when_ = when {
        m.isUpNow && upcomingSet != null -> "sets ${clock(upcomingSet)}"
        m.isUpNow -> "up now"
        upcomingRise != null -> "rises ${clock(upcomingRise)}"
        else -> "below the horizon"
    }
    return "$lit · $when_"
}

/** The catalog also stores coarse search samples. Only use timed sources for a countdown. */
internal fun preciseEventTime(event: CelestialEvent): Instant? = when (event.type) {
    EventType.FULL_MOON, EventType.SUPERMOON, EventType.LUNAR_ECLIPSE, EventType.SOLAR_ECLIPSE, EventType.EQUINOX ->
        event.startEpochMs?.let(Instant::ofEpochMilli)
    else -> null
}

internal fun liveWhen(event: CelestialEvent, now: ZonedDateTime): String {
    val peak = preciseEventTime(event)
    if (peak != null) {
        val remaining = Duration.between(now.toInstant(), peak)
        if (remaining.isZero) return "now"
        if (!remaining.isNegative && remaining < Duration.ofHours(48)) {
            val minutes = remaining.toMinutes()
            val hours = minutes / 60
            return when {
                minutes == 0L -> "in less than a minute"
                hours == 0L -> "in $minutes min"
                else -> "in $hours h ${minutes % 60} min"
            }
        }
        if (peak.atZone(now.zone).toLocalDate() == now.toLocalDate()) return "earlier today"
    }
    return eventWhen(event, now.toLocalDate(), now.zone).replaceFirstChar { it.lowercase() }
}
