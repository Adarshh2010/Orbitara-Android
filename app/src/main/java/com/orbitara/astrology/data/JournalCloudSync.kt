package com.orbitara.astrology.data

import android.content.Context
import android.util.Log
import androidx.work.*
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.*
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import java.util.concurrent.TimeUnit

/** Individual, versioned cloud entries. The local encrypted outbox survives process death/logout. */
internal object JournalCloudSync {
    private val fence = BackupSessionFence()
    private var initialized = false
    private var previousUid: String? = null
    @Volatile private var suspendedUid: String? = null
    private fun name(uid: String) = "journal-sync-${JournalPayload.hash(uid)}"
    private val constraints get() = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    @Synchronized fun initialize(context: Context) {
        if (initialized) return
        initialized = true
        val app = context.applicationContext
        FirebaseAuth.getInstance().addAuthStateListener {
            fence.invalidate()
            val uid = JournalManager.accountId()
            if (uid != suspendedUid) suspendedUid = null
            previousUid?.takeIf { it != uid }?.let { old ->
                WorkManager.getInstance(app).cancelUniqueWork(name(old))
                WorkManager.getInstance(app).cancelUniqueWork("${name(old)}-periodic")
            }
            previousUid = uid
            if (uid != null) {
                request(app)
                WorkManager.getInstance(app).enqueueUniquePeriodicWork("${name(uid)}-periodic",
                    ExistingPeriodicWorkPolicy.KEEP,
                    PeriodicWorkRequestBuilder<JournalSyncWorker>(15, TimeUnit.MINUTES)
                        .setConstraints(constraints).setInputData(workDataOf("uid" to uid)).build())
            }
        }
    }

    fun request(context: Context) {
        val uid = JournalManager.accountId() ?: return
        if (uid == suspendedUid) return
        // Scheduling errors never turn an already committed local save into a failed save.
        runCatching {
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(name(uid),
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                OneTimeWorkRequestBuilder<JournalSyncWorker>().setConstraints(constraints)
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                    .setInputData(workDataOf("uid" to uid)).build())
        }.onFailure { Log.w("JournalSync", "Journal remains queued for cloud backup") }
    }

    fun detach() { fence.invalidate() }

    fun suspendAccount(uid: String) { suspendedUid = uid; fence.invalidate() }
    fun resumeAccount(context: Context, uid: String) {
        if (suspendedUid == uid) suspendedUid = null
        request(context)
    }

    suspend fun synchronize(context: Context, uid: String): Boolean {
        if (uid == suspendedUid) return true
        val ticket = fence.capture(JournalManager.accountId())?.takeIf { it.uid == uid } ?: return true
        fun current() = fence.isCurrent(ticket, JournalManager.accountId())
        fun apply(action: () -> Unit) = fence.applyIfCurrent(ticket, JournalManager::accountId, action)
        return try {
            val db = FirebaseFirestore.getInstance()
            val root = db.collection("users").document(uid)
            // Older Android/iOS backups remain readable. Canonical tombstones are applied below.
            if (JournalManager.checkpoint(context) == null) {
                val backup = root.collection("backups").document("latest").get(Source.SERVER).await()
                val legacy = backup.getString("journal")
                if (!legacy.isNullOrBlank()) {
                    // Invalid legacy text must not block recovery of healthy per-entry copies.
                    val valid = runCatching { JournalManager.decodeEntries(legacy) }.isSuccess
                    if (valid) apply { JournalManager.mergeRestoredJson(context, legacy) }
                    else Log.w("JournalSync", "Legacy snapshot is invalid; preserving it and recovering versioned entries")
                }
            }
            apply { JournalManager.prepareMigration(context) }
            var sent = 0
            while (current()) {
                val op = JournalManager.pending(context).firstOrNull() ?: break
                val head = upload(db, root, op, ::current)
                apply { JournalManager.acknowledge(context, op, head) }
                if (++sent >= 200) return false // Continue through persistent retry, without dropping operations.
            }
            if (!current()) return true
            val checkpoint = JournalManager.checkpoint(context)?.split(':')?.takeIf { it.size == 2 }
            val since = checkpoint?.let { Timestamp(it[0].toLong(), it[1].toInt()) }
            var query: Query = root.collection("journal")
            if (since != null) query = query.whereGreaterThanOrEqualTo("updatedAt", since)
            query = query.orderBy("updatedAt").orderBy(FieldPath.documentId()).limit(100)
            var page: QuerySnapshot
            var newest: Timestamp? = since
            do {
                page = query.get(Source.SERVER).await()
                for (doc in page.documents) {
                    check(current()) { "Account changed" }
                    val id = requireNotNull(doc.getString("entryId"))
                    val revision = requireNotNull(doc.getString("revisionId"))
                    val entry = readEntry(doc)
                    apply { JournalManager.applyCloud(context, id, revision, entry) }
                    doc.getTimestamp("updatedAt")?.let { newest = it }
                }
                page.documents.lastOrNull()?.let { query = query.startAfter(it) }
            } while (page.size() == 100 && current())
            newest?.let { stamp -> apply { JournalManager.checkpoint(context, "${stamp.seconds}:${stamp.nanoseconds}") } }
            true
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Log.w("JournalSync", "Cloud journal sync will retry; local words are retained")
            !current()
        }
    }

