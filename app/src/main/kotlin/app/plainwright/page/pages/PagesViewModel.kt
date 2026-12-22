package app.plainwright.page.pages

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.plainwright.page.PageWrightApp
import app.plainwright.page.fill.PageGeometry
import app.plainwright.page.fill.PageImages
import app.plainwright.page.fill.Lock
import app.plainwright.page.fill.LockedUse
import app.plainwright.page.fill.PasswordAsk
import app.plainwright.page.fill.PdfBoxSetup
import app.plainwright.page.fill.PdfLock
import app.plainwright.page.fill.Unlocked
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

/** Why a file can't be opened in Organise pages, or merged into it. */
enum class PagesFailure {
    /** Moved, deleted, or PageWright may no longer read it. */
    UNREACHABLE,

    /** Protected in a way that needs more than a password. */
    LOCKED,

    /** Not a PDF, or too damaged to change. */
    UNREADABLE,
}

/** A file whose pages are in Organise pages: the one opened, or one merged in. [locked] if it is protected. */
data class PageSource(val name: String, val pages: List<PageGeometry>, val locked: Boolean = false)

/** A protected file, [name], that waits for its password: the one opened, or one being merged in. */
data class PagesAsk(val uri: Uri, val name: String, val merging: Boolean, val ask: PasswordAsk)

/** Something Organise pages says once, in a message at the bottom. */
sealed interface PagesMessage {
    data class Merged(val name: String, val pages: Int) : PagesMessage
    data class CantMerge(val name: String, val failure: PagesFailure) : PagesMessage
}

/**
 * Organise pages for one file.
 *
 * @property pages the pages as they will be saved, in order.
 * @property selected the pages picked, by [PageRef.id].
 * @property signed the opened file carries a digital signature, which a new PDF made from it can't keep.
 * @property ask a protected file waits for its password.
 */
data class PagesState(
    val uri: Uri? = null,
    val name: String = "",
    val loading: Boolean = true,
    val failure: PagesFailure? = null,
    val sources: List<PageSource> = emptyList(),
    val pages: List<PageRef> = emptyList(),
    val selected: Set<Long> = emptySet(),
    val signed: Boolean = false,
    val canUndo: Boolean = false,
    val busy: Boolean = false,
    val message: PagesMessage? = null,
    val ask: PagesAsk? = null,
) {
    /** The protected file whose protection the new PDF gets: the first one with a page in it. Null if there is none. */
    val lockedSource: Int? get() = lockedSource(pages)

    fun lockedSource(pages: List<PageRef>): Int? =
        sources.indices.firstOrNull { i -> sources[i].locked && pages.any { it.source == i } }

    /** Anything moved, turned, deleted or merged in since the file was opened. */
    val changed: Boolean
        get() = pages.size != sources.firstOrNull()?.pages?.size ||
            pages.withIndex().any { (i, page) -> page.source != 0 || page.index != i || page.turn != 0 }

    val merged: Boolean get() = pages.any { it.source != 0 }

    fun geometry(page: PageRef): PageGeometry? = sources.getOrNull(page.source)?.pages?.getOrNull(page.index)
}

class PagesViewModel(app: Application) : AndroidViewModel(app) {
    private val pw = app as PageWrightApp

    private val _state = MutableStateFlow(PagesState())
    val state: StateFlow<PagesState> = _state.asStateFlow()

    private var session: Session? = null
    private var nextId = 1L

    /** Earlier page lists, for Undo. */
    private val history = ArrayDeque<List<PageRef>>()

    /** PageWright's private copies of the files, and pictures of their pages. */
    private class Session(val dir: File) {
        val files = mutableListOf<File>()
        val images = mutableListOf<PageImages>()
        val locks = mutableListOf<Lock?>()

        fun close() {
            images.forEach { it.close() }
            dir.deleteRecursively()
        }
    }

    fun open(uri: Uri) {
        if (_state.value.uri == uri) return
        close()
        _state.value = PagesState(uri = uri)
        start(uri)
    }

    /** Tries [password] on the protected file being opened or merged in. */
    fun unlock(password: String) {
        val waiting = _state.value.ask ?: return
        _state.update { it.copy(ask = null) }
        if (waiting.merging) merge(waiting.uri, password, waiting.ask.opens) else start(waiting.uri, password, waiting.ask.opens)
    }

    /** The protected file isn't merged in after all. */
    fun cancelUnlock() {
        _state.update { it.copy(ask = null) }
    }

