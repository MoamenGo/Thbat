package com.moamen.thabat.ui.today

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moamen.thabat.ThabatApp
import com.moamen.thabat.data.Book
import com.moamen.thabat.data.Goal
import com.moamen.thabat.data.HabitDay
import com.moamen.thabat.data.PrayerSlot
import com.moamen.thabat.data.TaskItem
import com.moamen.thabat.domain.AppSettings
import com.moamen.thabat.domain.DayStats
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class TodayState(
    val date: LocalDate = LocalDate.now(),
    val prayers: List<PrayerSlot> = emptyList(),
    val habits: List<HabitDay> = emptyList(),
    val tasks: List<TaskItem> = emptyList(),
    val goals: List<Goal> = emptyList(),
    val pages: Int = 0,
    val settings: AppSettings = AppSettings(),
    val stats: DayStats? = null,
    val reading: List<Book> = emptyList(),
)

private class Part1(val prayers: List<PrayerSlot>, val habits: List<HabitDay>, val tasks: List<TaskItem>)
private class Part2(val pages: Int, val settings: AppSettings, val goals: List<Goal>, val stats: DayStats?, val reading: List<Book>)

@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as ThabatApp).repository
    private val date = MutableStateFlow(LocalDate.now())

    val state: StateFlow<TodayState> = date.flatMapLatest { d ->
        val k = d.toString()
        val a = combine(repo.prayerSlots(d), repo.habitDays(d), repo.dao.tasksOn(k)) { p, h, t -> Part1(p, h, t) }
        val b = combine(
            repo.dao.readingBetween(k, k), repo.settings, repo.dao.goals(), repo.dayStatsBetween(d, d), repo.dao.booksReading(),
        ) { r, s, g, st, books ->
            Part2(r.firstOrNull()?.pages ?: 0, s, g, st.firstOrNull(), books)
        }
        combine(a, b) { x, y -> TodayState(d, x.prayers, x.habits, x.tasks, y.goals, y.pages, y.settings, y.stats, y.reading) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayState())

    fun shiftDay(days: Long) {
        date.value = date.value.plusDays(days)
    }

    fun goToday() {
        date.value = LocalDate.now()
    }

    fun togglePrayer(slot: PrayerSlot) = viewModelScope.launch {
        repo.setPrayer(date.value, slot.index, if (slot.status == 1) 0 else 1, slot.jamaa)
    }

    fun toggleHabit(day: HabitDay) = viewModelScope.launch {
        repo.setHabitValue(day.habit, date.value, if (day.done) 0 else day.habit.target)
    }

    fun stepHabit(day: HabitDay, delta: Int) = viewModelScope.launch {
        repo.setHabitValue(day.habit, date.value, day.value + delta)
    }

    fun addTask(title: String, goal: Goal?) = viewModelScope.launch {
        if (title.isBlank()) return@launch
        repo.dao.upsertTask(
            TaskItem(title = title.trim(), date = date.value.toString(), goalId = goal?.id, domain = goal?.domain ?: "work"),
        )
    }

    fun updateTask(task: TaskItem) = viewModelScope.launch { repo.dao.upsertTask(task) }

    fun toggleTask(task: TaskItem) = viewModelScope.launch { repo.dao.upsertTask(task.copy(done = !task.done)) }

    fun deleteTask(task: TaskItem) = viewModelScope.launch { repo.dao.deleteTask(task) }

    fun moveTaskToTomorrow(task: TaskItem) = viewModelScope.launch {
        repo.dao.upsertTask(task.copy(date = LocalDate.parse(task.date).plusDays(1).toString()))
    }

    fun addPages(delta: Int) = viewModelScope.launch { repo.addPages(date.value, delta) }

    fun addBookPages(book: Book, pages: Int) = viewModelScope.launch { repo.addBookPages(book, pages, date.value) }
}
