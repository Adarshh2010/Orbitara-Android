package com.orbitara.astrology.data

import com.google.firebase.firestore.FirebaseFirestore

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.time.LocalDate
import kotlinx.serialization.encodeToString
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

object UserManager {
    private val _profileFlow = MutableStateFlow<UserProfile?>(null)
    val profileFlow = _profileFlow.asStateFlow()
    private const val PREFS_NAME = "cosmic_prefs"
    private const val PREFS_MIRROR_NAME = "cosmic_prefs_mirror"
    private const val KEY_PROFILE_OWNER = "profile_owner"
    private const val KEY_LEGACY_PENDING_PROFILE = "pending_profile_owner"
    private const val KEY_LEGACY_PROFILE_CLOSED = "legacy_profile_migration_closed"
    private const val KEY_NAME = "profile_name"
    private const val KEY_BIRTH_DAY = "profile_birth_day"
    private const val KEY_BIRTH_MONTH = "profile_birth_month"
    private const val KEY_BIRTH_YEAR = "profile_birth_year"
    private const val KEY_BIRTH_TIME = "profile_birth_time"
    private const val KEY_BIRTH_PLACE = "profile_birth_place"
    private const val KEY_GENDER = "profile_gender"
    private const val KEY_AVATAR_ID = "profile_avatar_id"
    private const val KEY_PROF_STATUS = "profile_prof_status"
    private const val KEY_CORE_FOCUS = "profile_core_focus"
    private const val KEY_LATITUDE = "profile_latitude"
    private const val KEY_LONGITUDE = "profile_longitude"
    private const val KEY_LIFE_SCORE = "profile_life_score"

    /**
     * Cached prefs handle.
     *
     * Building a [MasterKey] and calling [EncryptedSharedPreferences.create] each time
     * costs an Android Keystore round-trip plus a file open and crypto init. This object
     * is read on nearly every screen, so rebuilding per call put that cost on the main
     * thread repeatedly during composition. The handle is process-wide and thread-safe,
     * so one instance is correct.
     */
    @Volatile
    private var cachedPrefs: SharedPreferences? = null

    private fun getPrefs(context: Context): SharedPreferences {
        cachedPrefs?.let { return it }
        return synchronized(this) {
            cachedPrefs ?: createPrefs(context).also { cachedPrefs = it }
        }
    }

