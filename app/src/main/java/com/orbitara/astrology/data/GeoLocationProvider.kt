package com.orbitara.astrology.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class GeoCoordinates(
    val latitude: Double,
    val longitude: Double,
    val timezoneOffset: String
)

/**
 * One birth-place suggestion.
 *
 * [displayName] is what the user sees and what is stored on the profile — it carries the
 * admin region and country so "Springfield" is unambiguous, and it round-trips through
 * [GeoLocationProvider.getCoordinates] to the same place that was picked.
 */
data class CitySuggestion(
    val displayName: String,
    val latitude: Double,
    val longitude: Double
)

object GeoLocationProvider {
    private val client = OkHttpClient.Builder()
        .callTimeout(5, TimeUnit.SECONDS)
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .build()
    private val jsonParser = Json { ignoreUnknownKeys = true }

    /** Cache of query -> suggestions. Typing "mumbai" letter by letter must not fire six calls. */
    private val suggestionCache = LinkedHashMap<String, List<CitySuggestion>>()
    private const val SUGGESTION_CACHE_LIMIT = 40

    /**
     * Live city search for the birth-place field.
     *
     * Uses the same Open-Meteo geocoding service as [getCoordinates], so a name the
     * user picks here is guaranteed to resolve to coordinates later — the failure mode
     * of a separate offline dataset (a city that autocompletes but cannot be geocoded)
     * is impossible by construction.
     *
     * Returns an empty list on any failure rather than throwing: the caller falls back
     * to its local shortlist, so the field keeps working offline.
     */
    suspend fun searchCities(query: String, limit: Int = 6): List<CitySuggestion> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.length < 3) return@withContext emptyList()

            val cacheKey = "${trimmed.lowercase()}|$limit"
            synchronized(suggestionCache) { suggestionCache[cacheKey] }?.let { return@withContext it }

            val encodedQuery = URLEncoder.encode(trimmed, "UTF-8")
            val url =
                "https://geocoding-api.open-meteo.com/v1/search?name=$encodedQuery&count=$limit&language=en&format=json"
            val request = Request.Builder().url(url).get().build()

            val results: List<CitySuggestion> = try {
                client.newCall(request).execute().use { response ->
                    val bodyStr = if (response.isSuccessful) response.body?.string() else null
                    if (bodyStr.isNullOrEmpty()) {
                        emptyList()
                    } else {
                        jsonParser.decodeFromString<GeocodingResponse>(bodyStr).results
                            ?.map { it.toSuggestion() }
                            ?.filter { it.displayName.isNotBlank() }
                            ?.distinctBy { it.displayName }
                            ?: emptyList()
                    }
                }
            } catch (e: Exception) {
                emptyList()
            }

            if (results.isNotEmpty()) {
                synchronized(suggestionCache) {
                    if (suggestionCache.size >= SUGGESTION_CACHE_LIMIT) {
                        suggestionCache.keys.firstOrNull()?.let { suggestionCache.remove(it) }
                    }
                    suggestionCache[cacheKey] = results
                }
            }
            results
        }

    /**
     * Resolves a birth place to coordinates and a UTC offset, or null when it cannot be
     * resolved.
     *
     * Null is the important part. Every branch here used to return London
     * (51.5074, -0.1278, "+00:00") — on a blank query, on a network failure, on a result
     * with no timezone, on an unparseable timezone. The signature was already nullable and
     * every caller was already written against null ([KundliData] returns no chart,
     * [AstrologyApiClient.getLiveTransitsSummary] falls back to pre-generated copy, the
     * screens fall back to a default latitude) — but none of those guards could ever fire.
     *
     * The cost landed hardest on the natal chart, which is a paid lifetime unlock. Houses
     * and the ascendant are derived from the birth latitude, longitude and offset, so a
     * silent substitution does not degrade the chart, it replaces it: the user is shown a
     * complete, confident kundali cast for a city they have never been to, with no
     * indication anything went wrong. A missing chart is recoverable; a wrong one that
     * looks right is not.
     *
     * The one deliberate exception is a resolved city whose timezone the service omits or
     * that the JVM cannot parse — see below.
     *
     * ## [at] is not optional for a natal chart
     *
     * A place does not have *a* UTC offset, it has one per instant. This used to resolve
     * every offset at `Instant.now()`, which is right for a transit and wrong for a birth:
     *
     * - A user born in London in July 1990 was born at +01:00 (BST). Cast their chart in
     *   December and `now` yields +00:00, so the birth instant is shifted an hour. One hour
     *   moves the ascendant about 15° — half a sign — which changes the rising sign, every
     *   house cusp, and therefore every placement in the kundali.
     * - Worse, it made the chart *non-deterministic*: the same user got a different chart
     *   depending on the month they first opened the app, and whichever one they happened to
     *   get was then cached permanently.
     * - Countries that have moved their standard offset outright (and the many that adopted
     *   or dropped DST between 1950 and now) were wrong year-round, not just seasonally.
     *
     * Passing the birth local date-time resolves the offset from the tz database rules *at
     * that moment*, which is the only correct answer. Callers plotting current transits pass
     * null and get today's offset, which is correct for them.
     */
    suspend fun getCoordinates(
        query: String,
        at: java.time.LocalDateTime? = null,
    ): GeoCoordinates? = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext null

        val encodedQuery = URLEncoder.encode(query, "UTF-8")
        val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encodedQuery&count=1&language=en&format=json"

        val request = Request.Builder()
            .url(url)
            .get()
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val bodyStr = response.body?.string()
                if (bodyStr.isNullOrEmpty()) return@withContext null

                val result = jsonParser.decodeFromString<GeocodingResponse>(bodyStr)
                val topResult = result.results?.firstOrNull() ?: return@withContext null

                // A timezone we cannot resolve is not a place we cannot resolve. The
                // latitude and longitude are real and are what the houses are actually
                // cast from; only the offset is missing, and it is derivable from the
                // longitude closely enough to be better than discarding a good match.
                // Fifteen degrees of longitude is one hour, so this lands on the correct
                // nominal zone for the great majority of places and is off by at most an
                // hour where political borders cut across it.
                val offset = topResult.timezone
                    ?.let { zoneOffsetFor(it, at) }
                    ?: approximateOffsetFromLongitude(topResult.longitude)

                return@withContext GeoCoordinates(topResult.latitude, topResult.longitude, offset)
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * "+05:30" for a named zone at [at], or now when [at] is null. Null when the JVM does
     * not know the zone.
     *
     * `ZoneRules.getOffset(LocalDateTime)` is the right overload for a birth time, because
     * what the user typed is a *wall clock* reading, not an instant. It also resolves the two
     * awkward cases sensibly on its own: a local time inside a spring-forward gap (a clock
     * reading that never existed) resolves to the offset before the transition, and one
     * inside an autumn overlap resolves to the earlier of the two. Neither can be
     * disambiguated from the data the user gave us, and both are within the hour of
     * uncertainty the chart already carries.
     */
    private fun zoneOffsetFor(timezone: String, at: java.time.LocalDateTime?): String? = try {
        val rules = java.time.ZoneId.of(timezone).rules
        val offsetSeconds = if (at != null) {
            rules.getOffset(at).totalSeconds
        } else {
            rules.getOffset(java.time.Instant.now()).totalSeconds
        }
        formatOffset(offsetSeconds)
    } catch (e: Exception) {
        null
    }

    /** Longitude to a whole-hour UTC offset, clamped to the real range of ±14 hours. */
    private fun approximateOffsetFromLongitude(longitude: Double): String {
        val hours = Math.round(longitude / 15.0).toInt().coerceIn(-12, 14)
        return formatOffset(hours * 3600)
    }

    private fun formatOffset(totalSeconds: Int): String {
        val hours = totalSeconds / 3600
        val minutes = (Math.abs(totalSeconds) % 3600) / 60
        // Locale.US pins the digits. This offset is concatenated onto the ISO-8601
        // datetime sent to the ephemeris service, and on an ar-EG or ne-NP device the
        // default locale renders "%02d" in Arabic-Indic or Devanagari numerals — a
        // string no datetime parser accepts, which would fail the chart for exactly the
        // users whose device language is not Latin-digit.
        return String.format(java.util.Locale.US, "%+03d:%02d", hours, minutes)
    }
}

@Serializable
private data class GeocodingResponse(
    val results: List<GeocodingResult>? = null
)

@Serializable
private data class GeocodingResult(
    val latitude: Double,
    val longitude: Double,
    val timezone: String? = null,
    val name: String? = null,
    val admin1: String? = null,
    val country: String? = null
)

/**
 * "Pune, Maharashtra, India" — city, region, country, skipping whichever parts the
 * service omits so a result never renders with a dangling comma.
 */
private fun GeocodingResult.toSuggestion(): CitySuggestion = CitySuggestion(
    displayName = listOfNotNull(
        name?.takeIf { it.isNotBlank() },
        admin1?.takeIf { it.isNotBlank() },
        country?.takeIf { it.isNotBlank() },
    ).joinToString(", "),
    latitude = latitude,
    longitude = longitude,
)
