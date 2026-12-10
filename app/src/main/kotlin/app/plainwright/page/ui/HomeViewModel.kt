package app.plainwright.page.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.plainwright.page.PageWrightApp
import app.plainwright.page.data.RecentFile
import app.plainwright.page.model.Recents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The two tabs on Home. */
enum class HomeTab { RECENT, STARRED }

/** What Home shows: [files] after the tab and search, and [total], the number of recent files before them. */
data class HomeList(val files: List<RecentFile>, val total: Int, val starredTotal: Int)

/** Recent files, and opening a file. */
class HomeViewModel(app: Application) : AndroidViewModel(app) {
    private val pw = app as PageWrightApp
    private val dao = pw.database.recentFiles()
    private val files = pw.files

    private val _tab = MutableStateFlow(HomeTab.RECENT)
    val tab: StateFlow<HomeTab> = _tab.asStateFlow()
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    /** Null until the list has loaded, so the empty state doesn't flash. */
    val list: StateFlow<HomeList?> =
        combine(dao.observeAll(), _tab, _query) { all, tab, query ->
            HomeList(
                files = Recents.visible(all, starredOnly = tab == HomeTab.STARRED, query = query),
                total = all.size,
                starredTotal = all.count { it.starred },
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val thumbnails get() = pw.thumbnails

    fun setTab(value: HomeTab) {
        _tab.value = value
    }

    fun setQuery(value: String) {
        _query.value = value
    }

    fun setStarred(file: RecentFile, starred: Boolean) {
        viewModelScope.launch { dao.setStarred(file.uri, starred) }
    }

    /**
     * Records a file that just came from the file picker or "Open with", then calls [then] to show it.
     * [keepAccess] asks Android to let PageWright open it again later from Recent files.
     */
    fun open(uri: Uri, keepAccess: Boolean, then: (Uri) -> Unit) {
        viewModelScope.launch {
            val details = withContext(Dispatchers.IO) {
                if (keepAccess) files.keepAccess(uri)
                files.details(uri)
            }
            val key = uri.toString()
            dao.upsert(Recents.opened(dao.get(key), key, details.name, details.size, System.currentTimeMillis()))
            val overflow = Recents.overflow(dao.all())
            if (overflow.isNotEmpty()) {
                dao.delete(overflow.map { it.uri })
                withContext(Dispatchers.IO) { overflow.forEach { files.releaseAccess(Uri.parse(it.uri)) } }
            }
            then(uri)
        }
    }

    /** Opens a file from Recent files, or calls [missing] if it was moved, deleted or PageWright lost access. */
    fun reopen(file: RecentFile, then: (Uri) -> Unit, missing: (RecentFile) -> Unit) {
        viewModelScope.launch {
            val uri = Uri.parse(file.uri)
            if (withContext(Dispatchers.IO) { files.canRead(uri) }) open(uri, keepAccess = false, then) else missing(file)
        }
    }

    /** Takes a file off the list. The file itself is never touched. */
    fun remove(file: RecentFile) {
        viewModelScope.launch { dao.delete(listOf(file.uri)) }
    }

    /** Undo for [remove]. */
    fun restore(file: RecentFile) {
        viewModelScope.launch { dao.upsert(file) }
    }

    /** After a removal is final, gives back PageWright's long-term access to the file. */
    fun forget(file: RecentFile) {
        viewModelScope.launch {
            if (dao.get(file.uri) == null) withContext(Dispatchers.IO) { files.releaseAccess(Uri.parse(file.uri)) }
        }
    }
}
