package com.orbitara.astrology.utils

import android.net.Uri
import com.orbitara.astrology.BuildConfig

/**
 * The single place an install link is built.
 *
 * Every link the app puts in front of another person points at the Play listing rather
 * than at a website, for one reason: Play hands the whole `referrer` string back to the
 * app on first launch through the Install Referrer API, and to Play Console and Firebase
 * as campaign attribution. That is what turns a share from a nice gesture into a
 * measurable acquisition channel — without it there is no way to tell an install that
 * came from a shared match card apart from one that came from a store search.
 *
 * The parameters are the standard UTM triple plus an optional `ref`:
 *
 *  - `utm_source` is always the app itself, so organic Play traffic stays separable.
 *  - `utm_medium` is the surface the link left from — which of the four cards, or the
 *    invite screen. This is the number that says which card is actually worth sharing.
 *  - `utm_campaign` separates a card someone posted from a deliberate friend invite.
 *  - `ref` carries the referring user's code so the reward can be paid to both sides.
 *
 * Nothing here is a tracking identifier: `ref` is a code the user chose to hand out, and
 * the rest are constants.
 */
object InviteLink {

    private const val PLAY_STORE_LISTING = "https://play.google.com/store/apps/details"

    private const val SOURCE = "orbitara_app"

    /** A card the user posted or forwarded. */
    private const val CAMPAIGN_SHARE = "in_app_share"

    /** A deliberate invite sent to earn the referral reward. */
    private const val CAMPAIGN_INVITE = "friend_invite"

    /**
     * Link for a shared story card. [cardType] is the card's own id — `match_card`,
     * `natal_chart`, `reading`, `streak` — so the medium breakdown reads as the list of
     * cards rather than as a single "share" bucket.
     */
    fun forShare(cardType: String, referralCode: String? = null): String =
        build(medium = cardType, campaign = CAMPAIGN_SHARE, referralCode = referralCode)

    /**
     * Link for the invite surface, where earning the reward is the whole point.
     *
     * [referralCode] is nullable because it is registered asynchronously — a user who taps
     * Invite in the first seconds after signing in may not have one yet. Sending them out
     * with a link that installs the app and attributes the campaign, minus the reward, is
     * better than blocking the share sheet on a Firestore round-trip.
     */
    fun forInvite(referralCode: String?): String =
        build(medium = "invite", campaign = CAMPAIGN_INVITE, referralCode = referralCode)

    private fun build(medium: String, campaign: String, referralCode: String?): String {
        // Assembled as its own query string and then handed to Play as one value. Play
        // percent-decodes `referrer` exactly once before delivering it, so the inner `&`
        // and `=` have to arrive encoded — letting appendQueryParameter do that is the
        // difference between the app reading four parameters and reading one long one.
        val referrer = Uri.Builder()
            .appendQueryParameter("utm_source", SOURCE)
            .appendQueryParameter("utm_medium", medium)
            .appendQueryParameter("utm_campaign", campaign)
            .apply {
                if (!referralCode.isNullOrBlank()) appendQueryParameter("ref", referralCode)
            }
            .build()
            .query
            .orEmpty()

        return Uri.parse(PLAY_STORE_LISTING)
            .buildUpon()
            .appendQueryParameter("id", BuildConfig.APPLICATION_ID)
            .appendQueryParameter("referrer", referrer)
            .build()
            .toString()
    }
}
