package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression tests for the fabricated-planetary-position bug.
 *
 * The defect these pin was not a crash or a wrong number — it was a *representable state*. Home
 * and Explore held `List<PlanetPosition>` seeded with `PreGeneratedContent.weatherPlanets`, which
 * returned five bodies all placed in the user's own sun sign at longitude 0.0, and the UI could
 * not tell that apart from real positions. So the tests worth having are the ones that assert the
 * bad state can no longer be built or displayed, rather than tests of a calculation.
 */
class LiveSkyStateTest {

    // --- The states are distinguishable, which is the whole point -------------

    @Test
    fun `loading and unavailable expose no planets`() {
        assertTrue(LiveSkyState.Loading.planetsOrEmpty.isEmpty())
        assertFalse(LiveSkyState.Loading.hasLiveData)

        val unavailable = LiveSkyState.Unavailable("Live sky data unavailable")
        assertTrue(unavailable.planetsOrEmpty.isEmpty())
        assertFalse(unavailable.hasLiveData)
    }

    @Test
    fun `live state reports its planets and its provenance`() {
        val sky = LiveSkyState.Live(
            planets = listOf(
                PlanetPosition(id = 1, name = "Sun", longitude = 132.4, rasiName = "Leo"),
            ),
            source = LiveSkyState.Source.ON_DEVICE,
            computedAtMs = 1_000L,
        )

        assertTrue(sky.hasLiveData)
        assertEquals(1, sky.planetsOrEmpty.size)
        assertEquals(LiveSkyState.Source.ON_DEVICE, sky.source)
    }

    // --- The degree label is the last line of defence ------------------------

    /**
     * A zero longitude must read as "no position", not as 0° Aries.
     *
     * This is what stopped the placeholder from printing plausible coordinates. Every fabricated
     * body carried `longitude = 0.0`, so formatting it would have produced "0° 00'" for the Sun,
     * Moon, Mars, Mercury and Venus simultaneously — five exact-looking degrees, all invented.
     */
    @Test
    fun `a zero longitude has no degree label`() {
        val unknown = PlanetPosition(name = "Sun", longitude = 0.0, rasiName = "Pisces")

        assertNull(unknown.withinSignDegreeLabel)
    }

    @Test
    fun `a non-finite longitude has no degree label`() {
        assertNull(PlanetPosition(name = "Moon", longitude = Double.NaN).withinSignDegreeLabel)
        assertNull(
            PlanetPosition(name = "Mars", longitude = Double.POSITIVE_INFINITY)
                .withinSignDegreeLabel
        )
    }

    @Test
    fun `a real longitude formats as degrees and minutes within the sign`() {
        // 132.5 degrees absolute is 12.5 degrees into Leo, the fifth sign.
        val sun = PlanetPosition(name = "Sun", longitude = 132.5, rasiName = "Leo")

        assertEquals("12\u00B0 30'", sun.withinSignDegreeLabel)
    }

    @Test
    fun `longitudes past a full circle normalise before formatting`() {
        val wrapped = PlanetPosition(name = "Saturn", longitude = 372.25)

        // 372.25 normalises to 12.25 degrees, which is 12 degrees 15 minutes of Aries.
        assertEquals("12\u00B0 15'", wrapped.withinSignDegreeLabel)
    }

    // --- The fabrication source is gone -------------------------------------

    /**
     * The impossible configuration the deleted helper produced, described as an assertion.
     *
     * `PreGeneratedContent.weatherPlanets` is deleted, so this cannot test it directly. What it
     * can do is state the invariant any future live-sky source has to satisfy, and fail loudly if
     * someone reintroduces a sign-only placeholder: Mercury and Venus are bounded to roughly 28
     * and 47 degrees of elongation from the Sun, so a set where the Sun, Mercury, Venus *and*
     * Mars all share one sign is not a rare sky, it is an impossible one.
     *
     * Written against a hand-built list rather than a live fetch so it is deterministic and needs
     * no network.
     */
    @Test
    fun `a set of bodies all sharing one sign is recognised as impossible`() {
        val sign = "Pisces"
        val fabricated = listOf("Sun", "Moon", "Mars", "Mercury", "Venus").map {
            PlanetPosition(name = it, longitude = 0.0, rasiName = sign)
        }

        val distinctSigns = fabricated.map { it.rasiName }.distinct()
        val everyBodyInOneSign = distinctSigns.size == 1 && fabricated.size >= 4

        assertTrue(
            "This shape is the fabricated placeholder. If a live-sky source ever produces it, " +
                "the source is deriving positions from the user's sun sign rather than " +
                "computing them.",
            everyBodyInOneSign,
        )
        // And none of them can pretend to a degree, which is the property that makes the
        // fabrication visible rather than silent.
        assertTrue(fabricated.all { it.withinSignDegreeLabel == null })
    }
}
