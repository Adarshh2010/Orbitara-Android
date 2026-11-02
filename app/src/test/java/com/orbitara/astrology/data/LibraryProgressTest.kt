package com.orbitara.astrology.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LibraryProgressTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    @Before fun clear() { context.getSharedPreferences(LibraryProgress.PREFS, Context.MODE_PRIVATE).edit().clear().commit() }
    @Test fun savesCompletionAndContinuationPersistIndependently() {
        val a = LibraryProgress(context, "reader-A")
        a.open("practice_boundary", 20_758)
        assertTrue(a.snapshot().completed.isEmpty())
        assertEquals("practice_boundary", a.snapshot().lastOpened)
        a.toggleSaved("practice_boundary")
        a.toggleCompleted("practice_boundary")
        val restored = LibraryProgress(context, "reader-A").snapshot()
        assertEquals(setOf("practice_boundary"), restored.saved)
        assertEquals(setOf("practice_boundary"), restored.completed)
        assertEquals(setOf("practice_boundary"), restored.recent(20_770))
        assertTrue(restored.recent(20_773).isEmpty())
        assertTrue(restored.recent(20_757).isEmpty())
        a.toggleCompleted("practice_boundary")
        assertTrue(a.snapshot().completed.isEmpty())
        assertEquals(restored.saved, a.snapshot().saved)
        a.toggleSaved("practice_boundary")
        assertTrue(a.snapshot().saved.isEmpty())
    }
    @Test fun switchingAccountsCannotExposeAnotherReadersLibrary() {
        val a = LibraryProgress(context, "reader-A")
        a.toggleSaved("practice_money"); a.toggleCompleted("practice_money"); a.open("practice_money")
        val b = LibraryProgress(context, "reader-B")
        assertTrue(b.snapshot().saved.isEmpty())
        assertTrue(b.snapshot().completed.isEmpty())
        assertTrue(b.snapshot().opened.isEmpty())
        assertNull(b.snapshot().lastOpened)
        b.toggleSaved("planet_venus")
        assertEquals(setOf("practice_money"), a.snapshot().saved)
        assertEquals(setOf("planet_venus"), b.snapshot().saved)
    }
    @Test fun deletedAndUnknownIdsNeverCreateBrokenContinuation() {
        val a = LibraryProgress(context, "reader-A")
        a.open("missing"); a.toggleSaved("missing"); a.toggleCompleted("missing")
        assertNull(a.snapshot().lastOpened)
        assertTrue(a.snapshot().saved.isEmpty())
        assertTrue(a.snapshot().completed.isEmpty())
        assertTrue(a.snapshot().opened.isEmpty())
    }
    @Test fun observationStopsWhenSurfaceCloses() {
        val a = LibraryProgress(context, "reader-A")
        var calls = 0
        val stop = a.observe { calls++ }
        a.toggleSaved("planet_venus")
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue(calls > 0)
        stop()
        val before = calls
        a.toggleSaved("planet_venus")
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(before, calls)
    }
}
