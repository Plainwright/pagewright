package app.plainwright.page.pages

import app.plainwright.page.fill.PageGeometry
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSBoolean
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSNull
import com.tom_roush.pdfbox.cos.COSObject
import com.tom_roush.pdfbox.cos.COSStream
import com.tom_roush.pdfbox.cos.COSString
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDDocumentInformation
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.interactive.action.PDActionGoTo
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDDestination
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDNamedDestination
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageDestination
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineNode
import java.io.File
import java.util.IdentityHashMap

/** What opening a PDF for Organise pages found. */
sealed interface PagesOpened {
    /** [pages] are the file's pages as shown; [signed] is true if it carries a digital signature. */
    data class Ready(val pages: List<PageGeometry>, val signed: Boolean) : PagesOpened

    /** Locked with a password or protected against changes. */
    data object Locked : PagesOpened

    /** Not a PDF, or too damaged to change. */
    data object Unreadable : PagesOpened
}

/**
 * Organise pages: reading a PDF's pages, and making a new PDF from pages of one or more PDFs, in any order and turned
 * any way. The files given are PageWright's own private copies, and are only ever read.
 *
 * The new PDF is built page by page from copies of what each kept page uses, never by deleting pages from the
 * original. So nothing of a page that was left out can stay hidden in the file: not its text, its pictures, its
 * form fields, nor links or bookmarks pointing at it.
 */
object PageTools {
    /** Big files are kept partly on disk while being worked on, so a long PDF can't use up the app's memory. */
    private fun memory() = MemoryUsageSetting.setupMixed(32L * 1024 * 1024)

    fun open(file: File): PagesOpened = try {
        PDDocument.load(file, memory()).use { doc ->
            // A protected file comes with rules about changes. Making a new PDF from it would drop them, so say so
            // instead, as Fill & sign does.
            if (doc.isEncrypted) {
                PagesOpened.Locked
            } else {
                val pages = doc.pages.map { page ->
                    val box = page.cropBox
                    PageGeometry(box.lowerLeftX, box.lowerLeftY, box.upperRightX, box.upperRightY, page.rotation)
                }
                if (pages.isEmpty()) PagesOpened.Unreadable else PagesOpened.Ready(pages, signed = isSigned(doc))
            }
        }
    } catch (_: InvalidPasswordException) {
        PagesOpened.Locked
    } catch (_: LinkageError) {
        // Files locked with certificates need a library PageWright doesn't ship.
        PagesOpened.Locked
    } catch (_: Exception) {
        PagesOpened.Unreadable
    } catch (_: OutOfMemoryError) {
        PagesOpened.Unreadable
    }

    private fun isSigned(doc: PDDocument): Boolean = try {
        doc.signatureDictionaries.isNotEmpty()
    } catch (_: Exception) {
        false
    }

    /**
     * Writes [pages], taken from [sources], into a new PDF at [out], then reads it back to check it has exactly those
     * pages. True if [out] is complete; otherwise [out] is deleted.
     */
    fun build(sources: List<File>, pages: List<PageRef>, out: File): Boolean {
        out.delete()
        val ok = try {
            write(sources, pages, out) && PDDocument.load(out, memory()).use { it.numberOfPages == pages.size }
        } catch (_: Exception) {
            false
        } catch (_: OutOfMemoryError) {
            false
        } catch (_: StackOverflowError) {
            // A file whose objects nest absurdly deep.
            false
        }
        if (!ok) out.delete()
        return ok
    }

    private fun write(sources: List<File>, pages: List<PageRef>, out: File): Boolean {
        if (pages.isEmpty() || pages.any { it.source !in sources.indices }) return false
        val docs = mutableListOf<PDDocument>()
        try {
            for (file in sources) docs += PDDocument.load(file, memory())
            if (docs.any { it.isEncrypted }) return false
            PDDocument(memory()).use { dest ->
                Builder(docs, pages, dest).build()
                dest.save(out)
            }
            return true
        } finally {
            docs.forEach { it.close() }
        }
    }

    /** Copies the chosen pages of [docs] into [dest]. */
    private class Builder(private val docs: List<PDDocument>, private val wanted: List<PageRef>, private val dest: PDDocument) {
        /** Each source's pages, in file order. */
        private val sourcePages: List<List<PDPage>> = docs.map { it.pages.toList() }

        /** Every page of every source, mapped to its new page dictionary, or to null when it is left out. */
        private val pageFate = IdentityHashMap<COSBase, COSDictionary?>()

