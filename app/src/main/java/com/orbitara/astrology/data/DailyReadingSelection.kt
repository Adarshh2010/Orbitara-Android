package com.orbitara.astrology.data

import android.content.Context

enum class DailyReadingBasis(val label: String) { SUN("Sun"), MOON("Moon"), RISING("Rising") }

/** One saved choice for Today, preloading and the morning notification. */
object DailyReadingSelection {
    fun load(context: Context): DailyReadingBasis {
        val prefs = context.getSharedPreferences("orbitara_today", Context.MODE_PRIVATE)
        return prefs.getString("read_basis", null)?.let { saved ->
            DailyReadingBasis.entries.firstOrNull { it.name == saved }
        } ?: if (prefs.getBoolean("read_rising", false)) DailyReadingBasis.RISING else DailyReadingBasis.SUN
    }

    fun save(context: Context, basis: DailyReadingBasis) {
        context.getSharedPreferences("orbitara_today", Context.MODE_PRIVATE).edit()
            .putString("read_basis", basis.name)
            .putBoolean("read_rising", basis == DailyReadingBasis.RISING)
            .apply()
    }

    fun availableSigns(sun: String?, moon: String?, rising: String?): Map<DailyReadingBasis, ZodiacSign> =
        listOf(DailyReadingBasis.SUN to sun, DailyReadingBasis.MOON to moon, DailyReadingBasis.RISING to rising)
            .mapNotNull { (basis, name) ->
                zodiacSigns.firstOrNull { it.name.equals(name, ignoreCase = true) }?.let { basis to it }
            }.toMap()

    fun signs(context: Context, profile: UserProfile): Map<DailyReadingBasis, ZodiacSign> {
        val big = runCatching { WesternBigThree.of(context, profile) }.getOrNull()
        return availableSigns(profile.zodiacSign?.name, big?.moon, big?.rising)
    }

    /**
     * Where the day's practical picks come from (Wear, Try, Not today, the one thing to do,
     * mood and number): always the Sun reading, whichever lens is open. Sun, Moon and Rising
     * read the day differently, but a reader asking "what do I wear?" gets one answer.
     */
    fun picksSign(context: Context, profile: UserProfile): ZodiacSign? =
        signs(context, profile)[DailyReadingBasis.SUN] ?: profile.zodiacSign
}
