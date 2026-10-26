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

    /**
     * How a notification addresses the reader: their first name, or their Sun sign when no name
     * was given. Never an invented placeholder name.
     */
    private fun addressFor(user: UserProfile): String =
        user.name.trim().split(" ").firstOrNull()?.takeIf { it.isNotBlank() }
            ?: user.zodiacSign?.name
            ?: "You"

    private fun offlineCopy(event: TransitEvent, user: UserProfile): NotificationCopy {
        val name = addressFor(user)
        val sign = user.zodiacSign?.name ?: "your sign"
        val rashi = event.rashiName ?: event.secondaryPlanet ?: "a new sign"

        return when (event.type) {

            TransitEventType.MOON_NEW -> NotificationCopy(
                title = "New Moon in $rashi, $name",
                body  = "A good 48 hours to start the thing you keep postponing: the plan, the message, the application.",
                autoAskQuestion = "The New Moon is in $rashi. What should I start this week, and when will it pay off?"
            )

            TransitEventType.MOON_FULL -> NotificationCopy(
                title = "Full Moon in $rashi tonight",
                body  = "$name, something you've been holding onto comes to a head. Expect news, a result or an honest talk.",
                autoAskQuestion = "Full Moon in $rashi tonight. What result or news is coming to a head for me?"
            )

            TransitEventType.MOON_QUARTER -> NotificationCopy(
                title = "Quarter Moon: decision day",
                body  = "$name, the decision you've been putting off gets easier to make today than it will be next week.",
                autoAskQuestion = "Quarter Moon today. Which decision should I make now, and which should wait?"
            )

            TransitEventType.RETROGRADE_STATION -> {
                val planet = event.primaryPlanet
                when (planet) {
                    "Mercury" -> NotificationCopy(
                        title = "Mercury turns retrograde today",
                        body  = "Back up everything. Do not sign contracts. $name, reread every message before sending.",
                        autoAskQuestion = "Mercury is retrograde. Should I sign anything, buy a phone or send that message in the next three weeks?"
                    )
                    "Venus" -> NotificationCopy(
                        title = "Venus retrograde in $rashi",
                        body  = "Exes resurface. Old feelings return. $name, don't make permanent decisions in temporary feelings.",
                        autoAskQuestion = "Venus is retrograde in $rashi. Is someone from my past coming back, and should I answer?"
                    )
                    "Mars" -> NotificationCopy(
                        title = "Mars retrograde in $rashi",
                        body  = "Pushing hard right now backfires. $name, this is a strategy phase, not an action phase.",
                        autoAskQuestion = "Mars went retrograde in $rashi. What should I hold off on until Mars turns direct, and what can I still push?"
                    )
                    else -> NotificationCopy(
                        title = "$planet Retrograde in $rashi",
                        body  = "Old themes resurface. $name, something unfinished is back on the table.",
                        autoAskQuestion = "$planet retrograde just started in $rashi. What unfinished thing is coming back for me, and how should I handle it?"
                    )
                }
            }

            TransitEventType.DIRECT_STATION -> NotificationCopy(
                title = "${event.primaryPlanet} moves forward again",
                body  = "$name, the things that stalled in the last few weeks can move again. Pick the one that matters most.",
                autoAskQuestion = "${event.primaryPlanet} just turned direct in $rashi. What can I finally move forward with as a $sign?"
            )

            TransitEventType.CONJUNCTION -> {
                val p1 = event.primaryPlanet
                val p2 = event.secondaryPlanet ?: "another planet"
                val priority = event.priority
                when {
                    p1 == "Jupiter" || p2 == "Jupiter" -> NotificationCopy(
                        title = "Jupiter meets $p2 in ${event.rashiName ?: sign}",
                        body  = "$name, a good stretch for asking: the raise, the yes, the introduction. It lasts a few weeks.",
                        autoAskQuestion = "Jupiter is with $p2 in ${event.rashiName}. What should I ask for in the next few weeks, money, a job or love?"
                    )
                    p1 == "Saturn" || p2 == "Saturn" -> NotificationCopy(
                        title = "Saturn meets $p2: a reality check",
                        body  = "$name, a slow, serious few weeks. Good for paying off, finishing and fixing what you've ignored.",
                        autoAskQuestion = "Saturn is with $p2 in ${event.rashiName}. What should I fix now so it doesn't cost me later?"
                    )
                    p1 == "Mars" || p2 == "Mars" -> NotificationCopy(
                        title = "Mars meets $p2: a day to push",
                        body  = "$name, a good day to start the hard thing: the workout, the difficult call, the first draft.",
                        autoAskQuestion = "Mars is conjunct $p2 in ${event.rashiName}. What is the one thing I should push hardest on today?"
                    )
                    else -> NotificationCopy(
                        title = "$p1 meets $p2 in ${event.rashiName}",
                        body  = "$name, $p1 and $p2 meet in ${event.rashiName}. It happens a few times a year. See what it touches for you.",
                        autoAskQuestion = "$p1 and $p2 meet in ${event.rashiName}. What does it change for my work, money or love this month?"
                    )
                }
            }

            TransitEventType.OPPOSITION -> NotificationCopy(
                title = "${event.primaryPlanet} opposes ${event.secondaryPlanet}",
                body  = "$name, two parts of life pull against each other this week. Usually work against home, or you against someone close.",
                autoAskQuestion = "${event.primaryPlanet} is opposing ${event.secondaryPlanet} right now. How does this tension affect a $sign, and how do I navigate it?"
            )

            TransitEventType.PLANET_SIGN_INGRESS -> NotificationCopy(
                title = "${event.primaryPlanet} enters $rashi",
                body  = "$name, ${event.primaryPlanet} changes sign and stays for weeks. See which part of your life it moves into.",
                autoAskQuestion = "${event.primaryPlanet} moved into $rashi. What changes for my job, money or love in the next few weeks?"
            )

            TransitEventType.NATAL_ASPECT -> {
                val transit = event.primaryPlanet
                val natal   = event.affectedNatalPlanet ?: event.secondaryPlanet ?: "natal planet"
                val house   = event.affectedNatalHouse
                val houseStr = if (house != null) " (House $house)" else ""
                NotificationCopy(
                    title = "$transit activates your natal $natal$houseStr",
                    body  = "$name, this one is about your own chart, not everyone's. It touches your $natal directly.",
                    autoAskQuestion = "Transit $transit is conjunct my natal $natal in house $house right now as a $sign. What does this personal activation mean and what should I pay attention to?"
                )
            }
        }
    }

    // ── AI-generated copy (backend proxy, 8s timeout) ─────────────────────────

    private suspend fun aiCopy(event: TransitEvent, user: UserProfile): NotificationCopy? {
        val name = addressFor(user)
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
ASK: [the real-life question they'd type about it, under 70 chars, e.g. "Should I sign the offer this week?" or "Will they message me first?"]

Say what it changes in real life (a job, money, a message, a relationship, a decision), never
"energy", "universe", "cosmic", "journey", "manifest" or "the stars say"."""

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
        // Model copy meets the same bar as everything else: no "energy", "universe", hype or
        // emoji. Anything that misses it falls back to the hand-written template.
        if (!LoopCopy.acceptable(titleLine.take(48), bodyLine.take(120))) return null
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
        val name = addressFor(user)
        val sign = user.zodiacSign?.name ?: "your sign"
        val events = PlanetaryTransitEngine.detectEvents(natalChart)

        return when (slotType) {
            DailyNotificationManager.TYPE_MORNING -> {
                // Day 1/3/7 engagement hooks
                if (daysSinceInstall == 1) {
                    return NotificationCopy(
                        title = "Your first full day with Orbitara",
                        body = "$name, your first daily reading is written from your own chart. It takes a minute to read.",
                        autoAskQuestion = "What should I focus on today: work, money or love?"
                    )
                } else if (daysSinceInstall == 3) {
                    return NotificationCopy(
                        title = "Three days in",
                        body = "$name, ask the question you actually think about: the job, the person, the move.",
                        autoAskQuestion = "What is the biggest thing coming my way this week?"
                    )
                } else if (daysSinceInstall == 7) {
                    return NotificationCopy(
                        title = "One week with Orbitara",
                        body = "$name, a week of readings. See what your weekend looks like for love and plans.",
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
                        title = "${celestialEvent.title}: $statusText",
                        body = "$name, see how this ${celestialEvent.type.label.lowercase()} affects your chart and what to expect.",
                        autoAskQuestion = "The ${celestialEvent.title} is $statusText. How does this specifically impact me based on my birth chart?"
                    )
                }

                val best = events.firstOrNull() ?: return personalMorning(user) ?: morningFallback(user)
                val copy = if (best.priority >= 8) aiCopy(best, user) else null
                copy ?: offlineCopy(best, user)
            }
            DailyNotificationManager.TYPE_MORNING_TAROT -> {
                NotificationCopy(
                    title = "Your Daily Tarot Draw is ready",
                    body = "$name, one card for today. Think of a question before you draw it.",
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
                        title  = "$name, how did today go?",
                        body   = "Moon is ${PlanetaryTransitEngine.moonPhaseName()}. Drop one line before you sleep, future you will thank you.",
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
                        body  = "$name, the $moon Moon colours your afternoon. Your chart says where it shows up.",
                        autoAskQuestion = "The Moon is $moon right now. What does today's sky mean for me as a $sign?"
                    )
                }
            }
            else -> morningFallback(user)
        }
    }

    private val MORNING_HOOKS = listOf(
        Pair("Your reading for today is ready", "One thing to do, one to avoid, both from your own chart."),
        Pair("Act today, or wait?", "Your chart is clear on which one today is. It takes a minute to read."),
        Pair("Today, about love", "Today's reading has something on a relationship decision. Specific to your chart."),
        Pair("Slow down before you reply", "Impulses run louder than judgement today. Read this before you act."),
        Pair("A good day to push", "Today favours one move at work or in love. See which.")
    )

    /**
     * The reader's own transit of the day, from the on-device library: the headline is the whole
     * notification's point, so it is the title; the body says which contact it is and one thing
     * to do. Null when the chart cannot be cast or nothing is in orb.
     */
    private suspend fun personalMorning(user: UserProfile): NotificationCopy? = runCatching {
        val chart = withTimeoutOrNull(4_000) { com.orbitara.astrology.data.reports.WesternCharts.castProfile(user) }
            ?: return@runCatching null
        val pick = com.orbitara.astrology.data.TodayTransit.pick(chart) ?: return@runCatching null
        val point = if (pick.point == "Rising") "rising sign" else pick.point
        NotificationCopy(
            title = pick.line.headline,
            body = "${pick.moving} ${pick.aspect} your $point today. Do: ${pick.line.doList.first().lowercase()}. Skip: ${pick.line.dontList.first().lowercase()}.",
            autoAskQuestion = "${pick.moving} is ${pick.aspect} my $point today. What does that mean for me?",
        )
    }.getOrNull()

    private fun morningFallback(user: UserProfile): NotificationCopy {
        val name = addressFor(user)
        val sign = user.zodiacSign?.name ?: "your sign"
        val hookIndex = variantIndexForToday(MORNING_HOOKS.size, 17)
        val hook = MORNING_HOOKS[hookIndex]

        return NotificationCopy(
            title = hook.first,
            body  = "$name, ${hook.second}",
            autoAskQuestion = "What is the one thing I should do today, and the one I should avoid?"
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
        val name = addressFor(user)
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
                autoAskQuestion = "Full Moon in $rashi, what is peaking in my life as a $sign, and what should I release?"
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
                    body  = "$name, ${event.primaryPlanet} and $p2 meet in $rashi. It happens rarely. See what it touches.",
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
                body  = "$name, ${event.primaryPlanet} changes sign and stays for weeks. See which part of your life it moves.",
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
        val name = addressFor(user)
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
                "What you keep thinking about this afternoon is the real priority.",
            "Ease is allowed" to
                "$name, Venus does not reward strain. What could be simpler today?",
            "A price is being decided somewhere" to
                "Venus hour is a poor time to undervalue your work, $name.",
            "Moon is $moon, and Venus is listening" to
                "The thing you would say if you were braver, say a smaller version of it.",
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
        val name = addressFor(user)
        val sign = user.zodiacSign?.name ?: "your sign"
        val moon = PlanetaryTransitEngine.moonPhaseName()

        val bank = listOf(
            "Mars window, $name" to
                "The task you moved to tomorrow, Mars says it takes twenty minutes.",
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
                "The decision you keep re-opening, close it tonight, $name.",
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
