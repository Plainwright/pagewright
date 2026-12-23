package app.plainwright.page.fill

import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition

/** Finds where the words of a page are, so the highlighter can follow them. */
object PageWords {
    /** The words of page [index] (counted from 0) of [doc], on the shown page. Empty for a page without text. */
    fun find(doc: PDDocument, index: Int): List<WordBox> {
        val finder = Finder(PdfForms.geometry(doc.getPage(index)).rotation)
        finder.startPage = index + 1
        finder.endPage = index + 1
        finder.getText(doc)
        return finder.words
    }

    private class Finder(private val rotation: Int) : PDFTextStripper() {
        val words = mutableListOf<WordBox>()
        private var line = 0

        /** The library calls this with a run of text, which is a word in some PDFs and a whole line in others. */
        override fun writeString(text: String, positions: MutableList<TextPosition>) {
            var word = mutableListOf<TextPosition>()
            for (letter in positions) {
                if (letter.unicode.isBlank()) {
                    add(word)
                    word = mutableListOf()
                } else {
                    word += letter
                }
            }
            add(word)
        }

        private fun add(word: List<TextPosition>) {
            // Text that isn't upright on the shown page can't be marked line by line.
            val letters = word.filter { it.dir.toInt() == rotation }
            if (letters.isEmpty()) return
            // Letters stand on their baseline, a little under them; the size counts from about the top of a capital.
            val size = letters.maxOf { it.fontSizeInPt }.takeIf { it > 1f } ?: return
            val base = letters.maxOf { it.y }
            val left = letters.minOf { it.x }
            val right = letters.maxOf { it.x + it.width }
            if (right <= left) return
            words += WordBox(Box(left, base - size * 0.82f, right - left, size * 1.08f), line)
        }

        override fun writeLineSeparator() {
            line++
        }

        override fun writeParagraphEnd() {
            line++
        }
    }
}
