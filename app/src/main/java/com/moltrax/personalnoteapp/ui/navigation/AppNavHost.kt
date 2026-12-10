package com.moltrax.personalnoteapp.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigation.NavBackStackEntry
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.moltrax.personalnoteapp.MainActivity
import com.moltrax.personalnoteapp.ui.screen.calendar.CalendarScreen
import com.moltrax.personalnoteapp.ui.screen.focus.FocusHubScreen
import com.moltrax.personalnoteapp.ui.screen.focus.FocusScreen
import com.moltrax.personalnoteapp.ui.screen.home.HomeScreen
import com.moltrax.personalnoteapp.ui.screen.notes.NoteDetailScreen
import com.moltrax.personalnoteapp.ui.screen.notes.NotesScreen
import com.moltrax.personalnoteapp.ui.screen.settings.SettingsScreen
import com.moltrax.personalnoteapp.ui.screen.task.TaskDetailScreen
import com.moltrax.personalnoteapp.ui.shell.DailyHubScaffold
import com.moltrax.personalnoteapp.ui.theme.DhMotion

private fun NavBackStackEntry.isCreation(): Boolean =
    arguments?.getString("taskId") == "new" || arguments?.getString("noteId") == "new"

@Composable
fun AppNavHost(
    pendingWidgetAction: String? = null,
    pendingWidgetTaskId: String? = null,
    pendingWidgetTick: Int = 0,
    onWidgetActionConsumed: () -> Unit = {},
    pendingReminderTaskId: String? = null,
    onReminderConsumed: () -> Unit = {},
) {
    val nav = rememberNavController()

    // Widget "+" opens the new-task screen. Single-shot; the tick re-fires repeated taps.
    LaunchedEffect(pendingWidgetAction, pendingWidgetTick) {
        if (pendingWidgetAction == MainActivity.ACTION_NEW_TASK) {
            nav.navigate(TaskDetail("new")) { launchSingleTop = true }
            onWidgetActionConsumed()
        }
    }

    LaunchedEffect(pendingReminderTaskId) {
        if (pendingReminderTaskId != null) {
            nav.navigate(TaskDetail(pendingReminderTaskId)) { launchSingleTop = true }
            onReminderConsumed()
        }
    }

    LaunchedEffect(pendingWidgetTaskId, pendingWidgetTick) {
        if (pendingWidgetTaskId != null) {
            nav.navigate(TaskDetail(pendingWidgetTaskId)) { launchSingleTop = true }
            onWidgetActionConsumed()
        }
    }

    DailyHubScaffold(nav = nav) { contentModifier ->
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .then(contentModifier)
        ) {
            val enter = tween<Float>(DhMotion.enter, easing = DhMotion.ease)
            val exit = tween<Float>(DhMotion.exit, easing = DhMotion.ease)
            val createOrigin = TransformOrigin(if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1f else 0f, 1f)
            NavHost(
                navController = nav,
                startDestination = Home,
                modifier = Modifier.weight(1f),
                enterTransition = {
                    fadeIn(enter) + if (targetState.isCreation()) {
                        scaleIn(enter, initialScale = 0.94f, transformOrigin = createOrigin)
                    } else {
                        slideInVertically(tween(DhMotion.enter, easing = DhMotion.ease)) { it / 45 }
                    }
                },
                exitTransition = { fadeOut(exit) },
                popEnterTransition = { fadeIn(enter) },
                popExitTransition = {
                    fadeOut(exit) + if (initialState.isCreation()) {
                        scaleOut(exit, targetScale = 0.94f, transformOrigin = createOrigin)
                    } else {
                        slideOutVertically(tween(DhMotion.exit, easing = DhMotion.ease)) { it / 45 }
                    }
                },
            ) {
                composable<Home> {
                    HomeScreen(nav = nav)
                }
                composable<TaskDetail> { entry -> TaskDetailScreen(nav, entry.toRoute<TaskDetail>().taskId) }
                composable<Notes> { NotesScreen(nav) }
                composable<NoteDetail> { entry -> NoteDetailScreen(nav, entry.toRoute<NoteDetail>().noteId) }
                composable<Calendar> { CalendarScreen(nav) }
                composable<FocusHub> { FocusHubScreen(nav) }
                composable<FocusTimer> { entry -> FocusScreen(nav, entry.toRoute<FocusTimer>().taskId) }
                composable<Settings> { SettingsScreen(nav) }
            }
        }
    }
}
