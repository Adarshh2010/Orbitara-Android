package com.orbitara.astrology.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

object AstrologyApiClient {
    private val jsonParser = Json { ignoreUnknownKeys = true }

    /**
     * Ask the backend proxy for a Prokerala payload and return its raw body.
     *
     * The proxy relays the provider body verbatim. Any failure returns null; nothing here
     * invents a result, and no provider credential exists in the APK.
     */
    private suspend fun fromBackend(path: String, body: org.json.JSONObject): String? =
        BackendApiClient.astrologyRequest(path, body)

    /**
     * "2026-08-09T14:30:00" for right now — the local-datetime half of the ISO-8601
     * string the ephemeris service expects, ready to have a UTC offset appended.
     *
     * Pinned to [java.util.Locale.US] on purpose. `DateTimeFormatter.ofPattern` without a
     * locale takes its [java.time.format.DecimalStyle] from the device's default, and a
     * device set to Arabic (Egypt), Nepali, or Burmese renders every numeric field in
     * Arabic-Indic, Devanagari, or Burmese digits — "٢٠٢٦-٠٨-٠٩T١٤:٣٠:٠٠". No datetime
     * parser accepts that, so every transit and horoscope request silently failed for
     * exactly the users whose device language does not use Latin digits, and the app fell
     * back to pre-generated copy without ever reporting why. Every caller that builds a
     * datetime for this API goes through here so no single site can drift back.
     */
    fun nowForEphemeris(): String =
        java.time.LocalDateTime.now().format(EPHEMERIS_DATETIME_FORMAT)

    /**
     * The sky above the observer right now.
     *
     * Exists so the two halves of the timestamp cannot come from different zones. Callers used
     * to write `getPlanetPositions(nowForEphemeris(), geo.timezoneOffset, ...)` where
     * `nowForEphemeris()` is the *device* wall clock and `geo` was resolved from the user's
     * *birth place*. For anyone who had moved country that produced an instant wrong by the
     * difference between the two zones — five and a half hours for an India-born user in
     * London — and the error was invisible, because the response is a perfectly well-formed
     * chart for the wrong moment. Pairing the clock with [ObserverLocation.utcOffset] makes the
     * mismatch unrepresentable.
     */
    suspend fun currentSkyPositions(lat: Double, lon: Double): NatalChartData? =
        getPlanetPositions(nowForEphemeris(), ObserverLocation.utcOffset(), lat, lon)

    private val EPHEMERIS_DATETIME_FORMAT: java.time.format.DateTimeFormatter =
        java.time.format.DateTimeFormatter.ofPattern(
            "yyyy-MM-dd'T'HH:mm:ss",
            java.util.Locale.US,
        )

    suspend fun getPlanetPositions(
        datetime: String,
        tzOffset: String,
        lat: Double,
        lon: Double
    ): NatalChartData? = withContext(Dispatchers.IO) {
        // Backend proxy first. This is the path that matters most: the natal chart is a
        // paid product, and before the proxy existed this method returned null in every
        // release build, so ProfileScreen displayed generated placeholder degrees.
        val proxyBody = fromBackend(
            "planet-position",
            org.json.JSONObject().apply {
                put("datetime", datetime + tzOffset)
                put("coordinates", "$lat,$lon")
            }
        )
        if (proxyBody != null) {
            val parsed = try {
                jsonParser.decodeFromString<ProkeralaPlanetPositionResponse>(proxyBody)
            } catch (e: Exception) {
                // Provider responses can echo birth coordinates and timestamps. Keep the
                // diagnostic useful without writing that payload into release logs.
                Log.e("AstrologyApiClient", "Failed to parse ephemeris response", e)
                null
            }
            if (parsed != null) return@withContext toNatalChart(parsed)
        }

        null
    }

