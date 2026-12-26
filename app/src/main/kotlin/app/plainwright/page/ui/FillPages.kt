package app.plainwright.page.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import app.plainwright.page.R
import app.plainwright.page.fill.Box as PageBox
import app.plainwright.page.fill.FieldKind
import app.plainwright.page.fill.FieldValue
import app.plainwright.page.fill.FillState
import app.plainwright.page.fill.FormField
import app.plainwright.page.fill.Highlighting
import app.plainwright.page.fill.Ink
import app.plainwright.page.fill.InkPoint
import app.plainwright.page.fill.MarkStyle
import app.plainwright.page.fill.Marks
import app.plainwright.page.fill.PathStep
import app.plainwright.page.fill.Placed
import app.plainwright.page.fill.PlacedDrawing
import app.plainwright.page.fill.PlacedHighlight
import app.plainwright.page.fill.PlacedNote
import app.plainwright.page.fill.PlacedSignature
import app.plainwright.page.fill.PlacedText
import app.plainwright.page.fill.PlacedTick
import app.plainwright.page.fill.TextLayout
import app.plainwright.page.fill.Widget
import app.plainwright.page.fill.WordBox
import app.plainwright.page.fill.scaled
import app.plainwright.page.fill.smoothPath
import kotlin.math.roundToInt

/** The pale blue that marks a form's fields, as PDF apps usually show them. Pages stay paper-white in dark mode. */
private val FieldTint = Color(0xFFDDE7FA)
private val FieldEdge = Color(0xFF8FA9D9)

/** What's written on the page: near-black, like a pen. */
val PenInk = Color(0xFF111111)

/** Space between pages, and around them. */
private val PageGap = 12.dp

/** Extra room around small placed things, so a finger can grab them. */
private val GrabRoom = 14.dp

/**
 * Every page, top to bottom, as wide as the screen, with the form's fields and the placed text, ticks and signatures
 * drawn over it. Taps go to [onPageTap] in page points; [onField] is the screen reader's way to use a field.
 */
@Composable
fun FillPages(
    state: FillState,
    listState: LazyListState,
    pageImage: suspend (Int, Int) -> Bitmap?,
    selected: Long?,
    editingField: Int?,
    reveal: Widget?,
    notice: String?,
    onPageTap: (page: Int, x: Float, y: Float, slop: Float) -> Unit,
    onField: (FormField, Widget) -> Unit,
    onMove: (id: Long, dx: Float, dy: Float) -> Unit,
    onResize: (id: Long, dx: Float) -> Unit,
    /** The highlighter or the pen, while one is in hand: a finger then marks the page instead of scrolling it. */
    marking: Marking?,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val widthPx = with(density) { (maxWidth - PageGap * 2).roundToPx() }.coerceAtLeast(1)
        // The field being typed into goes near the top, so the keyboard can't cover it.
        LaunchedEffect(reveal) {
            val widget = reveal ?: return@LaunchedEffect
            val geometry = state.pages.getOrNull(widget.page) ?: return@LaunchedEffect
            val scale = widthPx / geometry.width
            val above = with(density) { 72.dp.roundToPx() }
            listState.animateScrollToItem(widget.page + if (notice != null) 1 else 0, (widget.box.top * scale).roundToInt() - above)
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            userScrollEnabled = marking == null,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(PageGap),
        ) {
            if (notice != null) {
                item(key = "notice") { Notice(notice) }
            }
            itemsIndexed(state.pages, key = { index, _ -> index }) { index, geometry ->
                val scale = widthPx / geometry.width
                PageView(
                    index = index,
                    count = state.pages.size,
                    widthPx = widthPx,
                    heightPx = (geometry.height * scale).roundToInt().coerceAtLeast(1),
                    scale = scale,
                    state = state,
                    pageImage = pageImage,
                    selected = selected,
                    editingField = editingField,
                    onPageTap = onPageTap,
                    onField = onField,
                    onMove = onMove,
                    onResize = onResize,
                    marking = marking,
                    onScroll = { listState.dispatchRawDelta(it) },
                )
            }
        }
    }
}

