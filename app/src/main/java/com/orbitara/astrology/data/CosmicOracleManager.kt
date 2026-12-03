package com.orbitara.astrology.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.graphics.Bitmap
import com.orbitara.astrology.data.reports.ReportArchive
import com.orbitara.astrology.data.reports.ReportWriting
import kotlinx.coroutines.CancellationException

object CosmicOracleManager {

    /**
     * Where one chat bubble ends and the next begins.
     *
     * Deliberately not a horizontal rule. Every prompt in this app forbids markdown, and
     * a model told "no markdown" will quietly drop a `---` line it reads as exactly that.
     * A bracketed token is outside prose, outside markdown, and outside anything an
     * astrologer would ever write, so it survives the instruction it sits next to.
     * [AskViewModel] splits on it and never shows it.
     */
    const val MESSAGE_BREAK = "[[NEXT]]"
    const val MESSAGE_BREAK_META = "[[ORBITARA_META]]"

    internal data class AskContextSnapshot(val chartContext: String, val language: String?)

    internal suspend fun prepareAskContext(
        profile: UserProfile,
        context: android.content.Context?,
        category: String,
    ): AskContextSnapshot = AskContextSnapshot(
        buildAskProfileContext(profile, context, category),
        context?.let { UserManager.getSelectedLanguage(it) },
    )

    internal suspend fun generateAskResponse(
        prompt: String,
        userProfile: UserProfile,
        category: String,
        deepAnalysis: Boolean,
        fallbackResponse: String,
        context: android.content.Context? = null,
        metered: Boolean = true,
        requestId: String = java.util.UUID.randomUUID().toString(),
        history: List<Pair<String, String>> = emptyList(),
        preparedContext: AskContextSnapshot? = null,
        expectedAccountEpoch: Int? = null,
        expectedAccountUid: String? = null,
        shouldSend: (() -> Boolean)? = null,
    ): String {
        val prepared = preparedContext ?: prepareAskContext(userProfile, context, category)
        // deepAnalysis reaches the transport: it selects the model tier and the answer
        // depth the backend generates. It is NOT the same thing as holding a subscription
        // — see SubscriptionManager.isDeepAnalysisActive. A subscriber with the switch off
        // deliberately gets the cheap, short path, which is most of the point of it.
        val reportSummary = if (metered && context != null) savedReportContext(context, expectedAccountUid, prompt) else ""
        val answer = requestAskAnswer(
            prompt,
            fallbackResponse,
            systemOverride = listOf(prepared.chartContext, reportSummary)
                .filter(String::isNotEmpty)
                .joinToString("\n\n"),
            category = category,
            deepAnalysis = deepAnalysis,
            metered = metered,
            requestId = requestId,
            history = history,
            answerLanguage = prepared.language,
            expectedAccountEpoch = expectedAccountEpoch,
            expectedAccountUid = expectedAccountUid,
            shouldSend = shouldSend,
        )
        // A canned identity or assistant reply ("Orbitara is a digital astrology service...",
        // "How can I assist you?") is a failed call, never an answer. The backend already
        // retries the next provider on these; this guards an older backend. Throwing lands
        // the chat on its calm error notice with Retry instead of showing the canned text.
        if (AstrologerPersona.isCannedAnswer(answer)) {
            AnalyticsManager.logBreadcrumb("ask: canned answer rejected in '$category'")
            throw IllegalStateException("canned answer rejected")
        }
        return answer
    }

