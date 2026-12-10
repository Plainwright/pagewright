package app.plainwright.page.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * A file size the way phones show it: 1,000 bytes to a KB, one decimal below 10 and whole numbers above.
 * Null when the size isn't known.
 */
fun fileSizeLabel(bytes: Long?): String? {
    if (bytes == null || bytes < 0) return null
    if (bytes < 1000) return "$bytes B"
    val units = listOf("KB", "MB", "GB", "TB")
    var value = bytes / 1000.0
    var unit = 0
    // Round first, so 999,999 bytes reads "1.0 MB" rather than "1000 KB".
    while (unit < units.lastIndex && rounded(value) >= 1000) {
        value /= 1000
        unit++
    }
    val text = if (value < 9.95) String.format(Locale.ROOT, "%.1f", value) else rounded(value).toLong().toString()
    return "$text ${units[unit]}"
}

private fun rounded(value: Double): Double = if (value < 9.95) Math.round(value * 10) / 10.0 else Math.round(value).toDouble()

/** How the list names the day a file was last opened. */
sealed interface DayLabel {
    data object Today : DayLabel
    data object Yesterday : DayLabel
    /** Earlier this year: shown without the year. */
    data class ThisYear(val date: LocalDate) : DayLabel
    /** Another year: shown with the year. */
    data class OtherYear(val date: LocalDate) : DayLabel
}

fun dayLabel(millis: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): DayLabel {
    val date = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    return when {
        date == today -> DayLabel.Today
        date == today.minusDays(1) -> DayLabel.Yesterday
        date.year == today.year -> DayLabel.ThisYear(date)
        else -> DayLabel.OtherYear(date)
    }
}

private val shortDate = DateTimeFormatter.ofPattern("d MMM", Locale.UK)
private val longDate = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.UK)

/** The date part of a [DayLabel] that isn't a word: "3 Mar" or "31 Dec 2025". Null for Today and Yesterday. */
fun DayLabel.dateText(): String? = when (this) {
    DayLabel.Today, DayLabel.Yesterday -> null
    is DayLabel.ThisYear -> shortDate.format(date)
    is DayLabel.OtherYear -> longDate.format(date)
}

/**
 * How far someone got in a file: on page [page] of [count], counted from 1, and [fraction] of the way through.
 */
data class PageProgress(val page: Int, val count: Int) {
    val fraction: Float get() = page.toFloat() / count
}

/** Progress for a file last left on [lastPage] (counted from 0). Null until its page count is known. */
fun pageProgress(lastPage: Int, pageCount: Int?): PageProgress? {
    if (pageCount == null || pageCount <= 0) return null
    return PageProgress(page = lastPage.coerceIn(0, pageCount - 1) + 1, count = pageCount)
}
