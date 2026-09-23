package com.orbitara.astrology.ui.explore

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import com.orbitara.astrology.data.GeoCoordinates
import com.orbitara.astrology.data.LocalMoon
import com.orbitara.astrology.data.LocalMoonSky
import com.orbitara.astrology.data.ObserverLocation
import com.orbitara.astrology.data.PlanetPosition
import com.orbitara.astrology.data.PlanetaryTransitEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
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
    val now: LocalDateTime,
    /** Western longitude on the eastern horizon right now; null until the location is known. */
    val ascendant: Double?,
    /** Planets above this reader's horizon at this minute, by lower-case name. */
    val upNow: Set<String>,
    val moon: LocalMoonSky?,
)

/** A value that changes on the minute, exactly, so clocks and countdowns never drift. */
@Composable
internal fun rememberMinute(): LocalDateTime {
    val t by produceState(LocalDateTime.now().withSecond(0).withNano(0)) {
        while (true) {
            delay(60_000L - System.currentTimeMillis() % 60_000L + 50L)
            value = LocalDateTime.now().withSecond(0).withNano(0)
        }
    }
    return t
}

@Composable
internal fun rememberLiveSky(fallbackPlace: String, planets: List<PlanetPosition>?): LiveSky {
    val now = rememberMinute()
    val place by produceState<GeoCoordinates?>(null, fallbackPlace) {
        value = runCatching { ObserverLocation.current(fallbackPlace) }.getOrNull()
    }
    // The Moon's rise, set and phase change slowly: every ten minutes is plenty.
    val tenMinute = now.minute / 10
    val moon by produceState<LocalMoonSky?>(null, place, now.hour, tenMinute) {
        val p = place ?: return@produceState
        value = withContext(Dispatchers.Default) { runCatching { LocalMoon.at(p.latitude, p.longitude) }.getOrNull() }
    }
    return remember(now, place, planets, moon) {
        val p = place
        if (p == null) {
            LiveSky(now, null, emptySet(), moon)
        } else {
            val jd = PlanetaryTransitEngine.julianDay()
            val asc = runCatching {
                val sidereal = PlanetaryTransitEngine.ascendantSiderealDeg(jd, p.latitude, p.longitude)
                norm(sidereal + ayanamsa(jd))
            }.getOrNull()
            // "Up now" is a promise the reader can check by stepping outside, so it is only
            // made when it is certainly true. Planets are placed on the ecliptic (latitude 0),
            // which is within a few degrees of their real position; requiring 8° of altitude
            // gave zero false claims against PyEphem over 400 days in New York, London, Sydney
            // and Los Angeles. The Sun sits on the ecliptic exactly. The Moon, which strays
            // up to 5° from it, uses its own computed altitude.
            val up = planets.orEmpty()
                .filter { it.name.lowercase() in VISIBLE && it.name.lowercase() != "moon" }
                .mapNotNull { body -> WesternSky.tropical(body)?.let { body.name.lowercase() to it } }
                .filter { (name, lon) ->
                    altitudeDeg(lon, jd, p.latitude, p.longitude) > if (name == "sun") 0.0 else 8.0
                }
                .map { it.first }
                .toSet() + if (moon?.isUpNow == true) setOf("moon") else emptySet()
            LiveSky(now, asc, up, moon)
        }
    }
}

/** The bodies you can see with your own eyes. */
private val VISIBLE = setOf("sun", "moon", "mercury", "venus", "mars", "jupiter", "saturn")

private fun ayanamsa(jd: Double) = 23.85306 + 0.0139552 * ((jd - 2_451_545.0) / 365.25)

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
internal fun upNowLine(up: Set<String>): String {
    val order = listOf("sun", "moon", "mercury", "venus", "mars", "jupiter", "saturn")
    val names = order.filter { it in up }.map { WesternSky.displayName(it) }
    return when (names.size) {
        0 -> "No planets above your horizon right now"
        1 -> "Up now: ${names[0]}"
        else -> "Up now: " + names.dropLast(1).joinToString(", ") + " and " + names.last()
    }
}

/** "64% lit, waxing · rises 9:41 PM", or whatever is true of the Moon right now. */
internal fun moonLine(m: LocalMoonSky): String {
    val lit = "${m.illuminatedPercent}% lit, " + if (m.isWaxing) "waxing" else "waning"
    val when_ = when {
        m.isUpNow && m.moonset != null -> "sets ${clock(m.moonset)}"
        m.isUpNow -> "up now"
        m.moonrise != null -> "rises ${clock(m.moonrise)}"
        else -> "below the horizon"
    }
    return "$lit · $when_"
}

/** Countdown for anything under two days away; the plain phrase otherwise. */
internal fun liveWhen(event: com.orbitara.astrology.data.CosmicEventsRepository.CelestialEvent, now: LocalDateTime): String {
    if (event.isActive) return "happening now"
    val start = event.date.atStartOfDay()
    val minutes = java.time.Duration.between(now, start).toMinutes()
    return if (minutes in 1 until 48 * 60) {
        val h = minutes / 60
        val m = minutes % 60
        if (h > 0) "in $h h $m min" else "in $m min"
    } else {
        eventWhen(event).replaceFirstChar { it.lowercase() }
    }
}
