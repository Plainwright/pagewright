package app.plainwright.page.make

import app.plainwright.page.fill.TestPdfs
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.color.PDDeviceGray
import com.tom_roush.pdfbox.pdmodel.graphics.color.PDDeviceRGB
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import kotlin.random.Random

class MakeTest {
    @get:Rule
    val dir = TemporaryFolder()

    @Before
    fun setUp() = TestPdfs.init()

    private fun bytes(size: Int, seed: Int = 1) = Random(seed).nextBytes(size)

    private fun images(file: File): List<PDImageXObject> = PDDocument.load(file).use { doc ->
        doc.pages.flatMap { page -> page.resources.xObjectNames.mapNotNull { page.resources.getXObject(it) as? PDImageXObject } }
    }

    @Test
    fun photosFitTheirPaperAndTurnIt() {
        val tall = PhotoPdf.place(3000, 4000, Paper.A4)
        assertTrue(tall.pageHeight > tall.pageWidth)
        val wide = PhotoPdf.place(4000, 3000, Paper.A4)
        assertTrue(wide.pageWidth > wide.pageHeight)
        for (p in listOf(tall, wide, PhotoPdf.place(100, 5000, Paper.LETTER), PhotoPdf.place(1, 1, Paper.A4))) {
            assertTrue(p.x >= 17.9f && p.y >= 17.9f)
            assertTrue(p.x + p.width <= p.pageWidth - 17.9f && p.y + p.height <= p.pageHeight - 17.9f)
            // In the middle.
            assertEquals(p.pageWidth, 2 * p.x + p.width, 0.01f)
        }
        assertEquals(4f / 3f, wide.width / wide.height, 0.001f)
        val same = PhotoPdf.place(1600, 900, Paper.PHOTO)
        assertEquals(1600f / 900f, same.pageWidth / same.pageHeight, 0.001f)
        assertEquals(same.pageWidth, same.width, 0f)
    }

    @Test
    fun photosBecomePagesInOrderWithTheirBytesUntouched() {
        val out = File(dir.root, "photos.pdf")
        val first = bytes(5_000, 1)
        val second = bytes(7_000, 2)
        val pages = PhotoPdf.build(sequenceOf(Jpeg(first, 400, 300), null, Jpeg(second, 300, 400)), Paper.A4, out)
        assertEquals(2, pages)
        PDDocument.load(out).use { doc ->
            assertEquals(2, doc.numberOfPages)
            val stored = doc.pages.map { page ->
                (page.resources.getXObject(page.resources.xObjectNames.single()) as PDImageXObject).cosObject.createRawInputStream().readBytes()
            }
            assertArrayEquals(first, stored[0])
            assertArrayEquals(second, stored[1])
            assertTrue(doc.getPage(0).mediaBox.width > doc.getPage(0).mediaBox.height)
        }
        assertEquals(0, PhotoPdf.build(sequenceOf(null), Paper.A4, File(dir.root, "none.pdf")))
    }

    /** An A4 page twice over with the same big picture, and a small one, a stencil-like one and some text. */
    private fun brochure(): File {
        val file = File(dir.root, "brochure.pdf")
        PDDocument().use { doc ->
            val big = PDImageXObject(doc, ByteArrayInputStream(bytes(200_000)), COSName.DCT_DECODE, 4000, 3000, 8, PDDeviceRGB.INSTANCE)
            val icon = PDImageXObject(doc, ByteArrayInputStream(bytes(2_000)), COSName.DCT_DECODE, 64, 64, 8, PDDeviceRGB.INSTANCE)
            val fax = PDImageXObject(doc, ByteArrayInputStream(bytes(50_000)), COSName.CCITTFAX_DECODE, 2480, 3508, 1, PDDeviceGray.INSTANCE)
            repeat(2) {
                val page = PDPage(PDRectangle.A4)
                doc.addPage(page)
                PDPageContentStream(doc, page).use {
                    it.drawImage(big, 0f, 0f, 500f, 375f)
                    it.drawImage(icon, 0f, 0f, 10f, 10f)
                    it.drawImage(fax, 0f, 0f, 100f, 100f)
                }
            }
            doc.save(file)
        }
        return file
    }

    @Test
    fun onlyBigPicturesShrinkAndEachOnce() {
        val file = brochure()
        val asked = mutableListOf<Pair<Int, Int>>()
        val out = File(dir.root, "small.pdf")
        val changed = Shrink.shrink(file, out, ShrinkLevel.GOOD) { image, maxSide, quality ->
            asked += image.width to maxSide
            assertEquals(75, quality)
            Jpeg(bytes(30_000, 9), 1754, 1315)
        }
        assertEquals(1, changed)
        // A4 is 842 points long: 1754 dots at 150 an inch.
        assertEquals(listOf(4000 to 1753), asked.map { it.first to minOf(it.second, 1753) })
        assertTrue(out.length() < file.length() - 150_000)
        val big = images(out).first { it.width == 1754 }
        assertEquals(1315, big.height)
        assertEquals(setOf(1754, 64, 2480), images(out).map { it.width }.toSet())
        assertTrue(Shrink.worthIt(file.length(), out.length()))
    }

    @Test
    fun aPictureThatWouldntGetSmallerStays() {
        val file = brochure()
        val out = File(dir.root, "small.pdf")
        assertEquals(0, Shrink.shrink(file, out, ShrinkLevel.SMALLEST) { _, _, _ -> Jpeg(bytes(195_000, 9), 10, 10) })
        assertEquals(0, Shrink.shrink(file, out, ShrinkLevel.SMALLEST) { _, _, _ -> null })
        assertEquals(0, Shrink.shrink(file, out, ShrinkLevel.SMALLEST) { _, _, _ -> throw OutOfMemoryError() })
        assertTrue(images(out).any { it.width == 4000 })
        assertFalse(Shrink.worthIt(file.length(), out.length()))
    }

    @Test
    fun aFileThatIsntAPdfGivesNothing() {
        val file = File(dir.root, "not.pdf").apply { writeText("hello") }
        val out = File(dir.root, "small.pdf")
        assertNull(Shrink.shrink(file, out, ShrinkLevel.GOOD) { _, _, _ -> null })
        assertFalse(out.exists())
    }

    @Test
    fun copiesSayTheyAreSmaller() {
        assertEquals("Report (smaller).pdf", Shrink.copyName("Report.PDF"))
        assertEquals("Document (smaller).pdf", Shrink.copyName(" "))
    }

    @Test
    fun copiesAndPicturesHaveNamesThatSayWhatTheyAre() {
        assertEquals("Report (locked).pdf", MakeViewModel.copyName("Report.PDF", "locked"))
        assertEquals("Document (unlocked).pdf", MakeViewModel.copyName(" .pdf", "unlocked"))
        assertEquals("Report page 3.jpg", PagePictures.pictureName("Report.pdf", 2, 9))
        // As many digits as the last page has, so a gallery sorted by name shows them in order.
        assertEquals("Report page 003.jpg", PagePictures.pictureName("Report", 2, 120))
    }
}
