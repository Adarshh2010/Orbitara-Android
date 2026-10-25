package com.orbitara.astrology.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppConfigAndTensionTest {
    @Test fun configMatchesAndroid() {
        val fixtures = listOf(
            null, "", "broken", "[]", "null", "{}",
            """{"flags":{"tarot":false,"orba":true,"unknown":true,"wrong":5},"maintenance":{"enabled":true,"message":" Back soon "},"minSupportedVersionCode":99} """,
            """{"flags":{"tarot":"false"},"maintenance":true,"supportEmail":"support@myorbitara.app","privacyUrl":"https://myorbitara.app/privacy.html"}""",
            """{"announcement":{"title":" News ","body":" Updated ","link":"orbitara://tarot","level":"critical"}}""",
            """{"announcement":{"id":"edition-1","title":"News","body":"Update","enabled":false}}""",
            """{"announcement":{"title":"  ","body":""}}""",
            """{"announcement":{"body":"Only body","link":"https://myorbitara.app","level":"warning"},"minSupportedVersionCode":"2.4"}""",
            """{"paywall":{"home":{"headline":"Headline","subtitle":"Details","cta":"See Pro","benefits":["One",4,"Two"],"variantId":"b"}},"experimentAssignments":{"test":"b"}}""",
            """{"paywall":{"home":{"variantId":"b","experimentId":"explicit"}},"experimentAssignments":{"one":"a","two":"b"}}"""
        )
        for (raw in fixtures) {
            val actual = AppConfig.parse(raw)
            val reference = com.orbitara.astrology.reference.AppConfig.parse(raw)
            assertEquals(reference == null, actual == null, raw)
            if (actual == null || reference == null) continue
            assertEquals(reference.flags, actual.flags, raw)
            assertEquals(reference.maintenanceEnabled, actual.maintenanceEnabled, raw)
            assertEquals(reference.maintenanceMessage, actual.maintenanceMessage, raw)
            assertEquals(reference.minSupportedVersionCode, actual.minSupportedVersionCode, raw)
            assertEquals(reference.supportEmailOrDefault, actual.supportEmailOrDefault, raw)
            assertEquals(reference.privacyUrl, actual.privacyUrl, raw)
            assertEquals(reference.termsUrl, actual.termsUrl, raw)
            assertEquals(reference.announcement?.toString(), actual.announcement?.toString(), raw)
            assertEquals(reference.announcement?.dismissKey, actual.announcement?.dismissKey, raw)
            assertEquals(reference.paywall.mapValues { it.value.toString() }, actual.paywall.mapValues { it.value.toString() }, raw)
            assertEquals(reference.experimentAssignments, actual.experimentAssignments, raw)
        }
    }

    @Test fun defaultsAndContentIds() {
        assertTrue(AppConfig.DEFAULT.isEnabled("journal"))
        assertFalse(AppConfig.DEFAULT.requiresUpdate(1))
        assertNull(AppConfig.parse("{broken"))
        assertTrue(assertNotNull(AppConfig.parse("{}" )).isEnabled("new_feature"))
        for (text in listOf("A", "edited", "आसमान", "☾", "a\u0000b", "😀")) {
            val expected = com.orbitara.astrology.reference.AppAnnouncement.contentId(text, "Body", "orbitara://ask")
            assertEquals(expected, AppAnnouncement.contentId(text, "Body", "orbitara://ask"))
        }
        assertFalse(AppAnnouncement.contentId("A", "B", null) == AppAnnouncement.contentId("A", "Edited", null))
    }

    @Test fun tensionUsesTheSameRealSkyAsAndroid() {
        var tense = 0
        var ordinary = 0
        for (day in 0 until 730) {
            val jd = 2460676.5 + day + 0.5
            val actual = SkyTension.today(jd)
            assertEquals(com.orbitara.astrology.reference.SkyTension.today(jd), actual, "JD $jd")
            if (actual == null) ordinary++ else tense++
        }
        assertTrue(tense > 0 && ordinary > 0, "Do not show a tense-sky line every day")
    }
}
