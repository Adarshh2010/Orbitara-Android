package com.orbitara.astrology.data.readings

import kotlinx.datetime.LocalDate

/** The three profile numbers use master numbers. Personal year and day use single digits. */
object SoulNumbers {
    data class Result(val kind: NumberStories.Kind, val number: Int) {
        val label: String get() = when (kind) {
            NumberStories.Kind.LIFE_PATH -> "Life Path"
            NumberStories.Kind.SOUL_URGE -> "Soul Urge"
            NumberStories.Kind.DESTINY -> "Destiny"
        }

        fun question(): String =
            "My $label number is $number. What does it traditionally say about me?"
    }

    data class Reading(val results: List<Result>) {
        fun together(name: String): String? = NumberStories.together(
            name,
            results.firstOrNull { it.kind == NumberStories.Kind.LIFE_PATH }?.number,
            results.firstOrNull { it.kind == NumberStories.Kind.SOUL_URGE }?.number,
            results.firstOrNull { it.kind == NumberStories.Kind.DESTINY }?.number,
        )

        fun question(): String {
            val list = results.joinToString(", ") { "${it.label} ${it.number}" }
            return "My numerology numbers are $list. Explain what each one traditionally means and how they fit together."
        }
    }

    private val marks = Regex("\\p{M}+")

    /** The platform supplies Unicode canonical decomposition (NFD) and the local Gregorian year. */
    fun read(decomposedName: String, day: Int, month: Int, birthYear: String, currentYear: Int): Reading {
        val letters = decomposedName.replace(marks, "").uppercase().filter { it in 'A'..'Z' }
        val vowels = letters.filter { it in "AEIOU" }
        val year = birthYear.trim().toIntOrNull()?.takeIf { it in 1900..currentYear }
        val date = year?.let { runCatching { LocalDate(it, month, day) }.getOrNull() }

        return Reading(buildList {
            if (date != null) {
                val path = reduce(reduce(day) + reduce(month) + reduce(date.year))
                add(Result(NumberStories.Kind.LIFE_PATH, path))
            }
            if (vowels.isNotEmpty()) add(Result(NumberStories.Kind.SOUL_URGE, nameNumber(vowels)))
            if (letters.isNotEmpty()) add(Result(NumberStories.Kind.DESTINY, nameNumber(letters)))
        })
    }

    private fun nameNumber(letters: String): Int = reduce(letters.sumOf { (it - 'A') % 9 + 1 })

    private fun reduce(value: Int): Int {
        var number = value
        while (number > 9 && number != 11 && number != 22 && number != 33) {
            var sum = 0
            while (number > 0) {
                sum += number % 10
                number /= 10
            }
            number = sum
        }
        return number
    }
}
