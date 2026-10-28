package com.orbitara.astrology.data

import kotlinx.datetime.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.time.Instant

@Serializable data class SkyLiveSnapshot(
    val version: Int = 1,
    val target: String,
    val kind: String,
    val title: String,
    val detail: String,
    val status: String,
    val symbol: String,
    val capturedAt: Long,
    val validUntil: Long,
    val endsAt: Long,
    val zoneId: String,
    val percent: Int? = null,
    val waxing: Boolean? = null,
    val momentAt: Long? = null,
    val momentLabel: String? = null,
    val secondaryAt: Long? = null,
    val secondaryLabel: String? = null,
    val dateOnly: Boolean = false,
)

/** Public sky facts only. A local activity follows at most eight hours; no future job or push. */
object SkyLivePolicy {
    private const val HOUR = 3_600_000L
    private val json = Json { encodeDefaults = true }
    fun snapshotJson(target: String, latitude: Double?, longitude: Double?, zoneId: String, now: Long, until: Long): String? =
        snapshot(target, latitude, longitude, zoneId, now, until)?.let { json.encodeToString(it) }

    fun snapshot(target: String, latitude: Double?, longitude: Double?, zoneId: String, now: Long, until: Long): SkyLiveSnapshot? = runCatching {
        require(now >= 0 && until > now && until - now <= 8 * HOUR)
        val zone = TimeZone.of(zoneId)
        if (target == "moon") moon(latitude, longitude, zone, now, until) else event(target, zone, now, until)
    }.getOrNull()

    private fun moon(latitude: Double?, longitude: Double?, zone: TimeZone, now: Long, until: Long): SkyLiveSnapshot {
        val horizon = latitude?.let { it.isFinite() && it in -90.0..90.0 } == true && longitude?.let { it.isFinite() && it in -180.0..180.0 } == true
        val lat = if (horizon) latitude!!.coerceIn(-89.5, 89.5) else 0.0
        val lon = if (horizon) longitude!! else 0.0
        val instant = Instant.fromEpochMilliseconds(now)
        val sky = LocalMoon.at(lat, lon, zone, instant)
        val crossings = mutableListOf<Pair<Long, String>>()
        if (horizon) for (day in listOf(sky.localDate, sky.localDate.plus(DatePeriod(days = 1)))) {
            val (rise, set) = LocalMoon.horizonCrossings(day, zone, lat, lon)
            rise?.let { crossings += it.toEpochMilliseconds() to "Moonrise" }
            set?.let { crossings += it.toEpochMilliseconds() to "Moonset" }
        }
        val next = crossings.filter { it.first > now && it.first <= until }.minByOrNull { it.first }
        val symbol = when (sky.phaseName) {
            "New Moon" -> "moonphase.new.moon"
            "Waxing Crescent" -> "moonphase.waxing.crescent"
            "First Quarter" -> "moonphase.first.quarter"
            "Waxing Gibbous" -> "moonphase.waxing.gibbous"
            "Full Moon" -> "moonphase.full.moon"
            "Waning Gibbous" -> "moonphase.waning.gibbous"
            "Last Quarter" -> "moonphase.last.quarter"
            else -> "moonphase.waning.crescent"
        }
        return SkyLiveSnapshot(target = "moon", kind = "moon", title = sky.phaseName,
            detail = "${sky.illuminatedPercent}% lit · Moon in ${sky.moonSignWestern}",
            status = if (horizon) "Saved birth-place horizon" else "Moon phase · horizon unavailable", symbol = symbol,
            capturedAt = now, validUntil = minOf(until, now + HOUR, next?.first ?: Long.MAX_VALUE), endsAt = until, zoneId = zone.id,
            percent = sky.illuminatedPercent, waxing = sky.isWaxing, momentAt = next?.first, momentLabel = next?.second)
    }

    private fun event(id: String, zone: TimeZone, now: Long, until: Long): SkyLiveSnapshot? {
        val item = CosmicEventsRepository.findById(id) ?: return null
        val exactStart = item.startEpochMs
        val exactEnd = item.endEpochMs
        // Dates for exact events are re-derived here: the repository's date-based display list
        // can have been initialized before the phone's time zone changed.
        val start = exactStart ?: item.date.atStartOfDayIn(zone).toEpochMilliseconds()
        val dateEnd = (item.endDate ?: item.date).plus(DatePeriod(days = 1)).atStartOfDayIn(zone).toEpochMilliseconds()
        val end = exactEnd ?: if (exactStart != null) exactStart + HOUR else dateEnd
        if (now >= end || (exactStart != null && (start - now > 8 * HOUR || start > until)) || (exactStart == null && now < start)) return null
        val upcoming = now < start
        val moment = if (upcoming) start else exactEnd?.takeIf { it <= until }
        val label = if (upcoming) if (exactEnd == null) "Peak" else "Window starts" else if (moment != null) "Window ends" else null
        val symbol = when (item.type) {
            CosmicEventsRepository.EventType.SOLAR_ECLIPSE -> "sun.max"
            CosmicEventsRepository.EventType.LUNAR_ECLIPSE, CosmicEventsRepository.EventType.FULL_MOON, CosmicEventsRepository.EventType.SUPERMOON -> "moonphase.full.moon"
            CosmicEventsRepository.EventType.RETROGRADE -> "arrow.uturn.backward"
            else -> "sparkles"
        }
        return SkyLiveSnapshot(target = id, kind = "event", title = item.title, detail = item.subtitle,
            status = when { exactStart == null -> "Peak-night dates · exact time unavailable"; upcoming -> "Coming up"; exactEnd != null -> "Window in progress"; else -> "Peak reached" },
            symbol = symbol, capturedAt = now, validUntil = minOf(until, end, now + HOUR, moment ?: Long.MAX_VALUE),
            endsAt = minOf(until, end), zoneId = zone.id, momentAt = moment, momentLabel = label,
            secondaryAt = if (exactStart == null) start else if (exactEnd != null && moment == null) exactEnd else if (!upcoming) exactStart else null,
            secondaryLabel = if (exactStart == null) "Peak-night dates" else if (exactEnd != null && moment == null) "Ends" else if (!upcoming) "Peak" else null,
            dateOnly = exactStart == null)
    }
}
