package com.orbitara.astrology.notifications

import com.orbitara.astrology.data.AskQuestionBank.Topic as AskTopic
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.orbitara.astrology.MainActivity
import com.orbitara.astrology.R
import com.orbitara.astrology.data.CosmicEventsRepository
import com.orbitara.astrology.data.DailyHoroscopeRepository
import com.orbitara.astrology.data.PlanetaryTransitEngine
import com.orbitara.astrology.data.StreakManager
import com.orbitara.astrology.data.UserManager
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.floor

/**
 * One kind of daily notification. Each beat has one job, one destination, and one
 * category the reader can switch off.
 */
enum class LoopBeat(
    val category: NotificationCategory,
    val channel: String,
    /** The button label: says what the tap does, in the reader's terms. */
    val action: String,
) {
    GLANCE(NotificationCategory.HOROSCOPE, NotificationChannels.CHANNEL_DAILY, "Read it"),
    CARD(NotificationCategory.TAROT, NotificationChannels.CHANNEL_REMINDERS, "Turn it over"),
    SKY(NotificationCategory.CELESTIAL, NotificationChannels.CHANNEL_CELESTIAL, "See what shifts"),
    PERSON(NotificationCategory.RELATIONSHIP, NotificationChannels.CHANNEL_RELATIONSHIPS, "Ask about you two"),
    ASK_THREAD(NotificationCategory.ASK, NotificationChannels.CHANNEL_DAILY, "Pick it up"),
    STREAK(NotificationCategory.STREAK, NotificationChannels.CHANNEL_REMINDERS, "Keep it alive"),
    JOURNAL(NotificationCategory.DISCOVERY, NotificationChannels.CHANNEL_REMINDERS, "Write one line"),
    WEEK_AHEAD(NotificationCategory.WEEKLY, NotificationChannels.CHANNEL_DAILY, "See the week"),
    WIN_BACK(NotificationCategory.REENGAGEMENT, NotificationChannels.CHANNEL_DAILY, "Catch up"),
    /** A real-life question; the tap opens Ask and sends it. */
    ASK_HOOK(NotificationCategory.ASK, NotificationChannels.CHANNEL_DAILY, "Ask it"),
    /** Compatibility: opens the matcher, which is free to run. */
    MATCH(NotificationCategory.RELATIONSHIP, NotificationChannels.CHANNEL_RELATIONSHIPS, "See your match"),
    /** Today's colour and number, and the planet behind them. */
    LUCKY(NotificationCategory.HOROSCOPE, NotificationChannels.CHANNEL_DAILY, "See why"),
    /** The one small thing Today suggests, in full on the lock screen. */
    PRACTICE(NotificationCategory.DISCOVERY, NotificationChannels.CHANNEL_REMINDERS, "Open Today"),
    /** One real-life moment from the reader's own Sun, Moon or Rising; opens that page. */
    SELF(NotificationCategory.NATAL, NotificationChannels.CHANNEL_DAILY, "Read about you"),
    /** Only on a genuinely tense sky (Moon or Mars against Saturn or Mars). */
    TENSE(NotificationCategory.CELESTIAL, NotificationChannels.CHANNEL_CELESTIAL, "Go gently"),
    /** The day's long read: the weekday's planet, or the reader's sign on Sunday. */
    READ(NotificationCategory.DISCOVERY, NotificationChannels.CHANNEL_DAILY, "Read the story"),
}

/**
 * The daily notification loop.
 *
 * ## The shape of a day
 *
 * Every reader gets between one and five notifications a day, never more, built around a
 * fixed spine with variable content:
 *
 * | When | Beat | Why it works |
 * |---|---|---|
 * | Just before they usually open the app | **Glance** — today's headline | Habit anchor. Same time, same place, every day: this is the cue half of cue → routine → reward. |
 * | Midday | **Card**, **Sky** or **Ask thread** | Variable reward. Which one arrives changes, and that unpredictability is what keeps a daily notification from going invisible. |
 * | Early evening | **Person**, **Ask thread**, tomorrow's **Sky** | Personal relevance: their person by name, their own unfinished question. |
 * | 9pm, every night | **Journal** | One line before bed, a different prompt each night. On a night their streak is about to end, the same notification says one line keeps it, so there is never a second late ping. |
 * | Sunday evening | **Week ahead** | Planning ritual for the week. |
 *
 * A reader who has been away for days gets one honest **Win-back** a day instead of the
 * full loop — and after two weeks, one every other day. Spamming a lapsed user is how an
 * app gets its notifications disabled for good.
 *
 * ## What it learns
 *
 * From [NotificationSignals]: the hour each person actually opens the app (morning and
 * evening beats move to just before it), how many days a week they come (the budget grows
 * from 3 toward 5 for daily users, shrinks for drifting ones), and which beats each person
 * opens — a Thompson-sampling bandit chooses the variable slots, so a reader who always taps
 * the card sees more cards, while everything still gets an occasional turn.
 *
 * ## Copy
 *
 * Planned at midnight with hand-written lines from [LoopCopy] so the day is always covered,
 * then upgraded by [enrich]: the backend writes that day's lines from the reader's own facts
 * (sign, today's Moon, their person, the question they asked yesterday, language, country,
 * gender for grammar only). Every written line passes [LoopCopy.acceptable] or is dropped.
 *
 * ## What never happens
 *
 * No notification while the app is open, inside an hour of the reader's last visit (except
 * the morning glance), inside quiet hours, for a switched-off category, or within 90 minutes
 * of the previous one. A morning glance for someone who already opened the app is cancelled.
 * Every tap lands on the exact screen the notification talks about.
 */
