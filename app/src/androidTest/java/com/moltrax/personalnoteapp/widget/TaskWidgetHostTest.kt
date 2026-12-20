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
    private fun capture(name: String) {
        val ui = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
        android.os.SystemClock.sleep(450)
        android.os.ParcelFileDescriptor.AutoCloseInputStream(
            ui.executeShellCommand("screencap -p /sdcard/dailyhub-review/$name.png")
        ).use { it.readBytes() }
    }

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
                    val box = android.widget.FrameLayout(it)
                    val dp = it.resources.displayMetrics.density
                    box.setBackgroundColor(android.graphics.Color.rgb(112, 124, 151))
                    box.addView(view, android.widget.FrameLayout.LayoutParams(
                        (345 * dp).toInt(), (420 * dp).toInt(), android.view.Gravity.CENTER))
                    it.setContentView(box)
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
                    capture("widget-timeout")
                    val flags = runBlocking { repo.getById(task.id)?.subtasks?.map { it.isDone } }
                    var checks = emptyList<String>()
                    scenario.onActivity {
                        checks = view.descendants.filterIsInstance<android.widget.CompoundButton>().map { button ->
                            "${button.text}=${button.isChecked} enabled=${button.isEnabled} clickable=${button.isClickable}"
                        }.toList()
                    }
                    error("Timed out with widget rows $texts, stored=$flags and controls=$checks")
                }
                val glance = glances.getGlanceIdBy(id)
                fun configure(showDone: Boolean, theme: WidgetTheme = WidgetTheme.DARK) = runBlocking {
                    updateAppWidgetState(context, glance) { prefs ->
                        WidgetFilter.save(prefs, WidgetFilter(
                            taskId = task.id, expandSubtasks = true, showDoneSubtasks = showDone,
                            theme = theme, title = if (theme == WidgetTheme.LIGHT) "Weekend" else "Travel",
                        ))
                    }
                    TaskWidget().update(context, glance)
                }
                configure(false)
                waitForRows { "Keys" in it && "Map" in it && "0/2" in it }
                capture("widget-dark")
                onView(withText("Keys")).perform(click())
                capture("widget-tap")
                // Don't request another refresh or perform any action before the host updates.
                waitForRows { "Keys" !in it && "Map" in it && "1/2" in it }
                capture("widget-first-check")
                assertEquals(listOf(true, false), runBlocking {
                    repo.getById(task.id)!!.subtasks.map { it.isDone }
                })
                onView(withText("Map")).perform(click())
                waitForRows { "Keys" !in it && "Map" !in it && "2/2" in it }
                configure(true)
                waitForRows { "Keys" in it && "Map" in it && "2/2" in it }
                // The host can still be laying out a newly materialized list.
                instrumentation.waitForIdleSync()
                capture("widget-show-completed")
                onView(withText("Keys")).perform(click())
                waitForRows { "Keys" in it && "Map" in it && "1/2" in it }
                configure(true, WidgetTheme.LIGHT)
                waitForRows { "Weekend" in it && "Keys" in it && "1/2" in it }
                capture("widget-light")
                val narrow = Bundle(options).apply {
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 195)
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 195)
                }
                scenario.onActivity {
                    view.layoutParams = view.layoutParams.apply { width = (200 * it.resources.displayMetrics.density).toInt() }
                    view.updateAppWidgetOptions(narrow)
                }
                SystemClock.sleep(1300)
                capture("widget-narrow")
            }
        } finally {
            host.stopListening()
            host.deleteAppWidgetId(id)
            runBlocking { repo.delete(task.id) }
        }
    }
}
