package com.orbitara.astrology.notifications

import android.content.Context
import android.content.SharedPreferences
import com.orbitara.astrology.data.SubscriptionManager
import java.time.LocalDate
import java.time.ZoneId

data class ScoringFactors(
    val relevanceScore: Int = 20,       // 0..30 (based on user feature usage / profile data)
    val timingScore: Int = 20,          // 0..25 (matches current preferred slot window)
    val noveltyScore: Int = 15,         // 0..20 (template not seen recently)
    val engagementScore: Int = 15,      // 0..15 (user opens notifications historically)
    val eventImportance: Int = 0,       // 0..20 (rare celestial event = 20)
    val recentNotificationPenalty: Int = 0, // 0..40 (penalizes if sent within past few hours)
    val repetitionPenalty: Int = 0,     // 0..30 (penalizes if same category recently sent)
    val dismissalPenalty: Int = 0,      // 0..25 (penalizes if user dismissed recently)
    val quietHourPenalty: Int = 0       // 100 if inside quiet hours
) {
    fun calculateTotalScore(): Int {
        val positive = relevanceScore + timingScore + noveltyScore + engagementScore + eventImportance
        val penalty = recentNotificationPenalty + repetitionPenalty + dismissalPenalty + quietHourPenalty
        return (positive - penalty).coerceAtLeast(0)
    }
}

object NotificationFrequencyController {

    private const val PREFS_NAME = "orbitara_frequency_prefs"

    private const val KEY_LAST_SENT_TIME = "last_notification_sent_time"
    private const val KEY_LAST_CATEGORY = "last_notification_category"
    private const val KEY_LAST_TEMPLATE_ID = "last_notification_template_id"
    private const val KEY_DAILY_COUNT = "daily_sent_count"
    private const val KEY_LAST_COUNT_DAY = "daily_sent_day_of_year"
    private const val KEY_CONSECUTIVE_DISMISSALS = "consecutive_dismissals"

    // Global minimum spacing between notifications: 2.5 hours (150 minutes)
    const val GLOBAL_COOLDOWN_MS = 2 * 60 * 60 * 1000L + 30 * 60 * 1000L // 2.5 hours

    // Minimum score required to justify interrupting the user
    const val MINIMUM_DISPATCH_SCORE = 50

    private fun getPrefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Resets the daily counter if a new day has arrived.
     */
    private fun ensureDailyCountFresh(prefs: SharedPreferences) {
        val today = LocalDate.now(ZoneId.systemDefault()).dayOfYear
        val savedDay = prefs.getInt(KEY_LAST_COUNT_DAY, -1)
        if (today != savedDay) {
            prefs.edit()
                .putInt(KEY_LAST_COUNT_DAY, today)
                .putInt(KEY_DAILY_COUNT, 0)
                .apply()
        }
    }

    fun getDailySentCount(context: Context): Int {
        val prefs = getPrefs(context)
        ensureDailyCountFresh(prefs)
        return prefs.getInt(KEY_DAILY_COUNT, 0)
    }

    fun recordNotificationSent(context: Context, template: NotificationTemplate) {
        val prefs = getPrefs(context)
        ensureDailyCountFresh(prefs)
        val currentCount = prefs.getInt(KEY_DAILY_COUNT, 0)
        val now = System.currentTimeMillis()

        prefs.edit()
            .putLong(KEY_LAST_SENT_TIME, now)
            .putString(KEY_LAST_CATEGORY, template.category.name)
            .putString(KEY_LAST_TEMPLATE_ID, template.id)
            .putLong("template_last_sent_${template.id}", now)
            .putLong("category_last_sent_${template.category.name}", now)
            .putInt(KEY_DAILY_COUNT, currentCount + 1)
            .apply()
    }

    fun recordNotificationDismissed(context: Context) {
        val prefs = getPrefs(context)
        val current = prefs.getInt(KEY_CONSECUTIVE_DISMISSALS, 0)
        prefs.edit().putInt(KEY_CONSECUTIVE_DISMISSALS, current + 1).apply()
    }

    fun recordNotificationOpened(context: Context) {
        val prefs = getPrefs(context)
        prefs.edit().putInt(KEY_CONSECUTIVE_DISMISSALS, 0).apply()
    }

    /**
     * Returns true if the global cooldown (2.5 hours) has elapsed since the last notification.
     * High/Critical priority notifications bypass this rule.
     */
    fun isGlobalCooldownSatisfied(context: Context, priority: NotificationPriority): Boolean {
        if (priority == NotificationPriority.CRITICAL || priority == NotificationPriority.HIGH) {
            return true
        }
        val lastSent = getPrefs(context).getLong(KEY_LAST_SENT_TIME, 0L)
        val elapsed = System.currentTimeMillis() - lastSent
        return elapsed >= GLOBAL_COOLDOWN_MS
    }

