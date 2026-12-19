package com.moamen.thabat.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.moamen.thabat.MainActivity
import com.moamen.thabat.R
import com.moamen.thabat.ThabatApp
import com.moamen.thabat.domain.Prayers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Keeps exactly one alarm pending: the next reminder or adhan. When it fires it shows the
 * notification and schedules the following one, so the chain survives day changes.
 */
object PrayerScheduler {
    private const val CHANNEL = "prayer"
    private const val REQUEST = 1001
    private const val EXTRA_TITLE = "title"
    private const val EXTRA_TEXT = "text"

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL, "تنبيهات الصلاة", NotificationManager.IMPORTANCE_HIGH)
        channel.description = "تنبيه قبل الصلاة وعند الأذان"
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun alarmIntent(context: Context, title: String, text: String): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java)
            .putExtra(EXTRA_TITLE, title)
            .putExtra(EXTRA_TEXT, text)
        return PendingIntent.getBroadcast(
            context, REQUEST, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    suspend fun scheduleNext(context: Context) {
        val app = context.applicationContext as ThabatApp
        val repo = app.repository
        val s = repo.settingsOnce()
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        if (!s.notifications) {
            alarmManager.cancel(alarmIntent(context, "", ""))
            return
        }

        val now = LocalDateTime.now()
        data class Event(val at: LocalDateTime, val title: String, val text: String)
        val events = ArrayList<Event>()
        for (offset in 0L..1L) {
            val day = LocalDate.now().plusDays(offset)
            repo.prayerTimes(day, s).prayers.forEachIndexed { i, time ->
                val at = day.atTime(time)
                val name = Prayers.names[i]
                if (s.remindBefore > 0) {
                    events.add(Event(at.minusMinutes(s.remindBefore.toLong()), "$name بعد ${s.remindBefore} دقائق", "استعد لصلاة $name"))
                }
                events.add(Event(at, "حان الآن موعد صلاة $name", "بعد ما تصلي سجّلها في ثبات"))
            }
        }
        val next = events.filter { it.at.isAfter(now) }.minByOrNull { it.at } ?: return
        val millis = next.at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val pending = alarmIntent(context, next.title, next.text)
        try {
            if (Build.VERSION.SDK_INT < 31 || alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pending)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pending)
            }
        } catch (e: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pending)
        }
    }

    fun scheduleNextAsync(context: Context) {
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch { scheduleNext(appContext) }
    }

    @SuppressLint("MissingPermission")
    fun show(context: Context, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify((System.currentTimeMillis() % 100000).toInt(), notification)
    }

    internal fun handle(context: Context, intent: Intent) {
        val title = intent.getStringExtra(EXTRA_TITLE)
        if (!title.isNullOrEmpty()) show(context, title, intent.getStringExtra(EXTRA_TEXT).orEmpty())
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        PrayerScheduler.handle(context, intent)
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                PrayerScheduler.scheduleNext(context.applicationContext)
            } finally {
                pending.finish()
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                PrayerScheduler.scheduleNext(context.applicationContext)
            } finally {
                pending.finish()
            }
        }
    }
}
