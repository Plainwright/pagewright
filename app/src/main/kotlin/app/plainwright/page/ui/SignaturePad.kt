package app.plainwright.page.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.plainwright.page.R
import app.plainwright.page.fill.Ink
import app.plainwright.page.fill.InkPoint
import app.plainwright.page.fill.thinOut

/** How thick the pen draws on the pad. The saved signature keeps the same thickness for its size. */
private val PadPen = 3.dp

/**
 * A full-screen pad to draw a signature on with a finger. Save hands back the drawing as [Ink], already trimmed to
 * what was drawn.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignaturePadDialog(onSave: (Ink) -> Unit, onDismiss: () -> Unit) {
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    val current = remember { mutableStateListOf<Offset>() }
    val penPx = with(LocalDensity.current) { PadPen.toPx() }
    val drawn = strokes.isNotEmpty()

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            contentWindowInsets = safeInsets,
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.draw_signature)) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cancel))
                        }
                    },
                    actions = {
                        TextButton(onClick = { strokes.clear() }, enabled = drawn) { Text(stringResource(R.string.clear)) }
                        TextButton(
                            onClick = {
                                val ink = Ink.fromDrawing(strokes.map { s -> s.map { InkPoint(it.x, it.y) } }, penPx)
                                if (ink != null) onSave(ink)
                            },
                            enabled = drawn,
                        ) { Text(stringResource(R.string.save)) }
                    },
                )
            },
        ) { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .aspectRatio(2.2f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White, RoundedCornerShape(12.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                        .pointerInput(penPx) {
                            // A finger that slides off the pad keeps drawing along its edge, never past it.
                            val edge = penPx / 2
                            fun inside(p: Offset) = Offset(
                                p.x.coerceIn(edge, (size.width - edge).coerceAtLeast(edge)),
                                p.y.coerceIn(edge, (size.height - edge).coerceAtLeast(edge)),
                            )
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                down.consume()
                                current.clear()
                                current += inside(down.position)
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    change.historical.forEach { current += inside(it.position) }
                                    current += inside(change.position)
                                    change.consume()
                                    if (!change.pressed) break
                                }
                                val points = thinOut(current.map { InkPoint(it.x, it.y) }, minGap = 1.5f)
                                strokes += points.map { Offset(it.x, it.y) }
                                current.clear()
                            }
                        },
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        val line = size.height * 0.72f
                        drawLine(Color(0xFFB9B4AA), Offset(size.width * 0.06f, line), Offset(size.width * 0.94f, line), strokeWidth = 1.dp.toPx())
                        (strokes + listOf(current.toList())).forEach { stroke ->
                            val points = stroke.map { InkPoint(it.x, it.y) }
                            drawSteps(app.plainwright.page.fill.smoothPath(points), penPx, PenInk)
                        }
                    }
                    if (!drawn && current.isEmpty()) {
                        Text(
                            stringResource(R.string.draw_hint),
                            modifier = Modifier.align(Alignment.Center).padding(16.dp),
                            color = Color(0xFF7A756C),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
                Text(
                    stringResource(R.string.signature_private),
                    modifier = Modifier.padding(top = 16.dp).widthIn(max = 640.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * The saved signature: add it to the page, draw a new one, or delete it from the phone (after asking).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignatureSheet(ink: Ink, onAdd: () -> Unit, onRedraw: () -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    var askDelete by rememberSaveable { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).navigationBarsPadding()) {
            Text(
                stringResource(R.string.signature_title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Box(
                Modifier
                    .padding(top = 16.dp)
                    .fillMaxWidth()
                    .height(120.dp)
                    .background(Color.White, RoundedCornerShape(12.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    // As big as fits, in the middle.
                    val width = minOf(size.width, size.height / ink.aspect)
                    val left = (size.width - width) / 2
                    val top = (size.height - width * ink.aspect) / 2
                    translate(left, top) { drawInk(ink, width, PenInk) }
                }
            }
            Text(
                stringResource(R.string.signature_private),
                modifier = Modifier.padding(top = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onAdd, modifier = Modifier.fillMaxWidth().padding(top = 20.dp)) {
                Text(stringResource(R.string.add_to_page))
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { askDelete = true }) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
                Spacer(Modifier.weight(1f))
                OutlinedButton(onClick = onRedraw) { Text(stringResource(R.string.draw_new)) }
            }
        }
    }
    if (askDelete) {
        AlertDialog(
            onDismissRequest = { askDelete = false },
            title = { Text(stringResource(R.string.delete_signature_title)) },
            text = { Text(stringResource(R.string.delete_signature_body)) },
            confirmButton = {
                TextButton(onClick = {
                    askDelete = false
                    onDelete()
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { askDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
