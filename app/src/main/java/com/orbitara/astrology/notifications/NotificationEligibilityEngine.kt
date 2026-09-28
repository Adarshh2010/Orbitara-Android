package com.orbitara.astrology.notifications

import android.content.Context
import com.orbitara.astrology.data.DeepLinkTab
import com.orbitara.astrology.data.PartnerManager
import com.orbitara.astrology.data.StreakManager
import com.orbitara.astrology.data.UserManager
import com.orbitara.astrology.data.UserProfile

sealed class EligibilityResult {
    data class Eligible(val score: Int) : EligibilityResult()
    data class Ineligible(val reason: String) : EligibilityResult()
}

object NotificationEligibilityEngine {

    /**
     * Currently active foreground tab in the app, tracked to avoid interrupting a user
     * who is already looking at the exact same screen.
     */
    var activeForegroundTab: DeepLinkTab? = null
    var isAppInForeground: Boolean = false

    /**
     * The complete 12-step eligibility evaluation.
     */
    fun evaluate(
        context: Context,
        template: NotificationTemplate,
        userProfile: UserProfile? = null,
        isRareCelestialEvent: Boolean = false,
        timingMatch: Boolean = true
    ): EligibilityResult {
        // Step 1: Permission check
        if (!NotificationPermissionManager.hasNotificationPermission(context)) {
            return EligibilityResult.Ineligible("POST_NOTIFICATIONS permission not granted")
        }

        // Step 2: Category preference check
        if (!NotificationPreferenceManager.isCategoryEnabled(context, template.category)) {
            return EligibilityResult.Ineligible("Category ${template.category} disabled by user preference")
        }

        // Step 3: Quiet hours check
        if (NotificationPreferenceManager.isCurrentlyInQuietHours(context)) {
            return EligibilityResult.Ineligible("Currently inside quiet hours")
        }

        // Step 4: Daily cap check
        if (NotificationFrequencyController.isDailyCapReached(context, template.priority)) {
            return EligibilityResult.Ineligible("Daily notification cap reached")
        }

        // Step 5: Global cooldown check (2.5 hours minimum spacing)
        if (!NotificationFrequencyController.isGlobalCooldownSatisfied(context, template.priority)) {
            return EligibilityResult.Ineligible("Global 2.5-hour spacing cooldown active")
        }

        // Step 6: Template cooldown check
        if (!NotificationFrequencyController.isTemplateCooldownSatisfied(context, template)) {
            return EligibilityResult.Ineligible("Template cooldown not yet elapsed for ${template.id}")
        }

        // Step 7: In-app foreground suppression
        if (isAppInForeground) {
            val conflictingTab = when (template.category) {
                NotificationCategory.TAROT -> DeepLinkTab.Tarot
                NotificationCategory.ASK -> DeepLinkTab.Ask
                NotificationCategory.HOROSCOPE, NotificationCategory.DAILY_CARD -> DeepLinkTab.Home
                NotificationCategory.COMPATIBILITY, NotificationCategory.RELATIONSHIP -> DeepLinkTab.Explore
                else -> null
            }
            if (conflictingTab != null && activeForegroundTab == conflictingTab) {
                return EligibilityResult.Ineligible("User is currently viewing the active screen")
            }
        }

        // Step 8: Context requirement checks
        val profile = userProfile ?: UserManager.loadProfile(context)
        for (req in template.requiredContext) {
            when (req) {
                ContextRequirement.HAS_PARTNER -> {
                    com.orbitara.astrology.data.partner.YourPerson.load(context)
                    if (com.orbitara.astrology.data.partner.YourPerson.current.value == null) {
                        return EligibilityResult.Ineligible("Template requires a registered partner")
                    }
                }
                ContextRequirement.HAS_NATAL -> {
                    if (profile == null || profile.birthDay <= 0 || profile.birthMonth <= 0) {
                        return EligibilityResult.Ineligible("Template requires birth date details")
                    }
                }
                ContextRequirement.HAS_STREAK -> {
                    val streak = StreakManager.peekStreak(context)
                    if (streak.currentStreak < 2) {
                        return EligibilityResult.Ineligible("Template requires active habit streak >= 2")
                    }
                }
                ContextRequirement.NON_PRO -> {
                    if (!NotificationFrequencyController.isMonetizationAllowed(context, NotificationCategory.PRO)) {
                        return EligibilityResult.Ineligible("User is already a Pro subscriber")
                    }
                }
                ContextRequirement.NON_BOUGHT_REPORT -> {
                    if (!NotificationFrequencyController.isMonetizationAllowed(context, NotificationCategory.COMPATIBILITY)) {
                        return EligibilityResult.Ineligible("User already owns Compatibility Report")
                    }
                }
                ContextRequirement.NON_BOUGHT_PDF -> {
                    if (!NotificationFrequencyController.isMonetizationAllowed(context, NotificationCategory.NATAL_PDF)) {
                        return EligibilityResult.Ineligible("User already unlocked Natal Chart PDF")
                    }
                }
                ContextRequirement.NON_BOUGHT_2027 -> {
                    if (!NotificationFrequencyController.isMonetizationAllowed(context, NotificationCategory.YOUR_2027)) {
                        return EligibilityResult.Ineligible("User already owns Your 2027")
                    }
                }
            }
        }

        // Step 9: General monetization check
        if (!NotificationFrequencyController.isMonetizationAllowed(context, template.category)) {
            return EligibilityResult.Ineligible("Monetization guard suppressed upsell")
        }

        // Step 10: Deep link validity
        if (template.deepLink.isBlank() || !template.deepLink.startsWith("orbitara://")) {
            return EligibilityResult.Ineligible("Malformed deep link")
        }

        // Step 11: Dynamic relevance & frequency score
        val score = NotificationFrequencyController.evaluateScore(
            context = context,
            template = template,
            isTimingMatch = timingMatch,
            isRareCelestialEvent = isRareCelestialEvent
        )
        if (score < NotificationFrequencyController.MINIMUM_DISPATCH_SCORE) {
            return EligibilityResult.Ineligible("Score $score below dispatch threshold ${NotificationFrequencyController.MINIMUM_DISPATCH_SCORE}")
        }

        // Step 12: Eligible!
        return EligibilityResult.Eligible(score)
    }
}