    /**
     * One day's reading for one sign.
     *
     * Produced by [DailyHoroscopeRepository], not by this object — the reading is now
     * generated once per sign per day on the server and shared, so there is nothing per-user
     * left to prompt for. The type stays here because [PreGeneratedContent], [UserManager]
     * and the home widget all name it, and moving it would be churn without a behaviour
     * change.
     *
     * Everything after [careerScore] is defaulted so a reading cached by an older build still
     * deserialises. [loveScore]/[mindScore]/[careerScore] are kept as their own fields rather
     * than folded into [categoryScores] because the home rings and the widget read them
     * directly, and a map lookup that can miss is a worse contract for a value that must
     * always render.
     */
    @kotlinx.serialization.Serializable
    data class DailyHoroscopeResult(
        val text: String,
        val loveScore: Float,
        val mindScore: Float,
        val careerScore: Float,
        /**
         * The full set of life-area bars, 0..1, keyed by the category names the server uses
         * (physique, status, finances, relationship, career, travel, family, friends, health,
         * mind). Empty when the sky could not be read, in which case nothing should be drawn
         * rather than a row of neutral 50% bars that look like a measurement.
         */
        val categoryScores: Map<String, Float> = emptyMap(),
        /**
         * The one planet or house behind today's reading, in plain words. Second card.
         *
         * Blank when the model returned only [text], which is a degraded but complete reading —
         * the UI renders however many cards it was given rather than showing an empty box.
         */
        val why: String = "",
        /** One thing to actually do today, starting with a verb. Third card. */
        val todo: String = "",
        val mood: String = "",
        val luckyColor: String = "",
        val luckyNumber: Int = 0,
        val focus: String = "",
        /**
         * True when [text] is the pre-written reading for this sign rather than one generated
         * for today's sky.
         *
         * ## Why this field had to exist
         *
         * `DailyHoroscopeRepository.offline` documents its own output as "canned text for the
         * sign, but real scores", and its KDoc states the text is "genuinely pre-written and
         * labelled as such by the source note under it". There was no source note. Nothing on
         * this object distinguished a server-generated reading from
         * `PreGeneratedContent.dailyHoroscope`, and nothing on Home rendered a difference, so the
         * pre-written sign text appeared under "TODAY'S READING" in the same typography, with the
         * same share button, as a reading actually built for the day.
         *
         * That is a milder version of the fabricated-planetary-position bug — the text is general
         * astrology rather than invented astronomy, which the brief permits *provided it is
         * labelled*. This field is what makes labelling possible; `HomeScreen` reads it to place
         * the note the repository always claimed was there.
         *
         * Defaults to false so anything arriving from the backend is treated as real, which is
         * correct: only [PreGeneratedContent] sets it.
         */
        val isGeneralGuidance: Boolean = false,
        /**
         * A bold, direct 1-2 sentence headline for the daily reading hero view.
         * In Orbitara's warm voice — not fortune-telling, but the kind of thing a close
         * friend would say when they see how your day is going.
         *
         * Blank when the reading was generated before this field existed (backward compat).
         * The UI falls back to using the first sentence of [text] as the headline.
         */
        val headline: String = "",
        /**
         * Today's Embrace items — specific, warm, poetic suggestions of what to lean into.
         * Hand-curated pool, matched to today's transit energy by the backend.
         * E.g. ["The person in line behind you", "A longer walk home tonight", "Saying it badly"]
         */
        val embrace: List<String> = emptyList(),
        /**
         * Today's Release items — gentle nudges to let go, matched to Embrace.
         * E.g. ["Scrolling their page at 2am", "The shortcut", "Rehearsing it perfectly"]
         */
        val release: List<String> = emptyList(),
        /** Best two-hour window today, e.g. "4–6 PM". Shared by every reader of the sign. */
        val bestTime: String = "",
    )

    /**
     * The one place a model response is checked against the persona before a user sees it.
     *
     * ## Why this exists at all
     *
     * `AstrologerPersona.VOICE_VIOLATIONS` and `hasVoiceViolation` were written to catch the
     * voice slipping, and until now nothing called either of them. The list documented an
     * enforcement mechanism the app did not have — the prompt asked the model not to say
     * "as an AI" or sound like a chatbot, and if it said it anyway, the words went to the
     * screen unexamined. A prompt rule is a request; this is the check.
     *
     * ## Why here and not at each call site
     *
     * Same argument as the exception boundary this sits inside. Every reading in the app —
     * chat, daily horoscope, tarot, transit copy, compatibility — funnels through this one
     * function, and a check installed per-caller would be forgotten by the thirteenth caller.
     *
     * ## Why it repairs the noun but only reports the rest
     *
     * "oracle" is substitutable: swapping one noun for another cannot change what a sentence
     * claims, so [AstrologerPersona.repairBannedNouns] fixes it silently and the user never
     * sees the slip. The "as an AI" family is not substitutable — excising a mid-clause phrase
     * risks ungrammatical output in a reading someone paid for, which is a worse failure than
     * the one being prevented. Those are recorded and left intact, so the residual rate becomes
     * a number in Crashlytics instead of an anecdote. If it turns out to be non-trivial, the
     * fix is a better prompt or a regeneration, and both need this data first.
     *
     * Non-fatal by construction: a voice slip must never cost the user their answer.
     */
    private fun enforceVoice(answer: String, category: String): String {
        val repaired = AstrologerPersona.repairBannedNouns(answer)
        if (repaired != answer) {
            AnalyticsManager.logBreadcrumb("voice: repaired banned noun in '$category'")
        }
        if (AstrologerPersona.hasVoiceViolation(repaired)) {
            // The phrase itself, not the reading. Sending the answer would put a user's
            // personal chart question into a crash report.
            val slip = AstrologerPersona.VOICE_VIOLATIONS
                .firstOrNull { repaired.lowercase().contains(it) }
                ?: "unknown"
            AnalyticsManager.logBreadcrumb("voice violation '$slip' in '$category'")
        }
        return repaired
    }

