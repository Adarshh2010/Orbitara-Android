package com.orbitara.astrology.notifications

import android.content.Context
import com.orbitara.astrology.data.UserProfile
import java.time.ZoneId
import java.time.ZonedDateTime

object NotificationScheduler {

    /**
     * Initializes all notification channels, schedules midnight rollover,
     * and sets up the 5 daily opportunity windows.
     */
    fun scheduleAll(context: Context) {
        NotificationChannels.createAllChannels(context)
        DailyNotificationManager.scheduleAllNotifications(context)
        // Sky events now arrive as the loop's Sky beat — once, on the day, inside the daily
        // budget — instead of three separate alarms per event that ignored every cap.
    }

    /**
     * Reschedules everything when timezone or system clock changes.
     */
    fun onTimeOrTimezoneChanged(context: Context) {
        scheduleAll(context)
    }

    /**
     * Resolves the current TimeWindow from the device's actual local clock or given local instant.
     */
    fun resolveCurrentLocalTimeWindow(now: ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault())): TimeWindow {
        val minutes = now.hour * 60 + now.minute
        return when {
            minutes in (7 * 60 + 30)..(11 * 60) -> TimeWindow.MORNING
            minutes in (11 * 60 + 1)..(15 * 60) -> TimeWindow.MIDDAY
            minutes in (15 * 60 + 1)..(18 * 60) -> TimeWindow.AFTERNOON
            minutes in (18 * 60 + 1)..(21 * 60) -> TimeWindow.EVENING
            minutes in (21 * 60 + 1)..(23 * 60 + 59) -> TimeWindow.NIGHT
            else -> TimeWindow.ANY
        }
    }

    /**
     * Core evaluation invoked whenever a scheduled slot or background opportunity triggers.
     * Evaluates candidates, filters by eligibility, scores them, personalizes, and dispatches.
     */
    fun evaluateAndDispatchOpportunity(
        context: Context,
        slotType: String,
        userProfile: UserProfile? = null,
        targetCategory: NotificationCategory? = null
    ): Boolean {
        // Step 1: Map slot to time window (falling back to current local wall clock window)
        val window = when (slotType) {
            DailyNotificationManager.TYPE_MORNING -> TimeWindow.MORNING
            DailyNotificationManager.TYPE_MORNING_TAROT -> TimeWindow.MORNING
            DailyNotificationManager.TYPE_COSMIC_WEATHER -> TimeWindow.MIDDAY
            DailyNotificationManager.TYPE_AFTERNOON_VENUS -> TimeWindow.AFTERNOON
            DailyNotificationManager.TYPE_EVENING_MARS -> TimeWindow.EVENING
            DailyNotificationManager.TYPE_NIGHT_JOURNAL -> TimeWindow.NIGHT
            else -> resolveCurrentLocalTimeWindow()
        }

        // Step 2: Query candidate templates
        val allTemplates = NotificationContentRepository.TEMPLATES
        val candidates = if (targetCategory != null) {
            allTemplates.filter { it.category == targetCategory }
        } else {
            allTemplates.filter { it.preferredWindow == window || it.preferredWindow == TimeWindow.ANY }
        }

        if (candidates.isEmpty()) {
            NotificationAnalytics.logSkipped("none", "none", "No candidate templates for window $window")
            return false
        }

        // Step 3: Evaluate candidates through Eligibility Engine and sort by score
        val eligibleList = mutableListOf<Pair<NotificationTemplate, Int>>()

        for (template in candidates) {
            val result = NotificationEligibilityEngine.evaluate(
                context = context,
                template = template,
                userProfile = userProfile,
                isRareCelestialEvent = (template.priority == NotificationPriority.HIGH),
                timingMatch = (template.preferredWindow == window || template.preferredWindow == TimeWindow.ANY)
            )

            when (result) {
                is EligibilityResult.Eligible -> {
                    eligibleList.add(Pair(template, result.score))
                    NotificationAnalytics.logEligible(template.id, template.category.name, result.score)
                }
                is EligibilityResult.Ineligible -> {
                    NotificationAnalytics.logSkipped(template.id, template.category.name, result.reason)
                }
            }
        }

        if (eligibleList.isEmpty()) {
            return false
        }

        // Step 4: Pick the highest scoring eligible template
        val chosenTemplate = eligibleList.maxByOrNull { it.second }?.first ?: return false

        // Step 5: Gather personalization context
        // "Your person" (not the compatibility tool's partner): the two are kept separate.
        com.orbitara.astrology.data.partner.YourPerson.load(context)
        val partner = com.orbitara.astrology.data.partner.YourPerson.current.value
        val profile = userProfile ?: com.orbitara.astrology.data.UserManager.loadProfile(context)
        val streak = com.orbitara.astrology.data.StreakManager.peekStreak(context)
        val privacyMode = NotificationPreferenceManager.getPrivacyMode(context)

        val personalizationContext = PersonalizationContext(
            userName = profile?.name,
            partnerName = partner?.name,
            zodiacSign = profile?.zodiacSign?.name,
            streakCount = streak.currentStreak,
            privacyMode = privacyMode
        )

        // Step 6: Personalize & Dispatch
        val personalized = NotificationPersonalizationEngine.personalize(
            template = chosenTemplate,
            context = personalizationContext
        )

        return NotificationComposer.dispatch(
            context = context,
            notification = personalized,
            template = chosenTemplate,
            sourceSlot = slotType
        )
    }

    /**
     * Immediately dispatches a high-relevance Love & Partner notification when a person is saved or updated.
     */
    fun dispatchLoveNotification(context: Context, partnerName: String) {
        val cleanName = partnerName.trim().ifBlank { "Your Person" }
        val template = NotificationContentRepository.TEMPLATES.firstOrNull { it.id == "rel_dynamic_layers" }
            ?: NotificationTemplate(
                id = "rel_partner_connected",
                category = NotificationCategory.RELATIONSHIP,
                title = "$cleanName + you.",
                body = "Your compatibility is ready. Ask where you two click, and where you clash.",
                deepLink = "orbitara://ask?prefill=Will%20$cleanName%20and%20I%20last%2C%20and%20where%20do%20we%20clash%3F",
                requiredContext = setOf(ContextRequirement.HAS_PARTNER)
            )

        val profile = com.orbitara.astrology.data.UserManager.loadProfile(context)
        val privacyMode = NotificationPreferenceManager.getPrivacyMode(context)
        val personalizationContext = PersonalizationContext(
            userName = profile?.name,
            partnerName = cleanName,
            zodiacSign = profile?.zodiacSign?.name,
            privacyMode = privacyMode
        )
        val personalized = NotificationPersonalizationEngine.personalize(
            template = template,
            context = personalizationContext
        )
        NotificationComposer.dispatch(
            context = context,
            notification = personalized,
            template = template,
            sourceSlot = "partner_saved"
        )
    }
}