        /** Annotations that sit on pages left out: links, notes and form fields pointing at them are dropped too. */
        private val droppedAnnotations = IdentityHashMap<COSBase, Boolean>()

        private val copiers = docs.indices.map { Copier(it) }

        fun build() {
            val newPages = wanted.map { ref ->
                val page = sourcePages[ref.source].getOrNull(ref.index) ?: throw IllegalArgumentException("No page ${ref.index}")
                require(!pageFate.containsKey(page.cosObject)) { "Page ${ref.index} listed twice" }
                COSDictionary().also { pageFate[page.cosObject] = it }
            }
            sourcePages.forEach { list ->
                list.forEach { page ->
                    if (!pageFate.containsKey(page.cosObject)) {
                        pageFate[page.cosObject] = null
                        page.cosObject.getCOSArray(COSName.ANNOTS)?.let { annots ->
                            for (i in 0 until annots.size()) annots.getObject(i)?.let { droppedAnnotations[it] = true }
                        }
                    }
                }
            }

            wanted.forEachIndexed { i, ref -> addPage(ref, sourcePages[ref.source][ref.index], newPages[i]) }
            copyCatalog()
            copyForms()
            copyOutlines()
        }

        private fun addPage(ref: PageRef, page: PDPage, target: COSDictionary) {
            val copier = copiers[ref.source]
            for ((key, value) in page.cosObject.entrySet()) {
                // The new page gets its own place in the page tree, and article threads are left behind.
                if (key == COSName.PARENT || key == COSName.B) continue
                copier.copy(value)?.let { target.setItem(key, it) }
            }
            val newPage = PDPage(target)
            // Some pages take their size, resources or turn from the page tree above them, which isn't copied.
            if (!target.containsKey(COSName.RESOURCES)) {
                page.resources?.cosObject?.let { copier.copy(it) }?.let { target.setItem(COSName.RESOURCES, it) }
            }
            newPage.mediaBox = page.mediaBox
            newPage.cropBox = page.cropBox
            newPage.rotation = PageList.normalise(page.rotation + ref.turn)
            dest.addPage(newPage)
        }

        /** The language, title and the like come from the first file; the newest PDF version of them all is kept. */
        private fun copyCatalog() {
            val first = docs.first()
            dest.version = docs.maxOf { it.version }
            first.documentInformation?.cosObject?.let { info ->
                (copiers[0].copy(info) as? COSDictionary)?.let { dest.documentInformation = PDDocumentInformation(it) }
            }
            val from = first.documentCatalog.cosObject
            val to = dest.documentCatalog.cosObject
            for (key in listOf(COSName.LANG, COSName.VIEWER_PREFERENCES, COSName.PAGE_LAYOUT, COSName.PAGE_MODE)) {
                from.getDictionaryObject(key)?.let { copiers[0].copy(it) }?.let { to.setItem(key, it) }
            }
            copyLayers(to)
        }

        /** Layers (optional content) that pages may use, so ones hidden at first stay hidden. */
        private fun copyLayers(catalog: COSDictionary) {
            var merged: COSDictionary? = null
            docs.forEachIndexed { s, doc ->
                val props = doc.documentCatalog.cosObject.getDictionaryObject(COSName.OCPROPERTIES) as? COSDictionary ?: return@forEachIndexed
                val copied = copiers[s].copy(props) as? COSDictionary ?: return@forEachIndexed
                val into = merged
                if (into == null) {
                    merged = copied
                    return@forEachIndexed
                }
                val ocgs = into.getCOSArray(COSName.OCGS) ?: COSArray().also { into.setItem(COSName.OCGS, it) }
                copied.getCOSArray(COSName.OCGS)?.let { ocgs.addAll(it) }
                val off = (copied.getDictionaryObject(COSName.D) as? COSDictionary)?.getCOSArray(COSName.OFF)
                val intoD = into.getDictionaryObject(COSName.D) as? COSDictionary
                if (off != null && intoD != null) {
                    (intoD.getCOSArray(COSName.OFF) ?: COSArray().also { intoD.setItem(COSName.OFF, it) }).addAll(off)
                }
            }
            merged?.let { catalog.setItem(COSName.OCPROPERTIES, it) }
        }

