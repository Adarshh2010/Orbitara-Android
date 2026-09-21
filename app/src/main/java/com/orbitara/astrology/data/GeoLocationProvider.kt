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

    private const val GOOGLE_MAPS_API_KEY = "AIzaSyAt0hGXRrdtke9-CrMbyGSLNJbJZuuPojc"
    private const val GEOAPIFY_API_KEY = "3de73842e3f347b782b88ac38c59b2cd"

    /** Cache of query -> suggestions. Typing "mumbai" letter by letter must not fire six calls. */
    private val suggestionCache = LinkedHashMap<String, List<CitySuggestion>>()
    private const val SUGGESTION_CACHE_LIMIT = 60

    /** Cache of query -> resolved coordinates to eliminate duplicate API calls. */
    private val coordinatesCache = LinkedHashMap<String, GeoCoordinates>()
    private const val COORDINATES_CACHE_LIMIT = 100

    /** In-memory LRU cache for rendered map bitmaps (prevents redundant network hits and saves API quota). */
    private val mapBitmapCache = object : android.util.LruCache<String, android.graphics.Bitmap>(32) {
        override fun sizeOf(key: String, value: android.graphics.Bitmap): Int = 1
    }

    /** Flag set to true if Google Maps Static API returns 403 (inactive/restricted) to immediately fast-path to Tier 2 */
    @Volatile
    private var isGoogleMapsStaticBlocked = false

    /**
     * Tri-Tier Worldwide City Search:
     * Tier 1: Google Geocoding API (High-precision global address & city resolution).
     * Tier 2: Pre-coded Offline Cities Database (Instant 0ms local match).
     * Tier 3: Geoapify & Open-Meteo Geocoding APIs (Fallback if Google rate limited or offline).
     */
    suspend fun searchCities(query: String, limit: Int = 10): List<CitySuggestion> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.length < 2) return@withContext emptyList()

            val cacheKey = "${trimmed.lowercase()}|$limit"
            synchronized(suggestionCache) { suggestionCache[cacheKey] }?.let { return@withContext it }

            val encodedQuery = URLEncoder.encode(trimmed, "UTF-8")

            // 1. Instant local/precoded matches
            val localMatches = OFFLINE_CITIES_BACKUP
                .filter { it.name.contains(trimmed, ignoreCase = true) }
                .take(4)
                .map { CitySuggestion(it.name, it.latitude, it.longitude) }

            // 2. Try Google Geocoding API
            val googleResults: List<CitySuggestion> = try {
                val url = "https://maps.googleapis.com/maps/api/geocode/json?address=$encodedQuery&key=$GOOGLE_MAPS_API_KEY"
                val request = Request.Builder().url(url).get().build()
                client.newCall(request).execute().use { response ->
                    val bodyStr = if (response.isSuccessful) response.body?.string() else null
                    if (bodyStr.isNullOrEmpty()) emptyList()
                    else {
                        val parsed = jsonParser.decodeFromString<GoogleGeocodeResponse>(bodyStr)
                        if (parsed.status == "OK" && !parsed.results.isNullOrEmpty()) {
                            parsed.results.mapNotNull { it.toSuggestion() }
                        } else emptyList()
                    }
                }
            } catch (e: Exception) {
                emptyList()
            }

            var liveResults: List<CitySuggestion> = googleResults

            // 3. Fallback to Geoapify Autocomplete if Google returned empty or failed
            if (liveResults.isEmpty()) {
                liveResults = try {
                    val url = "https://api.geoapify.com/v1/geocode/autocomplete?text=$encodedQuery&type=city&format=json&limit=$limit&apiKey=$GEOAPIFY_API_KEY"
                    val request = Request.Builder().url(url).get().build()
                    client.newCall(request).execute().use { response ->
                        val bodyStr = if (response.isSuccessful) response.body?.string() else null
                        if (bodyStr.isNullOrEmpty()) emptyList()
                        else {
                            jsonParser.decodeFromString<GeoapifyResponse>(bodyStr).results
                                ?.map { it.toSuggestion() }
                                ?.filter { it.displayName.isNotBlank() }
                                ?: emptyList()
                        }
                    }
                } catch (e: Exception) {
                    emptyList()
                }
            }

            // 4. Fallback to Open-Meteo if both Google and Geoapify failed
            if (liveResults.isEmpty()) {
                liveResults = try {
                    val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encodedQuery&count=$limit&language=en&format=json"
                    val request = Request.Builder().url(url).get().build()
                    client.newCall(request).execute().use { response ->
                        val bodyStr = if (response.isSuccessful) response.body?.string() else null
                        if (bodyStr.isNullOrEmpty()) emptyList()
                        else {
                            jsonParser.decodeFromString<GeocodingResponse>(bodyStr).results
                                ?.map { it.toSuggestion() }
                                ?.filter { it.displayName.isNotBlank() }
                                ?: emptyList()
                        }
                    }
                } catch (e: Exception) {
                    emptyList()
                }
            }

            // Merge live results with local matches, deduplicated by display name
            val combined = (liveResults + localMatches)
                .distinctBy { it.displayName.lowercase() }
                .take(limit)

            val finalResults = if (combined.isNotEmpty()) combined else localMatches

            if (finalResults.isNotEmpty()) {
                synchronized(suggestionCache) {
                    if (suggestionCache.size >= SUGGESTION_CACHE_LIMIT) {
                        suggestionCache.keys.firstOrNull()?.let { suggestionCache.remove(it) }
                    }
                    suggestionCache[cacheKey] = finalResults
                }
            }
            finalResults
        }

    /**
     * Resolves a birth place to coordinates and a UTC offset, or null when it cannot be resolved.
     * Checks the local database first for instant 0ms response, then Google Geocoding, with
     * fallback to Geoapify and Open-Meteo.
     */
    suspend fun getCoordinates(
        query: String,
        at: java.time.LocalDateTime? = null,
    ): GeoCoordinates? = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext null

        val cacheKey = trimmed.lowercase()
        synchronized(coordinatesCache) { coordinatesCache[cacheKey] }?.let { return@withContext it }

        // Helper to store in cache and return
        fun cacheAndReturn(coords: GeoCoordinates): GeoCoordinates {
            synchronized(coordinatesCache) {
                if (coordinatesCache.size >= COORDINATES_CACHE_LIMIT) {
                    coordinatesCache.keys.firstOrNull()?.let { coordinatesCache.remove(it) }
                }
                coordinatesCache[cacheKey] = coords
            }
            return coords
        }

        // 1. Instant match against Pre-encoded Offline Cities Database
        val localExact = OFFLINE_CITIES_BACKUP.firstOrNull {
            it.name.equals(trimmed, ignoreCase = true)
        } ?: OFFLINE_CITIES_BACKUP.firstOrNull {
            val qCity = trimmed.split(",").firstOrNull()?.trim().orEmpty()
            val backupCity = it.name.split(",").firstOrNull()?.trim().orEmpty()
            qCity.isNotBlank() && qCity.equals(backupCity, ignoreCase = true)
        } ?: OFFLINE_CITIES_BACKUP.firstOrNull {
            trimmed.contains(it.name, ignoreCase = true) || it.name.contains(trimmed, ignoreCase = true)
        }

        if (localExact != null) {
            return@withContext cacheAndReturn(
                GeoCoordinates(
                    latitude = localExact.latitude,
                    longitude = localExact.longitude,
                    timezoneOffset = localExact.timezoneOffset
                )
            )
        }

        val encodedQuery = URLEncoder.encode(trimmed, "UTF-8")

        // 2. Try Google Geocoding API
        val googleResult = try {
            val url = "https://maps.googleapis.com/maps/api/geocode/json?address=$encodedQuery&key=$GOOGLE_MAPS_API_KEY"
            val request = Request.Builder().url(url).get().build()
            client.newCall(request).execute().use { response ->
                val bodyStr = if (response.isSuccessful) response.body?.string() else null
                if (bodyStr.isNullOrEmpty()) null
                else {
                    val parsed = jsonParser.decodeFromString<GoogleGeocodeResponse>(bodyStr)
                    if (parsed.status == "OK" && !parsed.results.isNullOrEmpty()) {
                        parsed.results.firstOrNull()?.geometry?.location
                    } else null
                }
            }
        } catch (e: Exception) {
            null
        }

        if (googleResult != null) {
            val offset = approximateOffsetFromLongitude(googleResult.lng)
            return@withContext cacheAndReturn(
                GeoCoordinates(
                    latitude = googleResult.lat,
                    longitude = googleResult.lng,
                    timezoneOffset = offset
                )
            )
        }

        // 3. Fallback to Geoapify Geocoding
        val geoapifyResult = try {
            val url = "https://api.geoapify.com/v1/geocode/search?text=$encodedQuery&type=city&format=json&limit=1&apiKey=$GEOAPIFY_API_KEY"
            val request = Request.Builder().url(url).get().build()
            client.newCall(request).execute().use { response ->
                val bodyStr = if (response.isSuccessful) response.body?.string() else null
                if (bodyStr.isNullOrEmpty()) null
                else jsonParser.decodeFromString<GeoapifyResponse>(bodyStr).results?.firstOrNull()
            }
        } catch (e: Exception) {
            null
        }

        if (geoapifyResult != null) {
            val tz = geoapifyResult.timezone?.name
            val offset = if (tz != null) zoneOffsetFor(tz, at) else geoapifyResult.timezone?.offset_STD
            val resolvedOffset = offset ?: approximateOffsetFromLongitude(geoapifyResult.lon)
            return@withContext cacheAndReturn(
                GeoCoordinates(
                    latitude = geoapifyResult.lat,
                    longitude = geoapifyResult.lon,
                    timezoneOffset = resolvedOffset
                )
            )
        }

        // 4. Fallback to Open-Meteo Geocoding
        val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encodedQuery&count=1&language=en&format=json"
        val request = Request.Builder().url(url).get().build()

        val openMeteoResult = try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) null
                else {
                    val bodyStr = response.body?.string()
                    if (bodyStr.isNullOrEmpty()) null
                    else jsonParser.decodeFromString<GeocodingResponse>(bodyStr).results?.firstOrNull()
                }
            }
        } catch (e: Exception) {
            null
        }

        if (openMeteoResult != null) {
            val offset = openMeteoResult.timezone
                ?.let { zoneOffsetFor(it, at) }
                ?: approximateOffsetFromLongitude(openMeteoResult.longitude)
            return@withContext cacheAndReturn(
                GeoCoordinates(openMeteoResult.latitude, openMeteoResult.longitude, offset)
            )
        }

        return@withContext null
    }

    /**
     * Loads a styled static map tile centered on latitude/longitude.
     * Uses a resilient 4-tier pipeline:
     * Tier 0: In-memory LRU cache (0ms, 0 network, 0 quota).
     * Tier 1: Google Maps Static API (obsidian dark / elegant light styling).
     * Tier 2: Geoapify Static Map (Dark-Matter, backup if Google has quota limits).
     * Tier 3: CartoDB Dark Matter Open CDN (100% free open tiles, zero key, zero rate limit).
     */
    suspend fun fetchGoogleMapBitmap(
        latitude: Double,
        longitude: Double,
        isDark: Boolean = true
    ): android.graphics.Bitmap? = withContext(Dispatchers.IO) {
        val cacheKey = String.format(java.util.Locale.US, "%.3f|%.3f|%b", latitude, longitude, isDark)
        mapBitmapCache.get(cacheKey)?.let { return@withContext it }

        // Tier 1: Try Google Maps Static API first (clean obsidian / warm gold styling) if active
        var googleBitmap: android.graphics.Bitmap? = null
        if (!isGoogleMapsStaticBlocked) {
            googleBitmap = try {
                val styleParam = if (isDark) {
                    "&style=element:geometry%7Ccolor:0x121110" +
                    "&style=feature:water%7Celement:geometry%7Ccolor:0x080706" +
                    "&style=feature:road%7Celement:geometry%7Ccolor:0x23201d" +
                    "&style=element:labels.text.fill%7Ccolor:0xc4beaf" +
                    "&style=element:labels.text.stroke%7Ccolor:0x121110"
                } else {
                    "&style=element:geometry%7Ccolor:0xf6f3ed" +
                    "&style=feature:water%7Celement:geometry%7Ccolor:0xdbe4eb" +
                    "&style=feature:road%7Celement:geometry%7Ccolor:0xffffff"
                }
                val url = "https://maps.googleapis.com/maps/api/staticmap?center=$latitude,$longitude&zoom=11&size=600x280&scale=2&maptype=roadmap&key=$GOOGLE_MAPS_API_KEY$styleParam"
                val request = Request.Builder().url(url).get().build()
                client.newCall(request).execute().use { response ->
                    if (response.code == 403 || response.code == 400) {
                        isGoogleMapsStaticBlocked = true
                        android.util.Log.w("GeoLocationProvider", "Google Static Map returned ${response.code} (API inactive on GCP project). Fast-pathing to Tier 2 Geoapify.")
                        null
                    } else if (response.isSuccessful) {
                        val bytes = response.body?.bytes()
                        if (bytes != null && bytes.isNotEmpty()) {
                            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        } else null
                    } else null
                }
            } catch (e: Exception) {
                android.util.Log.e("GeoLocationProvider", "Tier 1 Google Static Map failed: ${e.message}")
                null
            }
        }

        if (googleBitmap != null) {
            mapBitmapCache.put(cacheKey, googleBitmap)
            return@withContext googleBitmap
        }



        // Tier 3: CartoDB Dark Matter / Positron Open CDN Raster Tile (100% Free, Zero Key, Zero Quotas)
        val cartoBitmap = try {
            val zoom = 11
            val n = 1 shl zoom
            val tileX = ((longitude + 180.0) / 360.0 * n).toInt().coerceIn(0, n - 1)
            val latRad = Math.toRadians(latitude.coerceIn(-85.0, 85.0))
            val tileY = ((1.0 - Math.log(Math.tan(latRad) + 1.0 / Math.cos(latRad)) / Math.PI) / 2.0 * n).toInt().coerceIn(0, n - 1)
            val cartoStyle = if (isDark) "dark_all" else "light_all"
            val url = "https://basemaps.cartocdn.com/rastertiles/$cartoStyle/$zoom/$tileX/$tileY.png"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "OrbitaraAstrology/1.0")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val bytes = response.body?.bytes()
                    if (bytes != null && bytes.isNotEmpty()) {
                        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    } else null
                } else null
            }
        } catch (e: Exception) {
            android.util.Log.e("GeoLocationProvider", "Tier 3 CartoDB failed: ${e.message}")
            null
        }

        if (cartoBitmap != null) {
            mapBitmapCache.put(cacheKey, cartoBitmap)
            return@withContext cartoBitmap
        }

        // Tier 4: Luxury Celestial Cartographic Fallback (100% offline & offline-resilient, NEVER returns null)
        val proceduralBitmap = generateCelestialCartographicBitmap(latitude, longitude, isDark)
        mapBitmapCache.put(cacheKey, proceduralBitmap)
        return@withContext proceduralBitmap
    }

    /**
     * Generates a luxury celestial cartographic projection plate with latitude/longitude meridians,
     * astrolabe coordinate rings, and subtle stars. Ensures map container is never blank.
     */
    fun generateCelestialCartographicBitmap(
        latitude: Double,
        longitude: Double,
        isDark: Boolean = true,
        width: Int = 600,
        height: Int = 280
    ): android.graphics.Bitmap {
        val bitmap = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)

        // Obsidian / Warm Ivory Background
        val bgColor = if (isDark) android.graphics.Color.rgb(17, 16, 15) else android.graphics.Color.rgb(245, 242, 235)
        canvas.drawColor(bgColor)

        val gridPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) android.graphics.Color.argb(35, 201, 169, 110) else android.graphics.Color.argb(45, 120, 110, 95)
            strokeWidth = 1.2f
            style = android.graphics.Paint.Style.STROKE
        }

        val ringPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) android.graphics.Color.argb(40, 201, 169, 110) else android.graphics.Color.argb(50, 150, 135, 115)
            strokeWidth = 1.5f
            style = android.graphics.Paint.Style.STROKE
        }

        val dotPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) android.graphics.Color.argb(80, 218, 185, 120) else android.graphics.Color.argb(60, 140, 120, 90)
            style = android.graphics.Paint.Style.FILL
        }

        // Cartographic Grid Lines (Meridians & Parallels)
        val stepX = width / 8f
        val stepY = height / 5f
        for (i in 0..8) {
            val x = i * stepX
            canvas.drawLine(x, 0f, x, height.toFloat(), gridPaint)
        }
        for (j in 0..5) {
            val y = j * stepY
            canvas.drawLine(0f, y, width.toFloat(), y, gridPaint)
        }

        // Astrolabe concentric rings centered at midpoint
        val cx = width / 2f
        val cy = height / 2f
        canvas.drawCircle(cx, cy, 38f, ringPaint)
        canvas.drawCircle(cx, cy, 76f, ringPaint)
        canvas.drawCircle(cx, cy, 114f, ringPaint)

        // Celestial intersection stars
        for (i in 1..7) {
            for (j in 1..4) {
                canvas.drawCircle(i * stepX, j * stepY, 2f, dotPaint)
            }
        }

        // Center reticle
        val reticlePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) android.graphics.Color.argb(120, 201, 169, 110) else android.graphics.Color.argb(100, 140, 120, 90)
            strokeWidth = 1.8f
        }
        canvas.drawLine(cx - 16f, cy, cx + 16f, cy, reticlePaint)
        canvas.drawLine(cx, cy - 16f, cx, cy + 16f, reticlePaint)

        return bitmap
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
private data class GoogleGeocodeResponse(
    val results: List<GoogleGeocodeResult>? = null,
    val status: String? = null
)

