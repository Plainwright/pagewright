package app.plainwright.page.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import androidx.core.app.PendingIntentCompat
import app.plainwright.page.R
import app.plainwright.page.Requests

/**
 * The "Recent PDFs" home-screen widget: PageWright's name, a + that opens Android's file picker, and the recent
 * files, newest first. Tapping a file opens it on the page where it was left.
 *
 * It is built from plain Android widget views, so it needs no extra library and no permissions. Its list is filled
 * by [RecentFilesWidgetService], and [HomeScreenLinks] refreshes it whenever Recent files changes.
 */
class RecentFilesWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id -> manager.updateAppWidget(id, views(context, id)) }
    }

    companion object {
        private const val OPEN_APP = 1
        private const val PICK_FILE = 2
        private const val OPEN_FILE = 3

        /** Asks every placed widget to read Recent files again. Does nothing if none is placed. */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, RecentFilesWidget::class.java))
            if (ids.isEmpty()) return
            // Deprecated from Android 15 in favour of passing the whole list at once, which needs Android 12.
            @Suppress("DEPRECATION")
            manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_list)
        }

        private fun views(context: Context, appWidgetId: Int): RemoteViews =
            RemoteViews(context.packageName, R.layout.widget_recent_files).apply {
                val openApp = context.packageManager.getLaunchIntentForPackage(context.packageName)
                if (openApp != null) {
                    setOnClickPendingIntent(
                        R.id.widget_title,
                        PendingIntentCompat.getActivity(context, OPEN_APP, openApp, 0, false),
                    )
                }
                setOnClickPendingIntent(
                    R.id.widget_open,
                    PendingIntentCompat.getActivity(context, PICK_FILE, Requests.pickFile(context), 0, false),
                )

                // One list per widget: the address keeps Android from sharing a list between two placed widgets.
                val list = Intent(context, RecentFilesWidgetService::class.java)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                list.data = Uri.parse(list.toUri(Intent.URI_INTENT_SCHEME))
                @Suppress("DEPRECATION")
                setRemoteAdapter(R.id.widget_list, list)
                setEmptyView(R.id.widget_list, R.id.widget_empty)

                // Each row adds its own file to this; it has to stay changeable for that.
                setPendingIntentTemplate(
                    R.id.widget_list,
                    PendingIntentCompat.getActivity(context, OPEN_FILE, Requests.openRecent(context, null, null), 0, true),
                )
            }
    }
}
