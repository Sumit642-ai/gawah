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

    private val labels: List<Pair<Field, Regex>> = listOf(
        Field.Gross to Regex("""\bgross\b""", RegexOption.IGNORE_CASE),
        Field.Net to Regex("""\bnet\b""", RegexOption.IGNORE_CASE),
        Field.Loan to Regex("""\b(loan|sanction(ed)?)\b""", RegexOption.IGNORE_CASE),
        Field.Stones to Regex("""\b(stones?|deduction|less)\b""", RegexOption.IGNORE_CASE),
        Field.Carat to Regex("""\b(purity|karat|carat|fineness|caratage)\b""", RegexOption.IGNORE_CASE),
    )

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
    const val BELOW_REACH = 3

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
                    if (isOtherLabel(cand.text, field)) break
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
                    ?.takeIf { !isOtherLabel(it.text, field) }
                if (below != null) {
                    value = valueFor(field, below.text)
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
        if (notAValue.containsMatchIn(text)) return null
        val t = currency.replace(text, " ")
        return when (field) {
            Field.Carat -> carat(t)?.toLong()
            Field.Gross, Field.Net -> milligrams(t)?.toLong()
            Field.Stones -> milligrams(t)?.toLong() ?: if (nil.containsMatchIn(t) && numbers(t).isEmpty()) 0L else null
            Field.Loan -> rupees(t)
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

    /** The unit "g" / "gm" is often read as "9" / "9m": only after a decimal weight and a space, at the end. */
    private val gramUnitMisread = Regex("""(\d[.]\d{1,3})\s+9[a-z]{0,4}\s*$""")

    fun milligrams(text: String): Int? {
        val clean = gramUnitMisread.replace(text.trim()) { it.groupValues[1] + " g" }
        val values = numbers(clean).mapNotNull { t ->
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

    fun rupees(text: String): Long? {
        val values = numbers(text).mapNotNull { t ->
            val noPaise = if (Regex("""\.\d{1,2}$""").containsMatchIn(t)) t.substringBeforeLast('.') else t
            if (noPaise.contains('.')) return@mapNotNull null
            val digits = noPaise.replace(",", "")
            val v = digits.toLongOrNull() ?: return@mapNotNull null
            if (v < 100) null else v
        }
        return values.distinct().singleOrNull()
    }
}
