package app.plainwright.page.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/** Recent files and bookmarks, stored only on this phone. Version 2 (PageWright 0.0.3) adds stars, version 3 (0.5.0) bookmarks. */
@Database(
    entities = [RecentFile::class, Bookmark::class],
    version = 3,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
)
abstract class PageDatabase : RoomDatabase() {
    abstract fun recentFiles(): RecentFileDao
    abstract fun bookmarks(): BookmarkDao

    companion object {
        fun create(context: Context): PageDatabase =
            Room.databaseBuilder(context, PageDatabase::class.java, "pagewright.db").build()
    }
}
