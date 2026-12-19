package com.gawah.app.core

/**
 * What the reader saw on a paper, kept so the app can learn from the person's corrections:
 * the parsed entries and the level lines the parser read them from.
 */
data class Reading(val parsed: ParsedPaper, val lines: List<OcrLine>)

/** One thing learned from the person's corrections. */
data class Rule(val kind: Kind, val field: Field, val key: String) {
    enum class Kind {
        /** Words the reader does not know name this entry ("Cash Advanced" is the loan). */
        Alias,
        /** One digit too many in front of the value (the ₹ sign read as a 7). */
        ExtraLeading,
        /** One digit too many at the end of the value (the unit "g" read as an 8). */
        ExtraTrailing,
    }

    /** How the rule is stored: kind, entry and key, joined by "|". */
    fun id(): String = kind.name + "|" + field.name + "|" + key

    companion object {
        fun fromId(id: String): Rule? {
            val parts = id.split('|')
            if (parts.size != 3) return null
            val kind = Kind.entries.firstOrNull { it.name == parts[0] } ?: return null
            val field = Field.entries.firstOrNull { it.name == parts[1] } ?: return null
            if (parts[2].isEmpty()) return null
            return Rule(kind, field, parts[2])
        }
    }
}

/**
 * On-device learning from the person's corrections. It runs after the reader and never changes
 * it: the frozen PaperParser reads the paper as before, and this layer only *suggests* a value.
 *
 * - After the person confirms a paper, [learn] compares what they confirmed with what was read
 *   and notes an unknown label for an entry, or a digit that keeps being added.
 * - A rule is used only after it was seen on at least [MIN_SEEN] papers.
 * - [suggest] rewrites the paper's text with those rules and lets the same parser read it again.
 *   A suggestion is shown as "Learned from your corrections"; it is never filled in, and the
 *   person still confirms every value.
 *
 * Plain Kotlin, so it can be tested. Hindi and Marathi papers are not learned from (yet).
 */
object CorrectionMemory {

    const val MIN_SEEN = 2

    /** Label words never learned: they name other figures, not one of the five entries. */
    private val stopWords = setOf(
        "eligible", "eligibility", "market", "value", "rate", "fee", "fees", "interest", "processing",
        "scheme", "tenure", "outstanding", "due", "charge", "charges", "per", "no", "number", "date",
        "dated", "receipt", "account", "acc", "ref", "id", "phone", "mobile", "branch", "code", "page",
        // Words that are a value, not a label ("Stones: NIL").
        "nil", "nill", "none", "zero", "yes", "attached",
    )

    /** Currency and unit words at the end of a label part ("Cash Advanced Rs"). */
    private val trailingUnits = setOf("rs", "inr", "g", "gm", "gms", "gram", "grams", "kt", "k")

    /** Words the parser already knows for each entry, put in place of a learned label. */
    private val canonical = mapOf(
        Field.Carat to "Purity", Field.Gross to "Gross weight", Field.Stones to "Stones",
        Field.Net to "Net weight", Field.Loan to "Loan amount",
    )

    private val token = Regex("""[0-9][0-9,.]*[0-9]|[0-9]""")

    /** Lower-case Latin words only, with trailing currency or unit words removed. */
    fun key(text: String): String {
        val words = text.lowercase().replace(Regex("[^a-z]+"), " ").trim().split(' ').filter { it.isNotEmpty() }.toMutableList()
        while (words.isNotEmpty() && words.last() in trailingUnits) words.removeAt(words.size - 1)
        return words.joinToString(" ")
    }

    private fun usableKey(k: String): Boolean {
        val words = k.split(' ')
        return k.length in 3..40 && words.size <= 5 && words.none { it in stopWords }
    }

    /** The label part of a line: up to its first colon or its first digit. */
    private fun labelPart(text: String): String {
        val colon = text.indexOf(':')
        val digit = text.indexOfFirst { it.isDigit() }
        val end = listOf(colon, digit).filter { it >= 0 }.minOrNull() ?: text.length
        return text.substring(0, end)
    }

    /** The value as the paper would write it: grams with their decimals, rupees and carats as whole numbers. */
    fun written(field: Field, value: Long): String = when (field) {
        Field.Gross, Field.Stones, Field.Net -> {
            // Always Latin digits, whatever the phone's language.
            val s = String.format(java.util.Locale.US, "%d.%03d", value / 1000, value % 1000).trimEnd('0')
            if (s.endsWith('.')) s + "0" else s
        }
        else -> value.toString()
    }