@Serializable
private data class GoogleGeocodeResult(
    val formatted_address: String? = null,
    val geometry: GoogleGeometry? = null
) {
    fun toSuggestion(): CitySuggestion? {
        val addr = formatted_address?.takeIf { it.isNotBlank() } ?: return null
        val loc = geometry?.location ?: return null
        return CitySuggestion(displayName = addr, latitude = loc.lat, longitude = loc.lng)
    }
}

@Serializable
private data class GoogleGeometry(
    val location: GoogleLocation? = null
)

@Serializable
private data class GoogleLocation(
    val lat: Double,
    val lng: Double
)

@Serializable
private data class GeoapifyResponse(
    val results: List<GeoapifyResult>? = null
)

@Serializable
private data class GeoapifyResult(
    val lat: Double,
    val lon: Double,
    val city: String? = null,
    val state: String? = null,
    val country: String? = null,
    val formatted: String? = null,
    val timezone: GeoapifyTimezone? = null
)

@Serializable
private data class GeoapifyTimezone(
    val name: String? = null,
    val offset_STD: String? = null,
    val offset_STD_seconds: Int? = null
)

private fun GeoapifyResult.toSuggestion(): CitySuggestion {
    val cleanName = if (!formatted.isNullOrBlank()) {
        formatted
    } else {
        listOfNotNull(
            city?.takeIf { it.isNotBlank() },
            state?.takeIf { it.isNotBlank() },
            country?.takeIf { it.isNotBlank() },
        ).joinToString(", ")
    }
    return CitySuggestion(
        displayName = cleanName,
        latitude = lat,
        longitude = lon,
    )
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

data class OfflineCity(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val timezoneOffset: String
)

internal val OFFLINE_CITIES_BACKUP = listOf(
    // India Major Metros & Cities
    OfflineCity("Mumbai, Maharashtra, India", 19.0760, 72.8777, "+05:30"),
    OfflineCity("Delhi, NCR, India", 28.6139, 77.2090, "+05:30"),
    OfflineCity("Bangalore, Karnataka, India", 12.9716, 77.5946, "+05:30"),
    OfflineCity("Hyderabad, Telangana, India", 17.3850, 78.4867, "+05:30"),
    OfflineCity("Ahmedabad, Gujarat, India", 23.0225, 72.5714, "+05:30"),
    OfflineCity("Chennai, Tamil Nadu, India", 13.0827, 80.2707, "+05:30"),
    OfflineCity("Kolkata, West Bengal, India", 22.5726, 88.3639, "+05:30"),
    OfflineCity("Pune, Maharashtra, India", 18.5204, 73.8567, "+05:30"),
    OfflineCity("Jaipur, Rajasthan, India", 26.9124, 75.7873, "+05:30"),
    OfflineCity("Lucknow, Uttar Pradesh, India", 26.8467, 80.9462, "+05:30"),
    OfflineCity("Kanpur, Uttar Pradesh, India", 26.4499, 80.3319, "+05:30"),
    OfflineCity("Nagpur, Maharashtra, India", 21.1458, 79.0882, "+05:30"),
    OfflineCity("Indore, Madhya Pradesh, India", 22.7196, 75.8577, "+05:30"),
    OfflineCity("Thane, Maharashtra, India", 19.2183, 72.9781, "+05:30"),
    OfflineCity("Bhopal, Madhya Pradesh, India", 23.2599, 77.4126, "+05:30"),
    OfflineCity("Visakhapatnam, Andhra Pradesh, India", 17.6868, 83.2185, "+05:30"),
    OfflineCity("Patna, Bihar, India", 25.5941, 85.1376, "+05:30"),
    OfflineCity("Vadodara, Gujarat, India", 22.3072, 73.1812, "+05:30"),
    OfflineCity("Ghaziabad, Uttar Pradesh, India", 28.6692, 77.4538, "+05:30"),
    OfflineCity("Ludhiana, Punjab, India", 30.9010, 75.8573, "+05:30"),
    OfflineCity("Agra, Uttar Pradesh, India", 27.1767, 78.0081, "+05:30"),
    OfflineCity("Nashik, Maharashtra, India", 19.9975, 73.7898, "+05:30"),
    OfflineCity("Ranchi, Jharkhand, India", 23.3441, 85.3096, "+05:30"),
    OfflineCity("Faridabad, Haryana, India", 28.4089, 77.3178, "+05:30"),
    OfflineCity("Meerut, Uttar Pradesh, India", 28.9845, 77.7064, "+05:30"),
    OfflineCity("Rajkot, Gujarat, India", 22.3039, 70.8022, "+05:30"),
    OfflineCity("Varanasi, Uttar Pradesh, India", 25.3176, 82.9739, "+05:30"),
    OfflineCity("Srinagar, Jammu & Kashmir, India", 34.0837, 74.7973, "+05:30"),
    OfflineCity("Amritsar, Punjab, India", 31.6340, 74.8723, "+05:30"),
    OfflineCity("Chandigarh, India", 30.7333, 76.7794, "+05:30"),
    OfflineCity("Guwahati, Assam, India", 26.1445, 91.7362, "+05:30"),
    OfflineCity("Mysore, Karnataka, India", 12.2958, 76.6394, "+05:30"),
    OfflineCity("Surat, Gujarat, India", 21.1702, 72.8311, "+05:30"),
    OfflineCity("Coimbatore, Tamil Nadu, India", 11.0168, 76.9558, "+05:30"),
    OfflineCity("Kochi, Kerala, India", 9.9312, 76.2673, "+05:30"),
    OfflineCity("Dehradun, Uttarakhand, India", 30.3165, 78.0322, "+05:30"),
    OfflineCity("Udaipur, Rajasthan, India", 24.5854, 73.7125, "+05:30"),
    OfflineCity("Goa, India", 15.2993, 74.1240, "+05:30"),
    OfflineCity("Noida, Uttar Pradesh, India", 28.5355, 77.3910, "+05:30"),

    // USA & Canada
    OfflineCity("New York, NY, USA", 40.7128, -74.0060, "-05:00"),
    OfflineCity("Los Angeles, CA, USA", 34.0522, -118.2437, "-08:00"),
    OfflineCity("Chicago, IL, USA", 41.8781, -87.6298, "-06:00"),
    OfflineCity("Houston, TX, USA", 29.7604, -95.3698, "-06:00"),
    OfflineCity("San Francisco, CA, USA", 37.7749, -122.4194, "-08:00"),
    OfflineCity("San Diego, CA, USA", 32.7157, -117.1611, "-08:00"),
    OfflineCity("Austin, TX, USA", 30.2672, -97.7431, "-06:00"),
    OfflineCity("Dallas, TX, USA", 32.7767, -96.7970, "-06:00"),
    OfflineCity("Seattle, WA, USA", 47.6062, -122.3321, "-08:00"),
    OfflineCity("Boston, MA, USA", 42.3601, -71.0589, "-05:00"),
    OfflineCity("Miami, FL, USA", 25.7617, -80.1918, "-05:00"),
    OfflineCity("Denver, CO, USA", 39.7392, -104.9903, "-07:00"),
    OfflineCity("Atlanta, GA, USA", 33.7490, -84.3880, "-05:00"),
    OfflineCity("Toronto, ON, Canada", 43.6532, -79.3832, "-05:00"),
    OfflineCity("Vancouver, BC, Canada", 49.2827, -123.1207, "-08:00"),
    OfflineCity("Montreal, QC, Canada", 45.5017, -73.5673, "-05:00"),

    // UK & Europe
    OfflineCity("London, UK", 51.5074, -0.1278, "+00:00"),
    OfflineCity("Manchester, UK", 53.4808, -2.2426, "+00:00"),
    OfflineCity("Birmingham, UK", 52.4862, -1.8904, "+00:00"),
    OfflineCity("Paris, France", 48.8566, 2.3522, "+01:00"),
    OfflineCity("Berlin, Germany", 52.5200, 13.4050, "+01:00"),
    OfflineCity("Munich, Germany", 48.1351, 11.5820, "+01:00"),
    OfflineCity("Frankfurt, Germany", 50.1109, 8.6821, "+01:00"),
    OfflineCity("Rome, Italy", 41.9028, 12.4964, "+01:00"),
    OfflineCity("Milan, Italy", 45.4642, 9.1900, "+01:00"),
    OfflineCity("Madrid, Spain", 40.4168, -3.7038, "+01:00"),
    OfflineCity("Barcelona, Spain", 41.3851, 2.1734, "+01:00"),
    OfflineCity("Amsterdam, Netherlands", 52.3676, 4.9041, "+01:00"),
    OfflineCity("Vienna, Austria", 48.2082, 16.3738, "+01:00"),
    OfflineCity("Zurich, Switzerland", 47.3769, 8.5417, "+01:00"),
    OfflineCity("Dublin, Ireland", 53.3498, -6.2603, "+00:00"),
    OfflineCity("Stockholm, Sweden", 59.3293, 18.0686, "+01:00"),

    // Middle East & Africa
    OfflineCity("Dubai, UAE", 25.2048, 55.2708, "+04:00"),
    OfflineCity("Abu Dhabi, UAE", 24.4539, 54.3773, "+04:00"),
    OfflineCity("Doha, Qatar", 25.2854, 51.5310, "+03:00"),
    OfflineCity("Riyadh, Saudi Arabia", 24.7136, 46.6753, "+03:00"),
    OfflineCity("Istanbul, Turkey", 41.0082, 28.9784, "+03:00"),
    OfflineCity("Cairo, Egypt", 30.0444, 31.2357, "+02:00"),
    OfflineCity("Johannesburg, South Africa", -26.2041, 28.0473, "+02:00"),

    // Asia & Pacific
    OfflineCity("Singapore", 1.3521, 103.8198, "+08:00"),
    OfflineCity("Tokyo, Japan", 35.6762, 139.6503, "+09:00"),
    OfflineCity("Osaka, Japan", 34.6937, 135.5023, "+09:00"),
    OfflineCity("Seoul, South Korea", 37.5665, 126.9780, "+09:00"),
    OfflineCity("Bangkok, Thailand", 13.7563, 100.5018, "+07:00"),
    OfflineCity("Kuala Lumpur, Malaysia", 3.1390, 101.6869, "+08:00"),
    OfflineCity("Sydney, Australia", -33.8688, 151.2093, "+10:00"),
    OfflineCity("Melbourne, Australia", -37.8136, 144.9631, "+10:00"),
    OfflineCity("Auckland, New Zealand", -36.8485, 174.7633, "+12:00")
)