    private fun start(uri: Uri, password: String? = null, opens: String? = null) {
        viewModelScope.launch {
            val name = withContext(Dispatchers.IO) { pw.files.details(uri).name }
            _state.update { if (it.uri == uri) it.copy(name = name) else it }
            val s = Session(File(File(pw.cacheDir, "pages").apply { deleteRecursively() }, UUID.randomUUID().toString()))
            val loaded = withContext(Dispatchers.IO) { load(s, uri, name, password, opens) }
            if (_state.value.uri != uri) {
                s.close()
                return@launch
            }
            when (loaded) {
                is Loaded.Failed -> {
                    s.close()
                    _state.update { it.copy(loading = false, failure = loaded.failure) }
                }
                is Loaded.Locked -> {
                    s.close()
                    _state.update { it.copy(ask = PagesAsk(uri, name, merging = false, loaded.ask)) }
                }
                is Loaded.Ready -> {
                    session = s
                    val pages = PageList.of(0, loaded.source.pages.size, nextId).also { nextId += it.size }
                    _state.update {
                        it.copy(loading = false, sources = listOf(loaded.source), pages = pages, signed = loaded.signed)
                    }
                }
            }
        }
    }

    private sealed interface Loaded {
        data class Ready(val source: PageSource, val signed: Boolean) : Loaded
        data class Failed(val failure: PagesFailure) : Loaded
        data class Locked(val ask: PasswordAsk) : Loaded
    }

    /** Copies [uri] into [s] as its next file, checks it, and gets its page pictures ready. */
    private fun load(s: Session, uri: Uri, name: String, password: String?, opens: String?): Loaded {
        val file = File(s.dir, "source-${s.files.size}.pdf")
        try {
            s.dir.mkdirs()
            val input = pw.contentResolver.openInputStream(uri) ?: return Loaded.Failed(PagesFailure.UNREACHABLE)
            input.use { from -> file.outputStream().use { from.copyTo(it) } }
        } catch (_: SecurityException) {
            file.delete()
            return Loaded.Failed(PagesFailure.UNREACHABLE)
        } catch (_: IOException) {
            file.delete()
            return Loaded.Failed(PagesFailure.UNREACHABLE)
        } catch (_: IllegalArgumentException) {
            file.delete()
            return Loaded.Failed(PagesFailure.UNREACHABLE)
        }
        PdfBoxSetup.init(pw)
        val lock = when (val unlocked = PdfLock.unlock(file, LockedUse.REUSE, password, opens)) {
            is Unlocked.Open -> unlocked.lock
            is Unlocked.NeedsPassword -> return Loaded.Locked(unlocked.ask).also { file.delete() }
            Unlocked.Unsupported -> return Loaded.Failed(PagesFailure.LOCKED).also { file.delete() }
            Unlocked.Unreadable -> return Loaded.Failed(PagesFailure.UNREADABLE).also { file.delete() }
        }
        return when (val opened = PageTools.open(file)) {
            PagesOpened.Locked -> Loaded.Failed(PagesFailure.LOCKED).also { file.delete() }
            PagesOpened.Unreadable -> Loaded.Failed(PagesFailure.UNREADABLE).also { file.delete() }
            is PagesOpened.Ready -> try {
                val images = PageImages(file, opened.pages)
                s.files += file
                s.images += images
                s.locks += lock
                Loaded.Ready(PageSource(name, opened.pages, locked = lock != null), opened.signed)
            } catch (_: Exception) {
                // Android's own PDF code can't draw it.
                file.delete()
                Loaded.Failed(PagesFailure.UNREADABLE)
            }
        }
    }

    /** Leaving Organise pages: changes not saved are dropped, and the private copies are deleted. */
    fun close() {
        session?.close()
        session = null
        history.clear()
        beforeDrag = null
        _state.value = PagesState()
    }

    override fun onCleared() {
        session?.close()
        session = null
    }

    suspend fun pageImage(page: PageRef, widthPx: Int): Bitmap? = session?.images?.getOrNull(page.source)?.page(page.index, widthPx)

    /** Adds every page of the PDF at [uri] after the last page. */
    fun merge(uri: Uri) = merge(uri, null, null)

