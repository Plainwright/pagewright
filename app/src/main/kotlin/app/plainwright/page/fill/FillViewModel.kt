package app.plainwright.page.fill

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.plainwright.page.PageWrightApp
import com.tom_roush.pdfbox.pdmodel.PDDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.UUID
import kotlin.concurrent.thread

/** Why a file can't be opened in Fill & sign. */
enum class FillFailure {
    /** Moved, deleted, or PageWright may no longer read it. */
    UNREACHABLE,

    /** Protected in a way that needs more than a password. */
    LOCKED,

    /** Not a PDF, or too damaged to change. */
    UNREADABLE,
}

/**
 * Fill & sign for one file.
 *
 * @property values the fields changed so far, by field id. A field set back to how it was drops out.
 * @property placed text, ticks and signatures added to pages.
 * @property canWrite PageWright may save into the file where it is; otherwise only a copy can be saved.
 * @property ask the file is protected, and waits for its password.
 * @property locked the file is protected: the changes go into a copy with the same protection.
 * @property signature the signature saved on this phone, if any.
 */
data class FillState(
    val uri: Uri? = null,
    val name: String = "",
    val loading: Boolean = true,
    val failure: FillFailure? = null,
    val pages: List<PageGeometry> = emptyList(),
    val fields: List<FormField> = emptyList(),
    val values: Map<Int, FieldValue> = emptyMap(),
    val placed: List<Placed> = emptyList(),
    val canWrite: Boolean = false,
    val fieldsUnsupported: Boolean = false,
    val digitallySigned: Boolean = false,
    val ask: PasswordAsk? = null,
    val locked: Boolean = false,
    val signature: Ink? = null,
    /** What was placed can be taken back, one step at a time. */
    val canUndo: Boolean = false,
    val busy: Boolean = false,
) {
    fun valueOf(field: FormField): FieldValue = values[field.id] ?: field.value

    /** Placed text or a note that is still empty doesn't count. */
    private val realPlaced: List<Placed> get() = placed.filter { it !is Written || it.text.isNotBlank() }

    val changed: Boolean get() = values.isNotEmpty() || realPlaced.isNotEmpty()

    /** Only signatures were added: the copy is named "(signed)". */
    val signedOnly: Boolean get() = values.isEmpty() && realPlaced.isNotEmpty() && realPlaced.all { it is PlacedSignature }

    /** Only highlights, drawn lines and notes were added: the copy is named "(marked)". */
    val markedOnly: Boolean
        get() = values.isEmpty() && realPlaced.isNotEmpty() &&
            realPlaced.all { it is PlacedHighlight || it is PlacedDrawing || it is PlacedNote }

    /** Each page's field boxes, for drawing them over the page. */
    val widgetsByPage: Map<Int, List<Pair<FormField, Widget>>> by lazy {
        fields.flatMap { field -> field.widgets.map { field to it } }.groupBy { it.second.page }
    }

    /** The text fields in reading order: page by page, top to bottom, then left to right. */
    val textFieldsInOrder: List<FormField> by lazy {
        fields.filter { it.kind is FieldKind.Text }
            .sortedWith(compareBy({ it.widgets.first().page }, { it.widgets.first().box.top }, { it.widgets.first().box.left }))
    }
}

/** A filled-in PDF that is ready, kept until it has been saved where the person chose. */
sealed interface Prepared {
    data class Ready(val file: File) : Prepared
    data class Problems(val problems: List<FillProblem>) : Prepared
    data object Failed : Prepared
}

class FillViewModel(app: Application) : AndroidViewModel(app) {
    private val pw = app as PageWrightApp
    private val files = pw.files
    private val signatures = Signatures(app)

    private val _state = MutableStateFlow(FillState())
    val state: StateFlow<FillState> = _state.asStateFlow()

    private var session: Session? = null
    private var nextId = 1L

    /** What was on the pages before each thing was added or deleted, for Undo. */
    private val past = ArrayDeque<List<Placed>>()

