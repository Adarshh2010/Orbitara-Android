package com.orbitara.astrology.data

import java.time.OffsetDateTime
import java.time.ZoneId

/**
 * Where the user is *now*, for anything describing the current sky.
 *
 * ## The bug this exists to fix
 *
 * The app had no concept of the user's present location. Every "current sky" caller — the Home
 * cosmic weather, Explore's transit stories, the daily horoscope, the live energy scores —
 * resolved coordinates from [UserProfile.birthPlace] and then labelled the result as today.
 * Worse, `nowForEphemeris()` reads the *device* wall clock while those callers appended the
 * *birth place's* UTC offset, so the two halves of the timestamp described different zones:
 *
 *     user in London at 09:00 BST, born in Delhi
 *     → "2026-08-11T09:00:00" + "+05:30" = 03:30 UTC
 *
 * A sky five and a half hours stale, with a Delhi ascendant, presented as the sky above them.
 * A user who still lives where they were born was accidentally correct, which is why this
 * survived.
 *
 * ## Why the device timezone, and not a location permission
 *
 * The device's IANA zone is the strongest signal available for free. It costs no permission
 * and no consent prompt, Android keeps it current from the network so it follows the user
 * across a flight, and — because tzdb zone identifiers *are* place names — it geocodes to a
 * real city at the right longitude and latitude. `Asia/Kolkata` becomes Kolkata,
 * `Europe/London` becomes London, `America/New_York` becomes New York.
 *
 * Asking for `ACCESS_COARSE_LOCATION` would be more precise and much more expensive: a runtime
 * prompt on a screen the user came to for astrology, a Play data-safety declaration, and a
 * permission that a meaningful share of users simply refuse — leaving this fallback needed
 * anyway. Zone-level precision is the right trade for what depends on it: the planets'
 * longitudes are geocentric and identical worldwide, so the only things riding on coordinates
 * are the horizon, moonrise and moonset, and the tilt of the lit edge. Those shift by minutes
 * and single degrees across a timezone, not hours.
 *
 * The exact instant, which is what actually mattered, is not approximate at all — it comes
 * from the same zone as the wall clock, so the mismatch above is gone by construction.
 */
object ObserverLocation {

    /** Zone ids that name no place, so there is nothing to geocode. */
    private val NON_GEOGRAPHIC_PREFIXES = listOf("Etc/", "SystemV/", "US/", "Canada/", "Brazil/")

    @Volatile
    private var cached: Resolved? = null

    private data class Resolved(val zoneId: String, val coordinates: GeoCoordinates, val label: String)

    /** The observer's zone. Isolated so tests and callers do not each reach for the global. */
    fun zone(): ZoneId = ZoneId.systemDefault()

    /**
     * The device's current UTC offset, e.g. "+05:30".
     *
     * Resolved at this instant from the same zone the wall clock comes from, so DST is handled
     * without a table and the pair can never disagree.
     */
    fun utcOffset(): String {
        val seconds = OffsetDateTime.now().offset.totalSeconds
        val hours = seconds / 3600
        val minutes = (Math.abs(seconds) % 3600) / 60
        // Locale.US pins the digits: this string is concatenated into an ISO-8601 datetime,
        // and a device set to Arabic or Nepali would otherwise render it in Arabic-Indic or
        // Devanagari numerals, which no datetime parser accepts.
        return String.format(java.util.Locale.US, "%+03d:%02d", hours, minutes)
    }

    /**
     * A human label for the observer's place, from the zone id alone — no network.
     *
     * "Asia/Kolkata" to "Kolkata". Blank for zones that name no city.
     */
    fun label(zone: ZoneId = zone()): String {
        val id = zone.id
        if (NON_GEOGRAPHIC_PREFIXES.any { id.startsWith(it) } || !id.contains('/')) return ""
        return id.substringAfterLast('/').replace('_', ' ')
    }

    /**
     * Coordinates for the observer's present location, falling back to [fallbackPlace].
     *
     * Cached against the zone id, so it is resolved once per zone and re-resolved for free the
     * moment the user's device changes zone. Returns null only when neither the zone nor the
     * fallback resolves, which leaves callers on their existing null paths.
     */
    suspend fun current(fallbackPlace: String = ""): GeoCoordinates? {
        val zone = zone()
        cached?.takeIf { it.zoneId == zone.id }?.let { return it.coordinates }

        val cityFromZone = label(zone)
        if (cityFromZone.isNotBlank()) {
            // Null `at`, deliberately: the offset wanted here is today's, because this
            // describes the sky now rather than a birth moment.
            GeoLocationProvider.getCoordinates(cityFromZone)?.let { resolved ->
                // The zone is authoritative for the offset; the geocoder only supplies the
                // coordinates. Using the geocoded city's offset would reintroduce a mismatch
                // for anyone whose zone the city lookup resolves differently.
                val coordinates = resolved.copy(timezoneOffset = utcOffset())
                cached = Resolved(zone.id, coordinates, cityFromZone)
                return coordinates
            }
        }

        if (fallbackPlace.isNotBlank()) {
            GeoLocationProvider.getCoordinates(fallbackPlace)?.let { resolved ->
                // Still the device's offset, not the birth place's — the coordinates are a
                // stand-in for where the user is, but the instant must stay honest.
                return resolved.copy(timezoneOffset = utcOffset())
            }
        }
        return null
    }

    /** Clears the memoised location. For tests, and for an explicit "recheck my location". */
    fun invalidate() {
        cached = null
    }
}
