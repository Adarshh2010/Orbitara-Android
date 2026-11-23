package com.orbitara.astrology.data

import android.content.Context
import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.ArgumentMatchers.anyBoolean
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

class PendingProfileSetupTest {
    @Test
    fun `only the same unfinished signup can resume on a fresh login`() {
        val app = mock(Context::class.java)
        val preferences = mock(SharedPreferences::class.java)
        val edit = mock(SharedPreferences.Editor::class.java)
        val flags = mutableMapOf<String, Boolean>()
        `when`(app.applicationContext).thenReturn(app)
        `when`(app.getSharedPreferences(PendingProfileSetup.PREFS, Context.MODE_PRIVATE)).thenReturn(preferences)
        `when`(preferences.edit()).thenReturn(edit)
        `when`(preferences.getBoolean(anyString(), anyBoolean())).thenAnswer {
            flags[it.getArgument<String>(0)] ?: it.getArgument<Boolean>(1)
        }
        `when`(edit.putBoolean(anyString(), anyBoolean())).thenAnswer {
            flags[it.getArgument(0)] = it.getArgument(1)
            edit
        }
        `when`(edit.remove(anyString())).thenAnswer {
            flags.remove(it.getArgument<String>(0))
            edit
        }

        val signup = PendingProfileSetup(app)
        signup.mark("account-a")
        signup.mark("account-b")
        val reopened = PendingProfileSetup(app)
        assertTrue(reopened.contains("account-a"))
        assertEquals(ProfileRecoveryRoute.SETUP, profileRecoveryRoute(ProfileRestoreResult.MISSING, false, reopened.contains("account-a")))
        assertEquals(ProfileRecoveryRoute.MISSING, profileRecoveryRoute(ProfileRestoreResult.MISSING, false, reopened.contains("account-c")))

        reopened.complete("account-a")
        assertFalse(PendingProfileSetup(app).contains("account-a"))
        assertTrue(PendingProfileSetup(app).contains("account-b"))
    }
}