        /**
         * Form fields on the pages kept, so they can still be filled in. Fields with the same name in two merged files
         * would be one field, filled in together, so later ones get " (2)", " (3)" after their name.
         */
        private fun copyForms() {
            val roots = mutableListOf<COSDictionary>()
            val seen = IdentityHashMap<COSDictionary, Boolean>()
            val rootSource = IdentityHashMap<COSDictionary, Int>()
            for ((i, page) in dest.pages.withIndex()) {
                val annots = page.cosObject.getCOSArray(COSName.ANNOTS) ?: continue
                for (a in 0 until annots.size()) {
                    val widget = annots.getObject(a) as? COSDictionary ?: continue
                    if (widget.getCOSName(COSName.SUBTYPE) != COSName.WIDGET) continue
                    var field: COSDictionary = widget
                    var guard = 0
                    while (guard++ < MAX_FIELD_DEPTH) field = field.getDictionaryObject(COSName.PARENT) as? COSDictionary ?: break
                    val isField = field.containsKey(COSName.FT) || field.containsKey(COSName.T) || field.containsKey(COSName.KIDS)
                    if (isField && seen.put(field, true) == null) {
                        roots += field
                        rootSource[field] = wanted[i].source
                    }
                }
            }
            if (roots.isEmpty()) return

            val names = mutableMapOf<String, Int>()
            for (root in roots) {
                val name = root.getString(COSName.T) ?: continue
                val owner = names.getOrPut(name) { rootSource.getValue(root) }
                if (owner != rootSource.getValue(root)) {
                    var n = 2
                    while ("$name ($n)" in names) n++
                    root.setString(COSName.T, "$name ($n)")
                    names["$name ($n)"] = rootSource.getValue(root)
                }
            }

            val form = COSDictionary()
            form.setItem(COSName.FIELDS, COSArray().apply { roots.forEach { add(it) } })
            val sourcesUsed = roots.map { rootSource.getValue(it) }.distinct().sorted()
            var needAppearances = false
            val resources = COSDictionary()
            for (s in sourcesUsed) {
                val acro = docs[s].documentCatalog.cosObject.getDictionaryObject(COSName.ACRO_FORM) as? COSDictionary ?: continue
                if (!form.containsKey(COSName.DA)) acro.getDictionaryObject(COSName.DA)?.let { copiers[s].copy(it) }?.let { form.setItem(COSName.DA, it) }
                if (!form.containsKey(COSName.Q)) acro.getDictionaryObject(COSName.Q)?.let { form.setItem(COSName.Q, copiers[s].copy(it)) }
                if ((acro.getDictionaryObject(COSName.NEED_APPEARANCES) as? COSBoolean)?.value == true) needAppearances = true
                // Fonts and other resources the fields are drawn with: the first file's win where names clash.
                val dr = copiers[s].copy(acro.getDictionaryObject(COSName.DR) ?: continue) as? COSDictionary ?: continue
                for ((kind, entries) in dr.entrySet()) {
                    val have = resources.getDictionaryObject(kind) as? COSDictionary
                    val add = (entries as? COSObject)?.`object` ?: entries
                    if (have == null) {
                        resources.setItem(kind, add)
                    } else if (add is COSDictionary) {
                        for ((name, value) in add.entrySet()) if (!have.containsKey(name)) have.setItem(name, value)
                    }
                }
            }
            if (resources.size() > 0) form.setItem(COSName.DR, resources)
            if (needAppearances) form.setBoolean(COSName.NEED_APPEARANCES, true)
            dest.documentCatalog.cosObject.setItem(COSName.ACRO_FORM, form)
        }

        /**
         * Bookmarks, each file's after the last. A bookmark to a page left out goes too, unless it holds bookmarks to
         * pages that stay.
         */
        private fun copyOutlines() {
            val outline = PDDocumentOutline()
            docs.forEachIndexed { s, doc ->
                val from = try {
                    doc.documentCatalog.documentOutline
                } catch (_: Exception) {
                    null
                } ?: return@forEachIndexed
                copyChildren(s, from, outline, depth = 0)
            }
            if (outline.hasChildren()) {
                dest.documentCatalog.documentOutline = outline
            }
        }

