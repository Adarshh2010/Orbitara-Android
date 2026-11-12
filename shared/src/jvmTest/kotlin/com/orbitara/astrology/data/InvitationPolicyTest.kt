package com.orbitara.astrology.data

import android.content.Context
import android.content.SharedPreferences
import com.orbitara.astrology.reference.OfferRotation as AndroidOffers
import com.orbitara.astrology.reference.SharePromptPolicy as AndroidShare
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.io.File
import kotlin.random.Random
import kotlin.test.*

class InvitationPolicyTest {
    private val now = 1_790_000_000_000L

    private val day = "2026-11-06"

    @Test fun nativeCounterFixturesRetainDailyRestAndLegacyInvitationState() {
        val state = OfferState(visits = 10)
        val notification = Json.decodeFromString<OfferState>(InvitationPolicy.shownJson(Json.encodeToString(state), "NOTIFICATIONS", 3, now, day)!!)
        val sales = Json.decodeFromString<OfferState>(InvitationPolicy.shownJson(Json.encodeToString(state), "PRO", 5, now, day)!!)
        val invited = Json.decodeFromString<OfferState>(InvitationPolicy.invitedJson(Json.encodeToString(sales), now)!!)
        val json = Json { encodeDefaults = true }
        File("build/invitation-fixtures/cases.json").apply {
            parentFile.mkdirs(); writeText(json.encodeToString(listOf(notification, sales, invited)))
        }
    }

    @Test fun dailyPriorityAndSelectionMatchCurrentAndroid() {
        val date = java.time.LocalDate.parse(day)
        for (bits in 0..15) for (last in listOf(null) + HomeOffer.entries) for (visits in listOf(0, 1, 4, 7, 12)) for (seed in 0..20) {
            val holdings = OfferHoldings(bits and 1 != 0, bits and 2 != 0, bits and 4 != 0, bits and 8 != 0)
            val state = OfferState(visits = visits, nextAt = 4, last = last)
            val context = PolicyContext()
            context.getSharedPreferences("orbitara_offers", 0).edit().putInt("visits", visits)
                .putInt("next_at", 4).putString("last", last?.name).apply()
            val reference = AndroidOffers.onVisit(context, AndroidOffers.Holdings(holdings.notificationsOn, holdings.isPro, holdings.hasBirthChart, holdings.hasCompatibilityReport), Random(seed), now, date)
            val actual = InvitationPolicy.plan(state, holdings, now, Random(seed), day)
            assertEquals(reference?.offer?.name, actual.offer?.name)
            assertEquals(visits + 1, actual.state.visits)
        }
    }

    @Test fun dailyLimitThreeDayRestAndInviteSuppressionMatchAndroid() {
        val date = java.time.LocalDate.parse(day)
        val holdings = OfferHoldings(true, false, false, false)
        for (kind in HomeOffer.entries) for (seed in 0..10) {
            val state = OfferState(visits = 10)
            val context = PolicyContext()
            val prefs = context.getSharedPreferences("orbitara_offers", 0)
            prefs.edit().putInt("visits", 10).apply()
            AndroidOffers.markShown(context, AndroidOffers.Due(AndroidOffers.Offer.valueOf(kind.name), 10), Random(seed), now, date)
            val gap = Random(seed).nextInt(3, 6)
            val shown = Json.decodeFromString<OfferState>(InvitationPolicy.shownJson(Json.encodeToString(state), kind.name, gap, now, day)!!)
            assertEquals(prefs.getString("shown_on", null), shown.shownOn)
            assertEquals(prefs.getInt("next_at", 2), shown.nextAt)
            assertEquals(prefs.getLong("other_at", 0), shown.otherAt)
            assertEquals(prefs.getString("last", null), shown.last?.name)
            assertNull(InvitationPolicy.plan(shown, holdings, now, Random(seed), day).offer)
            assertNull(InvitationPolicy.shownJson(Json.encodeToString(shown), kind.name, gap, now, day))
        }
        val state = OfferState(visits = 20, nextAt = 2, otherAt = now)
        assertNull(InvitationPolicy.plan(state, holdings, now + 3L * 86_400_000 - 1, Random(1), "2026-11-09").offer)
        assertNotNull(InvitationPolicy.plan(state, holdings, now + 3L * 86_400_000, Random(1), "2026-11-09").offer)
        assertNull(InvitationPolicy.plan(state, holdings, now - 1, Random(1), "2026-11-05").offer)
        assertEquals(HomeOffer.NOTIFICATIONS, InvitationPolicy.plan(state, holdings.copy(notificationsOn = false), now, Random(1), day).offer)
        assertNull(InvitationPolicy.plan(state, holdings.copy(notificationsOn = false, blocked = listOf(HomeOffer.NOTIFICATIONS)), now, Random(1), day).offer)
        val fullyOwned = OfferHoldings(true, true, true, true)
        assertNull(InvitationPolicy.plan(OfferState(visits = 6), fullyOwned, now, Random(1), day).offer)
        assertEquals(HomeOffer.INVITE, InvitationPolicy.plan(OfferState(visits = 7), fullyOwned, now, Random(1), day).offer)
        for (old in listOf(OfferState(visits = 20, invited = true), OfferState(visits = 20, invitedAt = 123))) {
            assertNull(InvitationPolicy.plan(old, fullyOwned, now, Random(1), day).offer)
        }
        assertNull(InvitationPolicy.shownJson("{}", "PRO", 2, now, day))
        assertNull(InvitationPolicy.visitJson("{}", Json.encodeToString(holdings), now, "bad-date"))
    }

