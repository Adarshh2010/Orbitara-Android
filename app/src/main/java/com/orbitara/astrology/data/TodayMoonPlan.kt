package com.orbitara.astrology.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** The local calendar and observing horizon shared by the Today card and its history. */
internal class TodayMoonPlan(
    val day: LocalDate,
    val zone: ZoneId,
    private val horizon: SkyHorizon?,
) {
    fun evening(nightsAgo: Long = 0): Instant =
        day.minusDays(nightsAgo).atTime(21, 0).atZone(zone).toInstant()

    fun sky(nightsAgo: Long = 0): LocalMoonSky =
        LocalMoon.at(horizon?.latitude ?: 0.0, horizon?.longitude ?: 0.0, zone, evening(nightsAgo), horizon?.label.orEmpty())

    fun history(tonight: LocalMoonSky): List<LocalMoonSky> =
        listOf(tonight) + (1L..6L).map { sky(it) }
}
