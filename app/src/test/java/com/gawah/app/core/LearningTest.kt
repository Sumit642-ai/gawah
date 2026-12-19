package com.gawah.app.core

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * On-device learning from the person's corrections, measured on the phone's saved recogniser
 * output (see CorpusTest). The person is simulated: on each paper they correct every entry to
 * the true value, and the app learns from that (CorrectionMemory).
 *
 * - Run 1: papers big181-200, nothing learned yet (the reader alone).
 * - Run 2: the same 20 papers again, with what run 1 taught.
 * - Run 3: 40 papers never seen while learning (big201-240), with what run 1 taught.
 *
 * "Corrections by hand": entries the person must type or fix. "Taken from learning": entries
 * where accepting the learned suggestion gives the true value (one tap, still confirmed).
 * "Wrong suggestions": learned suggestions that are not the true value (the person ignores them).
 * The reader itself is not changed, so the reading-test numbers stay as they are.
 */
class LearningTest {

    private val dir = File("src/test/resources/corpus")

    private data class Paper(val file: String, val reading: Reading, val truth: Map<Field, Long?>)

    private data class Run(val papers: Int, val entries: Int, val byHand: Int, val learned: Int, val wrongSuggestions: Int) {
        override fun toString() =
            "$papers papers, $entries entries: $byHand corrections by hand, $learned taken from learning, $wrongSuggestions wrong suggestions"
    }

    private fun truths(file: File): Map<String, Map<Field, Long?>> {
        fun field(obj: String, name: String): Long? =
            Regex("\"$name\"\\s*:\\s*(null|-?\\d+)").find(obj)?.groupValues?.get(1)?.takeIf { it != "null" }?.toLong()
        return Regex("\\{[^{}]*\\}").findAll(file.readText()).associate { m ->
            val o = m.value
            val name = Regex("\"file\"\\s*:\\s*\"([^\"]+)\"").find(o)!!.groupValues[1]
            name to mapOf(
                Field.Carat to field(o, "carat"), Field.Gross to field(o, "grossMg"), Field.Stones to field(o, "stonesMg"),
                Field.Net to field(o, "netMg"), Field.Loan to field(o, "loanRupees"),
            )
        }
    }

    private fun run(papers: List<Paper>, counts: Map<Rule, Int>): Run {
        var byHand = 0
        var learned = 0
        var wrong = 0
        for (p in papers) {
            val offered = CorrectionMemory.suggest(p.reading, counts)
            for (f in Field.entries) {
                val truth = p.truth[f]
                val read = p.reading.parsed.found[f]?.value
                val s = offered[f]
                if (s != null && s != truth) wrong++
                when {
                    read == truth -> Unit
                    s != null && s == truth -> learned++
                    else -> byHand++
                }
            }
        }
        return Run(papers.size, papers.size * Field.entries.size, byHand, learned, wrong)
    }

    @Test
    fun learningFromCorrections() {
        val dump = File(dir, "readtest2-ocr.txt")
        val key = File(dir, "expected2.json")
        if (!dump.exists() || !key.exists()) return
        val truth = truths(key)
        fun number(f: String) = Regex("\\d+").find(f)?.value?.toInt() ?: 0
        val papers = OcrDump.read(dump.readText()).mapNotNull { d ->
            val t = truth[d.file] ?: return@mapNotNull null
            Paper(d.file, Deskew.reading(d.lines, d.width, d.height), t)
        }
        val taught = papers.filter { number(it.file) in 181..200 }.sortedBy { it.file }
        val unseen = papers.filter { number(it.file) in 201..240 }.sortedBy { it.file }
        if (taught.isEmpty()) return

        val run1 = run(taught, emptyMap())
        // The person corrects every entry of run 1; the app learns from each paper once.
        val counts = mutableMapOf<Rule, Int>()
        val learnedFrom = mutableListOf<String>()
        for (p in taught) {
            val rules = CorrectionMemory.learn(p.reading, p.truth)
            for (r in rules) counts[r] = (counts[r] ?: 0) + 1
            if (rules.isNotEmpty()) learnedFrom += "${p.file}: ${rules.joinToString { it.id() }}"
        }
        val run2 = run(taught, counts)
        val run3 = run(unseen, counts)

        val report = buildString {
            append("== On-device learning from user corrections (papers big181-200 taught, the reader unchanged)\n")
            append("   Run 1, nothing learned:        $run1\n")
            append("   Run 2, same papers, learned:   $run2\n")
            append("   Run 3, 40 unseen papers:       $run3\n")
            append("   Rules in use (seen on 2+ papers): ${counts.filterValues { it >= CorrectionMemory.MIN_SEEN }.map { "${it.key.id()} x${it.value}" }}\n")
            append("   Rules seen once (not used): ${counts.count { it.value < CorrectionMemory.MIN_SEEN }}\n")
            append("\n-- what each paper taught --\n")
            learnedFrom.forEach { append(it).append('\n') }
        }
        File("build/reports").mkdirs()
        File("build/reports/learning.txt").writeText(report)
        println(report)

        // Learning may only ever save work on the papers it learned from, never add it.
        assertTrue("run 2 needs no more corrections than run 1", run2.byHand <= run1.byHand)
    }
}
