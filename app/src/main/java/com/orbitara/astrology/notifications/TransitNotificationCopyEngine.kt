package com.orbitara.astrology.notifications

import com.orbitara.astrology.data.BackendApiClient
import com.orbitara.astrology.data.NatalChartData
import com.orbitara.astrology.data.PlanetaryTransitEngine
import com.orbitara.astrology.data.PlanetaryTransitEngine.TransitEvent
import com.orbitara.astrology.data.PlanetaryTransitEngine.TransitEventType
import com.orbitara.astrology.data.UserProfile
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Generates notification copy for real transit events in Co-Star/Nebula tone.
 *
 * Two-tier strategy:
 *  1. Instant offline templates — always available, personalised by name + event
 *  2. AI-generated copy via backend proxy — richer, premium feel, 8s timeout fallback
 *
 * Copy philosophy (Co-Star tone):
 *  - Short title (≤50 chars), planet-first, decisive
 *  - Body (≤120 chars) is blunt and slightly commanding — tell them what to do
 *  - No emoji anywhere. Plain words read as written by a person; a decorated title reads
 *    as generated, and that is the one impression this app cannot afford.
 *  - Never generic ("Venus moves today") — always specific to THE event
 *  - Tone: part therapist, part oracle. Slight urgency without being dramatic.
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
                title = "NEW MOON in $rashi — $name, reset time",
                body  = "This moon wipes the slate. What you plant in the next 48 hours grows. Don't waste it.",
                autoAskQuestion = "The New Moon is in $rashi right now. How can I use this energy to start something new as a $sign?"
            )

            TransitEventType.MOON_FULL -> NotificationCopy(
                title = "FULL MOON in $rashi is live",
                body  = "Something you've been holding onto is ready to release. $name, the sky is pushing this.",
                autoAskQuestion = "Full Moon in $rashi is happening now. What is it asking me to release as a $sign, and what's about to peak?"
            )

            TransitEventType.MOON_QUARTER -> NotificationCopy(
                title = "QUARTER MOON — course-correct now",
                body  = "Mid-cycle tension. A decision you've been stalling? The stars say it's time, $name.",
                autoAskQuestion = "Quarter Moon tension is active. What decision have my stars been waiting for me to make?"
            )

            TransitEventType.RETROGRADE_STATION -> {
                val planet = event.primaryPlanet
                when (planet) {
                    "Mercury" -> NotificationCopy(
                        title = "MERCURY RETROGRADE starts NOW",
                        body  = "Back up everything. Do not sign contracts. $name — reread every message before sending.",
                        autoAskQuestion = "Mercury just went retrograde. What specific areas of my life as a $sign will be most affected, and what should I avoid?"
                    )
                    "Venus" -> NotificationCopy(
                        title = "VENUS Rx in $rashi — love gets complicated",
                        body  = "Exes resurface. Old feelings return. $name, don't make permanent decisions in temporary feelings.",
                        autoAskQuestion = "Venus retrograde just started in $rashi. What does this mean for my relationships and finances as a $sign?"
                    )
                    "Mars" -> NotificationCopy(
                        title = "MARS Rx — your drive stalls in $rashi",
                        body  = "Pushing hard right now backfires. $name, this is a strategy phase, not an action phase.",
                        autoAskQuestion = "Mars went retrograde in $rashi. How should I redirect my ambition and energy as a $sign during this period?"
                    )
                    else -> NotificationCopy(
                        title = "$planet Retrograde in $rashi",
                        body  = "Old themes resurface. $name, the cosmos wants you to revisit something unfinished.",
                        autoAskQuestion = "$planet retrograde just started in $rashi. What unresolved theme is the universe asking me to revisit as a $sign?"
                    )
                }
            }

            TransitEventType.DIRECT_STATION -> NotificationCopy(
                title = "${event.primaryPlanet} goes Direct — unblocked",
                body  = "The hold is lifted, $name. Move on whatever you paused during retrograde. Window is open.",
                autoAskQuestion = "${event.primaryPlanet} just turned direct in $rashi. What can I finally move forward with as a $sign?"
            )

            TransitEventType.CONJUNCTION -> {
                val p1 = event.primaryPlanet
                val p2 = event.secondaryPlanet ?: "another planet"
                val priority = event.priority
                when {
                    p1 == "Jupiter" || p2 == "Jupiter" -> NotificationCopy(
                        title = "JUPITER meets $p2 — expansion unlocked",
                        body  = "$name, this conjunction opens a rare growth window in ${event.rashiName ?: sign}. Act before it passes.",
                        autoAskQuestion = "Jupiter is conjunct $p2 right now in ${event.rashiName}. What opportunities does this create for me as a $sign, and how long does the window last?"
                    )
                    p1 == "Saturn" || p2 == "Saturn" -> NotificationCopy(
                        title = "SATURN-$p2 conjunction — reality check",
                        body  = "Hard truths surface, $name. But Saturn rewards those who face them. What structure needs fixing?",
                        autoAskQuestion = "Saturn is conjunct $p2 in ${event.rashiName}. What hard lesson or structural change is this asking of me as a $sign?"
                    )
                    p1 == "Mars" || p2 == "Mars" -> NotificationCopy(
                        title = "MARS conjunct $p2 — peak energy day",
                        body  = "This is a power window, $name. Attack your biggest challenge today — the stars are at your back.",
                        autoAskQuestion = "Mars is conjunct $p2 in ${event.rashiName}. How can I use this intense energy most effectively as a $sign today?"
                    )
                    else -> NotificationCopy(
                        title = "$p1 meets $p2 in ${event.rashiName}",
                        body  = "Two planetary energies fuse today, $name. This combination only happens a few times a year.",
                        autoAskQuestion = "$p1 and $p2 are conjunct in ${event.rashiName}. What does this mean for a $sign, and what should I do with this energy?"
                    )
                }
            }

            TransitEventType.OPPOSITION -> NotificationCopy(
                title = "${event.primaryPlanet} opposes ${event.secondaryPlanet}",
                body  = "Tension between two pulls, $name. The breakthrough lives on the other side of this friction.",
                autoAskQuestion = "${event.primaryPlanet} is opposing ${event.secondaryPlanet} right now. How does this tension affect a $sign, and how do I navigate it?"
            )

            TransitEventType.PLANET_SIGN_INGRESS -> NotificationCopy(
                title = "${event.primaryPlanet} enters $rashi",
                body  = "A new chapter begins for ${event.primaryPlanet}'s themes, $name. This energy stays for weeks.",
                autoAskQuestion = "${event.primaryPlanet} just moved into $rashi. How does this shift impact a $sign for the coming weeks?"
            )

            TransitEventType.NATAL_ASPECT -> {
                val transit = event.primaryPlanet
                val natal   = event.affectedNatalPlanet ?: event.secondaryPlanet ?: "natal planet"
                val house   = event.affectedNatalHouse
                val houseStr = if (house != null) " (House $house)" else ""
                NotificationCopy(
                    title = "$transit activates your natal $natal$houseStr",
                    body  = "Personal activation, $name — this transit is hitting your chart directly. It's not background noise.",
                    autoAskQuestion = "Transit $transit is conjunct my natal $natal in house $house right now as a $sign. What does this personal activation mean and what should I pay attention to?"
                )
            }
        }
    }

    // ── AI-generated copy (backend proxy, 8s timeout) ─────────────────────────

    private suspend fun aiCopy(event: TransitEvent, user: UserProfile): NotificationCopy? {
        val name = user.name.split(" ").firstOrNull()?.takeIf { it.isNotBlank() } ?: "Seeker"
        val sign = user.zodiacSign?.name ?: "unknown sign"
        val eventDesc = buildEventDescription(event)

        val prompt = """You are the Orbitara astrologer, writing one push notification.
Voice: blunt, planet-first, one decisive sentence. Name the placement, then say what it
means for this person today. Warm but never soft; specific where a horoscope would be
atmospheric. No motivational-poster language, no "the cosmos is stirring", nothing that
would read identically for a different sign. First name: $name, Sun sign: $sign.
Transit event happening RIGHT NOW: $eventDesc

Never use emojis, emoticons, or decorative symbols. Plain text only — a single emoji makes the
notification read as automated and undoes the human voice the app depends on.

Return EXACTLY this format (3 lines, nothing else):
TITLE: [max 50 chars, name the planet and what it is doing, no emoji]
BODY: [max 100 chars, blunt and direct — tell them what this means for them]
ASK: [a natural question they'd ask about this event — used to auto-fill the chat]"""

        return withTimeoutOrNull(8_000L) {
            // Never throws out of a notification job: a failure falls back to the template copy.
            val raw = runCatching {
                BackendApiClient.askCosmos(prompt = prompt, category = "transit_notification")
            }.getOrNull()
            raw?.let { parseAiCopy(it, event, user) }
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

    private fun parseAiCopy(raw: String, fallbackEvent: TransitEvent, user: UserProfile): NotificationCopy? {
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
        streak: com.orbitara.astrology.data.StreakData? = null,
        daysSinceInstall: Int = 0
    ): NotificationCopy {
        val name = user.name.split(" ").firstOrNull()?.takeIf { it.isNotBlank() } ?: "Seeker"
        val sign = user.zodiacSign?.name ?: "your sign"
        val events = PlanetaryTransitEngine.detectEvents(natalChart)

        return when (slotType) {
            DailyNotificationManager.TYPE_MORNING -> {
                // Day 1/3/7 engagement hooks
                if (daysSinceInstall == 1) {
                    return NotificationCopy(
                        title = "Your first full day with Orbitara",
                        body = "$name, the cosmos has a message for you. Check your personalized daily reading.",
                        autoAskQuestion = "What is the most important cosmic advice for me today as a $sign?"
                    )
                } else if (daysSinceInstall == 3) {
                    return NotificationCopy(
                        title = "3 Days of alignment",
                        body = "You're getting in tune with the universe, $name. Ask the Cosmos a deep question today.",
                        autoAskQuestion = "What unseen forces are shaping my path this week?"
                    )
                } else if (daysSinceInstall == 7) {
                    return NotificationCopy(
                        title = "One week in the stars",
                        body = "A full week of cosmic guidance. Let's see what the planets hold for your weekend, $name.",
                        autoAskQuestion = "I've been tracking my transits for a week. What should be my focus for the upcoming days?"
                    )
                }

                // If a major celestial event is active or imminent, feature it in the
                // morning notification. A Blood Moon or meteor shower is a more
                // compelling reason to open the app than a generic transit reading.
                val celestialEvent = com.orbitara.astrology.data.CosmicEventsRepository.activeEvents().firstOrNull()
                    ?: com.orbitara.astrology.data.CosmicEventsRepository.imminentEvents().firstOrNull()
                if (celestialEvent != null) {
                    val statusText = if (celestialEvent.isActive) "happening now" else "in ${celestialEvent.daysUntil} days"
                    return NotificationCopy(
                        title = "${celestialEvent.title} — $statusText",
                        body = "$name, see how this ${celestialEvent.type.label.lowercase()} affects your chart and what to expect.",
                        autoAskQuestion = "The ${celestialEvent.title} is $statusText. How does this specifically impact me based on my birth chart?"
                    )
                }

                val best = events.firstOrNull() ?: return morningFallback(user)
                val copy = if (best.priority >= 8) aiCopy(best, user) else null
                copy ?: offlineCopy(best, user)
            }
            DailyNotificationManager.TYPE_MORNING_TAROT -> {
                NotificationCopy(
                    title = "Your Daily Tarot Draw is ready",
                    body = "$name, your cards for today are waiting to be drawn. What does the universe want you to know?",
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
            DailyNotificationManager.TYPE_COSMIC_WEATHER -> {
                // Cosmic weather: pick the single most notable event and deliver it
                // in one sharp Co-Star-style sentence. Prioritise planet sign changes,
                // retrogrades, conjunctions — the things that actually shift.
                val best = events.maxByOrNull { it.priority }

                if (best != null && best.priority >= 5) {
                    val copy = if (best.priority >= 8) aiCopy(best, user) else null
                    copy ?: cosmicWeatherCopy(best, user)
                } else {
                    // No notable transit today — still worth the notification with
                    // a moon-phase reading and a direct, Co-Star-style nudge.
                    val moon = PlanetaryTransitEngine.moonPhaseName()
                    NotificationCopy(
                        title = "The sky today: $moon",
                        body  = "$name, $moon energy shapes your afternoon. The chart has something specific.",
                        autoAskQuestion = "The Moon is $moon right now. What does today's sky mean for me as a $sign?"
                    )
                }
            }
            else -> morningFallback(user)
        }
    }

    private val MORNING_HOOKS = listOf(
        Pair("Your chart shifted overnight", "Something moved while you slept. See what the planets rearranged."),
        Pair("The sky has an opinion today", "A tension between action and patience is building. Your chart says which one wins."),
        Pair("Today's reading is ready", "The planets aligned on a relationship decision. It is specific to your chart."),
        Pair("The morning sky demands discipline", "Your impulses are louder than your judgement today. Read your chart before acting."),
        Pair("Fresh momentum in your chart", "A window opened. It is small and it will close. See what to push on.")
    )

    private fun morningFallback(user: UserProfile): NotificationCopy {
        val name = user.name.split(" ").firstOrNull()?.takeIf { it.isNotBlank() } ?: "Seeker"
        val sign = user.zodiacSign?.name ?: "your sign"
        val hookIndex = variantIndexForToday(MORNING_HOOKS.size, 17)
        val hook = MORNING_HOOKS[hookIndex]

        return NotificationCopy(
            title = hook.first,
            body  = "$name, ${hook.second}",
            autoAskQuestion = "What is the most important thing the planets are saying about my day as a $sign?"
        )
    }

    // ── Cosmic weather copy (Co-Star tone) ────────────────────────────────────

    /**
     * Dedicated copy for the noon cosmic weather slot.
     *
     * Distinct from [offlineCopy] in voice: offlineCopy is event-announcement style
     * (bold, action-oriented); this is Co-Star style — direct, slightly detached,
     * naming the planet and telling the reader what it means for *them*, in one
     * sentence that reads like a friend who also reads charts.
     */
    private fun cosmicWeatherCopy(event: TransitEvent, user: UserProfile): NotificationCopy {
        val name = user.name.split(" ").firstOrNull()?.takeIf { it.isNotBlank() } ?: "Seeker"
        val sign = user.zodiacSign?.name ?: "your sign"
        val rashi = event.rashiName ?: event.secondaryPlanet ?: "a new sign"

        return when (event.type) {
            TransitEventType.MOON_NEW -> NotificationCopy(
                title = "New Moon in $rashi",
                body  = "$name, the slate is blank. Whatever you start in the next two days sticks.",
                autoAskQuestion = "New Moon is in $rashi. What should I begin right now as a $sign?"
            )
            TransitEventType.MOON_FULL -> NotificationCopy(
                title = "Full Moon in $rashi",
                body  = "Something peaks. $name, let go of what you already know is over.",
                autoAskQuestion = "Full Moon in $rashi — what is peaking in my life as a $sign, and what should I release?"
            )
            TransitEventType.MOON_QUARTER -> NotificationCopy(
                title = "Quarter Moon tension",
                body  = "You are stalling on a decision. The chart says stop waiting, $name.",
                autoAskQuestion = "Quarter Moon is active. What decision am I avoiding as a $sign?"
            )
            TransitEventType.RETROGRADE_STATION -> {
                val planet = event.primaryPlanet
                NotificationCopy(
                    title = "$planet is retrograde",
                    body  = when (planet) {
                        "Mercury" -> "Slow down. Reread everything before you send it, $name."
                        "Venus"   -> "Old feelings return. Do not act on them yet, $name."
                        "Mars"    -> "Your drive stalls. Strategy over force right now, $name."
                        else      -> "$name, something unfinished resurfaces. Look at it."
                    },
                    autoAskQuestion = "$planet just went retrograde in $rashi. How does this affect me as a $sign?"
                )
            }
            TransitEventType.DIRECT_STATION -> NotificationCopy(
                title = "${event.primaryPlanet} stations direct",
                body  = "The block lifts. $name, move on what you paused.",
                autoAskQuestion = "${event.primaryPlanet} is direct again. What can I finally act on as a $sign?"
            )
            TransitEventType.CONJUNCTION -> {
                val p2 = event.secondaryPlanet ?: "another planet"
                NotificationCopy(
                    title = "${event.primaryPlanet} meets $p2",
                    body  = "Two forces merge in $rashi. $name, this combination is rare. Use it.",
                    autoAskQuestion = "${event.primaryPlanet} is conjunct $p2 in $rashi. What does this open up for me as a $sign?"
                )
            }
            TransitEventType.OPPOSITION -> NotificationCopy(
                title = "${event.primaryPlanet} opposes ${event.secondaryPlanet}",
                body  = "You are being pulled in two directions. $name, the answer is not in the middle.",
                autoAskQuestion = "${event.primaryPlanet} opposes ${event.secondaryPlanet}. How do I handle this tension as a $sign?"
            )
            TransitEventType.PLANET_SIGN_INGRESS -> NotificationCopy(
                title = "${event.primaryPlanet} enters $rashi",
                body  = "The energy shifts. $name, how ${event.primaryPlanet} behaves changes for weeks.",
                autoAskQuestion = "${event.primaryPlanet} moved into $rashi. What changes for me as a $sign?"
            )
            TransitEventType.NATAL_ASPECT -> {
                val natal = event.affectedNatalPlanet ?: event.secondaryPlanet ?: "natal planet"
                NotificationCopy(
                    title = "${event.primaryPlanet} hits your $natal",
                    body  = "This transit is personal, $name. It is touching your chart directly.",
                    autoAskQuestion = "Transit ${event.primaryPlanet} is activating my natal $natal. What does this mean for me specifically?"
                )
            }
        }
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
    // Rotation is keyed on the day of the year rather than random, so it is deterministic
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
        val sign = user.zodiacSign?.name ?: "your sign"
        val moon = PlanetaryTransitEngine.moonPhaseName()

        // Every variant carries the live moon phase and the reader's name, so even a repeat
        // of the same line is not the same notification.
        val bank = listOf(
            "Venus hour, $name" to
                "Moon is $moon. Reach out to the person you have been meaning to message.",
            "Money and affection share a ruler" to
                "$name, Venus governs both. Which one has been getting less of your attention?",
            "Your afternoon window is open" to
                "Moon is $moon. This is the stretch for the conversation you have been rehearsing.",
            "$name, a small generous act lands well now" to
                "Venus rewards the unprompted gesture more than the planned one.",
            "Something you own is worth more than you think" to
                "Venus hour is for valuing what you already have, not acquiring more.",
            "The Moon is $moon" to
                "$name, notice who you think of first this afternoon. That is the reading.",
            "Beauty is a Venus argument" to
                "Spend ten minutes making one space in your home better, $name.",
            "$name, an old connection is due a reply" to
                "Venus hour favours repair over introduction.",
            "Your taste is information" to
                "What you are drawn to this afternoon says where your energy wants to go.",
            "Ease is allowed" to
                "$name, Venus does not reward strain. What could be simpler today?",
            "A price is being decided somewhere" to
                "Venus hour is a poor time to undervalue your work, $name.",
            "Moon is $moon, and Venus is listening" to
                "The thing you would say if you were braver — say a smaller version of it.",
            "$name, attraction is not only romantic" to
                "Notice what your attention keeps returning to this afternoon.",
            "Comfort has a cost and a value" to
                "Venus hour asks which of your comforts is actually serving you.",
            "The afternoon belongs to what you love" to
                "$name, fifteen minutes on it counts. Moon is $moon.",
        )

        val (title, body) = bank[variantIndexForToday(bank.size, slotSalt = 0)]
        return NotificationCopy(
            title = title,
            body = body,
            autoAskQuestion = "The Moon is $moon and it is the Venus window. " +
                "What does this mean for my relationships and money as a $sign today?"
        )
    }

    private fun eveningFallback(user: UserProfile): NotificationCopy {
        val name = user.name.split(" ").firstOrNull()?.takeIf { it.isNotBlank() } ?: "Seeker"
        val sign = user.zodiacSign?.name ?: "your sign"
        val moon = PlanetaryTransitEngine.moonPhaseName()

        val bank = listOf(
            "Mars window, $name" to
                "The task you moved to tomorrow — Mars says it takes twenty minutes.",
            "Your drive peaks and then it goes" to
                "$name, use it on the hard thing, not the easy one. Moon is $moon.",
            "Finish one thing before you rest" to
                "Mars hour rewards completion far more than it rewards starting.",
            "$name, what did you avoid today?" to
                "Name it. Mars only helps with the thing you can name.",
            "Anger is information, not instruction" to
                "Moon is $moon. What irritated you today is pointing at something.",
            "The evening is for the unfinished" to
                "$name, pick the smallest piece of the biggest task.",
            "Mars does not reward hesitation" to
                "The decision you keep re-opening — close it tonight, $name.",
            "$name, your body has an opinion" to
                "Mars hour is a good time to move it. Even ten minutes.",
            "One hard conversation is cheaper than ten soft ones" to
                "Moon is $moon. Which one have you been softening?",
            "Momentum is easier to keep than to start" to
                "$name, do the smallest version now so tomorrow is not a cold start.",
            "Courage is a Mars word" to
                "What would you do this evening if it were already decided, $name?",
            "The Moon is $moon and Mars is up" to
                "Push on one thing. Not three. One.",
            "$name, effort spent late still counts" to
                "Mars hour does not check whether you felt like it.",
            "Protect one boundary tonight" to
                "Mars governs what you defend as much as what you chase.",
            "Your evening has one useful hour in it" to
                "$name, spend it on the thing that has been waiting longest.",
        )

        val (title, body) = bank[variantIndexForToday(bank.size, slotSalt = 7)]
        return NotificationCopy(
            title = title,
            body = body,
            autoAskQuestion = "It is the Mars evening window and the Moon is $moon. " +
                "What should a $sign push on tonight?"
        )
    }
}
