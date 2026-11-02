package com.orbitara.astrology.data

import android.content.Context
import com.orbitara.astrology.data.moments.MomentEngine
import java.time.ZonedDateTime
import kotlin.math.abs

/** Device-local clock, real calculated sky, and only the matching birth-chart cache. No network. */
internal object MomentPersonalization {
    fun build(context: Context, profile: UserProfile, identity: String, now: ZonedDateTime, minutes: Int = 5): MomentEngine.Context {
        val date = now.toLocalDate()
        val age = MomentEngine.ageOn(date.year, date.monthValue, date.dayOfMonth, profile.birthYear.toIntOrNull(), profile.birthMonth, profile.birthDay)
        val jd = PlanetaryTransitEngine.julianDay(now.toInstant().toEpochMilli())
        val sky = runCatching { PlanetaryTransitEngine.currentPositions(jd) }.getOrDefault(emptyList())
        val phase = runCatching { LocalMoon.phaseNameFor(LocalMoon.elongationDeg(jd)) }.getOrNull()
        val natal = if (age != null && !profile.hasUnknownBirthTime()) runCatching {
            ChartCacheManager.getChart(context, profile)?.westernView(profile.birthDateOrNull())
        }.getOrNull() else null
        val contacts = if (natal == null) emptyList() else contacts(sky, natal, jd)
        return MomentEngine.Context(
            identity = identity, year = date.year, month = date.monthValue, day = date.dayOfMonth,
            dayNumber = date.toEpochDay(), weekday = date.dayOfWeek.value, hour = now.hour, age = age,
            gender = profile.gender, work = profile.professionalStatus, focus = profile.coreFocus,
            birthday = age != null && date.monthValue == profile.birthMonth && date.dayOfMonth == profile.birthDay,
            moonPhase = phase, retrogrades = sky.filter { it.isRetrograde && it.name in setOf("Mercury", "Venus", "Mars") }.map { it.name }.toSet(),
            contacts = contacts, minutes = minutes,
        )
    }

    /** currentPositions is sidereal despite its file overview; the natal UI is tropical. */
    internal fun contacts(sky: List<PlanetaryTransitEngine.LivePlanet>, westernNatal: NatalChartData, jd: Double): List<MomentEngine.Contact> {
        val offset = PlanetaryTransitEngine.ayanamsaAt(jd)
        val bodies = setOf("Sun", "Moon", "Mercury", "Venus", "Mars", "Jupiter", "Saturn")
        val angles = listOf(0.0 to "conjunct", 60.0 to "sextile", 90.0 to "square", 120.0 to "trine", 180.0 to "opposite")
        val natal = westernNatal.planets.filter { it.name in bodies && it.longitude.isFinite() && it.longitude != 0.0 }
        return sky.filter { it.name in bodies && it.longitude.isFinite() }.mapNotNull { moving ->
            val longitude = PlanetaryTransitEngine.norm360(moving.longitude + offset)
            natal.flatMap { target ->
                val raw = abs(longitude - target.longitude)
                val distance = minOf(raw, 360.0 - raw)
                angles.mapNotNull { (angle, label) ->
                    val orb = abs(distance - angle)
                    if (orb <= 2.0) orb to MomentEngine.Contact(moving.name, target.name, label) else null
                }
            }.minByOrNull { it.first }?.second
        }
    }
}
