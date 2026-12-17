package com.gawah.app.core

/** Only three answers, ever. The app never says the lender is wrong. */
enum class Verdict { Match, Different, CantTell }

enum class CheckId { EntriesThere, WeightsAddUp, Purity, LoanLimit, AllReadable }

/** The entries check 1 requires, plus the loan (asked about when unreadable). */
enum class PaperItem { Carat, Gross, Stones, Net, Photo, Loan }

data class CheckResult(
    val id: CheckId,
    val verdict: Verdict,
    /** The numbers the check used, for showing and testing. Weights in mg, money in rupees. */
    val numbers: Map<String, Long> = emptyMap(),
    /** Entries that are absent (check 1) or unreadable (check 5). */
    val items: List<PaperItem> = emptyList(),
)

/** The one question to ask aloud, filled with the user's real numbers. */
sealed interface Ask {
    data class Purity(val recordCarat: Int, val paperCarat: Int, val fromHallmark: Boolean) : Ask
    data class Weights(val expectedNetMg: Int, val writtenNetMg: Int) : Ask
    /** Stones written as heavy as (or heavier than) the whole piece. */
    data class Stones(val stonesMg: Int, val grossMg: Int) : Ask
    /** The entry is not on the paper. */
    data class Missing(val item: PaperItem) : Ask
    /** The entry is on the paper but could not be read. */
    data class Unclear(val item: PaperItem) : Ask
    data class Limit(val loanRupees: Long, val limitRupees: Long) : Ask
}

enum class Headline { Differs, AllMatch, SomeCantTell, NoRecord }

data class Outcome(
    val checks: List<CheckResult>,
    val headline: Headline,
    val differCount: Int,
    val ask: Ask?,
    /** "This can lower the most you can borrow by ..." in rupees, or null when it must not be shown. */
    val effectRupees: Long?,
) {
    fun check(id: CheckId): CheckResult = checks.first { it.id == id }
}

object Checks {
    /** Weights add up within 0.05 g. */
    const val WEIGHT_TOLERANCE_MG = 50

    // ---- 1. Every entry is there ----
    fun entriesThere(p: Paper): CheckResult {
        val entries = listOf(
            PaperItem.Carat to p.carat, PaperItem.Gross to p.grossMg, PaperItem.Stones to p.stonesMg,
            PaperItem.Net to p.netMg, PaperItem.Photo to p.photo,
        )
        val absent = entries.filter { (_, e) -> e == Entry.NotOnPaper || e == Entry.Value(false) }.map { it.first }
        val unreadable = entries.filter { (_, e) -> e == Entry.CantRead || e == Entry.NotRead }.map { it.first }
        return when {
            absent.isNotEmpty() -> CheckResult(CheckId.EntriesThere, Verdict.Different, items = absent)
            unreadable.isNotEmpty() -> CheckResult(CheckId.EntriesThere, Verdict.CantTell, items = unreadable)
            else -> CheckResult(CheckId.EntriesThere, Verdict.Match)
        }
    }

    // ---- 2. Weights add up: gross - stones = net, within 0.05 g, in whole mg ----
    fun weightsAddUp(p: Paper): CheckResult {
        val g = p.grossMg.valueOrNull()
        val s = p.stonesMg.valueOrNull()
        val n = p.netMg.valueOrNull()
        if (g == null || s == null || n == null) return CheckResult(CheckId.WeightsAddUp, Verdict.CantTell)
        val expected = g - s
        val nums = mapOf("grossMg" to g.toLong(), "stonesMg" to s.toLong(), "netMg" to n.toLong(), "expectedNetMg" to expected.toLong())
        // Stones as heavy as the whole piece cannot be right on any paper.
        if (s >= g) return CheckResult(CheckId.WeightsAddUp, Verdict.Different, nums)
        val ok = kotlin.math.abs(expected - n) <= WEIGHT_TOLERANCE_MG
        return CheckResult(CheckId.WeightsAddUp, if (ok) Verdict.Match else Verdict.Different, nums)
    }

    // ---- 3. Purity against your record ----
    fun purity(record: HomeRecord?, p: Paper): CheckResult {
        val paper = p.carat.valueOrNull()
        val mine = record?.carat
        if (paper == null || mine == null) return CheckResult(CheckId.Purity, Verdict.CantTell)
        val nums = mapOf("recordCarat" to mine.toLong(), "paperCarat" to paper.toLong())
        return CheckResult(CheckId.Purity, if (paper == mine) Verdict.Match else Verdict.Different, nums)
    }

