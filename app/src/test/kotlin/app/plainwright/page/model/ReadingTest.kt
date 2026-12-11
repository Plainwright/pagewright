package app.plainwright.page.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ReadingTest {
    private val height = 2000

    @Test
    fun theFirstPageOnScreenIsTheOneBeingRead() {
        // Page 3 at the top, page 4 below it.
        assertEquals(2, readingPage(firstVisible = 2, visibleCount = 2, pageCount = 12, lastPageBottom = null, viewHeight = height))
    }

    @Test
    fun reachingTheBottomOfTheLastPageCountsAsReadingIt() {
        // The bottom half of page 11 and all of page 12 are on screen: the file has been read to the end.
        assertEquals(11, readingPage(firstVisible = 10, visibleCount = 2, pageCount = 12, lastPageBottom = 1990f, viewHeight = height))
        // A pixel of rounding below the edge still counts.
        assertEquals(11, readingPage(firstVisible = 10, visibleCount = 2, pageCount = 12, lastPageBottom = 2001.5f, viewHeight = height))
    }

    @Test
    fun theLastPageOnlyCountsOnceItsBottomIsOnScreen() {
        // The top of page 12 peeks in under page 11.
        assertEquals(10, readingPage(firstVisible = 10, visibleCount = 2, pageCount = 12, lastPageBottom = 3200f, viewHeight = height))
    }

    @Test
    fun aFileThatFitsOnScreenIsReadToTheEnd() {
        assertEquals(2, readingPage(firstVisible = 0, visibleCount = 3, pageCount = 3, lastPageBottom = 1800f, viewHeight = height))
        assertEquals(0, readingPage(firstVisible = 0, visibleCount = 1, pageCount = 1, lastPageBottom = 1500f, viewHeight = height))
    }

    @Test
    fun withoutAPageCountTheFirstPageOnScreenIsUsed() {
        assertEquals(4, readingPage(firstVisible = 4, visibleCount = 2, pageCount = 0, lastPageBottom = 100f, viewHeight = height))
        assertEquals(4, readingPage(firstVisible = 4, visibleCount = 0, pageCount = 6, lastPageBottom = 100f, viewHeight = height))
    }

    @Test
    fun aLastPageThatIsNotOnScreenIsIgnored() {
        // A stray location for the last page while the pages on screen end before it.
        assertEquals(3, readingPage(firstVisible = 3, visibleCount = 2, pageCount = 12, lastPageBottom = 100f, viewHeight = height))
    }
}
