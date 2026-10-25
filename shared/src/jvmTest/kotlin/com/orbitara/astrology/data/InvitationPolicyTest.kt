package com.orbitara.astrology.data

import android.content.Context
import android.content.SharedPreferences
import com.orbitara.astrology.reference.OfferRotation as AndroidOffers
import com.orbitara.astrology.reference.SharePromptPolicy as AndroidShare
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import kotlin.random.Random
import kotlin.test.*

class InvitationPolicyTest {
    private val now = 1_790_000_000_000L

    @Test fun weightedSelectionAndVisitsMatchAndroid() {
        for (bits in 0..15) for (last in listOf(null) + HomeOffer.entries) for (visits in listOf(0, 1, 4, 12)) for (seed in 0..20) {
            val holdings = OfferHoldings(bits and 1 != 0, bits and 2 != 0, bits and 4 != 0, bits and 8 != 0)
            val state = OfferState(visits = visits, nextAt = 4, last = last)
            val context = PolicyContext()
            context.getSharedPreferences("orbitara_offers", 0).edit().putInt("visits", visits)
                .putInt("next_at", 4).putString("last", last?.name).apply()
            val reference = AndroidOffers.onVisit(context, AndroidOffers.Holdings(holdings.notificationsOn, holdings.isPro, holdings.hasBirthChart, holdings.hasCompatibilityReport), Random(seed), now)
            val actual = InvitationPolicy.plan(state, holdings, now, Random(seed))
            assertEquals(reference?.offer?.name, actual.offer?.name)
            assertEquals(visits + 1, actual.state.visits)
        }
    }

    @Test fun cadenceAndInviteRest() {
        val state = OfferState(visits = 5)
        for (gap in 2..4) {
            val shown = Json.decodeFromString<OfferState>(InvitationPolicy.shownJson(Json.encodeToString(state), "PRO", gap)!!)
            assertEquals(5 + gap, shown.nextAt)
            assertEquals(HomeOffer.PRO, shown.last)
        }
        assertNull(InvitationPolicy.shownJson(Json.encodeToString(state), "PRO", 1))
        val fullyOwned = OfferHoldings(true, true, true, true)
        assertNull(InvitationPolicy.plan(state.copy(invitedAt = now - 13L * 86_400_000), fullyOwned, now, Random(1)).offer)
        assertEquals(HomeOffer.INVITE, InvitationPolicy.plan(state.copy(invitedAt = now - 14L * 86_400_000), fullyOwned, now, Random(1)).offer)
        val onlyPaused = fullyOwned.copy(blocked = listOf(HomeOffer.INVITE))
        assertNull(InvitationPolicy.plan(state, onlyPaused, now, Random(1)).offer)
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
