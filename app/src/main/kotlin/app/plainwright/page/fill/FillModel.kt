package app.plainwright.page.fill

/**
 * A rectangle on a page as it is shown: in points (1/72 inch) from the shown page's top-left corner, y going down.
 * Everything Fill & sign puts on a page is measured this way, whatever the page's own rotation.
 */
data class Box(val left: Float, val top: Float, val width: Float, val height: Float) {
    val right: Float get() = left + width
    val bottom: Float get() = top + height

    /** How far ([x], [y]) is from this box: 0 inside it. */
    fun distanceTo(x: Float, y: Float): Float {
        val dx = maxOf(left - x, 0f, x - right)
        val dy = maxOf(top - y, 0f, y - bottom)
        return kotlin.math.sqrt(dx * dx + dy * dy)
    }
}

/**
 * What a tap at ([x], [y]) is meant for: the nearest of [candidates] within [slop] points, or null. Small tick boxes
 * are hard to hit exactly with a finger. When several are equally near, the first wins.
 */
fun <T> nearestTo(candidates: List<T>, x: Float, y: Float, slop: Float, box: (T) -> Box): T? {
    var best: T? = null
    var bestDistance = Float.MAX_VALUE
    for (candidate in candidates) {
        val distance = box(candidate).distanceTo(x, y)
        if (distance <= slop && distance < bestDistance) {
            best = candidate
            bestDistance = distance
        }
    }
    return best
}

/**
 * How a page is shown, worked out from its crop box ([x0], [y0]) to ([x1], [y1]) in the page's own coordinates (y up)
 * and its [rotation], a quarter turn clockwise for every 90 degrees. Other angles are treated as none, as most
 * viewers do.
 */
class PageGeometry(
    val x0: Float,
    val y0: Float,
    val x1: Float,
    val y1: Float,
    rotation: Int,
) {
    val rotation: Int = if (rotation % 90 != 0) 0 else ((rotation % 360) + 360) % 360

    private val turned = this.rotation == 90 || this.rotation == 270

    /** Width of the page as shown, in points. */
    val width: Float = if (turned) y1 - y0 else x1 - x0

    /** Height of the page as shown, in points. */
    val height: Float = if (turned) x1 - x0 else y1 - y0

    /** A point in the page's own coordinates, as (x, y) on the shown page. */
    fun toShown(u: Float, v: Float): Pair<Float, Float> = when (rotation) {
        90 -> (v - y0) to (u - x0)
        180 -> (x1 - u) to (v - y0)
        270 -> (y1 - v) to (x1 - u)
        else -> (u - x0) to (y1 - v)
    }

    /** A rectangle in the page's own coordinates, as a [Box] on the shown page. */
    fun toShown(llx: Float, lly: Float, urx: Float, ury: Float): Box {
        val (ax, ay) = toShown(llx, lly)
        val (bx, by) = toShown(urx, ury)
        return Box(minOf(ax, bx), minOf(ay, by), kotlin.math.abs(bx - ax), kotlin.math.abs(by - ay))
    }

    /**
     * The matrix (a, b, c, d, e, f) that takes a point on the shown page, measured with y going up from its
     * bottom-left corner, to the page's own coordinates. Drawing through it puts things upright where they were
     * placed, whatever the page's rotation.
     */
    fun shownToPage(): FloatArray = when (rotation) {
        90 -> floatArrayOf(0f, 1f, -1f, 0f, x1, y0)
        180 -> floatArrayOf(-1f, 0f, 0f, -1f, x1, y1)
        270 -> floatArrayOf(0f, -1f, 1f, 0f, x0, y1)
        else -> floatArrayOf(1f, 0f, 0f, 1f, x0, y0)
    }
}

/** One choice in a list or drop-down field: [value] is what the PDF stores, [label] what people see. */
data class ChoiceOption(val value: String, val label: String)

/** What kind of form field it is, and what it allows. */
sealed interface FieldKind {
    /**
     * Typed text. [fontSize] is the size the form asks for, 0 when it should fit the box. [align] is 0 for left,
     * 1 for centred and 2 for right.
     */
    data class Text(val multiline: Boolean, val maxLength: Int?, val fontSize: Float, val align: Int) : FieldKind

    /** A tick box. */
    data object Toggle : FieldKind

    /** A group of round buttons; one may be picked. Each widget of the field is one button. */
    data object Radio : FieldKind

    /** A list or drop-down. [editable] drop-downs also take text of your own. */
    data class Choice(val options: List<ChoiceOption>, val editable: Boolean, val multiple: Boolean) : FieldKind

    /** A place for a signature. Fill & sign puts the drawn signature there; it is not a digital signature. */
    data object Signature : FieldKind
}

/** The value of a form field. */
sealed interface FieldValue {
    data class Text(val text: String) : FieldValue
    data class Toggle(val on: Boolean) : FieldValue

    /** The button picked, as the index of its widget, or null for none. */
    data class Radio(val picked: Int?) : FieldValue

    /** The values picked, as the PDF stores them (or text typed into an editable drop-down). */
    data class Choice(val picked: List<String>) : FieldValue

    /** Signature fields have no value of their own. */
    data object None : FieldValue
}

