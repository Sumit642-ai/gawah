package com.gawah.app.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LockTimerTest {

    @Test fun lockOffNeverLocks() {
        val t = LockTimer(30_000)
        t.left(1_000)
        assertFalse(t.cameBack(lockOn = false, now = 999_000))
    }

    @Test fun shortTripDoesNotLock() {
        val t = LockTimer(30_000)
        t.left(1_000)
        assertFalse(t.cameBack(lockOn = true, now = 30_999))
    }

    @Test fun longTripLocks() {
        val t = LockTimer(30_000)
        t.left(1_000)
        assertTrue(t.cameBack(lockOn = true, now = 31_000))
    }

    @Test fun comingBackWithoutLeavingDoesNotLock() {
        val t = LockTimer(30_000)
        assertFalse(t.cameBack(lockOn = true, now = 500_000))
    }

    @Test fun eachTripCountsOnce() {
        val t = LockTimer(30_000)
        t.left(0)
        assertTrue(t.cameBack(lockOn = true, now = 60_000))
        assertFalse(t.cameBack(lockOn = true, now = 120_000))
    }

    @Test fun forgottenTripDoesNotLock() {
        val t = LockTimer(30_000)
        t.left(0)
        t.forget()
        assertFalse(t.cameBack(lockOn = true, now = 600_000))
    }

    @Test fun clockGoingBackLocks() {
        val t = LockTimer(30_000)
        t.left(50_000)
        assertTrue(t.cameBack(lockOn = true, now = 10_000))
    }
}