/** The highlighter, a line for words, or the pen in hand, in colour [rgb]. */
class Marking(
    /** How words are marked, or null for the pen, which draws anywhere. */
    val style: MarkStyle?,
    val rgb: Int,
    /** Where the words of a page are. */
    val words: suspend (page: Int) -> List<WordBox>,
    val onHighlight: (page: Int, boxes: List<PageBox>) -> Unit,
    val onLine: (page: Int, points: List<InkPoint>) -> Unit,
)

/**
 * Lies over a page while the highlighter or the pen is in hand. One finger marks, showing the mark as it goes; two
 * fingers scroll the pages.
 */
@Composable
private fun MarkingLayer(index: Int, scale: Float, marking: Marking, onScroll: (Float) -> Unit) {
    val words by produceState(emptyList<WordBox>(), index, marking.style != null) {
        value = if (marking.style != null) marking.words(index) else emptyList()
    }
    var points by remember { mutableStateOf(emptyList<InkPoint>()) }
    val now by rememberUpdatedState(marking)
    val known by rememberUpdatedState(words)
    val scroll by rememberUpdatedState(onScroll)
    Canvas(
        Modifier
            .fillMaxSize()
            .pointerInput(index, scale) {
                fun InkPoint.onPage() = InkPoint(x.coerceIn(0f, size.width / scale), y.coerceIn(0f, size.height / scale))
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val drawn = mutableListOf(InkPoint(down.position.x / scale, down.position.y / scale))
                    points = drawn.toList()
                    var scrolling = false
                    var lost = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (event.changes.any { it.isConsumed }) lost = true
                        if (pressed.size > 1) {
                            // A second finger: not a mark after all, but a way to get further down.
                            scrolling = true
                            points = emptyList()
                        }
                        if (scrolling) {
                            if (pressed.size > 1) scroll(-event.calculatePan().y)
                        } else {
                            event.changes.firstOrNull { it.id == down.id && it.pressed }?.let { change ->
                                drawn += InkPoint(change.position.x / scale, change.position.y / scale).onPage()
                                points = drawn.toList()
                            }
                        }
                        event.changes.forEach { it.consume() }
                        if (pressed.isEmpty() || lost) break
                    }
                    points = emptyList()
                    if (scrolling || lost) return@awaitEachGesture
                    if (now.style != null) {
                        val boxes = Highlighting.mark(known, drawn.first(), drawn.last())
                        if (boxes.isNotEmpty()) now.onHighlight(index, boxes)
                    } else {
                        now.onLine(index, drawn)
                    }
                }
            },
    ) {
        if (points.isEmpty()) return@Canvas
        val style = marking.style
        if (style != null) {
            drawHighlight(Highlighting.mark(words, points.first(), points.last()), marking.rgb, scale, style = style)
        } else {
            drawSteps(smoothPath(points.map { InkPoint(it.x * scale, it.y * scale) }), PlacedDrawing.LINE * scale, solid(marking.rgb))
        }
    }
}

/** [rgb], such as 0xFFEB3B, with nothing seen through it. */
fun solid(rgb: Int): Color = Color(0xFF000000 or rgb.toLong())

/** Marked words over the page, as in the saved PDF: under the marker what is dark stays dark; a line covers what it crosses. */
private fun DrawScope.drawHighlight(
    boxes: List<PageBox>,
    rgb: Int,
    scale: Float,
    left: Float = 0f,
    top: Float = 0f,
    style: MarkStyle = MarkStyle.HIGHLIGHT,
) {
    boxes.map(style::of).forEach {
        drawRect(
            solid(rgb),
            topLeft = Offset((it.left - left) * scale, (it.top - top) * scale),
            size = Size(it.width * scale, it.height * scale),
            blendMode = if (style == MarkStyle.HIGHLIGHT) BlendMode.Multiply else BlendMode.SrcOver,
        )
    }
}

