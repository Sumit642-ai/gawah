package com.gawah.app.core

import java.text.Normalizer

/**
 * Papers written in Hindi or Marathi (Devanagari). This turns the words the Devanagari recogniser
 * read into the English label words the reader already knows ("सकल वजन" -> "Gross wt",
 * "ऋण राशि" -> "Loan Amount", "रु." -> "Rs.", "१२.५ ग्राम" -> "12.5 g"), so the same reader, with the
 * same care about wrong values, reads them. Plain Kotlin, so it can be tested.
 *
 * It works word by word and keeps every word's box, so pairing labels and values by position
 * works exactly as for English papers. Words it does not know are left as they are; the reader
 * ignores them. Phrases of several words ("कटौती के बाद वजन") become one word over their boxes.
 */
object HindiWords {

    private val devanagariLetter = Regex("""[\u0900-\u0963\u0970-\u097F]""")
    private val devanagariWord = Regex("""[\u0900-\u0963\u0970-\u097F]+""")

    fun hasDevanagari(text: String): Boolean = devanagariLetter.containsMatchIn(text)

    /** Devanagari digits to 0-9, the nukta dropped (वज़न = वजन), the danda to a space. */
    fun plain(text: String): String {
        val sb = StringBuilder()
        for (c in Normalizer.normalize(text, Normalizer.Form.NFD)) {
            when (c) {
                in '\u0966'..'\u096F' -> sb.append('0' + (c - '\u0966'))
                '\u093C' -> Unit // nukta
                '\u0964', '\u0965' -> sb.append(' ')
                else -> sb.append(c)
            }
        }
        return Normalizer.normalize(sb.toString(), Normalizer.Form.NFC)
    }

    /** Whole words, after [plain]. Empty means the word is dropped (का, की, के ...). */
    private val exact: Map<String, String> = buildMap {
        fun add(english: String, vararg hindi: String) = hindi.forEach { this[it] = english }
        // ---- the five entries ----
        add("Gross", "सकल", "ग्रॉस", "ग्रास", "सकळ")
        add("Total", "कुल", "एकूण", "एकुण", "एकूण")
        add("wt", "वजन", "भार", "वजनः")
        add("Net", "शुद्ध", "नेट", "निव्वळ", "निवळ", "निव्वल", "खालिस")
        add("Stones", "नग", "नगों", "नगो", "नगीना", "नगीने", "खडे", "खडा", "खड़े", "हीरे", "मोती")
        add("Deduction", "कटौती", "घट", "घटाव", "घटत", "वजावट", "मैल", "कमी")
        add("Purity", "शुद्धता", "खरापन", "खरापण", "शुद्धी", "शुध्दता", "शुद्धतेचे")
        add("Carat", "कैरेट", "कैरट", "कॅरेट", "कॅरट", "कैरेट्स", "कॅरेटचे")
        add("Touch", "टंच", "टंचा", "तंच")
        add("Loan", "ऋण", "कर्ज", "कर्जा", "लोन", "उधार")
        add("Sanctioned", "स्वीकृत", "मंजूर", "मंजुर", "मंजूरी", "मंजुरी")
        add("Advance", "अग्रिम")
        add("Principal", "मूलधन", "मुद्दल")
        add("Amount", "राशि", "राशी", "रकम", "रक्कम")
        // ---- other figures, never one of the five ----
        add("Market", "बाजार", "बाज़ार")
        add("value", "मूल्य", "कीमत", "किंमत", "मूल्यांकित", "अनुमानित")
        add("rate", "दर", "व्याजदर", "ब्याजदर")
        add("interest", "ब्याज", "व्याज")
        add("fee", "शुल्क", "फीस", "फी")
        add("processing", "प्रोसेसिंग", "प्रक्रिया")
        add("scheme", "योजना", "स्कीम")
        add("tenure", "अवधि", "अवधी", "मुदत", "कालावधी")
        add("outstanding", "बकाया", "थकबाकी", "शेष")
        add("due", "देय")
        add("eligible", "पात्र", "योग्य", "पात्रता", "अधिकतम", "कमाल")
        add("charges", "प्रभार")
        // ---- numbers that are not values ----
        add("No", "क्रमांक", "क्र", "संख्या", "सं", "नं", "नंबर", "नम्बर", "क्रम")
        add("Date", "दिनांक", "तारीख", "तिथि", "तिथी", "दि")
        add("Account", "खाता", "खाते")
        add("Receipt", "रसीद", "पावती", "पर्ची", "परची", "चिट्ठी")
        add("Mobile", "मोबाइल", "मोबाईल", "फोन")
        add("Branch", "शाखा")
        add("Code", "कोड")
        add("page", "पृष्ठ", "पान")
        // ---- units, money, nil, photo ----
        add("g", "ग्राम", "ग्रा", "ग्रॅम", "ग्रम", "ग्रॅ")
        add("Rs", "रु", "रू", "रुपये", "रुपए", "रुपया", "रुपय", "रूपये", "रुपयांचे")
        add("Nil", "शून्य", "निल", "शुन्य")
        add("not", "नहीं", "नही", "नाही")
        add("Photo", "फोटो", "छायाचित्र", "छायाचित्रे")
        add("attached", "संलग्न", "जोडलेला", "जोडलेले", "लगा", "चिपका")
        // ---- small words that only join others ----
        add("", "का", "की", "के", "चा", "ची", "चे", "चं", "एवं", "व", "और", "तथा", "में", "मध्ये")
    }

