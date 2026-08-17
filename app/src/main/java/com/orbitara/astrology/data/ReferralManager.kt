package com.orbitara.astrology.data

import android.content.Context

/**
 * Referral attribution boundary.
 *
 * The former implementation created Firestore referral records and then granted both rewards
 * by changing [SubscriptionManager]'s local wallet mirror. The server is authoritative for that
 * wallet, so the next account refresh removed the credits. It also meant referral redemption was
 * not one trusted transaction.
 *
 * Referrals therefore remain deliberately disabled until the existing backend owns validation,
 * abuse controls, idempotency and both wallet grants. These no-op entry points preserve current
 * deep-link and lifecycle call sites without collecting referral codes or promising a reward the
 * production system cannot persist. Invite and share links still carry campaign attribution.
 */
object ReferralManager {

    /** No referral state is initialized while server-authoritative rewards are unavailable. */
    fun initialize(@Suppress("UNUSED_PARAMETER") context: Context) = Unit

    /** Referral codes are never attached to outgoing links while rewards are disabled. */
    fun shareCode(@Suppress("UNUSED_PARAMETER") context: Context): String? = null

    /** Incoming codes are intentionally not retained or redeemed on the client. */
    fun captureCode(
        @Suppress("UNUSED_PARAMETER") context: Context,
        @Suppress("UNUSED_PARAMETER") rawCode: String?,
    ) = Unit

    /** There is no referral state to clear. Kept as a stable lifecycle boundary. */
    fun onSignedOut(@Suppress("UNUSED_PARAMETER") context: Context) = Unit
}