    /** PageWright's private copy of the file, what it holds, and pictures of its pages. */
    private class Session(
        val uri: Uri,
        val dir: File,
        val original: File,
        val digest: ByteArray,
        val content: FormContent,
        val images: PageImages,
        val lock: Lock?,
    ) {
        /** The file as the PDF library sees it, opened the first time words are looked for. One page at a time. */
        private var doc: PDDocument? = null
        private val words = HashMap<Int, List<WordBox>>()

        @Volatile
        private var closed = false

        @Synchronized
        fun words(index: Int): List<WordBox> = words.getOrPut(index) {
            if (closed) return emptyList()
            try {
                PageWords.find(doc ?: FillFile.load(original).also { doc = it }, index)
            } catch (_: Exception) {
                // No words to follow: the highlighter still marks, in a straight band.
                emptyList()
            } catch (_: LinkageError) {
                emptyList()
            } catch (_: OutOfMemoryError) {
                emptyList()
            } catch (_: StackOverflowError) {
                emptyList()
            }
        }

        /** On a thread of its own: a page may be being read right now, and the screen shouldn't wait for that. */
        private fun closeDoc() {
            closed = true
            thread {
                synchronized(this) {
                    runCatching { doc?.close() }
                    doc = null
                }
            }
        }

        fun close() {
            closeDoc()
            images.close()
            dir.deleteRecursively()
        }
    }

    fun open(uri: Uri) {
        if (_state.value.uri == uri) return
        close()
        _state.value = FillState(uri = uri)
        load(uri)
    }

    /** Tries [password] on the protected file being opened. */
    fun unlock(password: String) {
        val uri = _state.value.uri ?: return
        val ask = _state.value.ask ?: return
        _state.update { it.copy(ask = null) }
        load(uri, password, ask.opens)
    }

    private fun load(uri: Uri, password: String? = null, opens: String? = null) {
        viewModelScope.launch {
            val details = withContext(Dispatchers.IO) { files.details(uri) }
            _state.update { if (it.uri == uri) it.copy(name = details.name) else it }
            val opened = withContext(Dispatchers.IO) { openSession(uri, password, opens) }
            if (_state.value.uri != uri) {
                (opened as? Result.Ready)?.session?.close()
                return@launch
            }
            when (opened) {
                is Result.Failed -> _state.update { it.copy(loading = false, failure = opened.failure) }
                is Result.Locked -> _state.update { it.copy(ask = opened.ask) }
                is Result.Ready -> {
                    session = opened.session
                    val content = opened.session.content
                    val locked = opened.session.lock != null
                    // Saving over a protected file could lose its password for changes, so that one stays as it is.
                    val canWrite = !locked && withContext(Dispatchers.IO) { files.canWrite(uri) }
                    val signature = withContext(Dispatchers.IO) { signatures.load() }
                    _state.update {
                        it.copy(
                            loading = false,
                            pages = content.pages,
                            fields = content.fields,
                            canWrite = canWrite,
                            fieldsUnsupported = content.fieldsUnsupported,
                            digitallySigned = content.digitallySigned,
                            locked = locked,
                            signature = signature,
                        )
                    }
                }
            }
        }
    }

    private sealed interface Result {
        data class Ready(val session: Session) : Result
        data class Failed(val failure: FillFailure) : Result
        data class Locked(val ask: PasswordAsk) : Result
    }

