package com.moltrax.personalnoteapp.ui.screen.task

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.navigation.compose.rememberNavController
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.moltrax.personalnoteapp.R
import com.moltrax.personalnoteapp.data.local.db.AppDatabase
import com.moltrax.personalnoteapp.data.local.preferences.AppPreferences
import com.moltrax.personalnoteapp.data.repository.CategoryRepositoryImpl
import com.moltrax.personalnoteapp.data.repository.TaskRepositoryImpl
import com.moltrax.personalnoteapp.data.repository.UpdateRepository
import com.moltrax.personalnoteapp.service.NotificationScheduler
import com.moltrax.personalnoteapp.service.NotificationService
import com.moltrax.personalnoteapp.ui.i18n.localizedConfiguration
import com.moltrax.personalnoteapp.ui.i18n.localizedFor
import com.moltrax.personalnoteapp.ui.screen.settings.SettingsViewModel
import com.moltrax.personalnoteapp.ui.theme.AppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class TaskDetailAddFieldsTest {
    @get:Rule val compose = createComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val local = context.localizedFor("en")
    private lateinit var db: AppDatabase
    private lateinit var vm: TaskDetailViewModel
    private lateinit var settings: SettingsViewModel
    private val theme = androidx.compose.runtime.mutableStateOf("light")
    private val font = androidx.compose.runtime.mutableFloatStateOf(1f)
    private val lang = androidx.compose.runtime.mutableStateOf("en")

    @Before fun showActualDetailScreen() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val prefs = AppPreferences(context)
        val service = NotificationService(context)
        val tasks = TaskRepositoryImpl(db.taskDao(), db.taskCategoryDao(), db, NotificationScheduler(service, prefs))
        val categories = CategoryRepositoryImpl(db.categoryDao(), db.taskDao(), db.taskCategoryDao(), db)
        runBlocking(Dispatchers.Main) {
            vm = TaskDetailViewModel(context, tasks, categories, SavedStateHandle())
            settings = SettingsViewModel(prefs, context, tasks, service, UpdateRepository(OkHttpClient(), prefs))
        }
        compose.setContent {
            val density = androidx.compose.ui.platform.LocalDensity.current
            CompositionLocalProvider(LocalContext provides context.localizedFor(lang.value),
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density, font.floatValue),
                LocalConfiguration provides localizedConfiguration(context.resources.configuration, lang.value)) {
                AppTheme(theme.value) { TaskDetailScreen(rememberNavController(), "new", vm, settings) }
            }
        }
    }

    @After fun close(): Unit = runBlocking {
        withContext(Dispatchers.Main) {
            vm.viewModelScope.coroutineContext[Job]?.cancelAndJoin()
            settings.viewModelScope.coroutineContext[Job]?.cancelAndJoin()
        }
        db.close()
    }

    private fun capture(name: String) {
        val ui = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
        android.os.SystemClock.sleep(450)
        android.os.ParcelFileDescriptor.AutoCloseInputStream(
            ui.executeShellCommand("screencap -p /sdcard/dailyhub-review/$name.png")
        ).use { it.readBytes() }
    }

    @Test fun previewChecklistAtPhoneWidth() {
        compose.runOnIdle {
            vm.addSubtask("Book train tickets")
            vm.addSubtask("Print boarding passes")
            vm.addSubtask("Pack charger and headphones")
            vm.addSubtask("Check in")
        }
        compose.onNodeWithContentDescription("Print boarding passes").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText(local.getString(R.string.task_new_subtask)).performScrollTo()
        compose.waitForIdle()
        capture("task-light")
        compose.runOnIdle { theme.value = "dark"; font.floatValue = 1.5f; lang.value = "tr" }
        val tr = context.localizedFor("tr")
        compose.onNodeWithText(tr.getString(R.string.task_new_subtask)).performScrollTo()
        compose.waitForIdle()
        capture("task-dark-turkish")
        compose.onNodeWithText(tr.getString(R.string.task_show_completed_subtasks, 1))
            .performScrollTo().performClick()
        compose.onNodeWithContentDescription("Print boarding passes").assertIsOn()
        compose.waitForIdle()
        capture("task-expanded")
    }

    @Test fun categorySubmissionTrimsSelectsAndClosesOnlyTheCategoryForm() {
        val name = "Tag-${UUID.randomUUID().toString().take(8)}"
        val add = local.getString(R.string.task_add_category)
        val label = local.getString(R.string.task_new_category)
        compose.onNodeWithText(add).performScrollTo().performClick()
        compose.onNodeWithText(label).performScrollTo().performTextInput("   ")
        compose.onNodeWithContentDescription(add).assertIsNotEnabled()
        compose.onNodeWithText(label).performTextReplacement("  $name  ")
        compose.onNodeWithContentDescription(add).performClick()
        compose.waitUntil(5_000) { vm.state.value.categories == setOf(name) }
        val chosen = hasText(name) and isSelected()
        compose.waitUntil(5_000) { compose.onAllNodes(chosen).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(chosen).performScrollTo().assertIsSelected()
        compose.onNodeWithText(label).assertDoesNotExist()
        compose.onNodeWithText(add).performScrollTo().performClick()
        compose.onNodeWithText(label).assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
        compose.runOnIdle { assertTrue(vm.state.value.subtasks.isEmpty()) }
    }

    @Test fun subtaskSubmissionTrimsAppendsAndClearsOnlyItsOwnText() {
        val label = local.getString(R.string.task_new_subtask)
        val add = local.getString(R.string.task_add_subtask)
        compose.onNodeWithText(label).performScrollTo().performTextInput("   ")
        compose.onNodeWithContentDescription(add).assertIsNotEnabled()
        compose.onNodeWithText(label).performTextReplacement("  First  ")
        compose.onNodeWithText(label).assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("  First  ")))
        compose.onNodeWithContentDescription(add).performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(listOf("First"), vm.state.value.subtasks.map { it.title }) }
        compose.onNodeWithText(label).assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
        compose.onNodeWithText(label).performScrollTo().performTextInput("Second")
        compose.onNodeWithContentDescription(add).performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
        compose.runOnIdle {
            assertEquals(listOf("First", "Second"), vm.state.value.subtasks.map { it.title })
            assertEquals(2, vm.state.value.subtasks.map { it.id }.toSet().size)
            assertTrue(vm.state.value.categories.isEmpty())
        }
    }

    @Test fun singleCheckHidesTheRowWithoutASecondTapAndCanBeReversed() {
        compose.runOnIdle { vm.addSubtask("Pack"); vm.addSubtask("Leave") }
        compose.onNodeWithContentDescription("Pack").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Pack").assertDoesNotExist()
        compose.onNodeWithContentDescription("Leave").assertIsOff()
        compose.onNodeWithText("1/2").assertExists()

        compose.onNodeWithText(local.getString(R.string.task_show_completed_subtasks, 1))
            .performScrollTo().performClick()
        compose.onNodeWithContentDescription("Pack").assertIsOn().performClick()
        compose.onNodeWithText("0/2").assertExists()
        compose.onNodeWithContentDescription("Pack").assertIsOff().performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Pack").assertDoesNotExist()
        compose.runOnIdle { assertEquals(listOf(true, false), vm.state.value.subtasks.map { it.isDone }) }
    }

    @Test fun checkingTheOnlyRowKeepsTheAddFieldAndShowCompletedAvailable() {
        compose.runOnIdle { vm.addSubtask("Only row") }
        compose.onNodeWithContentDescription("Only row").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Only row").assertDoesNotExist()
        compose.onNodeWithText("1/1").assertExists()
        compose.onNodeWithText(local.getString(R.string.task_new_subtask)).assertExists()
        compose.onNodeWithText(local.getString(R.string.task_show_completed_subtasks, 1))
            .performScrollTo().performClick()
        compose.onNodeWithContentDescription("Only row").assertIsOn()
        compose.onNodeWithText(local.getString(R.string.task_hide_completed_subtasks, 1)).performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Only row").assertDoesNotExist()
    }

    @Test fun rapidChangesKeepRowsWithTheSameTitleIndependent() {
        compose.runOnIdle {
            vm.addSubtask("Read")
            vm.addSubtask("Read")
            vm.addSubtask("Pack")
        }
        val ids = compose.runOnIdle { vm.state.value.subtasks.map { it.id } }
        compose.runOnIdle {
            vm.toggleSubtask(ids[0])
            vm.toggleSubtask(ids[2])
        }
        compose.waitForIdle()
        compose.onAllNodesWithContentDescription("Read").assertCountEquals(1)
        compose.onNodeWithContentDescription("Pack").assertDoesNotExist()
        compose.onNodeWithContentDescription(local.getString(R.string.task_checklist_progress, 2, 3))
            .assertExists()
        compose.onNodeWithContentDescription("Read").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onAllNodesWithContentDescription("Read").assertCountEquals(0)
        compose.runOnIdle {
            assertEquals(ids, vm.state.value.subtasks.map { it.id })
            assertTrue(vm.state.value.subtasks.all { it.isDone })
        }
    }

    @Test fun removalConfirmsTheNamedRowAndCancelKeepsIt() {
        compose.runOnIdle {
            vm.addSubtask("Call Alex")
            vm.addSubtask("Call Robin")
        }
        val remove = local.getString(R.string.task_remove_subtask, "Call Alex")
        compose.onNodeWithContentDescription(remove).performScrollTo().performClick()
        compose.onNodeWithText(local.getString(R.string.task_subtask_delete_confirm, "Call Alex"))
            .assertIsDisplayed()
        compose.onNodeWithText(local.getString(R.string.action_cancel)).performClick()
        compose.onNodeWithContentDescription("Call Alex").assertExists()
        compose.onNodeWithContentDescription(remove).performScrollTo().performClick()
        compose.onNodeWithText(local.getString(R.string.action_delete)).performClick()
        compose.onNodeWithContentDescription("Call Alex").assertDoesNotExist()
        compose.onNodeWithContentDescription("Call Robin").assertExists()
    }

    @Test fun cancelingTimePickerDoesNotSaveTheProvisionalDay() {
        compose.onNodeWithText(local.getString(R.string.task_deadline)).performScrollTo().performClick()
        compose.onNodeWithText(local.getString(R.string.action_ok)).performClick()
        compose.runOnIdle { assertNull(vm.state.value.dueDate) }
        compose.onNodeWithText(local.getString(R.string.action_dismiss)).performClick()
        compose.runOnIdle { assertNull(vm.state.value.dueDate) }
    }
}