    /** A line that the parser would read as [value] for [field], given only [key] as its label. */
    private fun parserKnows(k: String, field: Field, value: Long): Boolean {
        val unit = when (field) { Field.Carat -> "K"; Field.Loan -> ""; else -> " g" }
        val money = if (field == Field.Loan) "Rs " else ""
        val p = PaperParser.parse(listOf(OcrLine("$k: $money${written(field, value)}$unit", 0, 0, 1000, 20)))
        return p.found.isNotEmpty()
    }

    // ---------------- learning ----------------

    /**
     * What one confirmed paper teaches. [confirmed]: the value the person confirmed for each
     * entry, or null when they gave none (not on paper, can't read). Each rule counts once.
     */
    fun learn(reading: Reading, confirmed: Map<Field, Long?>): Set<Rule> {
        val lines = reading.lines.flatMap { PaperParser.splitColumns(it) }
        val out = LinkedHashSet<Rule>()
        for ((field, value) in confirmed) {
            if (value == null || value <= 0) continue
            val read = reading.parsed.found[field]?.value
            if (read == value) continue // read right: nothing to learn
            if (read == null) aliasFor(lines, field, value)?.let { out += Rule(Rule.Kind.Alias, field, it) }
            extraDigit(lines, field, value, read)?.let { out += it }
        }
        return out
    }

    /** The unknown label next to the confirmed value, when there is exactly one. */
    private fun aliasFor(lines: List<OcrLine>, field: Field, value: Long): String? {
        val keys = mutableSetOf<String>()
        for (line in lines) {
            if (PaperParser.valueFor(field, line.text) != value) continue
            var k = key(labelPart(line.text))
            if (k.length < 3) {
                // The value stands alone: its label is just to the left on the same row, or just above.
                val left = lines.filter {
                    it !== line && it.right <= line.left + line.height &&
                        kotlin.math.abs(it.centerY - line.centerY) <= line.height * 0.6
                }.maxByOrNull { it.right }
                val above = lines.filter {
                    it !== line && it.bottom <= line.top + line.height / 4 && it.bottom >= line.top - 4 * line.height &&
                        it.left < line.right && it.right > line.left
                }.maxByOrNull { it.bottom }
                k = key(labelPart((left ?: above)?.text ?: ""))
            }
            if (k.isNotEmpty()) keys += k
        }
        val k = keys.singleOrNull() ?: return null
        if (!usableKey(k) || parserKnows(k, field, value)) return null
        return k
    }

    /** A value read (or seen on the page) with one digit too many in front or at the end. */
    private fun extraDigit(lines: List<OcrLine>, field: Field, value: Long, read: Long?): Rule? {
        if (field == Field.Carat) return null
        // Not read at all: only the loan, where the ₹ sign read as a digit makes the reader refuse it.
        // (A weight written "21.00" is not "21.0" with an extra 0.)
        if (read == null && field != Field.Loan) return null
        val want = written(field, value)
        if (want.count { it.isDigit() } < 3) return null
        val seen: List<String> = if (read != null) listOf(written(field, read))
        else lines.flatMap { l -> token.findAll(l.text).map { it.value }.toList() }
        val rules = seen.mapNotNull { t -> extraDigitRule(field, t, want) }.toSet()
        return rules.singleOrNull()
    }

    private fun digits(s: String) = s.filter { it.isDigit() }

    private fun extraDigitRule(field: Field, seen: String, want: String): Rule? {
        val s = digits(seen)
        val w = digits(want)
        if (s.length != w.length + 1) return null
        return when {
            s.drop(1) == w -> Rule(Rule.Kind.ExtraLeading, field, s.take(1))
            s.dropLast(1) == w -> Rule(Rule.Kind.ExtraTrailing, field, s.takeLast(1))
            else -> null
        }
    }

    // ---------------- suggesting ----------------

