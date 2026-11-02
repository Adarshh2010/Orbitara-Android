package com.orbitara.astrology.data

import android.app.Application
import android.content.Context
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class DailyReadingSelectionTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before fun reset() {
        context.getSharedPreferences("orbitara_today", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test fun `old rising preference is retained until a new choice is saved`() {
        context.getSharedPreferences("orbitara_today", Context.MODE_PRIVATE).edit().putBoolean("read_rising", true).commit()
        assertEquals(DailyReadingBasis.RISING, DailyReadingSelection.load(context))
        DailyReadingSelection.save(context, DailyReadingBasis.MOON)
        assertEquals(DailyReadingBasis.MOON, DailyReadingSelection.load(context))
        DailyReadingSelection.save(context, DailyReadingBasis.SUN)
        assertEquals(DailyReadingBasis.SUN, DailyReadingSelection.load(context))
    }

    @Test fun `all three choices remain available when signs coincide`() {
        val signs = DailyReadingSelection.availableSigns("Pisces", "Virgo", "Pisces")
        assertEquals(DailyReadingBasis.entries.toSet(), signs.keys)
        assertEquals("Virgo", signs[DailyReadingBasis.MOON]?.name)
        assertEquals("Pisces", signs[DailyReadingBasis.RISING]?.name)
    }

    @Test fun `missing chart signs are never guessed`() {
        assertEquals(setOf(DailyReadingBasis.SUN), DailyReadingSelection.availableSigns("Pisces", null, "").keys)
        assertEquals(DailyReadingBasis.SUN, DailyReadingSelection.load(context))
    }
}
