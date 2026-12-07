package com.example.projectandroid

import android.app.NotificationManager
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.example.projectandroid.data.LessonReminder
import com.example.projectandroid.domain.Profile
import org.junit.Assert.*
import org.junit.Test

class LessonReminderTest {
    @Test fun alarmDeliversSavedNameAndTapOpensApp() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val automation = instrumentation.uiAutomation
        if (Build.VERSION.SDK_INT >= 33) automation.grantRuntimePermission(context.packageName,
            "android.permission.POST_NOTIFICATIONS")
        if (Build.VERSION.SDK_INT >= 31) automation.executeShellCommand(
            "appops set ${context.packageName} SCHEDULE_EXACT_ALARM allow").use {
            ParcelFileDescriptor.AutoCloseInputStream(it).readBytes()
        }
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.cancel(1)
        LessonReminder.createChannel(context)
        // A time in the past today is delivered immediately by AlarmManager.
        LessonReminder(context).schedule(Profile(name = "Captain Test", favoriteTime = "00:00"))
        val deadline = android.os.SystemClock.elapsedRealtime() + 15000
        while (manager.activeNotifications.none { it.id == 1 } && android.os.SystemClock.elapsedRealtime() < deadline) {
            Thread.sleep(100)
        }
        val notification = manager.activeNotifications.single { it.id == 1 }.notification
        assertEquals("Captain Test, пора на любимую пару!", notification.extras.getCharSequence("android.text").toString())
        notification.contentIntent.send()
        var opened = false
        val openDeadline = android.os.SystemClock.elapsedRealtime() + 10000
        while (!opened && android.os.SystemClock.elapsedRealtime() < openDeadline) {
            instrumentation.runOnMainSync {
                opened = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                    .any { it is MainActivity }
            }
            if (!opened) Thread.sleep(100)
        }
        assertTrue("Notification intent opens MainActivity", opened)
        manager.cancel(1)
    }
}
