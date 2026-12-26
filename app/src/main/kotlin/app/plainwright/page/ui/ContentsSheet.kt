package app.plainwright.page.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.BookmarkRemove
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.plainwright.page.R
import app.plainwright.page.data.Bookmark
import app.plainwright.page.reader.Contents
import app.plainwright.page.reader.ContentsItem

/**
 * The pages you marked, and the PDF's own table of contents ([contents], null while it is being read). A tap on either goes there.
 * [page] is the one being read, counted from 0; the button at the top marks it or takes its mark off.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContentsSheet(
    page: Int,
    bookmarks: List<Bookmark>,
    contents: List<ContentsItem>?,
    onGo: (Int) -> Unit,
    onBookmark: (page: Int, name: String) -> Unit,
    onRemove: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var renaming by rememberSaveable { mutableStateOf<Int?>(null) }
    val marked = bookmarks.any { it.page == page }
    val here = remember(contents, page) { contents?.let { Contents.at(it, page) } }
    val list = rememberLazyListState()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        LazyColumn(state = list, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp)) {
            item(key = "mark") {
                TextButton(onClick = { if (marked) onRemove(page) else onBookmark(page, "") }) {
                    Icon(if (marked) Icons.Outlined.BookmarkRemove else Icons.Outlined.BookmarkAdd, contentDescription = null)
                    Text(
                        stringResource(if (marked) R.string.unbookmark_page else R.string.bookmark_page, page + 1),
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
            }
            if (bookmarks.isNotEmpty()) {
                item(key = "h-marks") { Heading(stringResource(R.string.bookmarks)) }
                items(bookmarks, key = { "mark-${it.page}" }) { mark ->
                    val name = mark.name.ifEmpty { stringResource(R.string.page_n, mark.page + 1) }
                    Row(Modifier.fillMaxWidth().animateItem(), verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            Modifier.weight(1f).heightIn(min = 48.dp).clickable { onGo(mark.page) }.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.Bookmark, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(name, Modifier.weight(1f).padding(start = 12.dp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (mark.name.isNotEmpty()) PageNumber(mark.page)
                        }
                        IconButton(onClick = { renaming = mark.page }) {
                            Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.rename_bookmark, name))
                        }
                        IconButton(onClick = { onRemove(mark.page) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.delete_bookmark, name))
                        }
                    }
                }
            }
            item(key = "h-contents") { Heading(stringResource(R.string.contents)) }
            when {
                contents == null -> item(key = "reading") {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                }
                contents.isEmpty() -> item(key = "none") {
                    Text(
                        stringResource(R.string.no_contents),
                        modifier = Modifier.padding(8.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                else -> itemsIndexed(contents) { i, item ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onGo(item.page) }
                            .padding(start = 8.dp + 16.dp * item.depth.coerceAtMost(4), end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            item.title,
                            modifier = Modifier.weight(1f),
                            // Where you are now stands out.
                            color = if (i == here) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (i == here || item.depth == 0) FontWeight.Medium else FontWeight.Normal,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        PageNumber(item.page)
                    }
                }
            }
        }
    }
    bookmarks.firstOrNull { it.page == renaming }?.let { mark ->
        BookmarkNameDialog(mark, onDone = { onBookmark(mark.page, it); renaming = null }, onDismiss = { renaming = null })
    }
}

@Composable
private fun PageNumber(page: Int) {
    Text(
        (page + 1).toString(),
        modifier = Modifier.padding(start = 12.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Heading(text: String) {
    Text(
        text,
        modifier = Modifier.padding(start = 8.dp, top = 16.dp, bottom = 4.dp).semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun BookmarkNameDialog(mark: Bookmark, onDone: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(mark.name) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.bookmark_name)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.replace('\n', ' ').take(100) },
                modifier = Modifier.focusRequester(focus),
                placeholder = { Text(stringResource(R.string.page_n, mark.page + 1)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onDone(name) }),
            )
        },
        confirmButton = { TextButton(onClick = { onDone(name) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
