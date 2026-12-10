package app.plainwright.page.model

import app.plainwright.page.data.RecentFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecentsTest {
    private fun file(uri: String, opened: Long, name: String = uri, page: Int = 0, pages: Int? = null) =
        RecentFile(uri = uri, name = name, size = 1000, pageCount = pages, lastOpened = opened, lastPage = page)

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
    fun theListStopsAtTheLimitAndTheOldestFallOff() {
        val files = (1..Recents.MAX + 3).map { file("f$it", it.toLong()) }
        val list = Recents.arrange(files)
        assertEquals(Recents.MAX, list.size)
        assertEquals("f${Recents.MAX + 3}", list.first().uri)
        assertEquals(listOf("f3", "f2", "f1"), Recents.overflow(files).sortedByDescending { it.lastOpened }.map { it.uri })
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
}
