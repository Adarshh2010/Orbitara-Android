package com.orbitara.astrology.data

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate

/**
 * Why today's colour and number are what they are, in the reader's words.
 *
 * Mirrors dailyHoroscope.js: the planet that rules the weekday picks the colour family and the
 * base number (Vedic numerology: Sun 1, Moon 2, Jupiter 3, Mercury 5, Venus 6, Saturn 8, Mars 9);
 * the house the Moon is passing through for the reader's sign picks the shade and is added to the
 * number. The house itself is not named, because the Moon may have moved on since the reading
 * was written.
 */
object LuckyWhy {

    data class DayLord(val day: String, val planet: String, val readableId: String, val colours: String, val number: Int)

    fun lordOf(date: LocalDate): DayLord = when (date.dayOfWeek) {
        DayOfWeek.SUNDAY -> DayLord("Sunday", "the Sun", "planet_sun", "oranges, saffron and copper", 1)
        DayOfWeek.MONDAY -> DayLord("Monday", "the Moon", "planet_moon", "whites, pearl and silver", 2)
        DayOfWeek.TUESDAY -> DayLord("Tuesday", "Mars", "planet_mars", "reds, crimson and coral", 9)
        DayOfWeek.WEDNESDAY -> DayLord("Wednesday", "Mercury", "planet_mercury", "greens, emerald and sage", 5)
        DayOfWeek.THURSDAY -> DayLord("Thursday", "Jupiter", "planet_jupiter", "yellows, gold and mustard", 3)
        DayOfWeek.FRIDAY -> DayLord("Friday", "Venus", "planet_venus", "pinks, rose and blush", 6)
        DayOfWeek.SATURDAY -> DayLord("Saturday", "Saturn", "planet_saturn", "dark blues, indigo and charcoal", 8)
    }

    fun colour(value: String, date: LocalDate): Pair<String, String> {
        val lord = lordOf(date)
        val name = value.trim().replaceFirstChar { it.uppercase() }
        return "Why $name today" to
            "${lord.day} belongs to ${lord.planet} in the old Indian and Roman week, and its colours are ${lord.colours}. " +
            "The exact shade moves with the house the Moon is passing through for your sign, so the same weekday brings a different " +
            "colour as the Moon travels."
    }

    /**
     * Two everyday things for each day ruler, from the old planetary correspondences (the Sun's
     * gold, the Moon's silver and water, Mars's iron, Mercury's pen, Jupiter's books, Venus's
     * scent, Saturn's old things). Alternate weeks swap them so the row does not repeat weekly.
     */
    private val CARRY = mapOf(
        DayOfWeek.SUNDAY to listOf("Something gold", "An orange"),
        DayOfWeek.MONDAY to listOf("Something silver", "A bottle of water"),
        DayOfWeek.TUESDAY to listOf("Something iron", "A red pen"),
        DayOfWeek.WEDNESDAY to listOf("A pen", "A small notebook"),
        DayOfWeek.THURSDAY to listOf("A book", "Something yellow"),
        DayOfWeek.FRIDAY to listOf("Your favourite scent", "A rose"),
        DayOfWeek.SATURDAY to listOf("Something old", "A watch"),
    )

    fun carryFor(date: LocalDate): String {
        val options = CARRY.getValue(date.dayOfWeek)
        return options[(date.toEpochDays().toLong() / 7).toInt().mod(options.size)]
    }

    fun carry(date: LocalDate): Pair<String, String> {
        val lord = lordOf(date)
        val thing = carryFor(date)
        return "Why ${thing.replaceFirstChar { it.lowercase() }} today" to
            "${lord.day} belongs to ${lord.planet} in the old Indian and Roman week. Each planet was given its own " +
            "metals, plants and objects. Today's pick is a small everyday suggestion inspired by those associations. " +
            "Keep it close if you like, in a pocket or on your desk."
    }

    fun number(value: Int, date: LocalDate): Pair<String, String> {
        val lord = lordOf(date)
        return "Why $value today" to
            "${lord.day} is ${lord.planet.replaceFirstChar { it.uppercase() }}'s day, and in Vedic numerology its number is ${lord.number}. " +
            "Today's number adds the house the Moon is passing through for your sign and brings it back to a single digit, " +
            "so it changes as the Moon moves instead of repeating every ${lord.day}."
    }
}
