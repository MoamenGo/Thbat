package com.moamen.thabat.data

import com.moamen.thabat.domain.AppSettings
import com.moamen.thabat.domain.DayStats
import com.moamen.thabat.domain.Dates
import com.moamen.thabat.domain.PrayTimes
import com.moamen.thabat.domain.Prayers
import com.moamen.thabat.domain.Quran
import com.moamen.thabat.domain.Scoring
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

data class PrayerSlot(val index: Int, val name: String, val time: LocalTime, val status: Int, val jamaa: Boolean)

data class HabitDay(val habit: Habit, val value: Int, val streak: Int) {
    val done: Boolean get() = value >= habit.target
}

class Repository(private val db: ThabatDb) {
    val dao: ThabatDao = db.dao()

    companion object {
        private const val BOOKS_SEEDED = "books_seeded_v1"
    }

    // ---------- Settings ----------

    val settings: Flow<AppSettings> = dao.settings().map { AppSettings.from(it) }

    suspend fun settingsOnce(): AppSettings = AppSettings.from(dao.settingsOnce())

    suspend fun setSetting(key: String, value: String) = dao.upsertSetting(SettingEntry(key, value))

    // ---------- Prayer ----------

    fun prayerTimes(date: LocalDate, s: AppSettings): PrayTimes.Times {
        val zone = ZoneId.systemDefault()
        val tz = date.atTime(12, 0).atZone(zone).offset.totalSeconds / 3600.0
        return PrayTimes.times(date, s.city.lat, s.city.lng, tz, s.offsets)
    }

    fun prayerSlots(date: LocalDate): Flow<List<PrayerSlot>> {
        val k = date.toString()
        return combine(dao.prayersBetween(k, k), settings) { logs, s ->
            val times = prayerTimes(date, s).prayers
            (0..4).map { i ->
                val log = logs.firstOrNull { it.prayer == i }
                PrayerSlot(i, Prayers.names[i], times[i], log?.status ?: 0, log?.jamaa ?: false)
            }
        }
    }

    suspend fun setPrayer(date: LocalDate, index: Int, status: Int, jamaa: Boolean) =
        dao.upsertPrayer(PrayerLog(date.toString(), index, status, jamaa))

    // ---------- Habits ----------

    fun habitDays(date: LocalDate): Flow<List<HabitDay>> {
        val from = date.minusDays(180).toString()
        return combine(dao.habits(), dao.habitLogsBetween(from, date.toString())) { habits, logs ->
            val byHabit = logs.groupBy { it.habitId }
            habits.filter { Scoring.isScheduled(it, date) }.map { h ->
                val values = byHabit[h.id].orEmpty().associate { it.date to it.value }
                HabitDay(h, values[date.toString()] ?: 0, streak(h, values, date))
            }
        }
    }

    /** Consecutive scheduled days reaching the target, ending today (or yesterday if today is still open). */
    private fun streak(habit: Habit, values: Map<String, Int>, date: LocalDate): Int {
        var d = date
        if ((values[d.toString()] ?: 0) < habit.target) d = d.minusDays(1)
        var count = 0
        repeat(180) {
            if (d.toString() < habit.createdAt) return count
            if (Scoring.isScheduled(habit, d)) {
                if ((values[d.toString()] ?: 0) >= habit.target) count++ else return count
            }
            d = d.minusDays(1)
        }
        return count
    }

    suspend fun setHabitValue(habit: Habit, date: LocalDate, value: Int) =
        dao.upsertHabitLog(HabitLog(habit.id, date.toString(), value.coerceAtLeast(0)))

    suspend fun saveHabit(habit: Habit) = dao.upsertHabit(habit)

    suspend fun deleteHabit(habit: Habit) {
        dao.deleteHabitLogs(habit.id)
        dao.deleteHabit(habit)
    }

    // ---------- Quran ----------

    /** Adds (or removes) read pages for a day and moves the khatma forward. */
    suspend fun addPages(date: LocalDate, delta: Int) {
        val k = date.toString()
        val current = dao.readingOn(k)?.pages ?: 0
        val next = (current + delta).coerceAtLeast(0)
        val applied = next - current
        if (applied == 0) return
        dao.upsertReading(QuranReading(k, next))
        val s = settingsOnce()
        var page = s.khatmaPage + applied
        var count = s.khatmaCount
        while (page >= Quran.PAGES) {
            page -= Quran.PAGES
            count++
        }
        if (page < 0) page = 0
        setSetting(AppSettings.KHATMA_PAGE, page.toString())
        setSetting(AppSettings.KHATMA_COUNT, count.toString())
    }

    suspend fun markMemorized(date: LocalDate) {
        val s = settingsOnce()
        val page = s.hifzNext.coerceIn(1, Quran.PAGES)
        dao.upsertHifz(listOf(HifzPage(page = page, mastery = 1, memorizedOn = date.toString())))
        setSetting(AppSettings.HIFZ_NEXT, (page + 1).coerceAtMost(Quran.PAGES).toString())
    }

    suspend fun addMemorizedRange(from: Int, to: Int, date: LocalDate) {
        val a = minOf(from, to).coerceIn(1, Quran.PAGES)
        val b = maxOf(from, to).coerceIn(1, Quran.PAGES)
        dao.upsertHifz((a..b).map { HifzPage(page = it, mastery = 0, memorizedOn = date.toString()) })
    }

