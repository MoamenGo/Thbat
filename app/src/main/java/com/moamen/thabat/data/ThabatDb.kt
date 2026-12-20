package com.moamen.thabat.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Version 2 adds the reading library. Existing data is kept. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `books` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, " +
                "`author` TEXT NOT NULL, `category` TEXT NOT NULL, `url` TEXT NOT NULL, `status` INTEGER NOT NULL, " +
                "`pagesRead` INTEGER NOT NULL, `totalPages` INTEGER NOT NULL, `suggested` INTEGER NOT NULL, " +
                "`addedAt` TEXT NOT NULL, `finishedAt` TEXT)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `book_logs` (`bookId` INTEGER NOT NULL, `date` TEXT NOT NULL, " +
                "`pages` INTEGER NOT NULL, PRIMARY KEY(`bookId`, `date`))",
        )
    }
}

/** Version 3 lets a book keep a local PDF and the last page read. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `books` ADD COLUMN `localPath` TEXT")
        db.execSQL("ALTER TABLE `books` ADD COLUMN `lastPage` INTEGER")
    }
}

@Database(
    entities = [
        Goal::class, TaskItem::class, Habit::class, HabitLog::class,
        PrayerLog::class, SunnahLog::class, QuranReading::class, HifzPage::class,
        PeriodItem::class, PeriodReview::class, SettingEntry::class,
        Book::class, BookLog::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class ThabatDb : RoomDatabase() {
    abstract fun dao(): ThabatDao

    companion object {
        @Volatile
        private var instance: ThabatDb? = null

        fun get(context: Context): ThabatDb =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ThabatDb::class.java,
                    "thabat.db",
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { instance = it }
            }
    }
}
