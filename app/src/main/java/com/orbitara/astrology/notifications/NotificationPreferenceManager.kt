package com.orbitara.astrology.notifications

import android.content.Context
import android.content.SharedPreferences

enum class NotificationFrequencyMode {
    ALL,                // Receives all personalized opportunities (up to daily cap)
    PERSONALIZED_ONLY,  // Only highly relevant moments (daily reading, transits, partner)
    MINIMAL,            // At most 1 per day
    OFF                 // Silenced
}

enum class NotificationPrivacyMode {
    FULL,       // Shows personalized names (e.g. "Thinking about Sarah?")
    PRIVATE,    // Masks partner/crush name on lock screen (e.g. "Someone has been on your mind")
    MINIMAL     // Fully discreet lock screen preview ("Orbitara has something for you")
}

enum class NotificationSoundMode {
    ORBITARA_SOUND,     // Custom celestial chime
    SYSTEM_DEFAULT,     // Default Android notification chime
    SILENT              // Silent delivery
}

object NotificationPreferenceManager {
    private const val PREFS_NAME = "orbitara_notification_prefs_v2"

    private const val KEY_QUIET_HOURS_ENABLED = "pref_quiet_hours_enabled"
    private const val KEY_QUIET_START_HOUR = "pref_quiet_start_hour"
    private const val KEY_QUIET_START_MIN = "pref_quiet_start_min"
    private const val KEY_QUIET_END_HOUR = "pref_quiet_end_hour"
    private const val KEY_QUIET_END_MIN = "pref_quiet_end_min"

    private const val KEY_FREQUENCY_MODE = "pref_frequency_mode"
    private const val KEY_PRIVACY_MODE = "pref_privacy_mode"
    private const val KEY_SOUND_MODE = "pref_sound_mode"

    private const val KEY_CAT_DAILY = "pref_cat_daily"
    private const val KEY_CAT_RELATIONSHIPS = "pref_cat_relationships"
    private const val KEY_CAT_TAROT = "pref_cat_tarot"
    private const val KEY_CAT_CELESTIAL = "pref_cat_celestial"
    private const val KEY_CAT_ASK = "pref_cat_ask"
    private const val KEY_CAT_OFFERS = "pref_cat_offers"

    private const val KEY_MORNING_HOUR = "pref_morning_hour"
    private const val KEY_MORNING_MIN = "pref_morning_min"
    private const val KEY_EVENING_HOUR = "pref_evening_hour"
    private const val KEY_EVENING_MIN = "pref_evening_min"

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    // ── Local Notification Delivery Times ──────────────────────────────────────
    fun getMorningHour(context: Context): Int =
        getPrefs(context).getInt(KEY_MORNING_HOUR, 8) // 8:00 AM local time default

    fun getMorningMinute(context: Context): Int =
        getPrefs(context).getInt(KEY_MORNING_MIN, 0)

    fun setMorningTime(context: Context, hour: Int, minute: Int) {
        getPrefs(context).edit()
            .putInt(KEY_MORNING_HOUR, hour)
            .putInt(KEY_MORNING_MIN, minute)
            .apply()
        DailyNotificationManager.scheduleAllNotifications(context)
    }

    fun getEveningHour(context: Context): Int =
        getPrefs(context).getInt(KEY_EVENING_HOUR, 18) // 6:00 PM local time default

    fun getEveningMinute(context: Context): Int =
        getPrefs(context).getInt(KEY_EVENING_MIN, 0)

    fun setEveningTime(context: Context, hour: Int, minute: Int) {
        getPrefs(context).edit()
            .putInt(KEY_EVENING_HOUR, hour)
            .putInt(KEY_EVENING_MIN, minute)
            .apply()
        DailyNotificationManager.scheduleAllNotifications(context)
    }

    // ── Quiet Hours ─────────────────────────────────────────────────────────────
    fun isQuietHoursEnabled(context: Context): Boolean =
        getPrefs(context).getBoolean(KEY_QUIET_HOURS_ENABLED, true)