object DailyLoop {

    private const val TAG = "DailyLoop"
    private const val PREFS = "orbitara_daily_loop"
    private const val KEY_PLAN = "plan"
    private const val KEY_LAST_SENT = "last_sent_ms"
    private const val KEY_YESTERDAY_BEATS = "yesterday_beats"

    const val ACTION_LOOP = "com.orbitara.astrology.action.LOOP_BEAT"
    const val EXTRA_INDEX = "loop_index"
    const val EXTRA_DATE = "loop_date"
    const val TEMPLATE_PREFIX = "loop_"

    private const val REQUEST_BASE = 8900
    private const val NOTIFICATION_BASE = 3100
    private const val MAX_ITEMS = 8
    private const val MIN_SPACING_MS = 90 * 60 * 1000L

    /** Beats whose words are tied to what the tap does; the server never rewrites them. */
    private val HandWritten = setOf(
        LoopBeat.ASK_HOOK, LoopBeat.MATCH, LoopBeat.JOURNAL,
        // Built from the reader's own facts; a rewrite could drop the fact that is the hook.
        LoopBeat.LUCKY, LoopBeat.PRACTICE, LoopBeat.SELF, LoopBeat.TENSE, LoopBeat.READ,
    )

    /** Beats whose tap opens Ask and sends the question straight away. */
    private val SendsOnTap = setOf(LoopBeat.ASK_HOOK, LoopBeat.ASK_THREAD, LoopBeat.PERSON, LoopBeat.WEEK_AHEAD)

    data class Item(
        val beat: LoopBeat,
        val hour: Int,
        val minute: Int,
        val title: String,
        val body: String,
        val link: String,
        val source: String,
        val fired: Boolean = false,
    ) {
        fun toJson(): JSONObject = JSONObject()
            .put("beat", beat.name).put("h", hour).put("m", minute)
            .put("title", title).put("body", body).put("link", link)
            .put("src", source).put("fired", fired)

        companion object {
            fun from(o: JSONObject): Item? = runCatching {
                Item(
                    beat = LoopBeat.valueOf(o.getString("beat")),
                    hour = o.getInt("h"),
                    minute = o.getInt("m"),
                    title = o.getString("title"),
                    body = o.getString("body"),
                    link = o.getString("link"),
                    source = o.optString("src", "preset"),
                    fired = o.optBoolean("fired", false),
                )
            }.getOrNull()
        }
    }

    data class Plan(val date: LocalDate, val items: List<Item>)

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ── Planning ─────────────────────────────────────────────────────────────

    /**
     * Makes sure today has a plan and its alarms are set. Cheap and idempotent: called on
     * launch, on every foreground, at midnight and after boot.
     */
    fun ensurePlanned(context: Context, force: Boolean = false) {
        val today = LocalDate.now()
        val existing = loadPlan(context)
        val plan = if (!force && existing?.date == today) existing else buildPlan(context, today).also { savePlan(context, it) }
        schedule(context, plan)
    }

    fun loadPlan(context: Context): Plan? = runCatching {
        val o = JSONObject(prefs(context).getString(KEY_PLAN, null) ?: return null)
        val arr = o.getJSONArray("items")
        Plan(LocalDate.parse(o.getString("date")), List(arr.length()) { arr.getJSONObject(it) }.mapNotNull(Item::from))
    }.getOrNull()

    private fun savePlan(context: Context, plan: Plan) {
        val arr = JSONArray().apply { plan.items.forEach { put(it.toJson()) } }
        prefs(context).edit().putString(KEY_PLAN, JSONObject().put("date", plan.date.toString()).put("items", arr).toString()).apply()
    }

    /**
     * How many notifications today carries: three to eight by weekday (Sunday most, Monday
     * least), capped by the reader's own setting. Someone away for two weeks gets one every
     * other day instead, since a lapsed reader who is flooded turns notifications off for good.
     */
    fun budget(context: Context, date: LocalDate = LocalDate.now()): Int {
        val cap = when (NotificationPreferenceManager.getFrequencyMode(context)) {
            NotificationFrequencyMode.OFF -> 0
            NotificationFrequencyMode.MINIMAL -> 1
            NotificationFrequencyMode.PERSONALIZED_ONLY -> 3
            NotificationFrequencyMode.ALL -> 8
        }
        if (cap == 0) return 0
        if (NotificationSignals.daysSinceLastOpen(context) >= 14) return if (date.dayOfYear % 2 == 0) 1 else 0
        return minOf(weekdayCount(date), cap)
    }

    /** Monday 4 rising through the week to Sunday 8. */
    internal fun weekdayCount(date: LocalDate): Int = when (date.dayOfWeek) {
        java.time.DayOfWeek.MONDAY -> 4
        java.time.DayOfWeek.TUESDAY -> 5
        java.time.DayOfWeek.WEDNESDAY, java.time.DayOfWeek.THURSDAY -> 5
        java.time.DayOfWeek.FRIDAY -> 6
        java.time.DayOfWeek.SATURDAY -> 7
        java.time.DayOfWeek.SUNDAY -> 8
    }

