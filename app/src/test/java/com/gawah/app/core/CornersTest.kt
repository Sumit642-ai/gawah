package com.gawah.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CornersTest {
    @Test fun cardInnerCornerIs26() = assertEquals(26, Corners.INNER)
    @Test fun innerNeverNegative() = assertEquals(0, Corners.inner(6, 10))
    @Test fun pillInsideSwitch() = assertEquals(21, Corners.inner(24, 3))

    @Test fun tenthsFormat() {
        assertEquals("21.2", WheelValues.tenths(212))
        assertEquals("0.0", WheelValues.tenths(0))
        assertEquals("1.0", WheelValues.tenths(10))
    }

    @Test fun stonesNeverReachWeight() {
        assertEquals(211, WheelValues.maxStones(212))
        assertEquals(0, WheelValues.maxStones(0))
    }

    @Test fun netUsesClampedStones() {
        assertEquals(200, WheelValues.net(212, 12))
        assertEquals(1, WheelValues.net(212, 212)) // stones clamped to 21.1
    }

    @Test fun caratListEndsWithNotSure() {
        assertEquals(listOf(14, 18, 20, 22, 24), WheelValues.CARATS.dropLast(1))
        assertNull(WheelValues.CARATS.last())
    }
}
