package uz.abdulaziz.quronsanoq.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PageDao {

    @Query("SELECT * FROM pages ORDER BY pageNumber ASC")
    fun observeAll(): Flow<List<PageEntity>>

    @Query("SELECT * FROM pages ORDER BY pageNumber ASC")
    suspend fun getAll(): List<PageEntity>

    @Query("SELECT * FROM pages WHERE pageNumber = :pageNumber LIMIT 1")
    suspend fun get(pageNumber: Int): PageEntity?

    @Query("SELECT COUNT(*) FROM pages")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(pages: List<PageEntity>)

    @Update
    suspend fun update(page: PageEntity)

    @Query("UPDATE pages SET readCount = :count, lastUpdated = :time WHERE pageNumber BETWEEN :from AND :to")
    suspend fun setRange(from: Int, to: Int, count: Int, time: Long)

    @Query("UPDATE pages SET readCount = readCount + 1, lastUpdated = :time WHERE pageNumber IN (:pageNumbers)")
    suspend fun increment(pageNumbers: List<Int>, time: Long)

    @Query("UPDATE pages SET readCount = MAX(readCount - 1, 0), lastUpdated = :time WHERE pageNumber = :pageNumber")
    suspend fun decrement(pageNumber: Int, time: Long)

    @Query("UPDATE pages SET readCount = :value, lastUpdated = :time WHERE pageNumber IN (:pageNumbers)")
    suspend fun setValue(pageNumbers: List<Int>, value: Int, time: Long)

    @Query("UPDATE pages SET readCount = 0, lastUpdated = :time")
    suspend fun resetAll(time: Long)

    @Query("DELETE FROM pages")
    suspend fun clear()
}

@Dao
interface SessionDao {

    @Insert
    suspend fun insert(session: SessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(sessions: List<SessionEntity>)

    @Update
    suspend fun update(session: SessionEntity)

    @Query("SELECT * FROM reading_sessions WHERE id = :id LIMIT 1")
    suspend fun get(id: Long): SessionEntity?

    @Query("SELECT * FROM reading_sessions ORDER BY startedAt ASC")
    fun observeAll(): Flow<List<SessionEntity>>

    @Query("SELECT * FROM reading_sessions ORDER BY startedAt ASC")
    suspend fun getAll(): List<SessionEntity>

    @Query("SELECT * FROM reading_sessions WHERE endedAt IS NULL")
    suspend fun getOpen(): List<SessionEntity>

    @Query("SELECT COALESCE(SUM(activeMillis), 0) FROM reading_sessions WHERE startedAt >= :from AND startedAt < :to")
    suspend fun activeMillisBetween(from: Long, to: Long): Long

    @Query("UPDATE reading_sessions SET activeMillis = :activeMillis WHERE id = :id")
    suspend fun updateActive(id: Long, activeMillis: Long)

    @Query("DELETE FROM reading_sessions WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM reading_sessions")
    suspend fun clear()
}

@Dao
interface ReadingDao {

    @Insert
    suspend fun insert(reading: ReadingEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(readings: List<ReadingEntity>)

    @Query("SELECT * FROM page_readings WHERE id = :id LIMIT 1")
    suspend fun get(id: Long): ReadingEntity?

    @Query("DELETE FROM page_readings WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM page_readings WHERE readAt >= :from ORDER BY readAt ASC")
    fun observeSince(from: Long): Flow<List<ReadingEntity>>

    @Query("SELECT * FROM page_readings WHERE pageNumber = :pageNumber ORDER BY readAt DESC")
    fun observeForPage(pageNumber: Int): Flow<List<ReadingEntity>>

    @Query("SELECT durationMillis FROM page_readings WHERE pageNumber = :pageNumber")
    suspend fun durationsForPage(pageNumber: Int): List<Long>

    @Query("SELECT pageNumber FROM page_readings ORDER BY readAt DESC, id DESC LIMIT 1")
    fun observeLastReadPage(): Flow<Int?>

    @Query("SELECT COUNT(*) FROM page_readings")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT * FROM page_readings ORDER BY readAt ASC")
    suspend fun getAll(): List<ReadingEntity>

    @Query("SELECT COUNT(*) FROM page_readings WHERE sessionId = :sessionId")
    suspend fun countForSession(sessionId: Long): Int

    @Query("SELECT MAX(readAt) FROM page_readings WHERE sessionId = :sessionId")
    suspend fun lastReadAt(sessionId: Long): Long?

    @Query("DELETE FROM page_readings WHERE sessionId = :sessionId")
    suspend fun deleteForSession(sessionId: Long)

    @Query("DELETE FROM page_readings")
    suspend fun clear()
}

@Dao
interface BookmarkDao {

    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    suspend fun getAll(): List<BookmarkEntity>

    @Query("SELECT * FROM bookmarks WHERE kind = :kind AND surah = :surah AND ayah = :ayah AND page = :page LIMIT 1")
    suspend fun find(kind: Int, surah: Int, ayah: Int, page: Int): BookmarkEntity?

    @Query("SELECT * FROM bookmarks WHERE kind = 0 AND surah = :surah AND ayah = :ayah LIMIT 1")
    suspend fun findAyah(surah: Int, ayah: Int): BookmarkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(bookmark: BookmarkEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(bookmarks: List<BookmarkEntity>)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM bookmarks")
    suspend fun clear()
}

@Dao
interface HifzDao {

    @Query("SELECT * FROM hifz_pages ORDER BY page ASC")
    fun observeAll(): Flow<List<HifzEntity>>

    @Query("SELECT * FROM hifz_pages ORDER BY page ASC")
    suspend fun getAll(): List<HifzEntity>

    @Query("SELECT * FROM hifz_pages WHERE page = :page LIMIT 1")
    suspend fun get(page: Int): HifzEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: HifzEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<HifzEntity>)

    @Query("DELETE FROM hifz_pages WHERE page IN (:pages)")
    suspend fun delete(pages: List<Int>)

    @Query("DELETE FROM hifz_pages")
    suspend fun clear()
}

@Dao
interface DuaDao {

    @Query("SELECT duaId FROM dua_favorites ORDER BY addedAt DESC")
    fun observeFavorites(): Flow<List<String>>

    @Query("SELECT duaId FROM dua_favorites ORDER BY addedAt DESC")
    suspend fun favorites(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun add(favorite: DuaFavoriteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addAll(favorites: List<DuaFavoriteEntity>)

    @Query("DELETE FROM dua_favorites WHERE duaId = :id")
    suspend fun remove(id: String)

    @Query("DELETE FROM dua_favorites")
    suspend fun clear()
}
