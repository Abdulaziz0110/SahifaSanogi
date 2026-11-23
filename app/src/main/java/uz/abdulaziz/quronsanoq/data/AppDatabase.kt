package uz.abdulaziz.quronsanoq.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [PageEntity::class, SessionEntity::class, ReadingEntity::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun pageDao(): PageDao
    abstract fun sessionDao(): SessionDao
    abstract fun readingDao(): ReadingDao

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

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, NAME)
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