    private suspend fun requestAskAnswer(
        prompt: String,
        fallbackResponse: String,
        systemOverride: String? = null,
        category: String = "",
        deepAnalysis: Boolean = false,
        metered: Boolean = false,
        requestId: String = java.util.UUID.randomUUID().toString(),
        history: List<Pair<String, String>> = emptyList(),
        answerLanguage: String? = null,
        expectedAccountEpoch: Int? = null,
        expectedAccountUid: String? = null,
        shouldSend: (() -> Boolean)? = null,
    ): String {
        return withContext(Dispatchers.IO) {
            try {
                val answer = BackendApiClient.askCosmos(
                    prompt = prompt,
                    systemOverride = systemOverride,
                    category = category,
                    deepAnalysis = deepAnalysis,
                    metered = metered,
                    requestId = requestId,
                    surfaceErrors = true,
                    history = history,
                    answerLanguage = answerLanguage,
                    expectedAccountEpoch = expectedAccountEpoch,
                    expectedAccountUid = expectedAccountUid,
                    shouldSend = shouldSend,
                )?.takeIf { it.isNotBlank() } ?: fallbackResponse
                enforceVoice(answer, category)
            } catch (e: PremiumRequiredException) {
                AnalyticsManager.logBreadcrumb("askCosmos 403: premium required for '$category'")
                throw e
            } catch (e: AskClientRequestException) {
                if (e.statusCode == 402) {
                    AnalyticsManager.logBreadcrumb("askCosmos 402: out of questions for '$category'")
                } else {
                    AnalyticsManager.recordException(e, "askCosmos '$category' HTTP ${e.statusCode}")
                }
                throw e
            } catch (e: Exception) {
                AnalyticsManager.recordException(e, "askCosmos '$category'")
                throw e
            }
        }
    }

    private suspend fun savedReportContext(
        context: android.content.Context,
        expectedOwner: String?,
        question: String,
    ): String = withContext(Dispatchers.IO) {
        val session = ReportWriting.session() ?: return@withContext ""
        if (expectedOwner != null && session.owner != expectedOwner) return@withContext ""
        try {
            ReportArchive.askContext(context, session, question)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            ""
        }
    }

