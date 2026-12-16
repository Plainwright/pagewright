package app.plainwright.page.fill

import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

/** A point of a drawn line. */
data class InkPoint(val x: Float, val y: Float)

/**
 * A drawn signature, scaled to be 1 unit wide and [aspect] units high, y going down, with lines [line] units thick.
 * Kept as lines rather than a picture, so it stays sharp at any size and adds only a few kilobytes to a PDF.
 */
data class Ink(val strokes: List<List<InkPoint>>, val aspect: Float, val line: Float) {

    /**
     * Each stroke as a smooth path, scaled to [width] and moved to ([x], [y]), y going down. A stroke of one point
     * becomes a line of no length, which round line ends turn into a dot.
     */
    fun paths(x: Float, y: Float, width: Float): List<List<PathStep>> =
        strokes.map { stroke -> smoothPath(stroke.map { InkPoint(x + it.x * width, y + it.y * width) }) }

    /** The text Fill & sign keeps on the phone for the saved signature. */
    fun encode(): String = buildString {
        append(HEADER).append('\n')
        append(number(aspect)).append(' ').append(number(line)).append('\n')
        strokes.forEach { stroke ->
            append(stroke.joinToString(" ") { "${number(it.x)},${number(it.y)}" }).append('\n')
        }
    }

    companion object {
        private const val HEADER = "PageWright ink 1"

        /** At most this many strokes and points, so a damaged file can't make PageWright run out of memory. */
        private const val MAX_STROKES = 500
        private const val MAX_POINTS = 20_000

        /** The narrowest a signature may be, as a share of its height, so a single upright line still has a width. */
        private const val MIN_WIDTH = 0.25f

        /**
         * A signature from what was drawn on the signature pad, in the pad's own units (pixels), with lines
         * [lineWidth] thick. Null when nothing was drawn.
         */
        fun fromDrawing(strokes: List<List<InkPoint>>, lineWidth: Float): Ink? {
            val drawn = strokes.filter { it.isNotEmpty() }
            if (drawn.isEmpty()) return null
            val all = drawn.flatten()
            val half = lineWidth / 2
            var minX = all.minOf { it.x } - half
            var maxX = all.maxOf { it.x } + half
            val minY = all.minOf { it.y } - half
            val maxY = all.maxOf { it.y } + half
            val height = maxY - minY
            if (maxX - minX < height * MIN_WIDTH) {
                val grow = (height * MIN_WIDTH - (maxX - minX)) / 2
                minX -= grow
                maxX += grow
            }
            val width = max(maxX - minX, 1e-3f)
            return Ink(
                strokes = drawn.map { stroke -> stroke.map { InkPoint((it.x - minX) / width, (it.y - minY) / width) } },
                aspect = height / width,
                line = lineWidth / width,
            )
        }

        /** The signature kept by [encode], or null if the text isn't one. */
        fun decode(text: String): Ink? {
            val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.size < 3 || lines[0] != HEADER) return null
            val sizes = lines[1].split(' ')
            val aspect = sizes.getOrNull(0)?.toFloatOrNull() ?: return null
            val line = sizes.getOrNull(1)?.toFloatOrNull() ?: return null
            if (!aspect.isFinite() || aspect <= 0f || !line.isFinite() || line <= 0f) return null
            val strokes = lines.drop(2).take(MAX_STROKES).map { row ->
                row.split(' ').map { pair ->
                    val (px, py) = pair.split(',').takeIf { it.size == 2 } ?: return null
                    val x = px.toFloatOrNull()?.takeIf { it.isFinite() } ?: return null
                    val y = py.toFloatOrNull()?.takeIf { it.isFinite() } ?: return null
                    InkPoint(x, y)
                }
            }
            if (strokes.sumOf { it.size } > MAX_POINTS) return null
            return Ink(strokes, aspect, line)
        }

        private fun number(value: Float): String = String.format(Locale.ROOT, "%.4f", value).trimEnd('0').trimEnd('.')
    }
}

/**
 * A smooth path through [points]: straight to the middle of the first two, then curves from middle to middle with
 * each point in between as the bend, and straight to the last. Shaky finger strokes come out as flowing lines.
 */
fun smoothPath(points: List<InkPoint>): List<PathStep> {
    if (points.isEmpty()) return emptyList()
    val first = points.first()
    if (points.size == 1) return listOf(PathStep.MoveTo(first.x, first.y), PathStep.LineTo(first.x, first.y))
    if (points.size == 2) return listOf(PathStep.MoveTo(first.x, first.y), PathStep.LineTo(points[1].x, points[1].y))
    val steps = mutableListOf<PathStep>(PathStep.MoveTo(first.x, first.y))
    var from = mid(points[0], points[1])
    steps += PathStep.LineTo(from.x, from.y)
    for (i in 1 until points.size - 1) {
        val bend = points[i]
        val to = mid(points[i], points[i + 1])
        // The quadratic curve from -> bend -> to, written as the cubic curve PDFs and Android both draw.
        steps += PathStep.CubicTo(
            from.x + 2f / 3f * (bend.x - from.x),
            from.y + 2f / 3f * (bend.y - from.y),
            to.x + 2f / 3f * (bend.x - to.x),
            to.y + 2f / 3f * (bend.y - to.y),
            to.x,
            to.y,
        )
        from = to
    }
    val last = points.last()
    steps += PathStep.LineTo(last.x, last.y)
    return steps
}

private fun mid(a: InkPoint, b: InkPoint) = InkPoint((a.x + b.x) / 2, (a.y + b.y) / 2)

/** Drops points closer than [minGap] to the one before, which a finger resting on the screen produces many of. */
fun thinOut(points: List<InkPoint>, minGap: Float): List<InkPoint> {
    if (points.size < 3) return points
    val kept = mutableListOf(points.first())
    for (i in 1 until points.size - 1) {
        val p = points[i]
        val q = kept.last()
        if (abs(p.x - q.x) >= minGap || abs(p.y - q.y) >= minGap) kept += p
    }
    kept += points.last()
    return kept
}
