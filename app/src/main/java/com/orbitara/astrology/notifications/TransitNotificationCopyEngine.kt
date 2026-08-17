package com.orbitara.astrology.notifications

import com.orbitara.astrology.data.BackendApiClient
import com.orbitara.astrology.data.NatalChartData
import com.orbitara.astrology.data.PlanetaryTransitEngine
import com.orbitara.astrology.data.PlanetaryTransitEngine.TransitEvent
import com.orbitara.astrology.data.PlanetaryTransitEngine.TransitEventType
import com.orbitara.astrology.data.UserProfile
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Generates concise notification copy for real transit events.
 *
 * Two-tier strategy:
 *  1. Instant offline templates — always available, personalised by name + event
 *  2. AI-generated copy via backend proxy — richer, premium feel, 8s timeout fallback
 *
 * Copy philosophy:
 *  - Short title (≤50 chars), factual event name, no fluff
 *  - Body (≤120 chars) distinguishes astronomical fact from traditional interpretation
 *  - No emoji anywhere. Plain words read as written by a person; a decorated title reads
 *    as generated, and that is the one impression this app cannot afford.
 *  - Never generic ("Venus moves today") — always specific to THE event
 */
object TransitNotificationCopyEngine {

    /**
     * Streaks below this are not worth interrupting the night journal for. Losing two
     * days costs the user nothing they'd notice; losing a week does.
     */
    private const val STREAK_RISK_FLOOR = 3

    data class NotificationCopy(
        val title: String,
        val body: String,
        val autoAskQuestion: String?,  // pre-fills the Ask screen if tapped
        /**
         * Forces the heads-up channel even for slots that are normally quiet. Set only
         * where the message is time-critical — a streak that expires at midnight cannot
         * wait in the shade until the user next unlocks their phone.
         */
        val urgent: Boolean = false
    )

    // ── Offline template bank ─────────────────────────────────────────────────

