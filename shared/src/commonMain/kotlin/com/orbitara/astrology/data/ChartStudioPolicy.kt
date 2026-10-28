package com.orbitara.astrology.data

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.abs
import kotlin.math.floor

@Serializable data class ChartPaperSize(val id: String, val label: String, val inches: String, val width: Int, val height: Int)
@Serializable data class ChartPaperStock(val id: String, val label: String, val blurb: String, val paper: String, val ink: String, val accent: String, val subtle: String)
@Serializable data class ChartStudioCatalog(val sizes: List<ChartPaperSize>, val stocks: List<ChartPaperStock>)
@Serializable data class ChartBirthRecord(val name: String, val born: String, val place: String, val coordinates: String?, val note: String?, val sunLabel: String, val moonLabel: String, val risingLabel: String, val sun: String, val moon: String, val rising: String)

/** Presentation contracts of Android's ChartPrintRenderer and ShareArtwork, without Android IO. */
object ChartStudioPolicy {
    val sizes = listOf(ChartPaperSize("Small", "Print", "12 x 18\"", 864, 1296),
        ChartPaperSize("Medium", "Gallery", "18 x 24\"", 1296, 1728), ChartPaperSize("A2", "A2", "42 x 59 cm", 1191, 1684))
    val stocks = listOf(ChartPaperStock("Ivory", "Ivory", "Museum matte", "#F6F1E6", "#14140F", "#8A6A25", "#6B6558"),
        ChartPaperStock("Midnight", "Midnight", "Deep archival", "#0B0C10", "#FFFFFF", "#C6A76A", "#C5C6C7"))
    private val months = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    private val json = Json { encodeDefaults = true }
    fun catalogJson(): String = json.encodeToString(ChartStudioCatalog(sizes, stocks))
    fun posterChartJson(name: String, year: Int, month: Int, day: Int, time24: String?, zoneId: String?, latitude: Double?, longitude: Double?): String? =
        NatalExplorer.chart(name, year, month, day, time24, zoneId, latitude, longitude, referenceForReport = true)?.let { json.encodeToString(it) }
    fun birthRecordJson(name: String, year: Int, month: Int, day: Int, time24: String?, zoneId: String?, place: String, latitude: Double?, longitude: Double?, strictPoster: Boolean = false): String? {
        val snapshot = NatalExplorer.chart(name, year, month, day, time24, zoneId, latitude, longitude, referenceForReport = strictPoster) ?: return null
        return json.encodeToString(record(name, year, month, day, time24, zoneId, place, latitude, longitude, snapshot))
    }
    fun record(name: String, year: Int, month: Int, day: Int, time24: String?, zoneId: String?, place: String, latitude: Double?, longitude: Double?, snapshot: NatalExplorerSnapshot): ChartBirthRecord {
        val date = LocalDate(year, month, day)
        val time = BirthClock.normalize(time24)?.let { LocalTime.parse(it) }
        val noon = snapshot.timeUnknown || zoneId?.let { runCatching { TimeZone.of(it) }.getOrNull() } == null
        val clock = time?.let { "${if (it.hour % 12 == 0) 12 else it.hour % 12}:${it.minute.toString().padStart(2, '0')} ${if (it.hour < 12) "AM" else "PM"}" }
        val born = listOfNotNull("${date.day} ${months[date.month.ordinal]} ${date.year}", clock).joinToString("  ·  ")
        val coords = if (latitude != null && longitude != null && latitude.isFinite() && longitude.isFinite() && latitude in -90.0..90.0 && longitude in -180.0..180.0)
            "${decimal(abs(latitude))}° ${if (latitude >= 0) "N" else "S"}  ·  ${decimal(abs(longitude))}° ${if (longitude >= 0) "E" else "W"}" else null
        return ChartBirthRecord(name.trim().ifEmpty { "Explorer" }, born, place.trim(), coords, snapshot.note,
            if (noon) "SUN AT NOON" else "SUN", if (noon) "MOON AT NOON" else "MOON", "RISING",
            snapshot.sun, snapshot.moon ?: "Unconfirmed", snapshot.rising ?: "Unknown")
    }
    private fun decimal(value: Double): String {
        val hundredths = floor(value * 100 + 0.5).toInt()
        return "${hundredths / 100}.${(hundredths % 100).toString().padStart(2, '0')}"
    }
    /** Pro is intentionally irrelevant: the chart is its own durable purchase. */
    fun canExportNatal(signedIn: Boolean, sameAccount: Boolean, natalUnlocked: Boolean, isPro: Boolean): Boolean = signedIn && sameAccount && natalUnlocked
}
