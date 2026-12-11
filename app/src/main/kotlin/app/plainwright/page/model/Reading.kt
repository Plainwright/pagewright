package app.plainwright.page.model

/**
 * The page someone is reading, counted from 0: the first page on screen, or the last page of the file once the
 * bottom of that page is on screen. Without the second rule, reaching the end of a file whose last page is shorter
 * than the screen would leave it at the page before the last, so Recent files would say "Page 11 of 12".
 *
 * @param firstVisible the first page on screen, counted from 0.
 * @param visibleCount how many pages are on screen.
 * @param pageCount pages in the file, 0 if not known yet.
 * @param lastPageBottom where the bottom edge of the file's last page is on screen, in pixels from the top of the
 *   reader, or null if that page isn't on screen.
 * @param viewHeight the reader's height in pixels.
 */
fun readingPage(firstVisible: Int, visibleCount: Int, pageCount: Int, lastPageBottom: Float?, viewHeight: Int): Int {
    val last = pageCount - 1
    val lastOnScreen = last >= 0 && visibleCount > 0 && firstVisible + visibleCount - 1 >= last
    val endReached = lastOnScreen && lastPageBottom != null && lastPageBottom <= viewHeight + EDGE_SLACK_PX
    return if (endReached) last else firstVisible
}

/** Rounding in the PDF viewer can leave the bottom edge a pixel below the screen when it is really on it. */
private const val EDGE_SLACK_PX = 2f
