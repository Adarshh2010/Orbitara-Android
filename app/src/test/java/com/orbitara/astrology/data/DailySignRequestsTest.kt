package com.orbitara.astrology.data

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class DailySignRequestsTest {
    @Test
    fun `overlapping callers share the read even when the opening tab closes`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            withTimeout(2_000) {
                val gate = DailySignRequests<String>(scope) { 0L }
                val cache = ConcurrentHashMap<String, String>()
                val calls = AtomicInteger()
                val requested = CompletableDeferred<Unit>()
                val finish = CompletableDeferred<Unit>()

                suspend fun read(key: String) = gate.read(key, { cache[key] }) {
                    calls.incrementAndGet()
                    if (key == "libra:today") {
                        requested.complete(Unit)
                        finish.await()
                    }
                    "Reading for $key".also { cache[key] = it }
                }

                val home = async { read("libra:today") }
                requested.await()
                val picks = async(start = CoroutineStart.UNDISPATCHED) { read("libra:today") }
                assertEquals("Reading for aries:today", read("aries:today"))
                home.cancelAndJoin()
                finish.complete(Unit)
                assertEquals("Reading for libra:today", picks.await())
                assertEquals("Reading for libra:today", read("libra:today"))
                assertEquals(2, calls.get())
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `a missing day can recover after brief backoff without changing the published days`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            var now = 0L
            val gate = DailySignRequests<String>(scope) { now }
            val key = "libra:tomorrow"
            var saved: String? = null
            val calls = AtomicInteger()
            assertNull(gate.read(key, { saved }) { calls.incrementAndGet(); null })
            assertNull(gate.read(key, { saved }) { error("An immediate retry must not start a network request") })
            now = 20_000L
            assertEquals("Published", gate.read(key, { saved }) { calls.incrementAndGet(); "Published".also { saved = it } })
            assertEquals("Published", gate.read(key, { saved }) { error("A published reading must be reused") })
            assertEquals(2, calls.get())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `a local reflection is never stored as a published reading`() {
        assertNull(DailyHoroscopeRepository.parsePayload("""{"text":"Local reflection","isGeneralGuidance":true}"""))
    }
}
