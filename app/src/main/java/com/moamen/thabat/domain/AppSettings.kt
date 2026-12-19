package com.moamen.thabat.domain

import com.moamen.thabat.data.SettingEntry

data class AppSettings(
    val cityIndex: Int = 0,
    /** Minutes added to each of the five prayers. */
    val offsets: List<Int> = listOf(0, 0, 0, 0, 0),
    val remindBefore: Int = 10,
    val notifications: Boolean = true,
    val wirdTarget: Int = 10,
    /** Day indexes (Saturday = 0) used for revision instead of new memorization. */
    val reviewDays: Set<Int> = setOf(5, 6),
    val hifzNext: Int = 1,
    val khatmaPage: Int = 0,
    val khatmaCount: Int = 0,
    val weightPrayer: Int = 30,
    val weightHabits: Int = 25,
    val weightTasks: Int = 25,
    val weightQuran: Int = 20,
    val lastPage: Int = 1,
    val adhkarMorningHabit: Long? = null,
    val adhkarEveningHabit: Long? = null,
) {
    val city: City get() = Cities.list.getOrElse(cityIndex) { Cities.list[0] }

    companion object {
        const val CITY = "city"
        const val OFFSETS = "offsets"
        const val REMIND = "remind_before"
        const val NOTIFY = "notifications"
        const val WIRD = "wird_target"
        const val REVIEW_DAYS = "review_days"
        const val HIFZ_NEXT = "hifz_next"
        const val KHATMA_PAGE = "khatma_page"
        const val KHATMA_COUNT = "khatma_count"
        const val WEIGHTS = "weights"
        const val LAST_PAGE = "mushaf_last_page"
        const val HABIT_MORNING = "habit_adhkar_morning"
        const val HABIT_EVENING = "habit_adhkar_evening"

        fun from(entries: List<SettingEntry>): AppSettings {
            val m = entries.associate { it.key to it.value }
            val d = AppSettings()
            val weights = m[WEIGHTS]?.split(",")?.mapNotNull { it.trim().toIntOrNull() }?.takeIf { it.size == 4 }
            return AppSettings(
                cityIndex = m[CITY]?.toIntOrNull() ?: d.cityIndex,
                offsets = m[OFFSETS]?.split(",")?.mapNotNull { it.trim().toIntOrNull() }?.takeIf { it.size == 5 } ?: d.offsets,
                remindBefore = m[REMIND]?.toIntOrNull() ?: d.remindBefore,
                notifications = m[NOTIFY]?.toBooleanStrictOrNull() ?: d.notifications,
                wirdTarget = m[WIRD]?.toIntOrNull() ?: d.wirdTarget,
                reviewDays = m[REVIEW_DAYS]?.let { s -> s.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet() } ?: d.reviewDays,
                hifzNext = m[HIFZ_NEXT]?.toIntOrNull() ?: d.hifzNext,
                khatmaPage = m[KHATMA_PAGE]?.toIntOrNull() ?: d.khatmaPage,
                khatmaCount = m[KHATMA_COUNT]?.toIntOrNull() ?: d.khatmaCount,
                weightPrayer = weights?.get(0) ?: d.weightPrayer,
                weightHabits = weights?.get(1) ?: d.weightHabits,
                weightTasks = weights?.get(2) ?: d.weightTasks,
                weightQuran = weights?.get(3) ?: d.weightQuran,
                lastPage = m[LAST_PAGE]?.toIntOrNull() ?: d.lastPage,
                adhkarMorningHabit = m[HABIT_MORNING]?.toLongOrNull(),
                adhkarEveningHabit = m[HABIT_EVENING]?.toLongOrNull(),
            )
        }
    }
}
