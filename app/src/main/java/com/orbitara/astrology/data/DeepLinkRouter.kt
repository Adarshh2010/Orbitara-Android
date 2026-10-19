package com.orbitara.astrology.data

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.mutableStateOf

/** The tabs a link is allowed to land on, in the order the bottom bar shows them. */
enum class DeepLinkTab { Home, Ask, Journal, Explore, Profile, Tarot }

/**
 * Turns an incoming `orbitara://` link into somewhere to be.
 *
 * The app's navigation is hand-rolled — a tab index inside `MainScreen`, not a NavHost —
 * so there is nothing for a link to address directly. This is the adapter: the Activity
 * parses the URI and leaves a destination here, and the composable that owns the tab state
 * consumes it. That keeps URI parsing out of the UI and tab indices out of the Activity,
 * and means a link that arrives before the UI exists is honoured the moment it does.
 *
 * ### Why nothing here spends anything
 *
 * The scheme is registered `BROWSABLE`, so any web page, chat message or QR code can fire
 * one of these. Every destination is therefore navigation only. A question carried by a
 * link is dropped into the Ask box for the user to send — see
 * [SubscriptionManager.prefillQuestion] — rather than submitted, because submitting would
 * let a stranger's link spend a user's credits on text the stranger wrote.
 */
object DeepLinkRouter {

    /** Registered in the manifest. Kept here so the two cannot drift apart unnoticed. */
    const val SCHEME = "orbitara"

    /** Set by the Activity, consumed once by the screen that owns the tabs. */
    val pendingTab = mutableStateOf<DeepLinkTab?>(null)

    /** "orbitara://sky": open Explore's sky sheet, or one event in it. Consumed by Explore. */
    val openSky = mutableStateOf(false)
    val pendingSkyEventId = mutableStateOf<String?>(null)

    /** "orbitara://natal": the full birth-chart screen, which lives outside the tabs. */
    val openNatalWheel = mutableStateOf(false)

    /** A tool inside Explore to open ("palm", "numerology"). Consumed by Explore. */
    val pendingExploreTool = mutableStateOf<String?>(null)

    /** A long read to open in Explore ("planet_jupiter"), from a notification. */
    val pendingReadable = mutableStateOf<String?>(null)

    /** Which Big Three page the birth chart should open on ("sun", "moon", "rising"). */
    val pendingBigThree = mutableStateOf<String?>(null)

    /**
     * @return true when the link was recognised. A false means the URI was not ours (or
     *   names something this version does not have) and the app simply opens normally,
     *   which is the right outcome for a link from a newer build.
     */
    fun handle(context: Context, uri: Uri?): Boolean {
        if (uri == null || !SCHEME.equals(uri.scheme, ignoreCase = true)) return false

        // `orbitara://ask` puts the target in the host; `orbitara:ask` puts it in the path.
        // Both forms get typed into address bars and pasted into messages, so both are read.
        val target = (uri.host ?: uri.pathSegments.firstOrNull())
            ?.lowercase()
            ?: return false

        return when (target) {
            // Every notification names a screen; it lands on that screen, not near it.
            "home", "today", "horoscope" -> goTo(DeepLinkTab.Home)
            "daily-card" -> goTo(DeepLinkTab.Tarot)
            "sky", "celestial" -> {
                pendingSkyEventId.value = uri.getQueryParameter("event")?.takeIf { it.isNotBlank() }
                openSky.value = true
                goTo(DeepLinkTab.Explore)
            }
            "natal" -> {
                if (uri.pathSegments.firstOrNull() == "pdf" && !SubscriptionManager.hasNatalChartAccess) {
                    SubscriptionManager.showNatalChartUnlock.value = true
                } else {
                    pendingBigThree.value = uri.getQueryParameter("bigthree")?.lowercase()?.takeIf { it in setOf("sun", "moon", "rising") }
                    openNatalWheel.value = true
                }
                true
            }

            "read" -> {
                pendingReadable.value = uri.getQueryParameter("id")?.takeIf { com.orbitara.astrology.data.readables.Readables.get(it) != null }
                goTo(DeepLinkTab.Explore)
            }

            "ask" -> {
                val question = (uri.getQueryParameter("q") ?: uri.getQueryParameter("prefill"))?.trim()
                if (!question.isNullOrEmpty()) {
                    // Capped because this string is drawn in a text field and, if the user
                    // presses send, prefixed to a model prompt. A link carrying a page of
                    // text is not a question.
                    SubscriptionManager.prefillQuestion.value = question.take(300)
                }
                goTo(DeepLinkTab.Ask)
            }

            "journal" -> goTo(DeepLinkTab.Journal)
            "explore" -> goTo(DeepLinkTab.Explore)
            "profile" -> goTo(DeepLinkTab.Profile)
            "tarot" -> goTo(DeepLinkTab.Tarot)
            "palm", "palmistry", "numerology" -> {
                pendingExploreTool.value = if (target == "numerology") "numerology" else "palm"
                goTo(DeepLinkTab.Explore)
            }

            // The compatibility matcher lives inside Explore; open it, not just the tab.
            "match", "compatibility" -> {
                CompatibilityReportSubject.openToolRequested.value = true
                goTo(DeepLinkTab.Explore)
            }

            "invite" -> {
                ReferralManager.captureCode(context, uri.getQueryParameter("ref"))
                goTo(DeepLinkTab.Profile)
            }

            "pro", "premium", "upgrade" -> {
                SubscriptionManager.showPaywall(PaywallContext.Generic)
                true
            }
            // Your 2027 is its own product; it used to open the Pro paywall instead.
            "year-2027" -> {
                SubscriptionManager.showForecast2027Paywall.value = true
                true
            }

            else -> false
        }
    }

    private fun goTo(tab: DeepLinkTab): Boolean {
        pendingTab.value = tab
        return true
    }
}
