package com.gawah.app.core

/**
 * The last 22 carat gold price the person typed, and the day it was typed (days since 1 Jan 1970).
 * Gold prices change every day, so an old price is never used without the person choosing it.
 */
data class SavedPrice(val rupees: Long, val day: Long) {

    /** Filled in by itself only on the day it was typed. */
    fun fillOn(today: Long): Long? = rupees.takeIf { day == today && rupees > 0 }

    /** On any other day (or if the phone's date was changed), only offered, with its date. */
    fun offerOn(today: Long): SavedPrice? = takeIf { day != today && rupees > 0 }

    companion object {
        /**
         * What to remember after the person sets the price to [typed] on [today]. Choosing the old
         * price again keeps its old date, so it is still shown as old the next time.
         */
        fun after(old: SavedPrice?, typed: Long, today: Long): SavedPrice? = when {
            typed <= 0 -> old
            old != null && old.rupees == typed && old.day != today -> old
            else -> SavedPrice(typed, today)
        }
    }
}
