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

    data class Line(val title: String, val body: String)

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
    )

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
                val h = f.headline?.trim()?.trimEnd('.')?.takeIf { it.length in 8..90 }
                if (h != null) {
                    add(Line("Your Today glance is ready", if (f.hasTodo) "“$h” — and the one thing to do about it." else "“$h”. The reason is in your chart."))
                    if (sign != null) add(Line("$sign, today has a headline", "“$h”. Tap for the why."))
                    add(Line("Today, in one line", "$h. Here's why it's yours."))
                }
                if (f.moonSign != null && sign != null) {
                    add(Line(if (name != null) "Good morning, $name" else "Good morning", "The Moon is in ${f.moonSign} today. Here's what that means for a $sign."))
                }
                add(Line("Your Today glance is ready", "One line for today, read from your chart. Twenty seconds."))
                add(Line("Before you check anything else", "Your chart has one thing to say about today."))
            }

            LoopBeat.CARD -> listOf(
                Line("Your card is face down", "It's been waiting since midnight. Turn it over."),
                Line("One card for today", "Hold one question in your head, then tap."),
                Line(if (name != null) "$name, your card is in" else "Your card is in", "Drawn for today only. Tomorrow it's a different one."),
                Line("Pull today's card", "Some days it's the Tower. Most days it isn't."),
            )

            LoopBeat.SKY -> buildList {
                f.eventToday?.let { e ->
                    add(Line("${e.title} — today", firstSentence(e.impact).ifBlank { e.subtitle }))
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
                        add(Line("About what you asked…", "“${clip(q.text, 70)}” — today adds something to the answer."))
                    }
                }
            }

            LoopBeat.STREAK -> {
                val n = f.streak
                if (n < 2) return emptyList()
                buildList {
                    if ((n + 1) in MILESTONES) add(Line("Tomorrow is day ${n + 1}", "Open tonight to keep the run going. Day ${n + 1} is a milestone."))
                    add(Line("$n days. Don't let it end tonight.", "One tap before midnight keeps it alive."))
                    add(Line("Your $n-day streak ends at midnight", "Ten seconds is enough. Your reading is waiting."))
                }
            }

            LoopBeat.JOURNAL -> buildList {
                add(Line("One line before bed?", "Write what today was really about. Tomorrow's reading lands better."))
                if (f.moonSign != null) add(Line("How did today actually go?", "The Moon was in ${f.moonSign}. Did you feel it? One line is enough."))
            }

            LoopBeat.WEEK_AHEAD -> listOf(
                Line(if (name != null) "Your week ahead, $name" else "Your week ahead", "Seven days, one screen. See which day to plan around."),
                Line("Before Monday starts", "Your week, read from your chart. Two minutes now saves a bad Wednesday."),
            )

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
        "manifest", "embrace", "celestial", "divine", "destiny awaits", "the stars say",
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
