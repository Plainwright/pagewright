package app.plainwright.page.fill

import app.plainwright.page.pages.PageRef
import app.plainwright.page.pages.PageTools
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDTextField
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Protected PDFs with the real PDF library: unlocking them, and protecting what is saved the same way. */
class PdfLockTest {
    @get:Rule val temp = TemporaryFolder()

    private lateinit var file: File
    private lateinit var out: File

    @Before fun setUp() {
        TestPdfs.init()
        file = File(temp.root, "locked.pdf")
        out = File(temp.root, "out.pdf")
    }

    private fun rights(change: Boolean = true, copy: Boolean = true, print: Boolean = true) = AccessPermission().apply {
        setCanModify(change)
        setCanExtractContent(copy)
        setCanPrint(print)
    }

    /** The test form, opened with [user] and changed with [owner]. */
    private fun form(user: String, owner: String, rights: AccessPermission = rights(), bits: Int = 256) =
        TestPdfs.form(file) { doc, _ ->
            doc.protect(StandardProtectionPolicy(owner, user, rights).apply { encryptionKeyLength = bits })
        }

    private fun lock(result: Unlocked) = (result as Unlocked.Open).lock!!

    private fun ask(result: Unlocked) = (result as Unlocked.NeedsPassword).ask

    @Test fun unprotectedFilesAreLeftAlone() {
        TestPdfs.form(file)
        val before = file.readBytes()
        assertEquals(Unlocked.Open(null), PdfLock.unlock(file, LockedUse.CHANGE))
        assertArrayEquals(before, file.readBytes())
    }

    @Test fun asksUntilThePasswordIsRight() {
        form("secret", "boss")
        val before = file.readBytes()
        assertEquals(PasswordAsk(forChanges = false, wrong = false, opens = null), ask(PdfLock.unlock(file, LockedUse.CHANGE)))
        assertEquals(PasswordAsk(forChanges = false, wrong = true, opens = null), ask(PdfLock.unlock(file, LockedUse.CHANGE, "nope")))
        assertArrayEquals(before, file.readBytes())
        assertEquals("secret", lock(PdfLock.unlock(file, LockedUse.CHANGE, "secret")).opens)
        assertTrue(FillFile.open(file) is Opened.Ready)
        assertEquals(listOf("locked.pdf"), temp.root.list()!!.toList())
    }

    @Test fun everyKindOfPasswordProtectionUnlocks() {
        for (bits in listOf(40, 128, 256)) {
            form("secret", "boss", bits = bits)
            assertTrue("$bits bits", PdfLock.unlock(file, LockedUse.REUSE, "secret") is Unlocked.Open)
        }
    }

    @Test fun aFilledInCopyKeepsThePasswordAndTheRules() {
        form("secret", "boss", rights(print = false))
        val lock = lock(PdfLock.unlock(file, LockedUse.CHANGE, "secret"))
        val content = (FillFile.open(file) as Opened.Ready).content
        val name = content.fields.first { it.label == "Full name" }
        val made = File(temp.root, "made.pdf")
        val built = FillFile.build(
            file, made, content, mapOf(name.id to FieldValue.Text("Ada Example")), emptyList(), TestPdfs.unicodeFont,
        )
        assertTrue(built is Built.Ready)
        assertTrue(PdfLock.protect(made, out, lock))

        assertThrows(InvalidPasswordException::class.java) { PDDocument.load(out).close() }
        PDDocument.load(out, "secret").use { doc ->
            assertEquals("Ada Example", (doc.documentCatalog.acroForm.getField("name") as PDTextField).value)
            assertFalse(doc.currentAccessPermission.isOwnerPermission)
            assertFalse(doc.currentAccessPermission.canPrint())
            assertTrue(doc.currentAccessPermission.canModify())
        }
        assertFalse("Ada" in out.readText(Charsets.ISO_8859_1))
    }

    @Test fun filesProtectedAgainstChangesNeedTheOtherPassword() {
        form("secret", "boss", rights(change = false))
        val asked = ask(PdfLock.unlock(file, LockedUse.CHANGE, "secret"))
        assertEquals(PasswordAsk(forChanges = true, wrong = false, opens = "secret"), asked)
        assertEquals(asked.copy(wrong = true), ask(PdfLock.unlock(file, LockedUse.CHANGE, "nope", asked.opens)))
        assertEquals(asked.copy(wrong = true), ask(PdfLock.unlock(file, LockedUse.CHANGE, "secret", asked.opens)))

        val lock = lock(PdfLock.unlock(file, LockedUse.CHANGE, "boss", asked.opens))
        assertTrue(PdfLock.protect(file, out, lock))
        PDDocument.load(out, "secret").use { assertFalse(it.currentAccessPermission.canModify()) }
        PDDocument.load(out, "boss").use { assertTrue(it.currentAccessPermission.isOwnerPermission) }
    }

