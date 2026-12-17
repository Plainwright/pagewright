package app.plainwright.page.pages

import app.plainwright.page.fill.FillFile
import app.plainwright.page.fill.Opened
import app.plainwright.page.fill.TestPdfs
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageDestination
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageFitDestination
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import com.tom_roush.pdfbox.text.PDFTextStripper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Organise pages with the real PDF library: reordering, turning, deleting, extracting and merging pages. */
class PageToolsTest {
    @get:Rule val temp = TemporaryFolder()

    private lateinit var out: File

    @Before fun setUp() {
        TestPdfs.init()
        out = File(temp.root, "out.pdf")
    }

    /** A PDF whose pages say [words], one word per page, in large letters. */
    private fun pdf(name: String, vararg words: String, prepare: (PDDocument) -> Unit = {}): File {
        val file = File(temp.root, name)
        PDDocument().use { doc ->
            for (word in words) {
                val page = PDPage(PDRectangle.A4)
                doc.addPage(page)
                PDPageContentStream(doc, page).use { text ->
                    text.beginText()
                    text.setFont(PDType1Font.HELVETICA, 24f)
                    text.newLineAtOffset(72f, 700f)
                    text.showText(word)
                    text.endText()
                }
            }
            prepare(doc)
            doc.save(file)
        }
        return file
    }

    private fun refs(vararg pages: Pair<Int, Int>, turn: Int = 0): List<PageRef> =
        pages.mapIndexed { i, (source, index) -> PageRef(i.toLong(), source, index, turn) }

    /** The word on each page of [file], in order. */
    private fun words(file: File = out): List<String> = PDDocument.load(file).use { doc ->
        (1..doc.numberOfPages).map { n ->
            PDFTextStripper().apply {
                startPage = n
                endPage = n
            }.getText(doc).filterNot { it.isWhitespace() } // Turned pages come out a letter per line.
        }
    }

    private fun <T> result(read: (PDDocument) -> T): T = PDDocument.load(out).use(read)

    @Test fun readsPagesAsShown() {
        val file = pdf("a.pdf", "One", "Two") { it.getPage(1).rotation = 90 }
        val opened = PageTools.open(file)
        assertTrue(opened is PagesOpened.Ready)
        val pages = (opened as PagesOpened.Ready).pages
        assertEquals(2, pages.size)
        assertEquals(595f, pages[0].width, 1f)
        assertEquals(842f, pages[1].width, 1f)
        assertEquals(90, pages[1].rotation)
        assertFalse(opened.signed)
    }

    @Test fun reordersPages() {
        val file = pdf("a.pdf", "One", "Two", "Three")
        assertTrue(PageTools.build(listOf(file), refs(0 to 2, 0 to 0, 0 to 1), out))
        assertEquals(listOf("Three", "One", "Two"), words())
    }

    @Test fun turnsPagesOnTopOfTheirOwnTurn() {
        val file = pdf("a.pdf", "One", "Two") { it.getPage(1).rotation = 270 }
        val pages = listOf(PageRef(1, 0, 0, turn = 90), PageRef(2, 0, 1, turn = 180))
        assertTrue(PageTools.build(listOf(file), pages, out))
        assertEquals(listOf(90, 90), result { doc -> doc.pages.map { it.rotation } })
        // The original is only read.
        assertEquals(listOf(0, 270), PDDocument.load(file).use { doc -> doc.pages.map { it.rotation } })
    }

