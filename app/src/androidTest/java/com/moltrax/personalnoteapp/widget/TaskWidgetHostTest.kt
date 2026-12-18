package com.moltrax.personalnoteapp.widget

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Bundle
import android.os.SystemClock
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.core.view.descendants
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.moltrax.personalnoteapp.domain.model.SubTask
import com.moltrax.personalnoteapp.domain.model.Task
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Only executed on a disposable CI AVD, which grants this test package widget hosting. */
@RunWith(AndroidJUnit4::class)
class TaskWidgetHostTest {
    @Test fun oneTapRemovesTheRowInTheSameHost() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val manager = AppWidgetManager.getInstance(context)
        val glances = GlanceAppWidgetManager(context)
        val repo = TaskWidget.entryPoint(context).taskRepository()
        val task = Task(title = "Packing", subtasks = listOf(SubTask(title = "Keys"), SubTask(title = "Map")))
        val host = AppWidgetHost(context, 7128)
        val id = host.allocateAppWidgetId()
        val options = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 320)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 420)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 320)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 420)
        }
        try {
            runBlocking { repo.upsert(task) }
            instrumentation.uiAutomation.executeShellCommand(
                "appwidget grantbind --package ${context.packageName} --user 0"
            ).let { android.os.ParcelFileDescriptor.AutoCloseInputStream(it).use { s -> s.readBytes() } }
            assertTrue("Widget bind on test emulator", manager.bindAppWidgetIdIfAllowed(
                id, ComponentName(context, TaskWidgetReceiver::class.java), options,
            ))
            ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                lateinit var view: AppWidgetHostView
                scenario.onActivity {
                    host.startListening()
                    view = host.createView(it, id, manager.getAppWidgetInfo(id))
                    it.setContentView(view)
                }
                fun waitForRows(condition: (List<String>) -> Boolean) {
                    val end = SystemClock.uptimeMillis() + 15000
                    var texts = emptyList<String>()
                    do {
                        scenario.onActivity {
                            texts = view.descendants.filterIsInstance<TextView>().map { it.text.toString() }.toList()
                        }
                        if (condition(texts)) return
                        SystemClock.sleep(100)
                    } while (SystemClock.uptimeMillis() < end)
                    error("Timed out with widget rows $texts")
                }
                val glance = glances.getGlanceIdBy(id)
                fun configure(showDone: Boolean) = runBlocking {
                    updateAppWidgetState(context, glance) { prefs ->
                        WidgetFilter.save(prefs, WidgetFilter(
                            taskId = task.id, expandSubtasks = true, showDoneSubtasks = showDone,
                        ))
                    }
                    TaskWidget().update(context, glance)
                }
                configure(false)
                waitForRows { "Keys" in it && "Map" in it && "0/2" in it }
                onView(withText("Keys")).perform(click())
                // Don't request another refresh or perform any action before the host updates.
                waitForRows { "Keys" !in it && "Map" in it && "1/2" in it }
                assertEquals(listOf(true, false), runBlocking {
                    repo.getById(task.id)!!.subtasks.map { it.isDone }
                })
                onView(withText("Map")).perform(click())
                waitForRows { "Keys" !in it && "Map" !in it && "2/2" in it }
                configure(true)
                waitForRows { "Keys" in it && "Map" in it && "2/2" in it }
                onView(withText("Keys")).perform(click())
                waitForRows { "Keys" in it && "Map" in it && "1/2" in it }
            }
        } finally {
            host.stopListening()
            host.deleteAppWidgetId(id)
            runBlocking { repo.delete(task.id) }
        }
    }
}
