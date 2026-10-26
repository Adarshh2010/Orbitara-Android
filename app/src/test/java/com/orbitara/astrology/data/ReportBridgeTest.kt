package com.orbitara.astrology.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.orbitara.astrology.data.ReportBridge.Area
import com.orbitara.astrology.data.ReportBridge.Report
import com.orbitara.astrology.data.reports.PersonalHit
import com.orbitara.astrology.data.reports.SignStay
import com.orbitara.astrology.data.reports.Tone
import com.orbitara.astrology.data.reports.WesternChart
import com.orbitara.astrology.data.reports.WesternPlacement
import com.orbitara.astrology.data.reports.YearFacts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReportBridgeTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val day = LocalDate.of(2026, 10, 26)

    private fun reset() = context.getSharedPreferences("orbitara_report_bridge", Context.MODE_PRIVATE).edit().clear().commit()

    private val chart = WesternChart(
        name = "Asha",
        birthDate = LocalDate.of(1996, 8, 10),
        placements = mapOf(
            "Sun" to WesternPlacement("Sun", "Leo", 17.5, 137.5),
            "Moon" to WesternPlacement("Moon", "Scorpio", 3.0, 213.0),
        ),
        rising = WesternPlacement("Ascendant", "Virgo", 12.0, 162.0),
        moonCertain = true,
        hasBirthTime = true,
    )

    private fun facts(jupiter: List<SignStay> = emptyList(), hits: List<PersonalHit> = emptyList()) = YearFacts(
        name = "Asha", locale = "en-US", chart = chart, houseBasis = "rising",
        jupiter = jupiter, saturn = emptyList(), retrogrades = emptyList(), eclipses = emptyList(),
        yearHits = hits, months = emptyList(),
    )

    @Test
    fun onlyAClearQuestionMatchesAReport() {
        assertEquals(ReportBridge.Match(Report.YEAR_2027, Area.WORK), ReportBridge.match("Will I get a promotion this year?"))
        assertEquals(ReportBridge.Match(Report.YEAR_2027, Area.LOVE), ReportBridge.match("When will I get married?"))
        assertEquals(Report.COMPATIBILITY, ReportBridge.match("Does he really love me?")?.report)
        assertEquals(Report.NATAL, ReportBridge.match("What does my moon sign say about me?")?.report)
        assertEquals(ReportBridge.Match(Report.YEAR_2027, null), ReportBridge.match("What is 2027 going to be like?"))
        // Small talk, painful questions and health never get a report line.
        assertNull(ReportBridge.match("hi there"))
        assertNull(ReportBridge.match("How do I get over this breakup?"))
        assertNull(ReportBridge.match("Will my mother recover after surgery?"))
        assertNull(ReportBridge.match("Will my health improve next year?"))
        assertNull(ReportBridge.match("What colour should I wear today?"))
    }

    @Test
    fun theYearLineIsWrittenFromTheReadersOwnSky() {
        val enters = SignStay("Jupiter", "Gemini", LocalDate.of(2027, 6, 30), null, 10)
        val o = ReportBridge.yearOffer(Area.WORK, facts(jupiter = listOf(enters)), locale = Locale.US)
        assertEquals("A big shift is coming for your work in 2027.", o.line)
        assertEquals("JUPITER ENTERS YOUR 10TH HOUSE · Jun 30, 2027", o.receipt)
        assertEquals("YOUR 2027 · WORK", o.eyebrow)

        // Nothing in the area's houses and no contact: the line claims no shift and shows no receipt.
        val elsewhere = SignStay("Jupiter", "Gemini", LocalDate.of(2027, 6, 30), null, 3)
        val quiet = ReportBridge.yearOffer(Area.HOME, facts(jupiter = listOf(elsewhere)), locale = Locale.US)
        assertNull(quiet.receipt)
        assertFalse(quiet.line.contains("shift"))

        // A dated contact to the point that rules love.
        val hit = PersonalHit(LocalDate.of(2027, 3, 12), "Saturn", "square", "Venus", Tone.CARE)
        val love = ReportBridge.yearOffer(Area.LOVE, facts(hits = listOf(hit)), locale = Locale.US)
        assertEquals("SATURN SQUARE YOUR VENUS · Mar 12, 2027", love.receipt)
    }

    @Test
    fun natalAndMatchLinesUseRealNames() {
        assertEquals("SUN LEO · MOON SCORPIO · RISING VIRGO", ReportBridge.natalOffer(chart).receipt)
        assertTrue(ReportBridge.compatibilityOffer("Rahul Mehta").line.contains("Rahul"))
        assertEquals("YOU + RAHUL", ReportBridge.compatibilityOffer("Rahul Mehta").eyebrow)
    }

    private fun ask(q: String, on: LocalDate = day, owned: Set<Report> = emptySet()) =
        ReportBridge.after(context, q, "Rahul", owned, null, chart, on)

    @Test
    fun rareAndNeverAfterBeingClosed() {
        reset()
        // The first answers are only answers.
        repeat(ReportBridge.FIRST_ANSWERS_FREE) { assertNull(ask("Will I get a promotion this year?")) }
        assertNotNull(ask("Will I get a promotion this year?"))
        // One a day.
        repeat(6) { assertNull(ask("When will I get married?")) }
        // Next day, a different report after enough answers in between.
        val next = day.plusDays(1)
        assertEquals(Report.NATAL, ask("What does my moon sign say about me?", next)?.report)
        // Owned reports are never offered.
        reset()
        repeat(8) { assertNull(ask("What does my moon sign say about me?", day.plusDays(it.toLong()), setOf(Report.NATAL))) }
        // Closed: that report rests two weeks.
        reset()
        repeat(4) { ask("hello again, how are you", day) }
        ReportBridge.closed(context, Report.YEAR_2027, day)
        repeat(4) { assertNull(ask("Will I get a promotion this year?", day.plusDays(5))) }
    }

    @Test
    fun neverMoreThanThreeAWeek() {
        reset()
        repeat(4) { ask("hello again, how are you", day) }
        val questions = listOf("Will I get a promotion this year?", "What does my moon sign say about me?", "Does he really love me?", "When will I get married?")
        var shown = 0
        for (d in 0 until 7) {
            val on = day.plusDays(d.toLong())
            repeat(4) { ask("hello again, how are you", on) }
            if (ask(questions[d % questions.size], on) != null) shown++
        }
        assertTrue("shown $shown times in a week", shown <= ReportBridge.MAX_PER_WEEK)
    }
}
