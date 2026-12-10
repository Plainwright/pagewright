package app.plainwright.page.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.plainwright.page.PageWrightApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

    private val _state = MutableStateFlow(ReaderState())
    val state: StateFlow<ReaderState> = _state.asStateFlow()

    fun open(uri: Uri) {
        if (_state.value.uri == uri) return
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
        _state.value = ReaderState()
    }

    /** The page to open [uri] on, counted from 0. */
    suspend fun startPage(uri: Uri): Int = dao.get(uri.toString())?.lastPage ?: 0

    fun onLoaded(uri: Uri, pageCount: Int) {
        _state.update { if (it.uri == uri) it.copy(pageCount = pageCount, error = null) else it }
        viewModelScope.launch { dao.setPageCount(uri.toString(), pageCount) }
    }

    fun onPageShown(uri: Uri, page: Int) {
        val current = _state.value
        if (current.uri != uri || current.page == page) return
        _state.update { it.copy(page = page) }
        viewModelScope.launch { dao.setLastPage(uri.toString(), page) }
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
}