        private fun copyChildren(source: Int, from: PDOutlineNode, to: PDOutlineNode, depth: Int) {
            if (depth > MAX_OUTLINE_DEPTH) return
            var count = 0
            for (item in from.children()) {
                if (++count > MAX_OUTLINE_ITEMS) return
                val copy = PDOutlineItem()
                copy.title = item.title
                copy.textColor = item.textColor
                copy.isBold = item.isBold
                copy.isItalic = item.isItalic
                val target = copiers[source].destinationOf(item)
                if (target != null) copy.destination = target
                copyChildren(source, item, copy, depth + 1)
                if (target == null && !copy.hasChildren()) continue
                to.addLast(copy)
                if (item.isNodeOpen) copy.openNode()
            }
        }

        /**
         * Copies objects from source [source] into [dest]. Each object is copied once, so things pages share (fonts,
         * pictures) stay shared. A page left out copies as nothing, and so does anything that only makes sense with it:
         * a destination array naming it, or an annotation sitting on it.
         */
        private inner class Copier(private val source: Int) {
            private val done = IdentityHashMap<COSBase, COSBase?>()

            fun copy(base: COSBase?): COSBase? = when (val target = (base as? COSObject)?.`object` ?: base) {
                null, is COSNull -> COSNull.NULL
                is COSDictionary -> copyDictionary(target)
                is COSArray -> copyArray(target)
                // Names, numbers, true/false and strings can't refer to anything, so they are shared as they are.
                else -> target
            }

            private fun copyDictionary(dict: COSDictionary): COSBase? {
                if (pageFate.containsKey(dict)) return pageFate[dict]
                if (droppedAnnotations.containsKey(dict)) return null
                if (done.containsKey(dict)) return done[dict]
                val copy: COSDictionary = if (dict is COSStream) dest.document.createCOSStream() else COSDictionary()
                done[dict] = copy
                for ((key, value) in dict.entrySet()) {
                    if (dict is COSStream && key == COSName.LENGTH) continue
                    val copied = when {
                        // A named destination points into the source file's list of names, which isn't copied: point
                        // straight at the page instead.
                        key == COSName.DEST && isName(value) -> resolveNamed(value)
                        key == COSName.D && isName(value) && dict.getCOSName(COSName.S) == GOTO -> resolveNamed(value)
                        else -> copy(value)
                    }
                    if (copied != null) copy.setItem(key, copied)
                }
                if (dict is COSStream && copy is COSStream) {
                    dict.createRawInputStream().use { input -> copy.createRawOutputStream().use { input.copyTo(it) } }
                }
                return copy
            }

            private fun copyArray(array: COSArray): COSBase? {
                if (done.containsKey(array)) return done[array]
                val copy = COSArray()
                done[array] = copy
                for (i in 0 until array.size()) {
                    val item = array.get(i)
                    val target = (item as? COSObject)?.`object` ?: item
                    if (target != null && pageFate.containsKey(target) && pageFate[target] == null) {
                        // A destination naming a page that is left out leads nowhere.
                        done[array] = null
                        return null
                    }
                    copy(item)?.let { copy.add(it) }
                }
                return copy
            }

            private fun isName(value: COSBase?): Boolean {
                val target = (value as? COSObject)?.`object` ?: value
                return target is COSString || target is COSName
            }

            private fun resolveNamed(value: COSBase?): COSBase? {
                val target = (value as? COSObject)?.`object` ?: value ?: return null
                val named = PDDestination.create(target) as? PDNamedDestination ?: return null
                val page = try {
                    docs[source].documentCatalog.findNamedDestinationPage(named)
                } catch (_: Exception) {
                    null
                } ?: return null
                return copy(page.cosObject)
            }

            /** Where a bookmark goes in the new file, or null if its page was left out or it goes somewhere else. */
            fun destinationOf(item: PDOutlineItem): PDPageDestination? {
                val found: PDDestination? = try {
                    item.destination ?: (item.action as? PDActionGoTo)?.destination
                } catch (_: Exception) {
                    null
                }
                val pageDest = when (found) {
                    is PDPageDestination -> found
                    is PDNamedDestination -> try {
                        docs[source].documentCatalog.findNamedDestinationPage(found)
                    } catch (_: Exception) {
                        null
                    }
                    else -> null
                } ?: return null
                val array = copy(pageDest.cosObject) as? COSArray ?: return null
                return PDDestination.create(array) as? PDPageDestination
            }
        }
    }

    private val GOTO: COSName = COSName.getPDFName("GoTo")

    /** Guards against files whose form fields or bookmarks loop back on themselves. */
    private const val MAX_FIELD_DEPTH = 64
    private const val MAX_OUTLINE_DEPTH = 32
    private const val MAX_OUTLINE_ITEMS = 10_000
}
