package com.gawah.app.core

/**
 * A plain text record of what the recogniser saw on one paper, so the parser can be tested on
 * a computer with no phone. One line per item, tab separated:
 *   P  file  width  height
 *   L  x1 y1 x2 y2 x3 y3 x4 y4  text      (a line, its four corners)
 *   W  x1 y1 x2 y2 x3 y3 x4 y4  text      (a word of the line above)
 */
object OcrDump {
    private fun clean(t: String) = t.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ')
    private fun pts(c: List<Pt>) = c.joinToString(" ") { "${it.x.toInt()} ${it.y.toInt()}" }

    fun write(file: String, width: Int, height: Int, lines: List<RawText>): String = buildString {
        append("P\t").append(file).append('\t').append(width).append('\t').append(height).append('\n')
        for (l in lines) {
            append("L\t").append(pts(l.corners)).append('\t').append(clean(l.text)).append('\n')
            for (w in l.words) append("W\t").append(pts(w.corners)).append('\t').append(clean(w.text)).append('\n')
        }
    }

    data class Paper(val file: String, val width: Int, val height: Int, val lines: List<RawText>)

    fun read(text: String): List<Paper> {
        val out = mutableListOf<Paper>()
        var cur: Paper? = null
        val lines = mutableListOf<RawText>()
        fun corners(s: String): List<Pt> =
            s.trim().split(' ').filter { it.isNotEmpty() }.map { it.toDouble() }.chunked(2).filter { it.size == 2 }.map { Pt(it[0], it[1]) }
        fun close() { cur?.let { out += it.copy(lines = lines.toList()) }; lines.clear() }
        for (row in text.lineSequence()) {
            val parts = row.split('\t')
            when (parts[0]) {
                "P" -> { close(); cur = Paper(parts[1], parts[2].toInt(), parts[3].toInt(), emptyList()) }
                "L" -> lines += RawText(parts.getOrElse(2) { "" }, corners(parts[1]))
                "W" -> if (lines.isNotEmpty()) {
                    val l = lines.removeAt(lines.size - 1)
                    lines += l.copy(words = l.words + RawText(parts.getOrElse(2) { "" }, corners(parts[1])))
                }
            }
        }
        close()
        return out
    }
}
