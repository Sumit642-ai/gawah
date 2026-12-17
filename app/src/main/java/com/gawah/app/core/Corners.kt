package com.gawah.app.core

/** Corner rule from the design: inner corner = outer corner minus the gap. Plain Kotlin. */
object Corners {
    const val CARD = 36
    const val GAP = 10
    val INNER = inner(CARD, GAP) // 26

    fun inner(outer: Int, gap: Int): Int = (outer - gap).coerceAtLeast(0)
}

/** Values shown on the wheels, kept as whole numbers so no floating point creeps in. Plain Kotlin. */
object WheelValues {
    /** Carat choices. NOT_SURE is the last entry. */
    val CARATS: List<Int?> = listOf(14, 18, 20, 22, 24, null)

    /** Tenths of a gram, e.g. 212 -> "21.2". */
    fun tenths(t: Int): String = "${t / 10}.${t % 10}"

    /** Stones may never reach the full weight: largest allowed stones value, in tenths. */
    fun maxStones(weightTenths: Int): Int = (weightTenths - 1).coerceAtLeast(0)

    /** Gold without stones, in tenths. */
    fun net(weightTenths: Int, stonesTenths: Int): Int = weightTenths - stonesTenths.coerceAtMost(maxStones(weightTenths))
}
