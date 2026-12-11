package app.plainwright.page.model

import app.plainwright.page.data.RecentFile

/** How Recent files is kept: one row per file, last opened first, at most [MAX] files that aren't starred. */
object Recents {
    const val MAX = 100

    /** Last opened first; files opened at the same moment by name. If a file is listed twice, its newest row wins. */
    fun arrange(files: List<RecentFile>): List<RecentFile> =
        files.groupBy { it.uri }
            .map { (_, rows) -> rows.maxBy { it.lastOpened } }
            .sortedWith(compareByDescending<RecentFile> { it.lastOpened }.thenBy { it.name.lowercase() })

    /**
     * What a Home tab shows: every recent file, or only the starred ones, narrowed to names containing [query]
     * (any case). Order as in [arrange].
     */
    fun visible(files: List<RecentFile>, starredOnly: Boolean, query: String): List<RecentFile> {
        val words = query.trim()
        return arrange(files).filter { (!starredOnly || it.starred) && (words.isEmpty() || it.name.contains(words, ignoreCase = true)) }
    }

    /** The files that fall off the end of the list and should be forgotten. Starred files never do. */
    fun overflow(files: List<RecentFile>): List<RecentFile> =
        arrange(files).filter { !it.starred }.drop(MAX)

    /**
     * The row for a file that was just opened. A file opened before keeps its page count and last page, so it
     * reopens where the person left it; its name and size are refreshed in case the file changed.
     */
    fun opened(existing: RecentFile?, uri: String, name: String, size: Long?, now: Long): RecentFile =
        existing?.copy(name = name, size = size ?: existing.size, lastOpened = now)
            ?: RecentFile(uri = uri, name = name, size = size, pageCount = null, lastOpened = now)
}

/** A name for a file whose app didn't give one: the end of its address, or a plain default. */
fun fallbackName(lastPathSegment: String?): String =
    lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':')?.takeIf { it.isNotBlank() } ?: "Document.pdf"

/** The name offered when saving a copy: the file's own name, with ".pdf" at the end if it hasn't got one. */
fun copyName(name: String): String {
    val trimmed = name.trim().ifEmpty { "Document" }
    return if (trimmed.endsWith(".pdf", ignoreCase = true)) trimmed else "$trimmed.pdf"
}