    @Test fun deletedPagesLeaveNothingBehind() {
        val file = pdf("a.pdf", "Keep", "Also", "Secret") { doc ->
            val link = PDAnnotationLink()
            link.rectangle = PDRectangle(50f, 50f, 100f, 20f)
            link.destination = PDPageFitDestination().apply { page = doc.getPage(2) }
            doc.getPage(0).annotations.add(link)
            val back = PDAnnotationLink()
            back.rectangle = PDRectangle(50f, 50f, 100f, 20f)
            back.destination = PDPageFitDestination().apply { page = doc.getPage(1) }
            doc.getPage(0).annotations.add(back)
            // A note on the deleted page itself.
            doc.getPage(2).annotations.add(PDAnnotationLink().apply { rectangle = PDRectangle(10f, 10f, 10f, 10f) })
        }
        assertTrue(PageTools.build(listOf(file), refs(0 to 0, 0 to 1), out))

        assertEquals(listOf("Keep", "Also"), words())
        result { doc ->
            // Every page object in the file, reachable or not: only the two kept.
            assertEquals(2, doc.document.getObjectsByType(COSName.PAGE).size)
            val links = doc.getPage(0).annotations.filterIsInstance<PDAnnotationLink>()
            assertEquals(2, links.size)
            assertNull(links[0].destination)
            val dest = links[1].destination as PDPageDestination
            assertEquals(doc.getPage(1).cosObject, dest.page.cosObject)
        }
        assertFalse(String(out.readBytes(), Charsets.ISO_8859_1).contains("Secret"))
    }

    @Test fun extractsPagesInTheOrderShown() {
        val file = pdf("a.pdf", "One", "Two", "Three", "Four")
        val pages = PageList.of(0, 4, firstId = 10)
        val moved = PageList.move(pages, 3, 0)
        val picked = PageList.extract(moved, setOf(13L, 11L))
        assertTrue(PageTools.build(listOf(file), picked, out))
        assertEquals(listOf("Four", "Two"), words())
    }

    @Test fun mergesFiles() {
        val a = pdf("a.pdf", "One", "Two")
        val b = pdf("b.pdf", "Three")
        assertTrue(PageTools.build(listOf(a, b), refs(0 to 0, 1 to 0, 0 to 1), out))
        assertEquals(listOf("One", "Three", "Two"), words())
    }

    @Test fun keepsPageSizeAndTurnTakenFromThePageTree() {
        val file = pdf("a.pdf", "One", "Two") { doc ->
            val tree = doc.pages.cosObject
            tree.setItem(COSName.MEDIA_BOX, PDRectangle.LETTER.cosArray)
            tree.setInt(COSName.ROTATE, 90)
            doc.pages.forEach { it.cosObject.removeItem(COSName.MEDIA_BOX) }
        }
        assertTrue(PageTools.build(listOf(file), refs(0 to 1), out))
        result { doc ->
            assertEquals(612f, doc.getPage(0).mediaBox.width, 0.5f)
            assertEquals(90, doc.getPage(0).rotation)
        }
        assertEquals(listOf("Two"), words())
    }

    @Test fun keepsBookmarksToPagesThatStay() {
        val file = pdf("a.pdf", "One", "Two", "Three") { doc ->
            val outline = PDDocumentOutline()
            fun mark(title: String, page: Int) = PDOutlineItem().also {
                it.title = title
                it.destination = PDPageFitDestination().apply { this.page = doc.getPage(page) }
            }
            outline.addLast(mark("First", 0))
            val gone = mark("Gone", 2)
            outline.addLast(gone)
            val chapter = mark("Chapter", 2)
            chapter.addLast(mark("Inside", 1))
            outline.addLast(chapter)
            doc.documentCatalog.documentOutline = outline
        }
        assertTrue(PageTools.build(listOf(file), refs(0 to 1, 0 to 0), out))
        result { doc ->
            val items = doc.documentCatalog.documentOutline.children().toList()
            assertEquals(listOf("First", "Chapter"), items.map { it.title })
            assertEquals(doc.getPage(1).cosObject, (items[0].destination as PDPageDestination).page.cosObject)
            // A bookmark to a deleted page stays only for the bookmarks inside it.
            assertNull(items[1].destination)
            val inside = items[1].children().single()
            assertEquals(doc.getPage(0).cosObject, (inside.destination as PDPageDestination).page.cosObject)
        }
    }