    private fun createPrefs(context: Context): SharedPreferences {
        return try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Throwable) {
            try {
                context.deleteSharedPreferences(PREFS_NAME)
                val masterKey = MasterKey.Builder(context)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build()
                EncryptedSharedPreferences.create(
                    context,
                    PREFS_NAME,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
                )
            } catch (e2: Throwable) {
                context.getSharedPreferences("${PREFS_NAME}_fallback", Context.MODE_PRIVATE)
            }
        }
    }

    /**
     * Collapses runs of whitespace and trims the ends of a typed name.
     *
     * The name is stored exactly as typed and then interpolated into greetings across the app —
     * "Adarsh  upadhyay, what would you like to explore?" on Ask, the Profile header, the
     * poster in Chart Print Studio. A stray second space between first and last name, which is
     * trivially easy to type on a phone keyboard, therefore shipped straight to every one of
     * those surfaces and read as a rendering fault.
     *
     * Normalising on write fixes new profiles; normalising on read repairs the ones already
     * saved, without a migration.
     */
    private fun normalizeName(raw: String): String = normalizeDisplayName(raw)

    fun saveProfile(context: Context, profile: UserProfile, sync: Boolean = true) {
        val uid = AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous }?.uid ?: return
        val prefs = getPrefs(context)
        prefs.edit().apply {
            putString(KEY_PROFILE_OWNER, uid)
            if (prefs.getString(KEY_LEGACY_PENDING_PROFILE, null) == uid) remove(KEY_LEGACY_PENDING_PROFILE)
            putString(KEY_NAME, normalizeName(profile.name))
            putInt(KEY_BIRTH_DAY, profile.birthDay)
            putInt(KEY_BIRTH_MONTH, profile.birthMonth)
            putString(KEY_BIRTH_YEAR, profile.birthYear)
            putString(KEY_BIRTH_TIME, profile.birthTime)
            putString(KEY_BIRTH_PLACE, profile.birthPlace)
            putString(KEY_GENDER, profile.gender)
            putString(KEY_AVATAR_ID, profile.avatarId)
            putString(KEY_PROF_STATUS, profile.professionalStatus)
            putString(KEY_CORE_FOCUS, profile.coreFocus)
            // Written only when the profile actually carries a score. Most callers build a
            // UserProfile without one (the nav key, the birth-details editor, a cloud restore
            // from an older backup), and treating their -1 as "clear it" would silently erase
            // the user's own onboarding answer on the first profile edit.
            if (profile.lifeScore in 0..10) putInt(KEY_LIFE_SCORE, profile.lifeScore)
            if (profile.latitude != null) putFloat(KEY_LATITUDE, profile.latitude.toFloat()) else remove(KEY_LATITUDE)
            if (profile.longitude != null) putFloat(KEY_LONGITUDE, profile.longitude.toFloat()) else remove(KEY_LONGITUDE)
            apply()
        }
        // Mirror copy in plain prefs to prevent Keystore corruption/upgrade wipes
        runCatching {
            context.getSharedPreferences(PREFS_MIRROR_NAME, Context.MODE_PRIVATE).edit().apply {
                putString(KEY_PROFILE_OWNER, uid)
                putString(KEY_NAME, normalizeName(profile.name))
                putInt(KEY_BIRTH_DAY, profile.birthDay)
                putInt(KEY_BIRTH_MONTH, profile.birthMonth)
                putString(KEY_BIRTH_YEAR, profile.birthYear)
                putString(KEY_BIRTH_TIME, profile.birthTime)
                putString(KEY_BIRTH_PLACE, profile.birthPlace)
                putString(KEY_GENDER, profile.gender)
                putString(KEY_AVATAR_ID, profile.avatarId)
                putString(KEY_PROF_STATUS, profile.professionalStatus)
                putString(KEY_CORE_FOCUS, profile.coreFocus)
                if (profile.lifeScore in 0..10) putInt(KEY_LIFE_SCORE, profile.lifeScore)
                if (profile.latitude != null) putFloat(KEY_LATITUDE, profile.latitude.toFloat()) else remove(KEY_LATITUDE)
                if (profile.longitude != null) putFloat(KEY_LONGITUDE, profile.longitude.toFloat()) else remove(KEY_LONGITUDE)
                apply()
            }
        }
        PendingProfileSetup(context).complete(uid)
        ChartCacheManager.clearCache(context)
        _profileFlow.value = profile
        if (sync) {
            FirebaseFirestore.getInstance().collection("users").document(uid)
                .collection("userdata").document("natalChart").delete()
            CloudBackupManager.autoSync(context)
        }
    }

    fun loadProfile(context: Context): UserProfile? {
        val uid = AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous }?.uid ?: return null
        return loadProfileForAccount(context, uid)
    }

    internal fun closeLegacyProfileMigration(context: Context) {
        context.getSharedPreferences(PREFS_MIRROR_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_LEGACY_PROFILE_CLOSED, true).apply()
    }

    internal fun loadProfileForAccount(context: Context, uid: String, allowLegacy: Boolean = false): UserProfile? {
        if (AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous }?.uid != uid) return null
        val encrypted = runCatching { getPrefs(context) }.getOrNull()
        val mirror = context.getSharedPreferences(PREFS_MIRROR_NAME, Context.MODE_PRIVATE)
        // Legacy data can be claimed by an already active installation, never after a fresh login.
        val canMigrate = allowLegacy && !mirror.getBoolean(KEY_LEGACY_PROFILE_CLOSED, false)
        val profile = encrypted?.let { readProfile(context, it, uid, canMigrate) }
            ?: readProfile(context, mirror, uid, canMigrate) ?: return null
        if (_profileFlow.value == null) _profileFlow.value = profile
        return profile
    }

    private fun readProfile(
        context: Context,
        prefs: SharedPreferences,
        uid: String,
        allowLegacy: Boolean,
    ): UserProfile? = runCatching {
        val owner = prefs.getString(KEY_PROFILE_OWNER, null)
        if (owner != uid && (owner != null || !allowLegacy)) return@runCatching null
        val name = prefs.getString(KEY_NAME, null)?.takeIf(String::isNotBlank) ?: return@runCatching null
        val birthYear = prefs.getString(KEY_BIRTH_YEAR, null)?.toIntOrNull()
        val birthDay = prefs.getInt(KEY_BIRTH_DAY, 0)
        val birthMonth = prefs.getInt(KEY_BIRTH_MONTH, 0)
        val date = CloudProfileDecoder.validDate(birthYear, birthMonth, birthDay) ?: return@runCatching null
        if (owner == null) prefs.edit().putString(KEY_PROFILE_OWNER, uid).apply()

        val zodiac = getZodiacByMonth(birthMonth, birthDay)

        val lat = runCatching {
            if (prefs.contains(KEY_LATITUDE)) prefs.getFloat(KEY_LATITUDE, 0f).toDouble() else null
        }.getOrNull()
        val lon = runCatching {
            if (prefs.contains(KEY_LONGITUDE)) prefs.getFloat(KEY_LONGITUDE, 0f).toDouble() else null
        }.getOrNull()

        val gender = runCatching { prefs.getString(KEY_GENDER, "") }.getOrDefault("") ?: ""
        var avatarId = runCatching { prefs.getString(KEY_AVATAR_ID, "") }.getOrDefault("") ?: ""
        if (avatarId.isBlank()) {
            avatarId = AvatarCatalog.getRandomAvatarId(gender)
            prefs.edit().putString(KEY_AVATAR_ID, avatarId).apply()
        }

        UserProfile(
            name = normalizeName(name),
            birthDay = birthDay,
            birthMonth = birthMonth,
            birthYear = date.year.toString(),
            birthTime = runCatching { prefs.getString(KEY_BIRTH_TIME, "") }.getOrNull().orEmpty(),
            birthPlace = runCatching { prefs.getString(KEY_BIRTH_PLACE, "") }.getOrDefault("") ?: "",
            zodiacSign = zodiac,
            gender = gender,
            professionalStatus = runCatching { prefs.getString(KEY_PROF_STATUS, "") }.getOrDefault("") ?: "",
            coreFocus = runCatching { prefs.getString(KEY_CORE_FOCUS, "") }.getOrDefault("") ?: "",
            lifeScore = runCatching { prefs.getInt(KEY_LIFE_SCORE, -1) }.getOrDefault(-1).takeIf { it in 0..10 } ?: -1,
            latitude = lat,
            longitude = lon,
            avatarId = avatarId,
        ).let { loaded ->
            // Born on the day the Sun changed sign: the chart, once cast, decides which.
            val trueSun = loaded.zodiacSign?.let { trueSunSign(context, loaded) }
            if (trueSun != null) loaded.copy(zodiacSign = trueSun) else loaded
        }
    }.getOrNull()

    private var trueSunMemo: Pair<String, ZodiacSign?>? = null

    /** Only for birthdays within a day of a sign change; read from the cached chart, remembered. */
    private fun trueSunSign(context: Context, profile: UserProfile): ZodiacSign? {
        val tableSign = profile.zodiacSign ?: return null
        val nearCusp = (-1..1).any { d ->
            runCatching {
                val y = profile.birthYear.trim().toIntOrNull() ?: 2000
                val date = java.time.LocalDate.of(y, profile.birthMonth, profile.birthDay).plusDays(d.toLong())
                getZodiacByMonth(date.monthValue, date.dayOfMonth) != tableSign
            }.getOrDefault(false)
        }
        if (!nearCusp) return null
        val key = listOf(profile.birthYear, profile.birthMonth, profile.birthDay, profile.birthTime.trim(), profile.birthPlace.trim().lowercase()).joinToString("|")
        trueSunMemo?.takeIf { it.first == key && it.second != null }?.let { return it.second }
        val sun = runCatching { WesternBigThree.sunFromChart(context, profile) }.getOrNull()
        trueSunMemo = key to sun
        return sun
    }

    fun updateAvatarId(context: Context, avatarId: String) {
        getPrefs(context).edit().putString(KEY_AVATAR_ID, avatarId).apply()
        CloudBackupManager.autoSync(context)
    }

    /**
     * Clears the active profile, draft and account content from this device.
     * A confirmed, unfinished signup can resume only after signing back in as the same UID.
     */
    fun clear(context: Context) {
        JournalCloudSync.detach()
        CloudBackupManager.clearSyncState(context)
        val prefs = getPrefs(context)
        runCatching {
            prefs.getString(KEY_LEGACY_PENDING_PROFILE, null)?.let { migratePendingProfileSetup(context, prefs, it) }
        }
        val language = prefs.getString(KEY_ASK_LANGUAGE, null)?.takeIf { it in FeaturedQuestions.languages }
        prefs.edit().clear().also { if (language != null) it.putString(KEY_ASK_LANGUAGE, language) }.apply()
        context.getSharedPreferences(PREFS_MIRROR_NAME, Context.MODE_PRIVATE).edit().clear().apply()
        _profileFlow.value = null
        // Partner, saved reports, remembered questions, planned notifications: see AccountScopedData.
        AccountScopedData.wipe(context)
        SubscriptionManager.resetLocalState()
        StreakManager.clear(context)
        JournalManager.clear(context)
        AskMemoryManager.clear(context)
        ChartCacheManager.clearCache(context)
    }


    /**
     * The device's copy of today's reading for a sign.
     *
     * Keyed on sign and date, which is now the same key the server uses — the reading is
     * shared by every user of the sign, so this is a local mirror of a shared document rather
     * than a private one. That is what makes the second and every later open of the app cost
     * no network at all.
     *
     * The three ring scores are required; everything added later is optional, so a reading
     * written by an older build still loads instead of being discarded and re-fetched.
     */
    fun getDailyHoroscope(context: Context, signName: String, dateKey: String): CosmicOracleManager.DailyHoroscopeResult? {
        val lang = "English" // daily content is English for everyone; only Ask follows the reader's language
        val jsonStr = getPrefs(context).getString("horoscope_v2_${signName}_${dateKey}_$lang", null) ?: return null
        return try {
            val jsonObj = org.json.JSONObject(jsonStr)
            if (
                jsonObj.optString("text").isBlank() ||
                !jsonObj.has("loveScore") ||
                !jsonObj.has("mindScore") ||
                !jsonObj.has("careerScore")
            ) {
                return null
            }
            val categories = jsonObj.optJSONObject("categoryScores")
            CosmicOracleManager.DailyHoroscopeResult(
                text = jsonObj.optString("text", ""),
                loveScore = jsonObj.getDouble("loveScore").toFloat(),
                mindScore = jsonObj.getDouble("mindScore").toFloat(),
                careerScore = jsonObj.getDouble("careerScore").toFloat(),
                categoryScores = categories?.let { obj ->
                    obj.keys().asSequence()
                        .mapNotNull { key ->
                            val value = obj.optDouble(key, Double.NaN)
                            if (value.isNaN()) null else key to value.toFloat()
                        }
                        .toMap()
                } ?: emptyMap(),
                why = jsonObj.optString("why", ""),
                todo = jsonObj.optString("todo", ""),
                mood = jsonObj.optString("mood", ""),
                luckyColor = jsonObj.optString("luckyColor", ""),
                luckyNumber = jsonObj.optInt("luckyNumber", 0),
                focus = jsonObj.optString("focus", ""),
                sunLead = (jsonObj.opt("sunLead") as? String)?.takeIf(String::isNotBlank)
                    ?: (jsonObj.opt("risingLead") as? String).orEmpty(),
                isGeneralGuidance = jsonObj.optBoolean("isGeneralGuidance", false),
                headline = jsonObj.optString("headline", ""),
                embrace = jsonObj.optJSONArray("embrace")?.let { arr ->
                    List(arr.length()) { idx -> arr.optString(idx) }.filter { it.isNotBlank() }
                } ?: emptyList(),
                release = jsonObj.optJSONArray("release")?.let { arr ->
                    List(arr.length()) { idx -> arr.optString(idx) }.filter { it.isNotBlank() }
                } ?: emptyList(),
                bestTime = jsonObj.optString("bestTime", ""),
            )
        } catch (e: Exception) {
            null
        }
    }

    fun saveDailyHoroscope(context: Context, signName: String, dateKey: String, result: CosmicOracleManager.DailyHoroscopeResult) {
        val jsonStr = org.json.JSONObject().apply {
            put("text", result.text)
            put("loveScore", result.loveScore.toDouble())
            put("mindScore", result.mindScore.toDouble())
            put("careerScore", result.careerScore.toDouble())
            if (result.categoryScores.isNotEmpty()) {
                put(
                    "categoryScores",
                    org.json.JSONObject().apply {
                        result.categoryScores.forEach { (key, value) -> put(key, value.toDouble()) }
                    }
                )
            }
            if (result.why.isNotBlank()) put("why", result.why)
            if (result.todo.isNotBlank()) put("todo", result.todo)
            if (result.mood.isNotBlank()) put("mood", result.mood)
            if (result.luckyColor.isNotBlank()) put("luckyColor", result.luckyColor)
            if (result.luckyNumber > 0) put("luckyNumber", result.luckyNumber)
            if (result.focus.isNotBlank()) put("focus", result.focus)
            if (result.sunLead.isNotBlank()) put("sunLead", result.sunLead)
            put("isGeneralGuidance", result.isGeneralGuidance)
            if (result.headline.isNotBlank()) put("headline", result.headline)
            if (result.embrace.isNotEmpty()) put("embrace", org.json.JSONArray(result.embrace))
            if (result.release.isNotEmpty()) put("release", org.json.JSONArray(result.release))
            if (result.bestTime.isNotBlank()) put("bestTime", result.bestTime)
        }.toString()
        val lang = "English" // daily content is English for everyone; only Ask follows the reader's language
        getPrefs(context).edit().putString("horoscope_v2_${signName}_${dateKey}_$lang", jsonStr).apply()
    }

    fun clearDailyHoroscope(context: Context, signName: String, dateKey: String) {
        val lang = "English" // daily content is English for everyone; only Ask follows the reader's language
        getPrefs(context).edit().remove("horoscope_v2_${signName}_${dateKey}_$lang").apply()
    }

    fun getDailyWhisper(context: Context, signName: String, dateKey: String): String? {
        val lang = "English" // daily content is English for everyone; only Ask follows the reader's language
        return getPrefs(context).getString("whisper_${signName}_${dateKey}_$lang", null)
    }

    fun saveDailyWhisper(context: Context, signName: String, dateKey: String, whisper: String) {
        val lang = "English" // daily content is English for everyone; only Ask follows the reader's language
        getPrefs(context).edit().putString("whisper_${signName}_${dateKey}_$lang", whisper).apply()
    }

    fun appendChatHistory(context: Context, newQuestion: String) {
        askSession.appendQuestion(newQuestion)
    }

    fun getChatHistory(context: Context): String {
        return askSession.recent()
    }

    fun saveFullChatHistory(context: Context, histories: Map<String, List<com.orbitara.astrology.viewmodel.ChatMessage>>) {
        askSession.save(histories)
    }

    fun getFullChatHistory(context: Context): Map<String, List<com.orbitara.astrology.viewmodel.ChatMessage>> {
        return askSession.history()
    }

    /** Migration: discard old conversations, never profile, journal, purchases or wallet data. */
    fun removePersistedAskHistory(context: Context) {
        getPrefs(context).edit()
            .remove("recent_chat_history")
            .remove("full_chat_histories_v1")
            .commit()
        // A previous Keystore fallback may still contain the same legacy chat keys.
        context.getSharedPreferences("${PREFS_NAME}_fallback", Context.MODE_PRIVATE).edit()
            .remove("recent_chat_history")
            .remove("full_chat_histories_v1")
            .commit()
    }

    fun getDashboardQuestions(context: Context): List<String>? {
        val prefs = getPrefs(context)
        val timestamp = prefs.getLong("dashboard_q_timestamp", 0)
        // 6 hours cache
        if (System.currentTimeMillis() - timestamp > 6 * 60 * 60 * 1000) {
            return null
        }
        val qStr = prefs.getString("dashboard_questions_json", null) ?: return null
        return try {
            val jsonArray = org.json.JSONArray(qStr)
            val list = mutableListOf<String>()
            for (i in 0 until jsonArray.length()) {
                list.add(jsonArray.getString(i))
            }
            list
        } catch (e: Exception) {
            null
        }
    }

    fun saveDashboardQuestions(context: Context, questions: List<String>) {
        val jsonArray = org.json.JSONArray()
        questions.forEach { jsonArray.put(it) }
        getPrefs(context).edit()
            .putString("dashboard_questions_json", jsonArray.toString())
            .putLong("dashboard_q_timestamp", System.currentTimeMillis())
            .apply()
    }

    fun isCosmicWeatherUnread(context: Context, dateKey: String): Boolean {
        return !getPrefs(context).getBoolean("cosmic_weather_read_$dateKey", false)
    }

    fun markCosmicWeatherRead(context: Context, dateKey: String) {
        getPrefs(context).edit().putBoolean("cosmic_weather_read_$dateKey", true).apply()
    }

    fun isDailyHoroscopeUnread(context: Context, dateKey: String): Boolean {
        return !getPrefs(context).getBoolean("daily_horoscope_read_$dateKey", false)
    }

    fun markDailyHoroscopeRead(context: Context, dateKey: String) {
        getPrefs(context).edit().putBoolean("daily_horoscope_read_$dateKey", true).apply()
    }

    // ── Celestial Event Read State ──

    /**
     * Whether a specific celestial event has been viewed by the user.
     *
     * Keyed by event id (e.g. "perseid_2026") rather than date, because an event's
     * identity is stable whereas its active window may span multiple days.
     */
    fun isCelestialEventUnread(context: Context, eventId: String): Boolean {
        return !getPrefs(context).getBoolean("celestial_event_read_$eventId", false)
    }

    fun markCelestialEventRead(context: Context, eventId: String) {
        getPrefs(context).edit().putBoolean("celestial_event_read_$eventId", true).apply()
    }

    /**
     * Whether any currently displayable celestial events are unread.
     * Used by the notification bell badge and the Explore tab badge.
     */
    fun hasUnreadCelestialEvents(context: Context): Boolean {
        val events = com.orbitara.astrology.data.CosmicEventsRepository.displayEvents()
        return events.any { isCelestialEventUnread(context, it.id) && (it.isActive || it.isImminent) }
    }

    /** Daily cache entries older than this are dropped. A week is plenty of slack. */
    private const val DAILY_CACHE_RETENTION_DAYS = 7L

    /** Matches the `yyyy-MM-dd` suffix every daily cache key ends with. */
    private val DATE_SUFFIX = Regex("""\d{4}-\d{2}-\d{2}$""")

    private val DAILY_CACHE_PREFIXES = listOf("horoscope_v2_", "horoscope_", "whisper_", "cosmic_weather_read_")

    /**
     * Deletes daily cache entries for days that have passed.
     *
     * Each day writes a horoscope blob, a whisper and a read-flag keyed by date, and
     * nothing ever removed them. SharedPreferences holds the whole file in memory and
     * rewrites all of it on every `apply()`, and this one is encrypted, so each key is
     * a decrypt on load. A year of daily use meant ~1,100 keys and a growing pause on
     * every write — the penalty landing hardest on the most engaged users.
     *
     * Safe to call at any time: only keys strictly older than the retention window go,
     * so today's content is never touched.
     */
    fun pruneStaleDailyCache(context: Context) {
        try {
            val prefs = getPrefs(context)
            val cutoff = LocalDate.now().minusDays(DAILY_CACHE_RETENTION_DAYS)
            val doomed = prefs.all.keys.filter { key ->
                if (DAILY_CACHE_PREFIXES.none { key.startsWith(it) }) return@filter false
                val date = DATE_SUFFIX.find(key)?.value ?: return@filter false
                try {
                    LocalDate.parse(date).isBefore(cutoff)
                } catch (e: Exception) {
                    // Unparseable date suffix: leave it alone rather than guess.
                    false
                }
            }
            if (doomed.isEmpty()) return
            val editor = prefs.edit()
            doomed.forEach { editor.remove(it) }
            editor.apply()
        } catch (e: Exception) {
            // Housekeeping must never take the app down.
        }
    }

    // ── Onboarding draft ──────────────────────────────────────────────────────────
    //
    // A draft is separate from the live, synced profile. Firebase-confirmed signup assigns
    // the draft to the new UID, so another account's sign-in cannot adopt those birth details.

    private const val KEY_DRAFT_PREFIX = "onboarding_draft_"
    private const val KEY_DRAFT_STEP = "onboarding_draft_step"
    private const val KEY_DRAFT_SAVED_AT = "onboarding_draft_saved_at"
    private const val KEY_DRAFT_OWNER = "onboarding_draft_owner"

    /** Drafts older than this are ignored — a half-finished funnel from months ago is noise. */
    private const val DRAFT_RETENTION_DAYS = 30L

    /** Everything onboarding has gathered so far, plus where the user had got to. */
    data class OnboardingDraft(
        val step: Int,
        val name: String,
        val birthDay: Int,
        val birthMonth: Int,
        val birthYear: String,
        val birthTime: String,
        val birthPlace: String,
        val gender: String,
        val professionalStatus: String,
        val coreFocus: String,
        /**
         * The 0–10 answer from the self-rating step, or -1 when the user has not reached it.
         *
         * -1 rather than a default of 5 or 7, because "did not answer" and "answered 5" are
         * different facts and a resumed draft must not invent the second from the first. The
         * screen's own default only applies to a user who is seeing it for the first time.
         */
        val selfRating: Int = -1,
        val aboutStage: Int = 0,
        val checkpointVersion: Int = 0,
    )

    /** Build the final profile from the completed questions, including an optional birth time. */
    internal fun OnboardingDraft.toCompleteProfileOrNull(): UserProfile? {
        val date = CloudProfileDecoder.validDate(birthYear.trim().toIntOrNull(), birthMonth, birthDay) ?: return null
        if (name.isBlank() || birthPlace.isBlank()) return null

        return UserProfile(
            name = normalizeName(name),
            birthDay = birthDay,
            birthMonth = birthMonth,
            birthYear = date.year.toString(),
            birthTime = birthTime,
            birthPlace = birthPlace,
            zodiacSign = getZodiacByMonth(birthMonth, birthDay),
            gender = gender,
            professionalStatus = professionalStatus,
            coreFocus = coreFocus,
            lifeScore = selfRating.takeIf { it in 0..10 } ?: -1,
        )
    }

    private const val KEY_LAND_IN_ASK = "first_session_land_in_ask"

    /**
     * Marks the next main-screen launch to open on Ask instead of Home.
     *
     * Set once, when onboarding finishes: the first thing a brand-new reader should see is the
     * question box with three questions written for them, not a dashboard to decode.
     */
    fun markLandInAsk(context: Context) {
        runCatching { getPrefs(context).edit().putBoolean(KEY_LAND_IN_ASK, true).apply() }
    }

    /** True exactly once after [markLandInAsk]; clears the flag as it reads it. */
    fun consumeLandInAsk(context: Context): Boolean = runCatching {
        val prefs = getPrefs(context)
        val set = prefs.getBoolean(KEY_LAND_IN_ASK, false)
        if (set) prefs.edit().remove(KEY_LAND_IN_ASK).apply()
        set
    }.getOrDefault(false)

    /** The stored 0–10 self-rating, or -1 when the user never gave one. */
    fun getLifeScore(context: Context): Int =
        runCatching { getPrefs(context).getInt(KEY_LIFE_SCORE, -1) }.getOrDefault(-1)
            .takeIf { it in 0..10 } ?: -1

    internal fun beginProfileSetup(context: Context, uid: String) {
        val prefs = getPrefs(context)
        if (prefs.getString(KEY_DRAFT_OWNER, null) == null) {
            prefs.edit().putString(KEY_DRAFT_OWNER, uid).apply()
        }
        PendingProfileSetup(context).mark(uid)
    }

    internal fun isProfileSetupPending(context: Context, uid: String): Boolean = runCatching {
        if (PendingProfileSetup(context).contains(uid)) return@runCatching true
        migratePendingProfileSetup(context, getPrefs(context), uid)
    }.getOrDefault(false)

    private fun migratePendingProfileSetup(context: Context, prefs: SharedPreferences, uid: String): Boolean {
        if (prefs.getString(KEY_LEGACY_PENDING_PROFILE, null) != uid) return false
        PendingProfileSetup(context).mark(uid)
        prefs.edit().remove(KEY_LEGACY_PENDING_PROFILE).apply()
        return true
    }

    internal fun clearPendingProfileSetup(context: Context, uid: String) {
        val prefs = getPrefs(context)
        if (prefs.getString(KEY_LEGACY_PENDING_PROFILE, null) == uid) {
            prefs.edit().remove(KEY_LEGACY_PENDING_PROFILE).apply()
        }
        PendingProfileSetup(context).complete(uid)
    }

    /**
     * Persist onboarding progress. Called on every step change, so it must stay cheap.
     *
     * Uses `apply()` rather than `commit()`: this is a background write of recoverable
     * convenience data, and blocking the step transition on disk I/O to protect against a
     * crash in the next few milliseconds is the wrong trade.
     */
    internal fun saveOnboardingDraft(context: Context, expectedOwner: String?, draft: OnboardingDraft) {
        try {
            val uid = AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous }?.uid
            if (uid != expectedOwner || (uid != null && !isProfileSetupPending(context, uid))) return
            getPrefs(context).edit()
                .putString(KEY_DRAFT_OWNER, uid)
                .putInt(KEY_DRAFT_STEP, draft.step)
                .putString(KEY_DRAFT_PREFIX + "name", draft.name)
                .putInt(KEY_DRAFT_PREFIX_DAY, draft.birthDay)
                .putInt(KEY_DRAFT_PREFIX_MONTH, draft.birthMonth)
                .putString(KEY_DRAFT_PREFIX + "year", draft.birthYear)
                .putString(KEY_DRAFT_PREFIX + "time", draft.birthTime)
                .putString(KEY_DRAFT_PREFIX + "place", draft.birthPlace)
                .putString(KEY_DRAFT_PREFIX + "gender", draft.gender)
                .putString(KEY_DRAFT_PREFIX + "prof", draft.professionalStatus)
                .putString(KEY_DRAFT_PREFIX + "focus", draft.coreFocus)
                .putInt(KEY_DRAFT_PREFIX + "selfrating", draft.selfRating)
                .putInt(KEY_DRAFT_PREFIX + "about_stage", draft.aboutStage)
                .putInt(KEY_DRAFT_PREFIX + "checkpoint_version", draft.checkpointVersion)
                .putString(KEY_DRAFT_SAVED_AT, LocalDate.now().toString())
                .apply()
        } catch (e: Exception) {
            // Losing a draft is a worse experience, never a crash.
        }
    }

    private const val KEY_DRAFT_PREFIX_DAY = KEY_DRAFT_PREFIX + "day"
    private const val KEY_DRAFT_PREFIX_MONTH = KEY_DRAFT_PREFIX + "month"

    /**
     * The saved draft, or null when there is nothing worth resuming.
     *
     * Returns null for a draft that never got past the marketing screens: resuming someone
     * onto step 3 of a persuasion sequence they had already abandoned is not a courtesy.
     * The value of a draft is entirely in the birth details, so [MIN_RESUMABLE_STEP] is set
     * at the first screen that collects any.
     */
    fun loadOnboardingDraft(context: Context): OnboardingDraft? {
        return try {
            val prefs = getPrefs(context)
            val uid = AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous }?.uid
            if (prefs.getString(KEY_DRAFT_OWNER, null) != uid) return null
            val step = prefs.getInt(KEY_DRAFT_STEP, -1)
            if (step < MIN_RESUMABLE_STEP) return null

            val savedAt = prefs.getString(KEY_DRAFT_SAVED_AT, null) ?: return null
            val stale = try {
                LocalDate.parse(savedAt).isBefore(LocalDate.now().minusDays(DRAFT_RETENTION_DAYS))
            } catch (e: Exception) {
                true
            }
            if (stale) {
                clearOnboardingDraft(context)
                return null
            }

            OnboardingDraft(
                step = step,
                name = prefs.getString(KEY_DRAFT_PREFIX + "name", "") ?: "",
                birthDay = prefs.getInt(KEY_DRAFT_PREFIX_DAY, 0),
                birthMonth = prefs.getInt(KEY_DRAFT_PREFIX_MONTH, 0),
                birthYear = prefs.getString(KEY_DRAFT_PREFIX + "year", "") ?: "",
                birthTime = prefs.getString(KEY_DRAFT_PREFIX + "time", "") ?: "",
                birthPlace = prefs.getString(KEY_DRAFT_PREFIX + "place", "") ?: "",
                gender = prefs.getString(KEY_DRAFT_PREFIX + "gender", "") ?: "",
                professionalStatus = prefs.getString(KEY_DRAFT_PREFIX + "prof", "") ?: "",
                coreFocus = prefs.getString(KEY_DRAFT_PREFIX + "focus", "") ?: "",
                selfRating = prefs.getInt(KEY_DRAFT_PREFIX + "selfrating", -1),
                aboutStage = prefs.getInt(KEY_DRAFT_PREFIX + "about_stage", 0),
                checkpointVersion = prefs.getInt(KEY_DRAFT_PREFIX + "checkpoint_version", 0),
            )
        } catch (e: Exception) {
            null
        }
    }

    /**
     * First onboarding step worth returning someone to.
     *
     * 1 is the birth-details form — the first screen that asks for anything. Step 0 is the
     * welcome screen, and a draft pointing at it carries no data to protect.
     *
     * Was 5, when four marketing screens sat between the welcome screen and the first
     * question. Those screens are gone, so the index moved with them. This constant is
     * coupled to the page numbering in `OnboardingScreen`; the two must be changed together,
     * because a value that is too high silently stops resuming drafts and a value that is too
     * low resumes users onto a screen with nothing on it.
     */
    const val MIN_RESUMABLE_STEP = OnboardingProgress.PAGE_BIRTH_DETAILS

    /** Drop the draft. Called once onboarding completes and the real profile is written. */
    fun clearOnboardingDraft(context: Context) {
        try {
            val prefs = getPrefs(context)
            val editor = prefs.edit()
            prefs.all.keys
                .filter { it.startsWith(KEY_DRAFT_PREFIX) || it == KEY_DRAFT_STEP }
                .forEach { editor.remove(it) }
            editor.apply()
        } catch (e: Exception) {
            // A stale draft is harmless — it expires on its own.
        }
    }

    private const val KEY_ASK_LANGUAGE = "app_language"

    /**
     * The Ask language: the one picked in Profile, else the reader's region's default
     * (Hinglish in India, French in France, Spanish in Spain...; see AskLanguageDefault).
     */
    fun getSelectedLanguage(context: Context): String {
        return getPrefs(context).getString(KEY_ASK_LANGUAGE, null)
            ?.takeIf { it in FeaturedQuestions.languages }
            ?: AskLanguageDefault.forRegion(countryIso(context), java.util.Locale.getDefault().language)
                .takeIf { it in FeaturedQuestions.languages } ?: "English"
    }

    /** The reader's country code from the SIM, the network or the phone's region; no permission. */
    private fun countryIso(context: Context): String? {
        if (isInIndia(context)) return "IN"
        val telephony = runCatching {
            context.getSystemService(Context.TELEPHONY_SERVICE) as? android.telephony.TelephonyManager
        }.getOrNull()
        return listOf(
            runCatching { telephony?.simCountryIso }.getOrNull(),
            runCatching { telephony?.networkCountryIso }.getOrNull(),
            java.util.Locale.getDefault().country,
        ).firstOrNull { !it.isNullOrBlank() && it.length == 2 }
    }

    /**
     * Country without asking for location: the SIM, then the mobile network, then the phone's
     * region, then India's time zone. No permission and no prompt.
     */
    internal fun isInIndia(context: Context): Boolean {
        val telephony = runCatching {
            context.getSystemService(Context.TELEPHONY_SERVICE) as? android.telephony.TelephonyManager
        }.getOrNull()
        val sim = runCatching { telephony?.simCountryIso }.getOrNull()?.lowercase()
        val network = runCatching { telephony?.networkCountryIso }.getOrNull()?.lowercase()
        val iso = sim?.takeIf { it.isNotBlank() } ?: network?.takeIf { it.isNotBlank() }
        if (iso != null) return iso == "in"
        if (java.util.Locale.getDefault().country.equals("IN", ignoreCase = true)) return true
        return java.util.TimeZone.getDefault().id in setOf("Asia/Kolkata", "Asia/Calcutta")
    }

    /**
     * The country the reader lives in, in English ("India", "United States"), from the SIM or
     * the mobile network, else the phone's region. Null when nothing says. No permission.
     */
    internal fun countryName(context: Context): String? {
        val telephony = runCatching {
            context.getSystemService(Context.TELEPHONY_SERVICE) as? android.telephony.TelephonyManager
        }.getOrNull()
        val iso = listOf(
            runCatching { telephony?.simCountryIso }.getOrNull(),
            runCatching { telephony?.networkCountryIso }.getOrNull(),
            java.util.Locale.getDefault().country,
        ).firstOrNull { !it.isNullOrBlank() && it.length == 2 } ?: return null
        return java.util.Locale("", iso.uppercase()).getDisplayCountry(java.util.Locale.ENGLISH).takeIf { it.isNotBlank() && it.length > 2 }
    }

    fun setSelectedLanguage(context: Context, language: String) {
        if (language !in FeaturedQuestions.languages) return
        getPrefs(context).edit().putString(KEY_ASK_LANGUAGE, language).apply()
    }
}
