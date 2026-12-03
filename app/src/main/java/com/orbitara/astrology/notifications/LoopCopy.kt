package com.orbitara.astrology.notifications

import com.orbitara.astrology.data.CosmicEventsRepository
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * The hand-written copy behind every beat of the daily loop.
 *
 * This is the floor, not the ceiling: when the backend writes a day's copy (see
 * [DailyLoop.enrich]) that wins, and these are what the reader gets when it can't. So each
 * line has to stand on its own as something a person would actually tap.
 *
 * ## How these are written
 *
 * - **One true, specific fact, and one thing left unsaid.** "Moon in Scorpio. One thing to
 *   say, one to leave unsaid." The fact earns trust; the gap earns the tap.
 * - **Short.** Titles under ~42 characters so nothing truncates on a lock screen; bodies
 *   under ~100 so the whole line shows in the collapsed notification.
 * - **No app voice.** No "cosmic energy", "the universe", "unlock", "journey", "vibes", no
 *   emoji, no exclamation marks. These are the words that make a notification read as
 *   generated, and generated reads as ignorable.
 * - **Never false.** Urgency only where it is real (a streak really does end at midnight, a
 *   daily card really is gone tomorrow, an eclipse really is today). Nothing claims a
 *   prediction the reading doesn't make.
 * - **Private by default about private things.** A question about health or intimacy is
 *   never quoted back on a lock screen.
 */
internal object LoopCopy {

    /** [ask] is the question a tap sends, for beats that open Ask with one ready. */
    data class Line(val title: String, val body: String, val ask: String? = null)

    /** Everything the copy may use. Null means unknown, and a line that needs it is skipped. */
    data class Facts(
        val date: LocalDate,
        val firstName: String?,
        val sign: String?,
        val moonSign: String?,
        val moonChangesSignToday: Boolean,
        val person: String?,
        val streak: Int,
        val headline: String?,
        val hasTodo: Boolean,
        val recentQuestion: NotificationSignals.AskedQuestion?,
        val openLoop: String?,
        val eventToday: CosmicEventsRepository.CelestialEvent?,
        val eventTomorrow: CosmicEventsRepository.CelestialEvent?,
        val daysAway: Int,
        val privateMode: Boolean,
        /**
         * One real-life question from the Ask bank for the reader's goal area ("When will I buy
         * my own house?"), for days with no thread to pick up. Never a private topic.
         */
        val curiosity: String? = null,
        /** Today's colour and number from the reading, when it has arrived. */
        val luckyColor: String? = null,
        val luckyNumber: Int? = null,
        /** Today's one small thing (DailyPractice), the same line Today shows. */
        val practice: String? = null,
        /** The reader's Western Sun, Moon and Rising, from their own chart. */
        val bigSun: String? = null,
        val bigMoon: String? = null,
        val bigRising: String? = null,
        /** A tense sky today, in plain words (SkyTension), or null on an ordinary day. */
        val tension: String? = null,
        /**
         * Something the reader told Ask that matters today: happening tomorrow, just happened, or
         * a recent undated fact ([com.orbitara.astrology.data.AskMemoryManager.nudge]). Never a
         * sensitive fact, and dropped in private mode.
         */
        val memory: com.orbitara.astrology.data.AskMemoryManager.Nudge? = null,
        /** A planet's real house in their chart today, and one thing they may recognise. */
        val notice: com.orbitara.astrology.data.SkyNotices.Notice? = null,
    )

    /**
     * Which of the reader's Sun, Moon and Rising today's chart line is about, and which of its
     * three real-life moments: a different pairing each day, cycling through all nine.
     */
    internal fun selfPick(f: Facts): Triple<com.orbitara.astrology.data.SignReadings.Point, String, Int>? {
        val options = listOfNotNull(
            f.bigMoon?.let { com.orbitara.astrology.data.SignReadings.Point.MOON to it },
            f.bigRising?.let { com.orbitara.astrology.data.SignReadings.Point.RISING to it },
            f.bigSun?.let { com.orbitara.astrology.data.SignReadings.Point.SUN to it },
        ).filter { (point, sign) -> com.orbitara.astrology.data.SignReadings.of(point, sign) != null }
        if (options.isEmpty()) return null
        val day = f.date.toEpochDay().toInt()
        val (point, sign) = options[Math.floorMod(day, options.size)]
        return Triple(point, sign.trim().lowercase().replaceFirstChar { it.uppercase() }, Math.floorMod(day / options.size, 3))
    }

