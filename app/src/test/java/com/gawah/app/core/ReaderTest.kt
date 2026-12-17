package com.gawah.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

/** Phase 4: label and value variants, columns, tilt, and the reading-test scoring. */
class ReaderTest {

    private fun line(text: String, l: Int, t: Int, r: Int, b: Int) = OcrLine(text, l, t, r, b)

    /** Words laid out left to right on one row, [gaps] in pixels before each word after the first. */
    private fun row(top: Int, h: Int, vararg words: Pair<String, Int>): OcrLine {
        var x = 80
        val ws = words.mapIndexed { i, (w, gap) ->
            if (i > 0) x += gap
            val width = w.length * h / 2
            OcrLine(w, x, top, x + width, top + h).also { x += width }
        }
        return OcrLine(ws.joinToString(" ") { it.text }, ws.first().left, top, ws.last().right, top + h, ws)
    }

    // ---------- values ----------

    @Test fun moneyFormats() {
        assertEquals(150_000L, PaperParser.valueFor(Field.Loan, "Rs. 1,50,000/-"))
        assertEquals(150_000L, PaperParser.valueFor(Field.Loan, "Rs.1,50,000"))
        assertEquals(150_000L, PaperParser.valueFor(Field.Loan, "₹1,50,000"))
        assertEquals(150_000L, PaperParser.valueFor(Field.Loan, "₹ 1,50,000.00"))
        assertEquals(150_000L, PaperParser.valueFor(Field.Loan, "INR 150000"))
    }

    @Test fun weightUnits() {
        listOf("21.2 g", "21.20 gm", "21.200 gms", "21.2 grams", "21.2g", "21.2 9rams").forEach {
            assertEquals(it, 21_200L, PaperParser.valueFor(Field.Gross, it))
        }
    }

    @Test fun purityWritings() {
        assertEquals(22L, PaperParser.valueFor(Field.Carat, "91.6%"))
        assertEquals(18L, PaperParser.valueFor(Field.Carat, "75.0%"))
        assertEquals(22L, PaperParser.valueFor(Field.Carat, "22 Carat (916)"))
        assertEquals(20L, PaperParser.valueFor(Field.Carat, "22 KT".replace("22", "20")))
        assertNull(PaperParser.valueFor(Field.Carat, "21.6")) // not a purity
    }

    @Test fun stonesNil() {
        assertEquals(0L, PaperParser.valueFor(Field.Stones, "Nil"))
        assertNull(PaperParser.valueFor(Field.Gross, "Nil")) // only stones can be nil
    }

    @Test fun numbersThatAreNotEntries() {
        assertNull(PaperParser.valueFor(Field.Loan, "slip No. 4521"))
        assertNull(PaperParser.valueFor(Field.Loan, "Account 123456"))
        assertNull(PaperParser.valueFor(Field.Gross, "Date: 14/11/2025"))
    }

    @Test fun titleWithANumberIsNotTheLoan() {
        val p = PaperParser.parse(listOf(
            line("Gold loan slip No. 4521", 80, 60, 700, 120),
            line("Sample, not a real document", 80, 150, 600, 190),
            line("Loan amount: Rs 1,91,000", 80, 400, 700, 450),
        ))
        assertEquals(191_000L, p.found.getValue(Field.Loan).value)
    }

    /** big003, big045 on the emulator: the reader has no ₹ sign and reads it as 7 or 1. */
    @Test fun rupeeSignReadAsADigitIsNotRead() {
        assertNull(PaperParser.valueFor(Field.Loan, "Loan Amt.: 76,70,000.00"))
        assertNull(PaperParser.valueFor(Field.Loan, "I6,73,000"))
        assertNull(PaperParser.valueFor(Field.Loan, "7108500"))
        assertEquals(670_000L, PaperParser.valueFor(Field.Loan, "Rs. 6,70,000"))
        assertEquals(210_000L, PaperParser.valueFor(Field.Loan, "2,10,000"))
        assertEquals(1_670_000L, PaperParser.valueFor(Field.Loan, "INR 16,70,000"))
    }

