package com.gawah.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 3: the five checks, the RBI limits, the effect line, the question and the headline.
 * Weights are whole milligrams and money whole rupees in every test.
 */
class ChecksTest {

    private val record = Sample.record // 22 carat from the hallmark
    private val sameCarat = Sample.paper.copy(carat = Entry.Value(22)) // everything matches

    private fun v(c: Int) = Entry.Value(c)

    // ---------- The sample from the brief ----------

    @Test fun sampleFullOutcome() {
        val o = Checks.run(record, Sample.paper)
        assertEquals(Headline.Differs, o.headline)
        assertEquals(1, o.differCount)
        assertEquals(listOf(Verdict.Match, Verdict.Match, Verdict.Different, Verdict.Match, Verdict.Match),
            o.checks.map { it.verdict })
        assertEquals(Ask.Purity(22, 20, true), o.ask)
        assertEquals(15_455L, o.effectRupees)
        val limit = o.check(CheckId.LoanLimit).numbers
        assertEquals(154_545L, limit["limit"])
        assertEquals(85L, limit["percent"])
    }

    @Test fun everythingMatches() {
        val o = Checks.run(record, sameCarat)
        assertEquals(Headline.AllMatch, o.headline)
        assertEquals(0, o.differCount)
        assertNull(o.ask)
        assertNull(o.effectRupees)
    }

    // ---------- Never default to Match ----------

    @Test fun emptyPaperIsNeverMatch() {
        val o = Checks.run(record, Paper())
        assertTrue(o.checks.none { it.verdict == Verdict.Match })
        assertTrue(o.checks.all { it.verdict == Verdict.CantTell })
        assertEquals(Headline.SomeCantTell, o.headline)
    }

    // ---------- 1. Every entry is there ----------

    @Test fun entryNotOnPaperIsDifferent() {
        val r = Checks.entriesThere(Sample.paper.copy(stonesMg = Entry.NotOnPaper))
        assertEquals(Verdict.Different, r.verdict)
        assertEquals(listOf(PaperItem.Stones), r.items)
    }

    @Test fun noPhotoIsDifferent() {
        val r = Checks.entriesThere(Sample.paper.copy(photo = Entry.Value(false)))
        assertEquals(Verdict.Different, r.verdict)
        assertEquals(listOf(PaperItem.Photo), r.items)
    }

    @Test fun unreadableEntryIsCantTell() {
        val r = Checks.entriesThere(Sample.paper.copy(carat = Entry.CantRead))
        assertEquals(Verdict.CantTell, r.verdict)
        assertEquals(listOf(PaperItem.Carat), r.items)
    }

    @Test fun absentWinsOverUnreadable() {
        val r = Checks.entriesThere(Sample.paper.copy(netMg = Entry.NotOnPaper, grossMg = Entry.CantRead))
        assertEquals(Verdict.Different, r.verdict)
        assertEquals(listOf(PaperItem.Net), r.items)
    }

    // ---------- 2. Weights add up ----------

    @Test fun weightsWithinFiftyMgMatch() {
        assertEquals(Verdict.Match, Checks.weightsAddUp(Sample.paper.copy(netMg = v(20_050))).verdict)
        assertEquals(Verdict.Match, Checks.weightsAddUp(Sample.paper.copy(netMg = v(19_950))).verdict)
    }

    @Test fun weightsOffByFiftyOneMgDiffer() {
        assertEquals(Verdict.Different, Checks.weightsAddUp(Sample.paper.copy(netMg = v(20_051))).verdict)
        assertEquals(Verdict.Different, Checks.weightsAddUp(Sample.paper.copy(netMg = v(19_949))).verdict)
    }

    @Test fun weightsUseWholeMilligrams() {
        // 0.1 + 0.2 style float errors cannot happen: 21.3 - 1.2 = 20.1 exactly.
        val r = Checks.weightsAddUp(Sample.paper.copy(grossMg = v(21_300), stonesMg = v(1_200), netMg = v(20_100)))
        assertEquals(Verdict.Match, r.verdict)
        assertEquals(20_100L, r.numbers["expectedNetMg"])
    }

    @Test fun stonesEqualToGrossIsDifferent() {
        val p = Sample.paper.copy(grossMg = v(21_200), stonesMg = v(21_200), netMg = v(0))
        assertEquals(Verdict.Different, Checks.weightsAddUp(p).verdict)
    }

    @Test fun stonesHeavierThanGrossIsDifferent() {
        val p = Sample.paper.copy(stonesMg = v(25_000))
        assertEquals(Verdict.Different, Checks.weightsAddUp(p).verdict)
    }

