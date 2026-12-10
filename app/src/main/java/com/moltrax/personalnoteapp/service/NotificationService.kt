package com.moltrax.personalnoteapp.service

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.app.Notification
import androidx.core.app.NotificationManagerCompat
import com.moltrax.personalnoteapp.domain.model.Task
import com.moltrax.personalnoteapp.domain.util.planReminder
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

// Last-staged reminder diagnostics (Settings debug row + E2E assertions).
private const val DIAG_PREFS            = "notification_diag"
private const val KEY_DIAG_TASK         = "last_task_id"
private const val KEY_DIAG_FIRE_AT      = "last_fire_at"
private const val KEY_DIAG_EXACT        = "last_exact"
private const val KEY_DIAG_RECORDED_AT  = "last_recorded_at"

const val ACTION_TASK_REMINDER = "com.moltrax.personalnoteapp.ACTION_TASK_REMINDER"
internal const val EXTRA_REMINDER_DUE_AT = "reminder_due_at"
internal const val EXTRA_REMINDER_LEAD = "reminder_lead"

internal fun reminderChannelEnabled(context: Context): Boolean =
    context.getSystemService(NotificationManager::class.java)
        .getNotificationChannel(REMINDER_CHANNEL_ID)?.importance != NotificationManager.IMPORTANCE_NONE

internal fun reminderDeliveryEnabled(context: Context): Boolean =
    NotificationManagerCompat.from(context).areNotificationsEnabled() && reminderChannelEnabled(context)

internal fun reminderSettingsIntent(context: Context): Intent =
    if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .putExtra(Settings.EXTRA_CHANNEL_ID, REMINDER_CHANNEL_ID)
    }

internal object ReminderDelivery {
    private fun record(context: Context) = context.getSharedPreferences("reminder_delivery", Context.MODE_PRIVATE)

    fun alreadyPosted(context: Context, taskId: String, dueAt: Long): Boolean =
        record(context).getLong(taskId, Long.MIN_VALUE) == dueAt

    @Synchronized
    fun post(context: Context, taskId: String, dueAt: Long, notification: Notification) {
        if (!reminderDeliveryEnabled(context) || alreadyPosted(context, taskId, dueAt)) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.cancel(taskId.hashCode())
        manager.notify(taskId, 0, notification)
        record(context).edit().putLong(taskId, dueAt).apply()
    }
}

/**
 * Task id (UUID string) -> stable int request/notification code mapping.
 * `String.hashCode()` can collide; instead we assign an incremental id on first use and
 * persist it in SharedPreferences — so alarms and notifications never get mixed up.
 */
object NotificationIds {
    private const val PREFS = "notification_ids"
    private const val KEY_NEXT = "next_id"

    @Synchronized
    fun stableId(context: Context, taskId: String): Int {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.getInt(keyFor(taskId), -1).takeIf { it > 0 }?.let { return it }
        var next = prefs.getInt(KEY_NEXT, 1).coerceAtLeast(1)
        // Look for a free slot against possible manual collisions (a single pass suffices in practice).
        while (prefs.all.values.any { it == next }) next++
        prefs.edit().putInt(keyFor(taskId), next).putInt(KEY_NEXT, next + 1).apply()
        return next
    }

    private fun keyFor(taskId: String) = "nid_" + Uri.encode(taskId)
}

