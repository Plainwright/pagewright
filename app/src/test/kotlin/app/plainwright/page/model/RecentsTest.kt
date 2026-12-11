package app.plainwright.page.model

import app.plainwright.page.data.RecentFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecentsTest {
    private fun file(
        uri: String,
        opened: Long,
        name: String = uri,
        page: Int = 0,
        pages: Int? = null,
        starred: Boolean = false,
    ) = RecentFile(uri = uri, name = name, size = 1000, pageCount = pages, lastOpened = opened, lastPage = page, starred = starred)

    @Test
    fun lastOpenedComesFirst() {
        val list = Recents.arrange(listOf(file("a", 1), file("c", 3), file("b", 2)))
        assertEquals(listOf("c", "b", "a"), list.map { it.uri })
    }

    @Test
    fun filesOpenedAtTheSameMomentGoByName() {
        val list = Recents.arrange(listOf(file("1", 5, "zebra.pdf"), file("2", 5, "Apple.pdf"), file("3", 5, "mango.pdf")))
        assertEquals(listOf("Apple.pdf", "mango.pdf", "zebra.pdf"), list.map { it.name })
    }

    @Test
    fun aFileIsListedOnceWithItsNewestRow() {
        val list = Recents.arrange(listOf(file("a", 1, page = 2), file("b", 2), file("a", 9, page = 7)))
        assertEquals(listOf("a", "b"), list.map { it.uri })
        assertEquals(7, list.first().lastPage)
    }

    @Test
    fun theOldestFallOffPastTheLimit() {
        val files = (1..Recents.MAX + 3).map { file("f$it", it.toLong()) }
        assertEquals(listOf("f3", "f2", "f1"), Recents.overflow(files).map { it.uri })
    }

    @Test
    fun starredFilesNeverFallOff() {
        val old = file("old", 0, starred = true)
        val files = listOf(old) + (1..Recents.MAX + 1).map { file("f$it", it.toLong()) }
        val gone = Recents.overflow(files).map { it.uri }
        assertEquals(listOf("f1"), gone)
    }

    @Test
    fun theStarredTabShowsOnlyStarredFiles() {
        val files = listOf(file("a", 1, starred = true), file("b", 2), file("c", 3, starred = true))
        assertEquals(listOf("c", "a"), Recents.visible(files, starredOnly = true, query = "").map { it.uri })
        assertEquals(listOf("c", "b", "a"), Recents.visible(files, starredOnly = false, query = "").map { it.uri })
    }

    @Test
    fun searchMatchesPartOfTheNameInAnyCase() {
        val files = listOf(file("1", 1, "Lease agreement.pdf"), file("2", 2, "Invoice March.pdf"), file("3", 3, "lease notes.pdf"))
        assertEquals(listOf("3", "1"), Recents.visible(files, starredOnly = false, query = "  LEASE ").map { it.uri })
        assertTrue(Recents.visible(files, starredOnly = false, query = "tax").isEmpty())
        assertEquals(listOf("1"), Recents.visible(files.map { it.copy(starred = it.uri == "1") }, starredOnly = true, query = "lease").map { it.uri })
    }

    @Test
    fun nothingFallsOffAShortList() {
        assertTrue(Recents.overflow(listOf(file("a", 1), file("b", 2))).isEmpty())
    }

    @Test
    fun openingAgainKeepsThePlaceAndRefreshesTheRest() {
        val before = file("a", 1, name = "old.pdf", page = 4, pages = 10)
        val after = Recents.opened(before, "a", "new.pdf", size = null, now = 50)
        assertEquals("new.pdf", after.name)
        assertEquals(1000L, after.size) // unknown size keeps the old one
        assertEquals(50L, after.lastOpened)
        assertEquals(4, after.lastPage)
        assertEquals(10, after.pageCount)
    }

    @Test
    fun openingAgainKeepsTheStar() {
        val before = file("a", 1, starred = true)
        assertTrue(Recents.opened(before, "a", "a.pdf", size = 5, now = 9).starred)
    }

    @Test
    fun openingForTheFirstTimeStartsAtTheTop() {
        val first = Recents.opened(null, "a", "a.pdf", size = 2048, now = 7)
        assertEquals(0, first.lastPage)
        assertNull(first.pageCount)
        assertEquals(2048L, first.size)
    }

    @Test
    fun filesWithoutANameGetOneFromTheirAddress() {
        assertEquals("report.pdf", fallbackName("primary:Download/report.pdf"))
        assertEquals("report.pdf", fallbackName("report.pdf"))
        assertEquals("Document.pdf", fallbackName(null))
        assertEquals("Document.pdf", fallbackName(""))
    }

    @Test
    fun aSavedCopyKeepsTheNameAndEndsInPdf() {
        assertEquals("Lease.pdf", copyName("Lease.pdf"))
        assertEquals("SCAN.PDF", copyName("SCAN.PDF"))
        assertEquals("Invoice 42.pdf", copyName("Invoice 42"))
        assertEquals("notes.pdf.pdf", copyName("notes.pdf.pdf"))
        assertEquals("Document.pdf", copyName("   "))
    }
}
