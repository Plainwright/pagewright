package app.plainwright.page.make

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.plainwright.page.PageWrightApp
import app.plainwright.page.fill.Lock
import app.plainwright.page.fill.LockedUse
import app.plainwright.page.fill.PasswordAsk
import app.plainwright.page.fill.PdfBoxSetup
import app.plainwright.page.fill.PdfLock
import app.plainwright.page.fill.Unlocked
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.time.LocalDate

/** Why something couldn't be made. */
enum class MakeProblem { UNREACHABLE, UNREADABLE, LOCKED, ALREADY_SMALL, NO_PHOTOS, CANT_PRINT, NO_PICTURES }

/** A PDF PageWright made, waiting to be saved. [before] is the size of the file it is a smaller copy of, or null. */
data class Made(val file: File, val name: String, val size: Long, val before: Long? = null, val leftOut: Int = 0)

data class ToPrint(val file: File, val name: String, val pages: Int)

/** What a password is wanted for: [ask] says which one, of the file called [name]. */
data class PasswordWanted(val name: String, val ask: PasswordAsk)

/**
 * @property done and [total] how many photos or pages are in, while photos are made into a PDF or pages into pictures.
 * @property password a protected file waits for its password before the work goes on.
 * @property newPassword the name of an unprotected file that waits for the password to lock it with.
 * @property pictures how many pictures were just saved.
 */
data class MakeState(
    val busy: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val made: Made? = null,
    val print: ToPrint? = null,
    val problem: MakeProblem? = null,
    val password: PasswordWanted? = null,
    val newPassword: String? = null,
    val pictures: Int? = null,
)

/**
 * Photos into a PDF, a smaller copy of a PDF, a copy with or without a password, pages as pictures, and printing. Files are only
 * read; what is made is new.
 */
class MakeViewModel(app: Application) : AndroidViewModel(app) {
    private val pw = app as PageWrightApp

    private val _state = MutableStateFlow(MakeState())
    val state: StateFlow<MakeState> = _state.asStateFlow()

    private var job: Job? = null

    /** Goes on with what was asked, now with the password typed. In memory only, like the password. */
    private var goOn: ((password: String) -> Unit)? = null

    /** Locks the file waiting in [MakeState.newPassword]. */
    private var lockWith: ((password: String) -> Unit)? = null

    fun photos(uris: List<Uri>, paper: Paper) = work(total = uris.size) { out ->
        var read = 0
        val pages = PhotoPdf.build(
            uris.asSequence().map { uri ->
                if (job?.isActive == false) throw CancellationException()
                Pictures.photo(pw.contentResolver, uri, PhotoPdf.MAX_SIDE, PhotoPdf.QUALITY).also {
                    read++
                    _state.update { s -> if (s.busy) s.copy(done = read) else s }
                }
            },
            paper,
            out,
        )
        if (pages == 0) problem(MakeProblem.NO_PHOTOS) else made(Made(out, "Photos ${LocalDate.now()}.pdf", out.length(), leftOut = uris.size - pages))
    }

    fun shrink(uri: Uri, name: String, level: ShrinkLevel) = shrink(uri, name, level, null, null)

    private fun shrink(uri: Uri, name: String, level: ShrinkLevel, password: String?, opens: String?): Unit = work { out ->
        val (copy, lock) = open(uri, name, LockedUse.REUSE, password, opens) { typed, known -> shrink(uri, name, level, typed, known) } ?: return@work
        val before = copy.length()
        val plain = File(copy.parentFile, "smaller.pdf")
        Shrink.shrink(copy, plain, level, Pictures.recoder) ?: return@work problem(MakeProblem.UNREADABLE)
        val ok = if (lock == null) plain.copyTo(out, overwrite = true).exists() else PdfLock.protect(plain, out, lock)
        when {
            !ok -> problem(MakeProblem.UNREADABLE)
            !Shrink.worthIt(before, out.length()) -> problem(MakeProblem.ALREADY_SMALL)
            else -> made(Made(out, Shrink.copyName(name), out.length(), before))
        }
    }

    fun print(uri: Uri, name: String) = print(uri, name, null, null)

    private fun print(uri: Uri, name: String, password: String?, opens: String?): Unit = work { out ->
        val (copy, _) = open(uri, name, LockedUse.PRINT, password, opens) { typed, known -> print(uri, name, typed, known) } ?: return@work
        // Android prints from a file without protection. It stays in PageWright's cache and goes when printing is done.
        copy.copyTo(out, overwrite = true)
        val pages = PrintPdf.pages(out)
        if (pages == null) problem(MakeProblem.CANT_PRINT) else _state.update { if (it.busy) MakeState(print = ToPrint(out, name, pages)) else it }
    }

    /** Adds a password to an unprotected file, once one is chosen, or takes the protection off a protected one. Both make a copy. */
    fun password(uri: Uri, name: String): Unit = work { out ->
        val copy = privateCopy(uri) ?: return@work problem(MakeProblem.UNREACHABLE)
        when (PdfLock.isLocked(copy)) {
            null -> problem(MakeProblem.UNREADABLE)
            // A file may open by itself and still be protected against changes: then that password is the one asked for.
            true -> takeOff(uri, name, out, null, null)
            false -> {
                lockWith = { chosen -> lock(uri, name, chosen) }
                _state.update { if (it.busy) MakeState(newPassword = name) else it }
            }
        }
    }

