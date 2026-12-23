package app.plainwright.page.make

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.plainwright.page.PageWrightApp
import app.plainwright.page.fill.LockedUse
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
enum class MakeProblem { UNREACHABLE, UNREADABLE, LOCKED, ALREADY_SMALL, NO_PHOTOS, CANT_PRINT }

/** A PDF PageWright made, waiting to be saved. [before] is the size of the file it is a smaller copy of, or null. */
data class Made(val file: File, val name: String, val size: Long, val before: Long? = null, val leftOut: Int = 0)

data class ToPrint(val file: File, val name: String, val pages: Int)

/** @property done and [total] how many photos are in, while photos are made into a PDF. */
data class MakeState(
    val busy: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val made: Made? = null,
    val print: ToPrint? = null,
    val problem: MakeProblem? = null,
)

/** Photos into a PDF, a smaller copy of a PDF, and printing one. Files are only read; what is made is a new PDF. */
class MakeViewModel(app: Application) : AndroidViewModel(app) {
    private val pw = app as PageWrightApp

    private val _state = MutableStateFlow(MakeState())
    val state: StateFlow<MakeState> = _state.asStateFlow()

    private var job: Job? = null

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

    fun shrink(uri: Uri, name: String, level: ShrinkLevel) = work { out ->
        val copy = privateCopy(uri) ?: return@work problem(MakeProblem.UNREACHABLE)
        val before = copy.length()
        val lock = when (val unlocked = PdfLock.unlock(copy, LockedUse.REUSE)) {
            is Unlocked.Open -> unlocked.lock
            is Unlocked.NeedsPassword, Unlocked.Unsupported -> return@work problem(MakeProblem.LOCKED)
            Unlocked.Unreadable -> return@work problem(MakeProblem.UNREADABLE)
        }
        val plain = File(copy.parentFile, "smaller.pdf")
        Shrink.shrink(copy, plain, level, Pictures.recoder) ?: return@work problem(MakeProblem.UNREADABLE)
        val ok = if (lock == null) plain.copyTo(out, overwrite = true).exists() else PdfLock.protect(plain, out, lock)
        when {
            !ok -> problem(MakeProblem.UNREADABLE)
            !Shrink.worthIt(before, out.length()) -> problem(MakeProblem.ALREADY_SMALL)
            else -> made(Made(out, Shrink.copyName(name), out.length(), before))
        }
    }

    fun print(uri: Uri, name: String) = work { out ->
        val copy = privateCopy(uri) ?: return@work problem(MakeProblem.UNREACHABLE)
        copy.copyTo(out, overwrite = true)
        val pages = PrintPdf.pages(out)
        if (pages == null) problem(MakeProblem.CANT_PRINT) else _state.update { if (it.busy) MakeState(print = ToPrint(out, name, pages)) else it }
    }

    fun cancel() {
        job?.cancel()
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
    }
}
