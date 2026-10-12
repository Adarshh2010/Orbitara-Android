package com.orbitara.astrology.data

/** Invalidates in-flight backup work even when the same account signs in again. */
internal class BackupSessionFence {
    data class Ticket(val uid: String, val generation: Long)
    private var generation = 0L

    @Synchronized fun capture(uid: String?): Ticket? = uid?.let { Ticket(it, generation) }
    @Synchronized fun invalidate() { generation += 1 }
    @Synchronized fun isCurrent(ticket: Ticket, uid: String?): Boolean =
        ticket.generation == generation && ticket.uid == uid

    @Synchronized fun <T> applyIfCurrent(ticket: Ticket, currentUid: () -> String?, apply: () -> T): T {
        check(isCurrent(ticket, currentUid())) { "Account changed during backup" }
        return apply()
    }
}
