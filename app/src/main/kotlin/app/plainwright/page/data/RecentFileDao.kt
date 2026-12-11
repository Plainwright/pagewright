package app.plainwright.page.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface RecentFileDao {
    @Query("SELECT * FROM recent_files")
    fun observeAll(): Flow<List<RecentFile>>

    @Query("SELECT * FROM recent_files")
    suspend fun all(): List<RecentFile>

    /** For the home-screen widget, which asks from its own background thread and can't wait in a coroutine. */
    @Query("SELECT * FROM recent_files")
    fun snapshot(): List<RecentFile>

    @Query("SELECT * FROM recent_files WHERE uri = :uri")
    suspend fun get(uri: String): RecentFile?

    @Upsert
    suspend fun upsert(file: RecentFile)

    @Query("UPDATE recent_files SET pageCount = :pageCount WHERE uri = :uri")
    suspend fun setPageCount(uri: String, pageCount: Int)

    @Query("UPDATE recent_files SET lastPage = :page WHERE uri = :uri")
    suspend fun setLastPage(uri: String, page: Int)

    @Query("UPDATE recent_files SET starred = :starred WHERE uri = :uri")
    suspend fun setStarred(uri: String, starred: Boolean)

    @Query("DELETE FROM recent_files WHERE uri IN (:uris)")
    suspend fun delete(uris: List<String>)
}
