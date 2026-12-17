package com.gawah.app.core

/** What a made-up test certificate really says. Null: the entry is not on that paper. */
data class Expected(
    val file: String,
    val carat: Int?,
    val grossMg: Int?,
    val stonesMg: Int?,
    val netMg: Int?,
    val loanRupees: Long?,
    val photo: Boolean?,
    val note: String = "",
)

enum class TestItem { Carat, Gross, Stones, Net, Loan, Photo }

/** Correct: the right value, or nothing when the paper has nothing. Wrong: any other value. NotRead: nothing when there was something. */
enum class Score { Correct, Wrong, NotRead }

data class PaperScore(val file: String, val scores: Map<TestItem, Score>, val read: Map<TestItem, String?>, val ms: Long)

data class Tally(val correct: Int = 0, val wrong: Int = 0, val notRead: Int = 0) {
    operator fun plus(s: Score) = when (s) {
        Score.Correct -> copy(correct = correct + 1)
        Score.Wrong -> copy(wrong = wrong + 1)
        Score.NotRead -> copy(notRead = notRead + 1)
    }
    operator fun plus(o: Tally) = Tally(correct + o.correct, wrong + o.wrong, notRead + o.notRead)
    val total: Int get() = correct + wrong + notRead
}

object ReadTest {
    fun <T> scoreValue(expected: T?, read: T?): Score = when {
        read == null && expected == null -> Score.Correct
        read == null -> Score.NotRead
        read == expected -> Score.Correct
        else -> Score.Wrong
    }

    fun score(e: Expected, p: ParsedPaper, ms: Long = 0): PaperScore {
        fun v(f: Field) = p.found[f]?.value
        val pairs: Map<TestItem, Pair<Any?, Any?>> = mapOf(
            TestItem.Carat to (e.carat?.toLong() to v(Field.Carat)),
            TestItem.Gross to (e.grossMg?.toLong() to v(Field.Gross)),
            TestItem.Stones to (e.stonesMg?.toLong() to v(Field.Stones)),
            TestItem.Net to (e.netMg?.toLong() to v(Field.Net)),
            TestItem.Loan to (e.loanRupees to v(Field.Loan)),
            TestItem.Photo to (e.photo to p.photo),
        )
        return PaperScore(
            e.file,
            pairs.mapValues { (_, ev) -> scoreValue(ev.first, ev.second) },
            pairs.mapValues { (_, ev) -> ev.second?.toString() },
            ms,
        )
    }

    fun tally(papers: List<PaperScore>): Map<TestItem, Tally> =
        TestItem.entries.associateWith { item -> papers.fold(Tally()) { t, p -> t + p.scores.getValue(item) } }
}