    private fun buildPlan(context: Context, date: LocalDate): Plan {
        val budget = budget(context, date)
        if (budget == 0) return Plan(date, emptyList())
        val facts = gatherFacts(context, date)
        val rng = java.util.Random(date.toEpochDay() * 31 + (facts.firstName?.hashCode() ?: 7))
        val yesterday = prefs(context).getString(KEY_YESTERDAY_BEATS, "").orEmpty().split(",").toSet()

        fun available(beat: LoopBeat): Boolean = when (beat) {
            // A long read only for someone who has opened the app in the last week.
            LoopBeat.READ -> facts.daysAway < 7
            LoopBeat.CARD -> com.orbitara.astrology.data.RemoteAppConfig.isEnabled("tarot")
            else -> true
        } && NotificationPreferenceManager.isCategoryEnabled(context, beat.category) && LoopCopy.lines(beat, facts).isNotEmpty()

        // A real event or an unfinished question outranks the bandit; yesterday's beat loses a little.
        fun bonus(beat: LoopBeat): Double = when {
            beat == LoopBeat.SKY && facts.eventToday != null -> 1.0
            beat == LoopBeat.TENSE && facts.tension != null -> 0.8
            beat == LoopBeat.SELF -> 0.1
            beat == LoopBeat.ASK_THREAD && facts.openLoop != null -> 0.35
            beat == LoopBeat.ASK_THREAD && facts.recentQuestion != null -> 0.15
            else -> 0.0
        } - if (beat.name in yesterday) 0.2 else 0.0

        val used = mutableSetOf<LoopBeat>()
        fun pick(pool: List<LoopBeat>): LoopBeat? = pool
            .filter { it !in used && available(it) }
            .maxByOrNull { NotificationSignals.sampleBeat(context, it, rng) + bonus(it) }
            ?.also { used += it }

        val morning = if (facts.daysAway >= 3) LoopBeat.WIN_BACK else LoopBeat.GLANCE

        val chosen = mutableListOf<Pair<LoopBeat, LocalTime>>()
        fun add(beat: LoopBeat?, time: LocalTime) {
            if (beat != null && chosen.size < budget && available(beat)) {
                chosen += beat to time
                used += beat
            }
        }

        val times = slotTimes(context, rng)
        // In order of value; the budget decides how far down the list today goes.
        add(morning, times.morning)                                              // 1. 7am, before they're up
        add(LoopBeat.ASK_HOOK, times.midday)                                     // 2. a question worth asking
        // 3. the streak at about 8pm when it is really at risk (re-checked when it fires), with
        //    the rest of the evening still to keep it; otherwise a journal prompt at night.
        // The 9pm journal goes out every night, whatever the budget: it is the evening habit.
        // An at-risk streak rides on it (see [fire]) instead of a separate 8pm warning.
        if (available(LoopBeat.JOURNAL)) { chosen += LoopBeat.JOURNAL to times.night; used += LoopBeat.JOURNAL }
        // 4. evening: their person or a compatibility check, or the open question, or the week.
        val evening = when {
            LoopCopy.isWeekAheadDay(date) && available(LoopBeat.WEEK_AHEAD) -> LoopBeat.WEEK_AHEAD
            facts.openLoop != null && available(LoopBeat.ASK_THREAD) -> LoopBeat.ASK_THREAD
            facts.person != null && date.dayOfYear % 2 == 0 && available(LoopBeat.PERSON) -> LoopBeat.PERSON
            else -> LoopBeat.MATCH
        }
        add(evening, times.evening)
        // 5. afternoon: a real sky event, else a tense sky, else whatever this reader opens most.
        add(
            when {
                facts.eventToday != null -> LoopBeat.SKY
                facts.tension != null && available(LoopBeat.TENSE) -> LoopBeat.TENSE
                else -> pick(listOf(LoopBeat.SELF, LoopBeat.CARD, LoopBeat.SKY, LoopBeat.MATCH, LoopBeat.ASK_THREAD, LoopBeat.READ))
            },
            times.afternoon,
        )
        // 6. mid-morning: today's colour and number, the one small thing, or a second question.
        add(pick(listOf(LoopBeat.LUCKY, LoopBeat.PRACTICE, LoopBeat.ASK_HOOK)), times.lateMorning)
        // 7. mid-afternoon: something different from the rest of the day.
        add(pick(listOf(LoopBeat.SELF, LoopBeat.READ, LoopBeat.CARD, LoopBeat.MATCH, LoopBeat.SKY, LoopBeat.PERSON)), times.midAfternoon)
        // 8. late morning, Sundays: a third question.
        add(LoopBeat.ASK_HOOK, times.noon)

        val items = chosen.sortedBy { it.second }.take(MAX_ITEMS).map { (beat, time) ->
            val line = chooseLine(context, beat, facts)
            val link = line.ask?.let { "orbitara://ask?prefill=" + Uri.encode(it) } ?: linkFor(beat, facts)
            Item(beat, time.hour, time.minute, line.title, line.body, link, "preset")
        }
        prefs(context).edit().putString(KEY_YESTERDAY_BEATS, items.joinToString(",") { it.beat.name }).apply()
        return Plan(date, items)
    }

