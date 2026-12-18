package com.gawah.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The reading test, run on a computer. The phone's recogniser output for every test paper was
 * saved by the debug reading test (see OcrDump) and is replayed here through the same parser.
 *
 * Papers big121 to big180 are a hidden test: they are left out of the report until a file named
 * HOLDOUT_OPEN is put next to the dumps, so the parser is never tuned on them.
 * Papers big181 to big240 are a second hidden test, designed by a different AI model and made
 * after the parser was frozen.
 */
class CorpusTest {

    private val dir = File("src/test/resources/corpus")

    private fun expected(file: File): Map<String, Expected> {
        val text = file.readText()
        fun field(obj: String, name: String): String? =
            Regex("\"$name\"\\s*:\\s*(null|true|false|-?\\d+|\"[^\"]*\")").find(obj)?.groupValues?.get(1)
                ?.takeIf { it != "null" }?.trim('"')
        return Regex("\\{[^{}]*\\}").findAll(text).map { m ->
            val o = m.value
            Expected(
                file = field(o, "file")!!,
                carat = field(o, "carat")?.toInt(),
                grossMg = field(o, "grossMg")?.toInt(),
                stonesMg = field(o, "stonesMg")?.toInt(),
                netMg = field(o, "netMg")?.toInt(),
                loanRupees = field(o, "loanRupees")?.toLong(),
                photo = field(o, "photo")?.toBoolean(),
            )
        }.associateBy { it.file }
    }

    private fun run(dump: String, key: String): List<PaperScore> {
        val d = File(dir, dump)
        val k = File(dir, key)
        if (!d.exists() || !k.exists()) return emptyList()
        val exp = expected(k)
        return OcrDump.read(d.readText()).mapNotNull { p ->
            val e = exp[p.file] ?: return@mapNotNull null
            ReadTest.score(e, Deskew.parse(p.lines, p.width, p.height))
        }
    }

    private fun number(file: String) = Regex("\\d+").find(file)?.value?.toInt() ?: 0

    private fun table(name: String, papers: List<PaperScore>): String = buildString {
        val t = ReadTest.tally(papers)
        val all = t.values.fold(Tally()) { a, b -> a + b }
        append("== $name: ${papers.size} papers, ${all.correct}/${all.total} correct, ${all.wrong} wrong, ${all.notRead} not read\n")
        for ((item, s) in t) append("   ${item.name.padEnd(7)} correct ${s.correct}  wrong ${s.wrong}  not read ${s.notRead}\n")
    }

    private fun details(papers: List<PaperScore>, exp: Map<String, Expected>): String = buildString {
        for (p in papers) {
            val bad = p.scores.filterValues { it != Score.Correct }
            if (bad.isEmpty()) continue
            val e = exp[p.file]
            append(p.file)
            for ((item, s) in bad) {
                val want = when (item) {
                    TestItem.Carat -> e?.carat; TestItem.Gross -> e?.grossMg; TestItem.Stones -> e?.stonesMg
                    TestItem.Net -> e?.netMg; TestItem.Loan -> e?.loanRupees; TestItem.Photo -> e?.photo
                }
                append("  ${item.name}:${if (s == Score.Wrong) "WRONG" else "miss"} want=$want got=${p.read[item]}")
            }
            append('\n')
        }
    }

    @Test fun corpus() {
        val small = run("readtest-ocr.txt", "expected.json")
        val big = run("readtest2-ocr.txt", "expected2.json")
        if (small.isEmpty() && big.isEmpty()) return // no dumps yet
        val open = File(dir, "HOLDOUT_OPEN").exists()
        val tune = big.filter { number(it.file) <= 120 }
        val hold = big.filter { number(it.file) in 121..180 }
        val fresh = big.filter { number(it.file) > 180 }
        val exp = expected(File(dir, "expected.json")) + expected(File(dir, "expected2.json"))

        val report = buildString {
            append(table("Original 20", small))
            append(table("New papers 1-120 (tuning)", tune))
            if (open) append(table("New papers 121-180 (hidden test)", hold))
            else append("== New papers 121-180 (hidden test): closed (${hold.size} papers)\n")
            if (open && fresh.isNotEmpty()) append(table("Papers 181-240 (second hidden test, other designer)", fresh))
            append("\n-- misses and wrong reads, original 20 and tuning set --\n")
            append(details(small + tune, exp))
            if (open) append("\n-- hidden test --\n").append(details(hold, exp))
            if (open && fresh.isNotEmpty()) append("\n-- second hidden test --\n").append(details(fresh, exp))
        }
        File("build/reports").mkdirs()
        File("build/reports/corpus.txt").writeText(report)
        println(report)

        // The original 20 must stay at least as good as the phone measured before tuning.
        val s = ReadTest.tally(small).values.fold(Tally()) { a, b -> a + b }
        if (small.isNotEmpty()) {
            assertEquals("wrong reads on the original 20", 0, s.wrong)
            assertTrue("correct on the original 20: ${s.correct}", s.correct >= 118)
        }
    }

    /**
     * Hindi and Marathi papers: both readers' output replayed through TwoReaders, as on the phone.
     * Papers hin001-040 are for tuning the Hindi words. Papers from hin041 on are a hidden test,
     * designed by a different AI model after the Hindi reader was frozen; they stay closed until
     * a file named HINDI_HOLDOUT_OPEN is put next to the dumps.
     */
    @Test fun hindi() {
        val latin = File(dir, "readtest3-ocr.txt")
        val dev = File(dir, "readtest3-dev-ocr.txt")
        val key = File(dir, "expected3.json")
        if (!latin.exists() || !dev.exists() || !key.exists()) return
        val exp = expected(key)
        val devByFile = OcrDump.read(dev.readText()).associateBy { it.file }
        val papers = OcrDump.read(latin.readText()).mapNotNull { p ->
            val e = exp[p.file] ?: return@mapNotNull null
            val first = Deskew.parse(p.lines, p.width, p.height)
            ReadTest.score(e, TwoReaders.pick(first, devByFile[p.file]?.lines, p.width, p.height))
        }
        val open = File(dir, "HINDI_HOLDOUT_OPEN").exists()
        val tune = papers.filter { number(it.file) <= 40 }
        val hold = papers.filter { number(it.file) > 40 }
        // How the Latin reader alone does on the same papers: what the Devanagari reader adds.
        val latinOnly = OcrDump.read(latin.readText()).mapNotNull { p ->
            val e = exp[p.file] ?: return@mapNotNull null
            if (number(p.file) > 40 && !open) return@mapNotNull null
            ReadTest.score(e, Deskew.parse(p.lines, p.width, p.height))
        }
        val report = buildString {
            append(table("Hindi/Marathi papers 1-40 (tuning)", tune))
            if (open) append(table("Hindi/Marathi papers 41+ (hidden test, other designer)", hold))
            else append("== Hindi/Marathi papers 41+ (hidden test): closed (${hold.size} papers)\n")
            append(table("Same papers, Latin reader only", latinOnly))
            append("\n-- misses and wrong reads, tuning set --\n")
            append(details(tune, exp))
            if (open) append("\n-- hidden test --\n").append(details(hold, exp))
        }
        File("build/reports").mkdirs()
        File("build/reports/corpus-hindi.txt").writeText(report)
        println(report)
    }
}
