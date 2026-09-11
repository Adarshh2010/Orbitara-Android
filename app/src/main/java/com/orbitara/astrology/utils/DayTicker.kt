package com.orbitara.astrology.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * Today's date as a `yyyy-MM-dd` key that actually changes at midnight.
 *
 * Every daily surface — horoscope, reading, cosmic weather, whisper — caches against a
 * date key. Computing that key with a bare `remember {}` freezes it for the lifetime of
 * the composition, so a user who leaves the app open overnight, or backgrounds it and
 * returns the next morning, keeps yesterday's content until the process is killed. That
 * is the single most visible "the app is stale" bug in a daily-content product.
 *
 * Two triggers, because one alone is not enough:
 *  - a coroutine that sleeps until the next local midnight and re-arms, for the app
 *    left open across the boundary;
 *  - an ON_RESUME observer, because a suspended process does not run timers, so a phone
 *    that slept through midnight needs the check on the way back.
 *
 * Uses the device's local time zone, which is what "resets at 12 for the user" means.
 */
@Composable
fun rememberTodayKey(): String {
    var today by remember { mutableStateOf(LocalDate.now()) }

    // Re-arms after each rollover: `today` is a key, so the effect restarts and
    // schedules the following midnight, paired with a periodic heartbeat.
    LaunchedEffect(today) {
        while (true) {
            val now = LocalDateTime.now()
            val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay()
            val waitMillis = ChronoUnit.MILLIS.between(now, nextMidnight).coerceAtLeast(0) + 1_000L
            // Wait until midnight or at most 15 seconds for responsive rollover
            val sleepChunk = minOf(waitMillis, 15_000L)
            delay(sleepChunk)
            val current = LocalDate.now()
            if (current != today) {
                today = current
                break
            }
        }
    }

    // A process that was suspended across midnight never ran the timer above.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val current = LocalDate.now()
                if (current != today) today = current
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    return today.toString()
}
