package app.plainwright.page.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.plainwright.page.PageWrightApp
import app.plainwright.page.data.Bookmark
import app.plainwright.page.fill.PdfBoxSetup
import app.plainwright.page.reader.Contents
import app.plainwright.page.reader.ContentsItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException

/** Why a file couldn't be shown. */
enum class ReaderError {
    /** Moved, deleted, or PageWright may no longer read it. */
    UNREACHABLE,

    /** Not a PDF, or a damaged one. */
    UNREADABLE,
}

/** What the reader shows around the PDF itself. [page] counts from 0. */
data class ReaderState(
    val uri: Uri? = null,
    val name: String = "",
    val size: Long? = null,
    val pageCount: Int? = null,
    val page: Int = 0,
    val starred: Boolean = false,
    val immersive: Boolean = false,
    val error: ReaderError? = null,
)

/**
 * The open file. Shared by the reader screen and [app.plainwright.page.reader.ReaderFragment], which reports
 * pages, full-screen requests and errors from the PDF library.
 */
class ReaderViewModel(app: Application) : AndroidViewModel(app) {
    private val pw = app as PageWrightApp
    private val dao = pw.database.recentFiles()
    private val marks = pw.database.bookmarks()

    private val _state = MutableStateFlow(ReaderState())
    val state: StateFlow<ReaderState> = _state.asStateFlow()

    /** The pages marked in the open file, first to last. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val bookmarks: StateFlow<List<Bookmark>> = _state.map { it.uri }.distinctUntilChanged()
        .flatMapLatest { uri -> if (uri == null) flowOf(emptyList()) else marks.observe(uri.toString()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The file's own table of contents, or null until it has been asked for and read. */
    private val _contents = MutableStateFlow<List<ContentsItem>?>(null)
    val contents: StateFlow<List<ContentsItem>?> = _contents.asStateFlow()

    /** Reads the table of contents, the first time it is wanted. */
    fun readContents() {
        val uri = _state.value.uri ?: return
        if (_contents.value != null) return
        viewModelScope.launch {
            val items = withContext(Dispatchers.IO) {
                PdfBoxSetup.init(pw)
                try {
                    pw.contentResolver.openInputStream(uri)?.use(Contents::read)
                } catch (_: Exception) {
                    // The page numbers still work.
                    null
                }.orEmpty()
            }
            if (_state.value.uri == uri) _contents.value = items
        }
    }

    /** Marks [page] of the open file, or calls the mark there [name]. */
    fun bookmark(page: Int, name: String = "") {
        val uri = _state.value.uri ?: return
        viewModelScope.launch { marks.upsert(Bookmark(uri.toString(), page, name.trim())) }
    }

    fun removeBookmark(page: Int) {
        val uri = _state.value.uri ?: return
        viewModelScope.launch { marks.delete(uri.toString(), page) }
    }

    private val prefs = app.getSharedPreferences("reader", Context.MODE_PRIVATE)
    private val _night = MutableStateFlow(prefs.getBoolean(NIGHT, false))

    /** Night mode, for every file until it is turned off. */
    val night: StateFlow<Boolean> = _night.asStateFlow()

    fun setNight(on: Boolean) {
        _night.value = on
        prefs.edit { putBoolean(NIGHT, on) }
    }

    /** A page shown but not saved yet, as (file, page counted from 0); see [onPageShown]. */
    private var unsaved: Pair<String, Int>? = null
    private var saveLater: Job? = null

    fun open(uri: Uri) {
        if (_state.value.uri == uri) return
        savePageNow()
        _contents.value = null
        _state.value = ReaderState(uri = uri)
        viewModelScope.launch {
            val saved = dao.get(uri.toString())
            val details = if (saved != null) null else withContext(Dispatchers.IO) { pw.files.details(uri) }
            _state.update {
                if (it.uri != uri) {
                    it
                } else {
                    it.copy(
                        name = saved?.name ?: details?.name.orEmpty(),
                        size = saved?.size ?: details?.size,
                        pageCount = it.pageCount ?: saved?.pageCount,
                        page = saved?.lastPage ?: 0,
                        starred = saved?.starred ?: false,
                    )
                }
            }
        }
    }

    fun setStarred(starred: Boolean) {
        val uri = _state.value.uri ?: return
        _state.update { it.copy(starred = starred) }
        viewModelScope.launch { dao.setStarred(uri.toString(), starred) }
    }

    /** Leaving the reader: the next file starts fresh, even if it is the same one. */
    fun close() {
        savePageNow()
        _contents.value = null
        _state.value = ReaderState()
    }

    /** The page to open [uri] on, counted from 0. */
    suspend fun startPage(uri: Uri): Int = dao.get(uri.toString())?.lastPage ?: 0

    fun onLoaded(uri: Uri, pageCount: Int) {
        _state.update { if (it.uri == uri) it.copy(pageCount = pageCount, error = null) else it }
        viewModelScope.launch { dao.setPageCount(uri.toString(), pageCount) }
    }

    /**
     * The page on screen changed. It is saved once the pages stop moving for a moment, not for every page that
     * flies past while someone flicks through a long file.
     */
    fun onPageShown(uri: Uri, page: Int) {
        val current = _state.value
        if (current.uri != uri || current.page == page) return
        _state.update { it.copy(page = page) }
        unsaved = uri.toString() to page
        saveLater?.cancel()
        saveLater = viewModelScope.launch {
            delay(PAGE_SAVE_DELAY_MS)
            saveLater = null
            savePageNow()
        }
    }

    /**
     * Saves a page still waiting from [onPageShown] straight away. It runs in the app's own scope, so leaving the
     * reader, or going straight back to the app that sent the file, can't cancel it.
     */
    private fun savePageNow() {
        saveLater?.cancel()
        saveLater = null
        val (file, page) = unsaved ?: return
        unsaved = null
        pw.saves.launch { dao.setLastPage(file, page) }
    }

    // By now this view model's own scope has stopped, so the waiting save can't run there.
    override fun onCleared() {
        savePageNow()
    }

    fun onImmersive(immersive: Boolean) {
        _state.update { it.copy(immersive = immersive) }
    }

    fun onError(uri: Uri, error: Throwable) {
        val kind = if (error.isMissingFile()) ReaderError.UNREACHABLE else ReaderError.UNREADABLE
        _state.update { if (it.uri == uri) it.copy(error = kind, immersive = false) else it }
    }

    private fun Throwable.isMissingFile(): Boolean {
        var e: Throwable? = this
        while (e != null) {
            if (e is SecurityException || e is FileNotFoundException) return true
            e = e.cause
        }
        return false
    }

    private companion object {
        const val PAGE_SAVE_DELAY_MS = 600L
        const val NIGHT = "night"
    }
}
