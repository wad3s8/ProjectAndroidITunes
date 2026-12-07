package com.example.projectandroid.data

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.projectandroid.MainActivity
import com.example.projectandroid.R
import com.example.projectandroid.domain.LessonTime
import com.example.projectandroid.domain.Profile

class LessonReminder(private val context: Context) {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    fun canSchedule() = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()

    fun notificationsEnabled(): Boolean {
        createChannel(context)
        return NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < 26 || context.getSystemService(NotificationManager::class.java)
                .getNotificationChannel(CHANNEL).importance != NotificationManager.IMPORTANCE_NONE)
    }

    fun schedule(profile: Profile) {
        val intent = Intent(context, LessonReminderReceiver::class.java)
            .putExtra("name", profile.name)
        val pending = PendingIntent.getBroadcast(context, 1, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, LessonTime.today(profile.favoriteTime), pending)
    }

    companion object {
        const val CHANNEL = "favorite_lesson"

        fun createChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= 26) {
                context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                    NotificationChannel(CHANNEL, "Любимая пара", NotificationManager.IMPORTANCE_HIGH))
            }
        }
    }
}

class LessonReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        LessonReminder.createChannel(context)
        val open = PendingIntent.getActivity(context, 1,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val name = intent.getStringExtra("name").orEmpty().ifBlank { "Друг" }
        val notification = NotificationCompat.Builder(context, LessonReminder.CHANNEL)
            .setSmallIcon(R.drawable.ic_clock)
            .setContentTitle("Время любимой пары!")
            .setContentText("$name, пора на любимую пару!")
            .setStyle(NotificationCompat.BigTextStyle().bigText("$name, пора на любимую пару!"))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            context.getSystemService(NotificationManager::class.java).notify(1, notification)
        } catch (_: SecurityException) { /* Notification permission was revoked after scheduling. */ }
    }
}
