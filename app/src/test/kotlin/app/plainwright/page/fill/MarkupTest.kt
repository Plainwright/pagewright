package app.plainwright.page.fill

import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.util.Matrix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** The highlighter, the pen and notes, with the real PDF library. */
class MarkupTest {
    @get:Rule val temp = TemporaryFolder()

    private lateinit var file: File
    private lateinit var out: File

    @Before fun setUp() {
        TestPdfs.init()
        file = File(temp.root, "in.pdf")
        out = File(temp.root, "out.pdf")
    }

    /** Two lines of 20 point text that read upright on a page turned [rotation], the first at (50, 100) as shown. */
    private fun page(rotation: Int = 0, crop: Boolean = false) = PDDocument().use { doc ->
        val page = PDPage(PDRectangle(400f, 600f))
        page.rotation = rotation
        if (crop) page.cropBox = PDRectangle(30f, 40f, 340f, 500f)
        doc.addPage(page)
        val shown = PdfForms.geometry(page)
        PDPageContentStream(doc, page).use { text ->
            val m = shown.shownToPage()
            text.transform(Matrix(m[0], m[1], m[2], m[3], m[4], m[5]))
            listOf("Hello brave world", "second line here").forEachIndexed { i, line ->
                text.beginText()
                text.setFont(PDType1Font.HELVETICA, 20f)
                text.setTextMatrix(Matrix.getTranslateInstance(50f, shown.height - 100f - i * 40f))
                text.showText(line)
                text.endText()
            }
        }
        doc.save(file)
    }

    private fun words() = PDDocument.load(file).use { PageWords.find(it, 0) }

    private fun width(text: String) = PDType1Font.HELVETICA.getStringWidth(text) / 1000 * 20

    @Test fun wordsAreFoundWhereTheyShowWhateverThePagesTurn() {
        for (crop in listOf(false, true)) for (rotation in listOf(0, 90, 180, 270)) {
            page(rotation, crop)
            val words = words()
            assertEquals("turned $rotation, cropped $crop", 6, words.size)
            val brave = words[1].box
            assertEquals(50f + width("Hello "), brave.left, 1f)
            assertEquals(width("brave"), brave.width, 1f)
            // The letters stand on y = 100; the box reaches from above the capitals to under the g and y.
            assertTrue("$brave", brave.top in 80f..88f && brave.bottom in 103f..109f)
            assertEquals(listOf(0, 0, 0, 1, 1, 1), words.map { it.line }.let { lines -> lines.map { lines.distinct().indexOf(it) } })
        }
    }

    @Test fun theHighlighterTakesWholeWordsLineByLine() {
        page()
        val words = words()
        // From the middle of "brave" to a little past "world", and a bit low: still those two words.
        val one = Highlighting.mark(words, InkPoint(120f, 104f), InkPoint(260f, 112f)).single()
        assertEquals(50f + width("Hello "), one.left, 1f)
        assertEquals(50f + width("Hello brave world"), one.right, 1f)
        // Down to the second line, and drawn backwards, it is the same: one box a line.
        val two = Highlighting.mark(words, InkPoint(120f, 98f), InkPoint(60f, 138f))
        assertEquals(2, two.size)
        assertEquals(50f + width("second"), two[1].right, 1f)
        assertEquals(two, Highlighting.mark(words, InkPoint(60f, 138f), InkPoint(120f, 98f)))
    }

    @Test fun whereThereIsNoTextItMarksABand() {
        val band = Highlighting.mark(emptyList(), InkPoint(100f, 50f), InkPoint(40f, 54f)).single()
        assertEquals(Box(40f, 45f, 60f, Highlighting.BAND), band)
        // A tap marks nothing there.
        assertTrue(Highlighting.mark(emptyList(), InkPoint(100f, 50f), InkPoint(101f, 50f)).isEmpty())
        // Far from any words, neither does it jump to them: below them, or beside them.
        page()
        assertEquals(50f, Highlighting.mark(words(), InkPoint(330f, 100f), InkPoint(380f, 100f)).single().width, 0.1f)
        assertEquals(60f, Highlighting.mark(words(), InkPoint(40f, 400f), InkPoint(100f, 400f)).single().width, 0.1f)
    }

