package com.orbitara.astrology.data

import org.junit.Assert.*
import org.junit.Test

class BackupSessionFenceTest {
    @Test fun signedOutSessionsCannotStartABackup() {
        assertNull(BackupSessionFence().capture(null))
    }

    @Test fun switchingAccountsRejectsThePreviousRestore() {
        val fence = BackupSessionFence()
        val ticket = fence.capture("first")!!
        var applied = false
        assertTrue(runCatching { fence.applyIfCurrent(ticket, { "second" }) { applied = true } }.isFailure)
        assertFalse(applied)
    }

    @Test fun signingBackIntoTheSameAccountDoesNotReviveOldWork() {
        val fence = BackupSessionFence()
        val old = fence.capture("first")!!
        fence.invalidate()
        assertFalse(fence.isCurrent(old, "first"))
        assertTrue(fence.isCurrent(fence.capture("first")!!, "first"))
    }

    @Test fun aCurrentRestoreCanApplyOnceTheAccountIsChecked() {
        val fence = BackupSessionFence()
        assertEquals("restored", fence.applyIfCurrent(fence.capture("first")!!, { "first" }) { "restored" })
    }
}
