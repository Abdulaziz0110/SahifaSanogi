package uz.abdulaziz.quronsanoq.data

import kotlinx.coroutines.flow.Flow

class BookmarkRepository(db: AppDatabase) {

    private val dao = db.bookmarkDao()

    val all: Flow<List<BookmarkEntity>> = dao.observeAll()

    suspend fun findAyah(surah: Int, ayah: Int): BookmarkEntity? = dao.findAyah(surah, ayah)

    suspend fun findPage(page: Int): BookmarkEntity? = dao.find(BookmarkEntity.KIND_PAGE, 0, 0, page)

    suspend fun findSurah(surah: Int): BookmarkEntity? = dao.find(BookmarkEntity.KIND_SURAH, surah, 0, 0)

    /** Oyatni saqlaydi (bor bo'lsa izohini yangilaydi). [page] — ro'yxatdan tez ochish uchun. */
    suspend fun saveAyah(surah: Int, ayah: Int, page: Int, note: String): BookmarkEntity {
        val old = findAyah(surah, ayah)
        val e = BookmarkEntity(
            id = old?.id ?: 0L, kind = BookmarkEntity.KIND_AYAH, surah = surah, ayah = ayah, page = page,
            note = note.trim().take(MAX_NOTE), color = old?.color ?: 0, createdAt = old?.createdAt ?: System.currentTimeMillis()
        )
        val id = dao.upsert(e)
        return e.copy(id = id)
    }

    suspend fun savePage(page: Int): BookmarkEntity {
        val e = findPage(page) ?: BookmarkEntity(
            kind = BookmarkEntity.KIND_PAGE, surah = 0, ayah = 0, page = page, note = "", color = 0,
            createdAt = System.currentTimeMillis()
        )
        val id = dao.upsert(e)
        return e.copy(id = id)
    }

    suspend fun saveSurah(surah: Int): BookmarkEntity {
        val e = findSurah(surah) ?: BookmarkEntity(
            kind = BookmarkEntity.KIND_SURAH, surah = surah, ayah = 0, page = 0, note = "", color = 0,
            createdAt = System.currentTimeMillis()
        )
        val id = dao.upsert(e)
        return e.copy(id = id)
    }

    suspend fun delete(id: Long) = dao.delete(id)

    /** Qaytarish uchun o'chirilgan yozuvni aynan tiklaydi. */
    suspend fun restore(e: BookmarkEntity) {
        dao.upsert(e)
    }

    companion object {
        const val MAX_NOTE = 500
    }
}
