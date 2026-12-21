package app.plainwright.page.fill

import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDCheckBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDComboBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDRadioButton
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDTextField
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDTerminalField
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

/** Fill & sign with the real PDF library: reading forms, filling them in, and drawing on pages. */
class FormFillingTest {
    @get:Rule val temp = TemporaryFolder()

    private lateinit var original: File
    private lateinit var out: File

    @Before fun setUp() {
        TestPdfs.init()
        original = temp.newFile("form.pdf")
        out = File(temp.root, "filled.pdf")
    }

    private fun open(file: File = original): FormContent {
        val opened = FillFile.open(file)
        assertTrue("expected the PDF to open, got $opened", opened is Opened.Ready)
        return (opened as Opened.Ready).content
    }

    private fun FormContent.field(label: String) = fields.single { it.label == label }

    private fun build(content: FormContent, values: Map<Int, FieldValue> = emptyMap(), placed: List<Placed> = emptyList()): Built =
        FillFile.build(original, out, content, values, placed, TestPdfs.unicodeFont)

    private fun <T> result(read: (PDDocument) -> T): T = PDDocument.load(out).use(read)

    private fun PDDocument.terminal(name: String) =
        documentCatalog.acroForm.fieldTree.filterIsInstance<PDTerminalField>().single { it.partialName == name }

    @Test fun readsEveryKindOfField() {
        TestPdfs.form(original)
        val content = open()

        assertEquals(1, content.pages.size)
        assertEquals(595f, content.pages[0].width, 1f)
        assertEquals(842f, content.pages[0].height, 1f)
        assertEquals(listOf("Full name", "agree", "size", "colour", "signature"), content.fields.map { it.label })

        val name = content.field("Full name")
        assertEquals(FieldKind.Text(multiline = false, maxLength = null, fontSize = 12f, align = 0), name.kind)
        assertEquals(FieldValue.Text(""), name.value)
        // 700 to 720 up from the bottom of an A4 page (841.89 points high) is about 122 to 142 down from its top.
        val box = name.widgets.single().box
        assertEquals(50f, box.left, 0.01f)
        assertEquals(121.89f, box.top, 0.01f)
        assertEquals(200f, box.width, 0.01f)
        assertEquals(20f, box.height, 0.01f)

        assertEquals(FieldKind.Toggle, content.field("agree").kind)
        assertEquals(FieldValue.Toggle(false), content.field("agree").value)

        val size = content.field("size")
        assertEquals(FieldKind.Radio, size.kind)
        assertEquals(listOf(0, 1, 2), size.widgets.map { it.index })
        assertEquals(FieldValue.Radio(null), size.value)

        val colour = content.field("colour").kind as FieldKind.Choice
        assertEquals(listOf(ChoiceOption("red", "Red"), ChoiceOption("green", "Green"), ChoiceOption("blue", "Blue")), colour.options)
        assertFalse(colour.multiple)

        assertEquals(FieldKind.Signature, content.field("signature").kind)
        assertFalse(content.fieldsUnsupported)
        assertFalse(content.digitallySigned)
    }

    @Test fun fillsTextTicksRoundButtonsAndDropDowns() {
        TestPdfs.form(original)
        val content = open()
        val before = SafeSave.digest(original)

        val built = build(
            content,
            values = mapOf(
                content.field("Full name").id to FieldValue.Text("Ada Lovelace"),
                content.field("agree").id to FieldValue.Toggle(true),
                content.field("size").id to FieldValue.Radio(1),
                content.field("colour").id to FieldValue.Choice(listOf("green")),
            ),
        )

        assertEquals(Built.Ready(out), built)
        result { doc ->
            val name = doc.terminal("name") as PDTextField
            assertEquals("Ada Lovelace", name.value)
            // The new value has its own look, so apps that only show looks (as Android's PDF viewer does) show it too.
            val look = name.widgets[0].appearance.normalAppearance.appearanceStream
            assertTrue(String(look.contentStream.createInputStream().readBytes()).contains("Ada Lovelace"))

            assertTrue((doc.terminal("agree") as PDCheckBox).isChecked)
            val size = doc.terminal("size") as PDRadioButton
            assertEquals("M", size.value)
            assertEquals(listOf(COSName.Off, COSName.getPDFName("M"), COSName.Off), size.widgets.map { it.appearanceState })
            assertEquals(listOf("green"), (doc.terminal("colour") as PDComboBox).value)
        }
        // The file Fill & sign opened is only ever read.
        assertTrue(before.contentEquals(SafeSave.digest(original)))
    }