    private data class SlotTimes(
        val morning: LocalTime, val lateMorning: LocalTime, val noon: LocalTime, val midday: LocalTime,
        val midAfternoon: LocalTime, val afternoon: LocalTime, val evening: LocalTime, val night: LocalTime,
        val streak: LocalTime,
    )

    /**
     * Times for today. The morning and evening beats land twenty minutes before the hour this
     * reader usually opens the app — the notification becomes the reminder of a habit they
     * already have. A few minutes of seeded jitter keeps them from arriving on the dot, which
     * is what scheduled marketing does.
     */
    private fun slotTimes(context: Context, rng: java.util.Random): SlotTimes {
        fun jitter(base: LocalTime, spread: Int) = base.plusMinutes((rng.nextInt(spread * 2 + 1) - spread).toLong())
        val prefMorning = LocalTime.of(NotificationPreferenceManager.getMorningHour(context), NotificationPreferenceManager.getMorningMinute(context))
        val learnedMorning = NotificationSignals.typicalOpenHour(context, 6..11)?.let { LocalTime.of(it, 0).minusMinutes(20) }
        // 7am by default, so it is waiting when they wake; earlier only for early risers, and
        // never before quiet hours end (6:45 by default), jitter included.
        val morning = (if (prefMorning == LocalTime.of(8, 0)) learnedMorning?.let { minOf(it, LocalTime.of(7, 0)) } ?: LocalTime.of(7, 0) else prefMorning)
            .coerceIn(LocalTime.of(6, 55), LocalTime.of(10, 45))
        val prefEvening = LocalTime.of(NotificationPreferenceManager.getEveningHour(context), NotificationPreferenceManager.getEveningMinute(context))
        val learnedEvening = NotificationSignals.typicalOpenHour(context, 17..21)?.let { LocalTime.of(it, 0).minusMinutes(15) }
        // 18:00 is the stored default, so it means "not chosen": learn, else 19:05.
        val evening = (if (prefEvening == LocalTime.of(18, 0)) learnedEvening ?: LocalTime.of(19, 0) else prefEvening)
            // Ends by 19:20 so the 9pm journal stays more than 90 minutes after it.
            .coerceIn(LocalTime.of(18, 45), LocalTime.of(19, 20))
        return SlotTimes(
            // Eight slots, each at least 105 minutes from the next, so the 90-minute spacing
            // rule never has to drop one: 7:00, 9:15, 11:05, 13:00, 15:00, 17:00, 19:00, 21:45.
            morning = jitter(morning, 4),
            lateMorning = jitter(LocalTime.of(9, 15), 6),
            noon = jitter(LocalTime.of(11, 5), 6),
            midday = jitter(LocalTime.of(13, 0), 6),
            midAfternoon = jitter(LocalTime.of(15, 0), 6),
            afternoon = jitter(LocalTime.of(17, 0), 6),
            evening = jitter(evening, 8),
            // The journal prompt lands at 9pm, within its first five minutes.
            night = LocalTime.of(21, 0).plusMinutes(rng.nextInt(5).toLong()),
            // A streak warning comes at about 8pm, while there is still an evening left to keep it.
            streak = jitter(LocalTime.of(20, 0), 5),
        )
    }

    private fun LocalTime.coerceIn(min: LocalTime, max: LocalTime) = if (isBefore(min)) min else if (isAfter(max)) max else this

    /** Picks a line, never the same variant as last time for this beat. */
    private fun chooseLine(context: Context, beat: LoopBeat, facts: LoopCopy.Facts): LoopCopy.Line {
        val lines = LoopCopy.lines(beat, facts)
        val p = prefs(context)
        val last = p.getInt("variant_${beat.name}", -1)
        // The nightly journal shuffles through its prompts, never the same one two nights running.
        if (beat == LoopBeat.JOURNAL && lines.size > 1) {
            val pick = (lines.indices - last).random()
            p.edit().putInt("variant_${beat.name}", pick).apply()
            return lines[pick]
        }
        // Best line first, then rotate through the rest so the same words don't repeat.
        val index = if (last < 0) 0 else (last + 1) % lines.size
        p.edit().putInt("variant_${beat.name}", index).apply()
        return lines[index.coerceIn(0, lines.lastIndex)]
    }

