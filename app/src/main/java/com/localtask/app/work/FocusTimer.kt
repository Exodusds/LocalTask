package com.localtask.app.work

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.localtask.app.MainActivity
import com.localtask.app.R

/** 25-minute timer. Only the end time is stored, so it survives the app being closed. */
object FocusTimer {
    const val DURATION = 25 * 60_000L

    private fun prefs(c: Context) = c.getSharedPreferences("timer", Context.MODE_PRIVATE)

    fun isRunning(c: Context) = prefs(c).getLong("end", 0) > System.currentTimeMillis()

    fun remaining(c: Context): Long {
        val end = prefs(c).getLong("end", 0)
        return when {
            end == 0L -> prefs(c).getLong("left", DURATION)
            end > System.currentTimeMillis() -> end - System.currentTimeMillis()
            else -> DURATION
        }
    }

    fun start(c: Context) {
        val end = System.currentTimeMillis() + remaining(c)
        prefs(c).edit().putLong("end", end).apply()
        val alarms = c.getSystemService(AlarmManager::class.java)
        if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, end, alarmIntent(c))
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, end, alarmIntent(c))
        }
    }

    fun pause(c: Context) {
        val left = remaining(c)
        prefs(c).edit().putLong("end", 0).putLong("left", left).apply()
        c.getSystemService(AlarmManager::class.java).cancel(alarmIntent(c))
    }

    fun reset(c: Context) {
        prefs(c).edit().clear().apply()
        c.getSystemService(AlarmManager::class.java).cancel(alarmIntent(c))
    }

    private fun alarmIntent(c: Context): PendingIntent = PendingIntent.getBroadcast(
        c, 1, Intent(c, FocusReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

class FocusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        FocusTimer.reset(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel("focus", "Focus timer", NotificationManager.IMPORTANCE_HIGH)
        )
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        manager.notify(
            1,
            NotificationCompat.Builder(context, "focus")
                .setSmallIcon(R.drawable.ic_check)
                .setContentTitle("Focus session complete")
                .setContentText("25 minutes done. Take a short break.")
                .setContentIntent(open)
                .setAutoCancel(true)
                .build(),
        )
    }
}
