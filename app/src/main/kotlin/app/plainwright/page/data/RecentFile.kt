package app.plainwright.page.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A PDF opened in PageWright. Only a pointer to the file is kept, never a copy of it.
 *
 * @property uri the content:// address Android gave PageWright for the file; one row per file.
 * @property size in bytes, or null when the app that holds the file doesn't say.
 * @property pageCount null until the file has been opened in the reader once.
 * @property lastPage the page the reader showed last, counted from 0.
 * @property starred shown in the Starred tab.
 */
@Entity(tableName = "recent_files")
data class RecentFile(
    @PrimaryKey val uri: String,
    val name: String,
    val size: Long?,
    val pageCount: Int?,
    val lastOpened: Long,
    val lastPage: Int = 0,
    @ColumnInfo(defaultValue = "0") val starred: Boolean = false,
)
