package com.gawah.app.core

/**
 * When the app lock should close Gawah again. Pure Kotlin so it can be unit tested.
 *
 * Gawah locks when it is opened fresh, and when the person comes back after being away
 * for [graceMs] or longer. A short trip away (answering a call, reading a message) does not lock.
 * Times come from a clock that only moves forward (SystemClock.elapsedRealtime on the phone).
 */
class LockTimer(private val graceMs: Long = 30_000L) {
    private var leftAt = NOT_AWAY

    /** The app went to the background at [now]. */
    fun left(now: Long) {
        leftAt = now
    }

    /** Forget that the app was away, e.g. while the phone's own PIN screen was showing. */
    fun forget() {
        leftAt = NOT_AWAY
    }

    /** The app is back at [now]. True when it should be locked. Each trip away is counted once. */
    fun cameBack(lockOn: Boolean, now: Long): Boolean {
        val away = leftAt
        leftAt = NOT_AWAY
        if (!lockOn || away == NOT_AWAY) return false
        // A clock that went backwards should never happen; lock to be safe.
        return now < away || now - away >= graceMs
    }

    private companion object {
        const val NOT_AWAY = -1L
    }
}
