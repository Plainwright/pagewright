package app.plainwright.page

import android.app.Application
import app.plainwright.page.data.PageDatabase
import app.plainwright.page.data.PdfFiles
import app.plainwright.page.data.Thumbnails
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Holds the one database the whole app shares. Nothing happens at start-up: the PDF library runs a helper
 * in a separate, locked-down process that starts this class too, and it must stay cheap there.
 */
class PageWrightApp : Application() {
    val database: PageDatabase by lazy { PageDatabase.create(this) }
    val files: PdfFiles by lazy { PdfFiles(this) }
    val thumbnails: Thumbnails by lazy { Thumbnails(this) }

    /** For saves that must finish even when the screen that started them has just closed. */
    val saves: CoroutineScope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
}