    private suspend fun buildAskProfileContext(
        userProfile: UserProfile,
        context: android.content.Context? = null,
        category: String = "Astrology",
    ): String {
        // Exact age from the full birth date when it is known, so a reader born in December is
        // not a year older in the prompt for most of the year.
        val ageYears: Int? = try {
            val by = userProfile.birthYear.trim().toIntOrNull()
            if (by == null) null else {
                val today = java.time.LocalDate.now()
                val birth = runCatching {
                    java.time.LocalDate.of(by, userProfile.birthMonth, userProfile.birthDay)
                }.getOrNull()
                val a = if (birth != null) java.time.Period.between(birth, today).years else today.year - by
                a.takeIf { it in 1..120 }
            }
        } catch (e: Exception) { null }
        val ageStr = ageYears?.let { "($it years old)" } ?: ""

        // Locale.US pins the digits. This date of birth is written into the prompt the
        // model reads, not onto the screen: on an ar-EG or ne-NP device the default
        // locale renders "%02d" in Arabic-Indic or Devanagari numerals, and the model
        // would be asked to read a birth date it cannot reliably parse.
        val dobFormatted = if (userProfile.birthDay > 0 && userProfile.birthMonth > 0 && userProfile.birthYear.isNotBlank()) {
            val d = String.format(java.util.Locale.US, "%02d", userProfile.birthDay)
            val m = String.format(java.util.Locale.US, "%02d", userProfile.birthMonth)
            "$d/$m/${userProfile.birthYear}"
        } else if (userProfile.birthDay > 0 && userProfile.birthMonth > 0) {
            val d = String.format(java.util.Locale.US, "%02d", userProfile.birthDay)
            val m = String.format(java.util.Locale.US, "%02d", userProfile.birthMonth)
            "$d/$m"
        } else "Not provided"

        val userName = userProfile.name.ifBlank { "Not provided" }
        val timeStr = if (userProfile.birthTime.isNotBlank()) userProfile.birthTime else "Not specified"
        val placeStr = if (userProfile.birthPlace.isNotBlank()) {
            if (userProfile.latitude != null && userProfile.longitude != null) {
                "${userProfile.birthPlace} (Coordinates: %.4f° lat, %.4f° lon)".format(
                    java.util.Locale.US,
                    userProfile.latitude,
                    userProfile.longitude
                )
            } else {
                userProfile.birthPlace
            }
        } else "Not specified"
        val todayDate = java.time.LocalDate.now().toString()

        val focus = if (userProfile.coreFocus.isNotEmpty()) userProfile.coreFocus else "Not specified"
        val profession = if (userProfile.professionalStatus.isNotEmpty()) userProfile.professionalStatus else "Not specified"
        val genderStr = userProfile.gender.trim().takeIf { it.isNotEmpty() } ?: "Not specified"
        // Where they live now, which can differ from where they were born: money, work and
        // family advice reads differently in Mumbai, London and Dubai.
        val countryStr = context?.let { runCatching { UserManager.countryName(it) }.getOrNull() } ?: "Not known"
        // The profile handed to Ask is usually rebuilt from the navigation key, which does not
        // carry the self-rating, so fall back to the stored value.
        val lifeScore = userProfile.lifeScore.takeIf { it in 0..10 }
            ?: context?.let { UserManager.getLifeScore(it) }?.takeIf { it in 0..10 }
        val lifeScoreStr = lifeScore?.let { "$it/10" }
            ?: "Not given"
        val liveTransits = AstrologyApiClient.getLiveTransitsSummary(userProfile)
        val chartBlock = buildChartAndDashaBlock(userProfile, context)

        // What the reader has told Orbitara in earlier readings, in their own words. This is the
        // honest counterpart to scanning a phone for other apps: the only life facts here are ones
        // the reader themselves put into a reading, kept so an answer can pick up where they left
        // off. Empty, and simply absent, for a new or signed-out reader. See AskMemoryManager.
        val memoryBlock = if (context != null) {
            runCatching { AskMemoryManager.promptBlock(context) }.getOrDefault("")
        } else ""

        // "Your person" (YourPerson), not the compatibility tool's partner: the two are kept
        // separate. With only a date of birth their placements are cast for that day: no rising
        // sign, and a Moon only when it kept one sign all day. When the reader has also added
        // their birth time and place, the chart is cast for that minute, with a rising sign and
        // an exact Moon (the place lookup is cached after the first question).
        val partnerBlock = if (context != null) {
            com.orbitara.astrology.data.partner.YourPerson.load(context)
            val person = com.orbitara.astrology.data.partner.YourPerson.current.value
            val personChart = com.orbitara.astrology.data.partner.YourPerson.fullChartOf(person)
            if (person != null && personChart != null) {
                buildYourPersonBlock(userProfile, person, personChart)
            } else ""
        } else ""

        val profileBlock = """
            Verified User Profile:
            Name: $userName $ageStr
            Gender: $genderStr
            DOB: $dobFormatted | Time: $timeStr | Place: $placeStr
            Category: $category | Goal: $focus | Work status: $profession | Lives in: $countryStr
            Life score (self-rated during onboarding): $lifeScoreStr
            Today: $todayDate | Sky now (Vedic sidereal): $liveTransits
        """.trimIndent()
        return listOf(profileBlock, chartBlock, partnerBlock, memoryBlock)
            .map(String::trim)
            .filter(String::isNotEmpty)
            .joinToString("\n\n")
    }

