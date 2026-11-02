package com.orbitara.astrology.data

import android.content.Context
import android.content.SharedPreferences
import com.orbitara.astrology.data.readables.Readables
import java.security.MessageDigest
import java.time.LocalDate

/** Local, account-scoped library state. Opening a page never marks it as read. */
class LibraryProgress(context: Context, identity: String) {
    companion object {
        const val PREFS = "orbitara_library"
        fun identity(context: Context): String =
            runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()
                ?: runCatching { UserManager.loadProfile(context) }.getOrNull()?.let {
                    "guest|${it.name}|${it.birthYear}|${it.birthMonth}|${it.birthDay}|${it.birthPlace}"
                } ?: "guest"
    }
    data class Snapshot(val saved: Set<String>, val completed: Set<String>, val opened: Map<String, Long>, val lastOpened: String?) {
        fun recent(day: Long): Set<String> = opened.filterValues { it in (day - 14)..day }.keys
    }
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val prefix = MessageDigest.getInstance("SHA-256").digest(identity.toByteArray()).joinToString("") { "%02x".format(it) } + ":"
    private fun ids(key: String): Set<String> = runCatching { prefs.getStringSet(prefix + key, emptySet()).orEmpty().toSet() }.getOrDefault(emptySet()).filter { Readables.get(it) != null }.toSet()
    fun snapshot(): Snapshot = Snapshot(
        saved = ids("saved"), completed = ids("completed"),
        opened = prefs.all.mapNotNull { (key, value) ->
            key.takeIf { it.startsWith(prefix + "opened:") }?.removePrefix(prefix + "opened:")
                ?.takeIf { Readables.get(it) != null }?.let { id -> (value as? Long)?.let { id to it } }
        }.toMap(),
        lastOpened = runCatching { prefs.getString(prefix + "last", null) }.getOrNull()?.takeIf { Readables.get(it) != null },
    )
    fun open(id: String, day: Long = LocalDate.now().toEpochDay()) {
        if (Readables.get(id) == null) return
        prefs.edit().putLong(prefix + "opened:" + id, day).putString(prefix + "last", id).apply()
    }
    fun toggleSaved(id: String) = toggle("saved", id)
    fun toggleCompleted(id: String) = toggle("completed", id)
    private fun toggle(key: String, id: String) {
        if (Readables.get(id) == null) return
        val current = ids(key)
        prefs.edit().putStringSet(prefix + key, if (id in current) current - id else current + id).apply()
    }
    fun observe(onChange: () -> Unit): () -> Unit {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key.startsWith(prefix)) onChange()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        return { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
}
