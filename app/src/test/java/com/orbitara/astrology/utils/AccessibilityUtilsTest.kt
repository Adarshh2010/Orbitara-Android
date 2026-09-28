package com.orbitara.astrology.utils

import org.junit.Assert.*
import org.junit.Test

class AccessibilityUtilsTest {
    
    @Test
    fun `formatZodiacForA11y formats correctly`() {
        val result = AccessibilityUtils.formatZodiacForA11y("♈", "Aries")
        assertEquals("Aries zodiac sign", result)
    }
    
    @Test
    fun `formatDateForA11y formats correctly`() {
        val result = AccessibilityUtils.formatDateForA11y(15, 3, "1990")
        assertEquals("March 15, 1990", result)
    }
    
    @Test
    fun `formatTimeForA11y formats AM time correctly`() {
        val result = AccessibilityUtils.formatTimeForA11y("09:30")
        assertEquals("9 30 AM", result)
    }
    
    @Test
    fun `formatTimeForA11y formats PM time correctly`() {
        val result = AccessibilityUtils.formatTimeForA11y("14:45")
        assertEquals("2 45 PM", result)
    }
    
    @Test
    fun `formatTimeForA11y handles midnight correctly`() {
        val result = AccessibilityUtils.formatTimeForA11y("00:00")
        assertEquals("12 0 AM", result)
    }
    
    @Test
    fun `formatTimeForA11y handles noon correctly`() {
        val result = AccessibilityUtils.formatTimeForA11y("12:00")
        assertEquals("12 0 PM", result)
    }
    
    @Test
    fun `formatPercentageForA11y formats correctly`() {
        assertEquals("75 percent", AccessibilityUtils.formatPercentageForA11y(0.75f))
        assertEquals("100 percent", AccessibilityUtils.formatPercentageForA11y(1.0f))
        assertEquals("0 percent", AccessibilityUtils.formatPercentageForA11y(0.0f))
    }
    
    // The balance is called questions on every surface the user meets, so a screen reader must
    // say the same word the screen shows.
    @Test
    fun `formatQuestionsForA11y handles singular`() {
        val result = AccessibilityUtils.formatQuestionsForA11y(1)
        assertEquals("1 question", result)
    }
    
    @Test
    fun `formatQuestionsForA11y handles plural`() {
        val result = AccessibilityUtils.formatQuestionsForA11y(50)
        assertEquals("50 questions", result)
    }
    
    @Test
    fun `formatStreakForA11y handles singular`() {
        val result = AccessibilityUtils.formatStreakForA11y(1)
        assertEquals("1 day streak", result)
    }
    
    @Test
    fun `formatStreakForA11y handles plural`() {
        val result = AccessibilityUtils.formatStreakForA11y(10)
        assertEquals("10 days streak", result)
    }
    
    @Test
    fun `announceLoading formats correctly`() {
        val result = AccessibilityUtils.announceLoading("horoscope")
        assertEquals("Loading horoscope, please wait", result)
    }
    
    @Test
    fun `announceError formats correctly`() {
        val result = AccessibilityUtils.announceError("data")
        assertEquals("Error loading data", result)
    }
    
    @Test
    fun `announceSuccess formats correctly`() {
        val result = AccessibilityUtils.announceSuccess("Save")
        assertEquals("Save successful", result)
    }
}
