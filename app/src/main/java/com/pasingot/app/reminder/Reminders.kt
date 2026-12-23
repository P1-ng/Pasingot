package com.pasingot.app.reminder

import android.Manifest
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
import com.pasingot.app.MainActivity
import com.pasingot.app.R
import com.pasingot.app.data.Phrases
import com.pasingot.app.data.Store
import com.pasingot.app.domain.PlanBuilder
import com.pasingot.app.domain.daysOn
import com.pasingot.app.model.AppData
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object Reminders {
    private const val CHANNEL = "workout"
    private const val NOTIFICATION = 1

    /** The next training day and time after [now], or null when reminders are off. */
    fun nextTime(data: AppData, now: LocalDateTime): LocalDateTime? {
        if (!data.reminder.on || data.profile == null) return null
        val time = LocalTime.of(data.reminder.hour, data.reminder.minute)
        return (0L..7L).map { now.toLocalDate().plusDays(it) }
            .filter { it.dayOfWeek.value in data.schedules.daysOn(it.toEpochDay()) }
            .map { it.atTime(time) }
            .firstOrNull { it.isAfter(now) }
    }

    fun schedule(context: Context, data: AppData) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val intent = PendingIntent.getBroadcast(
            context, 0, Intent(context, ReminderReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val next = nextTime(data, LocalDateTime.now())
        if (next == null) {
            alarms.cancel(intent)
            return
        }
        val at = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
        }
    }

    fun allowed(context: Context): Boolean =
        (Build.VERSION.SDK_INT < 33 ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun show(context: Context, data: AppData) {
        val profile = data.profile ?: return
        val today = LocalDate.now()
        if (!allowed(context) || data.workouts.any { it.counts && it.day == today.toEpochDay() }) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Workout reminders", NotificationManager.IMPORTANCE_DEFAULT),
        )
        val plan = PlanBuilder.forDay(data, profile, today)
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        manager.notify(
            NOTIFICATION,
            NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(context.getColor(R.color.brand_heat))
                .setContentTitle("${Phrases.start.bisaya} ${Phrases.start.english}")
                .setContentText("Today: ${plan.title}, about ${plan.minutes} minutes.")
                .setContentIntent(open)
                .setAutoCancel(true)
                .build(),
        )
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val data = Store.get(context).data.value
        if (data.reminder.on) Reminders.show(context, data)
        Reminders.schedule(context, data)
    }
}

/** Alarms are lost on restart, and move when the clock changes, so set them again. */
class RescheduleReceiver : BroadcastReceiver() {
    private val expected = setOf(
        Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
        Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
    )
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action in expected) Reminders.schedule(context, Store.get(context).data.value)
    }
}