    suspend fun reviewPages(pages: List<HifzPage>, date: LocalDate) =
        dao.upsertHifz(pages.map { it.copy(lastReview = date.toString()) })

    /** A page read in the in-app mushaf: counts one page toward today's wird and moves the khatma there. */
    suspend fun readMushafPage(date: LocalDate, page: Int) {
        val k = date.toString()
        val current = dao.readingOn(k)?.pages ?: 0
        dao.upsertReading(QuranReading(k, current + 1))
        setSetting(AppSettings.KHATMA_PAGE, page.coerceIn(0, Quran.PAGES - 1).toString())
    }

    suspend fun saveLastPage(page: Int) = setSetting(AppSettings.LAST_PAGE, page.toString())

    // ---------- Adhkar ----------

    /**
     * Morning and evening adhkar count as habits in the daily score. They are created once;
     * if the user deletes one, its key stays and it is not created again.
     */
    suspend fun ensureAdhkarHabits() {
        val keys = dao.settingsOnce().associate { it.key to it.value }
        val today = LocalDate.now().toString()
        if (keys[AppSettings.HABIT_MORNING] == null) {
            val id = dao.insertHabit(Habit(name = "أذكار الصباح", domain = "deen", sortOrder = -2, createdAt = today))
            setSetting(AppSettings.HABIT_MORNING, id.toString())
        }
        if (keys[AppSettings.HABIT_EVENING] == null) {
            val id = dao.insertHabit(Habit(name = "أذكار المساء", domain = "deen", sortOrder = -1, createdAt = today))
            setSetting(AppSettings.HABIT_EVENING, id.toString())
        }
    }

    /** Marks the matching habit done when a morning or evening adhkar session is finished. */
    suspend fun completeAdhkar(groupId: String, date: LocalDate) {
        val s = settingsOnce()
        val habitId = when (groupId) {
            "morning" -> s.adhkarMorningHabit
            "evening" -> s.adhkarEveningHabit
            else -> null
        } ?: return
        dao.upsertHabitLog(HabitLog(habitId, date.toString(), 1))
    }

    // ---------- Reading ----------

    /** Adds the suggested free books once (and again after a full reset). */
    suspend fun ensureSeedBooks(json: String) {
        if (dao.settingsOnce().any { it.key == BOOKS_SEEDED }) return
        val root = org.json.JSONObject(json)
        val arr = root.getJSONArray("books")
        val today = LocalDate.now().toString()
        dao.insertBooks((0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Book(
                title = o.getString("title"),
                author = o.optString("author"),
                category = o.getString("category"),
                url = o.getString("url"),
                suggested = true,
                addedAt = today,
            )
        })
        setSetting(BOOKS_SEEDED, "1")
    }

    /** Logs pages read today for a book and finishes it when the last page is reached. */
    suspend fun addBookPages(book: Book, pages: Int, date: LocalDate) {
        if (pages <= 0) return
        val k = date.toString()
        val log = dao.bookLogOn(book.id, k)
        dao.upsertBookLog(BookLog(book.id, k, (log?.pages ?: 0) + pages))
        var read = book.pagesRead + pages
        if (book.totalPages > 0) read = read.coerceAtMost(book.totalPages)
        val finished = book.totalPages > 0 && read >= book.totalPages
        dao.upsertBook(
            book.copy(
                pagesRead = read,
                status = if (finished) 2 else 1,
                finishedAt = if (finished) k else book.finishedAt,
            ),
        )
    }

    suspend fun setBookStatus(book: Book, status: Int, date: LocalDate) =
        dao.upsertBook(book.copy(status = status, finishedAt = if (status == 2) date.toString() else null))

    suspend fun deleteBook(book: Book) {
        dao.deleteBookLogs(book.id)
        dao.deleteBook(book)
    }

    // ---------- Stats ----------

    private class Raw(
        val prayers: List<PrayerLog>,
        val habits: List<Habit>,
        val habitLogs: List<HabitLog>,
        val tasks: List<TaskItem>,
        val reading: List<QuranReading>,
    )

    fun dayStatsBetween(from: LocalDate, to: LocalDate): Flow<List<DayStats>> {
        val f = from.toString()
        val t = to.toString()
        val raw = combine(
            dao.prayersBetween(f, t),
            dao.habits(),
            dao.habitLogsBetween(f, t),
            dao.tasksBetween(f, t),
            dao.readingBetween(f, t),
        ) { p, h, hl, tk, r -> Raw(p, h, hl, tk, r) }
        return combine(raw, settings) { r, s ->
            val prayersByDay = r.prayers.groupBy { it.date }
            val logsByDay = r.habitLogs.groupBy { it.date }
            val tasksByDay = r.tasks.groupBy { it.date }
            val pagesByDay = r.reading.associate { it.date to it.pages }
            Dates.daysBetween(from, to).map { d ->
                val k = d.toString()
                Scoring.computeDay(
                    date = d,
                    prayers = prayersByDay[k].orEmpty(),
                    habits = r.habits,
                    habitLogs = logsByDay[k].orEmpty(),
                    tasks = tasksByDay[k].orEmpty(),
                    pages = pagesByDay[k] ?: 0,
                    settings = s,
                )
            }
        }
    }

    // ---------- Reset ----------

    suspend fun clearAll() = withContext(Dispatchers.IO) { db.clearAllTables() }
}