    /** The long read for today: the planet that rules the weekday, or the reader's own sign on Sundays. */
    internal fun readFor(f: Facts): com.orbitara.astrology.data.readables.Readable? {
        val lord = com.orbitara.astrology.data.LuckyWhy.lordOf(f.date)
        val id = if (f.date.dayOfWeek == DayOfWeek.SUNDAY && f.sign != null)
            com.orbitara.astrology.data.readables.Readables.signId(f.sign) ?: lord.readableId
        else lord.readableId
        return com.orbitara.astrology.data.readables.Readables.get(id)
    }

    private val MOON_LINES = mapOf(
        "Aries" to "Short fuses, fast starts. A good day to begin, a bad one to argue.",
        "Taurus" to "Slow pays today. Rushing is what costs you.",
        "Gemini" to "Messages fly. Say a little less than you want to.",
        "Cancer" to "Home pulls at you. Call the person you keep meaning to.",
        "Leo" to "You'll want to be seen today. Let yourself.",
        "Virgo" to "Fix one small thing. It will feel like ten.",
        "Libra" to "Decisions wobble. Sleep on the big one.",
        "Scorpio" to "Feelings run deep and quiet. Don't force the talk.",
        "Sagittarius" to "Restless. Plan something to look forward to.",
        "Capricorn" to "Work rewards you today. Feelings can wait till tonight.",
        "Aquarius" to "Do it your way. People come around.",
        "Pisces" to "A soft day. Trust the hunch, then check the facts.",
    )

    private val MILESTONES = setOf(7, 14, 21, 30, 50, 75, 100, 150, 200, 365)

