package com.gawah.app.core

/** One value from the lender's paper, as the user confirmed it. Plain Kotlin. */
sealed interface Entry<out T> {
    /** Read (or typed) and confirmed. */
    data class Value<T>(val value: T) : Entry<T>

    /** The paper does not have this entry at all. */
    data object NotOnPaper : Entry<Nothing>

    /** The entry is on the paper but nobody can read it. */
    data object CantRead : Entry<Nothing>

    /** Not read yet. Must be filled or marked before checking. */
    data object NotRead : Entry<Nothing>
}

fun <T> Entry<T>.valueOrNull(): T? = (this as? Entry.Value<T>)?.value

/** The five entries the scanner looks for, in the order the paper usually lists them. */
enum class Field { Carat, Gross, Stones, Net, Loan }

/**
 * What the paper says, after the user confirmed it.
 * Weights are whole milligrams, money is whole rupees: no floating point.
 */
data class Paper(
    val carat: Entry<Int> = Entry.NotRead,
    val grossMg: Entry<Int> = Entry.NotRead,
    val stonesMg: Entry<Int> = Entry.NotRead,
    val netMg: Entry<Int> = Entry.NotRead,
    val loanRupees: Entry<Long> = Entry.NotRead,
    val photo: Entry<Boolean> = Entry.NotRead,
    /** Today's 22 carat price per gram, typed by the user. Null when not typed. */
    val pricePerGram: Int? = null,
) {
    /** Paper entries still waiting to be filled or marked. The price is optional, so it is never pending. */
    fun pending(): List<String> = buildList {
        if (carat == Entry.NotRead) add("carat")
        if (grossMg == Entry.NotRead) add("gross")
        if (stonesMg == Entry.NotRead) add("stones")
        if (netMg == Entry.NotRead) add("net")
        if (loanRupees == Entry.NotRead) add("loan")
        if (photo == Entry.NotRead) add("photo")
    }
}

/** The user's own record of the gold, made at home. */
data class HomeRecord(
    /** Null means "Not sure". */
    val carat: Int?,
    val grossMg: Int,
    val stonesMg: Int,
    /** True when the carat was typed from a hallmark photo, so the question can say "The hallmark says". */
    val caratFromHallmark: Boolean,
) {
    val netMg: Int get() = grossMg - stonesMg
}

object Sample {
    /** Sample record: 22 carat, 21.2 g with 1.2 g of stones. */
    val record = HomeRecord(carat = 22, grossMg = 21_200, stonesMg = 1_200, caratFromHallmark = true)

    /** Sample paper: 20 carat, 21.2 g, 1.2 g stones, 20.0 g net, loan 1,50,000, photo present, price 10,000. */
    val paper = Paper(
        carat = Entry.Value(20),
        grossMg = Entry.Value(21_200),
        stonesMg = Entry.Value(1_200),
        netMg = Entry.Value(20_000),
        loanRupees = Entry.Value(150_000L),
        photo = Entry.Value(true),
        pricePerGram = 10_000,
    )
}
