package com.orbitara.astrology.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.random.Random
import kotlinx.datetime.LocalDate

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
@Serializable data class OfferState(val visits: Int = 0, val nextAt: Int = 2, val last: HomeOffer? = null, val invitedAt: Long = 0,
    val shownOn: String? = null, val otherAt: Long = 0, val invited: Boolean = false,
    val notificationAsks: Int = 0, val notificationAt: Long = 0)
@Serializable data class OfferHoldings(val notificationsOn: Boolean, val isPro: Boolean, val hasBirthChart: Boolean, val hasCompatibilityReport: Boolean, val blocked: List<HomeOffer> = emptyList())
@Serializable data class OfferPlan(val state: OfferState, val offer: HomeOffer?)
@Serializable data class SharePromptState(val lastShown: Long = 0, val shows: Int = 0, val dismissals: Int = 0, val shared: Boolean = false)

/** Android's local-day limit, notification priority and three-day sales rest; native code persists. */
object InvitationPolicy {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    internal fun plan(state: OfferState, holdings: OfferHoldings, now: Long, random: Random, day: String): OfferPlan {
        val visit = state.visits + 1
        val next = state.copy(visits = visit)
        if (visit < 2 || state.shownOn == day) return OfferPlan(next, null)
        // Notifications are asked at most three times, three days apart; then they are answered.
        if (!holdings.notificationsOn && state.notificationAsks < 3) {
            val rested = now - state.notificationAt >= 3L * 86_400_000
            return OfferPlan(next, HomeOffer.NOTIFICATIONS.takeIf { rested && it !in holdings.blocked })
        }
        if (visit < state.nextAt || now - state.otherAt < 3L * 86_400_000) return OfferPlan(next, null)
        val pool = buildList {
            // A Pro reader already pays: no packs or reports sold on top.
            if (!holdings.isPro) {
                add(HomeOffer.PRO); add(HomeOffer.PACKS)
                if (!holdings.hasBirthChart) add(HomeOffer.BIRTH_CHART)
                if (!holdings.hasCompatibilityReport) add(HomeOffer.COMPATIBILITY)
            }
        }.filter { it !in holdings.blocked }
        val candidates = pool.filter { it != state.last }.ifEmpty { pool }
        val inviteOk = !state.invited && state.invitedAt == 0L && visit >= 8 && state.last != HomeOffer.INVITE && HomeOffer.INVITE !in holdings.blocked
        val offer = when {
            inviteOk && (candidates.isEmpty() || random.nextInt(10) == 0) -> HomeOffer.INVITE
            candidates.isNotEmpty() -> candidates.random(random)
            else -> null
        }
        return OfferPlan(next, offer)
    }

    fun visitJson(state: String, holdings: String, now: Long, day: String): String? = runCatching {
        LocalDate.parse(day)
        json.encodeToString(plan(json.decodeFromString(state), json.decodeFromString(holdings), now, Random.Default, day))
    }.getOrNull()

    fun shownJson(state: String, offer: String, gap: Int, now: Long, day: String): String? = runCatching {
        require(gap in 3..5)
        LocalDate.parse(day)
        val old = json.decodeFromString<OfferState>(state)
        require(old.shownOn != day)
        val kind = HomeOffer.valueOf(offer)
        json.encodeToString(if (kind == HomeOffer.NOTIFICATIONS) old.copy(shownOn = day, notificationAsks = old.notificationAsks + 1, notificationAt = now)
            else old.copy(shownOn = day, last = kind, nextAt = old.visits + gap, otherAt = now))
    }.getOrNull()

    fun invitedJson(state: String, now: Long): String? = runCatching {
        json.encodeToString(json.decodeFromString<OfferState>(state).copy(invitedAt = now, invited = true))
    }.getOrNull()

    internal fun claimShare(state: SharePromptState, now: Long): SharePromptState? {
        if (state.shared || state.dismissals >= 3 || state.shows >= 6 || now - state.lastShown < 7L * 86_400_000) return null
        return state.copy(lastShown = now, shows = state.shows + 1)
    }
    fun claimShareJson(state: String, now: Long): String? = runCatching {
        claimShare(json.decodeFromString(state), now)?.let { json.encodeToString(it) }
    }.getOrNull()
}