    /**
     * Values learned rules would give, for the person to choose. Never one equal to what was
     * read; an entry the rules disagree on gets no suggestion. The parsed paper is not changed.
     */
    fun suggest(reading: Reading, counts: Map<Rule, Int>): Map<Field, Long> {
        val rules = counts.filter { it.value >= MIN_SEEN }.keys
        if (rules.isEmpty()) return emptyMap()
        val parsed = reading.parsed
        val candidates = mutableMapOf<Field, MutableSet<Long>>()

        // Known words in place of the learned labels, read again by the same parser.
        val aliases = rules.filter { it.kind == Rule.Kind.Alias && it.field !in parsed.found }
        if (aliases.isNotEmpty()) {
            val again = PaperParser.parse(reading.lines.map { l -> aliases.fold(l) { acc, r -> relabel(acc, r) } })
            for (r in aliases) again.found[r.field]?.let { candidates.getOrPut(r.field) { mutableSetOf() } += it.value }
        }

        // A digit that keeps being added: take it off and read again.
        for (r in rules.filter { it.kind != Rule.Kind.Alias }) {
            val read = parsed.found[r.field]?.value
            if (read != null) {
                val fixed = drop(written(r.field, read), r)?.let { valueOf(r.field, it) }
                if (fixed != null && fixed > 0) candidates.getOrPut(r.field) { mutableSetOf() } += fixed
            } else if (r.field == Field.Loan) {
                // Not read: try each figure on the page with the digit taken off.
                val found = mutableSetOf<Long>()
                for ((i, l) in reading.lines.withIndex()) {
                    for (m in token.findAll(l.text)) {
                        val t = drop(m.value, r) ?: continue
                        val lines = reading.lines.toMutableList()
                        lines[i] = retoken(l, m.value, t)
                        PaperParser.parse(lines).found[r.field]?.let { found += it.value }
                    }
                }
                found.singleOrNull()?.let { candidates.getOrPut(r.field) { mutableSetOf() } += it }
            }
        }

        return candidates.mapNotNull { (f, values) ->
            val v = values.singleOrNull() ?: return@mapNotNull null
            if (v == parsed.found[f]?.value) null else f to v
        }.toMap()
    }

    /** [text] with the rule's extra digit taken off, keeping its commas and decimal point. */
    private fun drop(text: String, r: Rule): String? = when (r.kind) {
        Rule.Kind.ExtraLeading ->
            if (text.length > 1 && text.startsWith(r.key) && text[1].isDigit()) text.substring(1) else null
        Rule.Kind.ExtraTrailing ->
            if (text.length > 1 && text.endsWith(r.key) && text[text.length - 2].isDigit()) text.dropLast(1) else null
        Rule.Kind.Alias -> null
    }

    private fun valueOf(field: Field, text: String): Long? = when (field) {
        Field.Gross, Field.Stones, Field.Net -> PaperParser.milligrams("$text g")?.toLong()
        Field.Loan -> PaperParser.rupees(text)
        Field.Carat -> PaperParser.carat(text)?.toLong()
    }

    /** The line with one figure written differently, in its text and in its word. */
    private fun retoken(l: OcrLine, from: String, to: String): OcrLine = l.copy(
        text = l.text.replaceFirst(from, to),
        words = l.words.map { w -> if (w.text.contains(from)) w.copy(text = w.text.replaceFirst(from, to)) else w },
    )

    /** The line with a learned label replaced by words the parser knows. */
    private fun relabel(l: OcrLine, r: Rule): OcrLine {
        val name = canonical.getValue(r.field)
        val words = l.words.sortedBy { it.left }
        if (words.isNotEmpty()) {
            for (i in words.indices) for (j in i until minOf(words.size, i + 6)) {
                if (key(words.subList(i, j + 1).joinToString(" ") { it.text }) != r.key) continue
                val run = words.subList(i, j + 1)
                val colon = if (run.last().text.endsWith(":")) ":" else ""
                val joined = OcrLine(
                    name + colon, run.minOf { it.left }, run.minOf { it.top }, run.maxOf { it.right }, run.maxOf { it.bottom },
                )
                val newWords = words.subList(0, i) + joined + words.subList(j + 1, words.size)
                return l.copy(text = newWords.joinToString(" ") { it.text }, words = newWords)
            }
            return l
        }
        val part = labelPart(l.text)
        return if (part.isNotBlank() && key(part) == r.key) l.copy(text = name + " " + l.text.substring(part.length).trimStart()) else l
    }
}