    /**
     * The "Your person" block for the Ask prompt: their name and date of birth, their Western
     * placements calculated from that date alone, and the strongest contacts between the two
     * charts (both cast from the birth date, as in the compatibility facts). Pure arithmetic,
     * no network.
     */
    private fun buildYourPersonBlock(
        userProfile: UserProfile,
        person: com.orbitara.astrology.data.partner.YourPerson.Person,
        personChart: com.orbitara.astrology.data.reports.WesternChart,
    ): String {
        val dob = String.format(java.util.Locale.US, "%02d/%02d/%04d", person.day, person.month, person.year)
        fun sign(body: String): String = personChart.placements[body]?.sign ?: "unknown"
        val moonLine = personChart.moon?.sign?.let { "Moon $it" }
            ?: "Moon not certain (it changed sign that day; never name their Moon sign)"

        val userChart = userProfile.birthYear.trim().toIntOrNull()
            ?.let { y -> runCatching { java.time.LocalDate.of(y, userProfile.birthMonth, userProfile.birthDay) }.getOrNull() }
            ?.let { d -> runCatching { com.orbitara.astrology.data.reports.WesternCharts.castDate(userProfile.name.trim(), d) }.getOrNull() }
        val contacts = if (userChart == null) emptyList() else runCatching {
            com.orbitara.astrology.data.reports.CompatibilityFactsBuilder
                .build(userChart, personChart, "en")
                .aspects
                .take(6)
        }.getOrDefault(emptyList())

        val timed = personChart.hasBirthTime
        return buildString {
            if (timed) {
                appendLine("Your person (cast for the minute and place they were born):")
                appendLine("Name: ${person.name} | DOB: $dob (DD/MM/YYYY) | Born ${person.birthTime} in ${person.birthPlace}")
                appendLine(
                    "Their Western (tropical) placements: Sun ${sign("Sun")}, $moonLine, " +
                        "Venus ${sign("Venus")}, Mars ${sign("Mars")}, Rising ${personChart.rising?.sign ?: "unknown"}"
                )
                appendLine("Known birth time and place. House overlays unavailable.")
            } else {
                appendLine("Your person (calculated from their date of birth; no birth time):")
                appendLine("Name: ${person.name} | DOB: $dob (DD/MM/YYYY)")
                appendLine(
                    "Their Western (tropical) placements: Sun ${sign("Sun")}, $moonLine, " +
                        "Venus ${sign("Venus")}, Mars ${sign("Mars")}"
                )
                appendLine("Unknown birth time. Rising, houses, house overlays and exact Moon degree unavailable.")
            }
            if (contacts.isNotEmpty()) {
                appendLine("Key contacts between the reader's chart and ${person.name}'s (Western):")
                for (a in contacts) {
                    val tone = when (a.tone) {
                        com.orbitara.astrology.data.reports.Tone.GOOD -> "easy"
                        com.orbitara.astrology.data.reports.Tone.CARE -> "needs care"
                        com.orbitara.astrology.data.reports.Tone.NEUTRAL -> "neutral"
                    }
                    appendLine("- Reader's ${a.userBody} ${a.aspect} ${person.name}'s ${a.partnerBody} (orb ${a.orb}°, ${a.theme}, $tone)")
                }
            }
        }
    }

