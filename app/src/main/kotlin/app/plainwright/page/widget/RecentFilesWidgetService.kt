package app.plainwright.page.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import app.plainwright.page.PageWrightApp
import app.plainwright.page.R
import app.plainwright.page.Requests
import app.plainwright.page.data.RecentFile
import app.plainwright.page.model.Recents
import app.plainwright.page.model.fileSizeLabel
import app.plainwright.page.model.pageProgress

/** Fills the list in [RecentFilesWidget] from Recent files. Runs inside PageWright, only when a widget asks. */
class RecentFilesWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = Rows(applicationContext)

    private class Rows(private val context: Context) : RemoteViewsFactory {
        private var files: List<RecentFile> = emptyList()

        override fun onCreate() = Unit

        // Called on a background thread, so reading the database straight away is fine here.
        override fun onDataSetChanged() {
            val dao = (context as PageWrightApp).database.recentFiles()
            files = Recents.arrange(dao.snapshot()).take(MAX_ROWS)
        }

        override fun onDestroy() {
            files = emptyList()
        }

        override fun getCount(): Int = files.size

        override fun getViewAt(position: Int): RemoteViews {
            val row = RemoteViews(context.packageName, R.layout.widget_recent_file)
            val file = files.getOrNull(position) ?: return row
            row.setTextViewText(R.id.widget_row_name, file.name)
            row.setTextViewText(R.id.widget_row_meta, meta(file))
            row.setViewVisibility(R.id.widget_row_star, if (file.starred) View.VISIBLE else View.GONE)
            row.setOnClickFillInIntent(
                R.id.widget_row,
                Intent().setData(Uri.parse(file.uri)).putExtra(Requests.EXTRA_NAME, file.name),
            )
            return row
        }

        /** "Page 3 of 12" once the file has been read, otherwise "PDF · 576.3 KB". No times: they would go stale. */
        private fun meta(file: RecentFile): String {
            val progress = pageProgress(file.lastPage, file.pageCount)
            if (progress != null && progress.count > 1) {
                return context.getString(R.string.page_of, progress.page, progress.count)
            }
            return listOfNotNull(context.getString(R.string.type_pdf), fileSizeLabel(file.size)).joinToString(" · ")
        }

        override fun getLoadingView(): RemoteViews? = null

        override fun getViewTypeCount(): Int = 1

        override fun getItemId(position: Int): Long = files.getOrNull(position)?.uri?.hashCode()?.toLong() ?: position.toLong()

        override fun hasStableIds(): Boolean = true
    }

    private companion object {
        /** Enough to fill a tall widget; the rest is one tap away in PageWright. */
        const val MAX_ROWS = 20
    }
}