    private fun offlineCopy(event: TransitEvent, user: UserProfile): NotificationCopy {
        val name = user.name.split(" ").firstOrNull()?.takeIf { it.isNotBlank() } ?: "Seeker"
        val sign = user.zodiacSign?.name ?: "your sign"
        val rashi = event.rashiName ?: event.secondaryPlanet ?: "a new sign"

        return when (event.type) {

            TransitEventType.MOON_NEW -> NotificationCopy(
                title = "New Moon in $rashi",
                body  = "$name, traditional astrology treats this as a point for reflection and new intentions.",
                autoAskQuestion = "The New Moon is in $rashi. How is this traditionally interpreted for my available chart context as a $sign?"
            )

            TransitEventType.MOON_FULL -> NotificationCopy(
                title = "Full Moon in $rashi",
                body  = "$name, this phase is traditionally associated with culmination, review, and release.",
                autoAskQuestion = "The Full Moon is in $rashi. What themes are traditionally associated with it for a $sign?"
            )

            TransitEventType.MOON_QUARTER -> NotificationCopy(
                title = "Quarter Moon checkpoint",
                body  = "$name, use this verified lunar phase as a simple moment to review your progress.",
                autoAskQuestion = "What is the traditional meaning of today's Quarter Moon, without treating it as a prediction?"
            )

            TransitEventType.RETROGRADE_STATION -> {
                val planet = event.primaryPlanet
                when (planet) {
                    "Mercury" -> NotificationCopy(
                        title = "Mercury stations retrograde",
                        body  = "$name, traditional guidance emphasizes review and clearer communication—not guaranteed disruption.",
                        autoAskQuestion = "Mercury has stationed retrograde. How is that traditionally interpreted for a $sign without predicting events?"
                    )
                    "Venus" -> NotificationCopy(
                        title = "Venus retrograde in $rashi",
                        body  = "$name, this is traditionally used to review values, relationships, and spending patterns.",
                        autoAskQuestion = "Venus is retrograde in $rashi. What reflective themes are traditionally associated with this for a $sign?"
                    )
                    "Mars" -> NotificationCopy(
                        title = "Mars retrograde in $rashi",
                        body  = "$name, traditional interpretation favors reviewing effort, conflict, and motivation.",
                        autoAskQuestion = "Mars is retrograde in $rashi. What does traditional astrology suggest reflecting on as a $sign?"
                    )
                    else -> NotificationCopy(
                        title = "$planet Retrograde in $rashi",
                        body  = "$name, traditional astrology treats a retrograde station as a period of review.",
                        autoAskQuestion = "$planet is retrograde in $rashi. What themes are traditionally associated with this for a $sign?"
                    )
                }
            }

            TransitEventType.DIRECT_STATION -> NotificationCopy(
                title = "${event.primaryPlanet} stations direct",
                body  = "$name, this verified station is traditionally read as a shift from review toward movement.",
                autoAskQuestion = "${event.primaryPlanet} stationed direct in $rashi. How is that traditionally interpreted for a $sign?"
            )

            TransitEventType.CONJUNCTION -> {
                val p1 = event.primaryPlanet
                val p2 = event.secondaryPlanet ?: "another planet"
                val priority = event.priority
                when {
                    p1 == "Jupiter" || p2 == "Jupiter" -> NotificationCopy(
                        title = "Jupiter conjunct $p2",
                        body  = "$name, traditional interpretation combines Jupiter's themes with $p2; it does not guarantee an outcome.",
                        autoAskQuestion = "Jupiter is conjunct $p2 in ${event.rashiName}. What is the traditional interpretation for a $sign?"
                    )
                    p1 == "Saturn" || p2 == "Saturn" -> NotificationCopy(
                        title = "Saturn conjunct $p2",
                        body  = "$name, this conjunction is traditionally read through structure, patience, and responsibility.",
                        autoAskQuestion = "Saturn is conjunct $p2 in ${event.rashiName}. What themes are traditionally associated with it for a $sign?"
                    )
                    p1 == "Mars" || p2 == "Mars" -> NotificationCopy(
                        title = "Mars conjunct $p2",
                        body  = "$name, traditional interpretation combines Mars themes of action and assertion with $p2.",
                        autoAskQuestion = "Mars is conjunct $p2 in ${event.rashiName}. What is the traditional interpretation for a $sign?"
                    )
                    else -> NotificationCopy(
                        title = "$p1 conjunct $p2",
                        body  = "$name, these bodies are within Orbitara's calculated conjunction orb in the current sky.",
                        autoAskQuestion = "$p1 and $p2 are conjunct in ${event.rashiName}. How is this traditionally interpreted for a $sign?"
                    )
                }
            }

            TransitEventType.OPPOSITION -> NotificationCopy(
                title = "${event.primaryPlanet} opposes ${event.secondaryPlanet}",
                body  = "$name, traditional astrology reads an opposition as contrasting themes to hold in balance.",
                autoAskQuestion = "${event.primaryPlanet} opposes ${event.secondaryPlanet}. What is the traditional interpretation for a $sign?"
            )

            TransitEventType.PLANET_SIGN_INGRESS -> NotificationCopy(
                title = "${event.primaryPlanet} enters $rashi",
                body  = "$name, this is a verified sign change. Open its traditional meaning and available chart context.",
                autoAskQuestion = "${event.primaryPlanet} entered $rashi. What is its traditional meaning for a $sign without predicting outcomes?"
            )

            TransitEventType.NATAL_ASPECT -> {
                val transit = event.primaryPlanet
                val natal   = event.affectedNatalPlanet ?: event.secondaryPlanet ?: "natal planet"
                val house   = event.affectedNatalHouse
                val houseStr = if (house != null) " (House $house)" else ""
                NotificationCopy(
                    title = "$transit conjunct natal $natal$houseStr",
                    body  = "$name, this current position is within the calculated orb of your natal $natal.",
                    autoAskQuestion = "Transit $transit is conjunct my natal $natal${house?.let { " in house $it" }.orEmpty()}. How is this traditionally interpreted?"
                )
            }
        }
    }

    // ── AI-generated copy (backend proxy, 8s timeout) ─────────────────────────