    private fun merge(uri: Uri, password: String?, opens: String?) {
        val s = session ?: return
        val opened = _state.value.uri
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val name = withContext(Dispatchers.IO) { pw.files.details(uri).name }
            val loaded = withContext(Dispatchers.IO) { load(s, uri, name, password, opens) }
            if (_state.value.uri != opened || session !== s) {
                // Organise pages closed meanwhile, and the private copies with it.
                if (loaded is Loaded.Ready) s.images.lastOrNull()?.close()
                return@launch
            }
            when (loaded) {
                is Loaded.Locked -> _state.update { it.copy(busy = false, ask = PagesAsk(uri, name, merging = true, loaded.ask)) }
                is Loaded.Failed -> _state.update { it.copy(busy = false, message = PagesMessage.CantMerge(name, loaded.failure)) }
                is Loaded.Ready -> {
                    val source = _state.value.sources.size
                    val added = PageList.of(source, loaded.source.pages.size, nextId).also { nextId += it.size }
                    pushHistory()
                    _state.update {
                        it.copy(
                            busy = false,
                            sources = it.sources + loaded.source,
                            pages = it.pages + added,
                            message = PagesMessage.Merged(name, added.size),
                        )
                    }
                }
            }
        }
    }

    fun messageShown() {
        _state.update { it.copy(message = null) }
    }

    fun toggle(id: Long) {
        _state.update { it.copy(selected = if (id in it.selected) it.selected - id else it.selected + id) }
    }

    fun selectAll() {
        _state.update { state -> state.copy(selected = state.pages.map { it.id }.toSet()) }
    }

    fun clearSelection() {
        _state.update { it.copy(selected = emptySet()) }
    }

    fun move(from: Int, to: Int) = change { PageList.move(it, from, to) }

    /** The page list before the drag going on now, so the whole drag is one step for Undo. */
    private var beforeDrag: List<PageRef>? = null

    fun dragStarted() {
        beforeDrag = _state.value.pages
    }

    /** A page being dragged passed over another: they swap places, without a step for Undo of its own. */
    fun dragMove(from: Int, to: Int) {
        _state.update { it.copy(pages = PageList.move(it.pages, from, to)) }
    }

    fun dragEnded() {
        val before = beforeDrag ?: return
        beforeDrag = null
        if (before != _state.value.pages) {
            history.addLast(before)
            trimHistory()
            _state.update { it.copy(canUndo = true) }
        }
    }

    /** Turns the picked pages a quarter turn clockwise. */
    fun rotateSelected() {
        val ids = _state.value.selected
        if (ids.isNotEmpty()) change { PageList.rotate(it, ids, 90) }
    }

    /** Deletes the picked pages. Returns false, changing nothing, if that would leave no pages at all. */
    fun deleteSelected(): Boolean {
        val state = _state.value
        if (state.selected.isEmpty()) return true
        if (state.pages.all { it.id in state.selected }) return false
        change { PageList.delete(it, state.selected) }
        _state.update { it.copy(selected = emptySet()) }
        return true
    }

    fun undo() {
        val previous = history.removeLastOrNull() ?: return
        _state.update { state ->
            state.copy(pages = previous, selected = state.selected.filterTo(mutableSetOf()) { id -> previous.any { it.id == id } }, canUndo = history.isNotEmpty())
        }
    }

    private fun pushHistory() {
        history.addLast(_state.value.pages)
        trimHistory()
        _state.update { it.copy(canUndo = true) }
    }

    private fun trimHistory() {
        while (history.size > MAX_UNDO) history.removeFirst()
    }

    private fun change(edit: (List<PageRef>) -> List<PageRef>) {
        val before = _state.value.pages
        val after = edit(before)
        if (after == before) return
        pushHistory()
        _state.update { it.copy(pages = after) }
    }

    /**
     * Makes a new PDF of [pages], ready to save. It goes into PageWright's cache, outside the folder that is deleted
     * when Organise pages closes, so it can still be saved if Android stops PageWright while the Save screen is open.
     * Null if it couldn't be made.
     */
    suspend fun prepare(pages: List<PageRef>): File? {
        val s = session ?: return null
        val files = s.files.toList()
        val lock = _state.value.lockedSource(pages)?.let { s.locks[it] }
        _state.update { it.copy(busy = true) }
        try {
            return withContext(Dispatchers.IO + NonCancellable) {
                val dir = File(pw.cacheDir, "organised").apply {
                    deleteRecursively()
                    mkdirs()
                }
                val out = File(dir, "organised.pdf")
                if (lock == null) return@withContext if (PageTools.build(files, pages, out)) out else null
                // Without its protection a file never leaves the folder that is deleted when Organise pages closes.
                val made = File(s.dir, "organised.pdf")
                val ok = PageTools.build(files, pages, made) && PdfLock.protect(made, out, lock)
                made.delete()
                if (ok) out else null
            }
        } finally {
            _state.update { it.copy(busy = false) }
        }
    }

    private companion object {
        const val MAX_UNDO = 100
    }
}