    /** Word beginnings, for the many endings a word can take (पत्थरों, खड्यांचे ...). */
    private val prefixes: List<Pair<String, String>> = listOf(
        "पत्थर" to "Stones",
        "खड्य" to "Stones",
        "कटौत" to "Deduction",
        "शुद्धत" to "Purity",
    )

    private fun mapWord(w: String): String =
        exact[w] ?: prefixes.firstOrNull { w.startsWith(it.first) && w.length <= it.first.length + 4 }?.second ?: w

    /** Every Devanagari run inside a word, mapped ("(सकल" -> "(Gross", "पत्थर/नग" -> "Stones/Stones"). */
    fun word(text: String): String =
        devanagariWord.replace(plain(text)) { mapWord(it.value) }.let { t ->
            // A word that was only a joining word leaves its punctuation behind: drop that too.
            if (t.any { it.isLetterOrDigit() }) t else ""
        }

    private class Phrase(val parts: List<Pair<Set<String>, Boolean>>, val english: String)

    private fun phrase(english: String, vararg parts: String): Phrase = Phrase(
        parts.map { p -> p.removeSuffix("?").split('|').toSet() to p.endsWith("?") }, english,
    )

    /** Several words that mean one label together. Tried first, in this order. */
    private val phrases = listOf(
        phrase("Wt after deduction", "कटौती", "के|से?", "बाद|पश्चात", "का|चे?", "वजन|भार"),
        phrase("Wt before deduction", "कटौती", "के|से?", "पहले|पूर्व|आधी", "का|चे?", "वजन|भार"),
        phrase("Net wt", "घटीनंतर|घटनंतर", "चे|का?", "वजन|भार"),
        phrase("rate per gram", "दर", "प्रति|प्रती", "ग्राम|ग्रा|ग्रॅम"),
        phrase("rate per gram", "प्रति|प्रती", "ग्राम|ग्रा|ग्रॅम", "दर?"),
        phrase("Amount given", "दी|दिया|दिली|दिलेली", "गई|गयी|गया?", "राशि|राशी|रकम|रक्कम|ऋण|कर्ज"),
    )

    /** A word's text with the punctuation around it removed, for comparing with the phrases. */
    private fun bare(t: String) = plain(t).trim { !it.isLetterOrDigit() && it !in '\u0900'..'\u097F' }

    private fun span(words: List<RawText>, text: String): RawText {
        val a = words.first().corners
        val b = words.last().corners
        val corners = if (a.size == 4 && b.size == 4) listOf(a[0], b[1], b[2], a[3]) else a
        return RawText(text, corners)
    }

    /** The words of one line, with phrases joined and every word mapped. */
    fun words(input: List<RawText>): List<RawText> {
        val out = mutableListOf<RawText>()
        var i = 0
        while (i < input.size) {
            var taken = 0
            var english = ""
            for (p in phrases) {
                var j = i
                var ok = true
                for ((alts, optional) in p.parts) {
                    if (j < input.size && bare(input[j].text) in alts) j++
                    else if (!optional) { ok = false; break }
                }
                if (ok && j > i) { taken = j - i; english = p.english; break }
            }
            if (taken > 0) {
                val last = plain(input[i + taken - 1].text)
                val tail = last.takeLastWhile { it in ":.-" }
                out += span(input.subList(i, i + taken), english + tail)
                i += taken
            } else {
                val t = word(input[i].text)
                if (t.isNotBlank()) out += input[i].copy(text = t)
                i++
            }
        }
        return out
    }

    /** One line as the recogniser gave it, turned into English label words. */
    fun line(l: RawText): RawText {
        if (l.words.isEmpty()) {
            val parts = plain(l.text).split(' ').filter { it.isNotEmpty() }.map { RawText(it, l.corners) }
            return l.copy(text = words(parts).joinToString(" ") { it.text })
        }
        val w = words(l.words)
        return l.copy(text = w.joinToString(" ") { it.text }, words = w)
    }

    fun lines(input: List<RawText>): List<RawText> = input.map(::line).filter { it.text.isNotBlank() }
}

/**
 * Two readers on the phone: the Latin one for English papers (it found every result in the
 * English tests) and the Devanagari one for Hindi and Marathi papers. The second runs only when
 * the first found fewer than [ENOUGH] of the five entries, and its result is used only when the
 * paper really has Devanagari writing and it found more entries.
 */
object TwoReaders {
    const val ENOUGH = 3

    fun needsSecond(latin: ParsedPaper): Boolean = latin.count < ENOUGH

    fun pick(latin: ParsedPaper, devanagari: List<RawText>?, width: Int, height: Int): ParsedPaper {
        if (devanagari == null || !needsSecond(latin)) return latin
        if (devanagari.none { HindiWords.hasDevanagari(it.text) }) return latin
        val hindi = Deskew.parse(HindiWords.lines(devanagari), width, height)
        return if (hindi.count > latin.count) hindi else latin
    }
}
