package app.plainwright.page.make

import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSStream
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import java.io.File
import java.util.IdentityHashMap

/** How small to make a PDF: how many dots an inch its pictures keep, and how good their JPEG is, out of 100. */
enum class ShrinkLevel(val dpi: Int, val quality: Int) {
    /** Looks the same on a screen and prints well. */
    GOOD(150, 75),

    /** For email and forms with a size limit: text in scans stays readable, photos get softer. */
    SMALLEST(96, 55),
}

/**
 * Makes a PDF smaller by making its pictures smaller, which is nearly all of a scan's or a brochure's size. The text, the
 * drawings, links, forms and page order stay as they are. Works on PageWright's private copy; the file itself is only read.
 */
object Shrink {
    /** Makes [image] a JPEG whose longer side is at most [maxSide], or null to leave it as it is. */
    fun interface Recoder {
        fun recode(image: PDImageXObject, maxSide: Int, quality: Int): Jpeg?
    }

    /** Pictures smaller than this, such as icons and logos, save next to nothing. */
    private const val MIN_BYTES = 12_000L

    /** Writes a smaller [file] to [out] and checks it has the same pages. Returns how many pictures changed, or null if it failed. */
    fun shrink(file: File, out: File, level: ShrinkLevel, recoder: Recoder): Int? {
        out.delete()
        val changed = try {
            val (pages, count) = PDDocument.load(file, PhotoPdf.memory()).use { doc ->
                if (doc.isEncrypted) return null
                val count = pictures(doc).count { (image, side) -> replace(image, (side / 72f * level.dpi).toInt(), level.quality, recoder) }
                doc.save(out)
                doc.numberOfPages to count
            }
            count.takeIf { PDDocument.load(out, PhotoPdf.memory()).use { it.numberOfPages } == pages }
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: StackOverflowError) {
            null
        }
        if (changed == null) out.delete()
        return changed
    }

    /** Every picture on the pages, once, with the longest side of the biggest page it is on: it can't show bigger than that. */
    private fun pictures(doc: PDDocument): List<Pair<PDImageXObject, Float>> {
        val found = IdentityHashMap<COSBase, Pair<PDImageXObject, Float>>()
        fun look(resources: PDResources?, side: Float, seen: IdentityHashMap<COSBase, Boolean>) {
            if (resources == null || seen.put(resources.cosObject, true) != null) return
            for (name in resources.xObjectNames) {
                val thing = try {
                    resources.getXObject(name)
                } catch (_: Exception) {
                    // A broken picture stays as it is.
                    null
                }
                when (thing) {
                    is PDImageXObject -> {
                        val known = found[thing.cosObject]
                        if (known == null || known.second < side) found[thing.cosObject] = (known?.first ?: thing) to side
                    }
                    is PDFormXObject -> look(thing.resources, side, seen)
                }
            }
        }
        for (page in doc.pages) {
            val box = page.cropBox
            look(page.resources, maxOf(box.width, box.height).coerceIn(72f, 3_000f), IdentityHashMap())
        }
        return found.values.toList()
    }

    private fun replace(image: PDImageXObject, maxSide: Int, quality: Int, recoder: Recoder): Boolean {
        val stream: COSStream = image.cosObject
        val before = stream.length
        // Black-and-white scans are already smaller than any JPEG; masks and colour tricks would be spoiled by one.
        if (before < MIN_BYTES || image.isStencil || image.bitsPerComponent == 1) return false
        if (stream.getDictionaryObject(COSName.MASK) != null || stream.containsKey(COSName.DECODE)) return false
        if ((stream.getDictionaryObject(COSName.SMASK) as? COSStream)?.containsKey(COSName.getPDFName("Matte")) == true) return false
        val jpeg = try {
            recoder.recode(image, maxSide, quality)
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        } ?: return false
        if (jpeg.bytes.size >= before * 0.9) return false
        stream.createRawOutputStream().use { it.write(jpeg.bytes) }
        stream.setItem(COSName.FILTER, COSName.DCT_DECODE)
        stream.removeItem(COSName.DECODE_PARMS)
        stream.setInt(COSName.WIDTH, jpeg.width)
        stream.setInt(COSName.HEIGHT, jpeg.height)
        stream.setInt(COSName.BITS_PER_COMPONENT, 8)
        stream.setItem(COSName.COLORSPACE, COSName.DEVICERGB)
        return true
    }

    /** Whether a file [after] bytes long is enough smaller than [before] to be worth saving. */
    fun worthIt(before: Long, after: Long): Boolean = after < before * 0.95

    /** "Report (smaller).pdf" */
    fun copyName(name: String): String {
        val base = name.trim().let { if (it.endsWith(".pdf", ignoreCase = true)) it.dropLast(4) else it }.trim().ifEmpty { "Document" }
        return "$base (smaller).pdf"
    }
}
