package app.plainwright.page.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * A page you marked in a PDF, [page] counted from 0. It is kept on this phone only, not in the file. An empty [name] means it goes
 * by its page number.
 */
@Entity(tableName = "bookmarks", primaryKeys = ["uri", "page"])
data class Bookmark(val uri: String, val page: Int, val name: String = "")

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks WHERE uri = :uri ORDER BY page")
    fun observe(uri: String): Flow<List<Bookmark>>

    @Upsert
    suspend fun upsert(bookmark: Bookmark)

    @Query("DELETE FROM bookmarks WHERE uri = :uri AND page = :page")
    suspend fun delete(uri: String, page: Int)

    /** Those of files taken off Recent files. Done when PageWright starts, so Undo there brings a file's bookmarks back too. */
    @Query("DELETE FROM bookmarks WHERE uri NOT IN (SELECT uri FROM recent_files)")
    suspend fun deleteOrphans()
}
