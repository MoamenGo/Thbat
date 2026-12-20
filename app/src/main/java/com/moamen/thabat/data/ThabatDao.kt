package com.moamen.thabat.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ThabatDao {

    // Goals
    @Query("SELECT * FROM goals WHERE archived = 0 ORDER BY id")
    fun goals(): Flow<List<Goal>>

    @Upsert
    suspend fun upsertGoal(goal: Goal)

    @Delete
    suspend fun deleteGoal(goal: Goal)

    // Tasks
    @Query("SELECT * FROM tasks WHERE date = :date ORDER BY done, priority DESC, id")
    fun tasksOn(date: String): Flow<List<TaskItem>>

    @Query("SELECT * FROM tasks WHERE date BETWEEN :from AND :to")
    fun tasksBetween(from: String, to: String): Flow<List<TaskItem>>

    @Query("SELECT goalId AS goalId, COUNT(*) AS total, SUM(done) AS done FROM tasks WHERE goalId IS NOT NULL GROUP BY goalId")
    fun goalTaskCounts(): Flow<List<GoalTaskCount>>

    @Upsert
    suspend fun upsertTask(task: TaskItem)

    @Delete
    suspend fun deleteTask(task: TaskItem)

    // Habits
    @Query("SELECT * FROM habits WHERE archived = 0 ORDER BY sortOrder, id")
    fun habits(): Flow<List<Habit>>

    @Upsert
    suspend fun upsertHabit(habit: Habit)

    @Insert
    suspend fun insertHabit(habit: Habit): Long

    @Delete
    suspend fun deleteHabit(habit: Habit)

    @Query("DELETE FROM habit_logs WHERE habitId = :habitId")
    suspend fun deleteHabitLogs(habitId: Long)

    @Query("SELECT * FROM habit_logs WHERE date BETWEEN :from AND :to")
    fun habitLogsBetween(from: String, to: String): Flow<List<HabitLog>>

    @Upsert
    suspend fun upsertHabitLog(log: HabitLog)

    // Prayer
    @Query("SELECT * FROM prayer_logs WHERE date BETWEEN :from AND :to")
    fun prayersBetween(from: String, to: String): Flow<List<PrayerLog>>

    @Upsert
    suspend fun upsertPrayer(log: PrayerLog)

    @Query("SELECT * FROM sunnah_logs WHERE date BETWEEN :from AND :to")
    fun sunnahBetween(from: String, to: String): Flow<List<SunnahLog>>

    @Upsert
    suspend fun upsertSunnah(log: SunnahLog)

    // Quran
    @Query("SELECT * FROM quran_reading WHERE date BETWEEN :from AND :to")
    fun readingBetween(from: String, to: String): Flow<List<QuranReading>>

    @Query("SELECT * FROM quran_reading WHERE date = :date")
    suspend fun readingOn(date: String): QuranReading?

    @Upsert
    suspend fun upsertReading(reading: QuranReading)

    @Query("SELECT * FROM hifz_pages ORDER BY page DESC")
    fun hifzPages(): Flow<List<HifzPage>>

    @Upsert
    suspend fun upsertHifz(pages: List<HifzPage>)

    @Delete
    suspend fun deleteHifz(page: HifzPage)

    // Weekly and monthly follow-up
    @Query("SELECT * FROM period_items WHERE periodType = :type AND periodKey = :key ORDER BY id")
    fun periodItems(type: String, key: String): Flow<List<PeriodItem>>

    @Upsert
    suspend fun upsertPeriodItem(item: PeriodItem)

    @Delete
    suspend fun deletePeriodItem(item: PeriodItem)

    @Query("SELECT * FROM period_reviews WHERE periodType = :type AND periodKey = :key")
    fun periodReview(type: String, key: String): Flow<PeriodReview?>

    @Upsert
    suspend fun upsertReview(review: PeriodReview)

    // Reading
    @Query("SELECT * FROM books ORDER BY status = 1 DESC, id")
    fun books(): Flow<List<Book>>

    @Query("SELECT * FROM books WHERE status = 1 ORDER BY id")
    fun booksReading(): Flow<List<Book>>

    @Upsert
    suspend fun upsertBook(book: Book)

    @Insert
    suspend fun insertBook(book: Book): Long

    @Query("SELECT * FROM books WHERE id = :id")
    fun bookFlow(id: Long): Flow<Book?>

    @Query("SELECT * FROM books WHERE id = :id")
    suspend fun bookOnce(id: Long): Book?

    @Delete
    suspend fun deleteBook(book: Book)

    @Query("DELETE FROM book_logs WHERE bookId = :bookId")
    suspend fun deleteBookLogs(bookId: Long)

    @Query("SELECT * FROM book_logs WHERE date BETWEEN :from AND :to")
    fun bookLogsBetween(from: String, to: String): Flow<List<BookLog>>

    @Query("SELECT * FROM book_logs WHERE bookId = :bookId AND date = :date")
    suspend fun bookLogOn(bookId: Long, date: String): BookLog?

    @Upsert
    suspend fun upsertBookLog(log: BookLog)

    // Settings
    @Query("SELECT * FROM settings")
    fun settings(): Flow<List<SettingEntry>>

    @Query("SELECT * FROM settings")
    suspend fun settingsOnce(): List<SettingEntry>

    @Upsert
    suspend fun upsertSetting(entry: SettingEntry)

    // Backup
    @Query("SELECT * FROM goals") suspend fun allGoals(): List<Goal>
    @Query("SELECT * FROM tasks") suspend fun allTasks(): List<TaskItem>
    @Query("SELECT * FROM habits") suspend fun allHabits(): List<Habit>
    @Query("SELECT * FROM habit_logs") suspend fun allHabitLogs(): List<HabitLog>
    @Query("SELECT * FROM prayer_logs") suspend fun allPrayers(): List<PrayerLog>
    @Query("SELECT * FROM sunnah_logs") suspend fun allSunnah(): List<SunnahLog>
    @Query("SELECT * FROM quran_reading") suspend fun allReading(): List<QuranReading>
    @Query("SELECT * FROM hifz_pages") suspend fun allHifz(): List<HifzPage>
    @Query("SELECT * FROM period_items") suspend fun allPeriodItems(): List<PeriodItem>
    @Query("SELECT * FROM period_reviews") suspend fun allReviews(): List<PeriodReview>
    @Query("SELECT * FROM books") suspend fun allBooks(): List<Book>
    @Query("SELECT * FROM book_logs") suspend fun allBookLogs(): List<BookLog>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertGoals(items: List<Goal>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertTasks(items: List<TaskItem>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertHabits(items: List<Habit>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertHabitLogs(items: List<HabitLog>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertPrayers(items: List<PrayerLog>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertSunnah(items: List<SunnahLog>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertReading(items: List<QuranReading>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertHifz(items: List<HifzPage>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertPeriodItems(items: List<PeriodItem>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertReviews(items: List<PeriodReview>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertSettings(items: List<SettingEntry>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertBooks(items: List<Book>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertBookLogs(items: List<BookLog>)
}
