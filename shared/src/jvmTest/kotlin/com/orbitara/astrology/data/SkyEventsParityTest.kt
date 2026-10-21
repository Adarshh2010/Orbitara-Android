package com.orbitara.astrology.data

import kotlin.test.Test
import kotlin.test.assertEquals
import com.orbitara.astrology.reference.CosmicEventsRepository as AndroidEvents

/**
 * The sky events on iOS against the Android app's own list: every event's words, type and local
 * dates, and whether it is happening, coming up or close, as of today in this machine's zone.
 * Only the date text differs by design: each platform formats dates itself, so the shared status
 * is null wherever Android shows a formatted date.
 */
class SkyEventsParityTest {

    @Test
    fun everyEventMatches() {
        assertEquals(AndroidEvents.allEvents.size, CosmicEventsRepository.allEvents.size)
        AndroidEvents.allEvents.zip(CosmicEventsRepository.allEvents).forEach { (android, shared) ->
            assertEquals(android.id, shared.id)
            assertEquals(android.title, shared.title, android.id)
            assertEquals(android.subtitle, shared.subtitle, android.id)
            assertEquals(android.description, shared.description, android.id)
            assertEquals(android.impact, shared.impact, android.id)
            assertEquals(android.type.name, shared.type.name, android.id)
            assertEquals(android.type.label, shared.type.label, android.id)
            assertEquals(android.date.toString(), shared.date.toString(), android.id)
            assertEquals(android.endDate?.toString(), shared.endDate?.toString(), android.id)
            assertEquals(android.isActive, shared.isActive, android.id)
            assertEquals(android.isUpcoming, shared.isUpcoming, android.id)
            assertEquals(android.isImminent, shared.isImminent, android.id)
            assertEquals(android.daysUntil, shared.daysUntil, android.id)
            shared.statusLabel?.let { assertEquals(android.statusLabel, it, android.id) }
        }
    }

    @Test
    fun theListsMatch() {
        for (limit in listOf(0, 1, 5, 24, 200)) {
            assertEquals(AndroidEvents.displayEvents(limit).map { it.id }, CosmicEventsRepository.displayEvents(limit).map { it.id })
        }
        assertEquals(AndroidEvents.activeEvents().map { it.id }, CosmicEventsRepository.activeEvents().map { it.id })
        assertEquals(AndroidEvents.upcomingEvents().map { it.id }, CosmicEventsRepository.upcomingEvents().map { it.id })
        assertEquals(AndroidEvents.imminentEvents().map { it.id }, CosmicEventsRepository.imminentEvents().map { it.id })
        assertEquals(AndroidEvents.hasNoteworthyEvents(), CosmicEventsRepository.hasNoteworthyEvents())
        for (event in AndroidEvents.allEvents) {
            assertEquals(event.id, CosmicEventsRepository.findById(event.id)?.id)
        }
        assertEquals(null, CosmicEventsRepository.findById("nope"))
    }
}
