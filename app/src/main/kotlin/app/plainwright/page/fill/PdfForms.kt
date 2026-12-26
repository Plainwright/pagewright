package app.plainwright.page.fill

import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.graphics.blend.BlendMode
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationWidget
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDAcroForm
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDCheckBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDChoice
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDComboBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDRadioButton
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDSignatureField
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDTerminalField
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDTextField
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDVariableText
import com.tom_roush.pdfbox.util.Matrix
import java.io.IOException
import java.io.InputStream
import java.util.IdentityHashMap

/**
 * What Fill & sign needs to know about a PDF: how each page is shown and the fields that can be filled in.
 *
 * @property fieldsUnsupported the form is built for one maker's apps only (a dynamic XFA form), so its fields
 *   can't be filled in here. Text and signatures can still be added.
 * @property digitallySigned the PDF carries a digital signature, which any change shows as broken.
 */
class FormContent(
    val pages: List<PageGeometry>,
    val fields: List<FormField>,
    val fieldsUnsupported: Boolean,
    val digitallySigned: Boolean,
)

/** Why something couldn't be written into the PDF. Nothing is saved while there is one. */
sealed interface FillProblem {
    /** Some letters typed into the field [label] can't be shown by any font PageWright has. */
    data class FieldLetters(val label: String) : FillProblem

    /** The field [label] couldn't be filled in: the form is damaged or built in an unusual way. */
    data class FieldBroken(val label: String) : FillProblem

    /** Some letters of text typed on page [page] (counted from 0) can't be shown by any font PageWright has. */
    data class TextLetters(val page: Int) : FillProblem
}

/** Reads a PDF's form, and writes filled-in fields, text, ticks and signatures into it. */
object PdfForms {

    /** Reads [doc]: its pages and the fields that can be filled in. Read-only, hidden and button fields are left out. */
    fun read(doc: PDDocument): FormContent {
        val pages = doc.pages.map { geometry(it) }
        val acroForm = doc.documentCatalog.acroForm
        val pageOf = widgetPages(doc)
        val fields = terminalFields(acroForm).mapIndexedNotNull { id, field ->
            try {
                describe(id, field, doc, pages, pageOf)
            } catch (_: Exception) {
                // One odd field shouldn't keep the rest of the form from being filled in.
                null
            }
        }
        val signed = try {
            doc.signatureDictionaries.isNotEmpty()
        } catch (_: Exception) {
            false
        }
        return FormContent(
            pages = pages,
            fields = fields,
            fieldsUnsupported = acroForm != null && fields.isEmpty() && acroForm.xfaIsDynamic(),
            digitallySigned = signed,
        )
    }

    /** How [page] is shown. */
    fun geometry(page: PDPage): PageGeometry {
        val crop = page.cropBox
        return PageGeometry(crop.lowerLeftX, crop.lowerLeftY, crop.upperRightX, crop.upperRightY, page.rotation)
    }

