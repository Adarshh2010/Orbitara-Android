package com.orbitara.astrology

import com.orbitara.astrology.data.AstrologyApiClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests for [AstrologyApiClient]'s pure helpers.
 *
 * ## What this replaced, and why
 *
 * This class previously contained one method that made a **live network call** to the
 * planet-position endpoint and then asserted nothing — it printed the planet count and
 * their names to stdout. Two separate problems, both of which broke the build:
 *
 *  1. It failed to even run. `fun testApi() = runBlocking { ... }` inferred its return type
 *     from the block, whose last expression was `data?.planets?.forEach {}` — a safe call,
 *     so `Unit?`, not `Unit`. JUnit 4 requires test methods to return void, so the class
 *     died at initialisation with `InvalidTestClassError` and every assertion it might
 *     have made was skipped silently. It had been red for as long as it had existed.
 *  2. Even fixed, it was not a test. A unit test that depends on network reachability,
 *     third-party API availability and credentials in `local.properties` fails on CI, fails
 *     offline, and cannot fail for the one reason a test should — the code being wrong.
 *
 * What is exercised here instead is the part of the client that is deterministic and that
 * every single API call depends on: the timestamp format. If `nowForEphemeris` emits a
 * string the provider cannot parse, every chart in the app is wrong or absent, and it is
 * pure enough to pin exactly.
 */
class AstrologyApiTest {

    /**
     * The ephemeris timestamp must be second-precision ISO-8601 with no zone suffix.
     *
     * Callers append the timezone offset themselves (`nowForEphemeris() + tzOffset`), so a
     * trailing `Z` or an embedded offset here produces a doubled zone like
     * `...T12:00:00Z+05:30` — which the provider rejects, leaving the user with no chart
     * and no explanation. Fractional seconds are equally unwelcome.
     */
    @Test
    fun ephemerisTimestampIsZonelessSecondPrecisionIso() {
        val stamp = AstrologyApiClient.nowForEphemeris()

        assertTrue(
            "Expected yyyy-MM-ddTHH:mm:ss but was '$stamp'",
            Regex("""^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}$""").matches(stamp)
        )
        assertEquals("Timestamp must not carry a zone; callers append one.", 19, stamp.length)
        assertTrue("Must not end in Z", !stamp.endsWith("Z"))
        assertTrue("Must not contain fractional seconds", !stamp.contains('.'))
    }

    /**
     * Two consecutive reads must not disagree about the date.
     *
     * Guards a class of bug that is invisible until midnight: a formatter built from a
     * mutable or locale-sensitive source can hand back a different day to two callers in
     * the same request, and the chart then mixes positions from two dates.
     */
    @Test
    fun ephemerisTimestampIsStableWithinTheSameDay() {
        val first = AstrologyApiClient.nowForEphemeris()
        val second = AstrologyApiClient.nowForEphemeris()

        assertEquals(
            "Date portion must agree between consecutive calls",
            first.substring(0, 10),
            second.substring(0, 10)
        )
    }
}
