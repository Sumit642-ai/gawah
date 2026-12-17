package com.gawah.app.core

/** A line of text the recogniser found, with its box in image pixels. Plain Kotlin. */
data class OcrLine(
    val text: String, val left: Int, val top: Int, val right: Int, val bottom: Int,
    /** The words of the line with their own boxes, when the recogniser gives them. */
    val words: List<OcrLine> = emptyList(),
) {
    val height: Int get() = (bottom - top).coerceAtLeast(1)
    val centerY: Int get() = (top + bottom) / 2
}

data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    fun union(o: Box) = Box(minOf(left, o.left), minOf(top, o.top), maxOf(right, o.right), maxOf(bottom, o.bottom))
    companion object { fun of(l: OcrLine) = Box(l.left, l.top, l.right, l.bottom) }
}

/** One entry found on the paper: carat, mg or rupees, and where it sits on the photo. */
data class Found(val field: Field, val value: Long, val box: Box)

data class ParsedPaper(val found: Map<Field, Found>, val photo: Boolean?) {
    val count: Int get() = found.size
}

/**
 * Reads the five entries by position: each label is paired with the value on the same line,
 * or to its right (using the boxes), then with a line just below. A wrong value is worse than
 * a missing one, so anything ambiguous is left out ("not read").
 */
object PaperParser {

    private fun re(s: String) = Regex(s, RegexOption.IGNORE_CASE)

    /**
     * Label words, tried in this order; the first one found on a line names it. The long phrases
     * come first: "Wt. after deduction" is the net weight, not the deduction.
     */
    private val labels: List<Pair<Field, Regex>> = listOf(
        Field.Gross to re("""\bw(eigh)?t\.?\s*(before\s+deduction|\(?as\s+(received|tendered))"""),
        Field.Net to re("""\bw(eigh)?t\.?\s*after\s+deduction"""),
        Field.Gross to re("""\bgross\b|\bgr\.?\s*w+n?t\b|\bg\.\s*wt\b|\btotal\s*w+(eigh)?t\b|\bweight\s*\(total\)|\bwt\.?\s*of\s+ornaments?\b|\bornaments?\s*w(eigh)?t\b|\bwt(\.\s*|\s+)gross\b"""),
        Field.Net to re("""\bnett?\b|\bn\.?\s*wt\b|\bnt\.?\s*wt\b|\b(pure|fine)\s*(gold\s*)?(wt|weight)\b|\bwt\.?\s*of\s+pure\s+gold\b|\bbal(ance)?\.?\s*wt\b|\bfinal\s*wt\b|\bgold\s*w(eigh)?t\b|\bwt(\.\s*|\s+)net\b"""),
        Field.Loan to re("""\b(loan|sanction(ed)?|principal|advance)\b|\bamount\s*(given|advanced|disbursed|paid|lent|granted)\b|\bdisbursed\b|\b(sum|amt\.?)\s*lent\b|\bfacility\s*amount\b|\bcredit\s*limit\b"""),
        Field.Stones to re("""\b(stones?|stn|deductions?|less|wastage|kaat)\b|\bs\.\s*wt\b"""),
        Field.Carat to re("""\b(purity|karat|carat|fineness|finenes|caratage|karatage|touch|tunch|kt|quality)\b|\bgold\s*st(an)?d(ard)?\b|\bassay\s*result\b|\bhallmark\s*grade\b"""),
    )

    /**
     * Lines that carry a figure that is not one of the five entries: what the gold could get,
     * its market value, rates and fees. Never a label, never a value.
     */
    private val distractor = re("""\b(eligible|eligibility|market|value|rate|fee|fees|interest|byaj|processing|scheme|tenure|reserve|outstanding|due|charges?|per\s*gram)\b""")

    /** The label part of a line: up to its first colon, or its first digit. */
    private fun labelPart(text: String): String {
        val colon = text.indexOf(':')
        val digit = text.indexOfFirst { it.isDigit() }
        val end = listOf(colon, digit).filter { it >= 0 }.minOrNull() ?: text.length
        return text.substring(0, end)
    }

    /** "Loan A/c No.", "Sanction Date", "Max loan eligible": a label word, but not the entry. */
    private fun notALabel(text: String): Boolean {
        val part = labelPart(text)
        return notAValue.containsMatchIn(part) || distractor.containsMatchIn(part)
    }

    /** Fineness stamps to carat. */
    val FINENESS = mapOf(999 to 24, 995 to 24, 916 to 22, 833 to 20, 750 to 18, 585 to 14)

    /** Purity written as a percentage. */
    val PERCENT = mapOf("99.9" to 24, "99.5" to 24, "91.6" to 22, "83.3" to 20, "75.0" to 18, "58.5" to 14)
    val CARATS = setOf(14, 18, 20, 22, 24)

    /** A gap between two words wider than this many line heights splits the line into columns. */
    const val COLUMN_GAP = 1.5

    /** A smaller gap still splits when a new label starts after it ("Gross weight   Less: stones"). */
    const val LABEL_GAP = 0.6

