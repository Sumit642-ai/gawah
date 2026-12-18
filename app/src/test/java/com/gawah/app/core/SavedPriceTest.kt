package com.gawah.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SavedPriceTest {

    @Test
    fun todaysPriceIsFilledIn() {
        val p = SavedPrice(9_850, 100)
        assertEquals(9_850L, p.fillOn(100))
        assertNull(p.offerOn(100))
    }

    @Test
    fun yesterdaysPriceIsOnlyOffered() {
        val p = SavedPrice(9_850, 99)
        assertNull(p.fillOn(100))
        assertEquals(p, p.offerOn(100))
    }

    @Test
    fun aDateInTheFutureIsTreatedAsOld() {
        // The phone's date was moved back: never fill in a price from "tomorrow".
        val p = SavedPrice(9_850, 101)
        assertNull(p.fillOn(100))
        assertEquals(p, p.offerOn(100))
    }

    @Test
    fun aNewPriceIsRememberedWithToday() {
        assertEquals(SavedPrice(10_000, 100), SavedPrice.after(null, 10_000, 100))
        assertEquals(SavedPrice(10_000, 100), SavedPrice.after(SavedPrice(9_850, 99), 10_000, 100))
    }

    @Test
    fun choosingTheOldPriceKeepsItsOldDate() {
        val old = SavedPrice(9_850, 99)
        assertEquals(old, SavedPrice.after(old, 9_850, 100))
    }

    @Test
    fun zeroIsNeverRemembered() {
        val old = SavedPrice(9_850, 99)
        assertEquals(old, SavedPrice.after(old, 0, 100))
        assertNull(SavedPrice.after(null, 0, 100))
        assertNull(SavedPrice(0, 100).fillOn(100))
    }
}
