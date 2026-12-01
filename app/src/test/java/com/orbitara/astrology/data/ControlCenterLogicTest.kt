package com.orbitara.astrology.data

import com.orbitara.astrology.ui.gate.AppGateState
import com.orbitara.astrology.ui.gate.resolveGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ControlCenterLogicTest {

    // ── Flags ──

    @Test
    fun `missing config keeps every feature on`() {
        val config = AppConfig.DEFAULT
        listOf("palmistry", "forecast2027", "sound", "orba", "journal", "tarot", "compatibility").forEach {
            assertTrue(it, config.isEnabled(it))
        }
        assertFalse(config.isEnabled("new_ai_model", default = false))
    }

    @Test
    fun `flags from server override defaults, unknown keys keep default`() {
        val config = AppConfig.parse("""{"flags":{"tarot":false,"journal":true,"bad":"x"}}""")!!
        assertFalse(config.isEnabled("tarot"))
        assertTrue(config.isEnabled("journal"))
        assertTrue(config.isEnabled("palmistry"))
        assertTrue(config.isEnabled("bad"))
    }

    @Test
    fun `unparseable config is rejected so the cached one stays`() {
        assertNull(AppConfig.parse("not json"))
        assertNull(AppConfig.parse("[1,2]"))
        assertNull(AppConfig.parse(""))
    }

    @Test
    fun `maintenance accepts object or boolean`() {
        val obj = AppConfig.parse("""{"maintenance":{"enabled":true,"message":"Back at 6"}}""")!!
        assertTrue(obj.maintenanceEnabled)
        assertEquals("Back at 6", obj.maintenanceMessage)
        assertTrue(AppConfig.parse("""{"maintenance":true}""")!!.maintenanceEnabled)
        assertFalse(AppConfig.parse("""{}""")!!.maintenanceEnabled)
    }

    // ── Version gate ──

    @Test
    fun `version gate only applies to a positive minimum above this build`() {
        assertFalse(AppConfig.DEFAULT.requiresUpdate(77))
        val config = AppConfig.parse("""{"minSupportedVersionCode":80}""")!!
        assertTrue(config.requiresUpdate(77))
        assertFalse(config.requiresUpdate(80))
        assertFalse(config.requiresUpdate(81))
        assertFalse(AppConfig.parse("""{"minSupportedVersionCode":0}""")!!.requiresUpdate(1))
    }

    @Test
    fun `gate priority is suspended, then update, then maintenance`() {
        assertEquals(AppGateState.None, resolveGate(false, false, false))
        assertEquals(AppGateState.Maintenance, resolveGate(false, false, true))
        assertEquals(AppGateState.UpdateRequired, resolveGate(false, true, true))
        assertEquals(AppGateState.Suspended, resolveGate(true, true, true))
    }

    // ── Announcement ──

    @Test
    fun `announcement dismissal key uses server id when present`() {
        val a = AppConfig.parse("""{"announcement":{"enabled":true,"id":"abc","title":"Hi","body":"B"}}""")!!.announcement!!
        assertEquals("announcement_dismissed_abc", a.dismissKey)
    }

    @Test
    fun `announcement key changes when the copy changes`() {
        val one = AppConfig.parse("""{"announcement":{"enabled":true,"title":"Hi","body":"One"}}""")!!.announcement!!
        val same = AppConfig.parse("""{"announcement":{"enabled":true,"title":"Hi","body":"One"}}""")!!.announcement!!
        val two = AppConfig.parse("""{"announcement":{"enabled":true,"title":"Hi","body":"Two"}}""")!!.announcement!!
        assertEquals(one.dismissKey, same.dismissKey)
        assertNotEquals(one.dismissKey, two.dismissKey)
    }

    @Test
    fun `disabled or empty announcement is not shown`() {
        assertNull(AppConfig.parse("""{"announcement":{"enabled":false,"title":"Hi"}}""")!!.announcement)
        assertNull(AppConfig.parse("""{"announcement":{"enabled":true,"title":" ","body":""}}""")!!.announcement)
    }

    // ── Paywall overrides ──

    @Test
    fun `paywall override parses copy and experiment ids, blanks become null`() {
        val config = AppConfig.parse(
            """{"paywall":{"pro":{"headline":"New","subtitle":" ","benefits":["A","B"],"variantId":"B"}},
               "experimentAssignments":{"expHeadline":"B"}}"""
        )!!
        val pro = config.paywallFor("pro")!!
        assertEquals("New", pro.headline)
        assertNull(pro.subtitle)
        assertNull(pro.cta)
        assertEquals(listOf("A", "B"), pro.benefits)
        assertEquals("B", pro.variantId)
        assertEquals("expHeadline", pro.experimentId)
        assertNull(config.paywallFor("natal"))
    }

    // ── Telemetry batching ──

    @Test
    fun `queue trims oldest events beyond the cap`() {
        val q = TelemetryQueue(maxSize = 200)
        repeat(250) { q.add("e$it", it.toLong()) }
        assertEquals(200, q.size)
        assertEquals("e50", q.nextBatch(1).single().name)
    }

    @Test
    fun `batches are capped and acknowledged events leave the queue`() {
        val q = TelemetryQueue()
        repeat(70) { q.add("e$it", it.toLong()) }
        val batch = q.nextBatch(50)
        assertEquals(50, batch.size)
        q.acknowledge(batch)
        assertEquals(20, q.size)
        assertEquals("e50", q.nextBatch(50).first().name)
    }

    @Test
    fun `failed events are dropped after three attempts`() {
        val q = TelemetryQueue(maxAttempts = 3)
        q.add("a", 1)
        repeat(2) { assertEquals(0, q.recordFailure(q.nextBatch(50))) }
        assertEquals(1, q.size)
        assertEquals(1, q.recordFailure(q.nextBatch(50)))
        assertEquals(0, q.size)
    }

    @Test
    fun `buffer round-trips through disk format`() {
        val q = TelemetryQueue()
        q.add("paywall_viewed", 5, mapOf("placement" to "pro"))
        val restored = TelemetryFormat.decodeBuffer(TelemetryFormat.encodeBuffer(q.snapshot()))
        assertEquals(1, restored.size)
        assertEquals("paywall_viewed", restored[0].name)
        assertEquals(mapOf("placement" to "pro"), restored[0].props)
    }

    @Test
    fun `restored Ask events only travel with their own account`() {
        val original = TelemetryQueue()
        original.add("ask_answered", 1, owner = "first-account")
        original.add("ask_pro_trial_started", 2, owner = "second-account")
        original.add("session_start", 3)
        val q = TelemetryQueue()
        q.restore(TelemetryFormat.decodeBuffer(TelemetryFormat.encodeBuffer(original.snapshot())))
        val second = q.nextBatch(50, owner = "second-account")
        assertEquals(listOf("ask_pro_trial_started", "session_start"), second.map { it.name })
        assertFalse(TelemetryFormat.encodeBatch(second, emptyMap()).contains("second-account"))
        q.acknowledge(second)
        assertEquals("ask_answered", q.nextBatch(50, owner = "first-account").single().name)
    }

    @Test
    fun `only allow-listed props are kept`() {
        val props = TelemetryFormat.sanitizeProps(
            mapOf("placement" to "pro", "name" to "Asha", "birthDate" to "1990-01-01", "variantId" to null),
        )
        assertEquals(mapOf("placement" to "pro"), props)
    }

    @Test
    fun `surfaces map to control center placements`() {
        assertEquals("pro", TelemetryFormat.placementForSurface("subscription"))
        assertEquals("forecast2027", TelemetryFormat.placementForSurface("year_forecast_2027"))
    }

    @Test
    fun `install source comes from utm_source`() {
        assertEquals("google-play", TelemetryFormat.sourceFromReferrer("utm_source=google-play&utm_medium=organic"))
        assertEquals("referral", TelemetryFormat.sourceFromReferrer("ref=ABC123"))
        assertEquals("unknown", TelemetryFormat.sourceFromReferrer(null))
    }

    @Test
    fun `blocked body is recognised`() {
        assertTrue(AccountStatus.isBlockedBody("""{"error":"Account suspended","blocked":true}"""))
        assertFalse(AccountStatus.isBlockedBody("""{"error":"Premium entitlement required"}"""))
        assertFalse(AccountStatus.isBlockedBody("nope"))
    }
}
