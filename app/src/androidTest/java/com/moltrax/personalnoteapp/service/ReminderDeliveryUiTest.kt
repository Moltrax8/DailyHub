package com.moltrax.personalnoteapp.service

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.rule.GrantPermissionRule
import com.moltrax.personalnoteapp.domain.model.Task
import com.moltrax.personalnoteapp.widget.TaskWidget
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 33)
class ReminderDeliveryUiTest {
    @get:Rule val permission: GrantPermissionRule =
        GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)

    @Test fun alarmPostsOnceAndCompletionRemovesTheNotification() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val entry = TaskWidget.entryPoint(context)
        val repo = entry.taskRepository()
        val manager = context.getSystemService(NotificationManager::class.java)
        val service = NotificationService(context)
        assertTrue("This API 33+ test exercises the real exact-alarm path", service.canScheduleExactAlarms())
        entry.appPreferences().setSystemAlertsEnabled(true)
        val task = Task(title = "Real Android reminder", dueDate = System.currentTimeMillis() + 6_000L)
        try {
            repo.upsert(task)
            assertTrue(service.isReminderScheduled(task.id))
            context.sendBroadcast(Intent(context, NotificationBroadcastReceiver::class.java)
                .putExtra("task_id", task.id).putExtra(EXTRA_REMINDER_DUE_AT, task.dueDate!! - 60_000L))
            delay(800)
            assertFalse("An outdated deadline must not post", manager.activeNotifications.any { it.tag == task.id })
            val delivered = withTimeout(25_000) {
                var posted = manager.activeNotifications.firstOrNull { it.tag == task.id }
                while (posted == null) {
                    delay(150)
                    posted = manager.activeNotifications.firstOrNull { it.tag == task.id }
                }
                posted
            }
            assertTrue(delivered.notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString().contains(task.title))
            assertNotNull(delivered.notification.contentIntent)
            assertTrue(ReminderDelivery.alreadyPosted(context, task.id, task.dueDate!!))
            manager.cancel(task.id, 0)
            context.sendBroadcast(Intent(context, NotificationBroadcastReceiver::class.java)
                .putExtra("task_id", task.id).putExtra(EXTRA_REMINDER_DUE_AT, task.dueDate!!))
            delay(800)
            assertFalse("A repeated alarm should not repost the same deadline", manager.activeNotifications.any { it.tag == task.id })
            manager.notify(task.id, 0, delivered.notification)
            repo.upsert(task.copy(isDone = true))
            assertFalse(service.isReminderScheduled(task.id))
            assertFalse(manager.activeNotifications.any { it.tag == task.id })
        } finally {
            repo.delete(task.id)
        }
    }
}
