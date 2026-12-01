package com.orbitara.astrology.viewmodel

import com.orbitara.astrology.data.AskAuthConfigurationException
import com.orbitara.astrology.data.AskNetworkException
import com.orbitara.astrology.data.AskReleasedException
import com.orbitara.astrology.data.AskUpstreamException
import com.orbitara.astrology.data.PremiumRequiredException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AskErrorMappingTest {

    @Test
    fun `an expired Deep Reading preserves the question without spending it`() {
        val notice = mapAskFailureToNotice(PremiumRequiredException(deepReading = true), walletBalance = 4)

        assertEquals(SystemNoticeKind.PREMIUM_REQUIRED, notice.kind)
        assertEquals("Deep Reading requires Pro. Your question is saved, and you haven’t used a question.", notice.text)
        assertEquals(4, notice.balance)
    }

    @Test
    fun `401 maps to auth configuration notice not generic failure`() {
        val notice = mapAskFailureToNotice(
            error = AskAuthConfigurationException(401, "Unauthorized API Request"),
            walletBalance = 100,
        )

        assertEquals(SystemNoticeKind.AUTH_CONFIGURATION, notice.kind)
        assertNotEquals(SystemNoticeKind.REQUEST_FAILED, notice.kind)
        assertTrue(notice.text.contains("couldn't confirm it's you", ignoreCase = true))
    }

    @Test
    fun `network exception maps to network unavailable notice`() {
        val notice = mapAskFailureToNotice(
            error = AskNetworkException(java.net.SocketTimeoutException("timeout")),
            walletBalance = 100,
        )

        assertEquals(SystemNoticeKind.NETWORK_UNAVAILABLE, notice.kind)
    }

    @Test
    fun `upstream 503 maps to upstream unavailable notice`() {
        val notice = mapAskFailureToNotice(
            error = AskUpstreamException(503, "Service Unavailable"),
            walletBalance = 100,
        )

        assertEquals(SystemNoticeKind.UPSTREAM_UNAVAILABLE, notice.kind)
        assertEquals("The reply service is busy. Your question is saved.", notice.text)
    }

    @Test
    fun `rate limiting shows reader-facing copy and preserves the retry interval`() {
        val error = AskUpstreamException(429, "Too many requests, please try again later.", 12)
        val notice = mapAskFailureToNotice(error, walletBalance = 2)
        assertEquals("A few requests came in close together. Your question is saved.", notice.text)
        assertEquals(2, notice.balance)
        assertEquals(12, error.retryAfterSeconds)
    }

    @Test
    fun `only a released question notice says another reply can be requested`() {
        val error = AskReleasedException(retryAfterSeconds = 5)
        val notice = mapAskFailureToNotice(error, walletBalance = 100)
        assertEquals(SystemNoticeKind.REQUEST_FAILED, notice.kind)
        assertTrue(notice.text.contains("returned the credit"))
        assertEquals(5, error.retryAfterSeconds)
    }
}
