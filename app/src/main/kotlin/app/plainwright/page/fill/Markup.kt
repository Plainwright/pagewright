package app.plainwright.page.fill

import kotlin.math.abs

/** Colours of the highlighter, as 0xRRGGBB. Light, as the words must stay readable through them. */
object MarkerColors {
    val all = listOf(0xFFEB3B, 0xA5E887, 0xFFB3D1, 0xA3D8FF)
}

/** Colours of the pen. */
object PenColors {
    val all = listOf(0x111111, 0xD32F2F, 0x1565C0, 0x2E7D32)
}

/** Something placed that holds words of your own: text on the page, or a note. */
sealed interface Written : Placed {
    val text: String
    fun withText(text: String): Placed
}

/** How words are marked: coloured, with a line under them, or with a line through them. */
enum class MarkStyle {
    HIGHLIGHT, UNDERLINE, STRIKE;

    /** What is drawn for the words in [box], as [PageWords] measures them: the box itself, or a line at the right height in it. */
    fun of(box: Box): Box {
        val line = (box.height * 0.065f).coerceAtLeast(0.9f)
        return when (this) {
            HIGHLIGHT -> box
            // Just under the letters' feet, which are three quarters of the way down, and through the middle of small letters.
            UNDERLINE -> Box(box.left, box.top + box.height * 0.84f, box.width, line)
            STRIKE -> Box(box.left, box.top + box.height * 0.53f - line / 2, box.width, line)
        }
    }
}

/** Words marked in a [style]: one box for every line of them. It stays where the words are, so it can't be moved. */
data class PlacedHighlight(
    override val id: Long,
    override val page: Int,
    val boxes: List<Box>,
    val rgb: Int,
    val style: MarkStyle = MarkStyle.HIGHLIGHT,
) : Placed {
    override val box: Box = around(boxes)
    override val x: Float get() = box.left
    override val y: Float get() = box.top
    override fun movedTo(x: Float, y: Float) = this
    override fun distanceTo(x: Float, y: Float): Float = boxes.minOf { it.distanceTo(x, y) }
}

/**
 * One line drawn with the pen: [points] from its top-left corner ([x], [y]), [line] points thick. [box] is what the
 * points cover; the line itself reaches half its thickness further.
 */
data class PlacedDrawing(
    override val id: Long,
    override val page: Int,
    override val x: Float,
    override val y: Float,
    val points: List<InkPoint>,
    val rgb: Int,
    val line: Float = LINE,
) : Placed {
    override val box: Box = Box(x, y, points.maxOf { it.x }, points.maxOf { it.y })
    override fun movedTo(x: Float, y: Float) = copy(x = x, y = y)
    override fun distanceTo(x: Float, y: Float): Float = points.minOf { Box(this.x + it.x, this.y + it.y, 0f, 0f).distanceTo(x, y) }

    /** The line on the shown page, or, with [left] and [top] and a [scale], anywhere else. */
    fun path(left: Float = x, top: Float = y, scale: Float = 1f): List<PathStep> =
        smoothPath(points.map { InkPoint(left + it.x * scale, top + it.y * scale) })

    companion object {
        const val LINE = 2f

        /** The line through [drawn], points on the shown page. */
        fun of(id: Long, page: Int, drawn: List<InkPoint>, rgb: Int): PlacedDrawing {
            val left = drawn.minOf { it.x }
            val top = drawn.minOf { it.y }
            return PlacedDrawing(id, page, left, top, thinOut(drawn, 0.6f).map { InkPoint(it.x - left, it.y - top) }, rgb)
        }
    }
}

/** A yellow note with your words on it, as tall as they need. */
data class PlacedNote(
    override val id: Long,
    override val page: Int,
    override val x: Float,
    override val y: Float,
    override val text: String,
) : Written {
    /** The words, broken into lines. The same on screen and in the PDF, so the note looks the same in both. */
    val lines: List<String> get() = wrap(text, LINE_LETTERS)

    override val box: Box get() = Box(x, y, WIDTH, lines.size.coerceAtLeast(1) * SIZE * TextLayout.LINE_HEIGHT + PADDING * 2)
    override fun movedTo(x: Float, y: Float) = copy(x = x, y = y)
    override fun withText(text: String) = copy(text = text)

    companion object {
        const val WIDTH = 150f
        const val PADDING = 7f
        const val SIZE = 10f
        const val PAPER = 0xFFF3A3
        const val EDGE = 0xD8C24A

        /** About as many letters as fit on a line. A line of wide ones is written smaller when it is saved. */
        const val LINE_LETTERS = 26
    }
}

/** [text] in lines of at most [letters], broken between words where it can be. Line breaks already there are kept. */
fun wrap(text: String, letters: Int): List<String> = printableLines(text).flatMap { line ->
    val out = mutableListOf<String>()
    var rest = line
    while (rest.length > letters) {
        val space = rest.lastIndexOf(' ', letters)
        val cut = if (space > 0) space else letters
        out += rest.substring(0, cut)
        rest = rest.substring(cut).trimStart()
    }
    out + rest
}

/** A word of the page's own text: where it is, and which [line] it is on. In reading order. */
data class WordBox(val box: Box, val line: Int)

object Highlighting {
    /** How far from the nearest word a finger may be, in points, and still mean the words. */
    private const val REACH = 26f

    /** How tall a mark is where the page has no text of its own, as on a scan. */
    const val BAND = 14f

    /**
     * What a finger drawn from [from] to [to] highlights: the words from the one nearest its start to the one nearest
     * its end, as when text is selected, one box a line. One end may run on into the margin, as fingers do. Where there is
     * no text, a straight band along the finger.
     */
    fun mark(words: List<WordBox>, from: InkPoint, to: InkPoint): List<Box> {
        val a = nearest(words, from)
        val b = nearest(words, to)
        fun touches(word: Int, at: InkPoint) = words[word].box.distanceTo(at.x, at.y) <= REACH
        if (a == null || b == null || (!touches(a, from) && !touches(b, to))) return listOfNotNull(band(from, to))
        return words.subList(minOf(a, b), maxOf(a, b) + 1).groupBy { it.line }.values.map { around(it.map { word -> word.box }) }
    }

    /** The word nearest to [at], or null when none is at about its height. */
    private fun nearest(words: List<WordBox>, at: InkPoint): Int? {
        // Above or below counts double: a finger is nearly always on the right line, but often past its end.
        fun away(box: Box) = maxOf(box.left - at.x, 0f, at.x - box.right) + 2 * maxOf(box.top - at.y, 0f, at.y - box.bottom)
        val best = words.indices.minByOrNull { away(words[it].box) } ?: return null
        return best.takeIf { words[it].box.let { box -> maxOf(box.top - at.y, at.y - box.bottom) } <= REACH }
    }

    private fun band(from: InkPoint, to: InkPoint): Box? {
        val width = abs(to.x - from.x)
        if (width < 3f) return null
        return Box(minOf(from.x, to.x), (from.y + to.y) / 2 - BAND / 2, width, BAND)
    }
}

/** The smallest box around all of [boxes]. */
fun around(boxes: List<Box>): Box {
    val left = boxes.minOf { it.left }
    val top = boxes.minOf { it.top }
    return Box(left, top, boxes.maxOf { it.right } - left, boxes.maxOf { it.bottom } - top)
}
