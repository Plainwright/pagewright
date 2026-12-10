package app.plainwright.page.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/** Recent files, stored only on this phone. Version 2 (PageWright 0.0.3) adds stars. */
@Database(
    entities = [RecentFile::class],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class PageDatabase : RoomDatabase() {
    abstract fun recentFiles(): RecentFileDao

    companion object {
        fun create(context: Context): PageDatabase =
            Room.databaseBuilder(context, PageDatabase::class.java, "pagewright.db").build()
    }
}