    /**
     * Map a Prokerala planet-position payload onto [NatalChartData].
     *
     * Shared by the proxy and the direct path deliberately: two copies of house
     * arithmetic would be two things to keep in step, and a chart that differs by
     * transport is a bug no one would think to look for.
     */
    private fun toNatalChart(planetResponse: ProkeralaPlanetPositionResponse): NatalChartData {
        // No ascendant means no houses. It does NOT mean Aries.
        //
        // This was `?: 1`, which silently substituted Aries whenever the ephemeris response
        // contained no Ascendant entry — and because the house number is derived from it for
        // every body:
        //
        //     house = ((p.position - ascendantPosition + 12) % 12) + 1
        //
        // a missing ascendant did not produce one wrong value, it produced **all twelve houses
        // computed as though the user were Aries-rising**. Every house number in the app is
        // downstream of this: the kundali chart, the wheel's detail rows, the printed poster and
        // the house context handed to the model in every prompt. A Scorpio-rising user would have
        // been shown a
        // complete, internally consistent, entirely wrong set of house placements, with nothing
        // on screen indicating it — the one failure shape this whole audit is about.
        //
        // Whether Prokerala returns an Ascendant on /planet-position depends on the request and
        // the plan, so this is not hypothetical and it is not verifiable from here. Zero is the
        // established "unknown house" sentinel in this codebase — KundaliChartLayout and
        // PaywallHeroes both already filter `house in 1..12` — so absent houses now simply do not
        // draw, which is correct, instead of drawing a chart for the wrong ascendant.
        val ascendantPosition = planetResponse.data.planetPositions
            .find { it.name.equals("Ascendant", true) }
            ?.position

        if (ascendantPosition == null) {
            // Loud, because this is a configuration or plan issue that silently degrades a paid
            // product. It is recoverable — the signs, degrees, nakshatras and retrograde flags
            // are all still real and still shown — but the houses are gone and somebody needs
            // to know why.
            Log.w(
                "AstrologyApiClient",
                "Ephemeris response contained no Ascendant. House numbers are unavailable for " +
                    "this chart and will not be displayed. Signs and degrees are unaffected."
            )
        }

        val planets = planetResponse.data.planetPositions.map { p ->
            // Prokerala API provides position (1-12 for Aries-Pisces) and degree (0-30 within sign).
            // We need absolute 360-degree longitude for the cosmic wheel drawing.
            val absoluteLongitude = (p.position - 1) * 30.0 + p.degree
            PlanetPosition(
                id = p.id,
                name = p.name,
                longitude = absoluteLongitude,
                isRetrograde = p.isRetrograde,
                rasiName = p.rasi?.name ?: "",
                rasiLord = p.rasi?.lord?.name ?: "",
                nakshatraName = p.nakshatra?.name ?: "",
                nakshatraLord = p.nakshatra?.lord?.name ?: "",
                // Locale.US pins the decimal point. This string is cached, shared, and
                // printed on the paid poster directly beneath coordinates that are
                // already formatted with Locale.US — a comma decimal here would put
                // "12,34°" and "18.52° N" on the same sheet of paper.
                degree = String.format(java.util.Locale.US, "%.2f°", p.degree),
                house = if (ascendantPosition == null) 0
                else ((p.position - ascendantPosition + 12) % 12) + 1
            )
        }

        return NatalChartData(
            planets = planets,
            moonSign = planets.find { it.name.equals("Moon", true) }?.rasiName ?: "",
            ascendant = planets.find { it.name.equals("Ascendant", true) }?.rasiName ?: "",
            sunSign = planets.find { it.name.equals("Sun", true) }?.rasiName ?: ""
        )
    }
    
    private var cachedTransitsSummary: String? = null
    private var cachedTransitsLocationKey: String = ""
    private var transitsExpiryTimeMs: Long = 0

    /**
     * A summary built only from verified current-sky positions.
     *
     * Null is intentional: general sun-sign guidance is not a substitute for an ephemeris.
     * Callers must label the sky as unavailable instead of presenting fallback copy as a
     * current transit.
     */
    suspend fun getLiveTransitsSummary(userProfile: UserProfile? = null): String? = withContext(Dispatchers.IO) {
        val currentTime = System.currentTimeMillis()
        // Keyed on the observer's zone, not the birth place. The old key was the birth place
        // alone, which never changes, so a user who flew to another timezone kept being served
        // the cached summary computed for the zone they left.
        val locationKey = ObserverLocation.zone().id
        if (cachedTransitsSummary != null && cachedTransitsLocationKey == locationKey && currentTime < transitsExpiryTimeMs) {
            return@withContext cachedTransitsSummary!!
        }

        val geo = ObserverLocation.current(userProfile?.birthPlace.orEmpty())
            ?: return@withContext null
        val chartData = currentSkyPositions(geo.latitude, geo.longitude)
        
        if (chartData == null) {
            return@withContext null
        }

        val sb = java.lang.StringBuilder("Current Live Cosmic Transits: ")
        chartData.planets.forEach { p ->
            if (p.name != "Ascendant" && p.name != "Midheaven") {
                sb.append("${p.name} in ${p.rasiName}")
                if (p.isRetrograde) sb.append(" (Retrograde)")
                sb.append(", ")
            }
        }
        
        val summary = sb.toString().trimEnd(',', ' ')
        cachedTransitsSummary = summary
        cachedTransitsLocationKey = locationKey
        transitsExpiryTimeMs = currentTime + (6 * 60 * 60 * 1000) // 6 hour cache — planetary positions are global
        summary
    }
}