@Composable
private fun Notice(text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = PageGap),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = RoundedCornerShape(12.dp),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.padding(end = 12.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun PageView(
    index: Int,
    count: Int,
    widthPx: Int,
    heightPx: Int,
    scale: Float,
    state: FillState,
    pageImage: suspend (Int, Int) -> Bitmap?,
    selected: Long?,
    editingField: Int?,
    onPageTap: (page: Int, x: Float, y: Float, slop: Float) -> Unit,
    onField: (FormField, Widget) -> Unit,
    onMove: (id: Long, dx: Float, dy: Float) -> Unit,
    onResize: (id: Long, dx: Float) -> Unit,
    marking: Marking?,
    onScroll: (Float) -> Unit,
) {
    val density = LocalDensity.current
    val image by produceState<ImageBitmap?>(null, index, widthPx) { value = pageImage(index, widthPx)?.asImageBitmap() }
    val tap by rememberUpdatedState(onPageTap)
    val slop = with(density) { GrabRoom.toPx() } / scale
    val pageLabel = stringResource(R.string.page_of, index + 1, count)
    Box(
        Modifier
            .padding(horizontal = PageGap)
            .size(with(density) { widthPx.toDp() }, with(density) { heightPx.toDp() })
            .shadow(1.dp)
            .background(Color.White)
            .semantics { contentDescription = pageLabel }
            .pointerInput(index, scale) { detectTapGestures { tap(index, it.x / scale, it.y / scale, slop) } },
    ) {
        image?.let { Image(it, contentDescription = null, modifier = Modifier.fillMaxSize()) }
        state.widgetsByPage[index]?.forEach { (field, widget) ->
            FieldBox(field, widget, state.valueOf(field), scale, focused = field.id == editingField, onUse = { onField(field, widget) })
        }
        state.placed.filter { it.page == index }.forEach { item ->
            PlacedView(item, scale, selected = item.id == selected, onMove = onMove, onResize = onResize)
        }
        if (marking != null) MarkingLayer(index, scale, marking, onScroll)
    }
}

/** Where [box] sits inside a page drawn at [scale] pixels per point. */
private fun Modifier.at(box: PageBox, scale: Float, density: androidx.compose.ui.unit.Density, grow: Dp = 0.dp): Modifier {
    val growPx = with(density) { grow.toPx() }
    return this
        .offset { IntOffset((box.left * scale - growPx).roundToInt(), (box.top * scale - growPx).roundToInt()) }
        .size(with(density) { (box.width * scale + growPx * 2).toDp() }, with(density) { (box.height * scale + growPx * 2).toDp() })
}

/** One box of a form field, showing its current value. Taps reach it through the page, so small boxes are easy to hit. */
@Composable
private fun FieldBox(field: FormField, widget: Widget, value: FieldValue, scale: Float, focused: Boolean, onUse: () -> Unit) {
    val density = LocalDensity.current
    val kind = field.kind
    val shape = if (kind == FieldKind.Radio) CircleShape else RectangleShape
    val edge = if (focused) MaterialTheme.colorScheme.primary else FieldEdge
    val description = fieldDescription(field, value)
    val ticked = stringResource(R.string.ticked)
    val notTicked = stringResource(R.string.not_ticked)
    Box(
        Modifier
            .at(widget.box, scale, density)
            .background(FieldTint, shape)
            .border(if (focused) 2.dp else 0.5.dp, edge, shape)
            .semantics {
                contentDescription = description
                when (kind) {
                    FieldKind.Toggle -> {
                        role = Role.Checkbox
                        stateDescription = if ((value as? FieldValue.Toggle)?.on == true) ticked else notTicked
                    }
                    FieldKind.Radio -> {
                        role = Role.RadioButton
                        selected = (value as? FieldValue.Radio)?.picked == widget.index
                    }
                    is FieldKind.Choice -> role = Role.DropdownList
                    else -> role = Role.Button
                }
                onClick {
                    onUse()
                    true
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        when (kind) {
            is FieldKind.Text -> {
                val text = (value as? FieldValue.Text)?.text.orEmpty()
                if (text.isNotEmpty()) {
                    val box = widget.box
                    val points = when {
                        kind.fontSize > 0f -> kind.fontSize
                        kind.multiline -> 10f
                        else -> (box.height * 0.68f).coerceIn(4f, 12f)
                    }
                    Text(
                        text,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = with(density) { (2f * scale).toDp() }),
                        style = penStyle(points * scale, density),
                        textAlign = when (kind.align) {
                            1 -> TextAlign.Center
                            2 -> TextAlign.End
                            else -> TextAlign.Start
                        },
                        maxLines = if (kind.multiline) Int.MAX_VALUE else 1,
                        overflow = TextOverflow.Clip,
                        softWrap = kind.multiline,
                    )
                }
            }
            FieldKind.Toggle -> if ((value as? FieldValue.Toggle)?.on == true) {
                Canvas(Modifier.fillMaxSize()) {
                    val side = size.minDimension
                    val left = (size.width - side) / 2
                    val top = (size.height - side) / 2
                    drawSteps(Marks.tick.map { it.scaled(left, top, side) }, side * Marks.TICK_LINE, PenInk)
                }
            }
            FieldKind.Radio -> if ((value as? FieldValue.Radio)?.picked == widget.index) {
                Canvas(Modifier.fillMaxSize()) { drawCircle(PenInk, radius = size.minDimension * 0.28f) }
            }
            is FieldKind.Choice -> {
                val picked = (value as? FieldValue.Choice)?.picked.orEmpty()
                val label = picked.joinToString(", ") { v -> kind.options.firstOrNull { it.value == v }?.label ?: v }
                val points = (widget.box.height * 0.68f).coerceIn(4f, 12f)
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        label,
                        modifier = Modifier.weight(1f).padding(horizontal = with(density) { (2f * scale).toDp() }),
                        style = penStyle(points * scale, density),
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                    )
                    if (widget.box.height * scale > with(density) { 14.dp.toPx() }) {
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = FieldEdge)
                    }
                }
            }
            FieldKind.Signature -> Text(
                stringResource(R.string.sign_here),
                modifier = Modifier.fillMaxWidth(),
                style = penStyle((widget.box.height * 0.3f).coerceIn(5f, 14f) * scale, density).copy(color = FieldEdge),
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun fieldDescription(field: FormField, value: FieldValue): String = when (val kind = field.kind) {
    is FieldKind.Text -> {
        val text = (value as? FieldValue.Text)?.text.orEmpty()
        if (text.isEmpty()) stringResource(R.string.field_text_empty, field.label) else stringResource(R.string.field_text, field.label, text)
    }
    FieldKind.Toggle, FieldKind.Radio -> field.label
    is FieldKind.Choice -> {
        val picked = (value as? FieldValue.Choice)?.picked.orEmpty()
        val label = picked.joinToString(", ") { v -> kind.options.firstOrNull { it.value == v }?.label ?: v }
        if (label.isEmpty()) stringResource(R.string.field_choice_empty, field.label) else stringResource(R.string.field_text, field.label, label)
    }
    FieldKind.Signature -> stringResource(R.string.field_signature, field.label)
}

/** Text the way it is written into the PDF: [px] high, lines 1.2 times that apart, baseline where the PDF puts it. */
private fun penStyle(px: Float, density: androidx.compose.ui.unit.Density): TextStyle = with(density) {
    TextStyle(
        color = PenInk,
        fontSize = px.toSp(),
        lineHeight = TextLayout.LINE_HEIGHT.em,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    )
}

/** Text, a tick or a signature on a page. The selected one has a frame, can be dragged, and a signature can be resized. */
@Composable
private fun PlacedView(
    item: Placed,
    scale: Float,
    selected: Boolean,
    onMove: (id: Long, dx: Float, dy: Float) -> Unit,
    onResize: (id: Long, dx: Float) -> Unit,
) {
    val density = LocalDensity.current
    val move by rememberUpdatedState(onMove)
    val resize by rememberUpdatedState(onResize)
    val primary = MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .at(item.box, scale, density, grow = GrabRoom)
            .then(
                // A highlight belongs to its words, so it stays put.
                if (selected && item !is PlacedHighlight) {
                    Modifier.pointerInput(item.id, scale) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            move(item.id, drag.x / scale, drag.y / scale)
                        }
                    }
                } else {
                    Modifier
                },
            ),
    ) {
        val inner = Modifier.padding(GrabRoom).fillMaxSize()
        when (item) {
            is PlacedText -> Text(
                item.text,
                modifier = inner,
                style = penStyle(item.size * scale, density),
                softWrap = false,
                maxLines = Int.MAX_VALUE,
            )
            is PlacedTick -> Canvas(inner) {
                drawSteps(Marks.tick.map { it.scaled(0f, 0f, size.width) }, size.width * Marks.TICK_LINE, PenInk)
            }
            is PlacedSignature -> Canvas(inner) { drawInk(item.ink, size.width, PenInk) }
            is PlacedHighlight -> Canvas(inner) { drawHighlight(item.boxes, item.rgb, scale, item.box.left, item.box.top, item.style) }
            is PlacedDrawing -> Canvas(inner) { drawSteps(item.path(0f, 0f, scale), item.line * scale, solid(item.rgb)) }
            is PlacedNote -> Box(
                inner
                    .background(solid(PlacedNote.PAPER))
                    .border(with(density) { (0.75f * scale).toDp() }, solid(PlacedNote.EDGE))
                    .padding(with(density) { (PlacedNote.PADDING * scale).toDp() }),
            ) {
                Text(
                    item.lines.joinToString("\n"),
                    style = penStyle(PlacedNote.SIZE * scale, density),
                    softWrap = false,
                    maxLines = Int.MAX_VALUE,
                )
            }
        }
        if (selected) {
            Box(inner.border(1.5.dp, primary, RoundedCornerShape(2.dp)))
            if (item is PlacedSignature) {
                // The corner handle: drag it to make the signature bigger or smaller.
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .size(GrabRoom * 2)
                        .pointerInput(item.id, scale) {
                            detectDragGestures { change, drag ->
                                change.consume()
                                resize(item.id, drag.x / scale)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(14.dp).background(primary, CircleShape).border(2.dp, Color.White, CircleShape))
                }
            }
        }
    }
}

/** Draws [steps] as a round-ended line [width] thick. */
fun DrawScope.drawSteps(steps: List<PathStep>, width: Float, color: Color) {
    if (steps.isEmpty()) return
    val path = Path()
    steps.forEach { step ->
        when (step) {
            is PathStep.MoveTo -> path.moveTo(step.x, step.y)
            is PathStep.LineTo -> path.lineTo(step.x, step.y)
            is PathStep.CubicTo -> path.cubicTo(step.x1, step.y1, step.x2, step.y2, step.x, step.y)
        }
    }
    drawPath(path, color, style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round))
    // A path with no length draws nothing on Android: draw single taps as dots.
    val first = steps.first() as? PathStep.MoveTo
    if (first != null && steps.size == 2 && (steps[1] as? PathStep.LineTo)?.let { it.x == first.x && it.y == first.y } == true) {
        drawCircle(color, radius = width / 2, center = Offset(first.x, first.y))
    }
}

/** Draws a signature [width] wide from the top-left corner. */
fun DrawScope.drawInk(ink: Ink, width: Float, color: Color) {
    ink.paths(0f, 0f, width).forEach { drawSteps(it, ink.line * width, color) }
}
