package app.plainwright.page.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/** Recent files, stored only on this phone. */
@Database(entities = [RecentFile::class], version = 1, exportSchema = true)
abstract class PageDatabase : RoomDatabase() {
    abstract fun recentFiles(): RecentFileDao

    companion object {
        fun create(context: Context): PageDatabase =
            Room.databaseBuilder(context, PageDatabase::class.java, "pagewright.db").build()
    }
}