    /** How far below a label its value may sit, in label heights (tables and form boxes). */
    const val BELOW_REACH = 4

    private fun labelAtStart(text: String): Boolean = labels.any { (_, re) -> re.find(text)?.range?.first == 0 }

    /**
     * Splits a line at wide gaps between words: a table row read as one line becomes its columns,
     * and "Gross weight ........ 21.2 g" becomes a label and a value.
     */
    fun splitColumns(line: OcrLine): List<OcrLine> {
        val words = line.words.sortedBy { it.left }
        if (words.size < 2) return listOf(line)
        val groups = mutableListOf(mutableListOf(words.first()))
        for ((i, w) in words.withIndex().drop(1)) {
            val prev = groups.last().last()
            val h = maxOf(prev.height, w.height, 1)
            val gap = w.left - prev.right
            val split = gap > COLUMN_GAP * h ||
                (gap > LABEL_GAP * h && labelAtStart(words.drop(i).joinToString(" ") { it.text }))
            if (split) groups += mutableListOf(w) else groups.last() += w
        }
        if (groups.size == 1) return listOf(line)
        return groups.map { g ->
            OcrLine(g.joinToString(" ") { it.text }, g.minOf { it.left }, g.minOf { it.top }, g.maxOf { it.right }, g.maxOf { it.bottom }, g)
        }
    }

    /** True when [text] names an entry other than [field]. "22 Carat" is a value for the carat, not a label. */
    private fun isOtherLabel(text: String, field: Field) = labels.any { (f, re) -> f != field && re.containsMatchIn(text) }

    fun parse(input: List<OcrLine>): ParsedPaper {
        val lines = input.flatMap { splitColumns(it) }
        val found = LinkedHashMap<Field, Found>()
        for (line in lines) {
            val hit = labels.firstNotNullOfOrNull { (f, re) -> re.find(line.text)?.let { f to it } } ?: continue
            val (field, match) = hit
            if (field in found) continue
            if (notALabel(line.text)) continue
            val after = line.text.substring(match.range.last + 1)
            var value = valueFor(field, after)
            // "22 Carat": the carat word works as a unit after the number.
            if (value == null && field == Field.Carat) value = valueFor(field, line.text.substring(0, match.range.first))
            var box = Box.of(line)
            if (value == null) {
                val right = lines
                    .filter { it !== line && it.left >= line.right - line.height && kotlin.math.abs(it.centerY - line.centerY) <= line.height * 0.6 }
                    .sortedBy { it.left }
                for (cand in right) {
                    if (isOtherLabel(cand.text, field) || distractor.containsMatchIn(cand.text)) break
                    value = valueFor(field, cand.text)
                    if (value != null) { box = box.union(Box.of(cand)); break }
                }
            }
            if (value == null) {
                // The line under the label in its column (a form box or a table): close below it,
                // and lined up with its left edge. If that line is another label, there is no value.
                val below = lines.filter {
                    it !== line && it.top >= line.bottom - line.height / 4 && it.top <= line.bottom + BELOW_REACH * line.height &&
                        it.left < line.right + line.height && it.right > line.left - line.height
                }.minByOrNull { (it.top - line.bottom) + kotlin.math.abs(it.left - line.left) }
                    ?.takeIf { !isOtherLabel(it.text, field) && !distractor.containsMatchIn(it.text) }
                if (below != null) {
                    value = valueFor(field, below.text)
                    // A row of values read as one line ("34.89 grams 1.24 grams"): the words under this label.
                    if (value == null && below.words.size > 1) {
                        val under = below.words.filter { it.right > line.left - line.height && it.left < line.right + line.height }
                        if (under.isNotEmpty() && under.size < below.words.size) value = valueFor(field, under.joinToString(" ") { it.text })
                    }
                    if (value != null) box = box.union(Box.of(below))
                }
            }
            if (value != null) found[field] = Found(field, value, box)
        }
        return ParsedPaper(found, photo(lines))
    }

    private fun photo(lines: List<OcrLine>): Boolean? {
        val l = lines.firstOrNull { it.text.contains("photo", ignoreCase = true) } ?: return null
        val t = l.text.lowercase()
        return when {
            Regex("""\b(no|not|nil|absent|none)\b""").containsMatchIn(t) -> false
            Regex("""\b(yes|attached|affixed|present|pasted)\b""").containsMatchIn(t) -> true
            else -> null
        }
    }

    /** Words that mean the number next to them is not the entry (a receipt number, a date ...). */
    private val notAValue = Regex("""\b(no|number|date|dated|a/c|acc|account|receipt|ref|id|phone|mobile|tel|pin|code|branch|page)\b\.?""", RegexOption.IGNORE_CASE)
    private val currency = Regex("""₹|\brs\b\.?|\binr\b""", RegexOption.IGNORE_CASE)
    private val nil = Regex("""\b(nil|none)\b""", RegexOption.IGNORE_CASE)