    /** big084: "before" and "after deduction" are the gross and net weights, not the deduction. */
    @Test fun weightsBeforeAndAfterDeduction() {
        val p = PaperParser.parse(listOf(
            line("Wt. Before Deduction: 46.3 grams", 80, 100, 700, 140),
            line("Deduction Wt: 1.8 grams", 80, 200, 600, 240),
            line("Wt. After Deduction: 44.5 grams", 80, 300, 700, 340),
        ))
        assertEquals(46_300L, p.found[Field.Gross]?.value)
        assertEquals(1_800L, p.found[Field.Stones]?.value)
        assertEquals(44_500L, p.found[Field.Net]?.value)
    }

    /** big004, big054: a date or account line with a loan word, and what the gold could get, are not the loan. */
    @Test fun dateAccountAndEligibleAreNotTheLoan() {
        val p = PaperParser.parse(listOf(
            line("Sanction Date: 21/06/2024", 80, 100, 600, 140),
            line("Eligible Amount: INR 182000", 80, 180, 600, 220),
            line("Loan A/c No.", 80, 300, 400, 340), line("GJC/0047/2291", 800, 300, 1100, 340),
            line("Loan Amount", 80, 400, 400, 440), line("Rs. 1,57,000/-", 800, 400, 1100, 440),
        ))
        assertEquals(157_000L, p.found[Field.Loan]?.value)
    }

    @Test fun otherLabelWords() {
        val p = PaperParser.parse(listOf(
            line("Touch: 91.6", 80, 100, 500, 140),
            line("Total Wt: 50.616 gms", 80, 200, 600, 240),
            line("Nett Wt: 47.288 gms", 80, 300, 600, 340),
            line("Principal: Rs 2,10,000", 80, 400, 600, 440),
        ))
        assertEquals(22L, p.found[Field.Carat]?.value)
        assertEquals(50_616L, p.found[Field.Gross]?.value)
        assertEquals(47_288L, p.found[Field.Net]?.value)
        assertEquals(210_000L, p.found[Field.Loan]?.value)
    }

    /** big016: a garbled Hindi label gave "43H"; a whole number needs its unit to be a weight. */
    @Test fun wholeNumberWeightNeedsAUnit() {
        assertNull(PaperParser.milligrams("Gross Wt /HT 43H"))
        assertNull(PaperParser.milligrams("514"))
        assertEquals(12_000, PaperParser.milligrams("12 g"))
        assertEquals(14_730, PaperParser.milligrams("14.73 8"))
    }

    /** big023: a garbled second-language label before the colon holds a stray digit. */
    @Test fun valueAfterTheColon() {
        assertEquals(77_513L, PaperParser.valueFor(Field.Gross, " VWt/ HoT d5i: 77.513 gms"))
    }

    /** big074: two columns read as one line; the second is what the gold could get. */
    @Test fun secondColumnOnTheSameLineIsCutOff() {
        assertEquals(1_232L, PaperParser.valueFor(Field.Stones, ": Stones & Dirt: 1.232 GMS Eligible Amount: 1,62,400"))
        assertEquals(21_200L, PaperParser.valueFor(Field.Gross, "21.2 g Receipt No 41"))
        assertNull(PaperParser.valueFor(Field.Loan, "76,70,000 Market Value: Rs 2,10,000"))
    }

    /** big024: two value cells under two labels came back as one line. */
    @Test fun rowOfValuesUnderTwoLabels() {
        val words = listOf(
            line("34.89", 383, 627, 470, 660), line("grams", 480, 627, 560, 660),
            line("1.24", 600, 627, 660, 660), line("grams", 670, 627, 750, 660),
        )
        val p = PaperParser.parse(listOf(
            line("Total Wt", 374, 541, 491, 570), line("Deduction", 588, 541, 724, 570),
            OcrLine("34.89 grams 1.24 grams", 383, 627, 750, 660, words),
        ))
        assertEquals(34_890L, p.found[Field.Gross]?.value)
        assertEquals(1_240L, p.found[Field.Stones]?.value)
    }

    // ---------- columns ----------

    @Test fun splitsAtWideGapsOnly() {
        val r = row(100, 40, "Gross" to 0, "weight" to 12, "21.2" to 400, "g" to 10)
        val parts = PaperParser.splitColumns(r)
        assertEquals(listOf("Gross weight", "21.2 g"), parts.map { it.text })
    }

