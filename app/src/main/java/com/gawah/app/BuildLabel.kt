package com.gawah.app

/** Plain Kotlin, no Android imports, so it runs in unit tests. */
object BuildLabel {
    /** Short commit ID for the screen: 7 hex chars, or "local" when unknown. */
    fun shortSha(raw: String?): String {
        val s = raw?.trim().orEmpty()
        if (s.isEmpty() || s.length < 7) return "local"
        if (!s.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) return "local"
        return s.take(7).lowercase()
    }
}
