package com.orbitara.astrology.data

internal class AskReadingProgress(val deep: Boolean, val waitingSinceMillis: Long? = null) {
    fun slowReplyDelay(nowMillis: Long): Long? =
        waitingSinceMillis?.let { (12_000L - (nowMillis - it).coerceAtLeast(0L)).coerceAtLeast(0L) }
}
