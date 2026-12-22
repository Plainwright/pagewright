package app.plainwright.page.pages

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class PageListTest {
    private val five = PageList.of(source = 0, count = 5, firstId = 1)

    private fun List<PageRef>.ids() = map { it.id }

    @Test fun listsEveryPageInOrder() {
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L), five.ids())
        assertEquals(listOf(0, 1, 2, 3, 4), five.map { it.index })
        assertEquals(setOf(0), five.map { it.turn }.toSet())
    }

    @Test fun movesOnePage() {
        assertEquals(listOf(2L, 3L, 1L, 4L, 5L), PageList.move(five, 0, 2).ids())
        assertEquals(listOf(5L, 1L, 2L, 3L, 4L), PageList.move(five, 4, 0).ids())
        assertSame(five, PageList.move(five, 2, 2))
        assertSame(five, PageList.move(five, -1, 2))
        assertSame(five, PageList.move(five, 0, 5))
    }

    @Test fun movesSeveralPagesTogether() {
        assertEquals(listOf(2L, 4L, 1L, 3L, 5L), PageList.moveAll(five, setOf(4L, 2L), 0).ids())
        assertEquals(listOf(1L, 3L, 5L, 2L, 4L), PageList.moveAll(five, setOf(2L, 4L), 99).ids())
        assertSame(five, PageList.moveAll(five, emptySet(), 0))
    }

    @Test fun turnsPagesAQuarterAtATime() {
        val once = PageList.rotate(five, setOf(2L), 90)
        assertEquals(listOf(0, 90, 0, 0, 0), once.map { it.turn })
        val back = PageList.rotate(once, setOf(2L, 3L), -90)
        assertEquals(listOf(0, 0, 270, 0, 0), back.map { it.turn })
        val round = (1..4).fold(five) { pages, _ -> PageList.rotate(pages, setOf(1L), 90) }
        assertEquals(0, round.first().turn)
    }

    @Test fun normalisesAngles() {
        assertEquals(0, PageList.normalise(360))
        assertEquals(270, PageList.normalise(-90))
        assertEquals(90, PageList.normalise(450))
        assertEquals(0, PageList.normalise(45))
    }

    @Test fun deletesPagesButNeverTheLast() {
        assertEquals(listOf(1L, 4L, 5L), PageList.delete(five, setOf(2L, 3L)).ids())
        assertSame(five, PageList.delete(five, five.ids().toSet()))
    }

    @Test fun extractsInTheOrderShown() {
        val moved = PageList.move(five, 4, 0)
        assertEquals(listOf(5L, 2L), PageList.extract(moved, setOf(2L, 5L)).ids())
    }

    @Test fun namesRanges() {
        assertEquals("2-4, 7", PageList.ranges(PageList.of(0, 8, 1), setOf(2L, 3L, 4L, 7L)))
        assertEquals("1", PageList.ranges(five, setOf(1L)))
        assertEquals("1, 3, 5", PageList.ranges(five, setOf(5L, 3L, 1L)))
        assertEquals("", PageList.ranges(five, emptySet()))
    }

    @Test fun namesCopies() {
        assertEquals("Report (edited).pdf", pagesCopyName("Report.pdf", CopyKind.EDITED))
        assertEquals("Report (merged).pdf", pagesCopyName("Report.PDF", CopyKind.MERGED))
        assertEquals("Document (edited).pdf", pagesCopyName("  ", CopyKind.EDITED))
        assertEquals("Scan (page 3).pdf", pagesCopyName("Scan", CopyKind.EXTRACTED, five, setOf(3L)))
        assertEquals("Scan (pages 1-2, 4).pdf", pagesCopyName("Scan.pdf", CopyKind.EXTRACTED, five, setOf(1L, 2L, 4L)))
        val ten = PageList.of(0, 10, 1)
        assertEquals("Scan (pages 1, 3, 5).pdf", pagesCopyName("Scan.pdf", CopyKind.EXTRACTED, ten, setOf(1L, 3L, 5L)))
        assertEquals("Scan (4 pages).pdf", pagesCopyName("Scan.pdf", CopyKind.EXTRACTED, ten, setOf(1L, 3L, 5L, 7L)))
    }
}
