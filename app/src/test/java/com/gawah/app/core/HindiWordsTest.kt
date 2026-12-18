package com.gawah.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HindiWordsTest {

    /** One word as the recogniser gives it: a box [x, x+w] on row y. */
    private fun w(text: String, x: Int, y: Int, width: Int = 20 * text.length) =
        RawText(text, listOf(Pt(x.toDouble(), y.toDouble()), Pt((x + width).toDouble(), y.toDouble()),
            Pt((x + width).toDouble(), (y + 30).toDouble()), Pt(x.toDouble(), (y + 30).toDouble())))

    /** A line made of words placed left to right with small gaps, or a big gap before [far]. */
    private fun line(y: Int, vararg words: String, far: Int = -1): RawText {
        var x = 60
        val ws = words.mapIndexed { i, t ->
            if (i == far) x = 700
            w(t, x, y).also { x += 20 * t.length + 12 }
        }
        val c = listOf(ws.first().corners[0], ws.last().corners[1], ws.last().corners[2], ws.first().corners[3])
        return RawText(words.joinToString(" "), c, ws)
    }

    private fun text(vararg words: String) = HindiWords.line(line(100, *words)).text

    @Test fun digitsAndNukta() {
        assertEquals("12.50", HindiWords.plain("१२.५०"))
        assertEquals("वजन", HindiWords.plain("वज़न"))
        assertEquals("1,25,000", HindiWords.plain("१,२५,०००"))
    }

    @Test fun labelWords() {
        assertEquals("Gross wt:", text("सकल", "वजन:"))
        assertEquals("Total wt", text("कुल", "भार"))
        assertEquals("Net wt", text("शुद्ध", "वज़न"))
        assertEquals("Stones/Stones wt", text("पत्थर/नग", "का", "वजन"))
        assertEquals("Purity", text("शुद्धता"))
        assertEquals("Loan Amount", text("ऋण", "राशि"))
        assertEquals("Total wt (Gross Wt)", text("एकूण", "वजन", "(Gross", "Wt)"))
        assertEquals("Stones wt", text("खड्यांचे", "वजन"))
        assertEquals("Net wt", text("निव्वळ", "वजन"))
        assertEquals("Loan Amount", text("कर्ज", "रक्कम"))
    }

    @Test fun phrasesBecomeOneWord() {
        assertEquals("Wt after deduction", text("कटौती", "के", "बाद", "वजन"))
        assertEquals("Amount given:", text("दी", "गई", "राशि:"))
        assertEquals("Gold rate per gram: Rs. 6,350", text("Gold", "दर", "प्रति", "ग्राम:", "रु.", "६,३५०"))
        val l = HindiWords.line(line(100, "दी", "गई", "राशि"))
        assertEquals(1, l.words.size)
    }

    @Test fun unitsAndMoney() {
        assertEquals("21.5 g", text("२१.५", "ग्राम"))
        assertEquals("21.50 g.", text("21.50", "ग्रा."))
        assertEquals("Rs. 1,25,000/-", text("रु.", "१,२५,०००/-"))
        assertEquals("1,25,000 Rs", text("1,25,000", "रुपये"))
    }

    @Test fun otherFiguresStayOut() {
        assertEquals("Market value: Rs. 2,10,000", text("बाज़ार", "मूल्य:", "रु.", "2,10,000"))
        assertEquals("eligible Amount", text("पात्र", "राशि"))
        assertEquals("Loan Account No:", text("ऋण", "खाता", "संख्या:"))
    }

    @Test fun hindiPaperReadsLikeEnglish() {
        // Label on the left, value far to the right, as on most papers.
        val paper = listOf(
            line(100, "शुद्धता", "22", "कैरेट", far = 1),
            line(160, "कुल", "वजन", "21.50", "ग्राम", far = 2),
            line(220, "पत्थर", "का", "वजन", "1.20", "ग्राम", far = 3),
            line(280, "शुद्ध", "वजन", "20.30", "ग्राम", far = 2),
            line(340, "बाज़ार", "मूल्य", "रु.", "2,10,000", far = 2),
            line(400, "ऋण", "राशि", "रु.", "1,25,000/-", far = 2),
        )
        val latin = ParsedPaper(emptyMap(), null)
        val p = TwoReaders.pick(latin, paper, 1080, 1400)
        assertEquals(22L, p.found[Field.Carat]?.value)
        assertEquals(21500L, p.found[Field.Gross]?.value)
        assertEquals(1200L, p.found[Field.Stones]?.value)
        assertEquals(20300L, p.found[Field.Net]?.value)
        assertEquals(125000L, p.found[Field.Loan]?.value)
    }

    @Test fun devanagariDigitsNeedWeightsThatAddUp() {
        // Devanagari digits: weights only when gross - stones = net; the loan is left to the person.
        val good = listOf(
            line(100, "सकल", "वजन:", "२०.९९५", "ग्रा."),
            line(160, "कटौती:", "३.६८९", "ग्रा."),
            line(220, "नेट", "वजन:", "१७.३०६", "ग्रा."),
            line(280, "स्वीकृत", "ऋण:", "४,७३,५००", "रुपये"),
        )
        val p = TwoReaders.pick(ParsedPaper(emptyMap(), null), good, 1080, 1400)
        assertEquals(20995L, p.found[Field.Gross]?.value)
        assertEquals(3689L, p.found[Field.Stones]?.value)
        assertEquals(17306L, p.found[Field.Net]?.value)
        assertNull(p.found[Field.Loan])
        // ९ read as ६: 20.665 - 3.686 is not 17.306, so no weight is given.
        val misread = listOf(
            line(100, "सकल", "वजन:", "२०.६६५", "ग्रा."),
            line(160, "कटौती:", "३.६८६", "ग्रा."),
            line(220, "नेट", "वजन:", "१७.३०६", "ग्रा."),
        )
        assertTrue(TwoReaders.pick(ParsedPaper(emptyMap(), null), misread, 1080, 1400).found.isEmpty())
    }

    @Test fun foreignDigitNeverSplitsANumber() {
        assertEquals("1,46,500", HindiWords.plain("१,४६,५০০"))
        assertEquals("?", HindiWords.line(line(100, "४,७३,५\u09E8০")).text)
    }

    @Test fun impossibleStonesAreDropped() {
        val paper = listOf(
            line(100, "सकल", "वजन:", "50.605", "gms"),
            line(160, "पत्थर", "का", "वजन:", "2202", "gms"),
            line(220, "नेट", "वजन:", "48.403", "gms"),
        )
        val p = TwoReaders.pick(ParsedPaper(emptyMap(), null), paper, 1080, 1400)
        assertEquals(50605L, p.found[Field.Gross]?.value)
        assertNull(p.found[Field.Stones])
        assertEquals(48403L, p.found[Field.Net]?.value)
    }

    @Test fun misreadLabelsAndVisarga() {
        assertEquals("Carat: 22K", text("करेट:", "22K"))
        assertEquals("Touch: 22K", text("टंचः", "22K"))
        assertEquals("Net wt", text("निव्बळ", "वजन"))
        assertEquals("Photo: attached", text("फोटो:", "संलग्र"))
        assertEquals("30.34 g", text("30.34", "ग्रेम"))
    }

    @Test fun englishPaperIsLeftToTheLatinReader() {
        val latin = ParsedPaper(mapOf(
            Field.Gross to Found(Field.Gross, 21500, Box(0, 0, 1, 1)),
            Field.Net to Found(Field.Net, 20300, Box(0, 0, 1, 1)),
            Field.Loan to Found(Field.Loan, 125000, Box(0, 0, 1, 1)),
        ), null)
        assertFalse(TwoReaders.needsSecond(latin))
        // No Devanagari on the paper: the Latin result stays, even if it found little.
        val weak = ParsedPaper(emptyMap(), null)
        val english = listOf(line(100, "Gross", "Wt", "21.50", "g", far = 2))
        assertTrue(TwoReaders.pick(weak, english, 1080, 1400).found.isEmpty())
    }

    @Test fun unknownWordsAreKept() {
        assertEquals("दागिने: 2 बांगड्या", text("दागिने:", "२", "बांगड्या"))
        assertNull(PaperParser.parse(listOf(OcrLine("दागिने: 2 बांगड्या", 0, 0, 400, 30))).found[Field.Gross])
    }
}
