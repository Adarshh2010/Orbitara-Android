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

            // Journals sync individually, with immutable versions and a persistent outbox.
            // Do not overwrite the legacy journal field with a truncated snapshot.
            JournalCloudSync.request(context)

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

    internal suspend fun restoreFromCloudIfAvailable(context: Context, uid: String): ProfileRestoreResult {
        val ticket = sessionFence.capture(uid) ?: return ProfileRestoreResult.ACCOUNT_CHANGED
        fun currentUid() = auth.currentUser?.takeUnless { it.isAnonymous }?.uid

        return syncMutex.withLock {
            if (!sessionFence.isCurrent(ticket, currentUid())) return@withLock ProfileRestoreResult.ACCOUNT_CHANGED
            isRestoring = true
            try {
                val user = auth.currentUser ?: return@withLock ProfileRestoreResult.ACCOUNT_CHANGED
                val account = firestore.collection("users").document(uid)
                val backup = account.collection("backups").document("latest")
                    .get(com.google.firebase.firestore.Source.SERVER)
                    .await()
                if (!sessionFence.isCurrent(ticket, currentUid())) return@withLock ProfileRestoreResult.ACCOUNT_CHANGED

                val fields = backup.data.orEmpty()
                val completeBackup = CloudProfileDecoder.profile(fields)
                val mirror = if (completeBackup == null) {
                    account.get(com.google.firebase.firestore.Source.SERVER).await().data.orEmpty()
                } else emptyMap()
                val recovered = completeBackup ?: CloudProfileDecoder.recover(fields, mirror, user.displayName)

                sessionFence.applyIfCurrent(ticket, ::currentUid) {
                    val local = UserManager.loadProfileForAccount(context, uid)
                    if (recovered == null &&
                        (CloudProfileDecoder.hasBirthDetails(fields) || CloudProfileDecoder.hasBirthDetails(mirror))) {
                        setUploadBlocked(context, uid)
                        return@applyIfCurrent ProfileRestoreResult.FAILED
                    }
                    if (local == null && recovered != null) UserManager.saveProfile(context, recovered, sync = false)

                    val journalJson = (fields["journal"] as? String)?.takeIf(String::isNotBlank)
                    if (journalJson != null) {
                        // A damaged legacy journal must not prevent the saved chart from opening.
                        try {
                            JournalManager.decodeEntries(journalJson)
                            JournalManager.mergeRestoredJson(context, journalJson)
                        } catch (cancelled: kotlinx.coroutines.CancellationException) {
                            throw cancelled
                        } catch (e: Exception) {
                            Log.w(TAG, "Couldn't restore the legacy journal", e)
                        }
                    }

                    val streak = (fields["streak"] as? Number)?.toLong()
                    if (streak != null && streak > 0) {
                        StreakManager.overrideStreak(context, streak.coerceAtMost(MAX_RESTORABLE_STREAK.toLong()).toInt())
                    }
                    val unlocked = (fields["unlockedMilestones"] as? List<*>)?.mapNotNull {
                        when (it) {
                            is Long -> it.toInt().takeIf { value -> value.toLong() == it }
                            is Int -> it
                            else -> null
                        }
                    }
                    if (!unlocked.isNullOrEmpty()) StreakManager.markMilestonesUnlocked(context, unlocked)

                    clearUploadBlock(context)
                    if (local != null || recovered != null) ProfileRestoreResult.RESTORED else ProfileRestoreResult.MISSING
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                if (sessionFence.isCurrent(ticket, currentUid())) setUploadBlocked(context, uid)
                throw cancelled
            } catch (e: Exception) {
                if (!sessionFence.isCurrent(ticket, currentUid())) return@withLock ProfileRestoreResult.ACCOUNT_CHANGED
                Log.w(TAG, "Cloud restore failed", e)
                setUploadBlocked(context, uid)
                ProfileRestoreResult.FAILED
            } finally {
                isRestoring = false
            }
        }
    }
}