    private fun linkFor(beat: LoopBeat, facts: LoopCopy.Facts): String {
        fun ask(q: String?) = if (q.isNullOrBlank()) "orbitara://ask" else "orbitara://ask?prefill=" + Uri.encode(q)
        return when (beat) {
            LoopBeat.GLANCE, LoopBeat.STREAK, LoopBeat.WIN_BACK, LoopBeat.LUCKY, LoopBeat.PRACTICE, LoopBeat.TENSE -> "orbitara://today"
            LoopBeat.SELF -> LoopCopy.selfPick(facts)?.let { "orbitara://natal?bigthree=" + it.first.name.lowercase() } ?: "orbitara://natal"
            LoopBeat.READ -> LoopCopy.readFor(facts)?.let { "orbitara://read?id=" + Uri.encode(it.id) } ?: "orbitara://explore"
            LoopBeat.CARD -> "orbitara://tarot"
            LoopBeat.SKY -> (facts.eventToday ?: facts.eventTomorrow)?.let { "orbitara://sky?event=" + Uri.encode(it.id) } ?: "orbitara://sky"
            LoopBeat.JOURNAL -> "orbitara://journal"
            LoopBeat.MATCH -> "orbitara://compatibility"
            LoopBeat.ASK_HOOK -> "orbitara://ask"
            LoopBeat.PERSON, LoopBeat.ASK_THREAD, LoopBeat.WEEK_AHEAD -> ask(LoopCopy.prefill(beat, facts))
        }
    }

    // ── Facts ────────────────────────────────────────────────────────────────

    internal fun gatherFacts(context: Context, date: LocalDate = LocalDate.now()): LoopCopy.Facts {
        val profile = runCatching { UserManager.loadProfile(context) }.getOrNull()
        val sign = profile?.let { DailyHoroscopeRepository.selectedReadingProfile(context, it).zodiacSign?.name }
        val firstName = profile?.name?.trim()?.substringBefore(' ')?.takeIf { it.isNotBlank() && it.length <= 20 }
        runCatching { com.orbitara.astrology.data.partner.YourPerson.load(context) }
        val person = com.orbitara.astrology.data.partner.YourPerson.current.value?.name
            ?.trim()?.substringBefore(' ')?.takeIf { it.isNotBlank() }
        val reading = sign?.let {
            runCatching { DailyHoroscopeRepository.cached(context, it, DailyHoroscopeRepository.dateKeyOf(date)) }.getOrNull()
                ?.takeUnless { it.isGeneralGuidance }
        }
        val (moonNow, moonLater) = moonSigns(date)
        val big = profile?.let { runCatching { com.orbitara.astrology.data.WesternBigThree.of(context, it) }.getOrNull() }
        val events = CosmicEventsRepository.allEvents
        return LoopCopy.Facts(
            date = date,
            firstName = firstName,
            sign = sign,
            moonSign = moonNow,
            moonChangesSignToday = moonLater != null && moonLater != moonNow,
            person = person,
            streak = StreakManager.peekStreak(context).currentStreak,
            headline = reading?.headline?.takeIf { it.isNotBlank() },
            hasTodo = !reading?.todo.isNullOrBlank(),
            recentQuestion = NotificationSignals.recentQuestions(context).firstOrNull(),
            openLoop = NotificationSignals.openLoop(context),
            eventToday = events.firstOrNull { it.date == date },
            eventTomorrow = events.firstOrNull { it.date == date.plusDays(1) },
            daysAway = NotificationSignals.daysSinceLastOpen(context),
            privateMode = NotificationPreferenceManager.getPrivacyMode(context) != NotificationPrivacyMode.FULL,
            curiosity = curiosityFor(profile?.coreFocus.orEmpty(), date),
            luckyColor = reading?.luckyColor?.takeIf { it.isNotBlank() },
            luckyNumber = reading?.luckyNumber?.takeIf { it in 1..9 },
            practice = runCatching { com.orbitara.astrology.data.DailyPractice.forToday(context, date) }.getOrNull(),
            bigSun = big?.sun,
            bigMoon = big?.moon,
            bigRising = big?.rising,
            tension = tensionOn(date),
        )
    }

    /** A tense sky in the afternoon of [date], when the slot for it fires; null on an ordinary day. */
    private fun tensionOn(date: LocalDate): String? = runCatching {
        val ms = date.atTime(15, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        com.orbitara.astrology.data.SkyTension.today(PlanetaryTransitEngine.julianDay(ms))
    }.getOrNull()

    /**
     * Today's real-life question for the reader's goal, stable for the day. Health and intimacy
     * are never chosen: a lock screen is not the place for them.
     */
    private fun curiosityFor(goal: String, date: LocalDate): String? = runCatching {
        val bank = com.orbitara.astrology.data.AskQuestionBank
        val tab = com.orbitara.astrology.data.RecommendedQuestions.categoryForGoal(goal).askTab
        val topic = bank.topicForTab(tab)
            ?: listOf(AskTopic.WORK, AskTopic.SELF, AskTopic.SOCIAL)[Math.floorMod(date.dayOfYear, 3)]
        val pool = bank.questions(topic, personName = null)
        pool.getOrNull(Math.floorMod(date.toEpochDay().toInt(), pool.size))
    }.getOrNull()

    private val SIGNS = listOf("Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo", "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces")

    /** The Moon's tropical sign at 9am and at 9pm today: the same computation LocalMoon uses. */
    private fun moonSigns(date: LocalDate): Pair<String?, String?> = runCatching {
        val zone = ZoneId.systemDefault()
        fun at(time: LocalTime): String {
            val ms = date.atTime(time).atZone(zone).toInstant().toEpochMilli()
            val lon = PlanetaryTransitEngine.moonLongitude(PlanetaryTransitEngine.julianDay(ms))
            return SIGNS[floor(lon / 30.0).toInt().coerceIn(0, 11)]
        }
        at(LocalTime.of(9, 0)) to at(LocalTime.of(21, 0))
    }.getOrDefault(null to null)

    // ── Alarms ───────────────────────────────────────────────────────────────

    private fun schedule(context: Context, plan: Plan) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val now = LocalDateTime.now()
        for (i in 0 until MAX_ITEMS) {
            val item = plan.items.getOrNull(i)
            val pi = alarmIntent(context, i, plan.date, if (item == null) PendingIntent.FLAG_NO_CREATE else PendingIntent.FLAG_UPDATE_CURRENT)
            if (item == null || item.fired) {
                pi?.let { runCatching { am.cancel(it); it.cancel() } }
                continue
            }
            val at = plan.date.atTime(item.hour, item.minute)
            if (!at.isAfter(now) || pi == null) continue
            val ms = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            try {
                // Inexact on purpose: the app holds no exact-alarm permission (Play policy,
                // v2.2.2). A few minutes' drift is fine for a daily nudge; the beat times
                // are already jittered.
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
            } catch (e: Exception) {
                runCatching { am.set(AlarmManager.RTC_WAKEUP, ms, pi) }
            }
        }
    }