    fun valueFor(field: Field, text: String): Long? {
        // Two columns read as one line ("1.232 GMS  Eligible Amount: 1,62,400", "21.2 g  Receipt No 41"):
        // only the text before a word that starts another kind of figure.
        val cut = listOfNotNull(notAValue.find(text), distractor.find(text)).minOfOrNull { it.range.first } ?: text.length
        // "Gross Wt / <garbled Hindi>: 77.513 gms": the value is after the last colon.
        val head = text.substring(0, cut)
        val t = currency.replace(head.substringAfterLast(':'), " ")
        return when (field) {
            Field.Carat -> carat(t)?.toLong()
            Field.Gross, Field.Net -> milligrams(t)?.toLong()
            Field.Stones -> milligrams(t)?.toLong() ?: if (nil.containsMatchIn(t) && numbers(t).isEmpty()) 0L else null
            Field.Loan -> rupees(t, marked = currency.containsMatchIn(head))
        }
    }

    // ---- value readers ----

    private val numberToken = Regex("""[0-9OoIlSs][0-9OoIlSs,.]*""")

    /** Fixes O/0, l/1, S/5 only inside a token that already has a real digit. */
    fun fixDigits(token: String): String? {
        if (token.none { it.isDigit() }) return null
        val fixed = token.map {
            when (it) { 'O', 'o' -> '0'; 'I', 'l' -> '1'; 'S', 's' -> '5'; else -> it }
        }.joinToString("")
        return fixed.trimEnd('.', ',')
    }

    private fun numbers(text: String): List<String> =
        numberToken.findAll(text).mapNotNull { m ->
            // A letter glued to the front (e.g. "Rs1") is fine; a word like "Stones" is not a number.
            fixDigits(m.value)
        }.filter { it.isNotEmpty() }.toList()

    fun carat(text: String): Int? {
        val results = mutableSetOf<Int>()
        for (n in numbers(text)) {
            val pct = PERCENT[n]
            if (pct != null) { results += pct; continue }
            if (n.contains('.') && n.substringAfter('.').any { it != '0' }) continue // 21.6 is not a carat
            val v = n.replace(",", "").substringBefore('.').toIntOrNull() ?: continue
            when {
                v in CARATS -> results += v
                v in FINENESS -> results += FINENESS.getValue(v)
            }
        }
        return results.singleOrNull() // two different readings -> not read
    }

    /** The unit "g" / "gm" is often read as "9" / "9m" or "8": only after a decimal weight and a space, at the end. */
    private val gramUnitMisread = Regex("""(\d[.]\d{1,3})\s+[89][a-z]{0,4}\s*$""")

    /** A gram unit right after a number. */
    private val gramUnit = Regex("""^\s*(g|gm|gms|gr|grm|grms|gram|grams)\b""", RegexOption.IGNORE_CASE)

    fun milligrams(text: String): Int? {
        val clean = gramUnitMisread.replace(text.trim()) { it.groupValues[1] + " g" }
        // A whole number is a weight only with its unit after it: "12 g" is, but "43H" or "514"
        // in a garbled second-language label is not. Such a number makes the line unclear.
        val tokens = mutableListOf<String>()
        for (m in numberToken.findAll(clean)) {
            val t = fixDigits(m.value)?.takeIf { it.isNotEmpty() } ?: continue
            if (!t.contains('.') && !t.contains(',') && !gramUnit.containsMatchIn(clean.substring(m.range.last + 1))) return null
            tokens += t
        }
        val values = tokens.mapNotNull { t ->
            val commas = t.count { it == ',' }
            val dots = t.count { it == '.' }
            val normal = when {
                dots > 1 -> return@mapNotNull null
                commas == 1 && dots == 0 -> return@mapNotNull null // "1,2": 1.2 or 12? Not read.
                commas > 0 -> return@mapNotNull null
                else -> t
            }
            val whole = normal.substringBefore('.')
            val frac = normal.substringAfter('.', "").take(3).padEnd(3, '0')
            val g = whole.toIntOrNull() ?: return@mapNotNull null
            if (g > 5000) return@mapNotNull null
            g * 1000 + (frac.toIntOrNull() ?: 0)
        }
        return values.distinct().singleOrNull()
    }

    /**
     * The recogniser has no ₹ sign: it reads "₹6,70,000" as "76,70,000" or "16,70,000". With no
     * Rs or INR on the line, a 7, 1 or 2 in front of a lakh amount may be that sign, so the
     * amount is not read (a wrong loan is worse than a missing one).
     */
    private val rupeeSignAsDigit = Regex("""^[127]\d,\d\d,\d{3}$|^[127]\d{6,7}$""")

    fun rupees(text: String, marked: Boolean = true): Long? {
        val values = numbers(text).mapNotNull { t ->
            val noPaise = if (Regex("""\.\d{1,2}$""").containsMatchIn(t)) t.substringBeforeLast('.') else t
            if (noPaise.contains('.')) return@mapNotNull null
            if (!marked && rupeeSignAsDigit.matches(noPaise)) return null
            val digits = noPaise.replace(",", "")
            val v = digits.toLongOrNull() ?: return@mapNotNull null
            if (v < 100) null else v
        }
        return values.distinct().singleOrNull()
    }
}