    /** Candidate lines for [beat], best first. Empty when the facts can't support the beat. */
    fun lines(beat: LoopBeat, f: Facts): List<Line> {
        val name = f.firstName
        val sign = f.sign
        return when (beat) {
            LoopBeat.GLANCE -> buildList {
                val h = f.headline?.trim()?.takeIf { it.length in 1..90 }
                if (h != null) {
                    add(Line(h, if (sign != null) "Your $sign reading is ready, with the placement behind it." else "Your reading is ready, with the placement behind it."))
                }
                val moonLine = f.moonSign?.let { MOON_LINES[it] }
                if (f.moonSign != null && moonLine != null) {
                    add(Line(if (name != null) "$name, the Moon is in ${f.moonSign}" else "The Moon is in ${f.moonSign}", moonLine))
                }
                val colour = f.luckyColor?.trim()?.takeIf { it.isNotEmpty() }?.replaceFirstChar { it.uppercase() }
                if (colour != null) {
                    add(Line(if (name != null) "Good morning, $name" else "Good morning", "Your colour today is $colour. Your reading says what to do with the day."))
                }
                if (sign != null) add(Line("$sign, today is worth reading", "One thing to lean into, one to let go. Thirty seconds."))
                add(Line("Before your day starts", "See what today holds for love, work and money."))
            }

            LoopBeat.LUCKY -> buildList {
                val colour = f.luckyColor?.trim()?.takeIf { it.isNotEmpty() }?.replaceFirstChar { it.uppercase() } ?: return emptyList()
                val n = f.luckyNumber?.takeIf { it in 1..9 } ?: return emptyList()
                val lord = com.orbitara.astrology.data.LuckyWhy.lordOf(f.date)
                val planet = lord.planet.replaceFirstChar { it.uppercase() }
                add(Line("Your colour today: $colour", "Your number is $n. ${lord.day} belongs to $planet; here's why."))
                if (sign != null) add(Line("$sign, wear $colour today", "And keep $n in mind. Both come from $planet and today's Moon."))
                add(Line("Today's number is $n", "Your colour is $colour. See what they mean for your day."))
            }

            LoopBeat.PRACTICE -> {
                val p = f.practice?.trim()?.takeIf { it.length in 8..110 } ?: return emptyList()
                listOf(
                    Line(if (name != null) "$name, one small thing today" else "One small thing for today", p),
                    Line("Today's one thing", p),
                    Line("A small thing that changes the day", p),
                )
            }

            LoopBeat.SELF -> {
                val (point, s, moment) = selfPick(f) ?: return emptyList()
                val reading = com.orbitara.astrology.data.SignReadings.of(point, s) ?: return emptyList()
                val life = reading.inLife.getOrNull(moment)?.trim() ?: return emptyList()
                val why = "That's why " + life.replaceFirstChar { it.lowercase() }
                val title = when (point) {
                    com.orbitara.astrology.data.SignReadings.Point.SUN -> "You're a $s Sun"
                    com.orbitara.astrology.data.SignReadings.Point.MOON -> "Your Moon is in $s"
                    com.orbitara.astrology.data.SignReadings.Point.RISING -> "Your Rising sign is $s"
                }
                listOf(
                    Line(title, clip(why, 110)),
                    Line("${point.label} in $s, in real life", clip(life, 110)),
                )
            }

            LoopBeat.NOTICE -> {
                val n = f.notice ?: return emptyList()
                // Trust and secrets stay off a lock screen set to private.
                if (f.privateMode) return emptyList()
                val house = com.orbitara.astrology.data.SkyAhead.ordinal(n.house)
                listOf(
                    Line("${n.planet} is in your $house house", n.line, n.ask),
                    Line(if (name != null) "$name, does this sound like you?" else "Does this sound like you?", "${n.line} ${n.planet}, your $house house.", n.ask),
                )
            }

            LoopBeat.TENSE -> {
                val t = f.tension?.trim()?.takeIf { it.isNotEmpty() } ?: return emptyList()
                listOf(
                    Line("A tense sky today", clip(t, 110)),
                    Line(if (name != null) "Go gently today, $name" else "Go gently today", clip(t, 110)),
                )
            }

            LoopBeat.READ -> {
                val r = readFor(f) ?: return emptyList()
                val day = f.date.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH)
                val quote = r.quote?.text?.let { clip("“${it.trim()}”", 110) }
                buildList {
                    if (r.kind == com.orbitara.astrology.data.readables.Readable.Kind.PLANET && quote != null) {
                        add(Line("$day is ${r.shortName}'s day", quote))
                    }
                    if (quote != null) add(Line("The story of ${r.shortName}", quote))
                    add(Line("The story of ${r.shortName}", "The old myth, the real stars, and what it means in your chart. ${r.minutes} min."))
                }
            }

            LoopBeat.CARD -> listOf(
                Line("Your card is face down", "It's been waiting since midnight. Turn it over."),
                Line("One card for today", "Hold one question in your head, then tap."),
                Line(if (name != null) "$name, your card is in" else "Your card is in", "Drawn for today only. Tomorrow it's a different one."),
                Line("Pull today's card", "Some days it's the Tower. Most days it isn't."),
            )

            LoopBeat.SKY -> buildList {
                f.eventToday?.let { e ->
                    add(Line("Today: ${e.title}", firstSentence(e.impact).ifBlank { e.subtitle }))
                }
                f.eventTomorrow?.let { e ->
                    add(Line("Tomorrow: ${e.title}", "${e.subtitle.trimEnd('.')}. What it means for ${sign ?: "you"}."))
                }
                if (f.moonSign != null) {
                    val line = MOON_LINES[f.moonSign]
                    if (f.moonChangesSignToday) {
                        add(Line("The Moon moves into ${f.moonSign} today", line ?: "Moods shift with it. See what changes for you."))
                    } else if (line != null) {
                        add(Line("Moon in ${f.moonSign}", line))
                    }
                }
            }

            LoopBeat.PERSON -> {
                val p = f.person ?: return emptyList()
                buildList {
                    if (f.moonSign != null) add(Line("You and $p, tonight", "Moon in ${f.moonSign}. One thing to say, one to leave unsaid."))
                    add(Line("Thinking about $p?", "Your two charts have something to say about this week."))
                    add(Line("$p and you", "Ask what today's sky changes between you two."))
                }
            }

            LoopBeat.ASK_THREAD -> buildList {
                // Something they told Orbitara, picked back up. First because it is the most
                // personal line in the loop; skipped entirely in private mode or if it reads
                // sensitive. The tap opens Ask with a gentle follow-up ready.
                val m = f.memory
                if (m != null && !f.privateMode && !NotificationSignals.isSensitive(m.text, "")) {
                    // Read like a friend bringing it up, never a record read back: no name and
                    // no "you told me". The words follow where the day sits around the event.
                    val fact = clip(m.text, 80).replaceFirstChar { it.uppercase() }
                    add(when (m.phase) {
                        com.orbitara.astrology.data.AskMemoryManager.Phase.DAY_BEFORE ->
                            Line("Big day tomorrow", "$fact. Want a word before it?",
                                ask = m.ask ?: "How will tomorrow go: ${clip(m.text, 90)}?")
                        com.orbitara.astrology.data.AskMemoryManager.Phase.JUST_AFTER ->
                            Line("How did it go?", "$fact. Tell me, and I'll read what comes next.",
                                ask = "What comes next after this: ${clip(m.text, 90)}?")
                        com.orbitara.astrology.data.AskMemoryManager.Phase.UNDATED ->
                            Line(clip(m.text, 48).replaceFirstChar { it.uppercase() },
                                "Today's sky has something to say about it.",
                                ask = m.ask ?: "How does today affect this: ${clip(m.text, 90)}?")
                    })
                }
                val loop = f.openLoop
                if (loop != null && !f.privateMode && !NotificationSignals.isSensitive(loop, "")) {
                    add(Line("You left one question open", "“${clip(loop, 90)}”"))
                }
                val q = f.recentQuestion
                val c = f.curiosity
                if (q == null && loop == null && c != null && !f.privateMode) {
                    add(Line("A question worth asking today", "“${clip(c, 80)}” Your chart can speak to it."))
                    add(Line(if (name != null) "$name, one for today" else "One question for today", "“${clip(c, 80)}”"))
                }
                if (q != null) {
                    if (f.privateMode || NotificationSignals.isSensitive(q.text, q.category)) {
                        add(Line("About your last question", "Today's sky adds something to the answer."))
                    } else {
                        add(Line("About what you asked…", "“${clip(q.text, 70)}” Today adds something to the answer."))
                    }
                }
            }

            LoopBeat.STREAK -> {
                val n = f.streak
                if (n < 2) return emptyList()
                buildList {
                    if ((n + 1) in MILESTONES) add(Line("Tomorrow is day ${n + 1}", "Open tonight to keep the run going. Day ${n + 1} is a milestone."))
                    add(Line("$n days and counting", "Open tonight to keep it going."))
                    add(Line("Your $n-day streak ends at midnight", "Ten seconds is enough. Your reading is waiting."))
                }
            }

            LoopBeat.JOURNAL -> buildList {
                add(Line("What special happened today?", "Write it down before it fades. One line is enough."))
                add(Line("What made you happy today?", "Even something small counts. Write one line."))
                add(Line("One good thought before bed", "Write one positive thing about today."))
                add(Line("What are you grateful for tonight?", "One line, just for you."))
                add(Line("Who made your day better?", "Write their name, and why."))
                add(Line("One line before bed?", "Write what today was really about. Tomorrow's reading lands better."))
                if (f.moonSign != null) add(Line("How did today actually go?", "The Moon was in ${f.moonSign}. Did you feel it? One line is enough."))
            }

            LoopBeat.WEEK_AHEAD -> listOf(
                Line(if (name != null) "Your week ahead, $name" else "Your week ahead", "Seven days, one screen. See which day to plan around."),
                Line("Before Monday starts", "Your week, read from your chart. Two minutes now saves a bad Wednesday."),
            )

            LoopBeat.ASK_HOOK -> askHooks(name, sign).shuffled(java.util.Random(f.date.toEpochDay()))

            LoopBeat.MATCH -> buildList {
                f.person?.let { p ->
                    add(Line("You and $p, in numbers", "See your match: love, trust, talk and the long run.", null))
                }
                add(Line("Check your match with your soulmate", "Their birthday is all it takes. Checking is free."))
                add(Line("Are you two actually compatible?", "Enter their birthday and see your match in seconds."))
                add(Line("The one you keep thinking about", "See how your signs fit, and where you clash."))
                add(Line("Love, trust, talk, the long run", "See where you and them match. It's free to check."))
            }

            LoopBeat.WIN_BACK -> {
                val d = f.daysAway.coerceAtLeast(2)
                // The Moon changes sign about every 2.3 days; this is a fact, not a guilt trip.
                val changes = (d / 2.3).toInt().coerceAtLeast(1)
                buildList {
                    add(Line(if (name != null) "It's been $d days, $name" else "It's been $d days", "The Moon has changed sign $changes ${if (changes == 1) "time" else "times"} since. Here's where it is now."))
                    add(Line("Your chart kept moving", "$changes Moon sign ${if (changes == 1) "change" else "changes"} since you last looked. Catch up in twenty seconds."))
                }
            }
        }
    }

    /**
     * The question hooks. Each one is a question, never a claim: "Is someone interested in
     * you?" asks; it does not tell anyone that someone is. A tap sends [Line.ask].
     */
    private fun askHooks(name: String?, sign: String?): List<Line> {
        val you = name ?: "You"
        return listOf(
            Line("Why did you have to go through so much?", "Ask what your chart says about the hard years, and when they ease.", "Why have I had to struggle so much, and when does it finally ease?"),
            Line("Who is coming into your life soon?", "Ask about the next three months. Your chart answers.", "Who is coming into my life in the next 3 months?"),
            Line(if (name != null) "$name, why is all this happening?" else "Why is all this happening to you?", "Ask your chart what this phase is really about.", "Why is all of this happening to me right now?"),
            Line("Big changes in the next 6 months?", "Ask what's coming, and which month it starts.", "What major changes are coming in the next 6 months?"),
            Line("Is someone quietly interested in you?", "Ask what your chart says about love right now.", "Is someone interested in me right now?"),
            Line("When does your luck finally turn?", "Ask your chart for the month to watch.", "When does my luck finally turn?"),
            Line("Will this year end better than it began?", "Ask what the rest of the year holds for you.", "Will this year end better than it started for me?"),
            Line("Is your money about to change?", "Ask when your income finally moves.", "When will my income finally jump?"),
            Line("Are you about to meet someone important?", "Ask what your chart says about the next few months.", "Am I going to meet someone important soon?"),
            Line("What is really holding you back?", "Ask your chart. The answer is specific to you.", "What is really blocking me right now?"),
            Line("Which month changes things for you?", "Ask your chart for this year's turning point.", "Which month this year will change things for me?"),
            Line("Thinking about someone?", "Ask what your chart says about the two of you.", "What does my chart say about the person on my mind?"),
            Line("Is a new job coming your way?", "Ask when, and what kind of work.", "Is a new job coming my way this year?"),
            Line(if (sign != null) "$sign, are you on the right path?" else "Are you on the right path?", "Ask your chart where you're headed.", "Am I on the right path right now?"),
            Line("$you, a year from today", "Ask what your life looks like twelve months from now.", "What will my life look like a year from today?"),
        )
    }

    /** Prefilled question for beats that open Ask. Never sent automatically. */
    fun prefill(beat: LoopBeat, f: Facts): String? = when (beat) {
        LoopBeat.PERSON -> f.person?.let { "What should I know about me and $it today?" }
        LoopBeat.ASK_THREAD -> f.openLoop?.takeIf { !NotificationSignals.isSensitive(it, "") }
            ?: f.recentQuestion?.let { q ->
                if (NotificationSignals.isSensitive(q.text, q.category)) "What has changed since my last question?"
                else "Has anything changed since I asked: “${clip(q.text, 160)}”?"
            } ?: f.curiosity?.takeIf { !f.privateMode }
        LoopBeat.WEEK_AHEAD -> "What does my week ahead look like, day by day?"
        else -> null
    }

    fun isWeekAheadDay(date: LocalDate) = date.dayOfWeek == DayOfWeek.SUNDAY

    private fun firstSentence(text: String): String {
        val t = text.trim()
        val end = Regex("[.!?](\\s|$)").find(t)?.range?.first ?: return clip(t, 100)
        return clip(t.substring(0, end + 1), 100)
    }

    fun clip(text: String, max: Int): String {
        val t = text.trim().replace(Regex("\\s+"), " ")
        if (t.length <= max) return t
        val cut = t.lastIndexOf(' ', max - 1).takeIf { it > max / 2 } ?: (max - 1)
        return t.substring(0, cut).trimEnd(',', ';', ':', ' ') + "…"
    }

    // ── Guard for copy that did not come from this file ──────────────────────

    private val BANNED = listOf(
        "cosmic", "universe", "energy", "energies", "vibe", "journey", "unlock", "delve",
        "embrace", "celestial", "divine", "destiny awaits", "the stars say",
        "don't miss", "dont miss", "act now", "limited time", "!", "{", "}",
    )

    /** Any pictographic character: emoji make a notification read as marketing. */
    private fun hasEmoji(text: String): Boolean = text.codePoints().anyMatch { cp ->
        cp in 0x1F000..0x1FAFF || cp in 0x2600..0x27BF || cp in 0x2B00..0x2BFF || cp == 0xFE0F
    }

    /**
     * Whether a line written elsewhere (the backend, Control Center) is fit to show: right
     * length, none of the words that make a notification read as generated or pushy.
     */
    fun acceptable(title: String, body: String): Boolean {
        val t = title.trim()
        val b = body.trim()
        if (t.length !in 4..48 || b.length !in 8..120) return false
        val joined = "$t $b".lowercase()
        return BANNED.none { it in joined } && !hasEmoji(joined)
    }
}
