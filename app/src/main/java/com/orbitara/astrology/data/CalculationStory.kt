package com.orbitara.astrology.data

import java.util.Locale
import kotlin.math.floor

/** Display arithmetic only. Positions always come from the chart, never from animation. */
internal object CalculationStory {
    data class Projection(val longitude: Double, val x: Double, val y: Double)
    fun projection(longitude: Double): Projection? {
        if (!longitude.isFinite()) return null
        val angle = ((longitude % 360.0) + 360.0) % 360.0
        val radians = Math.toRadians(angle)
        return Projection(angle, kotlin.math.cos(radians), kotlin.math.sin(radians))
    }
    fun separation(first: Double, second: Double): Double? {
        if (!first.isFinite() || !second.isFinite()) return null
        val difference = ((first - second) % 360.0 + 360.0) % 360.0
        return minOf(difference, 360.0 - difference)
    }
    fun number(value: Double, places: Int = 4): String = String.format(Locale.US, "%.${places}f", value)
    fun julianDay(epochMillis: Long): Double = epochMillis / 86_400_000.0 + 2_440_587.5
    fun signEquation(longitude: Double): String? {
        if (!longitude.isFinite()) return null
        val angle = ((longitude % 360.0) + 360.0) % 360.0
        val index = floor(angle / 30.0).toInt()
        return "${number(angle, 2)}° = $index × 30° + ${number(angle - index * 30.0, 2)}°"
    }
    fun longitudeEquation(original: Double, tropical: Double): String? {
        if (!original.isFinite() || !tropical.isFinite()) return null
        val start = ((original % 360.0) + 360.0) % 360.0
        val end = ((tropical % 360.0) + 360.0) % 360.0
        val offset = ((end - start) % 360.0 + 360.0) % 360.0
        return "(${number(start, 2)}° + ${number(offset, 2)}°) mod 360°\n≈ ${number(end, 2)}°"
    }

    /** Older saved charts may predate presentation metadata. Resolve the same historical inputs. */
    suspend fun withBirthInputs(profile: UserProfile, chart: NatalChartData): NatalChartData {
        val previous = chart.calculation
        if (previous?.birthJulianDay != null && previous.birthUtcOffset != null &&
            previous.birthLatitude != null && previous.birthLongitude != null) return chart
        val date = profile.birthDateOrNull() ?: return chart
        val time = parseBirthTimeTo24Hour(profile.birthTime) ?: "12:00"
        val local = java.time.LocalDateTime.of(date, java.time.LocalTime.parse(time))
        val geo = try {
            GeoLocationProvider.getCoordinates(profile.birthPlace, local)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) { null } ?: return chart
        val instant = runCatching { local.toInstant(java.time.ZoneOffset.of(geo.timezoneOffset)) }.getOrNull() ?: return chart
        return chart.copy(calculation = (previous ?: ChartCalculation()).copy(
            birthJulianDay = julianDay(instant.toEpochMilli()), birthUtcOffset = geo.timezoneOffset,
            birthLatitude = geo.latitude, birthLongitude = geo.longitude, usedNoonReference = profile.hasUnknownBirthTime()))
    }

    fun source(calculation: ChartCalculation?): String = when (calculation?.origin) {
        "local" -> "Calculated with published NASA JPL orbital elements and lunar equations. This is Orbitara’s approximate mathematical model."
        "ephemeris" -> "Calculated from planetary ephemeris positions for your birth moment, then arranged into your chart."
        else -> "The saved planetary positions for these birth details."
    }
}
