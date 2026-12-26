package app.plainwright.page.reader

import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineNode
import java.io.InputStream
import java.util.IdentityHashMap

/** One line of a PDF's own table of contents: [page] counts from 0, [depth] is 0 for a chapter, 1 for what is under it. */
data class ContentsItem(val title: String, val page: Int, val depth: Int)

/** Reads the table of contents many PDFs carry with them (their "bookmarks" or "outline"). */
object Contents {
    /** Guards against files whose contents loop back on themselves, or never end. */
    private const val MAX_ITEMS = 5_000
    private const val MAX_DEPTH = 8

    /** The contents of the PDF in [input], or none if it has no contents, needs a password, or can't be read. */
    fun read(input: InputStream): List<ContentsItem> = try {
        PDDocument.load(input, "", MemoryUsageSetting.setupMixed(32L * 1024 * 1024)).use(::read)
    } catch (_: Exception) {
        emptyList()
    } catch (_: LinkageError) {
        emptyList()
    } catch (_: OutOfMemoryError) {
        emptyList()
    } catch (_: StackOverflowError) {
        emptyList()
    }

    private fun read(doc: PDDocument): List<ContentsItem> {
        val outline = doc.documentCatalog.documentOutline ?: return emptyList()
        val pages = IdentityHashMap<COSBase, Int>()
        doc.pages.forEachIndexed { i, page -> pages[page.cosObject] = i }
        val items = mutableListOf<ContentsItem>()
        var seen = 0
        fun add(node: PDOutlineNode, depth: Int) {
            for (item in node.children()) {
                if (++seen > MAX_ITEMS) return
                val page = try {
                    item.findDestinationPage(doc)?.let { pages[it.cosObject] }
                } catch (_: Exception) {
                    null
                }
                val title = item.title.orEmpty().replace(Regex("\\s+"), " ").trim()
                // A line that leads nowhere, or to a website, isn't shown, but what is under it is.
                if (page != null && title.isNotEmpty()) items += ContentsItem(title, page, depth)
                if (depth < MAX_DEPTH) add(item, depth + 1)
            }
        }
        add(outline, 0)
        return items
    }

    /** The line of [items] that [page] falls under: the last one that starts on it or before it. Null before the first. */
    fun at(items: List<ContentsItem>, page: Int): Int? = items.indices.filter { items[it].page <= page }.maxWithOrNull(compareBy<Int> { items[it].page }.thenBy { it })
}