    @Test fun marksAreSavedIntoThePageAndTheTextStays() {
        page()
        val content = (FillFile.open(file) as Opened.Ready).content
        val placed = listOf(
            PlacedHighlight(1, 0, Highlighting.mark(words(), InkPoint(55f, 95f), InkPoint(60f, 95f)), MarkerColors.all[0]),
            PlacedDrawing.of(2, 0, listOf(InkPoint(10f, 300f), InkPoint(40f, 320f), InkPoint(90f, 300f)), PenColors.all[1]),
            PlacedNote(3, 0, 200f, 300f, "Ask about this part before signing, it is new"),
        )
        assertEquals(Built.Ready(out), FillFile.build(file, out, content, emptyMap(), placed, TestPdfs.unicodeFont))
        PDDocument.load(out).use { doc ->
            val text = PDFTextStripper().getText(doc)
            assertTrue(text, "Hello brave world" in text)
            assertTrue(text, "before signing" in text.replace(Regex("\\s+"), " "))
            val drawn = doc.getPage(0).contents.bufferedReader(Charsets.ISO_8859_1).readText()
            // The marker colour, the pen colour, and the blend that keeps the words readable.
            assertTrue(drawn, Regex("1 0?\\.92\\d* 0?\\.23\\d* rg").containsMatchIn(drawn))
            assertTrue(drawn, Regex("0?\\.82\\d* 0?\\.18\\d* 0?\\.18\\d* RG").containsMatchIn(drawn))
            val states = doc.getPage(0).resources.let { r -> r.extGStateNames.map { r.getExtGState(it).cosObject.getNameAsString("BM") } }
            assertTrue("$states", "Multiply" in states)
        }
    }

    @Test fun aNoteBreaksBetweenWordsAndGrows() {
        assertEquals(listOf("one two", "three", "", "four"), wrap("one two three\n\nfour", 8))
        assertEquals(listOf("abcd", "efgh", "i"), wrap("abcdefghi", 4))
        assertEquals(listOf(""), wrap("", 8))
        val short = PlacedNote(1, 0, 0f, 0f, "Hi")
        assertTrue(short.copy(text = "a longer note that needs several lines to fit, and then one more").box.height > short.box.height * 1.8f)
        // Letters no font can show are said, not dropped.
        page()
        val content = (FillFile.open(file) as Opened.Ready).content
        val built = FillFile.build(file, out, content, emptyMap(), listOf(short.copy(text = "\uD83D\uDE00")), TestPdfs.unicodeFont)
        assertEquals(Built.Problems(listOf(FillProblem.TextLetters(0))), built)
    }

    @Test fun aTapFindsTheMarkItselfNotTheEmptyRoomAroundIt() {
        val line = PlacedDrawing.of(1, 0, listOf(InkPoint(10f, 10f), InkPoint(100f, 100f)), 0)
        assertEquals(0f, line.distanceTo(100f, 100f), 0.01f)
        assertTrue(line.distanceTo(100f, 10f) > 60f)
        val words = PlacedHighlight(2, 0, listOf(Box(200f, 0f, 50f, 10f), Box(0f, 20f, 50f, 10f)), 0)
        assertTrue(words.distanceTo(100f, 5f) > 40f)
        assertEquals(words, words.movedTo(9f, 9f))
        assertEquals("Form (marked).pdf", filledCopyName("Form.pdf", signedOnly = false, markedOnly = true))
    }

    @Test fun linesGoUnderAndThroughTheWordsAndCoverNoneOfThem() {
        page()
        val word = words()[1].box
        // The letters stand on y = 100 and small ones are about 10 points high.
        val under = MarkStyle.UNDERLINE.of(word)
        assertTrue("$under", under.top in 100.5f..103.5f && under.height in 0.9f..2.5f)
        val through = MarkStyle.STRIKE.of(word)
        assertTrue("$through", through.top in 93f..97f && through.height in 0.9f..2.5f)
        assertEquals(word, MarkStyle.HIGHLIGHT.of(word))
        for (line in listOf(under, through)) {
            assertEquals(word.left, line.left, 0f)
            assertEquals(word.width, line.width, 0f)
        }

        val content = (FillFile.open(file) as Opened.Ready).content
        val marks = Highlighting.mark(words(), InkPoint(55f, 95f), InkPoint(60f, 138f))
        val placed = listOf(PlacedHighlight(1, 0, marks, PenColors.all[1], MarkStyle.UNDERLINE), PlacedHighlight(2, 0, marks, PenColors.all[2], MarkStyle.STRIKE))
        assertEquals(Built.Ready(out), FillFile.build(file, out, content, emptyMap(), placed, TestPdfs.unicodeFont))
        PDDocument.load(out).use { doc ->
            assertTrue("Hello brave world" in PDFTextStripper().getText(doc))
            val drawn = doc.getPage(0).contents.bufferedReader(Charsets.ISO_8859_1).readText()
            // The pen's red, filled, with nothing mixed into the words under it.
            assertTrue(drawn, Regex("0?\\.82\\d* 0?\\.18\\d* 0?\\.18\\d* rg").containsMatchIn(drawn))
            val states = doc.getPage(0).resources.let { r -> r.extGStateNames.map { r.getExtGState(it).cosObject.getNameAsString("BM") } }
            assertTrue("$states", "Multiply" !in states)
        }
    }
}
