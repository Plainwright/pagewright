package app.plainwright.page

import android.app.Application
import app.plainwright.page.data.PageDatabase
import app.plainwright.page.data.PdfFiles
import app.plainwright.page.data.Thumbnails
import app.plainwright.page.make.MakeViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

/**
 * Holds the one database the whole app shares. Nothing happens at start-up: the PDF library runs a helper
 * in a separate, locked-down process that starts this class too, and it must stay cheap there.
 */
class PageWrightApp : Application() {
    val database: PageDatabase by lazy { PageDatabase.create(this) }
    val files: PdfFiles by lazy { PdfFiles(this) }
    val thumbnails: Thumbnails by lazy { Thumbnails(this) }

    /**
     * Deletes the private copies Fill & sign, Organise pages and Make it smaller were working on if Android stopped PageWright in the
     * middle: they can hold a password-protected PDF with its protection off. Done once, when the first window of this
     * run opens, so it can't touch a file that is open now.
     */
    val leftoversDeleted: Unit by lazy {
        listOf("fill", "pages", MakeViewModel.WORK).forEach { File(cacheDir, it).deleteRecursively() }
    }

    /** For saves that must finish even when the screen that started them has just closed. */
    val saves: CoroutineScope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
}