    /** Read the saved cast once; a birth-date reference needs no network when it is unavailable. */
    private fun buildChartAndDashaBlock(
        userProfile: UserProfile,
        context: android.content.Context?,
    ): String {
        val birthDate = userProfile.birthDateOrNull() ?: return ""
        val saved = context?.let { runCatching { ChartCacheManager.getChart(it, userProfile) }.getOrNull() }
            ?: NatalChartCache.get(userProfile)
        val original = saved ?: birthDateReferenceChart(birthDate) ?: return ""
        val dateOnly = saved == null || userProfile.hasUnknownBirthTime() || original.calculation?.usedNoonReference == true
        val chart = original.forBirthChart(birthDate, birthTimeUnknown = dateOnly)
        if (chart.planets.isEmpty()) return ""

        val timeline = if (dateOnly) null else VimshottariDasha.fromChart(chart, userProfile)
        val dashaLines = VimshottariDasha.promptLines(timeline)
        val dashaAhead = VimshottariDasha.periodsAhead(timeline)

        return buildString {
            append(askNatalChartFacts(chart, birthDate, dateOnly))
            val meanings = YourSkyToday.askFacts(
                userProfile, chart.takeUnless { dateOnly },
                if (dateOnly || !chart.hasReaderHouses()) null else KundaliChartLayout.ascendantRashi(chart),
                java.time.LocalDate.now(),
            )
            if (meanings.isNotBlank()) {
                appendLine()
                append(meanings)
            }
            if (dashaLines.isNotBlank()) {
                appendLine()
                append(dashaLines)
            }
            val windows = transitWindowLines(chart)
            if (windows.isNotBlank()) {
                appendLine()
                append(windows)
            }
            if (dashaAhead.isNotBlank()) {
                appendLine()
                append(dashaAhead)
            }
            val dashaNear = VimshottariDasha.pratyantarAhead(timeline)
            if (dashaNear.isNotBlank()) {
                appendLine()
                append(dashaNear)
            }
            val ahead = slowPlanetsAheadLines(chart)
            if (ahead.isNotBlank()) {
                appendLine()
                append(ahead)
            }
        }
    }

    /**
     * Jupiter's and Saturn's sign changes for the next ten years, with the house each enters
     * (whole-sign from the natal ascendant, as in [transitWindowLines]). Computed by
     * [PlanetaryTransitEngine.ingressesAhead]. Without a birth time there are no houses, so the
     * signs and dates are given alone.
     */
    private fun slowPlanetsAheadLines(chart: NatalChartData): String {
        val ingresses = try {
            PlanetaryTransitEngine.ingressesAhead()
        } catch (e: Exception) {
            return ""
        }
        if (ingresses.isEmpty()) return ""
        val ascendantIndex = chart.getPlanet("Ascendant")
            ?.longitude
            ?.takeIf { it != 0.0 && it.isFinite() }
            ?.let { kotlin.math.floor((((it % 360.0) + 360.0) % 360.0) / 30.0).toInt() }
            ?.coerceIn(0, 11)
        val month = java.time.format.DateTimeFormatter.ofPattern("MMM yyyy", java.util.Locale.US)
        return buildString {
            appendLine("Jupiter and Saturn ahead (computed sign changes, next 10 years):")
            ingresses.forEach { ing ->
                append("${ing.on.format(month)}: ${ing.planet} enters ${ing.rashiName}")
                ascendantIndex?.let { asc -> append(", your ${ordinal(((ing.rashiIndex - asc + 12) % 12) + 1)} house") }
                if (ing.retrograde) append(" (moving backwards, a short return)")
                appendLine()
            }
        }.trimEnd()
    }

    /**
     * Real dated transit windows for the slow planets, relative to this chart's houses.
     *
     * The reason this exists is honesty about specificity. The voice rules ask the reading to
     * commit to a window — "marriage talks go best between August and March" — because a reply
     * that refuses to name a time is worth nothing to the person asking. But the only dated
     * ranges the prompt used to carry were the dasha boundaries. Everything else about transits
     * arrived as a bare current sign, so any month the model named was invented, and an invented
     * month is the single easiest thing for a reader to catch and the fastest way to lose them.
     *
     * These dates come from [PlanetaryTransitEngine.signStays], which finds each ingress by
     * bisecting the actual longitude series. The house is whole-sign from the natal ascendant,
     * the same convention [AstrologyApiClient.toNatalChart] already uses for natal placements,
     * so a transit house here means the same thing as a natal house elsewhere in the prompt.
     *
     * Returns an empty string when the ascendant is unknown — with no ascendant there is no
     * house to transit, and "Saturn is in your 7th" computed from a defaulted Aries rising is a
     * confident statement about the wrong chart. The signs and dates alone are still true, so
     * they are emitted without house numbers in that case.
     */
    private fun transitWindowLines(chart: NatalChartData): String {
        val stays = try {
            PlanetaryTransitEngine.signStays()
        } catch (e: Exception) {
            return ""
        }
        if (stays.isEmpty()) return ""

        // From the ascendant's own longitude, not by matching its sign name. The name is a
        // display string that varies by source ("Kumbha" vs "Aquarius"), while the longitude is
        // the number the sign was derived from in the first place. Zero means the chart was cast
        // without a usable birth time, in which case there is no ascendant and no houses.
        val ascendantIndex = chart.getPlanet("Ascendant")
            ?.longitude
            ?.takeIf { it != 0.0 && it.isFinite() }
            ?.let { kotlin.math.floor((((it % 360.0) + 360.0) % 360.0) / 30.0).toInt() }
            ?.coerceIn(0, 11)

        return buildString {
            appendLine("Transit windows (computed, sidereal Lahiri):")
            stays.forEach { stay ->
                val house = ascendantIndex?.let { asc ->
                    ((stay.rashiIndex - asc + 12) % 12) + 1
                }
                append("${stay.planet} in ${stay.rashiName}")
                if (house != null) append(", your ${ordinal(house)} house")
                if (stay.isRetrograde) append(", currently retrograde")
                stay.enteredOn?.let { append(", since $it") }
                stay.leavesOn?.let {
                    // A retrograde crossing is a dip, not a departure. Stated as such so the
                    // reading cannot tell someone their window shuts in November when the
                    // planet turns round and comes back into the same sign weeks later.
                    if (stay.leavesWhileRetrograde) {
                        append(", briefly dips back out around $it then returns")
                    } else {
                        append(", leaves around $it")
                    }
                }
                appendLine(".")
            }
        }
    }

