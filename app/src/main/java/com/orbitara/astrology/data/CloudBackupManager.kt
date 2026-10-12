package com.orbitara.astrology.data

import android.content.Context
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object CloudBackupManager {
    private const val TAG = "CloudBackup"

    private val sessionFence = BackupSessionFence()

    private val auth by lazy { FirebaseAuth.getInstance() }
    private val firestore by lazy { FirebaseFirestore.getInstance() }

    /**
     * Ceiling applied to the streak read back from the backup document.
     *
     * `users/{uid}/backups/latest` is writable by its owner, so every field in it is
     * attacker-controlled. These are not business limits — they are the point past
     * which a restored value is definitionally forged.
     */
    private const val MAX_RESTORABLE_STREAK = 3650

    /**
     * Largest journal payload we will put in the backup document.
     *
     * A Firestore document is hard-capped at 1 MiB including field names and overhead.
     * Exceeding it fails the *whole* `set()`, which would take profile and streak
     * down with it — a heavy journal user would silently stop being backed up entirely.
     * [JournalManager.exportJsonWithin] trims the oldest entries to stay under this.
     */
    private const val MAX_JOURNAL_BYTES = 700_000

    /**
     * Records the account whose restore attempt failed, so uploads stay blocked.
     *
     * Deliberately a plain prefs file: the only thing stored is a Firebase uid, which is
     * not a secret, and this must be readable without the Keystore round-trip that the
     * encrypted stores need.
     */
    private const val SYNC_PREFS = "cosmic_sync_prefs"
    private const val KEY_BLOCKED_UID = "upload_blocked_uid"

    private fun syncPrefs(context: Context) =
        context.applicationContext.getSharedPreferences(SYNC_PREFS, Context.MODE_PRIVATE)

    /**
     * True when the last restore for [uid] failed with an error.
     *
     * The dangerous sequence this exists for: a user reinstalls, the restore GET fails on
     * a flaky network, onboarding then writes a fresh default profile, and the resulting
     * autoSync overwrites a good cloud backup with a streak of 1.
     * The account is destroyed by one dropped request. While this flag is set the device
     * is treated as not knowing the true state, so it may read from the cloud but never
     * write to it.
     */
    fun isUploadBlocked(context: Context): Boolean {
        val uid = auth.currentUser?.uid ?: return false
        return syncPrefs(context).getString(KEY_BLOCKED_UID, null) == uid
    }

    private fun setUploadBlocked(context: Context, uid: String) {
        Log.w(TAG, "Uploads paused until account recovery succeeds")
        syncPrefs(context).edit().putString(KEY_BLOCKED_UID, uid).apply()
    }

    private fun clearUploadBlock(context: Context) {
        syncPrefs(context).edit().remove(KEY_BLOCKED_UID).apply()
    }

    /**
     * Invalidates old work before local data is cleared. Pause the departing account's
     * uploads too: a late callback during logout must not upload a half-cleared journal.
     * A later successful login/restore clears this account-specific pause.
     */
    fun clearSyncState(context: Context) {
        sessionFence.invalidate()
        val uid = auth.currentUser?.uid
        if (uid != null) setUploadBlocked(context, uid) else clearUploadBlock(context)
    }

    /**
     * Set while a restore is in flight.
     *
     * Restoring writes to local stores (profile, streak), and several of those
     * writes call [autoSync] on their own. Without this guard the first of them uploads
     * the half-restored state — pre-restore defaults for everything not yet applied —
     * and permanently overwrites the good cloud backup we are in the middle of reading.
     */
    @Volatile
    private var isRestoring = false

    // One long-lived scope for fire-and-forget syncs. Creating a fresh
    // CoroutineScope per call leaks a scope that nothing can ever cancel.
    private val syncScope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO
    )
    private val syncMutex = Mutex()

    fun autoSync(context: Context) {
        if (isRestoring) return
        if (isUploadBlocked(context)) return
        val ticket = sessionFence.capture(auth.currentUser?.uid) ?: return
        syncScope.launch {
            syncToCloud(context, ticket)
        }
    }

    suspend fun syncToCloud(context: Context): Boolean {
        val ticket = sessionFence.capture(auth.currentUser?.uid) ?: return false
        return syncToCloud(context, ticket)
    }

    private suspend fun syncToCloud(context: Context, ticket: BackupSessionFence.Ticket): Boolean = syncMutex.withLock {
        try {
            val user = auth.currentUser ?: return@withLock false
            if (!sessionFence.isCurrent(ticket, user.uid)) return@withLock false

            // A device whose restore failed does not know the account's true state.
            // Uploading from here replaces a good backup with local defaults.
            if (isUploadBlocked(context)) {
                Log.w(TAG, "Upload suppressed because the last restore failed")
                return@withLock false
            }

            // 2. Gather all local data
            val profile = UserManager.loadProfile(context)
            val streak = StreakManager.streakState.value.currentStreak
            val unlocked = StreakManager.streakState.value.unlockedMilestones.toList()

            // SECURITY: entitlement ("isPremium") is deliberately NOT backed up.
            // It is owned by RevenueCat + the server-side webhook, never by the client.
            val backupData = hashMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp(),
                "streak" to streak,
                "unlockedMilestones" to unlocked
            )

            if (profile != null) {
                backupData["profile_name"] = profile.name
                backupData["profile_birthDay"] = profile.birthDay
                backupData["profile_birthMonth"] = profile.birthMonth
                backupData["profile_birthYear"] = profile.birthYear
                backupData["profile_birthTime"] = profile.birthTime
                backupData["profile_birthPlace"] = profile.birthPlace
                backupData["profile_gender"] = profile.gender
                backupData["profile_prof_status"] = profile.professionalStatus
                backupData["profile_coreFocus"] = profile.coreFocus
                if (profile.lifeScore in 0..10) backupData["profile_lifeScore"] = profile.lifeScore
            }

            // Journal entries are user-authored content — the one thing in this app a
            // user cannot recreate after switching devices. Written as the already
            // serialized string so the format stays owned by JournalManager, and
            // size-bounded so an oversized journal can never fail the whole document.
            val journalJson = JournalManager.exportJsonWithin(context, MAX_JOURNAL_BYTES)
            if (journalJson != null) {
                backupData["journal"] = journalJson
            }

            if (!sessionFence.isCurrent(ticket, auth.currentUser?.uid)) return@withLock false
            firestore.collection("users").document(user.uid)
                .collection("backups").document("latest")
                .set(backupData, com.google.firebase.firestore.SetOptions.merge())
                .await()

            // Also keep root users/{uid} document updated with identity & stats so the
            // dashboard / console displays email, name, streak, pro, and credits like Supabase.
            val rootDocData = hashMapOf<String, Any>(
                "uid" to user.uid,
                "userId" to user.uid,
                "email" to (user.email ?: ""),
                "streak" to streak,
                "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
            )
            user.displayName?.takeIf { it.isNotBlank() }?.let { rootDocData["name"] = it }
            if (profile != null) {
                rootDocData["name"] = profile.name
                rootDocData["zodiacSign"] = profile.zodiacSign?.name ?: ""
                rootDocData["gender"] = profile.gender
                rootDocData["birthDate"] = "${profile.birthYear}-${profile.birthMonth.toString().padStart(2, '0')}-${profile.birthDay.toString().padStart(2, '0')}"
                rootDocData["birthPlace"] = profile.birthPlace
            }

            if (!sessionFence.isCurrent(ticket, auth.currentUser?.uid)) return@withLock false
            firestore.collection("users").document(user.uid)
                .set(rootDocData, com.google.firebase.firestore.SetOptions.merge())
                .await()

            true
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            Log.w(TAG, "Cloud sync failed", e)
            false
        }
    }

    suspend fun restoreFromCloudIfAvailable(context: Context): Boolean {
        val ticket = sessionFence.capture(auth.currentUser?.uid) ?: return false
        return syncMutex.withLock {
            if (!sessionFence.isCurrent(ticket, auth.currentUser?.uid)) return@withLock false
            isRestoring = true
            try {
                val user = auth.currentUser ?: return@withLock false
                val doc = firestore.collection("users").document(user.uid)
                    .collection("backups").document("latest")
                    .get(com.google.firebase.firestore.Source.SERVER)
                    .await()

                // If the primary profile is absent, failure to read its fallback is not proof
                // that this is a new account. Let that error keep uploads blocked.
                val rootDoc = if (!doc.exists() || doc.getString("profile_name").isNullOrBlank()) {
                    firestore.collection("users").document(user.uid).get(com.google.firebase.firestore.Source.SERVER).await()
                } else null

                val sourceDoc = if (doc.exists() && !doc.getString("profile_name").isNullOrBlank()) {
                    doc
                } else if (rootDoc != null && rootDoc.exists()) {
                    rootDoc
                } else {
                    doc
                }

                sessionFence.applyIfCurrent(ticket, { auth.currentUser?.uid }) {
                    // Validate before applying any portion of this backup.
                    val journalJson = doc.getString("journal")
                    if (!journalJson.isNullOrBlank()) JournalManager.decodeEntries(journalJson)
                    if (sourceDoc.exists()) {
                        val name = sourceDoc.getString("profile_name")
                            ?: sourceDoc.getString("name")
                            ?: user.displayName
                        val existingProfile = UserManager.loadProfile(context)
                        var restoredProfile = existingProfile != null
                        var birthDay = sourceDoc.getLong("profile_birthDay")?.toInt() ?: 0
                        var birthMonth = sourceDoc.getLong("profile_birthMonth")?.toInt() ?: 0
                        var birthYear = sourceDoc.getString("profile_birthYear") ?: ""

                        // If birth date was persisted as "YYYY-MM-DD" on root users/{uid}
                        val birthDateStr = sourceDoc.getString("birthDate")
                        if ((birthDay == 0 || birthMonth == 0 || birthYear.isBlank()) && !birthDateStr.isNullOrBlank()) {
                            val parts = birthDateStr.split("-")
                            if (parts.size == 3) {
                                birthYear = parts[0]
                                birthMonth = parts[1].toIntOrNull() ?: 0
                                birthDay = parts[2].toIntOrNull() ?: 0
                            }
                        }

                        // Unknown stays unknown: a missing time is never restored as noon.
                        val birthTime = sourceDoc.getString("profile_birthTime") ?: ""
                        val birthPlace = sourceDoc.getString("profile_birthPlace") ?: sourceDoc.getString("birthPlace") ?: ""
                        val gender = sourceDoc.getString("profile_gender") ?: sourceDoc.getString("gender") ?: ""
                        val profStatus = sourceDoc.getString("profile_prof_status") ?: ""
                        val coreFocus = sourceDoc.getString("profile_coreFocus") ?: ""
                        val lifeScore = sourceDoc.getLong("profile_lifeScore")?.toInt()?.takeIf { it in 0..10 } ?: -1

                        if (existingProfile == null && !name.isNullOrEmpty() && birthDay in 1..31 && birthMonth in 1..12 && birthYear.isNotBlank()) {
                            val profile = UserProfile(
                                name = name,
                                birthDay = birthDay,
                                birthMonth = birthMonth,
                                birthYear = birthYear,
                                birthTime = birthTime,
                                birthPlace = birthPlace,
                                zodiacSign = getZodiacByMonth(birthMonth, birthDay),
                                gender = gender,
                                professionalStatus = profStatus,
                                coreFocus = coreFocus,
                                lifeScore = lifeScore,
                            )
                            UserManager.saveProfile(context, profile)
                            restoredProfile = true
                        }

                        // SECURITY FIX: Never trust client-writable Firestore for entitlement
                        // Premium status must only come from RevenueCat verification
                        // Removed: SubscriptionManager.setPremium(isPremium)

                        val streak = doc.getLong("streak")?.toInt()
                        if (streak != null && streak > 0) {
                            StreakManager.overrideStreak(context, streak.coerceAtMost(MAX_RESTORABLE_STREAK))
                        }

                        val unlockedList = (doc.get("unlockedMilestones") as? List<*>)?.mapNotNull { (it as? Long)?.toInt() ?: (it as? Int) }
                        if (!unlockedList.isNullOrEmpty()) {
                            // Restore the unlocked set only — no payout. Client-writable backup
                            // data must never grant credits.
                            StreakManager.markMilestonesUnlocked(context, unlockedList)
                        }

                        // A retry may run after the reader has written new entries. Merge them,
                        // preserving local edits; a missing field must never erase local words.
                        if (!journalJson.isNullOrBlank()) {
                            JournalManager.mergeRestoredJson(context, journalJson)
                        }

                        // Local state now reflects the cloud, so writing back is safe again.
                        clearUploadBlock(context)
                        restoredProfile
                    } else {
                        // No backup exists yet — a genuinely new account. There is nothing to
                        // clobber, so this device is free to become the source of truth.
                        clearUploadBlock(context)
                        false
                    }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                if (sessionFence.isCurrent(ticket, auth.currentUser?.uid)) setUploadBlocked(context, ticket.uid)
                throw cancelled
            } catch (e: Exception) {
                Log.w(TAG, "Cloud restore failed", e)
                // We reached Firestore and it failed, so a backup may well exist that we
                // simply could not read. Refuse to upload until a later restore proves
                // otherwise, rather than overwriting it with whatever is on this device.
                if (sessionFence.isCurrent(ticket, auth.currentUser?.uid)) setUploadBlocked(context, ticket.uid)
                false
            } finally {
                // Must clear on every exit path, including the failure paths above —
                // leaving this set would silently disable all future syncing.
                isRestoring = false
            }
        }
    }
}