    /**
     * Checks if this specific template is still in its individual cooldown.
     */
    fun isTemplateCooldownSatisfied(context: Context, template: NotificationTemplate): Boolean {
        val lastSent = getPrefs(context).getLong("template_last_sent_${template.id}", 0L)
        if (lastSent == 0L) return true
        val cooldownMs = template.cooldownHours * 60 * 60 * 1000L
        return (System.currentTimeMillis() - lastSent) >= cooldownMs
    }

    /**
     * Checks whether the user has already reached their allowed daily cap.
     */
    fun isDailyCapReached(context: Context, priority: NotificationPriority): Boolean {
        val count = getDailySentCount(context)
        val mode = NotificationPreferenceManager.getFrequencyMode(context)

        val maxAllowed = when (mode) {
            NotificationFrequencyMode.ALL -> if (priority == NotificationPriority.HIGH || priority == NotificationPriority.CRITICAL) 5 else 3
            NotificationFrequencyMode.PERSONALIZED_ONLY -> if (priority == NotificationPriority.HIGH || priority == NotificationPriority.CRITICAL) 4 else 2
            NotificationFrequencyMode.MINIMAL -> 1
            NotificationFrequencyMode.OFF -> 0
        }
        return count >= maxAllowed
    }

    /**
     * Anti-upsell guard: Prevents promoting products the user already owns.
     */
    fun isMonetizationAllowed(context: Context, category: NotificationCategory): Boolean {
        return when (category) {
            NotificationCategory.PRO -> {
                // Never sell Pro to an active subscriber
                !SubscriptionManager.isProUser.value
            }
            NotificationCategory.COMPATIBILITY -> {
                // Check if user has unlocked the compatibility report
                !hasPurchasedCompatibility(context)
            }
            NotificationCategory.NATAL_PDF -> {
                // Check if user has unlocked the natal chart report / PDF
                !SubscriptionManager.hasNatalChartAccess
            }
            NotificationCategory.YOUR_2027 -> {
                !hasPurchasedYear2027(context)
            }
            else -> true
        }
    }

    private fun hasPurchasedCompatibility(context: Context): Boolean {
        return context.getSharedPreferences("orbitara_purchases_prefs", Context.MODE_PRIVATE)
            .getBoolean("purchased_compatibility_report", false)
    }

    private fun hasPurchasedYear2027(context: Context): Boolean {
        return context.getSharedPreferences("orbitara_purchases_prefs", Context.MODE_PRIVATE)
            .getBoolean("purchased_year_2027", false)
    }

    /**
     * Computes the dynamic frequency and relevance score for an opportunity.
     */
    fun evaluateScore(
        context: Context,
        template: NotificationTemplate,
        isTimingMatch: Boolean,
        isRareCelestialEvent: Boolean = false
    ): Int {
        val prefs = getPrefs(context)
        val now = System.currentTimeMillis()
        val lastSent = prefs.getLong(KEY_LAST_SENT_TIME, 0L)
        val elapsedMinutes = (now - lastSent) / (60 * 1000)

        val recentPenalty = when {
            elapsedMinutes < 60 -> 40
            elapsedMinutes < 120 -> 25
            elapsedMinutes < 180 -> 10
            else -> 0
        }

        val lastCat = prefs.getString(KEY_LAST_CATEGORY, null)
        val repetitionPenalty = if (lastCat == template.category.name) 20 else 0

        val dismissals = prefs.getInt(KEY_CONSECUTIVE_DISMISSALS, 0)
        val dismissalPenalty = (dismissals * 10).coerceAtMost(25)

        val inQuiet = if (NotificationPreferenceManager.isCurrentlyInQuietHours(context)) 100 else 0

        val factors = ScoringFactors(
            relevanceScore = 25,
            timingScore = if (isTimingMatch) 20 else 10,
            noveltyScore = if (isTemplateCooldownSatisfied(context, template)) 20 else 0,
            engagementScore = if (dismissals == 0) 15 else 5,
            eventImportance = if (isRareCelestialEvent) 20 else 0,
            recentNotificationPenalty = recentPenalty,
            repetitionPenalty = repetitionPenalty,
            dismissalPenalty = dismissalPenalty,
            quietHourPenalty = inQuiet
        )

        return factors.calculateTotalScore()
    }
}
