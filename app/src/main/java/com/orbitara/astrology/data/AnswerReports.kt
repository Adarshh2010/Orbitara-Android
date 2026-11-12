package com.orbitara.astrology.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.orbitara.astrology.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * A reader's report about an answer, filed from inside the app.
 *
 * Google Play's AI-generated content policy asks apps that generate content to let people
 * report or flag it without leaving the app. Reports land in users/{uid}/answer_reports,
 * which firestore.rules lets the owner create and nobody read, change or delete from a client;
 * they are reviewed from the Firebase console (collection group "answer_reports"). Erasing an
 * account removes them with the rest of the user's data.
 */
object AnswerReports {

    enum class Reason(val key: String, val label: String) {
        HARMFUL("harmful", "Harmful or offensive"),
        WRONG("wrong", "Wrong or misleading"),
        NOT_ME("not_me", "Not about me"),
        OTHER("other", "Something else"),
    }

    /** True when the report was stored. Never throws. */
    suspend fun submit(
        answer: String,
        question: String,
        messageId: String,
        reason: Reason,
        note: String,
    ): Boolean = withContext(Dispatchers.IO) {
        val uid = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull() ?: return@withContext false
        val data = hashMapOf<String, Any>(
            "reason" to reason.key,
            "note" to note.trim().take(500),
            "answer" to answer.take(8000),
            "question" to question.take(2000),
            "messageId" to messageId.take(120),
            "appVersion" to BuildConfig.VERSION_NAME.take(40),
            "createdAt" to FieldValue.serverTimestamp(),
        )
        runCatching {
            withTimeoutOrNull(15_000) {
                FirebaseFirestore.getInstance()
                    .collection("users").document(uid)
                    .collection("answer_reports")
                    .add(data)
                    .await()
            } != null
        }.getOrDefault(false)
    }
}
