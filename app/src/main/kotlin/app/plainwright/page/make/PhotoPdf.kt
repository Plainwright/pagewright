package app.plainwright.page.make

import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.color.PDDeviceRGB
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import java.io.ByteArrayInputStream
import java.io.File

/** A picture as JPEG bytes, in colour, the right way up. */
class Jpeg(val bytes: ByteArray, val width: Int, val height: Int)

/** The pages photos go on, in points of 1/72 inch. [PHOTO] makes each page the shape of its photo. */
enum class Paper(val width: Float, val height: Float) { A4(595.28f, 841.89f), LETTER(612f, 792f), PHOTO(0f, 0f) }

/** Where a photo sits on its page, in points from the bottom left. */
data class PhotoPlace(val pageWidth: Float, val pageHeight: Float, val x: Float, val y: Float, val width: Float, val height: Float)

/** Makes one PDF of photos, a page each, in the order given. */
object PhotoPdf {
    /** Longer sides than this are made smaller first: it is 300 dots an inch on A4, as sharp as a printer needs. */
    const val MAX_SIDE = 3500
    const val QUALITY = 85

    private const val MARGIN = 18f
    private const val PHOTO_SIDE = 842f

    /** Fits a photo of [width] by [height] on [paper]: as big as it goes inside a small margin, the paper turned to suit it. */
    fun place(width: Int, height: Int, paper: Paper): PhotoPlace {
        val w = width.coerceAtLeast(1).toFloat()
        val h = height.coerceAtLeast(1).toFloat()
        if (paper == Paper.PHOTO) {
            // A PDF page can't be thinner than 3 points; nor would anyone see such a photo.
            val scale = PHOTO_SIDE / maxOf(w, h)
            val pw = (w * scale).coerceAtLeast(3f)
            val ph = (h * scale).coerceAtLeast(3f)
            return PhotoPlace(pw, ph, 0f, 0f, pw, ph)
        }
        val lying = w > h
        val pw = if (lying) paper.height else paper.width
        val ph = if (lying) paper.width else paper.height
        val scale = minOf((pw - 2 * MARGIN) / w, (ph - 2 * MARGIN) / h)
        return PhotoPlace(pw, ph, (pw - w * scale) / 2, (ph - h * scale) / 2, w * scale, h * scale)
    }

    /** Writes [photos] to [out]; null ones, which couldn't be read, are left out. Returns how many pages it has. */
    fun build(photos: Sequence<Jpeg?>, paper: Paper, out: File): Int = PDDocument(memory()).use { doc ->
        for (photo in photos) {
            if (photo == null) continue
            val at = place(photo.width, photo.height, paper)
            val page = PDPage(PDRectangle(at.pageWidth, at.pageHeight))
            doc.addPage(page)
            // The JPEG goes in as it is, so nothing is lost and little memory is needed.
            val image = PDImageXObject(
                doc, ByteArrayInputStream(photo.bytes), COSName.DCT_DECODE, photo.width, photo.height, 8, PDDeviceRGB.INSTANCE,
            )
            PDPageContentStream(doc, page).use { it.drawImage(image, at.x, at.y, at.width, at.height) }
        }
        val pages = doc.numberOfPages
        if (pages > 0) doc.save(out)
        pages
    }

    internal fun memory() = MemoryUsageSetting.setupMixed(32L * 1024 * 1024)
}
