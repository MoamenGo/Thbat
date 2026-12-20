package com.moamen.thabat.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Dates are stored as ISO strings (yyyy-MM-dd) so they sort and compare as text. */

@Entity(tableName = "goals")
data class Goal(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val domain: String,
    val progress: Int = 0,
    val note: String = "",
    val archived: Boolean = false,
    val createdAt: String,
)

@Entity(tableName = "tasks")
data class TaskItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val date: String,
    val goalId: Long? = null,
    val domain: String = "work",
    val done: Boolean = false,
    val priority: Int = 1,
)

@Entity(tableName = "habits")
data class Habit(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val domain: String,
    val goalId: Long? = null,
    /** Bit 0 = Saturday … bit 6 = Friday. 127 = every day. */
    val daysMask: Int = 127,
    /** 1 for a yes/no habit, more for a counted habit (pages, minutes…). */
    val target: Int = 1,
    val unit: String = "",
    val archived: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: String,
)

@Entity(tableName = "habit_logs", primaryKeys = ["habitId", "date"])
data class HabitLog(val habitId: Long, val date: String, val value: Int)

/** status: 0 not logged, 1 on time, 2 late, 3 qada, 4 missed. */
@Entity(tableName = "prayer_logs", primaryKeys = ["date", "prayer"])
data class PrayerLog(val date: String, val prayer: Int, val status: Int, val jamaa: Boolean)

@Entity(tableName = "sunnah_logs", primaryKeys = ["date", "sunnah"])
data class SunnahLog(val date: String, val sunnah: Int, val done: Boolean)

@Entity(tableName = "quran_reading")
data class QuranReading(@PrimaryKey val date: String, val pages: Int)

/** mastery: 0 excellent, 1 good, 2 needs review. */
@Entity(tableName = "hifz_pages")
data class HifzPage(
    @PrimaryKey val page: Int,
    val mastery: Int = 0,
    val memorizedOn: String,
    val lastReview: String? = null,
)

/** periodType "W" (week, key = its Saturday) or "M" (month, key = yyyy-MM). */
@Entity(tableName = "period_items")
data class PeriodItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val periodType: String,
    val periodKey: String,
    val text: String,
    val done: Boolean = false,
)

@Entity(tableName = "period_reviews", primaryKeys = ["periodType", "periodKey"])
data class PeriodReview(
    val periodType: String,
    val periodKey: String,
    val wentWell: String,
    val postponed: String,
    val rating: Int,
)

@Entity(tableName = "settings")
data class SettingEntry(@PrimaryKey val key: String, val value: String)

/** status: 0 want to read, 1 reading, 2 finished. */
@Entity(tableName = "books")
data class Book(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val author: String,
    val category: String,
    val url: String,
    val status: Int = 0,
    val pagesRead: Int = 0,
    val totalPages: Int = 0,
    val suggested: Boolean = false,
    val addedAt: String,
    val finishedAt: String? = null,
    /** A downloaded PDF in app storage, or a content:// link to a PDF the user picked. */
    val localPath: String? = null,
    /** Last page opened in the in-app reader (1-based). */
    val lastPage: Int? = null,
)

@Entity(tableName = "book_logs", primaryKeys = ["bookId", "date"])
data class BookLog(val bookId: Long, val date: String, val pages: Int)

data class GoalTaskCount(val goalId: Long, val total: Int, val done: Int)
