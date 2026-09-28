package com.orbitara.astrology.utils

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role

/**
 * Accessibility utilities for screen readers and assistive technologies
 */
object AccessibilityUtils {
    
    /**
     * Format zodiac sign for screen readers
     */
    fun formatZodiacForA11y(symbol: String, name: String): String {
        return "$name zodiac sign"
    }
    
    /**
     * Format date for screen readers
     */
    fun formatDateForA11y(day: Int, month: Int, year: String): String {
        val monthNames = listOf(
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December"
        )
        val monthName = monthNames.getOrNull(month - 1) ?: "Unknown"
        return "$monthName $day, $year"
    }
    
    /**
     * Format time for screen readers
     */
    fun formatTimeForA11y(time: String): String {
        // Parse HH:mm format
        val parts = time.split(":")
        if (parts.size == 2) {
            val hour = parts[0].toIntOrNull() ?: 0
            val minute = parts[1].toIntOrNull() ?: 0
            val period = if (hour < 12) "AM" else "PM"
            val displayHour = if (hour == 0) 12 else if (hour > 12) hour - 12 else hour
            return "$displayHour $minute $period"
        }
        return time
    }
    
    /**
     * Format percentage for screen readers
     */
    fun formatPercentageForA11y(value: Float): String {
        val percent = (value * 100).toInt()
        return "$percent percent"
    }
    
    /**
     * Format question count for screen readers
     */
    fun formatQuestionsForA11y(count: Int): String {
        return if (count == 1) "1 question" else "$count questions"
    }
    
    /**
     * Format streak count for screen readers
     */
    fun formatStreakForA11y(count: Int): String {
        return if (count == 1) "1 day streak" else "$count days streak"
    }
    
    /**
     * Announce loading state
     */
    fun announceLoading(itemName: String): String {
        return "Loading $itemName, please wait"
    }
    
    /**
     * Announce error state
     */
    fun announceError(itemName: String): String {
        return "Error loading $itemName"
    }
    
    /**
     * Announce success state
     */
    fun announceSuccess(action: String): String {
        return "$action successful"
    }
}

/**
 * Extension functions for Modifier to add accessibility semantics
 */
fun Modifier.accessibilityHeading(): Modifier = this.semantics { heading() }

fun Modifier.accessibilityDescription(description: String): Modifier = 
    this.semantics { contentDescription = description }

fun Modifier.accessibilityRole(role: Role): Modifier = 
    this.semantics { this.role = role }

/**
 * Semantic labels for common UI elements
 */
object SemanticLabels {
    const val HOME_TAB = "Home tab"
    const val ASK_TAB = "Ask tab"
    const val JOURNAL_TAB = "Journal tab"
    const val EXPLORE_TAB = "Explore tab"
    const val PROFILE_TAB = "Profile tab"
    
    const val CLOSE_BUTTON = "Close"
    const val BACK_BUTTON = "Go back"
    const val REFRESH_BUTTON = "Refresh"
    const val SUBMIT_BUTTON = "Submit"
    const val SAVE_BUTTON = "Save"
    const val DELETE_BUTTON = "Delete"
    
    fun categoryButton(category: String) = "$category category button"
    fun questionCard(question: String) = "Quick question: $question"
    fun zodiacCard(sign: String) = "$sign zodiac sign card"
    fun energyRing(type: String, score: Float) = 
        "$type energy ring, ${(score * 100).toInt()} percent"
    fun planetCard(planet: String) = "$planet planet information"
    fun streakMilestone(day: Int) = "Streak milestone at $day days"
}
