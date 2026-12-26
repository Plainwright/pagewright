package app.plainwright.page.reader

import app.plainwright.page.fill.TestPdfs
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.interactive.action.PDActionGoTo
import com.tom_roush.pdfbox.pdmodel.interactive.action.PDActionURI
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageFitDestination
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayOutputStream

class ContentsTest {
    @Before fun setUp() = TestPdfs.init()

    private fun pdf(password: String? = null, fill: (PDDocument, PDDocumentOutline) -> Unit): ByteArray = PDDocument().use { doc ->
        repeat(6) { doc.addPage(PDPage()) }
        val outline = PDDocumentOutline()
        fill(doc, outline)
        doc.documentCatalog.documentOutline = outline
        if (password != null) doc.protect(StandardProtectionPolicy(password, password, AccessPermission()))
        ByteArrayOutputStream().also { doc.save(it) }.toByteArray()
    }

    private fun line(doc: PDDocument, name: String, page: Int) = PDOutlineItem().apply {
        title = name
        destination = PDPageFitDestination().also { it.page = doc.getPage(page) }
    }

    private fun read(bytes: ByteArray) = Contents.read(bytes.inputStream())

    @Test fun chaptersAndWhatIsUnderThem() {
        val items = read(pdf { doc, outline ->
            val one = line(doc, "One", 0)
            outline.addLast(one)
            one.addLast(line(doc, "First\npart", 1))
            // Some files say where to go with an action instead.
            outline.addLast(PDOutlineItem().apply {
                title = "Two"
                action = PDActionGoTo().apply { setDestination(PDPageFitDestination().also { it.page = doc.getPage(3) }) }
            })
        })
        assertEquals(listOf(ContentsItem("One", 0, 0), ContentsItem("First part", 1, 1), ContentsItem("Two", 3, 0)), items)
    }

    @Test fun linesThatLeadNowhereAreLeftOutButNotWhatIsUnderThem() {
        val items = read(pdf { doc, outline ->
            val web = PDOutlineItem().apply {
                title = "Our website"
                action = PDActionURI().apply { uri = "https://example.org" }
            }
            outline.addLast(web)
            web.addLast(line(doc, "Inside", 2))
            outline.addLast(PDOutlineItem().apply { title = "Nothing" })
        })
        assertEquals(listOf(ContentsItem("Inside", 2, 1)), items)
    }

    @Test fun filesWithoutContentsOrThatCantBeReadHaveNone() {
        assertEquals(emptyList<ContentsItem>(), read(pdf { _, _ -> }))
        assertEquals(emptyList<ContentsItem>(), read("not a pdf".toByteArray()))
        assertEquals(emptyList<ContentsItem>(), read(pdf(password = "x") { doc, outline -> outline.addLast(line(doc, "One", 0)) }))
    }

    @Test fun whereYouAreInTheContents() {
        val items = listOf(ContentsItem("One", 1, 0), ContentsItem("1.1", 1, 1), ContentsItem("Two", 4, 0))
        assertNull(Contents.at(items, 0))
        assertEquals(1, Contents.at(items, 1))
        assertEquals(1, Contents.at(items, 3))
        assertEquals(2, Contents.at(items, 9))
        assertNull(Contents.at(emptyList(), 0))
    }
}
