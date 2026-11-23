package com.orbitara.astrology.data

import android.content.Context
import com.orbitara.astrology.data.readables.PublishedLibraryParser
import com.orbitara.astrology.data.readables.Readables
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext

/** Public editorial cache; always available alongside the bundled library, including offline. */
object PublishedLibrary {
    private const val PREFS = "orbitara_published_library"
    private const val INTERVAL_MS = 5 * 60 * 1000L
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val _revision = MutableStateFlow(0)
    val revision = _revision.asStateFlow()
    private var context: Context? = null
    private var loaded = false
    private var lastAttempt = 0L

    fun initialize(context: Context) {
        if (this.context != null) return
        this.context = context.applicationContext
        refreshAsync()
    }

    fun refreshAsync() {
        scope.launch { refresh() }
    }

    suspend fun refresh(force: Boolean = false) = withContext(Dispatchers.IO) {
        // A plain preview/test Application has no backend lifecycle to start.
        val app = context ?: return@withContext
        if (!mutex.tryLock()) return@withContext
        try {
            val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            if (!loaded) {
                loaded = true
                val cached = runCatching { prefs.getString("feed", null)?.let(PublishedLibraryParser::parse) }.getOrNull()
                cached?.let { if (Readables.replaceEditorial(it)) _revision.value++ }
                lastAttempt = if (cached != null) runCatching { prefs.getLong("fetched_at", 0L) }.getOrDefault(0L) else 0L
            }
            val now = System.currentTimeMillis()
            if (!force && lastAttempt > 0 && now - lastAttempt in 0 until INTERVAL_MS) return@withContext
            lastAttempt = now
            val raw = BackendApiClient.fetchPublishedLibrary() ?: return@withContext
            val pages = PublishedLibraryParser.parse(raw) ?: return@withContext
            if (Readables.replaceEditorial(pages)) _revision.value++
            prefs.edit().putString("feed", raw).putLong("fetched_at", now).apply()
        } finally {
            mutex.unlock()
        }
    }
}
