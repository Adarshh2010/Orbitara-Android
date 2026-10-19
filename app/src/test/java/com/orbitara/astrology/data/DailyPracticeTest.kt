package com.orbitara.astrology.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DailyPracticeTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun fortyLinesNoneRepeatedWithinTwoWeeksAndStableForTheDay() {
        assertEquals(40, DailyPractice.LINES.size)
        assertEquals(40, DailyPractice.LINES.toSet().size)
        val banned = listOf("cosmic", "celestial", "universe", "journey", "manifest", "energy", "sacred", "aura")
        DailyPractice.LINES.forEach { line -> banned.forEach { assertTrue("$line has $it", !line.lowercase().contains(it)) } }

        val start = LocalDate.of(2026, 10, 1)
        val seen = (0 until 30).map { DailyPractice.forToday(context, start.plusDays(it.toLong())) }
        seen.windowed(15).forEach { window -> assertEquals("no repeat in 15 days", 15, window.toSet().size) }
        assertEquals(seen[3], DailyPractice.forToday(context, start.plusDays(3)))
    }

    @Test
    fun theReadersFocusAgeAndCountryShapeThePool() {
        val love = DailyPractice.poolFor("Love & that one person", 22, inIndia = true)
        assertTrue(love.any { it.contains("admire about them") })
        assertTrue(love.any { it.contains("diya") })
        assertTrue(love.any { it.contains("twenty-five minutes") })
        val work = DailyPractice.poolFor("Work, ambition & next steps", 50, inIndia = false)
        assertTrue(work.any { it.contains("follow-up email") })
        assertTrue(work.any { it.contains("candle at dusk") })
        assertTrue(work.none { it.contains("Light a diya at sunset") })
        assertTrue(work.any { it.contains("old friend from school") })
    }

    @Test
    fun markingDoneIsRememberedForTheDay() {
        val day = LocalDate.of(2026, 10, 19)
        assertTrue(!DailyPractice.isDone(context, "practice", day))
        DailyPractice.markDone(context, "practice", "Walk at least 2,000 steps, phone in your pocket.", day)
        assertTrue(DailyPractice.isDone(context, "practice", day))
        assertTrue(!DailyPractice.isDone(context, "practice", day.plusDays(1)))
    }
}