    private suspend fun aiCopy(event: TransitEvent, user: UserProfile): NotificationCopy? {
        val name = user.name.split(" ").firstOrNull()?.takeIf { it.isNotBlank() } ?: "Seeker"
        val sign = user.zodiacSign?.name ?: "unknown sign"
        val eventDesc = buildEventDescription(event)

        val prompt = """You are writing a push notification for an astrology app.
Style: concise, calm, direct. No manufactured urgency. First name: $name, Sun sign: $sign.
Transit event happening RIGHT NOW: $eventDesc

Never use emojis, emoticons, or decorative symbols. Plain text only — a single emoji makes the
notification read as automated and undoes the human voice the app depends on.
State the astronomical event as fact, but label astrological meaning as traditional interpretation.
Never predict a concrete event, guarantee an outcome, give financial/medical/legal instructions,
or imply the event is personal unless the description explicitly names a natal placement.

Return EXACTLY this format (3 lines, nothing else):
TITLE: [max 50 chars, name the actual event, no emoji]
BODY: [max 100 chars, useful and honest; no clickbait]
ASK: [a natural question they'd ask about this event — used to auto-fill the chat]"""

        return withTimeoutOrNull(8_000L) {
            val raw = BackendApiClient.askCosmos(prompt = prompt, category = "transit_notification")
            raw?.let(::parseAiCopy)
        }
    }

    private fun buildEventDescription(e: TransitEvent): String = when (e.type) {
        TransitEventType.MOON_NEW          -> "New Moon in ${e.rashiName}"
        TransitEventType.MOON_FULL         -> "Full Moon in ${e.rashiName}"
        TransitEventType.MOON_QUARTER      -> "Quarter Moon"
        TransitEventType.RETROGRADE_STATION-> "${e.primaryPlanet} retrograde station in ${e.rashiName}"
        TransitEventType.DIRECT_STATION    -> "${e.primaryPlanet} direct station in ${e.rashiName}"
        TransitEventType.CONJUNCTION       -> "${e.primaryPlanet} conjunct ${e.secondaryPlanet} in ${e.rashiName}"
        TransitEventType.OPPOSITION        -> "${e.primaryPlanet} opposing ${e.secondaryPlanet}"
        TransitEventType.PLANET_SIGN_INGRESS -> "${e.primaryPlanet} ingress into ${e.rashiName}"
        TransitEventType.NATAL_ASPECT      -> "Transit ${e.primaryPlanet} conjunct natal ${e.affectedNatalPlanet} in house ${e.affectedNatalHouse}"
    }

    private fun parseAiCopy(raw: String): NotificationCopy? {
        val lines = raw.lines().map { it.trim() }.filter { it.isNotBlank() }
        val titleLine = lines.firstOrNull { it.startsWith("TITLE:") }?.removePrefix("TITLE:")?.trim()
        val bodyLine  = lines.firstOrNull { it.startsWith("BODY:") }?.removePrefix("BODY:")?.trim()
        val askLine   = lines.firstOrNull { it.startsWith("ASK:") }?.removePrefix("ASK:")?.trim()
        if (titleLine.isNullOrBlank() || bodyLine.isNullOrBlank()) return null
        return NotificationCopy(
            title = titleLine.take(60),
            body  = bodyLine.take(120),
            autoAskQuestion = askLine
        )
    }

    // ── Main entry point ──────────────────────────────────────────────────────

    /**
     * Returns notification copy for the best current transit event.
     * Tries AI first (8s timeout), falls back to offline templates.
     * Returns null only if there are no notable events.
     */
    suspend fun getBestNotification(
        user: UserProfile,
        natalChart: NatalChartData? = null
    ): NotificationCopy? {
        val events = PlanetaryTransitEngine.detectEvents(natalChart)

        // Morning slot: anything with priority ≥ 6
        // Afternoon/Evening: any event
        val best = events.maxByOrNull { it.priority } ?: return morningFallback(user)

        // Try AI for high-priority events
        val copy = if (best.priority >= 7) {
            aiCopy(best, user) ?: offlineCopy(best, user)
        } else {
            offlineCopy(best, user)
        }
        return copy
    }

