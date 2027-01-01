package uz.abdulaziz.quronsanoq.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import uz.abdulaziz.quronsanoq.engine.HifzPage
import uz.abdulaziz.quronsanoq.engine.HifzPlanner
import uz.abdulaziz.quronsanoq.engine.HifzRating
import uz.abdulaziz.quronsanoq.engine.HifzStatus

/** Yodlash (hifz) holati: har bet uchun bitta yozuv. Yozuv yo'q — bet hali boshlanmagan. */
class HifzRepository(private val db: AppDatabase) {

    private val dao = db.hifzDao()

    val pages: Flow<Map<Int, HifzPage>> = dao.observeAll().map { list -> list.associate { it.page to it.toModel() } }

    suspend fun get(page: Int): HifzPage? = dao.get(page)?.toModel()

    suspend fun setStatus(pages: Collection<Int>, status: HifzStatus) {
        val today = DayMath.epochDay()
        db.withTransaction {
            if (status == HifzStatus.NONE) {
                dao.delete(pages.toList())
                return@withTransaction
            }
            for (p in pages) {
                val old = dao.get(p)?.toModel()
                val next = when (status) {
                    HifzStatus.MEMORIZED -> HifzPlanner.memorize(old, p, today)
                    HifzStatus.LEARNING -> (old ?: HifzPage(p, HifzStatus.NONE)).copy(status = HifzStatus.LEARNING)
                    HifzStatus.NONE -> old ?: HifzPage(p, HifzStatus.NONE)
                }
                dao.upsert(next.toEntity())
            }
        }
    }

    suspend fun rate(page: Int, rating: HifzRating) {
        val today = DayMath.epochDay()
        val old = dao.get(page)?.toModel() ?: HifzPage(page, HifzStatus.LEARNING)
        dao.upsert(HifzPlanner.rate(old, rating, today).toEntity())
    }

    suspend fun setWeak(page: Int, weak: Boolean) {
        val old = dao.get(page) ?: return
        dao.upsert(old.copy(weak = weak))
    }

    /** Qaytarish uchun: oldingi holatni to'liq tiklaydi (null — yozuvni o'chiradi). */
    suspend fun restore(page: Int, previous: HifzPage?) {
        if (previous == null) dao.delete(listOf(page)) else dao.upsert(previous.toEntity())
    }

    private fun HifzEntity.toModel() = HifzPage(page, HifzStatus.of(status), strength, lastReviewDay, memorizedDay, reviews, weak)

    private fun HifzPage.toEntity() = HifzEntity(page, status.code, strength, lastReviewDay, memorizedDay, reviews, weak)
}
