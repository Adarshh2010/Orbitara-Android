package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudProfileRecoveryTest {
    @Test
    fun `incomplete backup cannot hide an existing mirror for the same UID`() {
        val backup = mapOf("profile_name" to "Partial backup", "profile_birthDay" to 29L)
        val mirror = mapOf("name" to "Asha", "birthDate" to "1996-02-29", "birthPlace" to "Mumbai", "birthTime" to "08:45")
        val profile = CloudProfileDecoder.recover(backup, mirror, "Google name")

        assertEquals("Asha", profile?.name)
        assertEquals("1996", profile?.birthYear)
        assertEquals("08:45", profile?.birthTime)
        assertEquals("Mumbai", profile?.birthPlace)
    }

    @Test
    fun `complete backup keeps its saved name and mixed legacy date fields`() {
        val backup = mapOf("profile_name" to "  Asha  ", "profile_birthYear" to 2000L,
            "profile_birthMonth" to "02", "profile_birthDay" to 29, "profile_birthTime" to "unknown")
        val profile = CloudProfileDecoder.recover(backup, mapOf("name" to "Older name"), "Google name")

        assertEquals("Asha", profile?.name)
        assertEquals(29, profile?.birthDay)
        assertEquals("unknown", profile?.birthTime)
    }

    @Test
    fun `identity-only records are missing but damaged birth details remain recoverable by retry`() {
        val identity = mapOf("name" to "Asha", "birthDate" to null)
        val damaged = mapOf("birthDate" to "1997-02-29")

        assertFalse(CloudProfileDecoder.hasBirthDetails(identity))
        assertTrue(CloudProfileDecoder.hasBirthDetails(damaged))
        assertNull(CloudProfileDecoder.recover(identity, damaged, null))
        val unnamed = CloudProfileDecoder.recover(emptyMap(), mapOf("birthDate" to "1996-02-29"), null)
        assertEquals("Reader", unnamed?.name)
        assertEquals("", unnamed?.birthTime)
    }

    @Test
    fun `returning account does not enter profile setup after a missing or failed read`() {
        assertEquals(ProfileRecoveryRoute.MISSING, profileRecoveryRoute(ProfileRestoreResult.MISSING, false, false))
        assertEquals(ProfileRecoveryRoute.RETRY, profileRecoveryRoute(ProfileRestoreResult.FAILED, false, false))
        assertEquals(ProfileRecoveryRoute.CHART, profileRecoveryRoute(ProfileRestoreResult.FAILED, true, false))
        assertEquals(ProfileRecoveryRoute.SIGN_IN, profileRecoveryRoute(ProfileRestoreResult.ACCOUNT_CHANGED, true, true))
    }

    @Test
    fun `verified new signup can resume after an empty cloud read`() {
        assertEquals(ProfileRecoveryRoute.RETRY, profileRecoveryRoute(ProfileRestoreResult.FAILED, false, true))
        assertEquals(ProfileRecoveryRoute.SETUP, profileRecoveryRoute(ProfileRestoreResult.MISSING, false, true))
        assertEquals(ProfileRecoveryRoute.CHART, profileRecoveryRoute(ProfileRestoreResult.RESTORED, true, true))
    }
}
