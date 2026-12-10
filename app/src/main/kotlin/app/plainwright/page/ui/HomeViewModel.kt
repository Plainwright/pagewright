package app.plainwright.page.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.plainwright.page.PageWrightApp
import app.plainwright.page.data.RecentFile
import app.plainwright.page.model.Recents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Recent files, and opening a file. */
class HomeViewModel(app: Application) : AndroidViewModel(app) {
    private val pw = app as PageWrightApp
    private val dao = pw.database.recentFiles()
    private val files = pw.files

    /** Null until the list has loaded, so the empty state doesn't flash. */
    val recents: StateFlow<List<RecentFile>?> =
        dao.observeAll().map(Recents::arrange).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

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
