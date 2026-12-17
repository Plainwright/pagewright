package app.plainwright.page.pages

/**
 * One page in Organise pages: page [index] (counted from 0) of source file [source] (0 is the file that was opened,
 * then each PDF merged in, in order), turned [turn] degrees clockwise on top of the turn the page already has.
 * [id] stays with the page however it is moved.
 */
data class PageRef(val id: Long, val source: Int, val index: Int, val turn: Int = 0)

/** Changes to the list of pages. Every one returns a new list and leaves the one it was given alone. */
object PageList {
    /** Every page of a file with [count] pages, in order, numbered from [firstId]. */
    fun of(source: Int, count: Int, firstId: Long): List<PageRef> =
        List(count) { PageRef(id = firstId + it, source = source, index = it) }

    /** The page at [from] moved to [to], the others closing up behind it. Out-of-range positions change nothing. */
    fun move(pages: List<PageRef>, from: Int, to: Int): List<PageRef> {
        if (from !in pages.indices || to !in pages.indices || from == to) return pages
        return pages.toMutableList().apply { add(to, removeAt(from)) }
    }

    /**
     * The pages in [ids] moved together, keeping their order, so the first of them lands at [to] in the list that is
     * left once they are taken out (clamped to its ends).
     */
    fun moveAll(pages: List<PageRef>, ids: Set<Long>, to: Int): List<PageRef> {
        val moving = pages.filter { it.id in ids }
        if (moving.isEmpty()) return pages
        val rest = pages.filterNot { it.id in ids }
        val at = to.coerceIn(0, rest.size)
        return rest.subList(0, at) + moving + rest.subList(at, rest.size)
    }

    /** The pages in [ids] turned a further [degrees] (a multiple of 90; negative turns anticlockwise). */
    fun rotate(pages: List<PageRef>, ids: Set<Long>, degrees: Int): List<PageRef> =
        pages.map { if (it.id in ids) it.copy(turn = normalise(it.turn + degrees)) else it }

    /** The pages in [ids] left out. A PDF needs at least one page, so deleting every page changes nothing. */
    fun delete(pages: List<PageRef>, ids: Set<Long>): List<PageRef> {
        val left = pages.filterNot { it.id in ids }
        return if (left.isEmpty()) pages else left
    }

    /** Only the pages in [ids], in the order they are in now. */
    fun extract(pages: List<PageRef>, ids: Set<Long>): List<PageRef> = pages.filter { it.id in ids }

    /** [degrees] as 0, 90, 180 or 270. Angles that aren't a quarter turn count as none, as in most PDF apps. */
    fun normalise(degrees: Int): Int = if (degrees % 90 != 0) 0 else ((degrees % 360) + 360) % 360

    /**
     * The positions of [ids] in [pages], counted from 1, as ranges: pages 2, 3, 4 and 7 read "2-4, 7". Used to name an
     * extracted copy.
     */
    fun ranges(pages: List<PageRef>, ids: Set<Long>): String {
        val numbers = pages.mapIndexedNotNull { i, page -> if (page.id in ids) i + 1 else null }
        val out = mutableListOf<String>()
        var i = 0
        while (i < numbers.size) {
            var j = i
            while (j + 1 < numbers.size && numbers[j + 1] == numbers[j] + 1) j++
            out += if (j == i) "${numbers[i]}" else "${numbers[i]}-${numbers[j]}"
            i = j + 1
        }
        return out.joinToString(", ")
    }
}

/** What a new PDF made in Organise pages holds, for its name. */
enum class CopyKind { EDITED, MERGED, EXTRACTED }

/**
 * The name offered for a PDF made in Organise pages: "Report (edited).pdf", "Report (merged).pdf", or for extracted
 * pages "Report (pages 2-4, 7).pdf" ("Report (page 3).pdf" for one). Many scattered pages read "Report (9 pages).pdf".
 */
fun pagesCopyName(name: String, kind: CopyKind, pages: List<PageRef> = emptyList(), ids: Set<Long> = emptySet()): String {
    val base = name.trim().let { if (it.endsWith(".pdf", ignoreCase = true)) it.dropLast(4) else it }.trim().ifEmpty { "Document" }
    val what = when (kind) {
        CopyKind.EDITED -> "edited"
        CopyKind.MERGED -> "merged"
        CopyKind.EXTRACTED -> {
            val count = pages.count { it.id in ids }
            val ranges = PageList.ranges(pages, ids)
            when {
                count == 1 -> "page $ranges"
                ranges.count { it == ',' } >= MAX_RANGES_IN_NAME -> "$count pages"
                else -> "pages $ranges"
            }
        }
    }
    return "$base ($what).pdf"
}

/** Up to this many ranges are spelled out in an extracted copy's name; more read "9 pages". */
private const val MAX_RANGES_IN_NAME = 3
