package com.moltrax.personalnoteapp.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.moltrax.personalnoteapp.domain.repository.TaskRepository
import com.moltrax.personalnoteapp.service.NotificationScheduler
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class RescheduleNotificationsWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val taskRepo: TaskRepository,
    private val scheduler: NotificationScheduler,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        taskRepo.getAll().forEach { task ->
            scheduler.refresh(task.id) { taskRepo.getById(task.id) }
        }
        return Result.success()
    }

    companion object {
        const val WORK_NAME = "reschedule_notifications"
    }
}
