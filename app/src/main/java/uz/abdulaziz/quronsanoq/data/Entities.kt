package uz.abdulaziz.quronsanoq.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Har bir Qur'on beti va uning o'qilish sanog'i.
 * Jadval tuzilishi 1-versiyadagi bilan aynan bir xil (migration uchun muhim).
 */
@Entity(tableName = "pages")
data class PageEntity(
    @PrimaryKey val pageNumber: Int,
    val juz: Int,
    val readCount: Int = 0,
    val lastUpdated: Long = 0L
)

/** O'qish sessiyasi: mashq (sekundomer bilan) yoki qo'lda qo'shilgan vaqt. */
@Entity(
    tableName = "reading_sessions",
    indices = [Index(value = ["startedAt"])]
)
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val startedAt: Long,
    val endedAt: Long?,
    val activeMillis: Long,
    val isManual: Boolean
)

/** Bitta betni bir marta o'qish (sekundomerdagi bitta aylana). */
@Entity(
    tableName = "page_readings",
    indices = [
        Index(value = ["sessionId"]),
        Index(value = ["pageNumber"]),
        Index(value = ["readAt"])
    ]
)
data class ReadingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sessionId: Long,
    val pageNumber: Int,
    val durationMillis: Long,
    val readAt: Long
)
