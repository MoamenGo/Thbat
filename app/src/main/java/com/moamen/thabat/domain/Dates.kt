package com.moamen.thabat.domain

import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** Calendar helpers. Weeks run Saturday → Friday. Tracking starts 1 January 2027. */
object Dates {
    val TRACKING_START: LocalDate = LocalDate.of(2027, 1, 1)

    val dayNames = listOf("السبت", "الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة")
    val shortDays = listOf("سبت", "أحد", "اثنين", "ثلاثاء", "أربعاء", "خميس", "جمعة")
    val months = listOf(
        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر",
    )

    /** Saturday = 0 … Friday = 6. */
    fun dayIndex(d: LocalDate): Int = (d.dayOfWeek.value + 1) % 7

    fun weekStart(d: LocalDate): LocalDate = d.minusDays(dayIndex(d).toLong())

    fun weekEnd(d: LocalDate): LocalDate = weekStart(d).plusDays(6)

    fun monthStart(d: LocalDate): LocalDate = d.withDayOfMonth(1)

    fun monthEnd(d: LocalDate): LocalDate = d.withDayOfMonth(d.lengthOfMonth())

    /** Week 1 starts on the year's first Saturday; days before it are week 0. */
    fun weekNumber(d: LocalDate): Int {
        val jan1 = LocalDate.of(d.year, 1, 1)
        val firstSat = jan1.plusDays(((7 - dayIndex(jan1)) % 7).toLong())
        if (d.isBefore(firstSat)) return 0
        return (ChronoUnit.DAYS.between(firstSat, weekStart(d)) / 7 + 1).toInt()
    }

    fun isTrial(d: LocalDate): Boolean = d.isBefore(TRACKING_START)

    fun monthKey(d: LocalDate): String = d.year.toString() + "-" + d.monthValue.toString().padStart(2, '0')

    fun monthName(d: LocalDate): String = months[d.monthValue - 1] + " " + d.year

    fun fullDate(d: LocalDate): String =
        dayNames[dayIndex(d)] + " " + d.dayOfMonth + " " + months[d.monthValue - 1] + " " + d.year

    fun shortDate(d: LocalDate): String = d.dayOfMonth.toString() + " " + months[d.monthValue - 1]

    fun time12(t: LocalTime): String {
        val h = if (t.hour % 12 == 0) 12 else t.hour % 12
        val m = t.minute.toString().padStart(2, '0')
        val suffix = if (t.hour < 12) "ص" else "م"
        return "$h:$m $suffix"
    }

    fun durationText(minutes: Long): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h == 0L -> "$m دقيقة"
            m == 0L -> "$h ساعة"
            else -> "$h ساعة و$m دقيقة"
        }
    }

    fun daysBetween(from: LocalDate, to: LocalDate): List<LocalDate> {
        if (to.isBefore(from)) return emptyList()
        val out = ArrayList<LocalDate>()
        var d = from
        while (!d.isAfter(to)) {
            out.add(d)
            d = d.plusDays(1)
        }
        return out
    }
}