    private fun alarmIntent(context: Context, index: Int, date: LocalDate, flag: Int): PendingIntent? {
        val intent = Intent(context, DailyNotificationReceiver::class.java).apply {
            action = ACTION_LOOP
            putExtra(EXTRA_INDEX, index)
            putExtra(EXTRA_DATE, date.toString())
        }
        return PendingIntent.getBroadcast(context, REQUEST_BASE + index, intent, flag or PendingIntent.FLAG_IMMUTABLE)
    }

    // ── Firing ───────────────────────────────────────────────────────────────

    /** Called by the receiver when one planned beat's alarm fires. Every gate is re-checked now. */
    fun fire(context: Context, index: Int, dateKey: String?) {
        val plan = loadPlan(context) ?: return
        if (dateKey != null && dateKey != plan.date.toString()) return
        if (plan.date != LocalDate.now()) return
        val planned = plan.items.getOrNull(index) ?: return
        if (planned.fired) return

        var skip = skipReason(context, planned)
        // The streak is only worth a notification when it is really about to end. If it is
        // safe tonight, the night slot carries a journal prompt instead.
        val nightJournal = skip == "streak safe" &&
            NotificationPreferenceManager.isCategoryEnabled(context, LoopBeat.JOURNAL.category)
        val item = if (nightJournal) {
            val line = LoopCopy.lines(LoopBeat.JOURNAL, gatherFacts(context)).shuffled().first()
            skip = null
            planned.copy(beat = LoopBeat.JOURNAL, title = line.title, body = line.body, link = "orbitara://journal")
        } else if (planned.beat == LoopBeat.JOURNAL) {
            // The streak rides on the journal: on a night it would end, one line keeps it.
            val streak = StreakManager.peekStreak(context)
            val atRisk = streak.currentStreak >= 2 && !streak.isAppOpenedToday && !NotificationSignals.openedToday(context)
            if (atRisk) planned.copy(
                title = "One line keeps your ${streak.currentStreak}-day streak",
                body = "Write tonight's line before midnight. Ten seconds is enough.",
            ) else planned
        } else planned
        if (skip != null) {
            NotificationAnalytics.logSkipped(TEMPLATE_PREFIX + item.beat.name.lowercase(), item.beat.category.name, skip)
            markFired(context, plan, index)
            return
        }

        // The morning glance was planned at midnight, before today's reading existed. If the
        // reading has arrived since, rewrite the preset line around its real headline.
        val final = if (item.beat == LoopBeat.GLANCE) {
            val facts = gatherFacts(context)
            if (!facts.headline.isNullOrBlank() || item.source == "preset") {
                val line = LoopCopy.lines(LoopBeat.GLANCE, facts).first()
                item.copy(title = line.title, body = line.body)
            } else item
        } else item

        if (post(context, final)) {
            prefs(context).edit().putLong(KEY_LAST_SENT, System.currentTimeMillis()).apply()
            NotificationSignals.recordBeatSent(context, item.beat)
        }
        markFired(context, plan, index)
    }

    private fun skipReason(context: Context, item: Item): String? {
        if (!NotificationPermissionManager.hasNotificationPermission(context)) return "no permission"
        if (NotificationPreferenceManager.getFrequencyMode(context) == NotificationFrequencyMode.OFF) return "off"
        if (!NotificationPreferenceManager.isCategoryEnabled(context, item.beat.category)) return "category off"
        if (NotificationPreferenceManager.isCurrentlyInQuietHours(context)) return "quiet hours"
        if (NotificationEligibilityEngine.isAppInForeground) return "app open"
        val lastSent = prefs(context).getLong(KEY_LAST_SENT, 0L)
        // The journal keeps its 9pm place unless something went out in the last 45 minutes.
        val spacing = if (item.beat == LoopBeat.JOURNAL) MIN_SPACING_MS / 2 else MIN_SPACING_MS
        if (System.currentTimeMillis() - lastSent < spacing) return "spacing"
        return when (item.beat) {
            LoopBeat.GLANCE, LoopBeat.WIN_BACK -> if (NotificationSignals.openedToday(context)) "already opened today" else null
            LoopBeat.STREAK -> if (StreakManager.peekStreak(context).isAppOpenedToday || NotificationSignals.openedToday(context)) "streak safe" else null
            // Writing a line is its own ritual, so a visit earlier in the evening does not cancel it.
            LoopBeat.JOURNAL -> null
            else -> if (NotificationSignals.minutesSinceLastOpen(context) < 60) "opened recently" else null
        }
    }