    private fun openSession(uri: Uri, password: String?, opens: String?): Result {
        val root = File(pw.cacheDir, "fill")
        // Only one file is open in Fill & sign at a time: anything left from before is finished with.
        root.deleteRecursively()
        val dir = File(root, UUID.randomUUID().toString())
        val original = File(dir, "original.pdf")
        val digest = try {
            dir.mkdirs()
            val sha = MessageDigest.getInstance("SHA-256")
            val input = pw.contentResolver.openInputStream(uri) ?: return Result.Failed(FillFailure.UNREACHABLE)
            DigestInputStream(input, sha).use { stream -> original.outputStream().use { stream.copyTo(it) } }
            sha.digest()
        } catch (_: SecurityException) {
            dir.deleteRecursively()
            return Result.Failed(FillFailure.UNREACHABLE)
        } catch (_: FileNotFoundException) {
            dir.deleteRecursively()
            return Result.Failed(FillFailure.UNREACHABLE)
        } catch (_: IOException) {
            dir.deleteRecursively()
            return Result.Failed(FillFailure.UNREACHABLE)
        }
        PdfBoxSetup.init(pw)
        val lock = when (val unlocked = PdfLock.unlock(original, LockedUse.CHANGE, password, opens)) {
            is Unlocked.Open -> unlocked.lock
            is Unlocked.NeedsPassword -> return Result.Locked(unlocked.ask).also { dir.deleteRecursively() }
            Unlocked.Unsupported -> return Result.Failed(FillFailure.LOCKED).also { dir.deleteRecursively() }
            Unlocked.Unreadable -> return Result.Failed(FillFailure.UNREADABLE).also { dir.deleteRecursively() }
        }
        return when (val opened = FillFile.open(original)) {
            Opened.Locked -> Result.Failed(FillFailure.LOCKED).also { dir.deleteRecursively() }
            Opened.Unreadable -> Result.Failed(FillFailure.UNREADABLE).also { dir.deleteRecursively() }
            is Opened.Ready -> try {
                Result.Ready(Session(uri, dir, original, digest, opened.content, PageImages(original, opened.content.pages), lock))
            } catch (_: Exception) {
                // Android's own PDF code can't draw it.
                dir.deleteRecursively()
                Result.Failed(FillFailure.UNREADABLE)
            }
        }
    }

    /** Leaving Fill & sign: changes not saved are dropped, and the private copy is deleted. */
    fun close() {
        session?.close()
        session = null
        past.clear()
        _state.value = FillState()
    }

    override fun onCleared() {
        session?.close()
        session = null
    }

    suspend fun pageImage(index: Int, widthPx: Int): Bitmap? = session?.images?.page(index, widthPx)

    /** Where the words of page [index] are, for the highlighter. */
    suspend fun words(index: Int): List<WordBox> {
        val s = session ?: return emptyList()
        return withContext(Dispatchers.IO) { s.words(index) }
    }

    fun setValue(field: FormField, value: FieldValue) {
        _state.update {
            val values = if (value == field.value) it.values - field.id else it.values + (field.id to value)
            it.copy(values = values)
        }
    }

    /** Puts [make]'s result on a page, with a new id, and returns that id. */
    fun place(make: (id: Long) -> Placed): Long {
        val id = nextId++
        val item = make(id)
        remember()
        _state.update { it.copy(placed = it.placed + item) }
        return id
    }

    fun update(id: Long, change: (Placed) -> Placed) {
        _state.update { state -> state.copy(placed = state.placed.map { if (it.id == id) change(it) else it }) }
    }

    private fun remember() {
        past.addLast(_state.value.placed)
        while (past.size > MAX_UNDO) past.removeFirst()
        _state.update { it.copy(canUndo = true) }
    }

    /** Takes back the last thing added to a page or deleted from it. */
    fun undo() {
        val before = past.removeLastOrNull() ?: return
        _state.update { state ->
            // What is still there keeps its words and place as they are now; only coming and going is taken back.
            val now = state.placed.associateBy { it.id }
            state.copy(placed = before.map { now[it.id] ?: it }, canUndo = past.isNotEmpty())
        }
    }

    /** Drops text or a note that was left empty, as if it had never been placed: there is nothing to undo. */
    fun discard(id: Long) {
        val left = _state.value.placed.filterNot { it.id == id }
        val kept = past.map { step -> step.filterNot { it.id == id } }.dropLastWhile { step -> step.map { it.id } == left.map { it.id } }
        past.clear()
        past.addAll(kept)
        _state.update { it.copy(placed = left, canUndo = past.isNotEmpty()) }
    }

