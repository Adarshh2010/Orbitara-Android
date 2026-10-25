package com.orbitara.astrology.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.random.Random

object ReferralPolicy {
    const val REWARD_QUESTIONS = 5
    private const val ALPHABET = "23456789ABCDEFGHJKMNPQRSTVWXYZ"
    fun normalize(raw: String?): String? = raw?.trim()?.uppercase()?.takeIf { Regex("^[A-Z0-9]{4,12}$").matches(it) }
    /** SHA-256 is supplied by the platform, then mapped exactly as Android's deriveCode. */
    fun codeFromDigest(hex: String): String? = runCatching {
        require(hex.length == 64 && hex.all { it.digitToIntOrNull(16) != null })
        (0 until 10).map { ALPHABET[hex.substring(it * 2, it * 2 + 2).toInt(16) % ALPHABET.length] }.joinToString("")
    }.getOrNull()
}

@Serializable enum class HomeOffer { NOTIFICATIONS, PRO, PACKS, BIRTH_CHART, COMPATIBILITY, INVITE }
@Serializable data class OfferState(val visits: Int = 0, val nextAt: Int = 2, val last: HomeOffer? = null, val invitedAt: Long = 0)
@Serializable data class OfferHoldings(val notificationsOn: Boolean, val isPro: Boolean, val hasBirthChart: Boolean, val hasCompatibilityReport: Boolean, val blocked: List<HomeOffer> = emptyList())
@Serializable data class OfferPlan(val state: OfferState, val offer: HomeOffer?)
@Serializable data class SharePromptState(val lastShown: Long = 0, val shows: Int = 0, val dismissals: Int = 0, val shared: Boolean = false)

/** Android's visit cadence, weighted eligibility and invite fatigue limits; native code persists. */
object InvitationPolicy {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    internal fun plan(state: OfferState, holdings: OfferHoldings, now: Long, random: Random): OfferPlan {
        val visit = state.visits + 1
        val next = state.copy(visits = visit)
        if (visit < 2 || visit < state.nextAt) return OfferPlan(next, null)
        val pool = buildList {
            if (!holdings.notificationsOn) { add(HomeOffer.NOTIFICATIONS); add(HomeOffer.NOTIFICATIONS) }
            if (!holdings.isPro) { add(HomeOffer.PRO); add(HomeOffer.PACKS) }
            if (!holdings.hasBirthChart) add(HomeOffer.BIRTH_CHART)
            if (!holdings.hasCompatibilityReport) add(HomeOffer.COMPATIBILITY)
            if (now - state.invitedAt >= 14L * 86_400_000) add(HomeOffer.INVITE)
        }.filter { it !in holdings.blocked }
        if (pool.isEmpty()) return OfferPlan(next, null)
        val candidates = pool.filter { it != state.last }.ifEmpty { pool }
        return OfferPlan(next, candidates.random(random))
    }

    fun visitJson(state: String, holdings: String, now: Long): String? = runCatching {
        json.encodeToString(plan(json.decodeFromString(state), json.decodeFromString(holdings), now, Random.Default))
    }.getOrNull()

    fun shownJson(state: String, offer: String, gap: Int): String? = runCatching {
        require(gap in 2..4)
        val old = json.decodeFromString<OfferState>(state)
        json.encodeToString(old.copy(last = HomeOffer.valueOf(offer), nextAt = old.visits + gap))
    }.getOrNull()

    fun invitedJson(state: String, now: Long): String? = runCatching {
        json.encodeToString(json.decodeFromString<OfferState>(state).copy(invitedAt = now))
    }.getOrNull()

    internal fun claimShare(state: SharePromptState, now: Long): SharePromptState? {
        if (state.shared || state.dismissals >= 3 || state.shows >= 6 || now - state.lastShown < 7L * 86_400_000) return null
        return state.copy(lastShown = now, shows = state.shows + 1)
    }
    fun claimShareJson(state: String, now: Long): String? = runCatching {
        claimShare(json.decodeFromString(state), now)?.let { json.encodeToString(it) }
    }.getOrNull()
}
