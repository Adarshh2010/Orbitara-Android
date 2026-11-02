package com.orbitara.astrology.data

import android.content.Context
import com.orbitara.astrology.data.readables.LibraryCatalog

/** Offline discovery uses the same tropical view as the chart, and only the matching cache. */
internal object LibraryPersonalization {
    fun placements(context: Context, profile: UserProfile): Map<String, String> {
        val date = profile.birthDateOrNull() ?: return emptyMap()
        val chart = runCatching { ChartCacheManager.getChart(context, profile)?.westernView(date) }.getOrNull()
        val knownTime = !profile.hasUnknownBirthTime()
        return buildMap {
            // A date-only profile can support its selected Sun sign, but not a claimed Moon or Rising.
            profile.zodiacSign?.name?.let { put("Sun", it) }
            if (knownTime && chart != null) {
                chart.planets.filter { it.longitude.isFinite() && it.longitude != 0.0 }.forEach { planet ->
                    val body = if (planet.name.equals("Ascendant", true)) "Rising" else planet.name
                    if (LibraryCatalog.placementId(body, planet.rasiName) != null) put(body, planet.rasiName)
                }
            }
        }
    }
}