    /** Slot-specific notification with personalized transit context. */
    suspend fun getSlotNotification(
        slotType: String,
        user: UserProfile,
        natalChart: NatalChartData? = null,
        streak: com.orbitara.astrology.data.StreakData? = null
    ): NotificationCopy {
        val name = user.name.split(" ").firstOrNull()?.takeIf { it.isNotBlank() } ?: "Seeker"
        val sign = user.zodiacSign?.name ?: "your sign"
        val events = PlanetaryTransitEngine.detectEvents(natalChart)

        return when (slotType) {
            DailyNotificationManager.TYPE_MORNING -> {
                val best = events.firstOrNull() ?: return morningFallback(user)
                val copy = if (best.priority >= 8) aiCopy(best, user) else null
                copy ?: offlineCopy(best, user)
            }
            DailyNotificationManager.TYPE_MORNING_TAROT -> {
                NotificationCopy(
                    title = "Your Daily Tarot Draw is ready",
                    body = "$name, draw a card and explore its traditional meaning as a reflection prompt.",
                    autoAskQuestion = null // We route directly to Tarot
                )
            }
            DailyNotificationManager.TYPE_AFTERNOON_VENUS -> {
                // Venus/love/money focused
                val venusEvent = events.firstOrNull {
                    it.primaryPlanet == "Venus" || it.secondaryPlanet == "Venus"
                }
                venusEvent?.let { offlineCopy(it, user) } ?: afternoonFallback(user)
            }
            DailyNotificationManager.TYPE_EVENING_MARS -> {
                val marsEvent = events.firstOrNull {
                    it.primaryPlanet == "Mars" || it.secondaryPlanet == "Mars"
                }
                marsEvent?.let { offlineCopy(it, user) } ?: eveningFallback(user)
            }
            DailyNotificationManager.TYPE_NIGHT_JOURNAL -> {
                // 21:00 is the last slot before the streak resets at midnight, so a streak
                // that is still unkept takes priority over the journal nudge. Below the
                // milestone floor it is not worth the interruption.
                val days = streak
                    ?.takeIf { !it.isAppOpenedToday && it.currentStreak >= STREAK_RISK_FLOOR }
                    ?.currentStreak

                if (days != null) {
                    NotificationCopy(
                        title = "$name, your $days-day streak ends at midnight",
                        body  = "You have not opened Orbitara today. One look at your chart keeps the run alive.",
                        autoAskQuestion = null,
                        urgent = true
                    )
                } else {
                    NotificationCopy(
                        title  = "$name, how was the sky treating you today?",
                        body   = "Moon is ${PlanetaryTransitEngine.moonPhaseName()}. Drop one line before you sleep — future you will thank you.",
                        autoAskQuestion = null  // opens journal, not ask screen
                    )
                }
            }
            else -> morningFallback(user)
        }
    }

    private fun morningFallback(user: UserProfile): NotificationCopy {
        val name = user.name.split(" ").firstOrNull()?.takeIf { it.isNotBlank() } ?: "Seeker"
        val moon = PlanetaryTransitEngine.moonPhaseName()
        return NotificationCopy(
            title = "Today's Moon phase: $moon",
            body  = "$name, open Orbitara for the verified sky data and guidance currently available.",
            autoAskQuestion = "The Moon phase is $moon today. What is its general traditional meaning for reflection?"
        )
    }

    // ── Rotating slot fallbacks ───────────────────────────────────────────────
    //
    // The 13:30 and 17:30 slots used to fall back to one fixed string each — "VENUS HOUR —
    // your love energy peaks now" and "MARS WINDOW OPEN — finish what you started". Those
    // fallbacks fire on any day with no Venus or Mars event, which is *most* days, so a
    // regular user received the same two notifications, word for word, indefinitely.
    //
    // That is the fastest available route to a disabled notification channel, and it takes
    // the 21:00 streak warning down with it — the one message in this app that measurably
    // saves a lapsing user. Two identical daily pushes are not a copy problem; they are a
    // retention problem wearing a copy problem's clothes.
    //
    // These slots are editorial prompts, not calculated planetary hours. Rotation is keyed on
    // the day of the year rather than random, so it is deterministic
    // (a notification and the app agree about the day), never repeats twice running, and
    // cycles over weeks rather than days.

