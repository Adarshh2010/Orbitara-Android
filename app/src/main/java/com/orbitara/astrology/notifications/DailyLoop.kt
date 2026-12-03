package com.orbitara.astrology.notifications

import com.orbitara.astrology.data.notYetAsked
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
import com.orbitara.astrology.data.DailyReadingSelection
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
) {
    GLANCE(NotificationCategory.HOROSCOPE, NotificationChannels.CHANNEL_DAILY),
    CARD(NotificationCategory.TAROT, NotificationChannels.CHANNEL_REMINDERS),
    SKY(NotificationCategory.CELESTIAL, NotificationChannels.CHANNEL_CELESTIAL),
    PERSON(NotificationCategory.RELATIONSHIP, NotificationChannels.CHANNEL_RELATIONSHIPS),
    ASK_THREAD(NotificationCategory.ASK, NotificationChannels.CHANNEL_DAILY),
    STREAK(NotificationCategory.STREAK, NotificationChannels.CHANNEL_REMINDERS),
    JOURNAL(NotificationCategory.DISCOVERY, NotificationChannels.CHANNEL_REMINDERS),
    WEEK_AHEAD(NotificationCategory.WEEKLY, NotificationChannels.CHANNEL_DAILY),
    WIN_BACK(NotificationCategory.REENGAGEMENT, NotificationChannels.CHANNEL_DAILY),
    /** A real-life question; the tap opens Ask and sends it. */
    ASK_HOOK(NotificationCategory.ASK, NotificationChannels.CHANNEL_DAILY),
    /** Compatibility: opens the matcher, which is free to run. */
    MATCH(NotificationCategory.RELATIONSHIP, NotificationChannels.CHANNEL_RELATIONSHIPS),
    /** Today's colour and number, and the planet behind them. */
    LUCKY(NotificationCategory.HOROSCOPE, NotificationChannels.CHANNEL_DAILY),
    /** The one small thing Today suggests, in full on the lock screen. */
    PRACTICE(NotificationCategory.DISCOVERY, NotificationChannels.CHANNEL_REMINDERS),
    /** One real-life moment from the reader's own Sun, Moon or Rising; opens that page. */
    SELF(NotificationCategory.NATAL, NotificationChannels.CHANNEL_DAILY),
    /** Only on a genuinely tense sky (Moon or Mars against Saturn or Mars). */
    TENSE(NotificationCategory.CELESTIAL, NotificationChannels.CHANNEL_CELESTIAL),
    /** The day's long read: the weekday's planet, or the reader's sign on Sunday. */
    READ(NotificationCategory.DISCOVERY, NotificationChannels.CHANNEL_DAILY),
    /** One thing they may recognise, from a planet's house today; the tap opens Ask with why. */
    NOTICE(NotificationCategory.NATAL, NotificationChannels.CHANNEL_DAILY),
}

