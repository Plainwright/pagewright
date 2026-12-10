package app.plainwright.page.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * A file size the way the file list shows it: 1,000 bytes to a KB, always one decimal ("576.3 KB").
 * Null when the size isn't known.
 */
fun fileSizeLabel(bytes: Long?): String? {
    if (bytes == null || bytes < 0) return null
    if (bytes < 1000) return "$bytes B"
    val units = listOf("KB", "MB", "GB", "TB")
    var value = bytes / 1000.0
    var unit = 0
    // Round first, so 999,999 bytes reads "1.0 MB" rather than "1000.0 KB".
    while (unit < units.lastIndex && Math.round(value * 10) / 10.0 >= 1000) {
        value /= 1000
        unit++
    }
    return String.format(Locale.ROOT, "%.1f %s", value, units[unit])
}

/** When a file was last opened, the way the file list says it. */
sealed interface OpenedLabel {
    /** Less than a minute ago, or a clock that went backwards. */
    data object JustNow : OpenedLabel
    data class MinutesAgo(val minutes: Int) : OpenedLabel
    data class On(val day: DayLabel) : OpenedLabel
}

fun openedLabel(millis: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): OpenedLabel {
    val minutes = (now - millis) / 60_000
    return when {
        minutes < 1 -> OpenedLabel.JustNow
        minutes < 60 -> OpenedLabel.MinutesAgo(minutes.toInt())
        else -> OpenedLabel.On(dayLabel(millis, now, zone))
    }
}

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

/**
 * The page someone typed into "Go to page", as an index counted from 0, or null if it isn't a page of the file.
 */
fun pageIndexFromInput(text: String, pageCount: Int): Int? {
    val number = text.trim().toIntOrNull() ?: return null
    return if (number in 1..pageCount) number - 1 else null
}

/** Progress for a file last left on [lastPage] (counted from 0). Null until its page count is known. */
fun pageProgress(lastPage: Int, pageCount: Int?): PageProgress? {
    if (pageCount == null || pageCount <= 0) return null
    return PageProgress(page = lastPage.coerceIn(0, pageCount - 1) + 1, count = pageCount)
}