    @Test fun notificationsAreAskedThreeTimesAndAProReaderIsSoldNothing() {
        val off = OfferHoldings(notificationsOn = false, isPro = false, hasBirthChart = false, hasCompatibilityReport = false)
        var state = OfferState(visits = 5)
        var asks = 0
        for (d in 0 until 30) {
            val at = now + d * 86_400_000L
            val date = java.time.LocalDate.parse(day).plusDays(d.toLong()).toString()
            val plan = InvitationPolicy.plan(state, off, at, Random(d), date)
            state = plan.state
            val offer = plan.offer ?: continue
            if (offer == HomeOffer.NOTIFICATIONS) asks++ else assertEquals(3, asks)
            state = Json.decodeFromString(InvitationPolicy.shownJson(Json.encodeToString(state), offer.name, 3, at, date)!!)
        }
        assertEquals(3, asks)
        val pro = OfferHoldings(notificationsOn = true, isPro = true, hasBirthChart = false, hasCompatibilityReport = false)
        assertNull(InvitationPolicy.plan(OfferState(visits = 5, invited = true), pro, now, Random(1), day).offer)
    }

    @Test fun shareFatigueMatchesAndroid() {
        for (shows in 0..7) for (dismissals in 0..4) for (shared in listOf(false, true)) for (age in listOf(0L, 6L, 7L, 20L)) {
            val state = SharePromptState(now - age * 86_400_000, shows, dismissals, shared)
            val context = PolicyContext()
            context.getSharedPreferences("share_prompt_policy", 0).edit().putLong("last_shown_ms", state.lastShown)
                .putInt("shows", shows).putInt("dismissals", dismissals).putBoolean("shared", shared).apply()
            val allowed = AndroidShare.claimShowing(context, now)
            val actual = InvitationPolicy.claimShare(state, now)
            assertEquals(allowed, actual != null)
            if (actual != null) { assertEquals(shows + 1, actual.shows); assertEquals(now, actual.lastShown) }
        }
    }

    @Test fun codeDerivationMatchesAndroidAndInputIsBounded() {
        val alphabet = "23456789ABCDEFGHJKMNPQRSTVWXYZ"
        for (uid in listOf("reader", "user_a", "anon-123", "😀", "आकाश")) for (attempt in 0..2) {
            val bytes = MessageDigest.getInstance("SHA-256").digest("$uid#$attempt".toByteArray(Charsets.UTF_8))
            val expected = bytes.take(10).map { alphabet[(it.toInt() and 255) % alphabet.length] }.joinToString("")
            val hex = bytes.joinToString("") { "%02x".format(it) }
            assertEquals(expected, ReferralPolicy.codeFromDigest(hex))
        }
        assertEquals("ABCD1234", ReferralPolicy.normalize(" abcd1234 "))
        for (bad in listOf("", "abc", "A".repeat(13), "abc/xyz", "https://x", "😀😀😀😀")) assertNull(ReferralPolicy.normalize(bad))
        assertNull(ReferralPolicy.codeFromDigest("bad"))
        assertEquals(5, ReferralPolicy.REWARD_QUESTIONS)
    }
}

private class PolicyContext : Context() {
    private val stores = mutableMapOf<String, SharedPreferences>()
    override fun getSharedPreferences(name: String, mode: Int): SharedPreferences = stores.getOrPut(name) { PolicyPreferences() }
}
private class PolicyPreferences : SharedPreferences {
    private val values = mutableMapOf<String, Any?>()
    override fun getLong(key: String, defValue: Long) = values[key] as? Long ?: defValue
    override fun getInt(key: String, defValue: Int) = values[key] as? Int ?: defValue
    override fun getBoolean(key: String, defValue: Boolean) = values[key] as? Boolean ?: defValue
    override fun getString(key: String, defValue: String?) = values[key] as? String ?: defValue
    override fun edit() = object : SharedPreferences.Editor {
        override fun putLong(key: String, value: Long) = apply { values[key] = value }
        override fun putInt(key: String, value: Int) = apply { values[key] = value }
        override fun putBoolean(key: String, value: Boolean) = apply { values[key] = value }
        override fun putString(key: String, value: String?) = apply { values[key] = value }
        override fun apply() {}
    }
}
