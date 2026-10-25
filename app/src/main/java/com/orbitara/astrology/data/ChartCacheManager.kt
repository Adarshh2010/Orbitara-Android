package com.orbitara.astrology.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest

object ChartCacheManager {
    @Volatile private var applicationContext: Context? = null
    fun initialize(context: Context) { applicationContext = context.applicationContext }
    fun restore(profile: UserProfile): NatalChartData? = applicationContext?.let { getChart(it, profile) }
    fun persist(profile: UserProfile, chart: NatalChartData) {
        applicationContext?.let { saveChart(it, profile, chart) }
    }

    internal fun savedLocation(key: String): GeoCoordinates? = applicationContext?.let { context ->
        runCatching {
            getPrefs(context).getString("location_${digest(key)}", null)?.let {
                Json.decodeFromString<GeoCoordinates>(it)
            }
        }.getOrNull()
    }
    internal fun saveLocation(key: String, coordinates: GeoCoordinates) {
        applicationContext?.let { context ->
            runCatching { getPrefs(context).edit().putString("location_${digest(key)}", Json.encodeToString(coordinates)).apply() }
        }
    }
    private fun digest(value: String) = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray()).joinToString("") { "%02x".format(it) }
    private const val PREF_NAME = "chart_cache_prefs"
    private const val KEY_NATAL_CHART = "cached_natal_chart"

    @Volatile
    private var cachedPrefs: SharedPreferences? = null

    private fun getPrefs(context: Context): SharedPreferences {
        cachedPrefs?.let { return it }
        return synchronized(this) {
            cachedPrefs ?: createPrefs(context).also { cachedPrefs = it }
        }
    }

    private fun createPrefs(context: Context): SharedPreferences {
        return try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                PREF_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Throwable) {
            try {
                context.deleteSharedPreferences(PREF_NAME)
                val masterKey = MasterKey.Builder(context)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build()
                EncryptedSharedPreferences.create(
                    context,
                    PREF_NAME,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
                )
            } catch (e2: Throwable) {
                context.getSharedPreferences("${PREF_NAME}_fallback", Context.MODE_PRIVATE)
            }
        }
    }

    fun saveChart(context: Context, userProfile: UserProfile, chart: NatalChartData) {
        // Refuse to store a chart with no positions in it.
        //
        // The cache key is derived from the birth details, so once a bad chart is written under
        // it there is nothing to make it expire — it is served for that user forever. A chart
        // that reached here carrying no longitudes was previously cached exactly like a real
        // one, which is how a hardcoded fallback ("Sun in Leo" for everybody, every placement
        // defaulting to longitude 0.0) outlived the code that produced it and kept being drawn
        // long after that code was deleted.
        if (!chart.hasRealPositions()) return

        try {
            val jsonStr = Json.encodeToString(chart)
            getPrefs(context).edit().putString(cacheKey(userProfile), jsonStr).apply()
        } catch (e: Exception) {
        }
    }

    fun getChart(context: Context, userProfile: UserProfile): NatalChartData? {
        val jsonStr = getPrefs(context).getString(cacheKey(userProfile), null) ?: return null
        val chart = try {
            Json.decodeFromString<NatalChartData>(jsonStr)
        } catch (e: Exception) {
            null
        } ?: return null

        // Checked on read as well as on write, because the write guard only protects charts
        // cached from now on. Every device that already stored a positionless chart still holds
        // it, and without this they would keep seeing it. Dropping the entry means the next
        // read re-casts the chart properly.
        if (!chart.hasRealPositions() || chart.calculation?.isReusable() == false) {
            getPrefs(context).edit().remove(cacheKey(userProfile)).apply()
            return null
        }
        return chart
    }

    /**
     * Whether this chart actually carries computed positions.
     *
     * Every body sitting at exactly 0.0000° is not a chart — it is a set of default values. No
     * real cast produces it: the odds of even one body landing exactly on 0° Aries to four
     * decimals are negligible, let alone all of them. So this is a reliable signature of
     * placeholder data, and it is the property the wheel actually depends on, since it plots by
     * longitude and stacks bodies that share one.
     *
     * The Ascendant is excluded from the test. It is resolved by name elsewhere when its own
     * longitude is missing, so a chart can legitimately name a rising sign while carrying no
     * ascendant longitude — that is a chart with a real ascendant and nothing else, which this
     * should still reject.
     */
    private fun NatalChartData.hasRealPositions(): Boolean =
        planets.any { body ->
            !body.name.equals("Ascendant", ignoreCase = true) &&
                body.longitude != 0.0 &&
                body.longitude.isFinite()
        }

    private fun cacheKey(userProfile: UserProfile): String {
        val rawKey = listOf(
            com.orbitara.astrology.BuildConfig.VERSION_CODE.toString(),
            userProfile.birthYear,
            userProfile.birthMonth.toString(),
            userProfile.birthDay.toString(),
            userProfile.birthTime.trim(),
            userProfile.birthPlace.trim().lowercase()
        ).joinToString("|")

        val digest = MessageDigest.getInstance("SHA-256")
            .digest(rawKey.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

        return "${KEY_NATAL_CHART}_$digest"
    }

    fun clearCache(context: Context) {
        getPrefs(context).edit().clear().apply()
    }
}
