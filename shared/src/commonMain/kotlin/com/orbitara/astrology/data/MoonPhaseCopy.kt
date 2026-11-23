package com.orbitara.astrology.data

/** One day-rounding and wording rule for Today and Moon widgets on both platforms. */
object MoonPhaseCopy {
    private const val SYNODIC_MONTH = 29.530588853

    fun nextPhaseLine(ageDays: Double): String {
        val fullRaw = SYNODIC_MONTH / 2.0 - ageDays
        val toFull = if (fullRaw < 0.0) fullRaw + SYNODIC_MONTH else fullRaw
        val toNew = SYNODIC_MONTH - ageDays
        val name = if (toFull <= toNew) "Full Moon" else "New Moon"
        val days = kotlin.math.floor((if (toFull <= toNew) toFull else toNew) + 0.5).toInt()
        return when {
            days <= 0 -> "$name today"
            days == 1 -> "$name tomorrow"
            else -> "$name in $days days"
        }
    }
}
