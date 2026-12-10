package com.moltrax.personalnoteapp.service

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.app.NotificationCompat
import com.moltrax.personalnoteapp.MainActivity
import com.moltrax.personalnoteapp.R
import com.moltrax.personalnoteapp.ui.i18n.localizedFor
import com.moltrax.personalnoteapp.widget.TaskWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

class NotificationBroadcastReceiver : BroadcastReceiver() {
    companion object {
        // Shared scope for the process lifetime: DataStore reads never block the main thread (no ANR).
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getStringExtra("task_id") ?: return
        val pending = goAsync()
        scope.launch {
            try {
                withTimeout(8_000) { showNotification(context, taskId, intent) }
            } catch (error: Exception) {
                Log.w("TaskReminder", "Could not deliver task reminder", error)
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun showNotification(context: Context, taskId: String, intent: Intent) {
        val entry = TaskWidget.entryPoint(context)
        val prefs = entry.appPreferences()
        val ctx = context.localizedFor(prefs.language.first())
        ensureReminderChannel(ctx, ctx.getSystemService(NotificationManager::class.java), refreshExisting = false)
        if (!prefs.systemAlertsEnabled.first() || !reminderDeliveryEnabled(context)) return
        val task = entry.taskRepository().getById(taskId) ?: return
        val dueAt = task.dueDate ?: return
        if (task.isDone || ReminderDelivery.alreadyPosted(context, taskId, dueAt)) return
        if (intent.hasExtra(EXTRA_REMINDER_DUE_AT) &&
            intent.getLongExtra(EXTRA_REMINDER_DUE_AT, 0L) != dueAt) return
        val lead = prefs.reminderMinutes.first()
        if (intent.hasExtra(EXTRA_REMINDER_LEAD) &&
            intent.getIntExtra(EXTRA_REMINDER_LEAD, -1) != lead) return
        val remaining = dueAt - System.currentTimeMillis()
        // An existing app can still have a pre-upgrade PendingIntent without deadline extras.
        if (remaining > lead * 60_000L + 1_000L) return

        val tapIntent = Intent(ctx, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse("personalnoteapp://reminder_tap/${Uri.encode(taskId)}")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pi = PendingIntent.getActivity(
            ctx, NotificationIds.stableId(ctx, taskId), tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = task.title.ifBlank { ctx.getString(R.string.notif_untitled_task) }
        val minutes = (remaining.coerceAtLeast(0) + 59_999L).div(60_000L).toInt()
        val body = when {
            remaining < -60_000L -> ctx.getString(R.string.notif_body_overdue, title)
            minutes == 0 -> ctx.getString(R.string.notif_body_now, title)
            else -> {
                val timeLeft = when {
                    minutes < 60 -> ctx.getString(R.string.notif_time_minutes, minutes)
                    minutes == 60 -> ctx.getString(R.string.notif_time_one_hour)
                    minutes % 60 == 0 -> ctx.getString(R.string.notif_time_hours, minutes / 60)
                    else -> ctx.getString(R.string.notif_time_hours_minutes, minutes / 60, minutes % 60)
                }
                ctx.getString(R.string.notif_body, title, timeLeft)
            }
        }

        val notif = NotificationCompat.Builder(ctx, REMINDER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(ctx.getString(R.string.notif_title))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        ReminderDelivery.post(ctx, taskId, dueAt, notif)
    }
}
