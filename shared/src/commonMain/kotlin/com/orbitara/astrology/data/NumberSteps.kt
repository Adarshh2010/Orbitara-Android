package com.orbitara.astrology.data

/**
 * The working behind a numerology number, by the same rules as `SoulNumbers`, as lines shown one
 * after another: where it starts, what is added, and the sum brought down to what is left
 * (11, 22 and 33 stay as they are).
 */
object NumberSteps {
    data class Steps(val lines: List<String>, val final: Int)

    /** The day, the month and the year, each brought to one digit and added. */
    fun lifePath(day: Int, month: Int, year: Int): Steps {
        val parts = listOf(reduce(day), reduce(month), reduce(year))
        val added = parts.joinToString(" + ")
        val sum = parts.sum()
        return Steps(listOf("$day  ·  $month  ·  $year", added, down("$added = $sum", sum)), reduce(sum))
    }

    /** The vowels of the name, each as its place in the alphabet from 1 to 9. */
    fun soulUrge(name: String): Steps? {
        val vowels = letters(name).filter { it in "AEIOU" }
        return fromLetters(vowels.toList().joinToString(" "), vowels, "vowel")
    }

    /** Every letter of the name. */
    fun destiny(name: String): Steps? =
        fromLetters(name.trim().replace(Regex("\\s+"), " "), letters(name), "letter")

    private fun fromLetters(shown: String, letters: String, kind: String): Steps? {
        if (letters.isEmpty()) return null
        val sum = letters.sumOf { (it - 'A') % 9 + 1 }
        val counted = if (letters.length == 1) "1 $kind adds" else "${letters.length} ${kind}s add"
        return Steps(listOf(shown, down("$counted to $sum", sum)), reduce(sum))
    }

    // The platform hands in the name already decomposed (accents as separate marks), so only the
    // plain letters are kept.
    private fun letters(name: String): String = name.uppercase().filter { it in 'A'..'Z' }

    private fun down(start: String, sum: Int): String = buildString {
        append(start)
        var n = sum
        while (n > 9 && n != 11 && n != 22 && n != 33) {
            val digits = n.toString().map { it.digitToInt() }
            n = digits.sum()
            // No-break spaces keep each sum on one line.
            append(", " + "${digits.joinToString(" + ")} = $n".replace(' ', '\u00A0'))
        }
    }

    private fun reduce(value: Int): Int {
        var n = value
        while (n > 9 && n != 11 && n != 22 && n != 33) n = n.toString().sumOf { it.digitToInt() }
        return n
    }
}
