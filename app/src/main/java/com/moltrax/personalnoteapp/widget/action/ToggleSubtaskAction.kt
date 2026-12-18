package com.moltrax.personalnoteapp.widget.action

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.ToggleableStateKey
import com.moltrax.personalnoteapp.widget.TaskWidget

/**
 * A running Glance composition observes the database write. Wake other instances
 * too. A delayed update alone cannot invalidate a running, unchanged composition.
 */
class ToggleSubtaskAction : ActionCallback {

    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val taskId = parameters[taskIdKey] ?: return
        val subtaskId = parameters[subtaskIdKey] ?: return
        TaskWidget.entryPoint(context).taskRepository()
            .changeSubtaskCompletion(taskId, subtaskId, parameters[ToggleableStateKey])
        TaskWidget.requestUpdate(context)
    }

    companion object {
        val taskIdKey = ActionParameters.Key<String>("task_id")
        val subtaskIdKey = ActionParameters.Key<String>("subtask_id")
    }
}
