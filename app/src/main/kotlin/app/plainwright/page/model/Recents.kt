package app.plainwright.page.model

import app.plainwright.page.data.RecentFile

/** How Recent files is kept: one row per file, last opened first, at most [MAX] files. */
object Recents {
    const val MAX = 100

    /** Last opened first; files opened at the same moment by name. If a file is listed twice, its newest row wins. */
    fun arrange(files: List<RecentFile>): List<RecentFile> =
        files.groupBy { it.uri }
            .map { (_, rows) -> rows.maxBy { it.lastOpened } }
            .sortedWith(compareByDescending<RecentFile> { it.lastOpened }.thenBy { it.name.lowercase() })
            .take(MAX)

    /** The files that fall off the end of the list and should be forgotten. */
    fun overflow(files: List<RecentFile>): List<RecentFile> {
        val kept = arrange(files).map { it.uri }.toSet()
        return files.filter { it.uri !in kept }.distinctBy { it.uri }
    }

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
