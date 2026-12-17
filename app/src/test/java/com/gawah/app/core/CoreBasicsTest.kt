package com.gawah.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** First tests for the Phase 2 core. Phase 3 adds the full set for the five checks. */
class CoreBasicsTest {

    @Test fun sampleGivesOnlyPurityDifferent() {
        val o = Checks.run(Sample.record, Sample.paper)
        assertEquals(Headline.Differs, o.headline)
        assertEquals(1, o.differCount)
        assertEquals(Verdict.Match, o.check(CheckId.EntriesThere).verdict)
        assertEquals(Verdict.Match, o.check(CheckId.WeightsAddUp).verdict)
        assertEquals(Verdict.Different, o.check(CheckId.Purity).verdict)
        assertEquals(Verdict.Match, o.check(CheckId.LoanLimit).verdict)
        assertEquals(Verdict.Match, o.check(CheckId.AllReadable).verdict)
        assertEquals(Ask.Purity(22, 20, true), o.ask)
    }

    @Test fun sampleLimitsAndEffect() {
        assertEquals(170_000L, RbiLimits.limitRupees(20_000, 10_000, 22, 85))
        assertEquals(154_545L, RbiLimits.limitRupees(20_000, 10_000, 20, 85))
        assertEquals(15_455L, Checks.run(Sample.record, Sample.paper).effectRupees)
    }

    @Test fun formats() {
        assertEquals("₹1,50,000", Format.rupees(150_000))
        assertEquals("12,34,567", Format.indian(1_234_567))
        assertEquals("999", Format.indian(999))
        assertEquals("21.2", Format.grams(21_200))
        assertEquals("21.25", Format.grams(21_250))
        assertEquals("20.0", Format.grams(20_000))
    }

    @Test fun parsesSampleLinesSplitAcrossTheRow() {
        val lines = listOf(
            OcrLine("Gold loan certificate", 90, 90, 750, 160),
            OcrLine("Purity", 90, 330, 230, 390), OcrLine("20K", 1010, 335, 1110, 390),
            OcrLine("Gross weight", 90, 450, 390, 510), OcrLine("21.2 g", 975, 455, 1110, 510),
            OcrLine("Stones", 90, 570, 250, 630), OcrLine("1.2 g", 1000, 575, 1110, 630),
            OcrLine("Net weight", 90, 690, 350, 750), OcrLine("2O.0 g", 960, 695, 1110, 750),
            OcrLine("Loan amount", 90, 810, 390, 870), OcrLine("Rs 1,50,000", 840, 815, 1110, 870),
            OcrLine("Photo of the gold: attached", 90, 990, 730, 1050),
        )
        val p = PaperParser.parse(lines)
        assertEquals(5, p.count)
        assertEquals(20L, p.found.getValue(Field.Carat).value)
        assertEquals(21_200L, p.found.getValue(Field.Gross).value)
        assertEquals(1_200L, p.found.getValue(Field.Stones).value)
        assertEquals(20_000L, p.found.getValue(Field.Net).value)
        assertEquals(150_000L, p.found.getValue(Field.Loan).value)
        assertEquals(true, p.photo)
    }

    @Test fun finenessAndConflicts() {
        assertEquals(22, PaperParser.carat("22K916"))
        assertEquals(20, PaperParser.carat("Fineness 833"))
        assertNull(PaperParser.carat("22K 750")) // two readings -> not read
        assertNull(PaperParser.milligrams("1,2 g")) // 1.2 or 12 -> not read
    }

    /** The exact lines the reader gave on the emulator: "g" came back as "9". */
    @Test fun gramUnitReadAsNine() {
        val lines = listOf(
            OcrLine("Purity", 94, 337, 224, 386), OcrLine("20K", 1017, 340, 1107, 380),
            OcrLine("Gross weight", 91, 453, 391, 508), OcrLine("21.2 g", 977, 459, 1107, 511),
            OcrLine("Stones", 93, 578, 245, 619), OcrLine("1.2 9", 1000, 577, 1108, 630),
            OcrLine("Net weight", 94, 698, 348, 746), OcrLine("20.0 g", 961, 696, 1108, 750),
            OcrLine("Loan amount", 93, 819, 390, 858), OcrLine("Rs 1,50,000", 840, 816, 1106, 868),
        )
        val p = PaperParser.parse(lines)
        assertEquals(5, p.count)
        assertEquals(1_200L, p.found.getValue(Field.Stones).value)
        assertEquals(21_250, PaperParser.milligrams("21.25 9m"))
        assertNull(PaperParser.milligrams("12 9")) // no decimal point: could be two numbers -> not read
        assertNull(PaperParser.milligrams("1.2 9 3")) // not at the end -> not read
    }
}