    fun remove(id: Long) {
        remember()
        _state.update { state -> state.copy(placed = state.placed.filterNot { it.id == id }) }
    }

    /** Drops typed text that was left empty. */
    fun dropEmptyText() {
        _state.update { state -> state.copy(placed = state.placed.filterNot { it is Written && it.text.isBlank() }) }
    }

    fun saveSignature(ink: Ink) {
        _state.update { it.copy(signature = ink) }
        viewModelScope.launch(Dispatchers.IO) { signatures.save(ink) }
    }

    fun deleteSignature() {
        _state.update { it.copy(signature = null) }
        viewModelScope.launch(Dispatchers.IO) { signatures.delete() }
    }

    /**
     * Makes the filled-in PDF, ready to save. It goes into PageWright's cache, outside the folder that is deleted when
     * Fill & sign closes, so a copy can still be saved if Android stops PageWright while the Save screen is open.
     * A copy is [flatten]ed (see [FillFile.build]); the file itself keeps its fields, so they can be changed again.
     */
    suspend fun prepare(flatten: Boolean = false): Prepared {
        val s = session ?: return Prepared.Failed
        val state = _state.value
        _state.update { it.copy(busy = true) }
        try {
            return withContext(Dispatchers.IO + NonCancellable) {
                val outDir = File(pw.cacheDir, "filled").apply {
                    deleteRecursively()
                    mkdirs()
                }
                val out = File(outDir, "filled.pdf")
                // Without its protection a file never leaves the folder that is deleted when Fill & sign closes.
                val made = if (s.lock == null) out else File(s.dir, "filled.pdf")
                val placed = state.placed.filter { it !is Written || it.text.isNotBlank() }
                when (val built = FillFile.build(s.original, made, s.content, state.values, placed, PdfBoxSetup::unicodeFont, flatten)) {
                    is Built.Ready -> {
                        val lock = s.lock
                        when {
                            lock == null -> Prepared.Ready(built.file)
                            PdfLock.protect(made, out, lock) -> Prepared.Ready(out)
                            else -> Prepared.Failed
                        }.also { if (lock != null) made.delete() }
                    }
                    is Built.Problems -> Prepared.Problems(built.problems)
                    Built.Failed -> Prepared.Failed
                }
            }
        } finally {
            _state.update { it.copy(busy = false) }
        }
    }

    /** Saves [result] over the file Fill & sign opened, never leaving it damaged. */
    suspend fun replaceOriginal(result: File): SaveOutcome {
        val s = session?.takeIf { it.lock == null } ?: return SaveOutcome.NotSaved
        _state.update { it.copy(busy = true) }
        try {
            return withContext(Dispatchers.IO + NonCancellable) {
                val rescue = File(File(pw.filesDir, "rescue"), safeFileName(_state.value.name))
                SafeSave.replace(files.target(s.uri), result, s.original, s.digest, rescue).also {
                    if (it == SaveOutcome.Saved) result.delete()
                }
            }
        } finally {
            _state.update { it.copy(busy = false) }
        }
    }

    private companion object {
        const val MAX_UNDO = 200
    }

    private fun safeFileName(name: String): String =
        name.map { if (it.isLetterOrDigit() || it in " ._-()") it else '_' }.joinToString("").ifBlank { "original.pdf" }
}

/**
 * Copies a finished PDF into a new file made with Android's Save screen, checks it, and deletes it again if the copy
 * isn't complete. Runs outside any screen, so leaving can't stop it half-way.
 */
suspend fun saveFilledCopy(app: PageWrightApp, result: File, target: Uri): Boolean = withContext(Dispatchers.IO + NonCancellable) {
    val saved = result.isFile && SafeSave.copy(app.files.target(target), result)
    if (saved) result.delete() else app.files.deleteMade(target)
    saved
}