    @Test fun tableReadAsOneLine() {
        // Header and value rows each came back as a single line, with words far apart.
        val header = row(300, 36, "Purity" to 0, "Gross" to 140, "wt" to 10, "Stone" to 140, "wt" to 10, "Net" to 140, "wt" to 10)
        val cols = PaperParser.splitColumns(header)
        val values = cols.mapIndexed { i, c ->
            val text = listOf("22K", "25.40 g", "0.80 g", "24.60 g")[i]
            line(text, c.left, 390, c.left + 160, 432)
        }
        val merged = OcrLine(values.joinToString(" ") { it.text }, values.first().left, 390, values.last().right, 432,
            values.flatMap { v -> v.text.split(" ").mapIndexed { j, w -> OcrLine(w, v.left + j * 110, 390, v.left + j * 110 + 90, 432) } })
        val p = PaperParser.parse(listOf(header, merged))
        assertEquals(22L, p.found[Field.Carat]?.value)
        assertEquals(25_400L, p.found[Field.Gross]?.value)
        assertEquals(800L, p.found[Field.Stones]?.value)
        assertEquals(24_600L, p.found[Field.Net]?.value)
    }

    @Test fun formBoxValueUnderLabel() {
        val p = PaperParser.parse(listOf(
            line("Gross Wt.", 100, 500, 260, 535), line("Net Wt.", 620, 500, 760, 535),
            line("26.44 gm", 100, 560, 330, 620), line("24.97 gm", 620, 560, 850, 620),
        ))
        assertEquals(26_440L, p.found[Field.Gross]?.value)
        assertEquals(24_970L, p.found[Field.Net]?.value)
    }

    @Test fun labelUnderLabelIsNotAValue() {
        val p = PaperParser.parse(listOf(
            line("Stones", 90, 570, 250, 620),
            line("Net weight 20.0 g", 90, 640, 600, 690),
        ))
        assertNull(p.found[Field.Stones])
        assertEquals(20_000L, p.found[Field.Net]?.value)
    }

    /** cert11 on the emulator: short label boxes (no descenders), value two rows lower. */
    @Test fun tableValueWellBelowAShortLabel() {
        val p = PaperParser.parse(listOf(
            line("Stone wt", 720, 462, 860, 490), line("Net wt", 971, 462, 1080, 490),
            line("2.1g", 720, 550, 800, 585), line("17.5 g", 969, 550, 1090, 585),
        ))
        assertEquals(2_100L, p.found[Field.Stones]?.value)
        assertEquals(17_500L, p.found[Field.Net]?.value)
    }

    /** cert14 on the emulator: two header cells came back as one line. */
    @Test fun twoHeaderCellsInOneLine() {
        val words = listOf(
            line("Gross", 423, 480, 503, 515), line("weight", 513, 480, 623, 515),
            line("Less:", 673, 480, 753, 515), line("stones", 763, 480, 873, 515),
        )
        val header = OcrLine("Gross weight Less: stones", 423, 480, 873, 515, words)
        val p = PaperParser.parse(listOf(
            header,
            line("17.55 gmns", 430, 572, 610, 610),
            line("1.33 gms", 670, 551, 830, 590),
        ))
        assertEquals(17_550L, p.found[Field.Gross]?.value)
        assertEquals(1_330L, p.found[Field.Stones]?.value)
    }

    @Test fun normalSpaceBeforeALabelWordDoesNotSplit() {
        val words = listOf(
            line("Net", 80, 100, 140, 140), line("weight", 150, 100, 260, 140),
            line("(after", 270, 100, 360, 140), line("deduction)", 370, 100, 540, 140),
        )
        assertEquals(1, PaperParser.splitColumns(OcrLine("Net weight (after deduction)", 80, 100, 540, 140, words)).size)
    }

    /** cert05 and cert17 on the emulator: "22 Carat" holds a label word but is the value. */
    @Test fun caratWordAfterTheNumber() {
        val p = PaperParser.parse(listOf(line("Purity", 80, 400, 220, 450), line("22 Carat", 860, 400, 1080, 450)))
        assertEquals(22L, p.found[Field.Carat]?.value)
        val q = PaperParser.parse(listOf(line("Fineness", 80, 400, 260, 450), line("18 Carat", 860, 400, 1080, 450)))
        assertEquals(18L, q.found[Field.Carat]?.value)
    }

    // ---------- tilt ----------

    private fun tilted(text: String, l: Double, t: Double, r: Double, b: Double, deg: Double, cx: Double, cy: Double): RawText {
        val a = Math.toRadians(deg)
        val pts = listOf(Pt(l, t), Pt(r, t), Pt(r, b), Pt(l, b)).map { Deskew.rotate(it, a, cx, cy) }
        return RawText(text, pts)
    }

