package com.orbitara.astrology.data

import android.util.Log
import com.orbitara.astrology.data.reports.NatalSigns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object AstrologyApiClient {
    private val client = OkHttpClient.Builder()
        .callTimeout(8, TimeUnit.SECONDS)
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .writeTimeout(4, TimeUnit.SECONDS)
        .build()
    private val jsonParser = Json { ignoreUnknownKeys = true }

    private var cachedToken: String? = null
    private var tokenExpiryTimeMs: Long = 0

    /**
     * True when this build actually holds usable Prokerala credentials.
     *
     * Release builds set both to "NO_API_KEY" on purpose — an OAuth client secret in a
     * distributed APK is extractable by anyone who unzips it. That is correct, but for a
     * long time it also meant every chart call in production returned null and the app
     * quietly fell back to generated placeholder chart data, showing invented planetary
     * degrees to people who had paid for a real chart. Real data now comes from the
     * backend proxy (see `fromBackend`); this direct path survives only for local debug
     * builds where the developer has credentials in local.properties.
     */
    private fun hasDirectCredentials(): Boolean =
        Secrets.ASTROLOGY_CLIENT_ID.isNotBlank() &&
            Secrets.ASTROLOGY_CLIENT_SECRET.isNotBlank() &&
            Secrets.ASTROLOGY_CLIENT_ID != "NO_API_KEY" &&
            Secrets.ASTROLOGY_CLIENT_SECRET != "NO_API_KEY"

    /**
     * Ask the backend proxy for a Prokerala payload and return its raw body.
     *
     * The proxy relays Prokerala's body verbatim, so the same `@Serializable` models
     * parse both transports. Callers decode explicitly rather than through a reified
     * generic — the type is named at each call site, which keeps serializer resolution
     * ordinary. Any failure returns null; nothing here invents a result.
     */
    private suspend fun fromBackend(path: String, body: org.json.JSONObject): String? =
        BackendApiClient.astrologyRequest(path, body)

    // Fetch or return cached OAuth 2.0 access token from Prokerala API
    private suspend fun getAccessToken(): String? = withContext(Dispatchers.IO) {
        if (!hasDirectCredentials()) {
            return@withContext null
        }

        val currentTime = System.currentTimeMillis()
        if (cachedToken != null && currentTime < tokenExpiryTimeMs) {
            return@withContext cachedToken
        }

        val requestBody = FormBody.Builder()
            .add("grant_type", "client_credentials")
            .add("client_id", Secrets.ASTROLOGY_CLIENT_ID)
            .add("client_secret", Secrets.ASTROLOGY_CLIENT_SECRET)
            .build()

        val request = Request.Builder()
            .url("https://api.prokerala.com/token")
            .post(requestBody)
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val bodyString = response.body?.string() ?: return@withContext null
                val tokenResponse = jsonParser.decodeFromString<TokenResponse>(bodyString)
                cachedToken = tokenResponse.access_token
                tokenExpiryTimeMs = currentTime + (tokenResponse.expires_in * 1000) - 60000 // Buffer of 1 minute
                cachedToken
            }
        } catch (e: Exception) {
            null
        }
    }

    // Call Prokerala's /v2/astrology/kundli-matching endpoint and get real compatibility percentage
    suspend fun getCompatibilityScore(
        girlDob: String, // format: "YYYY-MM-DDTHH:mm:ss"
        girlTzOffset: String, // format: "+05:30" or "-08:00"
        girlLat: Double,
        girlLon: Double,
        boyDob: String,
        boyTzOffset: String,
        boyLat: Double,
        boyLon: Double
    ): Int? = withContext(Dispatchers.IO) {
        fun scoreOf(matchResult: ProkeralaMatchResponse): Int? {
            val points = matchResult.data.guna_milan.total_points
            val max = matchResult.data.guna_milan.maximum_points
            return if (max > 0) ((points.toFloat() / max.toFloat()) * 100f).toInt() else null
        }

        // Backend proxy first: it holds the credentials in production.
        val proxyBody = fromBackend(
            "kundli-matching",
            org.json.JSONObject().apply {
                put("girlCoordinates", "$girlLat,$girlLon")
                put("girlDob", "$girlDob$girlTzOffset")
                put("boyCoordinates", "$boyLat,$boyLon")
                put("boyDob", "$boyDob$boyTzOffset")
            }
        )
        if (proxyBody != null) {
            val parsed = try {
                jsonParser.decodeFromString<ProkeralaMatchResponse>(proxyBody)
            } catch (e: Exception) {
                null
            }
            if (parsed != null) return@withContext scoreOf(parsed)
        }

        val token = getAccessToken()
        if (token == null) {
            return@withContext null
        }

        // Format parameters
        val gDobEncoded = URLEncoder.encode("$girlDob$girlTzOffset", "UTF-8")
        val bDobEncoded = URLEncoder.encode("$boyDob$boyTzOffset", "UTF-8")
        
        val url = "https://api.prokerala.com/v2/astrology/kundli-matching" +
                "?ayanamsa=1" +
                "&girl_coordinates=$girlLat,$girlLon" +
                "&girl_dob=$gDobEncoded" +
                "&boy_coordinates=$boyLat,$boyLon" +
                "&boy_dob=$bDobEncoded"

        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .get()
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val bodyString = response.body?.string() ?: ""

                if (!response.isSuccessful) {
                    return@withContext null
                }
                
                val matchResult = jsonParser.decodeFromString<ProkeralaMatchResponse>(bodyString)
                scoreOf(matchResult)
            }
        } catch (e: Exception) {
            null
        }
    }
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
                Log.e("AstrologyApiClient", "Failed to parse planet-position response", e)
                null
            }
            if (parsed != null) return@withContext toNatalChart(parsed)
        }

        val token = getAccessToken()
        if (token == null) {
            return@withContext null
        }

        val encodedDatetime = URLEncoder.encode(datetime + tzOffset, "UTF-8")
        val url = "https://api.prokerala.com/v2/astrology/planet-position?ayanamsa=1&datetime=$encodedDatetime&coordinates=$lat,$lon"

        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .get()
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val bodyString = response.body?.string() ?: ""
                if (!response.isSuccessful) {
                    Log.e("AstrologyApiClient", "Planet-position request failed with code ${response.code}")
                    return@withContext null
                }
                val planetResponse = jsonParser.decodeFromString<ProkeralaPlanetPositionResponse>(bodyString)
                toNatalChart(planetResponse)
            }
        } catch (e: Exception) {
            Log.e("AstrologyApiClient", "API request exception", e)
            null
        }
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
        // downstream of this: the kundali chart, the wheel's detail rows, the printed poster, the
        // house context handed to the model in every prompt, and the 1/5/9 versus 6/8/12
        // weighting in WeeklyForecastGraph. A Scorpio-rising user would have been shown a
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
                // English always ("Vrischika" → "Scorpio"); NatalSigns.sanskritOf gives the rashi back.
                rasiName = NatalSigns.english(p.rasi?.name),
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
            calculation = ChartCalculation.ephemeris(),
            planets = planets,
            moonSign = planets.find { it.name.equals("Moon", true) }?.rasiName ?: "",
            ascendant = planets.find { it.name.equals("Ascendant", true) }?.rasiName ?: "",
            sunSign = planets.find { it.name.equals("Sun", true) }?.rasiName ?: ""
        )
    }
    
    private var cachedTransitsSummary: String? = null
    private var cachedTransitsLocationKey: String = ""
    private var transitsExpiryTimeMs: Long = 0

    suspend fun getLiveTransitsSummary(userProfile: UserProfile? = null): String = withContext(Dispatchers.IO) {
        val currentTime = System.currentTimeMillis()
        // Keyed on the observer's zone, not the birth place. The old key was the birth place
        // alone, which never changes, so a user who flew to another timezone kept being served
        // the cached summary computed for the zone they left.
        val locationKey = ObserverLocation.zone().id
        val cached = cachedTransitsSummary
        if (cached != null && cachedTransitsLocationKey == locationKey && currentTime < transitsExpiryTimeMs) {
            return@withContext cached
        }

        val geo = ObserverLocation.current(userProfile?.birthPlace.orEmpty())
            ?: return@withContext PreGeneratedContent.transitSummary(userProfile)
        val chartData = currentSkyPositions(geo.latitude, geo.longitude)
        
        if (chartData == null) {
            return@withContext PreGeneratedContent.transitSummary(userProfile)
        }

        // The Ask prompt already labels this line "Sky now", so the list starts bare.
        val sb = java.lang.StringBuilder()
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
        transitsExpiryTimeMs = currentTime + (60 * 60 * 1000) // 1 hour cache
        summary
    }
}

@Serializable
private data class TokenResponse(
    val access_token: String,
    val token_type: String,
    val expires_in: Long
)

@Serializable
private data class GunaMilan(
    val total_points: Double,
    val maximum_points: Double
)

@Serializable
private data class MatchData(
    val guna_milan: GunaMilan
)

@Serializable
private data class ProkeralaMatchResponse(
    val status: String,
    val data: MatchData
)
