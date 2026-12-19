package com.moamen.thabat.domain

import com.moamen.thabat.data.Habit
import com.moamen.thabat.data.HabitLog
import com.moamen.thabat.data.PrayerLog
import com.moamen.thabat.data.TaskItem
import java.time.LocalDate
import kotlin.math.min
import kotlin.math.roundToInt

data class DayStats(
    val date: LocalDate,
    val score: Int,
    val planned: Int,
    val done: Int,
    val prayersOnTime: Int,
    val prayersLogged: Int,
    val jamaa: Int,
    val pages: Int,
    val byDomain: Map<String, Int>,
)

object Scoring {

    fun isScheduled(habit: Habit, date: LocalDate): Boolean {
        if (date.toString() < habit.createdAt) return false
        return (habit.daysMask shr Dates.dayIndex(date)) and 1 == 1
    }

    /**
     * Daily commitment score (0–100): a weighted average of prayer, habits, tasks and Quran.
     * A part with nothing planned that day hands its weight to the others.
     */
    fun computeDay(
        date: LocalDate,
        prayers: List<PrayerLog>,
        habits: List<Habit>,
        habitLogs: List<HabitLog>,
        tasks: List<TaskItem>,
        pages: Int,
        settings: AppSettings,
    ): DayStats {
        val byDomain = HashMap<String, Int>()
        fun add(key: String, n: Int = 1) {
            if (n > 0) byDomain[key] = (byDomain[key] ?: 0) + n
        }

        val statuses = (0..4).map { i -> prayers.firstOrNull { it.prayer == i }?.status ?: 0 }
        val prayerPart = statuses.sumOf { Prayers.weight(it) } / 5.0
        val logged = statuses.count { Prayers.isLogged(it) }
        add(Domain.DEEN.key, logged)

        val scheduled = habits.filter { isScheduled(it, date) }
        val logByHabit = habitLogs.associate { it.habitId to it.value }
        var habitsDone = 0
        val habitPart: Double? = if (scheduled.isEmpty()) null else {
            scheduled.sumOf { h ->
                val v = logByHabit[h.id] ?: 0
                if (v >= h.target) {
                    habitsDone++
                    add(h.domain)
                }
                min(1.0, v.toDouble() / h.target.coerceAtLeast(1))
            } / scheduled.size
        }

        val tasksDone = tasks.count { it.done }
        tasks.filter { it.done }.forEach { add(it.domain) }
        val taskPart: Double? = if (tasks.isEmpty()) null else tasksDone.toDouble() / tasks.size

        val quranPart: Double? = if (settings.wirdTarget <= 0) null else min(1.0, pages.toDouble() / settings.wirdTarget)
        val wirdDone = settings.wirdTarget > 0 && pages >= settings.wirdTarget
        if (wirdDone) add(Domain.DEEN.key)

        val parts = listOf(
            settings.weightPrayer to prayerPart,
            settings.weightHabits to habitPart,
            settings.weightTasks to taskPart,
            settings.weightQuran to quranPart,
        ).filter { it.second != null && it.first > 0 }
        val totalWeight = parts.sumOf { it.first }
        val score = if (totalWeight == 0) 0 else
            (parts.sumOf { it.first * it.second!! } / totalWeight * 100).roundToInt()

        val planned = 5 + scheduled.size + tasks.size + if (settings.wirdTarget > 0) 1 else 0
        val done = logged + habitsDone + tasksDone + if (wirdDone) 1 else 0

        return DayStats(
            date = date,
            score = score,
            planned = planned,
            done = done,
            prayersOnTime = statuses.count { it == 1 },
            prayersLogged = logged,
            jamaa = prayers.count { it.jamaa },
            pages = pages,
            byDomain = byDomain,
        )
    }
}