    private fun takeOff(uri: Uri, name: String, out: File, password: String?, opens: String?) {
        val (copy, _) = open(uri, name, LockedUse.REUSE, password, opens) { typed, known -> work { takeOff(uri, name, it, typed, known) } } ?: return
        copy.copyTo(out, overwrite = true)
        made(Made(out, copyName(name, "unlocked"), out.length()))
    }

    private fun lock(uri: Uri, name: String, password: String): Unit = work { out ->
        val copy = privateCopy(uri) ?: return@work problem(MakeProblem.UNREACHABLE)
        if (PdfLock.protect(copy, out, PdfLock.withPassword(password))) {
            made(Made(out, copyName(name, "locked"), out.length()))
        } else {
            problem(MakeProblem.UNREADABLE)
        }
    }

    /** Saves [pages] (counted from 0; null for all) as pictures in the phone's Pictures folder, under PageWright. */
    fun pictures(uri: Uri, name: String, pages: List<Int>?) = pictures(uri, name, pages, null, null)

    private fun pictures(uri: Uri, name: String, pages: List<Int>?, password: String?, opens: String?): Unit = work(total = pages?.size ?: 1) {
        val (copy, _) = open(uri, name, LockedUse.REUSE, password, opens) { typed, known -> pictures(uri, name, pages, typed, known) } ?: return@work
        val saved = PagePictures.save(pw.contentResolver, copy, name, pages) { done, total ->
            if (job?.isActive == false) throw CancellationException()
            _state.update { if (it.busy) it.copy(done = done, total = total) else it }
        }
        if (saved == null) problem(MakeProblem.NO_PICTURES) else _state.update { if (it.busy) MakeState(pictures = saved) else it }
    }

    /** The password for the file that waits for one. */
    fun unlock(password: String) {
        val next = goOn ?: return
        goOn = null
        _state.value = MakeState()
        next(password)
    }

    /** The password to lock the waiting file with. */
    fun setPassword(password: String) {
        val next = lockWith ?: return
        lockWith = null
        _state.value = MakeState()
        next(password)
    }

    /**
     * PageWright's own copy of the file at [uri] with its protection off, and what that was. Null when it can't go on: the reason, or
     * the question for a password, is on its way to the screen, and [again] is called with what is typed.
     */
    private fun open(
        uri: Uri,
        name: String,
        use: LockedUse,
        password: String?,
        opens: String?,
        again: (password: String, opens: String?) -> Unit,
    ): Pair<File, Lock?>? {
        val copy = privateCopy(uri) ?: return null.also { problem(MakeProblem.UNREACHABLE) }
        when (val unlocked = PdfLock.unlock(copy, use, password, opens)) {
            is Unlocked.Open -> return copy to unlocked.lock
            is Unlocked.NeedsPassword -> {
                goOn = { typed -> again(typed, unlocked.ask.opens) }
                _state.update { if (it.busy) MakeState(password = PasswordWanted(name, unlocked.ask)) else it }
            }
            Unlocked.Unsupported -> problem(MakeProblem.LOCKED)
            Unlocked.Unreadable -> problem(MakeProblem.UNREADABLE)
        }
        return null
    }

    fun cancel() {
        job?.cancel()
        goOn = null
        lockWith = null
        _state.value = MakeState()
    }

    /** What was made, or the problem, has been dealt with. */
    fun handled() {
        _state.value = MakeState()
    }

    /** Once cancelled, the state is no longer this job's to change. */
    private fun problem(problem: MakeProblem) = _state.update { if (it.busy) MakeState(problem = problem) else it }

    private fun made(made: Made) = _state.update { if (it.busy) MakeState(made = made) else it }

    /**
     * Runs [make] off the main thread with a file to write to. It lies outside the folder for working copies, which is emptied
     * after, so it can still be saved if Android stops PageWright while the Save screen is open.
     */
    private fun work(total: Int = 0, make: suspend (File) -> Unit) {
        if (_state.value.busy) return
        _state.value = MakeState(busy = true, total = total)
        job = viewModelScope.launch {
            withContext(Dispatchers.IO) {
                PdfBoxSetup.init(pw)
                val dir = File(pw.cacheDir, "made").apply {
                    deleteRecursively()
                    mkdirs()
                }
                val out = File(dir, "made.pdf")
                try {
                    make(out)
                } catch (_: IOException) {
                    problem(MakeProblem.UNREADABLE)
                } catch (_: OutOfMemoryError) {
                    problem(MakeProblem.UNREADABLE)
                } finally {
                    File(pw.cacheDir, WORK).deleteRecursively()
                }
                ensureActive()
            }
        }
    }

    private fun privateCopy(uri: Uri): File? {
        val file = File(File(pw.cacheDir, WORK).apply { mkdirs() }, "source.pdf")
        return try {
            val input = pw.contentResolver.openInputStream(uri) ?: return null
            input.use { from -> file.outputStream().use { from.copyTo(it) } }
            file
        } catch (_: SecurityException) {
            null
        } catch (_: IOException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    companion object {
        /** The folder for working copies, which can hold a protected PDF with its protection off. */
        const val WORK = "make"

        /** "Report (locked).pdf" */
        fun copyName(name: String, what: String): String {
            val base = name.trim().let { if (it.endsWith(".pdf", ignoreCase = true)) it.dropLast(4) else it }.trim().ifEmpty { "Document" }
            return "$base ($what).pdf"
        }
    }
}