    // ---- 4. Loan is within RBI's limit ----
    fun loanLimit(p: Paper): CheckResult {
        val net = p.netMg.valueOrNull()
        val carat = p.carat.valueOrNull()
        val loan = p.loanRupees.valueOrNull()
        val price = p.pricePerGram
        if (net == null || carat == null || loan == null || price == null || price <= 0) {
            return CheckResult(CheckId.LoanLimit, Verdict.CantTell)
        }
        val pct = RbiLimits.percentFor(loan)
        val limit = RbiLimits.limitRupees(net, price, carat, pct)
        val nums = mapOf("loan" to loan, "limit" to limit, "percent" to pct.toLong(), "price" to price.toLong())
        return CheckResult(CheckId.LoanLimit, if (loan <= limit) Verdict.Match else Verdict.Different, nums)
    }

    // ---- 5. Every entry could be read ----
    fun allReadable(p: Paper): CheckResult {
        val entries = listOf(
            PaperItem.Carat to p.carat, PaperItem.Gross to p.grossMg, PaperItem.Stones to p.stonesMg,
            PaperItem.Net to p.netMg, PaperItem.Loan to p.loanRupees, PaperItem.Photo to p.photo,
        )
        val bad = entries.filter { (_, e) -> e == Entry.CantRead || e == Entry.NotRead }.map { it.first }
        return if (bad.isEmpty()) CheckResult(CheckId.AllReadable, Verdict.Match)
        else CheckResult(CheckId.AllReadable, Verdict.CantTell, items = bad)
    }

    /**
     * Effect line: limit at the recorded carat minus limit at the paper carat, same percentage.
     * Only when purity differs, the paper carat is the lower one, and a price was entered.
     */
    fun effect(record: HomeRecord?, p: Paper, purity: CheckResult): Long? {
        if (purity.verdict != Verdict.Different) return null
        val mine = record?.carat ?: return null
        val paper = p.carat.valueOrNull() ?: return null
        if (paper >= mine) return null
        val price = p.pricePerGram?.takeIf { it > 0 } ?: return null
        val net = p.netMg.valueOrNull() ?: return null
        val loan = p.loanRupees.valueOrNull() ?: return null
        val pct = RbiLimits.percentFor(loan)
        return RbiLimits.limitRupees(net, price, mine, pct) - RbiLimits.limitRupees(net, price, paper, pct)
    }

    fun run(record: HomeRecord?, p: Paper): Outcome {
        val c1 = entriesThere(p)
        val c2 = weightsAddUp(p)
        val c3 = purity(record, p)
        val c4 = loanLimit(p)
        val c5 = allReadable(p)
        val all = listOf(c1, c2, c3, c4, c5)
        val differ = all.count { it.verdict == Verdict.Different }

        // Questions by priority: purity, weights, missing entry, loan limit; then an unreadable entry.
        val ask: Ask? = when {
            c3.verdict == Verdict.Different ->
                Ask.Purity(record!!.carat!!, p.carat.valueOrNull()!!, record.caratFromHallmark)
            c2.verdict == Verdict.Different -> {
                val n = c2.numbers.mapValues { it.value.toInt() }
                if (n.getValue("stonesMg") >= n.getValue("grossMg")) Ask.Stones(n.getValue("stonesMg"), n.getValue("grossMg"))
                else Ask.Weights(n.getValue("expectedNetMg"), n.getValue("netMg"))
            }
            c1.verdict == Verdict.Different -> Ask.Missing(c1.items.first())
            c4.verdict == Verdict.Different -> Ask.Limit(c4.numbers.getValue("loan"), c4.numbers.getValue("limit"))
            c5.verdict == Verdict.CantTell -> Ask.Unclear(c5.items.first())
            else -> null
        }

        val headline = when {
            record == null -> Headline.NoRecord
            differ > 0 -> Headline.Differs
            all.any { it.verdict == Verdict.CantTell } -> Headline.SomeCantTell
            else -> Headline.AllMatch
        }
        return Outcome(all, headline, differ, ask, effect(record, p, c3))
    }
}
