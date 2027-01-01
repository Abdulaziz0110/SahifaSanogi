package uz.abdulaziz.quronsanoq.robo

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uz.abdulaziz.quronsanoq.data.AppDatabase
import uz.abdulaziz.quronsanoq.data.BookmarkEntity
import uz.abdulaziz.quronsanoq.data.HifzEntity

/**
 * 2.0 (build-7) bazasi ustiga 3.0 ochilganda ma'lumot yo'qolmasligi: eski sxema aynan Room 2-versiyadagi SQL bilan yasaladi,
 * so'ng yangi AppDatabase migratsiya bilan ochiladi (Room sxemani o'zi tekshiradi).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = ShotApp::class)
class MigrationTest {

    @Test
    fun v2ToV3KeepsEverything() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val name = "migratsiya_sinov.db"
        ctx.deleteDatabase(name)
        val file = ctx.getDatabasePath(name)
        file.parentFile?.mkdirs()
        val old = SQLiteDatabase.openOrCreateDatabase(file, null)
        old.execSQL("CREATE TABLE IF NOT EXISTS `pages` (`pageNumber` INTEGER NOT NULL, `juz` INTEGER NOT NULL, `readCount` INTEGER NOT NULL, `lastUpdated` INTEGER NOT NULL, PRIMARY KEY(`pageNumber`))")
        old.execSQL("CREATE TABLE IF NOT EXISTS `reading_sessions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `startedAt` INTEGER NOT NULL, `endedAt` INTEGER, `activeMillis` INTEGER NOT NULL, `isManual` INTEGER NOT NULL)")
        old.execSQL("CREATE INDEX IF NOT EXISTS `index_reading_sessions_startedAt` ON `reading_sessions` (`startedAt`)")
        old.execSQL("CREATE TABLE IF NOT EXISTS `page_readings` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `sessionId` INTEGER NOT NULL, `pageNumber` INTEGER NOT NULL, `durationMillis` INTEGER NOT NULL, `readAt` INTEGER NOT NULL)")
        old.execSQL("CREATE INDEX IF NOT EXISTS `index_page_readings_sessionId` ON `page_readings` (`sessionId`)")
        old.execSQL("CREATE INDEX IF NOT EXISTS `index_page_readings_pageNumber` ON `page_readings` (`pageNumber`)")
        old.execSQL("CREATE INDEX IF NOT EXISTS `index_page_readings_readAt` ON `page_readings` (`readAt`)")
        old.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        old.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '2eab463053ae44146b022755dfc3262d')")
        old.execSQL("INSERT INTO pages VALUES (1, 1, 17, 100), (2, 1, 20, 200), (604, 30, 3, 300)")
        old.execSQL("INSERT INTO reading_sessions (startedAt, endedAt, activeMillis, isManual) VALUES (1000, 2000, 900000, 0)")
        old.execSQL("INSERT INTO page_readings (sessionId, pageNumber, durationMillis, readAt) VALUES (1, 2, 95000, 1500)")
        old.version = 2
        old.close()

        val db = Room.databaseBuilder(ctx, AppDatabase::class.java, name)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        runBlocking {
            val pages = db.pageDao().getAll()
            assertEquals(3, pages.size)
            assertEquals(17, pages.first { it.pageNumber == 1 }.readCount)
            assertEquals(1, db.sessionDao().getAll().size)
            assertEquals(1, db.readingDao().getAll().size)
            db.hifzDao().upsert(HifzEntity(604, 2, 3, 20000L, 19990L, 4, false))
            db.bookmarkDao().upsert(BookmarkEntity(kind = 0, surah = 2, ayah = 255, page = 42, note = "x", color = 0, createdAt = 1L))
            assertNotNull(db.hifzDao().get(604))
            assertEquals(1, db.bookmarkDao().getAll().size)
        }
        db.close()
        ctx.deleteDatabase(name)
    }
}
