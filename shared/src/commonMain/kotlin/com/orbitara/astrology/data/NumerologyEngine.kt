package com.orbitara.astrology.data

/** Pure, traditional numerology calculations. No astronomical precision is implied. */
object NumerologyEngine {

    fun personalYear(day: Int, month: Int, calendarYear: Int): Int? {
        val validBirthday = runCatching { kotlinx.datetime.LocalDate(2000, month, day) }.isSuccess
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

    /**
     * The traditional personal day: personal year plus the calendar month gives the personal
     * month, plus the calendar day gives the personal day, each reduced to one digit.
     */
    fun personalDay(birthDay: Int, birthMonth: Int, year: Int, month: Int, day: Int): Int? {
        val personalYear = personalYear(birthDay, birthMonth, year) ?: return null
        val personalMonth = reduce(personalYear + month)
        return reduce(personalMonth + day).takeIf { it in 1..9 }
    }

    /** What a personal day is traditionally good for, in plain everyday terms. */
    fun personalDayMeaning(number: Int): String? = when (number) {
        1 -> "Start something. Send the application, make the first move."
        2 -> "Listen more than you push. A good day to patch things up."
        3 -> "Say it out loud. Good for calls, posts and plans with friends."
        4 -> "Do the unglamorous work: bills, plans, paperwork."
        5 -> "Expect a change of plan. Say yes to the detour."
        6 -> "Home and family come first. Fix one thing at home."
        7 -> "Keep it quiet. Read, think, and don't decide in a rush."
        8 -> "Money and work move. Ask for what you're owed."
        9 -> "Finish and let go. Clear out one old thing."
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
