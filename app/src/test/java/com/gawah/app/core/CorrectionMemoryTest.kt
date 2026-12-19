package com.gawah.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CorrectionMemoryTest {

    /** A line with one word per space, 10 px per letter, 20 px high. */
    private fun line(text: String, top: Int, left: Int = 0): OcrLine {
        val words = mutableListOf<OcrLine>()
        var x = left
        for (w in text.split(' ')) {
            words += OcrLine(w, x, top, x + w.length * 10, top + 20)
            x += (w.length + 1) * 10
        }
        return OcrLine(text, left, top, x - 10, top + 20, words)
    }

    private fun reading(vararg texts: String): Reading {
        val lines = texts.mapIndexed { i, t -> line(t, 100 + i * 60) }
        return Reading(PaperParser.parse(lines), lines)
    }

    private fun confirmed(loan: Long? = null, gross: Long? = null): Map<Field, Long?> =
        mapOf(Field.Carat to null, Field.Gross to gross, Field.Stones to null, Field.Net to null, Field.Loan to loan)

    private val cashAdvanced = Rule(Rule.Kind.Alias, Field.Loan, "cash advanced")

    @Test
    fun anUnknownLabelIsLearned() {
        val r = reading("Cash Advanced: Rs 6,70,000", "Gross weight 21.2 g")
        assertNull("the reader does not know this label", r.parsed.found[Field.Loan])
        assertEquals(setOf(cashAdvanced), CorrectionMemory.learn(r, confirmed(loan = 670_000)))
    }

    @Test
    fun aRuleIsUsedOnlyAfterTwoPapers() {
        val next = reading("Cash Advanced: Rs 3,10,000", "Gross weight 21.2 g")
        assertTrue(CorrectionMemory.suggest(next, mapOf(cashAdvanced to 1)).isEmpty())
        assertEquals(mapOf(Field.Loan to 310_000L), CorrectionMemory.suggest(next, mapOf(cashAdvanced to 2)))
    }

    @Test
    fun suggestingNeverChangesWhatWasRead() {
        val next = reading("Cash Advanced: Rs 3,10,000")
        val before = next.parsed
        CorrectionMemory.suggest(next, mapOf(cashAdvanced to 5))
        assertEquals(before, next.parsed)
        assertNull("not read stays not read", next.parsed.found[Field.Loan])
    }

    @Test
    fun aLabelRuleIsNotOfferedWhenTheEntryWasRead() {
        val r = reading("Loan amount Rs 1,00,000", "Cash Advanced: Rs 2,00,000")
        assertEquals(100_000L, r.parsed.found[Field.Loan]?.value)
        assertTrue(CorrectionMemory.suggest(r, mapOf(cashAdvanced to 5)).isEmpty())
    }

    @Test
    fun theRupeeSignReadAsSevenIsLearnedAndOffered() {
        val first = reading("Loan amount 76,70,000")
        assertNull("the reader refuses an amount that may start with the ₹ sign", first.parsed.found[Field.Loan])
        val rule = Rule(Rule.Kind.ExtraLeading, Field.Loan, "7")
        assertEquals(setOf(rule), CorrectionMemory.learn(first, confirmed(loan = 670_000)))
        val next = reading("Loan amount 75,10,000")
        assertEquals(mapOf(Field.Loan to 510_000L), CorrectionMemory.suggest(next, mapOf(rule to 2)))
    }

    @Test
    fun theGramUnitReadAsEightIsLearnedAndOffered() {
        val first = reading("Gross weight 10.18 g")
        assertEquals(10_180L, first.parsed.found[Field.Gross]?.value)
        val rule = Rule(Rule.Kind.ExtraTrailing, Field.Gross, "8")
        assertEquals(setOf(rule), CorrectionMemory.learn(first, confirmed(gross = 10_100)))
        assertEquals(mapOf(Field.Gross to 12_400L), CorrectionMemory.suggest(reading("Gross weight 12.48 g"), mapOf(rule to 2)))
        assertTrue("no 8 at the end: nothing to offer", CorrectionMemory.suggest(reading("Gross weight 12.5 g"), mapOf(rule to 2)).isEmpty())
    }

    @Test
    fun otherFiguresAreNeverLearnedAsTheLoan() {
        val r = reading("Eligible Amount: Rs 9,00,000", "Market Value: Rs 12,00,000")
        assertTrue(CorrectionMemory.learn(r, confirmed(loan = 900_000)).none { it.kind == Rule.Kind.Alias })
    }

    @Test
    fun aValueReadRightTeachesNothing() {
        val r = reading("Loan amount Rs 1,00,000", "Gross weight 21.2 g")
        assertTrue(CorrectionMemory.learn(r, confirmed(loan = 100_000, gross = 21_200)).isEmpty())
    }

    @Test
    fun twoDifferentLabelsForOneValueTeachNothing() {
        val r = reading("Cash Advanced: Rs 5,00,000", "Amt Handed: Rs 5,00,000")
        assertTrue(CorrectionMemory.learn(r, confirmed(loan = 500_000)).isEmpty())
    }

    @Test
    fun aLabelTheReaderKnowsIsNotLearned() {
        // The reader knows "loan"; it missed the value for another reason, so no label is learned.
        val r = reading("Loan amount", "Amount Rs 2,00,000")
        assertTrue(CorrectionMemory.learn(r, confirmed(loan = 200_000)).none { it.kind == Rule.Kind.Alias && it.key.contains("loan") })
    }

    @Test
    fun rulesSurviveBeingStored() {
        for (r in listOf(cashAdvanced, Rule(Rule.Kind.ExtraLeading, Field.Loan, "7"), Rule(Rule.Kind.ExtraTrailing, Field.Net, "8"))) {
            assertEquals(r, Rule.fromId(r.id()))
        }
        assertNull(Rule.fromId("nonsense"))
        assertNull(Rule.fromId("Alias|Nothing|x"))
    }

    @Test
    fun weightsAreWrittenAsOnPaper() {
        assertEquals("21.2", CorrectionMemory.written(Field.Gross, 21_200))
        assertEquals("21.0", CorrectionMemory.written(Field.Gross, 21_000))
        assertEquals("0.25", CorrectionMemory.written(Field.Stones, 250))
        assertEquals("670000", CorrectionMemory.written(Field.Loan, 670_000))
    }
}
