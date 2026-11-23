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
    data class Snapshot(
        val saved: Set<String>,
        val completed: Set<String>,
        val opened: Map<String, Long>,
        val lastOpened: String?,
        val openOrder: List<String> = emptyList(),
    ) {
        fun recent(day: Long): Set<String> = opened.filterValues { it in (day - 14)..day }.keys

        val resumeId: String?
            get() = lastOpened?.takeUnless(completed::contains)
                ?: openOrder.firstOrNull { it !in completed }
                ?: opened.entries.filter { it.key !in completed }
                    .sortedWith(compareByDescending<Map.Entry<String, Long>> { it.value }.thenBy { it.key })
                    .firstOrNull()?.key
    }
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val prefix = MessageDigest.getInstance("SHA-256").digest(identity.toByteArray()).joinToString("") { "%02x".format(it) } + ":"
    private fun rawIds(key: String): Set<String> =
        runCatching { prefs.getStringSet(prefix + key, emptySet()).orEmpty().toSet() }.getOrDefault(emptySet())

    fun snapshot(): Snapshot = Snapshot(
        saved = rawIds("saved").filter { Readables.get(it) != null }.toSet(),
        completed = rawIds("completed").filter { Readables.get(it) != null }.toSet(),
        opened = prefs.all.mapNotNull { (key, value) ->
            key.takeIf { it.startsWith(prefix + "opened:") }?.removePrefix(prefix + "opened:")
                ?.takeIf { Readables.get(it) != null }?.let { id -> (value as? Long)?.let { id to it } }
        }.toMap(),
        lastOpened = runCatching { prefs.getString(prefix + "last", null) }.getOrNull()?.takeIf { Readables.get(it) != null },
        openOrder = rawOpenOrder().filter { Readables.get(it) != null },
    )
    private fun rawOpenOrder(): List<String> =
        runCatching { prefs.getString(prefix + "open_order", null)?.split(',') }.getOrNull().orEmpty()

    fun open(id: String, day: Long = LocalDate.now().toEpochDay()) {
        if (Readables.get(id) == null) return
        synchronized(prefs) {
            val last = runCatching { prefs.getString(prefix + "last", null) }.getOrNull()
            val order = rawOpenOrder().ifEmpty { listOfNotNull(last) }
            prefs.edit()
                .putLong(prefix + "opened:" + id, day)
                .putString(prefix + "last", id)
                .putString(prefix + "open_order", (listOf(id) + order.filterNot { it == id }).joinToString(","))
                .apply()
        }
    }
    fun toggleSaved(id: String) = toggle("saved", id)
    fun toggleCompleted(id: String) = toggle("completed", id)
    private fun toggle(key: String, id: String) {
        if (Readables.get(id) == null) return
        synchronized(prefs) {
            val current = rawIds(key)
            prefs.edit().putStringSet(prefix + key, if (id in current) current - id else current + id).apply()
        }
    }
    fun observe(onChange: () -> Unit): () -> Unit {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key.startsWith(prefix)) onChange()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        return { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
}
