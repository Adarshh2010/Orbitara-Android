package com.orbitara.astrology.ui.premium

import com.orbitara.astrology.notifications.TrialReminder
import com.orbitara.astrology.utils.ReviewPrompter
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The onboarding trial promo, its trial reminder and when a review may be asked for. */
class TrialPromoTest {
    private val today = LocalDate.of(2026, 11, 23)

    @Test fun termsComeFromTheStoreTrialInTheStoreCurrency() {
        val us = trialTerms(3, "DAY", "$59.99/year", "USD", today, Locale.US)!!
        assertEquals(3, us.days)
        assertEquals("$0", us.dueToday)
        assertEquals("Nov 26", us.billingDate)
        assertEquals("£0", trialTerms(3, "DAY", "£49.99/year", "GBP", today, Locale.UK)!!.dueToday)
        assertTrue(trialTerms(3, "DAY", "₹1,999.00/year", "INR", today, Locale("en", "IN"))!!.dueToday.contains("0"))
        // No promo without a day-counted trial of at least two days, or without a price.
        assertNull(trialTerms(1, "WEEK", "$59.99/year", "USD", today, Locale.US))
        assertNull(trialTerms(1, "DAY", "$59.99/year", "USD", today, Locale.US))
        assertNull(trialTerms(3, "DAY", null, "USD", today, Locale.US))
        assertNull(trialTerms(3, "DAY", "$59.99/year", "XYZ1", today, Locale.US))
    }

    @Test fun theTimelineIsTodayTheReminderAndTheFirstCharge() {
        val steps = trialTimeline(trialTerms(3, "DAY", "$59.99/year", "USD", today, Locale.US)!!)
        assertEquals(listOf("Today", "Day 2", "Day 3"), steps.map { it.day })
        assertEquals("Full access to all of Pro, for $0.", steps[0].detail)
        assertEquals("$59.99 for the year, from Nov 26.", steps[2].detail)
    }

    @Test fun theRenewalLineIsPositiveAndNeverSaysCancelBefore() {
        val terms = trialTerms(3, "DAY", "$59.99/year", "USD", today, Locale.US)!!
        val copy = (trialTimeline(terms).flatMap { listOf(it.title, it.detail) } + trialDisclosure(terms) +
            TrialReminder.title() + TrialReminder.body("Nov 26", "$59.99")).joinToString(" ")
        assertEquals("Free for 3 days, then $59.99/year from Nov 26. Renews automatically. Cancel anytime in Google Play.", trialDisclosure(terms))
        assertFalse(Regex("cancel (?:before|by)|before you(?:'|’)re charged|don(?:'|’)t forget", RegexOption.IGNORE_CASE).containsMatchIn(copy))
        assertFalse(Regex("\\bAI\\b").containsMatchIn(copy))
    }

    @Test fun theReminderComesTheDayBeforeAndNeverBeforeNoon() {
        val zone = ZoneId.of("Europe/London")
        fun at(hour: Int) = ZonedDateTime.of(2026, 11, 23, hour, 30, 0, 0, zone).toInstant().toEpochMilli()
        val evening = TrialReminder.reminderAt(at(19), 3, zone)!!
        assertEquals(ZonedDateTime.of(2026, 11, 25, 19, 30, 0, 0, zone).toInstant().toEpochMilli(), evening)
        val morning = TrialReminder.reminderAt(at(8), 3, zone)!!
        assertEquals(ZonedDateTime.of(2026, 11, 25, 12, 0, 0, 0, zone).toInstant().toEpochMilli(), morning)
        assertNull(TrialReminder.reminderAt(at(8), 1, zone))
    }

    @Test fun aReviewIsAskedOncePerVersionNeverAtFirstOpenOrAfterASetback() {
        val day = 86_400_000L
        val installed = 1_790_000_000_000L
        val now = installed + 10 * 60_000L
        assertTrue(ReviewPrompter.allowed(now, installed, 0L, "", "2.4.0", 0L))
        // Never as the app first opens.
        assertFalse(ReviewPrompter.allowed(installed + 60_000L, installed, 0L, "", "2.4.0", 0L))
        // Once per version, and a month apart.
        assertFalse(ReviewPrompter.allowed(installed + 90 * day, installed, installed + day, "2.4.0", "2.4.0", 0L))
        assertFalse(ReviewPrompter.allowed(installed + 20 * day, installed, installed + day, "2.4.0", "2.4.1", 0L))
        assertTrue(ReviewPrompter.allowed(installed + 40 * day, installed, installed + day, "2.4.0", "2.4.1", 0L))
        // Not for half an hour after an error or a closed paywall.
        assertFalse(ReviewPrompter.allowed(now, installed, 0L, "", "2.4.0", now - 5 * 60_000L))
        assertTrue(ReviewPrompter.allowed(now, installed, 0L, "", "2.4.0", now - 31 * 60_000L))
    }
}