    /**
     * Index into a variant bank for today, offset per [slotSalt] so the two slots never
     * advance in lockstep and land on their Nth variant on the same day.
     */
    private fun variantIndexForToday(bankSize: Int, slotSalt: Int): Int {
        val dayOfYear = java.time.LocalDate.now().dayOfYear
        return ((dayOfYear + slotSalt) % bankSize + bankSize) % bankSize
    }

    private fun afternoonFallback(user: UserProfile): NotificationCopy {
        val name = user.name.split(" ").firstOrNull()?.takeIf { it.isNotBlank() } ?: "Seeker"
        val moon = PlanetaryTransitEngine.moonPhaseName()

        // These are explicitly reflection prompts. A fixed clock time is not a Venus hora;
        // labelling it one would fabricate an astronomical/astrological event.
        val bank = listOf(
            "An afternoon check-in, $name" to
                "The Moon phase is $moon. What deserves a little more care today?",
            "What have you been postponing saying?" to
                "$name, write the honest version first. You can decide later whether to send it.",
            "Notice what you value" to
                "Choose one person, object, or commitment you do not want to take for granted.",
            "Make one space feel better" to
                "$name, ten quiet minutes of attention is enough for this reflection prompt.",
            "A relationship check-in" to
                "What needs appreciation, a boundary, or a clearer question today?",
            "The Moon phase is $moon" to
                "$name, pause and notice what has held your attention this afternoon.",
            "Review before you acquire" to
                "Would improving what you already have serve you better than adding something new?",
            "A gentle money reflection" to
                "$name, where did your spending align—or fail to align—with what matters to you?",
            "Ease is allowed" to
                "What could be made simpler without avoiding what matters?",
            "Give attention deliberately" to
                "$name, choose one thing you care about and spend fifteen uninterrupted minutes on it.",
        )

        val (title, body) = bank[variantIndexForToday(bank.size, slotSalt = 0)]
        return NotificationCopy(
            title = title,
            body = body,
            autoAskQuestion = "Give me a general reflection prompt about relationships or values for today. " +
                "Do not present it as a live transit or prediction."
        )
    }

    private fun eveningFallback(user: UserProfile): NotificationCopy {
        val name = user.name.split(" ").firstOrNull()?.takeIf { it.isNotBlank() } ?: "Seeker"
        val moon = PlanetaryTransitEngine.moonPhaseName()

        // Likewise, this is an editorial action/reflection slot—not a calculated Mars hora.
        val bank = listOf(
            "One useful thing before you rest" to
                "$name, choose a task small enough to finish rather than three things to begin.",
            "An evening energy check" to
                "The Moon phase is $moon. Notice whether you need movement, focus, or rest.",
            "Finish one thing before you rest" to
                "Completion can be more useful than opening another task.",
            "$name, what did you avoid today?" to
                "Name it without judging yourself. Then choose the smallest next step.",
            "Anger is information, not instruction" to
                "Moon is $moon. What irritated you today is pointing at something.",
            "The evening is for the unfinished" to
                "$name, pick the smallest piece of the biggest task.",
            "$name, your body has an opinion" to
                "Would ten minutes of movement or rest support you better tonight?",
            "A conversation worth clarifying" to
                "Moon is $moon. What question would reduce confusion without forcing an answer?",
            "Momentum is easier to keep than to start" to
                "$name, do the smallest version now so tomorrow is not a cold start.",
            "$name, effort spent late still counts" to
                "A small deliberate step can be enough for tonight.",
            "Protect one boundary tonight" to
                "Choose a calm, specific sentence instead of rehearsing an argument.",
        )

        val (title, body) = bank[variantIndexForToday(bank.size, slotSalt = 7)]
        return NotificationCopy(
            title = title,
            body = body,
            autoAskQuestion = "Give me one grounded evening reflection prompt. " +
                "Do not present it as a live transit, planetary hour, or prediction."
        )
    }
}
