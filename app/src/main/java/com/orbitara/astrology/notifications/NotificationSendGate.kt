package com.orbitara.astrology.notifications

import android.content.Context
import android.content.Intent
import java.util.UUID

/**
 * Lets a tap on Orbitara's own notification send its question to Ask straight away.
 *
 * The `orbitara://ask` link only ever fills a question in, because any web page or other app
 * can open it and must not be able to spend a reader's questions. A notification instead carries
 * the question in extras together with a random token kept only in this app's private storage;
 * MainActivity sends the question only when the token matches. Nothing outside the app knows it.
 */
object NotificationSendGate {
    private const val PREFS = "orbitara_send_gate"
    private const val KEY_TOKEN = "token"
    const val EXTRA_QUESTION = "orbitara_send_question"
    const val EXTRA_TOKEN = "orbitara_send_token"

    @Synchronized
    fun token(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.getString(KEY_TOKEN, null) ?: UUID.randomUUID().toString().also {
            prefs.edit().putString(KEY_TOKEN, it).apply()
        }
    }

    fun attach(context: Context, intent: Intent, question: String) {
        intent.putExtra(EXTRA_QUESTION, question.take(300))
        intent.putExtra(EXTRA_TOKEN, token(context))
    }

    /** The question to send now, or null when this intent did not come from our notification. */
    fun questionFrom(context: Context, intent: Intent?): String? {
        val q = intent?.getStringExtra(EXTRA_QUESTION)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val t = intent.getStringExtra(EXTRA_TOKEN) ?: return null
        return q.takeIf { t == token(context) }
    }

    fun consume(intent: Intent?) {
        intent?.removeExtra(EXTRA_QUESTION)
        intent?.removeExtra(EXTRA_TOKEN)
    }
}
