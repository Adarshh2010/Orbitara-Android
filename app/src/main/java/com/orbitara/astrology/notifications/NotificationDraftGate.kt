package com.orbitara.astrology.notifications

import android.content.Context
import android.content.Intent
import com.orbitara.astrology.data.AskDraftHandoff
import com.orbitara.astrology.data.AuthManager
import java.util.UUID

/** Keeps notification questions bound to the account and consent that created them. */
internal object NotificationDraftGate {
    private const val PREFS = "orbitara_send_gate"
    private const val KEY_TOKEN = "token"
    const val EXTRA_QUESTION = "orbitara_send_question"
    const val EXTRA_TOKEN = "orbitara_send_token"
    private const val EXTRA_OWNER = "orbitara_draft_owner"
    private const val EXTRA_CONSENT = "orbitara_draft_consent"
    private const val EXTRA_TOPIC = "orbitara_draft_topic"

    @Synchronized
    private fun token(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.getString(KEY_TOKEN, null) ?: UUID.randomUUID().toString().also {
            prefs.edit().putString(KEY_TOKEN, it).apply()
        }
    }

    fun attach(context: Context, intent: Intent, question: String, topic: String = "Growth",
               expectedOwner: String? = null, expectedConsent: Long? = null) {
        val owner = AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous }?.uid ?: return
        val consent = NotificationPreferenceManager.askConsent(context) ?: return
        if (expectedOwner != null && owner != expectedOwner || expectedConsent != null && consent != expectedConsent) return
        intent.putExtra(EXTRA_QUESTION, question.take(300))
        intent.putExtra(EXTRA_TOKEN, token(context))
        intent.putExtra(EXTRA_OWNER, owner)
        intent.putExtra(EXTRA_CONSENT, consent)
        intent.putExtra(EXTRA_TOPIC, topic)
    }

    fun consume(context: Context, intent: Intent): Boolean {
        if (!intent.hasExtra(EXTRA_QUESTION)) return false
        val question = intent.getStringExtra(EXTRA_QUESTION)?.trim().orEmpty()
        val topic = intent.getStringExtra(EXTRA_TOPIC) ?: "Growth"
        val owner = intent.getStringExtra(EXTRA_OWNER)
        val consent = intent.getLongExtra(EXTRA_CONSENT, -1)
        val signedIn = AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous }?.uid
        if (owner != null && owner == signedIn && question.isNotEmpty() &&
            intent.getStringExtra(EXTRA_TOKEN) == token(context) &&
            NotificationPreferenceManager.askConsent(context) == consent) {
            AskDraftHandoff.offer(owner, question.take(300), topic)
        }
        listOf(EXTRA_QUESTION, EXTRA_TOKEN, EXTRA_OWNER, EXTRA_CONSENT, EXTRA_TOPIC).forEach { intent.removeExtra(it) }
        return true
    }
}
