package com.orbitara.astrology.notifications

import android.content.Context
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.orbitara.astrology.BuildConfig
import kotlinx.coroutines.tasks.await

object FCMManager {
    private const val TAG = "FCMManager"

    fun initialize(context: Context) {
        // Subscribe to global announcements topic by default
        FirebaseMessaging.getInstance().subscribeToTopic("all_users")
            .addOnCompleteListener { task ->
                if (BuildConfig.DEBUG && task.isSuccessful) {
                    Log.d(TAG, "Subscribed to 'all_users' topic")
                }
            }

        syncCurrentToken()
    }

    fun syncCurrentToken() {
        // Fetch current token and save to Firestore
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            if (task.isSuccessful && task.result != null) {
                // The token itself is never logged, in any build. A registration token
                // is an addressable capability: whoever holds it, together with the
                // project's server credentials, can push to this exact device. Writing
                // it to logcat puts it in bug reports, in OEM diagnostic captures, and
                // in reach of anything holding READ_LOGS. Confirming the fetch
                // succeeded carries all the diagnostic value with none of the exposure.
                if (BuildConfig.DEBUG) {
                    Log.d(TAG, "FCM registration token fetched")
                }
                uploadTokenToCloud(task.result)
            } else {
                Log.w(TAG, "Fetching FCM registration token failed", task.exception)
            }
        }
    }

    fun uploadTokenToCloud(token: String) {
        val user = FirebaseAuth.getInstance().currentUser ?: return
        val firestore = FirebaseFirestore.getInstance()

        val tokenData = hashMapOf<String, Any>(
            "fcmToken" to token,
            "lastTokenUpdate" to com.google.firebase.firestore.FieldValue.serverTimestamp()
        )

        firestore.collection("users").document(user.uid)
            .set(tokenData, com.google.firebase.firestore.SetOptions.merge())
            .addOnSuccessListener {
                // uid omitted: it is the Firestore document key for everything this
                // person owns, and it does not belong in a device log either.
                if (BuildConfig.DEBUG) {
                    Log.d(TAG, "FCM token synced to Firestore")
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Failed to sync FCM token to Firestore", e)
            }
    }

    /**
     * Before sign-out: this phone stops being addressable as the old account. The token is
     * removed from that account's document while the session can still write it, then
     * rotated, so the next account on this phone gets a token the old one never had.
     * Bounded, so a dead network never holds up signing out.
     */
    suspend fun detachFromAccount() {
        val user = FirebaseAuth.getInstance().currentUser ?: return
        kotlinx.coroutines.withTimeoutOrNull(4_000) {
            runCatching {
                FirebaseFirestore.getInstance().collection("users").document(user.uid)
                    .update("fcmToken", com.google.firebase.firestore.FieldValue.delete())
                    .await()
            }
        }
        kotlinx.coroutines.withTimeoutOrNull(4_000) {
            runCatching { FirebaseMessaging.getInstance().deleteToken().await() }
        }
    }
}
