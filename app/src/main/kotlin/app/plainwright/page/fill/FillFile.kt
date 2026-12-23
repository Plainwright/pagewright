package app.plainwright.page.fill

import android.content.Context
import com.tom_roush.fontbox.FontBoxFont
import com.tom_roush.fontbox.ttf.TTFParser
import com.tom_roush.fontbox.ttf.TrueTypeFont
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.font.CIDFontMapping
import com.tom_roush.pdfbox.pdmodel.font.FontMapper
import com.tom_roush.pdfbox.pdmodel.font.FontMapping
import com.tom_roush.pdfbox.pdmodel.font.FontMappers
import com.tom_roush.pdfbox.pdmodel.font.PDCIDSystemInfo
import com.tom_roush.pdfbox.pdmodel.font.PDFontDescriptor
import java.io.File
import java.io.InputStream

/** Getting the PDF library ready. It runs only when Fill & sign opens, never at start-up. */
object PdfBoxSetup {
    /** The font that comes with the library, for letters the standard PDF font can't show (Greek, Cyrillic, …). */
    const val UNICODE_FONT = "com/tom_roush/pdfbox/resources/ttf/LiberationSans-Regular.ttf"

    @Volatile
    private var ready = false

    fun init(context: Context) {
        if (ready) return
        synchronized(this) {
            if (ready) return
            PDFBoxResourceLoader.init(context.applicationContext)
            FontMappers.set(BundledFontMapper())
            ready = true
        }
    }

    fun unicodeFont(): InputStream = PDFBoxResourceLoader.getStream(UNICODE_FONT)
}

/**
 * Answers the library's "which font on this phone looks like this one?" with the one font it ships. By default it
 * reads every font on the phone first, which takes seconds, and Fill & sign never needs it: pages are drawn by
 * Android, and standard PDF fonts are measured from the library's own tables.
 */
class BundledFontMapper : FontMapper {
    private val font: TrueTypeFont by lazy { PDFBoxResourceLoader.getStream(PdfBoxSetup.UNICODE_FONT).use { TTFParser().parse(it) } }

    override fun getTrueTypeFont(baseFont: String?, fontDescriptor: PDFontDescriptor?): FontMapping<TrueTypeFont> =
        FontMapping(font, true)

    override fun getFontBoxFont(baseFont: String?, fontDescriptor: PDFontDescriptor?): FontMapping<FontBoxFont> =
        FontMapping(font, true)

    override fun getCIDFont(baseFont: String?, fontDescriptor: PDFontDescriptor?, cidSystemInfo: PDCIDSystemInfo?): CIDFontMapping =
        CIDFontMapping(null, font, true)
}

/** What opening a PDF for Fill & sign found. */
sealed interface Opened {
    data class Ready(val content: FormContent) : Opened

    /** Still protected: [PdfLock] takes the protection off first. */
    data object Locked : Opened

    /** Not a PDF, or too damaged to change. */
    data object Unreadable : Opened
}

/** What getting the filled-in PDF ready found. */
sealed interface Built {
    /** [file] is the complete, checked PDF. */
    data class Ready(val file: File) : Built

    /** Something couldn't be written; nothing was made. */
    data class Problems(val problems: List<FillProblem>) : Built

    /** The library failed, or the result didn't read back as the same PDF. */
    data object Failed : Built
}

/** Opening a PDF for Fill & sign, and writing the filled-in version, from files in PageWright's own folders. */
object FillFile {
    /** Big files are kept partly on disk while being worked on, so a long PDF can't use up the app's memory. */
    private fun memory() = MemoryUsageSetting.setupMixed(32L * 1024 * 1024)

    /** [file] as it is, for looking things up in it. The caller closes it. */
    fun load(file: File): PDDocument = PDDocument.load(file, memory())

    fun open(file: File): Opened = try {
        PDDocument.load(file, memory()).use { doc ->
            // Only a file PdfLock has unlocked, and whose protection will be put back, is worked on.
            if (doc.isEncrypted) Opened.Locked else Opened.Ready(PdfForms.read(doc))
        }
    } catch (_: InvalidPasswordException) {
        Opened.Locked
    } catch (_: LinkageError) {
        // Files locked with certificates need a library PageWright doesn't ship.
        Opened.Locked
    } catch (_: Exception) {
        Opened.Unreadable
    } catch (_: OutOfMemoryError) {
        Opened.Unreadable
    }

    /**
     * Writes [values] and [placed] into a fresh copy of [original] at [out], then reads [out] back to check it is a
     * PDF with the same pages. [original] itself is only read.
     *
     * With [flatten], the filled-in fields become part of the page: every PDF app shows the answers, including
     * Android's own PDF viewer before Android 15, which draws no form fields at all; the fields can't be changed
     * afterwards. If flattening fails, the fields are kept as they are rather than not saving at all.
     */
    fun build(
        original: File,
        out: File,
        content: FormContent,
        values: Map<Int, FieldValue>,
        placed: List<Placed>,
        unicodeFont: () -> InputStream,
        flatten: Boolean = false,
        flattenWith: (PDDocument) -> Unit = PdfForms::flatten,
    ): Built = try {
        out.delete()
        fun write(flat: Boolean) = PDDocument.load(original, memory()).use { doc ->
            PdfForms.write(doc, content.fields, values, placed, unicodeFont).also {
                if (it.isEmpty()) {
                    if (flat) flattenWith(doc)
                    doc.save(out)
                }
            }
        }
        val problems = if (!flatten) {
            write(flat = false)
        } else {
            try {
                write(flat = true)
            } catch (_: Exception) {
                out.delete()
                write(flat = false)
            }
        }
        when {
            problems.isNotEmpty() -> Built.Problems(problems)
            !out.isFile -> Built.Failed
            PDDocument.load(out, memory()).use { it.numberOfPages } != content.pages.size -> Built.Failed
            else -> Built.Ready(out)
        }
    } catch (_: Exception) {
        out.delete()
        Built.Failed
    } catch (_: OutOfMemoryError) {
        out.delete()
        Built.Failed
    }
}
