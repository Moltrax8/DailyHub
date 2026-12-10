package com.moltrax.personalnoteapp.service

import com.moltrax.personalnoteapp.data.local.preferences.AppPreferences
import com.moltrax.personalnoteapp.domain.model.Task
import com.moltrax.personalnoteapp.domain.util.shouldStageReminder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single choke point for per-task reminder alarms (v2 Phase 1.1).
 *
 * Every task mutation funnels through [TaskRepositoryImpl], which calls here —
 * so no writer must remember the cancel/schedule dance. Bulk paths (cold start,
 * reboot, settings toggle) keep using [RescheduleNotificationsWorker].
 */
@Singleton
class NotificationScheduler @Inject constructor(
    private val notifService: NotificationService,
    private val prefs: AppPreferences,
) {
    private val scheduling = Mutex()
    /**
     * Stages the task's alarm when it deserves one, cancels any staged alarm
     * otherwise (done / deleted / dateless / past-due / alerts off).
     * Task due 18:00 → notify 17:00 with a clear "due in 1 hour" message.
     */
    suspend fun refresh(taskId: String, currentTask: suspend () -> Task?): Unit = scheduling.withLock {
        val task = currentTask()
        if (task == null || !shouldStageReminder(task.isDone, task.dueDate, prefs.systemAlertsEnabled.first())) {
            notifService.cancelReminder(taskId)
        } else {
            // An inexact alarm can still be waiting after the deadline, so preserve it.
            notifService.scheduleReminder(task, prefs.reminderMinutes.first())
        }
    }
}