    @Test fun formFieldsStayFillableAndMergedNamesDontClash() {
        val a = File(temp.root, "a.pdf").also { TestPdfs.form(it) }
        val b = File(temp.root, "b.pdf").also { TestPdfs.form(it) }
        assertTrue(PageTools.build(listOf(a, b), refs(0 to 0, 1 to 0), out))

        val opened = FillFile.open(out)
        assertTrue("expected the merged form to open, got $opened", opened is Opened.Ready)
        val fields = (opened as Opened.Ready).content.fields
        assertEquals(10, fields.size)
        val names = result { doc -> doc.documentCatalog.acroForm.fields.map { it.partialName } }
        assertEquals(listOf("name", "agree", "size", "colour", "signature"), names.take(5))
        assertEquals(listOf("name (2)", "agree (2)", "size (2)", "colour (2)", "signature (2)"), names.drop(5))
        // Each widget points at the page it is on in the new file.
        result { doc ->
            doc.documentCatalog.acroForm.fieldTree.forEach { field ->
                field.widgets.forEach { w -> assertTrue(doc.pages.indexOf(w.page) >= 0) }
            }
        }
    }

    @Test fun fieldsOnDeletedPagesGo() {
        val file = File(temp.root, "a.pdf")
        TestPdfs.form(file) { doc, _ -> doc.addPage(PDPage(PDRectangle.A4)) }
        assertTrue(PageTools.build(listOf(file), refs(0 to 1), out))
        result { doc ->
            assertNull(doc.documentCatalog.acroForm)
            assertEquals(1, doc.document.getObjectsByType(COSName.PAGE).size)
            val annots = doc.getPage(0).cosObject.getDictionaryObject(COSName.ANNOTS) as? COSArray
            assertTrue(annots == null || annots.size() == 0)
        }
    }

    @Test fun passwordProtectedFilesAreLocked() {
        val file = pdf("a.pdf", "One") { doc ->
            doc.protect(StandardProtectionPolicy("owner", "user", AccessPermission()).apply { encryptionKeyLength = 128 })
        }
        assertEquals(PagesOpened.Locked, PageTools.open(file))
        assertFalse(PageTools.build(listOf(file), refs(0 to 0), out))
        assertFalse(out.exists())
    }

    @Test fun filesProtectedAgainstChangesAreLocked() {
        val file = pdf("a.pdf", "One") { doc ->
            doc.protect(StandardProtectionPolicy("owner", "", AccessPermission().apply { setCanModify(false) }).apply { encryptionKeyLength = 128 })
        }
        assertEquals(PagesOpened.Locked, PageTools.open(file))
    }

    @Test fun brokenFilesAreUnreadable() {
        val junk = File(temp.root, "junk.pdf").apply { writeText("This is not a PDF at all") }
        assertEquals(PagesOpened.Unreadable, PageTools.open(junk))
        val cut = pdf("a.pdf", "One", "Two")
        val half = File(temp.root, "half.pdf").apply { writeBytes(cut.readBytes().copyOf(200)) }
        assertEquals(PagesOpened.Unreadable, PageTools.open(half))
        assertFalse(PageTools.build(listOf(junk), refs(0 to 0), out))
    }

    @Test fun refusesPagesThatArentThere() {
        val file = pdf("a.pdf", "One")
        assertFalse(PageTools.build(listOf(file), refs(0 to 3), out))
        assertFalse(PageTools.build(listOf(file), refs(1 to 0), out))
        assertFalse(PageTools.build(listOf(file), refs(0 to 0, 0 to 0), out))
        assertFalse(PageTools.build(listOf(file), emptyList(), out))
        assertFalse(out.exists())
    }

    @Test fun sharedFontsAreCopiedOnce() {
        val file = pdf("a.pdf", "One", "Two", "Three")
        assertTrue(PageTools.build(listOf(file), refs(0 to 0, 0 to 1, 0 to 2), out))
        result { doc ->
            val fonts = doc.document.getObjectsByType(COSName.FONT)
            assertNotNull(fonts)
            // PDFBox gives each page its own font object when writing; the copy must not make more than there were.
            val before = PDDocument.load(file).use { it.document.getObjectsByType(COSName.FONT).size }
            assertTrue(fonts.size <= before)
        }
        // A dictionary still opens as itself.
        assertTrue(result { it.getPage(0).cosObject is COSDictionary })
    }
}
