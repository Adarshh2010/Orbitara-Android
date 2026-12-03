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