    /** 1 -> "1st". Used for house numbers in the prompt, so it must read naturally aloud. */
    private fun ordinal(n: Int): String {
        val suffix = when {
            n % 100 in 11..13 -> "th"
            n % 10 == 1 -> "st"
            n % 10 == 2 -> "nd"
            n % 10 == 3 -> "rd"
            else -> "th"
        }
        return "$n$suffix"
    }

    /**
     * Read the palm in [bitmap], or return null if no provider produced a real reading.
     *
     * Null is the important part of this contract. This method used to fall back to a
     * fixed "valid palm" result with randomised 82-98 scores and four paragraphs of
     * generic flattery whenever both vision providers were unreachable. The caller could
     * not tell that apart from a genuine analysis, so an offline user — or any user
     * during a provider outage — was shown an invented reading of their own hand, and
     * the line-by-line text is Pro-gated, so subscribers were paying for it.
     *
     * A missing reading is now visibly a missing reading. Callers must handle null by
     * telling the user the scan could not be completed.
     */
    suspend fun analyzePalmImage(bitmap: Bitmap, userProfile: UserProfile): PalmReadingResult? {
        val age: Int? = runCatching {
            val by = userProfile.birthYear.trim().toInt()
            val birth = java.time.LocalDate.of(by, userProfile.birthMonth, userProfile.birthDay)
            java.time.Period.between(birth, java.time.LocalDate.now()).years
        }.getOrNull()?.takeIf { it in 13..110 }
        return BackendApiClient.analyzePalm(
            bitmap,
            userProfile.name,
            age = age,
            gender = userProfile.gender,
            goal = userProfile.coreFocus,
        )
    }

    suspend fun generateOnboardingHook(userProfile: UserProfile, context: android.content.Context? = null): String {
        val sign = userProfile.zodiacSign?.name ?: "your available chart placements"
        val focus = userProfile.coreFocus.ifBlank { "growth and purpose" }
        return "Start with your chart, then explore what $focus means to you."
    }
}

data class PalmReadingResult(
    val isValidPalm: Boolean = false,
    val healthScore: Int = 0,
    val loveScore: Int = 0,
    val wealthScore: Int = 0,
    val wisdomScore: Int = 0,
    val lifeLine: String,
    val heartLine: String,
    val headLine: String,
    val mounts: String,
    val traces: List<PalmLineTrace> = emptyList(),
    /** Keyed by "life", "heart", "head", "mounts". Missing when the reader returned none. */
    val metrics: Map<String, PalmMetric> = emptyMap(),
)

/** Approximate, photo-specific annotations returned by the vision model. */
@kotlinx.serialization.Serializable
data class PalmLineTrace(val id: String, val points: List<List<Float>>)

/**
 * What the reader saw for one area. [clarity] is how plainly it shows in the photo;
 * [strength] is how strongly its visible traits express the area's traditional theme, and
 * is null when the area was too faint to judge. Neither is ever defaulted on the device.
 */
data class PalmMetric(val clarity: Int, val strength: Int?, val length: String?)
