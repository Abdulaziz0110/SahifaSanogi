package uz.abdulaziz.quronsanoq.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import uz.abdulaziz.quronsanoq.engine.BackupBookmark
import uz.abdulaziz.quronsanoq.engine.BackupCodec
import uz.abdulaziz.quronsanoq.engine.BackupData
import uz.abdulaziz.quronsanoq.engine.BackupHifz
import uz.abdulaziz.quronsanoq.engine.BackupPage
import uz.abdulaziz.quronsanoq.engine.BackupReading
import uz.abdulaziz.quronsanoq.engine.BackupSession
import uz.abdulaziz.quronsanoq.engine.QuranLayout

class QuranRepository(
    private val db: AppDatabase,
    private val settings: SettingsStore
) {
    private val pageDao = db.pageDao()
    private val sessionDao = db.sessionDao()
    private val readingDao = db.readingDao()
    private val bookmarkDao = db.bookmarkDao()
    private val hifzDao = db.hifzDao()
    private val duaDao = db.duaDao()

    val pages: Flow<List<PageEntity>> = pageDao.observeAll()
    val sessions: Flow<List<SessionEntity>> = sessionDao.observeAll()
    val lastReadPage: Flow<Int?> = readingDao.observeLastReadPage()
    val totalReadings: Flow<Int> = readingDao.observeTotalCount()

    fun readingsSince(from: Long): Flow<List<ReadingEntity>> = readingDao.observeSince(from)

    fun readingsForPage(page: Int): Flow<List<ReadingEntity>> = readingDao.observeForPage(page)

    suspend fun durationsForPage(page: Int): List<Long> = readingDao.durationsForPage(page)

    suspend fun activeMillisBetween(from: Long, to: Long): Long = sessionDao.activeMillisBetween(from, to)

    suspend fun allSessions(): List<SessionEntity> = sessionDao.getAll()

    /**
     * Betlar jadvalini jami betlar soniga moslaydi va juz raqamlarini haqiqiy mushaf bo'yicha
     * yangilaydi. Mavjud sanoqlar saqlanadi.
     */
    suspend fun ensureInitialized() {
        val total = settings.current.totalPages
        val existing = pageDao.count()
        val juzUpToDate = settings.juzMappingVersion == SettingsStore.CURRENT_JUZ_MAPPING_VERSION
        if (existing == total && juzUpToDate) return

        db.withTransaction {
            val old = pageDao.getAll().associateBy { it.pageNumber }
            val rebuilt = (1..total).map { n ->
                val prev = old[n]
                PageEntity(
                    pageNumber = n,
                    juz = QuranLayout.juzForPage(n, total),
                    readCount = prev?.readCount ?: 0,
                    lastUpdated = prev?.lastUpdated ?: 0L
                )
            }
            pageDao.clear()
            pageDao.insertAll(rebuilt)
        }
        settings.juzMappingVersion = SettingsStore.CURRENT_JUZ_MAPPING_VERSION
    }

    suspend fun setCount(page: Int, value: Int) {
        pageDao.setValue(listOf(page), value.coerceAtLeast(0), now())
    }

    suspend fun incrementPages(pages: List<Int>) {
        if (pages.isNotEmpty()) pageDao.increment(pages, now())
    }

    suspend fun setPagesValue(pages: List<Int>, value: Int) {
        if (pages.isNotEmpty()) pageDao.setValue(pages, value.coerceAtLeast(0), now())
    }

    suspend fun setRange(from: Int, to: Int, value: Int) {
        pageDao.setRange(minOf(from, to), maxOf(from, to), value.coerceAtLeast(0), now())
    }

    suspend fun resetAllCounts() {
        pageDao.resetAll(now())
    }

    // ---- Sessiyalar va o'qishlar ----

    suspend fun startSession(): Long =
        sessionDao.insert(SessionEntity(startedAt = now(), endedAt = null, activeMillis = 0L, isManual = false))

    /** O'qishni yozadi, bet sanog'ini +1 qiladi va sessiya vaqtini yangilaydi (bitta tranzaksiya). */
    suspend fun recordReading(sessionId: Long, page: Int, durationMillis: Long, sessionActiveMillis: Long): Long =
        db.withTransaction {
            val time = now()
            val id = readingDao.insert(
                ReadingEntity(sessionId = sessionId, pageNumber = page, durationMillis = durationMillis, readAt = time)
            )
            pageDao.increment(listOf(page), time)
            sessionDao.updateActive(sessionId, sessionActiveMillis)
            id
        }

    /** Oxirgi o'qishni bekor qiladi: yozuv o'chadi, bet sanog'i -1. */
    suspend fun undoReading(readingId: Long, sessionId: Long, sessionActiveMillis: Long) {
        db.withTransaction {
            val reading = readingDao.get(readingId) ?: return@withTransaction
            readingDao.delete(readingId)
            pageDao.decrement(reading.pageNumber, now())
            sessionDao.updateActive(sessionId, sessionActiveMillis)
        }
    }

    suspend fun updateSessionActive(sessionId: Long, activeMillis: Long) {
        sessionDao.updateActive(sessionId, activeMillis)
    }

    /** Sessiyani yopadi. O'qishsiz va juda qisqa sessiya saqlanmaydi. */
    suspend fun finishSession(sessionId: Long, activeMillis: Long) {
        db.withTransaction {
            val session = sessionDao.get(sessionId) ?: return@withTransaction
            val readings = readingDao.countForSession(sessionId)
            if (readings == 0 && activeMillis < MIN_SESSION_MILLIS) {
                sessionDao.delete(sessionId)
            } else {
                sessionDao.update(session.copy(endedAt = now(), activeMillis = activeMillis))
            }
        }
    }

    /** Ilova kutilmaganda yopilgan bo'lsa, ochiq qolgan sessiyalarni yopadi. */
    suspend fun closeOrphanSessions() {
        db.withTransaction {
            for (s in sessionDao.getOpen()) {
                val readings = readingDao.countForSession(s.id)
                if (readings == 0 && s.activeMillis < MIN_SESSION_MILLIS) {
                    sessionDao.delete(s.id)
                } else {
                    val end = maxOf(readingDao.lastReadAt(s.id) ?: s.startedAt, s.startedAt + s.activeMillis)
                    sessionDao.update(s.copy(endedAt = end))
                }
            }
        }
    }

    suspend fun addManualMinutes(minutes: Int) {
        val time = now()
        sessionDao.insert(
            SessionEntity(
                startedAt = time,
                endedAt = time,
                activeMillis = minutes.coerceAtLeast(1).toLong() * 60_000L,
                isManual = true
            )
        )
    }

    // ---- Zaxira ----

    suspend fun snapshot(): BackupData {
        val s = settings.current
        return db.withTransaction {
            BackupData(
                formatVersion = BackupCodec.CURRENT_VERSION,
                exportedAt = now(),
                targetCount = s.targetCount,
                totalPages = s.totalPages,
                khatmCount = s.khatmCount,
                dailyGoalMinutes = s.dailyGoalMinutes,
                pages = pageDao.getAll().map { BackupPage(it.pageNumber, it.readCount, it.lastUpdated) },
                sessions = sessionDao.getAll().map {
                    BackupSession(it.id, it.startedAt, it.endedAt, it.activeMillis, it.isManual)
                },
                readings = readingDao.getAll().map {
                    BackupReading(it.sessionId, it.pageNumber, it.durationMillis, it.readAt)
                },
                bookmarks = bookmarkDao.getAll().map {
                    BackupBookmark(it.kind, it.surah, it.ayah, it.page, it.note, it.color, it.createdAt)
                },
                hifz = hifzDao.getAll().map {
                    BackupHifz(it.page, it.status, it.strength, it.lastReviewDay, it.memorizedDay, it.reviews, it.weak)
                },
                duaFavorites = duaDao.favorites()
            )
        }
    }

    /** Zaxiradan to'liq tiklash: barcha jadvallar almashtiriladi. */
    suspend fun restore(data: BackupData) {
        val goal = data.dailyGoalMinutes ?: settings.current.dailyGoalMinutes
        db.withTransaction {
            readingDao.clear()
            sessionDao.clear()
            pageDao.clear()
            val byNumber = data.pages.associateBy { it.pageNumber }
            val total = QuranLayout.STANDARD_PAGES
            pageDao.insertAll((1..total).map { n ->
                val p = byNumber[n]
                PageEntity(
                    pageNumber = n,
                    juz = QuranLayout.juzForPage(n, total),
                    readCount = p?.readCount ?: 0,
                    lastUpdated = p?.lastUpdated ?: 0L
                )
            })
            sessionDao.insertAll(data.sessions.map {
                SessionEntity(it.id, it.startedAt, it.endedAt, it.activeMillis, it.isManual)
            })
            readingDao.insertAll(data.readings.map {
                ReadingEntity(sessionId = it.sessionId, pageNumber = it.pageNumber, durationMillis = it.durationMillis, readAt = it.readAt)
            })
            // v1/v2 zaxirada bu bo'limlar yo'q: hozirgi saqlanganlar va yodlash holati o'chirilmaydi.
            if (data.formatVersion >= 3) {
                bookmarkDao.clear()
                hifzDao.clear()
                duaDao.clear()
                bookmarkDao.insertAll(data.bookmarks.map {
                    BookmarkEntity(kind = it.kind, surah = it.surah, ayah = it.ayah, page = it.page, note = it.note, color = it.color, createdAt = it.createdAt)
                })
                hifzDao.upsertAll(data.hifz.filter { it.page in 1..QuranLayout.STANDARD_PAGES }.map {
                    HifzEntity(it.page, it.status, it.strength, it.lastReviewDay, it.memorizedDay, it.reviews, it.weak)
                })
                val now = now()
                duaDao.addAll(data.duaFavorites.mapIndexed { i, id -> DuaFavoriteEntity(id, now - i) })
            }
        }
        settings.setCoreValues(data.targetCount, data.khatmCount, goal)
        settings.juzMappingVersion = SettingsStore.CURRENT_JUZ_MAPPING_VERSION
    }

    private fun now() = System.currentTimeMillis()

    companion object {
        private const val MIN_SESSION_MILLIS = 10_000L
    }
}
