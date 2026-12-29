package com.ploza.app.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.ploza.app.domain.NotificationPref
import com.ploza.app.domain.NotificationType
import java.util.Calendar

/**
 * F10 — Planificateur local des 9 événements de notifications PLŌZA (horaires configurables).
 */
object ReminderScheduler {

    fun scheduleAll(context: Context, prefs: List<NotificationPref>) {
        ReminderReceiver.ensureChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        prefs.forEach { pref ->
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                putExtra(ReminderReceiver.EXTRA_TYPE, pref.type.name)
            }
            val pi = PendingIntent.getBroadcast(
                context,
                pref.type.ordinal,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            // GOAL_REACHED est déclenché immédiatement à 100 %, pas via alarme périodique
            if (!pref.enabled || pref.type == NotificationType.GOAL_REACHED) {
                alarmManager.cancel(pi)
            } else {
                val now = System.currentTimeMillis()
                val cal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, pref.hour.coerceIn(0, 23))
                    set(Calendar.MINUTE, pref.minute.coerceIn(0, 59))
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val intervalMillis = when (pref.type) {
                    NotificationType.WEEKLY_RECONCILIATION -> {
                        cal.set(Calendar.DAY_OF_WEEK, Calendar.SATURDAY)
                        if (cal.timeInMillis <= now) cal.add(Calendar.WEEK_OF_YEAR, 1)
                        AlarmManager.INTERVAL_DAY * 7L
                    }
                    NotificationType.RECONCILIATION_MISSED,
                    NotificationType.WEEKLY_REPORT -> {
                        cal.set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
                        if (cal.timeInMillis <= now) cal.add(Calendar.WEEK_OF_YEAR, 1)
                        AlarmManager.INTERVAL_DAY * 7L
                    }
                    else -> {
                        if (cal.timeInMillis <= now) cal.add(Calendar.DAY_OF_YEAR, 1)
                        AlarmManager.INTERVAL_DAY
                    }
                }
                alarmManager.setInexactRepeating(
                    AlarmManager.RTC_WAKEUP,
                    cal.timeInMillis,
                    intervalMillis,
                    pi
                )
            }
        }
    }
}
