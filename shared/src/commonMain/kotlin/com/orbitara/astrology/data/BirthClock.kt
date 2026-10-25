package com.orbitara.astrology.data

fun parseBirthTimeTo24Hour(raw: String): String? {
    val text = raw.trim()
    if (text.isEmpty()) return null

    TWENTY_FOUR_HOUR_PATTERN.matchEntire(text)?.let { match ->
        val (hours, minutes) = match.destructured
        val h = hours.toIntOrNull() ?: return null
        val m = minutes.toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return "${h.toString().padStart(2, '0')}:${m.toString().padStart(2, '0')}"
    }

    val meridiem = TWELVE_HOUR_PATTERN.matchEntire(text) ?: return null
    val (hourText, minuteText, suffix) = meridiem.destructured
    val hour12 = hourText.toIntOrNull() ?: return null
    val minute = minuteText.toIntOrNull() ?: return null
    if (hour12 !in 1..12 || minute !in 0..59) return null

    // 12 AM is midnight and 12 PM is noon — the one place where the twelve-hour clock
    // does not simply add twelve.
    val isPm = suffix.replace(".", "").equals("PM", ignoreCase = true)
    val hour24 = when {
        hour12 == 12 && !isPm -> 0
        hour12 == 12 -> 12
        isPm -> hour12 + 12
        else -> hour12
    }
    return "${hour24.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
}

private val TWENTY_FOUR_HOUR_PATTERN = Regex("^([01]?\\d|2[0-3]):([0-5]\\d)$")

/** "1:16 AM", "01:16pm", "1:16 a.m." — what the onboarding picker used to store. */
private val TWELVE_HOUR_PATTERN =
    Regex("^(\\d{1,2}):([0-5]\\d)\\s*([AaPp]\\.?[Mm]\\.?)$")


object BirthClock { fun normalize(raw: String?): String? = raw?.let(::parseBirthTimeTo24Hour) }