@Singleton
class NotificationService @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    init { createChannels() }

    private fun createChannels() {
        val nm = context.getSystemService(NotificationManager::class.java)
        ensureReminderChannel(context, nm, refreshExisting = true)
        // Gamification removed: clean up the legacy "System Messages" (Penalty Zone) channel.
        nm.deleteNotificationChannel("system_messages")
    }

    /** Whether exact-alarm permission is granted on Android 12+ (always true on older versions). */
    fun canScheduleExactAlarms(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
    }

    /** Intent directing the user to the system exact-alarm permission screen. */
    fun exactAlarmSettingsIntent(): Intent =
        Intent(
            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Whether notification permission is on (including POST_NOTIFICATIONS on Android 13+). */
    fun areNotificationsEnabled(): Boolean =
        reminderDeliveryEnabled(context)

    /** Opens the app or channel settings according to which permission is blocked. */
    fun appNotificationSettingsIntent(): Intent =
        reminderSettingsIntent(context).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun alarmIntent(taskId: String): Intent =
        Intent(context, NotificationBroadcastReceiver::class.java).apply {
            action = ACTION_TASK_REMINDER
            data = Uri.parse("personalnoteapp://reminder/${Uri.encode(taskId)}")
        }

    /**
     * Schedules the reminder alarm. Timing follows [planReminder] (single source of
     * truth, JVM-tested): fire `reminderMinutes` before the deadline, or at the
     * deadline itself when the lead window already passed.
     * Uses [setExactAndAllowWhileIdle] when exact-alarm permission is granted,
     * otherwise inexact [setAndAllowWhileIdle] (may be delayed — the UI should direct
     * the user to the permission screen via [canScheduleExactAlarms]).
     * @return true = exact alarm scheduled, false = fell back to inexact
     *   (or nothing staged when there is no usable deadline).
     */
    fun scheduleReminder(task: Task, reminderMinutes: Int = 60): Boolean {
        val dueAt = task.dueDate ?: return false
        val plan = planReminder(dueAt, System.currentTimeMillis(), reminderMinutes) ?: return false
        if (ReminderDelivery.alreadyPosted(context, task.id, dueAt)) return false

        val fireAt = plan.fireAt

        val notifIntent = alarmIntent(task.id).apply {
            putExtra("task_id", task.id)
            putExtra(EXTRA_REMINDER_DUE_AT, dueAt)
            putExtra(EXTRA_REMINDER_LEAD, reminderMinutes)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            NotificationIds.stableId(context, task.id),
            notifIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val am = context.getSystemService(AlarmManager::class.java)
        val exact = if (canScheduleExactAlarms()) {
            try {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fireAt, pi)
                true
            } catch (_: SecurityException) {
                false
            }
        } else false
        if (!exact) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fireAt, pi)
        }
        recordLastReminder(task.id, fireAt, exact)
        return exact
    }

    /**
     * Whether an alarm is currently staged for [taskId] (a matching PendingIntent
     * exists — covers both exact and inexact alarms, plus legacy hashCode ones).
     * Test hook for the reminder E2E test; also backs the Settings diagnostics row.
     */
    fun isReminderScheduled(taskId: String): Boolean {
        val pi = PendingIntent.getBroadcast(
            context,
            NotificationIds.stableId(context, taskId),
            alarmIntent(taskId),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pi != null) return true
        return PendingIntent.getBroadcast(
            context,
            taskId.hashCode(),
            Intent(context, NotificationBroadcastReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) != null
    }

    /** Last alarm staged by [scheduleReminder] (for the Settings diagnostics row). */
    data class ReminderDiag(
        val taskId: String,
        val fireAt: Long,
        val exact: Boolean,
        val recordedAt: Long,
    )

    fun lastReminder(): ReminderDiag? {
        val prefs = context.getSharedPreferences(DIAG_PREFS, Context.MODE_PRIVATE)
        val taskId = prefs.getString(KEY_DIAG_TASK, null) ?: return null
        return ReminderDiag(
            taskId = taskId,
            fireAt = prefs.getLong(KEY_DIAG_FIRE_AT, 0L),
            exact = prefs.getBoolean(KEY_DIAG_EXACT, false),
            recordedAt = prefs.getLong(KEY_DIAG_RECORDED_AT, 0L),
        )
    }

    private fun recordLastReminder(taskId: String, fireAt: Long, exact: Boolean) {
        context.getSharedPreferences(DIAG_PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_DIAG_TASK, taskId)
            .putLong(KEY_DIAG_FIRE_AT, fireAt)
            .putBoolean(KEY_DIAG_EXACT, exact)
            .putLong(KEY_DIAG_RECORDED_AT, System.currentTimeMillis())
            .apply()
    }

    private fun clearLastReminder(taskId: String) {
        val prefs = context.getSharedPreferences(DIAG_PREFS, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_DIAG_TASK, null) == taskId) {
            prefs.edit().clear().apply()
        }
    }

    fun cancelReminder(taskId: String) {
        clearLastReminder(taskId)
        context.getSystemService(NotificationManager::class.java).cancel(taskId, 0)
        val pi = PendingIntent.getBroadcast(
            context,
            NotificationIds.stableId(context, taskId),
            alarmIntent(taskId),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pi != null) {
            context.getSystemService(AlarmManager::class.java).cancel(pi)
            pi.cancel()
        }
        cancelLegacyReminder(taskId)
    }

    /** Bulk cancel: leaves no orphaned alarms when alerts are turned off/re-scheduled. */
    fun cancelAll(taskIds: Collection<String>) {
        taskIds.forEach { cancelReminder(it) }
    }

    /** Clears alarms left over from the hashCode() era (one-time migration helper). */
    private fun cancelLegacyReminder(taskId: String) {
        runCatching {
            val legacy = PendingIntent.getBroadcast(
                context,
                taskId.hashCode(),
                Intent(context, NotificationBroadcastReceiver::class.java),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            ) ?: return
            context.getSystemService(AlarmManager::class.java).cancel(legacy)
            legacy.cancel()
        }
    }
}
