package com.gawah.app.core

/**
 * Loan-to-value limits for gold loans, by loan amount.
 *
 * These are the RBI limits for CONSUMPTION loans against gold
 * (RBI Directions on lending against gold and silver collateral, 2025):
 *   up to Rs 2.5 lakh          -> 85% of the gold's value
 *   above Rs 2.5 lakh to 5 lakh -> 80%
 *   above Rs 5 lakh            -> 75%
 * Keep every number here so they can be checked and changed in one place.
 */
object RbiLimits {
    const val TIER_1_MAX_RUPEES = 250_000L
    const val TIER_2_MAX_RUPEES = 500_000L

    const val TIER_1_PERCENT = 85
    const val TIER_2_PERCENT = 80
    const val TIER_3_PERCENT = 75

    /** The carat the gold price is quoted for. */
    const val PRICE_CARAT = 22

    fun percentFor(loanRupees: Long): Int = when {
        loanRupees <= TIER_1_MAX_RUPEES -> TIER_1_PERCENT
        loanRupees <= TIER_2_MAX_RUPEES -> TIER_2_PERCENT
        else -> TIER_3_PERCENT
    }

    /**
     * Most you can borrow, in whole rupees (rounded down):
     * net g x 22 carat price x (carat / 22) x percent.
     */
    fun limitRupees(netMg: Int, pricePerGram: Int, carat: Int, percent: Int): Long =
        netMg.toLong() * pricePerGram * carat * percent / (1000L * PRICE_CARAT * 100)
}
