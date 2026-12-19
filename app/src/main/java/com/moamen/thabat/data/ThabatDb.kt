package com.moamen.thabat.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        Goal::class, TaskItem::class, Habit::class, HabitLog::class,
        PrayerLog::class, SunnahLog::class, QuranReading::class, HifzPage::class,
        PeriodItem::class, PeriodReview::class, SettingEntry::class,
    ],
    version = 1,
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
                ).build().also { instance = it }
            }
    }
}
