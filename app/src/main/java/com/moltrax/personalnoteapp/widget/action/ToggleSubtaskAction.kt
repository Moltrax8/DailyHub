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
        // Tie each tap to the row the user actually saw. A redelivered action
        // must not invert the saved state a second time. Older widgets still
        // supply the platform toggle value, or just the two IDs.
        val desired = parameters[targetCheckedKey] ?: parameters[ToggleableStateKey]
        TaskWidget.entryPoint(context).taskRepository()
            .changeSubtaskCompletion(taskId, subtaskId, desired)
        TaskWidget.requestUpdate(context)
    }

    companion object {
        val taskIdKey = ActionParameters.Key<String>("task_id")
        val subtaskIdKey = ActionParameters.Key<String>("subtask_id")
        val targetCheckedKey = ActionParameters.Key<Boolean>("target_checked")
    }
}