/**
 * The daily notification loop.
 *
 * ## The shape of a day
 *
 * Two notifications a day, three at most, and never two before noon:
 *
 * | When | Beat | Why it works |
 * |---|---|---|
 * | Just before they usually open the app | **Glance**: today's headline | Habit anchor. Same time, same place, every day. |
 * | Early evening | One personal note: their unfinished question, their person, a real sky event, the week ahead on Sunday, or whatever this reader opens most | Personal relevance, and a little variety so it never goes invisible. |
 * | After lunch or 9pm, some days | A third, only with a real reason: a second personal note, or a journal line for someone who writes or has a streak to keep | Earned, never filler. |
 *
 * A reader who has been away for days gets one honest **Win-back** a day instead of the
 * full loop, and after two weeks, one every other day. Spamming a lapsed user is how an
 * app gets its notifications disabled for good. Every source counts toward the day's cap.
 *
 * ## What it learns
 *
 * From [NotificationSignals]: the hour each person actually opens the app (morning and
 * evening beats move to just before it), how many days they have been away, and which beats
 * each person opens: a Thompson-sampling bandit chooses the evening note, so a reader who
 * always taps the card sees more cards, while everything still gets an occasional turn.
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
    /** Raised when the day's shape changes, so a plan saved by an older version is redone. */
    private const val KEY_SHAPE = "plan_shape"
    private const val SHAPE = 3

    const val ACTION_LOOP = "com.orbitara.astrology.action.LOOP_BEAT"
    const val EXTRA_INDEX = "loop_index"
    const val EXTRA_DATE = "loop_date"
    const val TEMPLATE_PREFIX = "loop_"

    private const val REQUEST_BASE = 8900
    private const val NOTIFICATION_BASE = 3100
    private const val MAX_ITEMS = 8
    /** Two or three a day at most, whatever the setting; see [budget]. */
    const val MAX_PER_DAY = 3
    private const val MIN_SPACING_MS = 90 * 60 * 1000L

    /** Beats whose words are tied to what the tap does; the server never rewrites them. */
    private val HandWritten = setOf(
        LoopBeat.ASK_HOOK, LoopBeat.ASK_THREAD, LoopBeat.MATCH, LoopBeat.JOURNAL,
        // Built from the reader's own facts; a rewrite could drop the fact that is the hook.
        LoopBeat.LUCKY, LoopBeat.PRACTICE, LoopBeat.SELF, LoopBeat.TENSE, LoopBeat.READ, LoopBeat.NOTICE,
    )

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

    data class Plan(val date: LocalDate, val items: List<Item>, val askOwner: String? = null, val askConsent: Long? = null)

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ── Planning ─────────────────────────────────────────────────────────────

    /**
     * Makes sure today has a plan and its alarms are set. Cheap and idempotent: called on
     * launch, on every foreground, at midnight and after boot.
     */
    fun ensurePlanned(context: Context, force: Boolean = false) {
        val today = LocalDate.now()
        val existing = loadPlan(context)
        val current = existing?.takeIf { it.date == today && prefs(context).getInt(KEY_SHAPE, 0) == SHAPE }
        val plan = if (!force && current != null) current else {
            val owner = com.orbitara.astrology.data.AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous }?.uid
            val consent = owner?.let { NotificationPreferenceManager.askConsent(context) }
            val fresh = buildPlan(context, today).copy(askOwner = owner.takeIf { consent != null }, askConsent = consent)
            // Replanning mid-day (a new app version, a changed setting) never repeats a slot that has passed.
            val now = LocalTime.now()
            val passed = if (existing?.date == today) fresh.copy(items = fresh.items.map { if (LocalTime.of(it.hour, it.minute).isAfter(now)) it else it.copy(fired = true) }) else fresh
            passed.also { savePlan(context, it); prefs(context).edit().putInt(KEY_SHAPE, SHAPE).apply() }
        }
        schedule(context, plan)
    }

    fun loadPlan(context: Context): Plan? = runCatching {
        val o = JSONObject(prefs(context).getString(KEY_PLAN, null) ?: return null)
        val arr = o.getJSONArray("items")
        Plan(LocalDate.parse(o.getString("date")), List(arr.length()) { arr.getJSONObject(it) }.mapNotNull(Item::from),
            o.optString("askOwner").takeIf { it.isNotBlank() }, o.optLong("askConsent", -1).takeIf { it >= 0 })
    }.getOrNull()

    private fun savePlan(context: Context, plan: Plan) {
        val arr = JSONArray().apply { plan.items.forEach { put(it.toJson()) } }
        val json = JSONObject().put("date", plan.date.toString()).put("items", arr)
        plan.askOwner?.let { json.put("askOwner", it) }
        plan.askConsent?.let { json.put("askConsent", it) }
        prefs(context).edit().putString(KEY_PLAN, json.toString()).apply()
    }

    /**
     * How many notifications today may carry: two or three, never more, and the third only on a
     * day with a real reason for it (see [buildPlan]). The reader's own setting can lower it.
     * Someone away for days gets one honest note; after two weeks, one every other day, since a
     * lapsed reader who is flooded turns notifications off for good.
     */
    fun budget(context: Context, date: LocalDate = LocalDate.now()): Int {
        val cap = dailyCap(context)
        if (cap == 0) return 0
        val away = NotificationSignals.daysSinceLastOpen(context)
        if (away >= 14) return if (date.dayOfYear % 2 == 0) 1 else 0
        if (away >= 3) return 1
        return cap
    }

    /** The most Orbitara sends in a day, every source counted, by the reader's setting. */
    fun dailyCap(context: Context): Int = when (NotificationPreferenceManager.getFrequencyMode(context)) {
        NotificationFrequencyMode.OFF -> 0
        NotificationFrequencyMode.MINIMAL -> 1
        NotificationFrequencyMode.PERSONALIZED_ONLY -> 2
        NotificationFrequencyMode.ALL -> MAX_PER_DAY
    }

    /**
     * The day's shape: today's reading in the morning, one note about this reader in the
     * evening, and a third only when something real is waiting for them: their unfinished
     * question, a genuine event in the sky, their person, or the journal they actually keep.
     * Usual times keep the later notes after noon. Explicit choices can use any local time.
     */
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
            LoopBeat.WEEK_AHEAD -> LoopCopy.isWeekAheadDay(date)
            LoopBeat.SKY -> facts.eventToday != null || facts.eventTomorrow != null
            LoopBeat.TENSE -> facts.tension != null
            LoopBeat.PERSON -> facts.person != null
            LoopBeat.ASK_THREAD -> facts.openLoop != null || facts.recentQuestion != null || facts.memory != null
            else -> true
        } && NotificationPreferenceManager.isCategoryEnabled(context, beat.category) && LoopCopy.lines(beat, facts).isNotEmpty()

        // Why this beat is about this reader today. Zero means it is merely pleasant.
        fun reason(beat: LoopBeat): Double = when (beat) {
            LoopBeat.WEEK_AHEAD -> 2.0
            LoopBeat.SKY -> if (facts.eventToday != null) 1.2 else 0.0
            LoopBeat.ASK_THREAD -> when {
                // The evening before, or just after, is the one day this note can't wait.
                facts.memory?.phase?.let { it != com.orbitara.astrology.data.AskMemoryManager.Phase.UNDATED } == true -> 1.6
                facts.openLoop != null || facts.memory != null -> 1.0
                else -> 0.0
            }
            LoopBeat.TENSE -> 0.8
            LoopBeat.PERSON -> 0.5
            LoopBeat.NOTICE -> 0.4
            else -> 0.0
        }

        val used = mutableSetOf<LoopBeat>()
        // The bandit learns which beats this reader opens; a real reason outranks it, and
        // yesterday's beat steps back a little so the evenings vary.
        fun pick(pool: List<LoopBeat>): LoopBeat? = pool
            .filter { it !in used && available(it) }
            .maxByOrNull { NotificationSignals.sampleBeat(context, it, rng) + reason(it) - if (it.name in yesterday) 0.2 else 0.0 }
            ?.also { used += it }

        val times = slotTimes(context, rng)
        val chosen = mutableListOf<Pair<LoopBeat, LocalTime>>()
        fun add(beat: LoopBeat?, time: LocalTime) {
            if (beat != null && chosen.size < budget &&
                chosen.none { (_, planned) -> kotlin.math.abs(planned.toSecondOfDay() - time.toSecondOfDay()) < 90 * 60 }) {
                chosen += beat to time
                used += beat
            }
        }

        // 1. Morning: today's reading, waiting when they wake.
        val morning = if (facts.daysAway >= 3) LoopBeat.WIN_BACK else LoopBeat.GLANCE
        if (available(morning)) add(morning, times.morning)
        // 2. Evening: the one note most about this reader today.
        add(pick(EveningPool), times.evening)
        // 3. Only with a real reason: what remains of the personal beats, in the afternoon;
        //    else the 9pm journal line for someone who writes, or whose streak it can keep.
        val third = pick(EveningPool.filter { reason(it) > 0.0 && it != LoopBeat.NOTICE })
        if (third != null) add(third, if (third == LoopBeat.TENSE) times.afternoon else times.midday)
        else {
            val enabledStreak = facts.streak.takeIf {
                NotificationPreferenceManager.isCategoryEnabled(context, NotificationCategory.STREAK)
            } ?: 0
            if (keepsJournal(context, enabledStreak) && available(LoopBeat.JOURNAL)) add(LoopBeat.JOURNAL, times.night)
        }

        val items = chosen.sortedBy { it.second }.map { (beat, time) ->
            val line = chooseLine(context, beat, facts)
            val link = line.ask?.let { "orbitara://ask?prefill=" + Uri.encode(it) } ?: linkFor(beat, facts)
            Item(beat, time.hour, time.minute, line.title, line.body, link, "preset")
        }
        prefs(context).edit().putString(KEY_YESTERDAY_BEATS, items.joinToString(",") { it.beat.name }).apply()
        return Plan(date, items)
    }

    /** The evening's candidates: every one is about the reader, their question, person or sky. */
    private val EveningPool = listOf(
        LoopBeat.WEEK_AHEAD, LoopBeat.ASK_THREAD, LoopBeat.SKY, LoopBeat.TENSE, LoopBeat.PERSON,
        LoopBeat.NOTICE, LoopBeat.SELF, LoopBeat.ASK_HOOK, LoopBeat.MATCH, LoopBeat.CARD, LoopBeat.READ,
    )

    /** Someone who wrote in the last week, or has a streak worth keeping tonight. */
    private fun keepsJournal(context: Context, streak: Int): Boolean {
        if (streak >= 3) return true
        val weekAgo = LocalDateTime.now().minusDays(7)
        return runCatching { com.orbitara.astrology.data.JournalManager.getEntries(context).any { it.date.isAfter(weekAgo) } }.getOrDefault(false)
    }

    private data class SlotTimes(val morning: LocalTime, val midday: LocalTime, val afternoon: LocalTime, val evening: LocalTime, val night: LocalTime)

    /**
     * Times for today. The morning and evening beats land a little before the hour this reader
     * usually opens the app, so the notification becomes the reminder of a habit they already
     * have. A few minutes of seeded jitter keeps them from arriving on the dot, which is what
     * scheduled marketing does.
     */
    private fun slotTimes(context: Context, rng: java.util.Random): SlotTimes {
        fun jitter(base: LocalTime, spread: Int) = base.plusMinutes((rng.nextInt(spread * 2 + 1) - spread).toLong())
        val prefMorning = LocalTime.of(NotificationPreferenceManager.getMorningHour(context), NotificationPreferenceManager.getMorningMinute(context))
        val learnedMorning = NotificationSignals.typicalOpenHour(context, 6..11)?.let { LocalTime.of(it, 0).minusMinutes(20) }
        // 7am by default, so it is waiting when they wake; earlier only for early risers, and
        // never before quiet hours end (6:45 by default), jitter included.
        val morning = (learnedMorning?.let { minOf(it, LocalTime.of(7, 0)) } ?: LocalTime.of(7, 0))
            .coerceIn(LocalTime.of(6, 55), LocalTime.of(10, 45))
        val prefEvening = LocalTime.of(NotificationPreferenceManager.getEveningHour(context), NotificationPreferenceManager.getEveningMinute(context))
        val learnedEvening = NotificationSignals.typicalOpenHour(context, 17..21)?.let { LocalTime.of(it, 0).minusMinutes(15) }
        val evening = (learnedEvening ?: LocalTime.of(19, 0))
            // Ends by 19:20 so a 9pm journal line stays more than 90 minutes after it.
            .coerceIn(LocalTime.of(18, 45), LocalTime.of(19, 20))
        return SlotTimes(
            morning = jitter(morning, 4).let { if (NotificationPreferenceManager.hasMorningTime(context)) prefMorning else it },
            // The third, when there is one, waits until after lunch: never a second ping before noon.
            midday = jitter(LocalTime.of(13, 30), 8),
            // A tense sky is read for 3pm, so it arrives just before.
            afternoon = jitter(LocalTime.of(14, 50), 6),
            evening = jitter(evening, 8).let { if (NotificationPreferenceManager.hasEveningTime(context)) prefEvening else it },
            // The journal line lands at 9pm, within its first five minutes.
            night = LocalTime.of(21, 0).plusMinutes(rng.nextInt(5).toLong()),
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
        // A dated memory line (tomorrow's event, or how it went) always wins its day: rotating
        // past it would miss the one evening it matters.
        if (beat == LoopBeat.ASK_THREAD && !facts.privateMode &&
            facts.memory?.phase?.let { it != com.orbitara.astrology.data.AskMemoryManager.Phase.UNDATED } == true) {
            return lines.first()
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
            LoopBeat.ASK_HOOK, LoopBeat.NOTICE -> "orbitara://ask"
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
        // Colour, number and the to-do come from the Sun reading, the same ones Today shows.
        val picks = profile?.let { DailyReadingSelection.picksSign(context, it) }?.name?.let { picksSign ->
            if (picksSign == sign) reading
            else runCatching { DailyHoroscopeRepository.cached(context, picksSign, DailyHoroscopeRepository.dateKeyOf(date)) }.getOrNull()
                ?.takeUnless { it.isGeneralGuidance }
        } ?: reading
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
            hasTodo = !picks?.todo.isNullOrBlank(),
            recentQuestion = NotificationSignals.recentQuestions(context).firstOrNull(),
            openLoop = NotificationSignals.openLoop(context),
            eventToday = events.firstOrNull { it.date == date },
            eventTomorrow = events.firstOrNull { it.date == date.plusDays(1) },
            daysAway = NotificationSignals.daysSinceLastOpen(context),
            privateMode = NotificationPreferenceManager.getPrivacyMode(context) != NotificationPrivacyMode.FULL,
            curiosity = curiosityFor(profile?.coreFocus.orEmpty(), date),
            luckyColor = picks?.luckyColor?.takeIf { it.isNotBlank() },
            luckyNumber = picks?.luckyNumber?.takeIf { it in 1..9 },
            practice = runCatching { com.orbitara.astrology.data.DailyPractice.forToday(context, date) }.getOrNull(),
            bigSun = big?.sun,
            bigMoon = big?.moon,
            bigRising = big?.rising,
            tension = tensionOn(date),
            memory = runCatching { com.orbitara.astrology.data.AskMemoryManager.nudge(context, date) }.getOrNull(),
            notice = profile?.let { com.orbitara.astrology.data.YourSkyToday.rising(context, it) }
                ?.let { com.orbitara.astrology.data.YourSkyToday.notice(it, date) },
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
        val pool = bank.questions(topic, personName = null).notYetAsked()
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

        val currentAskOwner = com.orbitara.astrology.data.AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous }?.uid
        val canUseQuestion = plan.askOwner != null && plan.askOwner == currentAskOwner && plan.askConsent != null &&
            plan.askConsent == NotificationPreferenceManager.askConsent(context)
        var skip = if ((planned.beat == LoopBeat.ASK_THREAD || planned.beat == LoopBeat.ASK_HOOK) && !canUseQuestion) {
            "Ask consent changed"
        } else skipReason(context, planned)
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
            val atRisk = NotificationPreferenceManager.isCategoryEnabled(context, NotificationCategory.STREAK) &&
                streak.currentStreak >= 2 && !streak.isAppOpenedToday && !NotificationSignals.openedToday(context)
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

        if (post(context, final, plan.takeIf { canUseQuestion })) {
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
        // Every source counts: a campaign or a partner note earlier today uses up a place.
        if (NotificationFrequencyController.getDailySentCount(context) >= dailyCap(context)) return "daily cap"
        val lastSent = prefs(context).getLong(KEY_LAST_SENT, 0L)
        // The journal keeps its 9pm place unless something went out in the last 45 minutes.
        val spacing = if (item.beat == LoopBeat.JOURNAL) MIN_SPACING_MS / 2 else MIN_SPACING_MS
        if (System.currentTimeMillis() - lastSent < spacing) return "spacing"
        return when (item.beat) {
            LoopBeat.GLANCE, LoopBeat.WIN_BACK -> if (NotificationSignals.openedToday(context)) "already opened today" else null
            LoopBeat.STREAK -> if (StreakManager.peekStreak(context).isAppOpenedToday || NotificationSignals.openedToday(context)) "streak safe" else null
            // Writing a line is its own ritual, so a visit earlier in the evening does not cancel
            // it; but with no streak at stake and no recent entry, tonight stays quiet.
            LoopBeat.JOURNAL -> {
                val streak = StreakManager.peekStreak(context)
                val atRisk = NotificationPreferenceManager.isCategoryEnabled(context, NotificationCategory.STREAK) &&
                    streak.currentStreak >= 2 && !streak.isAppOpenedToday && !NotificationSignals.openedToday(context)
                if (atRisk || keepsJournal(context, streak = 0)) null else "nothing to keep"
            }
            else -> if (NotificationSignals.minutesSinceLastOpen(context) < 60) "opened recently" else null
        }
    }

    private fun markFired(context: Context, plan: Plan, index: Int) {
        val items = plan.items.mapIndexed { i, it -> if (i == index) it.copy(fired = true) else it }
        savePlan(context, plan.copy(items = items))
    }

    @SuppressLint("MissingPermission")
    private fun post(context: Context, item: Item, askPlan: Plan?): Boolean {
        NotificationChannels.createAllChannels(context)
        val id = NOTIFICATION_BASE + item.beat.ordinal
        val templateId = TEMPLATE_PREFIX + item.beat.name.lowercase() + "_" + item.source

        val open = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            val target = Uri.parse(item.link)
            val question = target.getQueryParameter("prefill")
            data = if (question == null) target else Uri.parse("orbitara://ask")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("notification_template_id", templateId)
            putExtra("notification_category", item.beat.category.name)
            putExtra("source_slot", TEMPLATE_PREFIX + item.beat.name.lowercase())
            if (askPlan != null && question != null) {
                NotificationDraftGate.attach(context, this, question, if (item.beat == LoopBeat.PERSON) "Love" else "Growth",
                    expectedOwner = askPlan.askOwner, expectedConsent = askPlan.askConsent)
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

    fun clearAskReminders(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        listOf(LoopBeat.ASK_HOOK, LoopBeat.ASK_THREAD).forEach { manager.cancel(NOTIFICATION_BASE + it.ordinal) }
    }

    fun clearStreakReminder(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        manager.cancel(NOTIFICATION_BASE + LoopBeat.STREAK.ordinal)
        manager.cancel(NOTIFICATION_BASE + LoopBeat.JOURNAL.ordinal)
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
        val epoch = com.orbitara.astrology.data.AccountScopedData.epoch.intValue
        val plan = loadPlan(context) ?: return
        if (plan.date != LocalDate.now() || plan.items.none { !it.fired && it.source == "preset" }) return
        val profile = runCatching { UserManager.loadProfile(context) }.getOrNull() ?: return
        val facts = gatherFacts(context, plan.date)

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
            fun ev(e: CosmicEventsRepository.CelestialEvent) = JSONObject().put("title", e.title).put("subtitle", e.subtitle).put("impact", e.impact.take(240))
            facts.eventToday?.let { put("eventToday", ev(it)) }
            facts.eventTomorrow?.let { put("eventTomorrow", ev(it)) }
            put("beats", JSONArray().apply {
                plan.items.filter { !it.fired && it.beat !in HandWritten }.forEach { put(JSONObject().put("beat", it.beat.name).put("time", "%02d:%02d".format(it.hour, it.minute))) }
            })
        }

        if (epoch != com.orbitara.astrology.data.AccountScopedData.epoch.intValue || loadPlan(context) != plan) return
        val response = runCatching { com.orbitara.astrology.data.BackendApiClient.notificationCopy(body) }.getOrNull() ?: return
        val written = runCatching {
            val arr = response.getJSONArray("items")
            List(arr.length()) { arr.getJSONObject(it) }.associate { it.getString("beat") to (it.getString("title") to it.getString("body")) }
        }.getOrNull() ?: return

        val latest = loadPlan(context) ?: return
        if (epoch != com.orbitara.astrology.data.AccountScopedData.epoch.intValue || latest != plan) return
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