    // The library's flattening measures each field with Android's graphics classes, which these tests only have as
    // empty stand-ins, so it can't run here; these check that a copy goes through it, and what happens if it fails.
    @Test fun aCopyIsFlattenedBeforeItIsSaved() {
        TestPdfs.form(original)
        val content = open()
        val values = mapOf(content.field("Full name").id to FieldValue.Text("Ada Lovelace"))
        var flattened = false

        val built = FillFile.build(original, out, content, values, emptyList(), TestPdfs.unicodeFont, flatten = true) { doc ->
            // What flattening leaves behind: the answers stay, the form's fields are gone.
            assertEquals("Ada Lovelace", (doc.terminal("name") as PDTextField).value)
            doc.documentCatalog.acroForm.fields = emptyList()
            flattened = true
        }

        assertEquals(Built.Ready(out), built)
        assertTrue(flattened)
        result { doc -> assertTrue(doc.documentCatalog.acroForm.fields.isEmpty()) }
    }

    @Test fun aCopyThatCantBeFlattenedIsStillSavedWithItsFields() {
        TestPdfs.form(original)
        val content = open()
        val values = mapOf(content.field("Full name").id to FieldValue.Text("Ada Lovelace"))

        val built = FillFile.build(original, out, content, values, emptyList(), TestPdfs.unicodeFont, flatten = true) {
            throw IllegalArgumentException("can't flatten this one")
        }

        assertEquals(Built.Ready(out), built)
        result { doc -> assertEquals("Ada Lovelace", (doc.terminal("name") as PDTextField).value) }
    }

    @Test fun savingIntoTheFileKeepsTheFieldsEditable() {
        TestPdfs.form(original)
        val content = open()

        val built = build(content, values = mapOf(content.field("Full name").id to FieldValue.Text("Ada Lovelace")))

        assertEquals(Built.Ready(out), built)
        result { doc ->
            assertEquals("Ada Lovelace", (doc.terminal("name") as PDTextField).value)
            assertTrue(doc.getPage(0).annotations.any { it.subtype == "Widget" })
        }
    }

    @Test fun filledValuesReadBackAsTheNewStartingPoint() {
        TestPdfs.form(original)
        val content = open()
        build(content, values = mapOf(content.field("agree").id to FieldValue.Toggle(true), content.field("size").id to FieldValue.Radio(2)))

        val again = open(out)
        assertEquals(FieldValue.Toggle(true), again.field("agree").value)
        assertEquals(FieldValue.Radio(2), again.field("size").value)
    }

    @Test fun clearingFieldsWorks() {
        TestPdfs.form(original)
        val first = open()
        build(first, values = mapOf(first.field("agree").id to FieldValue.Toggle(true), first.field("colour").id to FieldValue.Choice(listOf("red"))))
        out.copyTo(original, overwrite = true)

        val content = open()
        assertEquals(Built.Ready(out), build(content, values = mapOf(content.field("agree").id to FieldValue.Toggle(false), content.field("colour").id to FieldValue.Choice(emptyList()))))
        result { doc ->
            assertFalse((doc.terminal("agree") as PDCheckBox).isChecked)
            assertEquals(emptyList<String>(), (doc.terminal("colour") as PDComboBox).value)
        }
    }

    @Test fun lettersTheFormsFontLacksUsePageWrightsFont() {
        TestPdfs.form(original)
        val content = open()

        val built = build(content, values = mapOf(content.field("Full name").id to FieldValue.Text("Αθηνά Ζαχαρίου")))

        assertEquals(Built.Ready(out), built)
        result { doc ->
            assertEquals("Αθηνά Ζαχαρίου", (doc.terminal("name") as PDTextField).value)
            // PageWright's own font joined the form's fonts.
            assertTrue(doc.documentCatalog.acroForm.defaultResources.fontNames.any { it.name.startsWith("F") })
        }
    }

    @Test fun lettersNoFontCanShowAreReportedAndNothingIsSaved() {
        TestPdfs.form(original)
        val content = open()

        val built = build(content, values = mapOf(content.field("Full name").id to FieldValue.Text("山田花子")))

        assertEquals(Built.Problems(listOf(FillProblem.FieldLetters("Full name"))), built)
        assertFalse(out.exists())
    }

    @Test fun formsThatAskViewersToDrawFieldsStillGetLooks() {
        TestPdfs.form(original) { _, form -> form.setNeedAppearances(true) }
        val content = open()

        build(content, values = mapOf(content.field("Full name").id to FieldValue.Text("Grace Hopper")))

        result { doc ->
            val look = (doc.terminal("name") as PDTextField).widgets[0].appearance.normalAppearance.appearanceStream
            assertTrue(String(look.contentStream.createInputStream().readBytes()).contains("Grace Hopper"))
        }
    }

