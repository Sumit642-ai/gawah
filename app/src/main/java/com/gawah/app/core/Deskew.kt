package com.gawah.app.core

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** A point in image pixels. */
data class Pt(val x: Double, val y: Double)

/** A word or line from the recogniser with its four corners: top-left, top-right, bottom-right, bottom-left. */
data class RawText(val text: String, val corners: List<Pt>, val words: List<RawText> = emptyList())

/**
 * A photo of a paper is rarely straight. Labels and their values sit on one row of the paper,
 * but on a tilted photo the value can be far above or below its label. This turns the whole
 * page back by the paper's tilt, so that rows are level again before the parser pairs them.
 * Plain Kotlin, so it can be tested.
 */
object Deskew {
    /** Beyond this the photo is sideways or upside down: leave it alone. */
    const val MAX_DEGREES = 20.0

    /** The paper's tilt in radians: the median slope of lines long enough to measure. */
    fun angle(lines: List<RawText>): Double {
        val slopes = lines.mapNotNull { l ->
            if (l.corners.size < 4 || l.text.length < 4) return@mapNotNull null
            val (a, b) = l.corners[0] to l.corners[1]
            val dx = b.x - a.x
            if (dx < 40) return@mapNotNull null
            atan2(b.y - a.y, dx)
        }.sorted()
        if (slopes.isEmpty()) return 0.0
        val median = slopes[slopes.size / 2]
        return if (Math.toDegrees(kotlin.math.abs(median)) > MAX_DEGREES) 0.0 else median
    }

    fun rotate(p: Pt, angle: Double, cx: Double, cy: Double): Pt {
        val c = cos(angle)
        val s = sin(angle)
        val x = p.x - cx
        val y = p.y - cy
        return Pt(cx + x * c - y * s, cy + x * s + y * c)
    }

    private fun box(points: List<Pt>): Box = Box(
        points.minOf { it.x }.toInt(), points.minOf { it.y }.toInt(),
        points.maxOf { it.x }.toInt(), points.maxOf { it.y }.toInt(),
    )

    /** Level lines (and their words) for the parser. [cx], [cy]: the image centre. */
    fun level(lines: List<RawText>, angle: Double, cx: Double, cy: Double): List<OcrLine> {
        fun one(t: RawText, words: List<OcrLine>): OcrLine {
            val b = box(t.corners.map { rotate(it, -angle, cx, cy) })
            return OcrLine(t.text, b.left, b.top, b.right, b.bottom, words)
        }
        return lines.filter { it.corners.size >= 4 }.map { l ->
            one(l, l.words.filter { it.corners.size >= 4 }.map { one(it, emptyList()) })
        }
    }

    /** A box found on the level page, turned back onto the photo (as the box around it). */
    fun back(b: Box, angle: Double, cx: Double, cy: Double): Box {
        if (angle == 0.0) return b
        val pts = listOf(
            Pt(b.left.toDouble(), b.top.toDouble()), Pt(b.right.toDouble(), b.top.toDouble()),
            Pt(b.right.toDouble(), b.bottom.toDouble()), Pt(b.left.toDouble(), b.bottom.toDouble()),
        ).map { rotate(it, angle, cx, cy) }
        return box(pts)
    }

    /** Everything at once: level the page, parse it, and put the found boxes back on the photo. */
    fun parse(lines: List<RawText>, width: Int, height: Int): ParsedPaper {
        val a = angle(lines)
        val cx = width / 2.0
        val cy = height / 2.0
        val p = PaperParser.parse(level(lines, a, cx, cy))
        return p.copy(found = p.found.mapValues { (_, f) -> f.copy(box = back(f.box, a, cx, cy)) })
    }

    /** The same as [parse], and also the level lines it read, for learning from corrections. */
    fun reading(lines: List<RawText>, width: Int, height: Int): Reading {
        val a = angle(lines)
        val cx = width / 2.0
        val cy = height / 2.0
        val level = level(lines, a, cx, cy)
        val p = PaperParser.parse(level)
        return Reading(p.copy(found = p.found.mapValues { (_, f) -> f.copy(box = back(f.box, a, cx, cy)) }), level)
    }
}
