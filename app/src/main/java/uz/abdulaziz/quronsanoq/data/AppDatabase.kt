package uz.abdulaziz.quronsanoq.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PageEntity::class, SessionEntity::class, ReadingEntity::class,
        BookmarkEntity::class, HifzEntity::class, DuaFavoriteEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun pageDao(): PageDao
    abstract fun sessionDao(): SessionDao
    abstract fun readingDao(): ReadingDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun hifzDao(): HifzDao
    abstract fun duaDao(): DuaDao

    companion object {
        const val NAME = "quron_sanoq.db"

        /** 1 -> 2: o'qish sessiyalari va bet o'qishlari jadvallari qo'shiladi. pages jadvali o'zgarmaydi. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `reading_sessions` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`startedAt` INTEGER NOT NULL, " +
                        "`endedAt` INTEGER, " +
                        "`activeMillis` INTEGER NOT NULL, " +
                        "`isManual` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_reading_sessions_startedAt` " +
                        "ON `reading_sessions` (`startedAt`)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `page_readings` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`sessionId` INTEGER NOT NULL, " +
                        "`pageNumber` INTEGER NOT NULL, " +
                        "`durationMillis` INTEGER NOT NULL, " +
                        "`readAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_page_readings_sessionId` ON `page_readings` (`sessionId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_page_readings_pageNumber` ON `page_readings` (`pageNumber`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_page_readings_readAt` ON `page_readings` (`readAt`)"
                )
            }
        }

        /** 2 -> 3: saqlanganlar, yodlash holati va sevimli duolar. Eski jadvallar o'zgarmaydi. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `bookmarks` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`kind` INTEGER NOT NULL, " +
                        "`surah` INTEGER NOT NULL, " +
                        "`ayah` INTEGER NOT NULL, " +
                        "`page` INTEGER NOT NULL, " +
                        "`note` TEXT NOT NULL, " +
                        "`color` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_bookmarks_kind_surah_ayah_page` " +
                        "ON `bookmarks` (`kind`, `surah`, `ayah`, `page`)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `hifz_pages` (" +
                        "`page` INTEGER NOT NULL, " +
                        "`status` INTEGER NOT NULL, " +
                        "`strength` INTEGER NOT NULL, " +
                        "`lastReviewDay` INTEGER, " +
                        "`memorizedDay` INTEGER, " +
                        "`reviews` INTEGER NOT NULL, " +
                        "`weak` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`page`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `dua_favorites` (" +
                        "`duaId` TEXT NOT NULL, " +
                        "`addedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`duaId`))"
                )
            }
        }

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}
