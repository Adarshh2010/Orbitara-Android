package com.orbitara.astrology.viewmodel

import com.orbitara.astrology.data.AskAuthConfigurationException
import com.orbitara.astrology.data.AskNetworkException
import com.orbitara.astrology.data.AskReleasedException
import com.orbitara.astrology.data.AskUpstreamException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AskErrorMappingTest {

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
        assertTrue(notice.text.contains("complete the reply", ignoreCase = true))
    }

    @Test
    fun `only a released question notice says another reply can be requested`() {
        val notice = mapAskFailureToNotice(AskReleasedException(), walletBalance = 100)
        assertEquals(SystemNoticeKind.REQUEST_FAILED, notice.kind)
        assertTrue(notice.text.contains("available again"))
    }
}
