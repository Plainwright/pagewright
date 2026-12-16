package app.plainwright.page.fill

import android.content.res.AssetManager
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.FontMappers
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationWidget
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAppearanceDictionary
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAppearanceStream
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDAcroForm
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDCheckBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDComboBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDRadioButton
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDSignatureField
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDTextField
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import java.io.File
import java.io.InputStream
import java.util.Properties

/** The real PDF library, ready to run in plain unit tests, and the PDFs the tests fill in. */
object TestPdfs {
    private var ready = false

    /**
     * The library reads its font tables from the app's assets. Unit tests have no Android, so a stand-in asset
     * manager serves the same files from the merged assets the build prepared for the tests.
     */
    fun init() {
        if (ready) return
        val props = Properties()
        val config = TestPdfs::class.java.classLoader!!.getResourceAsStream("com/android/tools/test_config.properties")
            ?: error("Unit tests need android.testOptions.unitTests.isIncludeAndroidResources = true")
        config.use { props.load(it) }
        val assets = File(props.getProperty("android_merged_assets"))
        val manager = mock(AssetManager::class.java)
        `when`(manager.open(anyString())).thenAnswer { File(assets, it.getArgument<String>(0)).inputStream() }
        PDFBoxResourceLoader::class.java.getDeclaredField("ASSET_MANAGER").apply { isAccessible = true }.set(null, manager)
        FontMappers.set(BundledFontMapper())
        ready = true
    }

    val unicodeFont: () -> InputStream = { PDFBoxResourceLoader.getStream(PdfBoxSetup.UNICODE_FONT) }

    /** Field rectangles on the A4 page (595 × 842 points), in the page's own coordinates. */
    val nameRect = PDRectangle(50f, 700f, 200f, 20f)
    val agreeRect = PDRectangle(50f, 660f, 14f, 14f)
    val colourRect = PDRectangle(50f, 620f, 120f, 18f)
    val signRect = PDRectangle(300f, 100f, 200f, 50f)
    fun sizeRect(i: Int) = PDRectangle(50f + 40f * i, 580f, 14f, 14f)

    /**
     * A one-page A4 form with a text field "Full name", a tick box "agree", round buttons "size" (S, M, L), a drop-down
     * "colour" and an empty signature field. [prepare] can change the form before it is saved.
     */
    fun form(file: File, rotation: Int = 0, prepare: (PDDocument, PDAcroForm) -> Unit = { _, _ -> }) {
        PDDocument().use { doc ->
            val page = PDPage(PDRectangle.A4)
            page.rotation = rotation
            doc.addPage(page)
            val form = PDAcroForm(doc)
            doc.documentCatalog.acroForm = form
            form.defaultResources = PDResources().apply { put(COSName.getPDFName("Helv"), PDType1Font.HELVETICA) }
            form.defaultAppearance = "/Helv 0 Tf 0 g"

            val name = PDTextField(form)
            name.partialName = "name"
            name.alternateFieldName = "Full name"
            name.defaultAppearance = "/Helv 12 Tf 0 g"
            attach(page, name.widgets[0], nameRect)
            form.fields.add(name)

            val agree = PDCheckBox(form)
            agree.partialName = "agree"
            attach(page, agree.widgets[0], agreeRect)
            onOff(doc, agree.widgets[0], "Yes")
            form.fields.add(agree)

            val size = PDRadioButton(form)
            size.partialName = "size"
            size.widgets = listOf("S", "M", "L").mapIndexed { i, on ->
                PDAnnotationWidget().also {
                    it.cosObject.setItem(COSName.PARENT, size.cosObject)
                    attach(page, it, sizeRect(i))
                    onOff(doc, it, on)
                }
            }
            form.fields.add(size)

            val colour = PDComboBox(form)
            colour.partialName = "colour"
            colour.defaultAppearance = "/Helv 10 Tf 0 g"
            colour.setOptions(listOf("red", "green", "blue"), listOf("Red", "Green", "Blue"))
            attach(page, colour.widgets[0], colourRect)
            form.fields.add(colour)

            val sign = PDSignatureField(form)
            sign.partialName = "signature"
            attach(page, sign.widgets[0], signRect)
            form.fields.add(sign)

            prepare(doc, form)
            doc.save(file)
        }
    }

    /** A plain page with no form at all, like a scanned paper form. */
    fun plain(file: File, rotation: Int = 0) {
        PDDocument().use { doc ->
            doc.addPage(PDPage(PDRectangle.LETTER).also { it.rotation = rotation })
            doc.save(file)
        }
    }

    private fun attach(page: PDPage, widget: PDAnnotationWidget, rect: PDRectangle) {
        widget.rectangle = rect
        widget.page = page
        page.annotations.add(widget)
    }

    /** Gives a tick box or round button its two looks, [on] and Off, as real forms have. */
    private fun onOff(doc: PDDocument, widget: PDAnnotationWidget, on: String) {
        fun look() = PDAppearanceStream(doc).apply { bBox = PDRectangle(widget.rectangle.width, widget.rectangle.height) }
        val normal = COSDictionary()
        normal.setItem(COSName.getPDFName(on), look())
        normal.setItem(COSName.Off, look())
        widget.appearance = PDAppearanceDictionary().apply { cosObject.setItem(COSName.N, normal) }
        widget.setAppearanceState(COSName.Off.name)
    }
}
