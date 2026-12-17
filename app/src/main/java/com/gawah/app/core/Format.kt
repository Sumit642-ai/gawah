package com.gawah.app.core

/** Number formatting with Latin digits, whatever the language. Plain Kotlin. */
object Format {
    /** 21200 -> "21.2", 21250 -> "21.25", 20000 -> "20.0". Rounded to 10 mg. */
    fun grams(mg: Int): String {
        val sign = if (mg < 0) "-" else ""
        val cg = (kotlin.math.abs(mg) + 5) / 10 // centigrams
        val whole = cg / 100
        val frac = cg % 100
        return if (frac % 10 == 0) "$sign$whole.${frac / 10}" else "$sign$whole.${frac.toString().padStart(2, '0')}"
    }

    /** Indian grouping: 150000 -> "1,50,000", 1234567 -> "12,34,567". */
    fun indian(n: Long): String {
        val neg = n < 0
        val s = kotlin.math.abs(n).toString()
        if (s.length <= 3) return (if (neg) "-" else "") + s
        val last3 = s.takeLast(3)
        val rest = s.dropLast(3)
        val groups = rest.reversed().chunked(2).joinToString(",").reversed()
        return (if (neg) "-" else "") + groups + "," + last3
    }

    fun rupees(n: Long): String = "₹" + indian(n)
}