    @Test fun xfaDataIsDroppedOnceFieldsChange() {
        TestPdfs.form(original) { _, form -> form.cosObject.setString(COSName.getPDFName("XFA"), "<xdp:xdp/>") }
        val content = open()

        build(content, values = mapOf(content.field("agree").id to FieldValue.Toggle(true)))

        result { doc -> assertFalse(doc.documentCatalog.acroForm.hasXFA()) }
    }

    @Test fun textTicksAndSignaturesAreDrawnOnThePage() {
        TestPdfs.plain(original)
        val content = open()
        assertTrue(content.fields.isEmpty())
        val ink = Ink(listOf(listOf(InkPoint(0f, 0.1f), InkPoint(0.5f, 0.3f), InkPoint(1f, 0.1f))), aspect = 0.4f, line = 0.02f)

        val built = build(
            content,
            placed = listOf(
                PlacedText(1, 0, x = 72f, y = 100f, text = "Signed in Addis Ababa\nwith thanks"),
                PlacedTick(2, 0, x = 72f, y = 200f),
                PlacedSignature(3, 0, x = 300f, y = 600f, width = 150f, ink = ink),
            ),
        )

        assertEquals(Built.Ready(out), built)
        result { doc ->
            val text = PDFTextStripper().getText(doc)
            assertTrue(text, text.contains("Signed in Addis Ababa"))
            assertTrue(text, text.contains("with thanks"))
            val drawn = String(doc.getPage(0).contents.readBytes())
            // Round-ended lines, and the signature's curves.
            assertTrue(drawn.contains(" J"))
            assertTrue(drawn.contains(" c"))
        }
    }

    @Test fun textOnATurnedPageStaysUpright() {
        TestPdfs.plain(original, rotation = 90)
        val content = open()
        assertEquals(792f, content.pages[0].width, 0.5f)
        assertEquals(612f, content.pages[0].height, 0.5f)

        build(content, placed = listOf(PlacedText(1, 0, x = 72f, y = 72f, text = "Upright")))

        result { doc ->
            val stripper = object : PDFTextStripper() {
                val angles = mutableListOf<Float>()
                override fun writeString(text: String, positions: MutableList<com.tom_roush.pdfbox.text.TextPosition>) {
                    positions.forEach { angles += it.dir }
                    super.writeString(text, positions)
                }
            }
            assertTrue(stripper.getText(doc).contains("Upright"))
            // In the page's own coordinates the text runs up the page, which its quarter turn clockwise shows as
            // left to right.
            assertTrue(stripper.angles.isNotEmpty())
            assertTrue(stripper.angles.toString(), stripper.angles.all { it == 90f })
        }
    }

    @Test fun textNoFontCanShowIsReported() {
        TestPdfs.plain(original)
        val built = build(open(), placed = listOf(PlacedText(1, 0, x = 72f, y = 72f, text = "こんにちは")))
        assertEquals(Built.Problems(listOf(FillProblem.TextLetters(0))), built)
    }

    @Test fun passwordLockedPdfsAreNotOpened() {
        PDDocument().use { doc ->
            doc.addPage(com.tom_roush.pdfbox.pdmodel.PDPage())
            doc.protect(StandardProtectionPolicy("owner", "user", AccessPermission()).apply { encryptionKeyLength = 128 })
            doc.save(original)
        }
        assertEquals(Opened.Locked, FillFile.open(original))
    }

    @Test fun protectedPdfsThatOpenWithoutPasswordAreNotChanged() {
        PDDocument().use { doc ->
            doc.addPage(com.tom_roush.pdfbox.pdmodel.PDPage())
            doc.protect(StandardProtectionPolicy("owner", "", AccessPermission()).apply { encryptionKeyLength = 128 })
            doc.save(original)
        }
        assertEquals(Opened.Locked, FillFile.open(original))
    }

    @Test fun notAPdfIsUnreadable() {
        original.writeText("This is a shopping list, not a PDF.")
        assertEquals(Opened.Unreadable, FillFile.open(original))
    }

    @Test fun signedFormsAreFlagged() {
        TestPdfs.form(original) { doc, _ ->
            val signature = com.tom_roush.pdfbox.pdmodel.interactive.digitalsignature.PDSignature()
            signature.setFilter(COSName.getPDFName("Adobe.PPKLite"))
            val field = com.tom_roush.pdfbox.pdmodel.interactive.form.PDSignatureField(doc.documentCatalog.acroForm)
            field.partialName = "signed"
            field.value = signature
            doc.documentCatalog.acroForm.fields.add(field)
        }
        val content = open()
        assertTrue(content.digitallySigned)
        // A field that already holds a digital signature can't be signed again.
        assertNull(content.fields.firstOrNull { it.label == "signed" })
        assertNotNull(content.fields.firstOrNull { it.label == "signature" })
    }
}