    /**
     * Every field that holds a value, in the order the form lists them. A field's place in this list is its id,
     * which stays the same as long as the file does.
     */
    private fun terminalFields(acroForm: PDAcroForm?): List<PDTerminalField> {
        acroForm ?: return emptyList()
        return try {
            acroForm.fieldTree.filterIsInstance<PDTerminalField>()
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** The page each widget sits on, from the pages' own lists, which is what viewers go by. */
    private fun widgetPages(doc: PDDocument): Map<COSDictionary, Int> {
        val found = IdentityHashMap<COSDictionary, Int>()
        doc.pages.forEachIndexed { index, page ->
            val annots = page.cosObject.getDictionaryObject(COSName.ANNOTS) as? COSArray ?: return@forEachIndexed
            for (i in 0 until annots.size()) {
                val annot = annots.getObject(i) as? COSDictionary ?: continue
                found.putIfAbsent(annot, index)
            }
        }
        return found
    }

    private fun describe(
        id: Int,
        field: PDTerminalField,
        doc: PDDocument,
        pages: List<PageGeometry>,
        pageOf: Map<COSDictionary, Int>,
    ): FormField? {
        if (field.isReadOnly) return null
        val kind: FieldKind
        val value: FieldValue
        when (field) {
            is PDTextField -> {
                if (field.isFileSelect) return null
                kind = FieldKind.Text(
                    multiline = field.isMultiline,
                    maxLength = field.maxLen.takeIf { it > 0 },
                    fontSize = fontSize(field.defaultAppearance),
                    align = field.q.coerceIn(0, 2),
                )
                value = FieldValue.Text(field.value.orEmpty())
            }
            is PDCheckBox -> {
                kind = FieldKind.Toggle
                value = FieldValue.Toggle(field.isChecked)
            }
            is PDRadioButton -> {
                kind = FieldKind.Radio
                value = FieldValue.Radio(field.widgets.indexOfFirst { it.isOn() }.takeIf { it >= 0 })
            }
            is PDChoice -> {
                val exports = field.optionsExportValues
                val labels = field.optionsDisplayValues
                kind = FieldKind.Choice(
                    options = exports.mapIndexed { i, v -> ChoiceOption(v, labels.getOrNull(i)?.takeIf { it.isNotBlank() } ?: v) },
                    editable = field is PDComboBox && field.isEdit,
                    multiple = field.isMultiSelect,
                )
                value = FieldValue.Choice(field.value)
            }
            is PDSignatureField -> {
                // Already signed digitally: leave it alone.
                if (field.cosObject.getDictionaryObject(COSName.V) != null) return null
                kind = FieldKind.Signature
                value = FieldValue.None
            }
            else -> return null
        }
        val widgets = field.widgets.mapIndexedNotNull { index, widget -> place(index, widget, doc, pages, pageOf) }
        if (widgets.isEmpty()) return null
        val name = field.fullyQualifiedName.orEmpty()
        val label = field.alternateFieldName?.trim()?.takeIf { it.isNotEmpty() }
            ?: field.partialName?.trim()?.takeIf { it.isNotEmpty() }
            ?: "Field ${id + 1}"
        return FormField(id, name, label, kind, widgets, value)
    }

    private fun place(
        index: Int,
        widget: PDAnnotationWidget,
        doc: PDDocument,
        pages: List<PageGeometry>,
        pageOf: Map<COSDictionary, Int>,
    ): Widget? {
        if (widget.isHidden || widget.isNoView) return null
        val rect = widget.rectangle ?: return null
        val page = pageOf[widget.cosObject] ?: widget.page?.let { doc.pages.indexOf(it) } ?: return null
        val geometry = pages.getOrNull(page) ?: return null
        val box = geometry.toShown(rect.lowerLeftX, rect.lowerLeftY, rect.upperRightX, rect.upperRightY)
        if (box.width < 2f || box.height < 2f) return null
        return Widget(index, page, box)
    }

    private fun PDAnnotationWidget.isOn(): Boolean {
        val state = appearanceState ?: return false
        return state != COSName.Off
    }

    /** The name a widget's "on" look goes by, such as "Yes" or "Choice2". */
    private fun PDAnnotationWidget.onState(): String? =
        appearance?.normalAppearance?.takeIf { it.isSubDictionary }?.subDictionary?.keys
            ?.firstOrNull { it != COSName.Off }?.name

    /**
     * Writes [values] into the form's fields and draws [placed] text, ticks and signatures onto the pages of [doc].
     * [fields] is what [read] found in the same file. [unicodeFont] opens a font file for letters the form's own
     * font and the standard PDF font can't show. Returns what couldn't be written; if anything, [doc] must not be
     * saved.
     */
    fun write(
        doc: PDDocument,
        fields: List<FormField>,
        values: Map<Int, FieldValue>,
        placed: List<Placed>,
        unicodeFont: () -> InputStream,
    ): List<FillProblem> {
        val problems = mutableListOf<FillProblem>()
        if (values.isNotEmpty()) problems += fillFields(doc, fields, values, unicodeFont)
        problems += drawPlaced(doc, placed, unicodeFont)
        return problems
    }

    private fun fillFields(
        doc: PDDocument,
        fields: List<FormField>,
        values: Map<Int, FieldValue>,
        unicodeFont: () -> InputStream,
    ): List<FillProblem> {
        val acroForm = doc.documentCatalog.acroForm ?: return fields.filter { it.id in values }.map { FillProblem.FieldBroken(it.label) }
        val terminal = terminalFields(acroForm)
        val known = fields.associateBy { it.id }
        val problems = mutableListOf<FillProblem>()
        var formFont: COSName? = null
        fun formFontName(): COSName = formFont ?: run {
            // The whole font, not a part of it, so other apps can type into the field later.
            val font = unicodeFont().use { PDType0Font.load(doc, it, false) }
            val resources = acroForm.defaultResources ?: PDResources().also { acroForm.defaultResources = it }
            resources.add(font).also { formFont = it }
        }

        for ((id, value) in values.toSortedMap()) {
            val info = known[id] ?: continue
            val field = terminal.getOrNull(id)
            if (field == null || field.fullyQualifiedName.orEmpty() != info.name) {
                problems += FillProblem.FieldBroken(info.label)
                continue
            }
            try {
                when (value) {
                    is FieldValue.Text -> withFontFallback(field, acroForm, ::formFontName) {
                        (field as PDTextField).value = value.text
                    }
                    is FieldValue.Toggle -> {
                        val box = field as PDCheckBox
                        if (value.on) box.check() else box.unCheck()
                    }
                    is FieldValue.Radio -> pickRadio(field as PDRadioButton, value.picked)
                    is FieldValue.Choice -> withFontFallback(field, acroForm, ::formFontName) {
                        val choice = field as PDChoice
                        when {
                            value.picked.isEmpty() -> choice.setValue(emptyList<String>())
                            choice.isMultiSelect -> choice.setValue(value.picked)
                            else -> choice.setValue(value.picked.first())
                        }
                    }
                    FieldValue.None -> Unit
                }
            } catch (_: LettersMissing) {
                problems += FillProblem.FieldLetters(info.label)
            } catch (_: Exception) {
                problems += FillProblem.FieldBroken(info.label)
            }
        }
        // A form that also carries XFA data would show that, not the new values, in apps that read XFA.
        if (problems.isEmpty() && acroForm.hasXFA()) acroForm.xfa = null
        return problems
    }

    private class LettersMissing : Exception()

    /**
     * Draws every field's look into its page and removes the fields, so the answers are plain page content. Fields
     * already carry a look for their value (see [withFontFallback]), so nothing is redrawn here.
     */
    fun flatten(doc: PDDocument) {
        val acroForm = doc.documentCatalog.acroForm ?: return
        if (acroForm.fields.isEmpty()) return
        // The library scales each look to its field's box by dividing by the look's own size. Some forms carry looks
        // with no size (often for an empty or "off" state), which would stop it, so those get the size of their box.
        for (field in acroForm.fieldTree) {
            if (field !is PDTerminalField) continue
            for (widget in field.widgets) {
                val look = widget.normalAppearanceStream ?: continue
                val box = look.bBox
                if (box == null || box.width <= 0f || box.height <= 0f) {
                    val rect = widget.rectangle
                    look.bBox = PDRectangle(maxOf(rect?.width ?: 1f, 1f), maxOf(rect?.height ?: 1f, 1f))
                }
            }
        }
        acroForm.flatten()
    }

    /**
     * Runs [set], which fills in [field]. If the form's font can't show some letters, the field switches to
     * PageWright's own font and [set] runs again; if that can't show them either, [LettersMissing] is thrown.
     */
    private fun withFontFallback(field: PDTerminalField, acroForm: PDAcroForm, fontName: () -> COSName, set: () -> Unit) {
        try {
            set()
            if (acroForm.needAppearances) acroForm.refreshAppearances(listOf(field))
            return
        } catch (_: IllegalArgumentException) {
            // A letter the form's font has no shape for: try PageWright's own font below.
        }
        val text = field as? PDVariableText ?: throw LettersMissing()
        try {
            text.defaultAppearance = withFont(text.defaultAppearance ?: acroForm.defaultAppearance, fontName().name)
            set()
            if (acroForm.needAppearances) acroForm.refreshAppearances(listOf(field))
        } catch (_: IllegalArgumentException) {
            throw LettersMissing()
        }
    }

    private fun pickRadio(field: PDRadioButton, picked: Int?) {
        val widgets = field.widgets
        if (picked == null) {
            field.value = COSName.Off.name
            return
        }
        val widget = widgets.getOrNull(picked) ?: throw IOException("No such button")
        val exports = field.exportValues
        val value = if (exports.size == widgets.size) exports[picked] else widget.onState()
        try {
            field.value = value ?: throw IOException("Button has no on look")
        } catch (_: IllegalArgumentException) {
            // Some forms name their buttons in ways PdfBox doesn't expect: set the button's look directly.
            val on = widget.onState() ?: throw IOException("Button has no on look")
            field.cosObject.setName(COSName.V, on)
            widgets.forEachIndexed { i, w -> w.setAppearanceState(if (i == picked) on else COSName.Off.name) }
        }
    }

    private fun drawPlaced(doc: PDDocument, placed: List<Placed>, unicodeFont: () -> InputStream): List<FillProblem> {
        if (placed.isEmpty()) return emptyList()
        val problems = mutableListOf<FillProblem>()
        var textFont: PDFont? = null
        fun unicode(): PDFont = textFont ?: unicodeFont().use { PDType0Font.load(doc, it, true) }.also { textFont = it }

        for ((index, items) in placed.groupBy { it.page }.toSortedMap()) {
            if (index !in 0 until doc.numberOfPages) continue
            val page = doc.getPage(index)
            val geometry = geometry(page)
            // Work out every font first, so nothing is drawn on a page that has a problem.
            val fonts = items.filterIsInstance<Written>().associate { item ->
                val lines = printableLines(item.text)
                item.id to when {
                    canShow(PDType1Font.HELVETICA, lines) -> PDType1Font.HELVETICA
                    canShow(unicode(), lines) -> unicode()
                    else -> null
                }
            }
            if (fonts.values.any { it == null }) {
                problems += FillProblem.TextLetters(index)
                continue
            }
            PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { out ->
                out.saveGraphicsState()
                val m = geometry.shownToPage()
                out.transform(Matrix(m[0], m[1], m[2], m[3], m[4], m[5]))
                // See-through colours, for highlights, came with version 1.4 of the PDF format.
                if (items.any { it is PlacedHighlight } && doc.version < 1.4f) doc.version = 1.4f
                for (item in items) {
                    out.setStrokingColor(0f)
                    out.setNonStrokingColor(0f)
                    when (item) {
                        is PlacedHighlight -> drawHighlight(out, item, geometry.height)
                        is PlacedDrawing -> {
                            out.setStrokingColor(red(item.rgb), green(item.rgb), blue(item.rgb))
                            drawPath(out, item.path(), item.line, geometry.height)
                        }
                        is PlacedNote -> drawNote(out, item, fonts.getValue(item.id)!!, geometry.height)
                        is PlacedText -> drawText(out, item, fonts.getValue(item.id)!!, geometry.height)
                        is PlacedTick -> drawPath(out, Marks.tick.map { it.scaled(item.x, item.y, item.size) }, item.size * Marks.TICK_LINE, geometry.height)
                        is PlacedSignature -> item.ink.paths(item.x, item.y, item.width).forEach { path ->
                            drawPath(out, path, item.ink.line * item.width, geometry.height)
                        }
                    }
                }
                out.restoreGraphicsState()
            }
        }
        return problems
    }

    private fun canShow(font: PDFont, lines: List<String>): Boolean = try {
        lines.forEach { font.encode(it) }
        true
    } catch (_: IllegalArgumentException) {
        false
    } catch (_: IOException) {
        false
    }

    private fun red(rgb: Int) = (rgb shr 16 and 0xFF) / 255f
    private fun green(rgb: Int) = (rgb shr 8 and 0xFF) / 255f
    private fun blue(rgb: Int) = (rgb and 0xFF) / 255f

    /** Colours the words the way a real marker does, so what is dark stays dark, or draws the line under or through them. */
    private fun drawHighlight(out: PDPageContentStream, item: PlacedHighlight, pageHeight: Float) {
        out.saveGraphicsState()
        if (item.style == MarkStyle.HIGHLIGHT) out.setGraphicsStateParameters(PDExtendedGraphicsState().apply { blendMode = BlendMode.MULTIPLY })
        out.setNonStrokingColor(red(item.rgb), green(item.rgb), blue(item.rgb))
        item.boxes.map(item.style::of).forEach { out.addRect(it.left, pageHeight - it.bottom, it.width, it.height) }
        out.fill()
        out.restoreGraphicsState()
    }

    private fun drawNote(out: PDPageContentStream, item: PlacedNote, font: PDFont, pageHeight: Float) {
        val box = item.box
        out.setNonStrokingColor(red(PlacedNote.PAPER), green(PlacedNote.PAPER), blue(PlacedNote.PAPER))
        out.setStrokingColor(red(PlacedNote.EDGE), green(PlacedNote.EDGE), blue(PlacedNote.EDGE))
        out.setLineWidth(0.75f)
        out.addRect(box.left, pageHeight - box.bottom, box.width, box.height)
        out.fillAndStroke()
        out.setNonStrokingColor(0f)
        val room = PlacedNote.WIDTH - PlacedNote.PADDING * 2
        out.beginText()
        item.lines.forEachIndexed { i, line ->
            if (line.isEmpty()) return@forEachIndexed
            val wide = font.getStringWidth(line) / 1000f * PlacedNote.SIZE
            out.setFont(font, if (wide > room) PlacedNote.SIZE * room / wide else PlacedNote.SIZE)
            val baseline = item.y + PlacedNote.PADDING + (TextLayout.BASELINE + i * TextLayout.LINE_HEIGHT) * PlacedNote.SIZE
            out.setTextMatrix(Matrix.getTranslateInstance(item.x + PlacedNote.PADDING, pageHeight - baseline))
            out.showText(line)
        }
        out.endText()
    }

    private fun drawText(out: PDPageContentStream, item: PlacedText, font: PDFont, pageHeight: Float) {
        out.beginText()
        out.setFont(font, item.size)
        printableLines(item.text).forEachIndexed { i, line ->
            val baseline = item.y + (TextLayout.BASELINE + i * TextLayout.LINE_HEIGHT) * item.size
            out.setTextMatrix(Matrix.getTranslateInstance(item.x, pageHeight - baseline))
            if (line.isNotEmpty()) out.showText(line)
        }
        out.endText()
    }

    /** Draws [steps], measured on the shown page with y going down, as a round-ended line [width] thick. */
    private fun drawPath(out: PDPageContentStream, steps: List<PathStep>, width: Float, pageHeight: Float) {
        if (steps.isEmpty()) return
        out.setLineWidth(width)
        out.setLineCapStyle(1)
        out.setLineJoinStyle(1)
        for (step in steps) {
            when (step) {
                is PathStep.MoveTo -> out.moveTo(step.x, pageHeight - step.y)
                is PathStep.LineTo -> out.lineTo(step.x, pageHeight - step.y)
                is PathStep.CubicTo -> out.curveTo(
                    step.x1, pageHeight - step.y1,
                    step.x2, pageHeight - step.y2,
                    step.x, pageHeight - step.y,
                )
            }
        }
        out.stroke()
    }
}

/** [this] step of a shape drawn in a 1 × 1 square, moved to ([x], [y]) and made [size] big. */
fun PathStep.scaled(x: Float, y: Float, size: Float): PathStep = when (this) {
    is PathStep.MoveTo -> PathStep.MoveTo(x + this.x * size, y + this.y * size)
    is PathStep.LineTo -> PathStep.LineTo(x + this.x * size, y + this.y * size)
    is PathStep.CubicTo -> PathStep.CubicTo(
        x + x1 * size, y + y1 * size, x + x2 * size, y + y2 * size, x + this.x * size, y + this.y * size,
    )
}

/** The lines of typed text, without tabs or other invisible characters a PDF font can't show. */
fun printableLines(text: String): List<String> =
    text.replace("\r\n", "\n").replace('\t', ' ').split('\n').map { line -> line.filter { it >= ' ' && it != '\u007F' } }

/**
 * The font size in a form field's default appearance, such as 9 in "/Helv 9 Tf 0 g". 0 means the text should fit the
 * box; so does an appearance without a size.
 */
fun fontSize(defaultAppearance: String?): Float {
    val match = Regex("""([0-9]*\.?[0-9]+)\s+Tf""").find(defaultAppearance ?: return 0f) ?: return 0f
    return match.groupValues[1].toFloatOrNull()?.takeIf { it.isFinite() && it >= 0f } ?: 0f
}

/**
 * [defaultAppearance] with its font changed to [fontName], keeping its size and colour. An appearance without a
 * font gets one, sized to fit the box.
 */
fun withFont(defaultAppearance: String?, fontName: String): String {
    val da = defaultAppearance.orEmpty()
    val tf = Regex("""/[^\s/\[\]()<>{}%]+\s+([0-9]*\.?[0-9]+)\s+Tf""")
    return if (tf.containsMatchIn(da)) {
        tf.replace(da) { "/$fontName ${it.groupValues[1]} Tf" }
    } else {
        "/$fontName 0 Tf ${da.ifBlank { "0 g" }}".trim()
    }
}
