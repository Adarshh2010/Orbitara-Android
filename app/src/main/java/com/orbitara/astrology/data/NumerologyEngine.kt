package com.orbitara.astrology.data

/** Pure, traditional numerology calculations. No astronomical precision is implied. */
object NumerologyEngine {

    fun personalYear(day: Int, month: Int, calendarYear: Int): Int? {
        val validBirthday = runCatching { java.time.LocalDate.of(2000, month, day) }.isSuccess
        if (!validBirthday || calendarYear !in 1..9999) return null
        return reduce(reduce(day) + reduce(month) + reduce(calendarYear))
    }

    fun personalYearMeaning(number: Int): String? = when (number) {
        1 -> "A cycle of beginnings, initiative, and choosing a direction you can own."
        2 -> "A cycle of patience, partnership, listening, and steady emotional growth."
        3 -> "A cycle of expression, creativity, conversation, and being more visible."
        4 -> "A cycle of foundations, routines, practical work, and long-term structure."
        5 -> "A cycle of change, experimentation, movement, and thoughtful freedom."
        6 -> "A cycle of care, responsibility, home, relationships, and repair."
        7 -> "A cycle of reflection, study, inner work, and protecting quiet attention."
        8 -> "A cycle of leadership, resources, ambition, and accountable decisions."
        9 -> "A cycle of completion, release, integration, and making room for what follows."
        else -> null
    }

    private fun reduce(value: Int): Int {
        var result = kotlin.math.abs(value)
        while (result > 9) {
            var sum = 0
            while (result > 0) {
                sum += result % 10
                result /= 10
            }
            result = sum
        }
        return result
    }
}
