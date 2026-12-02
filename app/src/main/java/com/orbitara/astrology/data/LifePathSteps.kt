package com.orbitara.astrology.data

/**
 * The working behind a Life Path number, by the same rule as [SoulNumbers]: the day, the month
 * and the year are each brought to one digit (11, 22 and 33 stay), added, and brought down again.
 */
object LifePathSteps {
    data class Steps(val date: String, val parts: String, val sum: Int, val final: Int, val line: String)

    fun of(day: Int, month: Int, year: Int): Steps {
        val parts = listOf(reduce(day), reduce(month), reduce(year))
        val sum = parts.sum()
        val final = reduce(sum)
        val added = parts.joinToString(" + ")
        val line = buildString {
            append("$added = $sum")
            var n = sum
            while (n > 9 && n != 11 && n != 22 && n != 33) {
                val digits = n.toString().map { it.digitToInt() }
                n = digits.sum()
                append(",  ${digits.joinToString(" + ")} = $n")
            }
        }
        return Steps("$day  ·  $month  ·  $year", added, sum, final, line)
    }

    private fun reduce(value: Int): Int {
        var n = value
        while (n > 9 && n != 11 && n != 22 && n != 33) n = n.toString().sumOf { it.digitToInt() }
        return n
    }
}
