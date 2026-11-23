package com.orbitara.astrology.data

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.mutableStateOf
import com.orbitara.astrology.data.DeepLinkParser.Page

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
 * [AskDraftHandoff] — rather than submitted, because submitting would
 * let a stranger's link spend a user's credits on text the stranger wrote.
 */
object DeepLinkRouter {

    /** Registered in the manifest. Kept here so the two cannot drift apart unnoticed. */
    const val SCHEME = "orbitara"

    /** Set by the Activity, consumed once by the screen that owns the tabs. */
    val pendingTab = mutableStateOf<DeepLinkTab?>(null)

    /** "orbitara://sky": open Explore's sky sheet, or one event in it. Consumed by Explore. */
    val openSky = mutableStateOf(false)
    val openLiveSky = mutableStateOf(false)
    val pendingSkyEventId = mutableStateOf<String?>(null)
    val openMoon = mutableStateOf(false)
    val openInvite = mutableStateOf(false)

    /** "orbitara://natal": the full birth-chart screen, which lives outside the tabs. */
    val openNatalWheel = mutableStateOf(false)
    val openChartStudio = mutableStateOf(false)

    /** A tool inside Explore to open ("palm", "numerology"). Consumed by Explore. */
    val pendingExploreTool = mutableStateOf<String?>(null)

    /** A question for a new Journal page ("Write about it"). Consumed by the Journal. */
    val pendingJournalPrompt = mutableStateOf<String?>(null)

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
        val link = uri?.let { DeepLinkParser.parse(it.toString()) } ?: return false
        clearPendingNavigation()
        return when (link.page) {
            Page.Home -> goTo(DeepLinkTab.Home)
            Page.Moon -> {
                openMoon.value = true
                goTo(DeepLinkTab.Home)
            }
            Page.Tarot -> goTo(DeepLinkTab.Tarot)
            Page.Sky, Page.Events, Page.Event -> {
                pendingSkyEventId.value = link.value
                openLiveSky.value = link.page == Page.Sky
                openSky.value = true
                goTo(DeepLinkTab.Explore)
            }
            Page.BirthChart, Page.ChartStudio -> {
                pendingBigThree.value = link.value
                openChartStudio.value = link.page == Page.ChartStudio
                openNatalWheel.value = true
                true
            }
            Page.Read -> {
                pendingReadable.value = link.value
                    ?.takeIf { com.orbitara.astrology.data.readables.Readables.get(it) != null }
                goTo(DeepLinkTab.Explore)
            }
            Page.Ask -> {
                val owner = AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous }?.uid
                if (owner != null && link.value != null) AskDraftHandoff.offer(owner, link.value)
                goTo(DeepLinkTab.Ask)
            }
            Page.Journal -> goTo(DeepLinkTab.Journal)
            Page.Explore -> goTo(DeepLinkTab.Explore)
            Page.Profile -> goTo(DeepLinkTab.Profile)
            Page.Week, Page.SkyAhead, Page.MoonRitual -> {
                pendingExploreTool.value = when (link.page) {
                    Page.Week -> "week"
                    Page.SkyAhead -> "skyAhead"
                    else -> "moonRitual"
                }
                goTo(DeepLinkTab.Explore)
            }
            Page.Palm, Page.Numerology, Page.Orba, Page.Sound -> {
                pendingExploreTool.value = link.page.name.lowercase(java.util.Locale.ROOT)
                goTo(DeepLinkTab.Explore)
            }
            Page.Compatibility -> {
                CompatibilityReportSubject.openToolRequested.value = true
                goTo(DeepLinkTab.Explore)
            }
            Page.Invite -> {
                ReferralManager.captureCode(context, link.value)
                openInvite.value = true
                goTo(DeepLinkTab.Profile)
            }
            Page.Pro -> {
                SubscriptionManager.showPaywall(PaywallContext.Generic)
                true
            }
            Page.Year2027 -> {
                SubscriptionManager.showForecast2027Paywall.value = true
                true
            }
        }
    }

    internal fun clearPendingNavigation() {
        pendingTab.value = null
        openSky.value = false
        openLiveSky.value = false
        pendingSkyEventId.value = null
        openMoon.value = false
        openInvite.value = false
        openNatalWheel.value = false
        openChartStudio.value = false
        pendingExploreTool.value = null
        pendingReadable.value = null
        pendingBigThree.value = null
        CompatibilityReportSubject.openToolRequested.value = false
        AskDraftHandoff.clear()
        SubscriptionManager.prefillQuestion.value = ""
        SubscriptionManager.autoSubmitQuestion.value = ""
        SubscriptionManager.autoCategory.value = ""
    }

    private fun goTo(tab: DeepLinkTab): Boolean {
        pendingTab.value = tab
        return true
    }
}