    @Test fun noStonesIsFine() {
        val p = Sample.paper.copy(stonesMg = v(0), netMg = v(21_200))
        assertEquals(Verdict.Match, Checks.weightsAddUp(p).verdict)
    }

    @Test fun missingWeightIsCantTell() {
        assertEquals(Verdict.CantTell, Checks.weightsAddUp(Sample.paper.copy(stonesMg = Entry.CantRead)).verdict)
        assertEquals(Verdict.CantTell, Checks.weightsAddUp(Sample.paper.copy(netMg = Entry.NotOnPaper)).verdict)
        assertEquals(Verdict.CantTell, Checks.weightsAddUp(Sample.paper.copy(grossMg = Entry.NotRead)).verdict)
    }

    // ---------- 3. Purity against your record ----------

    @Test fun purityNoRecordIsCantTell() {
        assertEquals(Verdict.CantTell, Checks.purity(null, Sample.paper).verdict)
    }

    @Test fun purityNotSureIsCantTell() {
        val notSure = record.copy(carat = null)
        assertEquals(Verdict.CantTell, Checks.purity(notSure, Sample.paper).verdict)
        val o = Checks.run(notSure, Sample.paper)
        assertEquals(Headline.SomeCantTell, o.headline)
        assertNull(o.effectRupees)
        assertNull(o.ask)
    }

    @Test fun purityPaperUnreadableIsCantTell() {
        assertEquals(Verdict.CantTell, Checks.purity(record, Sample.paper.copy(carat = Entry.CantRead)).verdict)
    }

    @Test fun paperCaratHigherDiffersButNoEffectLine() {
        val o = Checks.run(record.copy(carat = 18), sameCarat)
        assertEquals(Verdict.Different, o.check(CheckId.Purity).verdict)
        assertEquals(Ask.Purity(18, 22, true), o.ask)
        assertNull(o.effectRupees)
    }

    // ---------- 4. Loan within RBI's limit ----------

    @Test fun tierEdges() {
        assertEquals(85, RbiLimits.percentFor(1))
        assertEquals(85, RbiLimits.percentFor(250_000))
        assertEquals(80, RbiLimits.percentFor(250_001))
        assertEquals(80, RbiLimits.percentFor(500_000))
        assertEquals(75, RbiLimits.percentFor(500_001))
        assertEquals(75, RbiLimits.percentFor(5_000_000))
    }

    private fun loanPaper(netMg: Int, loan: Long) =
        sameCarat.copy(grossMg = v(netMg + 1_200), netMg = v(netMg), loanRupees = Entry.Value(loan))

    @Test fun tier85ExactLimitMatches() {
        // 20 g x 10,000 = 2,00,000 of gold; 85% = 1,70,000.
        assertEquals(Verdict.Match, Checks.loanLimit(loanPaper(20_000, 170_000)).verdict)
        assertEquals(Verdict.Different, Checks.loanLimit(loanPaper(20_000, 170_001)).verdict)
    }

    @Test fun tier80Edges() {
        // 50 g = 5,00,000 of gold; a loan above 2.5 lakh uses 80% = 4,00,000.
        val r = Checks.loanLimit(loanPaper(50_000, 250_001))
        assertEquals(80L, r.numbers["percent"])
        assertEquals(400_000L, r.numbers["limit"])
        assertEquals(Verdict.Match, Checks.loanLimit(loanPaper(50_000, 400_000)).verdict)
        assertEquals(Verdict.Different, Checks.loanLimit(loanPaper(50_000, 400_001)).verdict)
    }

    @Test fun tier75Edges() {
        // 100 g = 10,00,000 of gold; a loan above 5 lakh uses 75% = 7,50,000.
        val r = Checks.loanLimit(loanPaper(100_000, 500_001))
        assertEquals(75L, r.numbers["percent"])
        assertEquals(750_000L, r.numbers["limit"])
        assertEquals(Verdict.Match, Checks.loanLimit(loanPaper(100_000, 750_000)).verdict)
        assertEquals(Verdict.Different, Checks.loanLimit(loanPaper(100_000, 750_001)).verdict)
    }

    @Test fun loanAtFiveLakhStillUses80() {
        // 70 g = 7,00,000 of gold. At exactly 5 lakh the limit is 80% = 5,60,000.
        val r = Checks.loanLimit(loanPaper(70_000, 500_000))
        assertEquals(80L, r.numbers["percent"])
        assertEquals(Verdict.Match, r.verdict)
    }

    @Test fun limitRoundsDownToWholeRupees() {
        // 20 carat: 1,54,545.45 -> 1,54,545.
        val p = Sample.paper.copy(loanRupees = Entry.Value(154_545L))
        assertEquals(Verdict.Match, Checks.loanLimit(p).verdict)
        assertEquals(Verdict.Different, Checks.loanLimit(p.copy(loanRupees = Entry.Value(154_546L))).verdict)
    }