    fun setQuietHoursEnabled(context: Context, enabled: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_QUIET_HOURS_ENABLED, enabled).apply()
    }

    fun getQuietStartHour(context: Context): Int =
        getPrefs(context).getInt(KEY_QUIET_START_HOUR, 22) // 10 PM default

    fun getQuietStartMinute(context: Context): Int =
        getPrefs(context).getInt(KEY_QUIET_START_MIN, 30)

    fun getQuietEndHour(context: Context): Int =
        getPrefs(context).getInt(KEY_QUIET_END_HOUR, 6) // 6:45 AM default: the 7am glance must not be held back

    fun getQuietEndMinute(context: Context): Int =
        getPrefs(context).getInt(KEY_QUIET_END_MIN, 45)

    fun setQuietHours(
        context: Context,
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int
    ) {
        getPrefs(context).edit()
            .putInt(KEY_QUIET_START_HOUR, startHour)
            .putInt(KEY_QUIET_START_MIN, startMinute)
            .putInt(KEY_QUIET_END_HOUR, endHour)
            .putInt(KEY_QUIET_END_MIN, endMinute)
            .apply()
    }

    /**
     * Pure function to determine if a given time falls inside the quiet hours window.
     * Handles overnight spanning (e.g. 22:30 -> 07:30).
     */
    fun isTimeInQuietHours(
        currentHour: Int,
        currentMinute: Int,
        startHour: Int = 22,
        startMinute: Int = 30,
        endHour: Int = 7,
        endMinute: Int = 30
    ): Boolean {
        val currentTotal = currentHour * 60 + currentMinute
        val startTotal = startHour * 60 + startMinute
        val endTotal = endHour * 60 + endMinute

        return if (startTotal < endTotal) {
            currentTotal in startTotal until endTotal
        } else {
            // Spans overnight (e.g. 22:30 to 07:30)
            currentTotal >= startTotal || currentTotal < endTotal
        }
    }

    fun isCurrentlyInQuietHours(context: Context): Boolean {
        if (!isQuietHoursEnabled(context)) return false
        val now = java.time.ZonedDateTime.now(java.time.ZoneId.systemDefault())
        return isTimeInQuietHours(
            currentHour = now.hour,
            currentMinute = now.minute,
            startHour = getQuietStartHour(context),
            startMinute = getQuietStartMinute(context),
            endHour = getQuietEndHour(context),
            endMinute = getQuietEndMinute(context)
        )
    }

    // ── Modes ───────────────────────────────────────────────────────────────────
    fun getFrequencyMode(context: Context): NotificationFrequencyMode {
        val name = getPrefs(context).getString(KEY_FREQUENCY_MODE, NotificationFrequencyMode.ALL.name)
        return runCatching { NotificationFrequencyMode.valueOf(name ?: "") }.getOrDefault(NotificationFrequencyMode.ALL)
    }

    fun setFrequencyMode(context: Context, mode: NotificationFrequencyMode) {
        getPrefs(context).edit().putString(KEY_FREQUENCY_MODE, mode.name).apply()
    }

    fun getPrivacyMode(context: Context): NotificationPrivacyMode {
        val name = getPrefs(context).getString(KEY_PRIVACY_MODE, NotificationPrivacyMode.PRIVATE.name)
        return runCatching { NotificationPrivacyMode.valueOf(name ?: "") }.getOrDefault(NotificationPrivacyMode.PRIVATE)
    }

    fun setPrivacyMode(context: Context, mode: NotificationPrivacyMode) {
        getPrefs(context).edit().putString(KEY_PRIVACY_MODE, mode.name).apply()
    }

    fun getSoundMode(context: Context): NotificationSoundMode {
        val name = getPrefs(context).getString(KEY_SOUND_MODE, NotificationSoundMode.ORBITARA_SOUND.name)
        return runCatching { NotificationSoundMode.valueOf(name ?: "") }.getOrDefault(NotificationSoundMode.ORBITARA_SOUND)
    }

    fun setSoundMode(context: Context, mode: NotificationSoundMode) {
        getPrefs(context).edit().putString(KEY_SOUND_MODE, mode.name).apply()
    }

    // ── Category Toggles ────────────────────────────────────────────────────────
    fun isCategoryEnabled(context: Context, category: NotificationCategory): Boolean {
        if (getFrequencyMode(context) == NotificationFrequencyMode.OFF) return false
        val prefs = getPrefs(context)
        return when (category) {
            NotificationCategory.HOROSCOPE,
            NotificationCategory.DAILY_CARD,
            NotificationCategory.WEEKLY -> prefs.getBoolean(KEY_CAT_DAILY, true)

            NotificationCategory.RELATIONSHIP,
            NotificationCategory.COMPATIBILITY -> prefs.getBoolean(KEY_CAT_RELATIONSHIPS, true)

            NotificationCategory.TAROT -> prefs.getBoolean(KEY_CAT_TAROT, true)
            NotificationCategory.CELESTIAL -> prefs.getBoolean(KEY_CAT_CELESTIAL, true)
            NotificationCategory.ASK -> prefs.getBoolean(KEY_CAT_ASK, true)

            NotificationCategory.PRO,
            NotificationCategory.NATAL_PDF,
            NotificationCategory.YOUR_2027 -> prefs.getBoolean(KEY_CAT_OFFERS, true)

            NotificationCategory.NATAL,
            NotificationCategory.STREAK,
            NotificationCategory.REENGAGEMENT,
            NotificationCategory.DISCOVERY -> true
        }
    }

    fun setCategoryEnabled(context: Context, category: NotificationCategory, enabled: Boolean) {
        val key = when (category) {
            NotificationCategory.HOROSCOPE,
            NotificationCategory.DAILY_CARD,
            NotificationCategory.WEEKLY -> KEY_CAT_DAILY
            NotificationCategory.RELATIONSHIP,
            NotificationCategory.COMPATIBILITY -> KEY_CAT_RELATIONSHIPS
            NotificationCategory.TAROT -> KEY_CAT_TAROT
            NotificationCategory.CELESTIAL -> KEY_CAT_CELESTIAL
            NotificationCategory.ASK -> KEY_CAT_ASK
            NotificationCategory.PRO,
            NotificationCategory.NATAL_PDF,
            NotificationCategory.YOUR_2027 -> KEY_CAT_OFFERS
            else -> return
        }
        getPrefs(context).edit().putBoolean(key, enabled).apply()
    }
}
