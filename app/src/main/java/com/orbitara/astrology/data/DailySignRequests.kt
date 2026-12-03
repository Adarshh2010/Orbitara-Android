package com.orbitara.astrology.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Home, its warm-up and notifications can all ask for the same sign and date. */
internal class DailySignRequests<T>(
    private val scope: CoroutineScope,
    private val nowMillis: () -> Long,
) {
    private val mutex = Mutex()
    private val pending = mutableMapOf<String, Deferred<T?>>()
    private val retryAfter = mutableMapOf<String, Long>()

    suspend fun read(key: String, cached: () -> T?, download: suspend () -> T?): T? {
        val shared = mutex.withLock {
            cached()?.let { return it }
            pending[key]?.let { return@withLock it }
            val now = nowMillis()
            retryAfter.values.removeAll { it <= now }
            if (key in retryAfter) return null

            scope.async(start = CoroutineStart.LAZY) {
                var found = false
                try {
                    download().also { found = it != null }
                } finally {
                    mutex.withLock {
                        if (!found) retryAfter[key] = nowMillis() + 20_000L
                        pending.remove(key)
                    }
                }
            }.also {
                pending[key] = it
                it.start()
            }
        }
        return shared.await()
    }
}

/**
 * "Asha, today your Leo Sun may feel like …", and the same for the Moon and Rising readings ([sign]). The phrase is the server's `sunLead`. When a
 * reading has none (readings made before the server wrote it, or an old cache), the day's own
 * theme, `focus`, finishes the sentence ("… like it's all about one clear reply."), so the
 * opener still changes every day. Only with neither does it use the one stock phrase.
 */
internal fun dailySunOpening(lead: String, firstName: String, focus: String = "", sign: String = ""): String {
    val name = firstName.trim()
    val prefix = "Today may feel like"
    val raw = lead.trim()
    val withoutPrefix = if (raw.equals(prefix, ignoreCase = true) ||
        (raw.startsWith(prefix, ignoreCase = true) && raw.getOrNull(prefix.length)?.let { it.isWhitespace() || it in ":—" } == true)
    ) raw.drop(prefix.length).trimStart { it.isWhitespace() || it in ":—" } else raw
    val theme = focus.trim().trimEnd('.', '!', '?', ',', ';', ':').trim()
        .takeIf { it.any(Char::isLetter) && it.length <= 60 }
        ?.replaceFirstChar { it.lowercase() }
    val phrase = withoutPrefix.takeIf { it.any(Char::isLetter) }
        ?: theme?.let { "it's all about $it." }
        ?: "a day to pause and notice what needs your attention."
    val start = when {
        sign.isNotBlank() -> (if (name.isEmpty()) "Today" else "$name, today") + " your $sign may feel like"
        name.isEmpty() -> prefix
        else -> "$name, today may feel like"
    }
    return "$start $phrase" + if (phrase.last() in ".!?") "" else "."
}