    private suspend fun upload(db: FirebaseFirestore, root: DocumentReference, op: JournalMutation, current: () -> Boolean): String {
        val record = JournalManager.decodeEntries(op.payload).firstOrNull()
        val payload = if (op.deleted) "" else op.payload
        val chunks = JournalPayload.chunks(payload)
        val ref = root.collection("journal").document(JournalPayload.hash(op.entryId))
        val version = ref.collection("versions").document(op.revisionId)
        // Upload immutable chunks in small batches; an interrupted upload is retried by id.
        chunks.withIndex().chunked(20).forEach { group ->
            check(current()) { "Account changed" }
            val batch = db.batch()
            group.forEach { (index, text) -> batch.set(version.collection("chunks").document(index.toString()), mapOf("text" to text)) }
            batch.commit().await()
        }
        check(current()) { "Account changed" }
        val data = mapOf(
            "formatVersion" to 1, "entryId" to op.entryId, "revisionId" to op.revisionId,
            "deleted" to op.deleted, "chunkCount" to chunks.size, "payloadHash" to JournalPayload.hash(payload),
            "dateIso" to (record?.date?.toString() ?: ""), "moodName" to (record?.mood?.name ?: ""),
            "excerpt" to (if (op.deleted) "" else record?.content.orEmpty().take(240)),
            "origin" to "app", "updatedAt" to FieldValue.serverTimestamp(),
        )
        return db.runTransaction { tx ->
            val seen = tx.get(version)
            val before = tx.get(ref)
            if (!seen.exists()) tx.set(version, data)
            // A replay cannot roll the head backwards. Migration may supersede a legacy
            // snapshot, but never an app-created entry or its deletion tombstone.
            val publish = shouldPublishJournalMutation(op, seen.exists(), before.exists(), before.getString("origin"))
            if (publish) tx.set(ref, data)
            if (publish) op.revisionId else before.getString("revisionId") ?: op.revisionId
        }.await()
    }

    private suspend fun readEntry(doc: DocumentSnapshot): com.orbitara.astrology.ui.journal.JournalEntry? {
        val revision = requireNotNull(doc.getString("revisionId"))
        return if (doc.getBoolean("deleted") == true) null else {
            val count = requireNotNull(doc.getLong("chunkCount")).toInt()
            check(count in 1..100_000) { "Invalid journal chunk count" }
            val text = StringBuilder()
            for (index in 0 until count) {
                val part = doc.reference.collection("versions").document(revision).collection("chunks")
                    .document(index.toString()).get(Source.SERVER).await()
                text.append(requireNotNull(part.getString("text")))
            }
            val json = text.toString()
            check(JournalPayload.hash(json) == doc.getString("payloadHash")) { "Incomplete cloud journal" }
            JournalManager.decodeEntries(json).single().also { check(it.id == doc.getString("entryId")) }
        }
    }

}

class JournalSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val uid = inputData.getString("uid") ?: return Result.success()
        if (uid != JournalManager.accountId()) return Result.success()
        return try {
            if (withTimeout(8 * 60_000L) { JournalCloudSync.synchronize(applicationContext, uid) }) Result.success()
            else Result.retry()
        } catch (_: kotlinx.coroutines.TimeoutCancellationException) { Result.retry() }
    }
}