    @Test fun filesThatOpenWithoutAPasswordStillDo() {
        form("", "boss", rights(change = false))
        val asked = ask(PdfLock.unlock(file, LockedUse.CHANGE))
        assertEquals(PasswordAsk(forChanges = true, wrong = false, opens = ""), asked)
        val lock = lock(PdfLock.unlock(file, LockedUse.CHANGE, "boss", asked.opens))
        assertTrue(PdfLock.protect(file, out, lock))
        PDDocument.load(out).use {
            assertTrue(it.isEncrypted)
            assertFalse(it.currentAccessPermission.canModify())
        }
    }

    @Test fun reusingPagesAlsoNeedsLeaveToCopy() {
        form("secret", "boss", rights(copy = false))
        assertTrue(PdfLock.unlock(file, LockedUse.REUSE, "secret") is Unlocked.NeedsPassword)
        assertTrue(PdfLock.unlock(file, LockedUse.CHANGE, "secret") is Unlocked.Open)
    }

    @Test fun pagesOfAProtectedFileCanBeOrganised() {
        form("secret", "boss")
        val lock = lock(PdfLock.unlock(file, LockedUse.REUSE, "secret"))
        val made = File(temp.root, "made.pdf")
        assertTrue(PageTools.build(listOf(file), listOf(PageRef(1, 0, 0, 90)), made))
        assertTrue(PdfLock.protect(made, out, lock))
        PDDocument.load(out, "secret").use { assertEquals(90, it.getPage(0).rotation) }
    }

    @Test fun notAPdfIsUnreadable() {
        file.writeText("This is a shopping list, not a PDF.")
        assertEquals(Unlocked.Unreadable, PdfLock.unlock(file, LockedUse.CHANGE, "x"))
    }

    @Test fun passwordsNeverShowInText() {
        assertFalse("secret" in Lock("secret", "secret", 0).toString() + PasswordAsk(true, true, "secret"))
    }

    @Test fun aNewPasswordLocksAFileAndTakesOffAgain() {
        val dir = temp.newFolder()
        try {
            val plain = File(dir, "plain.pdf")
            TestPdfs.form(plain)
            assertEquals(false, PdfLock.isLocked(plain))
            val locked = File(dir, "locked.pdf")
            assertTrue(PdfLock.protect(plain, locked, PdfLock.withPassword("p\u00e4ss word")))
            assertEquals(true, PdfLock.isLocked(locked))
            assertTrue(PdfLock.unlock(File(dir, "a.pdf").also { locked.copyTo(it) }, LockedUse.REUSE) is Unlocked.NeedsPassword)
            val wrong = PdfLock.unlock(File(dir, "b.pdf").also { locked.copyTo(it) }, LockedUse.REUSE, "other")
            assertTrue((wrong as Unlocked.NeedsPassword).ask.wrong)
            val copy = File(dir, "c.pdf").also { locked.copyTo(it) }
            assertTrue(PdfLock.unlock(copy, LockedUse.REUSE, "p\u00e4ss word") is Unlocked.Open)
            assertEquals(false, PdfLock.isLocked(copy))
            assertEquals(null, PdfLock.isLocked(File(dir, "text.pdf").also { it.writeText("not a pdf") }))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun printingNeedsOnlyTheRightToPrint() {
        val dir = temp.newFolder()
        try {
            val plain = File(dir, "plain.pdf")
            TestPdfs.form(plain)
            fun locked(name: String, print: Boolean) = File(dir, name).also { out ->
                PDDocument.load(plain).use { doc ->
                    val may = AccessPermission().apply { setCanModify(false); setCanExtractContent(false); setCanPrint(print) }
                    doc.protect(StandardProtectionPolicy("owner", "", may))
                    doc.save(out)
                }
            }
            assertTrue(PdfLock.unlock(locked("a.pdf", true), LockedUse.PRINT) is Unlocked.Open)
            assertTrue(PdfLock.unlock(locked("b.pdf", true), LockedUse.REUSE) is Unlocked.NeedsPassword)
            assertTrue(PdfLock.unlock(locked("c.pdf", false), LockedUse.PRINT) is Unlocked.NeedsPassword)
        } finally {
            dir.deleteRecursively()
        }
    }
}