/**
 * Where one of a field's boxes sits: on [page] (counted from 0), at [box]. [index] is its place among all the field's
 * boxes, hidden ones included, which is how a round button is picked.
 */
data class Widget(val index: Int, val page: Int, val box: Box)

/**
 * A field of the PDF's form that can be filled in.
 *
 * @property id its place among the form's fields, the same every time the same file is read.
 * @property name the form's own name for it, used to check it is still the same field when saving.
 * @property label what to call it: the form's description of it, or its name.
 */
data class FormField(
    val id: Int,
    val name: String,
    val label: String,
    val kind: FieldKind,
    val widgets: List<Widget>,
    val value: FieldValue,
)

/** Something placed on a page: typed text, a tick, a signature, a highlight, a drawn line or a note. [x] and [y] are its top-left corner. */
sealed interface Placed {
    val id: Long
    val page: Int
    val x: Float
    val y: Float

    /** Its size on the page, in points. */
    val box: Box

    fun movedTo(x: Float, y: Float): Placed

    /** How far ([x], [y]) is from what can be seen of it, for telling what a tap is meant for. */
    fun distanceTo(x: Float, y: Float): Float = box.distanceTo(x, y)
}

/** Text typed anywhere on a page, one or more lines, [size] points high. */
data class PlacedText(
    override val id: Long,
    override val page: Int,
    override val x: Float,
    override val y: Float,
    override val text: String,
    val size: Float = TextLayout.DEFAULT_SIZE,
) : Written {
    override fun withText(text: String) = copy(text = text)

    override val box: Box
        get() {
            val lines = text.split('\n')
            val longest = lines.maxOf { it.length }.coerceAtLeast(1)
            return Box(x, y, longest * size * TextLayout.AVERAGE_WIDTH, lines.size * size * TextLayout.LINE_HEIGHT)
        }

    override fun movedTo(x: Float, y: Float) = copy(x = x, y = y)
}

/** A tick, [size] points square. */
data class PlacedTick(
    override val id: Long,
    override val page: Int,
    override val x: Float,
    override val y: Float,
    val size: Float = Marks.TICK_SIZE,
) : Placed {
    override val box: Box get() = Box(x, y, size, size)
    override fun movedTo(x: Float, y: Float) = copy(x = x, y = y)
}

/** A drawn signature, [width] points wide; its height follows from the [ink]. */
data class PlacedSignature(
    override val id: Long,
    override val page: Int,
    override val x: Float,
    override val y: Float,
    val width: Float,
    val ink: Ink,
) : Placed {
    override val box: Box get() = Box(x, y, width, width * ink.aspect)
    override fun movedTo(x: Float, y: Float) = copy(x = x, y = y)
}

/** How typed text is laid out, the same on screen and in the saved PDF. */
object TextLayout {
    const val DEFAULT_SIZE = 12f
    const val MIN_SIZE = 6f
    const val MAX_SIZE = 36f

    /** Each line is this many times the text size high. */
    const val LINE_HEIGHT = 1.2f

    /** The baseline of a line sits this many times the text size below the line's top. */
    const val BASELINE = 0.94f

    /** A rough average letter width, as a share of the text size, for working out where text ends. */
    const val AVERAGE_WIDTH = 0.55f

    /** The next size up or down, in steps of 2 points, kept between [MIN_SIZE] and [MAX_SIZE]. */
    fun step(size: Float, up: Boolean): Float = (size + if (up) 2f else -2f).coerceIn(MIN_SIZE, MAX_SIZE)
}

/** One step of a drawn line, in the units of whatever it is drawn into. */
sealed interface PathStep {
    data class MoveTo(val x: Float, val y: Float) : PathStep
    data class LineTo(val x: Float, val y: Float) : PathStep
    data class CubicTo(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val x: Float, val y: Float) : PathStep
}

/** The tick mark, drawn the same way on screen and in the PDF. */
object Marks {
    const val TICK_SIZE = 14f

    /** Line width of the tick, as a share of its size. */
    const val TICK_LINE = 0.13f

    /** The tick inside a 1 × 1 square, y going down. */
    val tick: List<PathStep> = listOf(
        PathStep.MoveTo(0.14f, 0.55f),
        PathStep.LineTo(0.40f, 0.80f),
        PathStep.LineTo(0.88f, 0.20f),
    )
}

/** Keeps a placed thing on its page: at least partly inside, never off an edge. */
fun keepOnPage(x: Float, y: Float, width: Float, height: Float, page: PageGeometry): Pair<Float, Float> {
    val maxX = (page.width - width).coerceAtLeast(0f)
    val maxY = (page.height - height).coerceAtLeast(0f)
    return x.coerceIn(0f, maxX) to y.coerceIn(0f, maxY)
}

/**
 * The name offered for a filled-in copy: "Form (filled).pdf", "Form (signed).pdf" when only signatures were added, or
 * "Form (marked).pdf" when only highlights, lines and notes were.
 */
fun filledCopyName(name: String, signedOnly: Boolean, markedOnly: Boolean = false): String {
    val base = name.trim().removeSuffix(".pdf").removeSuffix(".PDF").trim().ifEmpty { "Document" }
    return "$base (${if (signedOnly) "signed" else if (markedOnly) "marked" else "filled"}).pdf"
}