    @Test fun angleIsMeasured() {
        val lines = listOf(
            tilted("Gross weight", 80.0, 400.0, 400.0, 450.0, 5.0, 600.0, 800.0),
            tilted("Loan amount", 80.0, 700.0, 380.0, 750.0, 5.0, 600.0, 800.0),
            tilted("21.2 g", 900.0, 400.0, 1080.0, 450.0, 5.0, 600.0, 800.0),
        )
        assertEquals(5.0, Math.toDegrees(Deskew.angle(lines)), 0.01)
    }

    @Test fun tiltedRowsPairAfterLevelling() {
        val deg = 6.0
        val lines = listOf(
            tilted("Gross weight", 80.0, 400.0, 400.0, 450.0, deg, 600.0, 800.0),
            tilted("21.2 g", 920.0, 400.0, 1100.0, 450.0, deg, 600.0, 800.0),
            tilted("Stones", 80.0, 520.0, 250.0, 570.0, deg, 600.0, 800.0),
            tilted("1.2 g", 950.0, 520.0, 1100.0, 570.0, deg, 600.0, 800.0),
        )
        // Without levelling, the Stones label lines up with the gross value 21.2 g: a wrong value.
        val flat = PaperParser.parse(lines.map { r ->
            OcrLine(r.text, r.corners.minOf { it.x }.toInt(), r.corners.minOf { it.y }.toInt(), r.corners.maxOf { it.x }.toInt(), r.corners.maxOf { it.y }.toInt())
        })
        assertEquals(21_200L, flat.found[Field.Stones]?.value)
        val p = Deskew.parse(lines, 1200, 1600)
        assertEquals(21_200L, p.found[Field.Gross]?.value)
        assertEquals(1_200L, p.found[Field.Stones]?.value)
    }

    @Test fun boxGoesBackOntoThePhoto() {
        val a = Math.toRadians(4.0)
        val b = Box(100, 100, 300, 140)
        val back = Deskew.back(b, a, 600.0, 800.0)
        // The corner (100,100) turned by +4 degrees around the centre must sit inside the returned box.
        val x = 600 + (100 - 600) * cos(a) - (100 - 800) * sin(a)
        val y = 800 + (100 - 600) * sin(a) + (100 - 800) * cos(a)
        assertTrue(x >= back.left - 1 && x <= back.right + 1 && y >= back.top - 1 && y <= back.bottom + 1)
    }

    @Test fun sidewaysPhotoIsLeftAlone() {
        val lines = listOf(tilted("Gross weight", 80.0, 400.0, 400.0, 450.0, 80.0, 600.0, 800.0))
        assertEquals(0.0, Deskew.angle(lines), 0.0)
    }

    // ---------- scoring ----------

    @Test fun scoring() {
        assertEquals(Score.Correct, ReadTest.scoreValue(22L, 22L))
        assertEquals(Score.Wrong, ReadTest.scoreValue(22L, 20L))
        assertEquals(Score.NotRead, ReadTest.scoreValue(22L, null))
        assertEquals(Score.Correct, ReadTest.scoreValue<Long>(null, null)) // nothing there, nothing read
        assertEquals(Score.Wrong, ReadTest.scoreValue(null, 1200L)) // invented a value
    }

    @Test fun paperScoreAndTally() {
        val e = Expected("x.jpg", 22, 21_200, null, 20_000, 150_000, true)
        val p = ParsedPaper(
            mapOf(
                Field.Carat to Found(Field.Carat, 22, Box(0, 0, 1, 1)),
                Field.Gross to Found(Field.Gross, 21_300, Box(0, 0, 1, 1)),
                Field.Loan to Found(Field.Loan, 150_000, Box(0, 0, 1, 1)),
            ),
            photo = true,
        )
        val s = ReadTest.score(e, p)
        assertEquals(Score.Correct, s.scores[TestItem.Carat])
        assertEquals(Score.Wrong, s.scores[TestItem.Gross])
        assertEquals(Score.Correct, s.scores[TestItem.Stones])
        assertEquals(Score.NotRead, s.scores[TestItem.Net])
        val t = ReadTest.tally(listOf(s, s))
        assertEquals(Tally(correct = 0, wrong = 2, notRead = 0), t[TestItem.Gross])
        assertEquals(12, t.values.sumOf { it.total })
    }
}
