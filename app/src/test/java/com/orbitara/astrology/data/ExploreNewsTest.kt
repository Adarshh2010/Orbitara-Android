package com.orbitara.astrology.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ExploreNewsTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val day = LocalDate.of(2026, 11, 2)

    @Test fun tarotIsNewEveryDayUntilOpened() {
        assertTrue(ExploreNews.isNew(context, ExploreNews.Item.TAROT, day))
        ExploreNews.markSeen(context, ExploreNews.Item.TAROT, day)
        assertFalse(ExploreNews.isNew(context, ExploreNews.Item.TAROT, day))
        assertTrue(ExploreNews.isNew(context, ExploreNews.Item.TAROT, day.plusDays(1)))
    }

    @Test fun palmAndCompatibilityAreNewOnlyUntilFirstOpened() {
        ExploreNews.markSeen(context, ExploreNews.Item.PALM, day)
        assertFalse(ExploreNews.isNew(context, ExploreNews.Item.PALM, day.plusDays(30)))
        assertTrue(ExploreNews.isNew(context, ExploreNews.Item.COMPATIBILITY, day))
    }

    @Test fun theTabDotClearsWhenEverythingIsSeen() {
        assertTrue(ExploreNews.anyNew(context, day))
        ExploreNews.Item.entries.forEach { ExploreNews.markSeen(context, it, day) }
        assertFalse(ExploreNews.anyNew(context, day))
        assertTrue(ExploreNews.anyNew(context, day.plusDays(1)))
    }
}
