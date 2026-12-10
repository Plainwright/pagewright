package app.plainwright.page.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class LabelsTest {
    @Test
    fun fileSizesReadLikeAPhoneShowsThem() {
        assertNull(fileSizeLabel(null))
        assertNull(fileSizeLabel(-1))
        assertEquals("0 B", fileSizeLabel(0))
        assertEquals("999 B", fileSizeLabel(999))
        assertEquals("1.0 KB", fileSizeLabel(1000))
        assertEquals("1.5 KB", fileSizeLabel(1500))
        assertEquals("9.9 KB", fileSizeLabel(9_949))
        assertEquals("10 KB", fileSizeLabel(9_960))
        assertEquals("245 KB", fileSizeLabel(245_300))
        assertEquals("1.0 MB", fileSizeLabel(999_999))
        assertEquals("2.4 MB", fileSizeLabel(2_400_000))
        assertEquals("38 MB", fileSizeLabel(38_200_000))
        assertEquals("1.2 GB", fileSizeLabel(1_200_000_000))
    }

    private val zone: ZoneId = ZoneOffset.UTC
    private fun at(date: String, hour: Int = 12) = LocalDate.parse(date).atTime(hour, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
    private val now = at("2026-12-10", 9)

    @Test
    fun daysAreNamedTheWayPeopleSayThem() {
        assertEquals(DayLabel.Today, dayLabel(at("2026-12-10", 0), now, zone))
        assertEquals(DayLabel.Yesterday, dayLabel(at("2026-12-09", 23), now, zone))
        assertEquals(DayLabel.ThisYear(LocalDate.parse("2026-03-01")), dayLabel(at("2026-03-01"), now, zone))
        assertEquals(DayLabel.OtherYear(LocalDate.parse("2025-12-31")), dayLabel(at("2025-12-31"), now, zone))
    }

    @Test
    fun oldDatesAreShortAndOnlyShowTheYearWhenItDiffers() {
        assertNull(DayLabel.Today.dateText())
        assertNull(DayLabel.Yesterday.dateText())
        assertEquals("1 Mar", DayLabel.ThisYear(LocalDate.parse("2026-03-01")).dateText())
        assertEquals("31 Dec 2025", DayLabel.OtherYear(LocalDate.parse("2025-12-31")).dateText())
    }

    @Test
    fun pageProgressCountsFromOne() {
        assertNull(pageProgress(0, null))
        assertNull(pageProgress(0, 0))
        assertEquals(PageProgress(page = 1, count = 12), pageProgress(0, 12))
        assertEquals(PageProgress(page = 3, count = 12), pageProgress(2, 12))
        assertEquals(PageProgress(page = 12, count = 12), pageProgress(11, 12))
    }

    @Test
    fun aSavedPageOutsideTheFileIsKeptInside() {
        // The file may have been replaced by a shorter one since it was last read.
        assertEquals(PageProgress(page = 5, count = 5), pageProgress(40, 5))
        assertEquals(PageProgress(page = 1, count = 5), pageProgress(-3, 5))
    }

    @Test
    fun progressIsTheShareOfPagesReached() {
        assertEquals(0.25f, PageProgress(page = 1, count = 4).fraction, 0.0001f)
        assertEquals(1f, PageProgress(page = 4, count = 4).fraction, 0.0001f)
    }
}
