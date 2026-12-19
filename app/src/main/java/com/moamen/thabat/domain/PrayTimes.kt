package com.moamen.thabat.domain

import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/**
 * Offline prayer times (port of the classic PrayTimes algorithm).
 * Default angles are the Egyptian General Authority of Survey: Fajr 19.5°, Isha 17.5°, Shafi'i Asr.
 */
object PrayTimes {

    data class Times(val prayers: List<LocalTime>, val sunrise: LocalTime)

    private fun rad(d: Double) = d * PI / 180.0
    private fun deg(r: Double) = r * 180.0 / PI
    private fun dsin(d: Double) = sin(rad(d))
    private fun dcos(d: Double) = cos(rad(d))
    private fun dtan(d: Double) = tan(rad(d))
    private fun dasin(x: Double) = deg(asin(x))
    private fun dacos(x: Double) = deg(acos(x))
    private fun datan2(y: Double, x: Double) = deg(atan2(y, x))
    private fun dacot(x: Double) = deg(atan(1.0 / x))

    private fun fix(a: Double, b: Double): Double {
        val r = a - b * floor(a / b)
        return if (r < 0) r + b else r
    }

    private fun julian(y: Int, m: Int, d: Int): Double {
        var year = y
        var month = m
        if (month <= 2) {
            year -= 1
            month += 12
        }
        val a = floor(year / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (year + 4716)) + floor(30.6001 * (month + 1)) + d + b - 1524.5
    }

    private class Sun(val decl: Double, val eqt: Double)

    private fun sunPosition(jd: Double): Sun {
        val d = jd - 2451545.0
        val g = fix(357.529 + 0.98560028 * d, 360.0)
        val q = fix(280.459 + 0.98564736 * d, 360.0)
        val l = fix(q + 1.915 * dsin(g) + 0.020 * dsin(2 * g), 360.0)
        val e = 23.439 - 0.00000036 * d
        val ra = datan2(dcos(e) * dsin(l), dcos(l)) / 15.0
        val eqt = q / 15.0 - fix(ra, 24.0)
        val decl = dasin(dsin(e) * dsin(l))
        return Sun(decl, eqt)
    }

    fun compute(
        date: LocalDate,
        lat: Double,
        lng: Double,
        timeZoneHours: Double,
        fajrAngle: Double = 19.5,
        ishaAngle: Double = 17.5,
    ): DoubleArray {
        val jd = julian(date.year, date.monthValue, date.dayOfMonth) - lng / (15.0 * 24.0)

        fun midDay(t: Double): Double = fix(12 - sunPosition(jd + t).eqt, 24.0)

        fun angleTime(angle: Double, t: Double, beforeNoon: Boolean): Double {
            val decl = sunPosition(jd + t).decl
            val noon = midDay(t)
            val x = (-dsin(angle) - dsin(decl) * dsin(lat)) / (dcos(decl) * dcos(lat))
            val span = dacos(x.coerceIn(-1.0, 1.0)) / 15.0
            return if (beforeNoon) noon - span else noon + span
        }

        fun asrTime(factor: Double, t: Double): Double {
            val decl = sunPosition(jd + t).decl
            val angle = -dacot(factor + dtan(abs(lat - decl)))
            return angleTime(angle, t, false)
        }

        val p = doubleArrayOf(5.0, 6.0, 12.0, 13.0, 18.0, 18.0).map { it / 24.0 }
        val raw = doubleArrayOf(
            angleTime(fajrAngle, p[0], true),
            angleTime(0.833, p[1], true),
            midDay(p[2]),
            asrTime(1.0, p[3]),
            angleTime(0.833, p[4], false),
            angleTime(ishaAngle, p[5], false),
        )
        return DoubleArray(raw.size) { i -> raw[i] + timeZoneHours - lng / 15.0 }
    }

    /** Hours (may be fractional or slightly out of 0..24) to a clock time. */
    fun toLocalTime(hours: Double): LocalTime {
        var minutes = (hours * 60.0).roundToInt()
        minutes = ((minutes % 1440) + 1440) % 1440
        return LocalTime.of(minutes / 60, minutes % 60)
    }

    /** Five prayers (with per-prayer minute offsets) plus sunrise. */
    fun times(date: LocalDate, lat: Double, lng: Double, tz: Double, offsets: List<Int>): Times {
        val h = compute(date, lat, lng, tz)
        val prayerHours = listOf(h[0], h[2], h[3], h[4], h[5])
        val prayers = prayerHours.mapIndexed { i, v -> toLocalTime(v + (offsets.getOrElse(i) { 0 }) / 60.0) }
        return Times(prayers, toLocalTime(h[1]))
    }
}