    private fun markFired(context: Context, plan: Plan, index: Int) {
        val items = plan.items.mapIndexed { i, it -> if (i == index) it.copy(fired = true) else it }
        savePlan(context, plan.copy(items = items))
    }

    @SuppressLint("MissingPermission")
    private fun post(context: Context, item: Item): Boolean {
        NotificationChannels.createAllChannels(context)
        val id = NOTIFICATION_BASE + item.beat.ordinal
        val templateId = TEMPLATE_PREFIX + item.beat.name.lowercase() + "_" + item.source

        val open = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse(item.link)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("notification_template_id", templateId)
            putExtra("notification_category", item.beat.category.name)
            putExtra("source_slot", TEMPLATE_PREFIX + item.beat.name.lowercase())
            // Ask notifications send their question on tap; see NotificationSendGate.
            if (item.beat in SendsOnTap) {
                Uri.parse(item.link).getQueryParameter("prefill")?.let { NotificationSendGate.attach(context, this, it) }
            }
        }
        val openPi = PendingIntent.getActivity(context, id, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val dismiss = Intent(context, NotificationDismissalReceiver::class.java).apply {
            putExtra("notification_template_id", templateId)
            putExtra("notification_category", item.beat.category.name)
        }
        val dismissPi = PendingIntent.getBroadcast(context, id + 500, dismiss, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        val builder = NotificationCompat.Builder(context, item.beat.channel)
            .setSmallIcon(R.drawable.orbitara_logo_white)
            .setColor(0xFFC8A96E.toInt())
            .setContentTitle(item.title)
            .setContentText(item.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(item.body))
            .setContentIntent(openPi)
            .setDeleteIntent(dismissPi)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setGroup("orbitara_daily_loop")
            .setCategory(if (item.beat == LoopBeat.STREAK) NotificationCompat.CATEGORY_REMINDER else NotificationCompat.CATEGORY_RECOMMENDATION)
            .setPriority(if (item.beat == LoopBeat.STREAK || item.beat == LoopBeat.SKY) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .addAction(0, item.beat.action, openPi)
            // A notification about today is wrong tomorrow; it removes itself.
            .setTimeoutAfter(msUntilEndOfDay())

        when (NotificationPreferenceManager.getSoundMode(context)) {
            NotificationSoundMode.ORBITARA_SOUND -> builder.setSound(NotificationChannels.getCelestialSoundUri(context))
            NotificationSoundMode.SYSTEM_DEFAULT -> builder.setDefaults(NotificationCompat.DEFAULT_SOUND)
            NotificationSoundMode.SILENT -> builder.setSilent(true)
        }
        if (NotificationPreferenceManager.getPrivacyMode(context) != NotificationPrivacyMode.FULL) {
            // Lock screen shows the title only; the body waits for unlock.
            builder.setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(
                    NotificationCompat.Builder(context, item.beat.channel)
                        .setSmallIcon(R.drawable.orbitara_logo_white)
                        .setColor(0xFFC8A96E.toInt())
                        .setContentTitle("Orbitara")
                        .setContentText("Something new for you today")
                        .build()
                )
        }

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        return runCatching {
            nm.notify(id, builder.build())
            NotificationFrequencyController.recordNotificationSent(
                context,
                NotificationTemplate(id = templateId, category = item.beat.category, title = item.title, body = item.body, deepLink = item.link),
            )
            NotificationAnalytics.logSent(templateId, item.beat.category.name, item.link, item.source)
            true
        }.getOrElse { Log.w(TAG, "post failed: ${it.message}"); false }
    }

    private fun msUntilEndOfDay(): Long {
        val zone = ZoneId.systemDefault()
        val end = LocalDate.now(zone).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return (end - System.currentTimeMillis()).coerceAtLeast(60_000L)
    }

    /** Sign-out: every loop alarm and every posted loop notification goes. */
    fun cancelAll(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val today = LocalDate.now()
        for (i in 0 until MAX_ITEMS) {
            alarmIntent(context, i, today, PendingIntent.FLAG_NO_CREATE)?.let { pi -> runCatching { am?.cancel(pi); pi.cancel() } }
        }
        LoopBeat.entries.forEach { runCatching { nm?.cancel(NOTIFICATION_BASE + it.ordinal) } }
    }

    /** Opening the app answers the glance, the win-back and the streak reminder; clear them. */
    fun clearAnswered(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        listOf(LoopBeat.GLANCE, LoopBeat.WIN_BACK, LoopBeat.STREAK).forEach { runCatching { nm.cancel(NOTIFICATION_BASE + it.ordinal) } }
    }

    /** Attribution for a tapped loop notification (called from MainActivity). */
    fun onOpened(context: Context, templateId: String?) {
        val id = templateId ?: return
        if (!id.startsWith(TEMPLATE_PREFIX)) return
        val beatName = id.removePrefix(TEMPLATE_PREFIX).substringBeforeLast('_').uppercase()
        runCatching { LoopBeat.valueOf(beatName) }.getOrNull()?.let { NotificationSignals.recordBeatOpened(context, it) }
    }

    // ── Copy from the backend ────────────────────────────────────────────────

    /**
     * Asks the backend to write today's lines from the reader's facts, and swaps them into
     * the plan for beats that have not fired yet. Any failure leaves the hand-written lines
     * in place; nothing waits on this.
     */
    suspend fun enrich(context: Context) {
        val plan = loadPlan(context) ?: return
        if (plan.date != LocalDate.now() || plan.items.none { !it.fired && it.source == "preset" }) return
        val profile = runCatching { UserManager.loadProfile(context) }.getOrNull() ?: return
        val facts = gatherFacts(context, plan.date)
        val privateMode = facts.privateMode

        val body = JSONObject().apply {
            put("date", plan.date.toString())
            put("timezone", ZoneId.systemDefault().id)
            put("country", java.util.Locale.getDefault().country)
            // Notifications are always English; only Ask answers follow the reader's language.
            put("language", "English")
            facts.firstName?.let { put("name", it) }
            profile.gender.takeIf { it.isNotBlank() }?.let { put("gender", it) }
            facts.sign?.let { put("sign", it) }
            facts.moonSign?.let { put("moonSign", it) }
            put("moonChangesSignToday", facts.moonChangesSignToday)
            put("streak", facts.streak)
            put("daysAway", facts.daysAway)
            facts.person?.let { put("person", it) }
            facts.headline?.let { put("headline", it) }
            // Only questions that are safe to echo on a lock screen ever leave the device here.
            if (!privateMode) {
                val qs = JSONArray()
                NotificationSignals.recentQuestions(context)
                    .filterNot { NotificationSignals.isSensitive(it.text, it.category) }
                    .take(2)
                    .forEach { qs.put(JSONObject().put("text", it.text.take(200)).put("category", it.category)) }
                put("recentQuestions", qs)
                facts.openLoop?.takeIf { !NotificationSignals.isSensitive(it, "") }?.let { put("openLoop", it) }
            }
            fun ev(e: CosmicEventsRepository.CelestialEvent) = JSONObject().put("title", e.title).put("subtitle", e.subtitle).put("impact", e.impact.take(240))
            facts.eventToday?.let { put("eventToday", ev(it)) }
            facts.eventTomorrow?.let { put("eventTomorrow", ev(it)) }
            put("beats", JSONArray().apply {
                plan.items.filter { !it.fired && it.beat !in HandWritten }.forEach { put(JSONObject().put("beat", it.beat.name).put("time", "%02d:%02d".format(it.hour, it.minute))) }
            })
        }

        val response = runCatching { com.orbitara.astrology.data.BackendApiClient.notificationCopy(body) }.getOrNull() ?: return
        val written = runCatching {
            val arr = response.getJSONArray("items")
            List(arr.length()) { arr.getJSONObject(it) }.associate { it.getString("beat") to (it.getString("title") to it.getString("body")) }
        }.getOrNull() ?: return

        val latest = loadPlan(context) ?: return
        if (latest.date != plan.date) return
        val updated = latest.items.map { item ->
            if (item.beat in HandWritten) return@map item
            val (title, text) = written[item.beat.name] ?: return@map item
            if (item.fired || !LoopCopy.acceptable(title, text)) item
            else item.copy(title = title.trim(), body = text.trim(), source = "llm")
        }
        savePlan(context, latest.copy(items = updated))
    }

    // ── Retiring the old schedulers ──────────────────────────────────────────

    /** Cancels the fixed-slot alarms and the triple-fire cosmic event alarms this loop replaces. */
    fun cancelLegacy(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        DailyNotificationManager.SLOTS.forEach { slot ->
            val intent = Intent(context, DailyNotificationReceiver::class.java).apply {
                action = DailyNotificationManager.ACTION_SHOW_SLOT
                putExtra(DailyNotificationManager.EXTRA_NOTIFICATION_TYPE, slot.type)
            }
            PendingIntent.getBroadcast(context, slot.requestCode, intent, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
                ?.let { runCatching { am.cancel(it); it.cancel() } }
        }
        CosmicEventsRepository.allEvents.forEach { event ->
            listOf(
                CosmicEventNotificationScheduler.TIMING_24H to 1000,
                CosmicEventNotificationScheduler.TIMING_1H to 2000,
                CosmicEventNotificationScheduler.TIMING_NOW to 3000,
            ).forEach { (timing, offset) ->
                val intent = Intent(context, CosmicEventReceiver::class.java).apply {
                    action = CosmicEventNotificationScheduler.ACTION_CELESTIAL_EVENT
                    putExtra(CosmicEventNotificationScheduler.EXTRA_EVENT_ID, event.id)
                    putExtra(CosmicEventNotificationScheduler.EXTRA_TIMING, timing)
                }
                PendingIntent.getBroadcast(context, event.id.hashCode() + offset, intent, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
                    ?.let { runCatching { am.cancel(it); it.cancel() } }
            }
        }
    }
}
