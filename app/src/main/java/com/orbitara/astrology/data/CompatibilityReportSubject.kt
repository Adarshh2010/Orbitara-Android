package com.orbitara.astrology.data

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf

/**
 * The partner whose compatibility report is being opened.
 *
 * Set by the compatibility tool (`CompatibilityMatcher`) right before it raises
 * [SubscriptionManager.showCompatibilityPaywall], and read only by the report paywall.
 *
 * Deliberately separate from "Your person" (`PartnerManager` / `YourPerson`). The founder's
 * rule: the compatibility report and "your person" are two different things and never touch.
 * A user can check a friend, an ex or a crush here without changing who "their person" is,
 * so nothing in this object reads or writes that storage, and nothing there reads this.
 *
 * Held in memory only. The paywall flag itself is not saved across process death either, so
 * the two always come and go together; an empty holder makes the paywall ask the reader to
 * enter the partner in the compatibility tool.
 */
object CompatibilityReportSubject {

    data class Partner(
        val name: String,
        val day: Int,
        val month: Int,
        val year: Int,
        /** Optional, "HH:mm". With [birthPlace], the report reads their exact Moon. */
        val birthTime: String = "",
        val birthPlace: String = "",
    )

    private val _current = mutableStateOf<Partner?>(null)

    /** The partner entered in the compatibility tool, or null when none has been passed. */
    val current: State<Partner?> get() = _current

    /**
     * Set the partner for the next report. A name and a real calendar date are required; an
     * incomplete entry clears the holder rather than passing a guessed date to the report.
     */
    fun set(name: String, day: Int, month: Int, year: Int, birthTime: String = "", birthPlace: String = "") {
        val trimmed = name.trim()
        val validDate = runCatching { java.time.LocalDate.of(year, month, day) }.isSuccess
        _current.value = if (trimmed.isNotEmpty() && validDate) {
            Partner(name = trimmed, day = day, month = month, year = year, birthTime = birthTime.trim(), birthPlace = birthPlace.trim())
        } else {
            null
        }
    }

    fun clear() {
        _current.value = null
    }

    /**
     * Raised by the report paywall when the reader has to enter a partner first. Whoever hosts
     * the compatibility tool may observe it and open the tool, then set it back to false.
     */
    val openToolRequested = mutableStateOf(false)
}
