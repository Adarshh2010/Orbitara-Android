package com.orbitara.astrology.ui.journal

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Small, concrete questions that make a blank page easy to start. One is chosen per day so
 * the journal feels fresh each visit, and the same day always shows the same question.
 */
object JournalPrompts {
    val all: List<String> = listOf(
        "What stayed with you today?",
        "What made you smile, even for a second?",
        "What took more out of you than you expected?",
        "Who did you think about today, and why?",
        "What is one thing you handled well?",
        "What would you like tomorrow to feel like?",
        "What surprised you today?",
        "What are you quietly proud of right now?",
        "What is on your mind that you haven't said out loud?",
        "What did you need today that you didn't get?",
        "What small thing are you grateful for?",
        "Where did you feel most like yourself today?",
        "What are you ready to let go of?",
        "What conversation keeps replaying in your head?",
    )

    /** The question for [date]; stable for the whole day, different from yesterday's. */
    fun forDate(date: LocalDate, offset: Int = 0): String {
        val day = ChronoUnit.DAYS.between(LocalDate.of(2024, 1, 1), date)
        return all[Math.floorMod(day + offset, all.size.toLong()).toInt()]
    }

    /** Distinct days with at least one entry in the seven days ending on [today]. */
    fun daysWrittenThisWeek(entryDates: List<LocalDate>, today: LocalDate): Int {
        val start = today.minusDays(6)
        return entryDates.filter { !it.isBefore(start) && !it.isAfter(today) }.distinct().size
    }
}