    @Test fun noPriceIsCantTell() {
        val o = Checks.run(record, Sample.paper.copy(pricePerGram = null))
        assertEquals(Verdict.CantTell, o.check(CheckId.LoanLimit).verdict)
        assertNull(o.effectRupees) // no price, no effect line
        assertEquals(Verdict.CantTell, Checks.loanLimit(Sample.paper.copy(pricePerGram = 0)).verdict)
    }

    @Test fun limitNeedsNetCaratAndLoan() {
        assertEquals(Verdict.CantTell, Checks.loanLimit(Sample.paper.copy(netMg = Entry.CantRead)).verdict)
        assertEquals(Verdict.CantTell, Checks.loanLimit(Sample.paper.copy(carat = Entry.NotOnPaper)).verdict)
        assertEquals(Verdict.CantTell, Checks.loanLimit(Sample.paper.copy(loanRupees = Entry.NotRead)).verdict)
    }

    // ---------- 5. Every entry could be read ----------

    @Test fun cantReadMakesCheckFiveCantTell() {
        val r = Checks.allReadable(Sample.paper.copy(loanRupees = Entry.CantRead))
        assertEquals(Verdict.CantTell, r.verdict)
        assertEquals(listOf(PaperItem.Loan), r.items)
    }

    @Test fun notOnPaperIsNotAReadingProblem() {
        assertEquals(Verdict.Match, Checks.allReadable(Sample.paper.copy(stonesMg = Entry.NotOnPaper)).verdict)
    }

    // ---------- Effect line ----------

    @Test fun effectUsesTheSamePercentage() {
        // Loan above 2.5 lakh: both limits at 80%. 50 g: 22K 4,00,000, 20K 3,63,636 -> 36,364.
        val p = loanPaper(50_000, 300_000).copy(carat = v(20))
        assertEquals(36_364L, Checks.run(record, p).effectRupees)
    }

    // ---------- Which question to ask ----------

    @Test fun askPurityBeforeWeights() {
        val p = Sample.paper.copy(netMg = v(19_000), grossMg = v(21_200))
        assertEquals(Ask.Purity(22, 20, true), Checks.run(record, p).ask)
    }

    @Test fun askWeightsBeforeMissing() {
        val p = sameCarat.copy(netMg = v(19_000), photo = Entry.Value(false))
        assertEquals(Ask.Weights(20_000, 19_000), Checks.run(record, p).ask)
    }

    @Test fun askStonesEqualGross() {
        val p = sameCarat.copy(stonesMg = v(21_200), netMg = v(0))
        assertEquals(Ask.Stones(21_200, 21_200), Checks.run(record, p).ask)
    }

    @Test fun askMissingBeforeLimit() {
        val p = sameCarat.copy(photo = Entry.Value(false), loanRupees = Entry.Value(190_000L))
        val o = Checks.run(record, p)
        assertEquals(2, o.differCount)
        assertEquals(Ask.Missing(PaperItem.Photo), o.ask)
    }

    @Test fun askLimitWithRealNumbers() {
        val o = Checks.run(record, sameCarat.copy(loanRupees = Entry.Value(190_000L)))
        assertEquals(Ask.Limit(190_000L, 170_000L), o.ask)
    }

    @Test fun askAboutUnreadableEntryLast() {
        val o = Checks.run(record, sameCarat.copy(loanRupees = Entry.CantRead))
        assertEquals(Ask.Unclear(PaperItem.Loan), o.ask)
        assertEquals(Headline.SomeCantTell, o.headline)
    }

    @Test fun hallmarkFlagReachesTheQuestion() {
        val o = Checks.run(record.copy(caratFromHallmark = false), Sample.paper)
        assertEquals(Ask.Purity(22, 20, false), o.ask)
    }

    // ---------- Headline ----------

    @Test fun noRecordHeadlineComesFirst() {
        val o = Checks.run(null, Sample.paper.copy(netMg = v(10_000)))
        assertEquals(Headline.NoRecord, o.headline)
        assertNotEquals(0, o.differCount) // the weights still differ and are still listed
        assertEquals(Verdict.CantTell, o.check(CheckId.Purity).verdict)
    }

    @Test fun differCountCountsEveryDifferentCheck() {
        val p = Sample.paper.copy(netMg = v(19_000), photo = Entry.Value(false), loanRupees = Entry.Value(400_000L))
        val o = Checks.run(record, p)
        assertEquals(4, o.differCount) // entries, weights, purity, limit
        assertEquals(Headline.Differs, o.headline)
    }
}
