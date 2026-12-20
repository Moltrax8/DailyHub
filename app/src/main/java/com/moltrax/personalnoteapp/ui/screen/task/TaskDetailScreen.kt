package com.moltrax.personalnoteapp.ui.screen.task

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavController
import com.moltrax.personalnoteapp.R
import com.moltrax.personalnoteapp.domain.model.RecurrenceType
import com.moltrax.personalnoteapp.domain.model.SubTask
import com.moltrax.personalnoteapp.ui.components.DhAddItemField
import com.moltrax.personalnoteapp.ui.components.DhCheck
import com.moltrax.personalnoteapp.ui.components.DhConfirmDialog
import com.moltrax.personalnoteapp.ui.components.DhDivider
import com.moltrax.personalnoteapp.ui.components.DhFilterChip
import com.moltrax.personalnoteapp.ui.components.DhSection
import com.moltrax.personalnoteapp.ui.components.DhSettingsRow
import com.moltrax.personalnoteapp.ui.components.DhSwitch
import com.moltrax.personalnoteapp.ui.components.DhTonalIcon
import com.moltrax.personalnoteapp.ui.components.DhTopBar
import com.moltrax.personalnoteapp.ui.navigation.FocusTimer
import com.moltrax.personalnoteapp.ui.screen.settings.SettingsViewModel
import com.moltrax.personalnoteapp.ui.theme.DhMotion
import java.text.SimpleDateFormat
import com.moltrax.personalnoteapp.domain.util.deadlineMillis
import com.moltrax.personalnoteapp.domain.util.pickerDate
import com.moltrax.personalnoteapp.domain.util.planReminder
import com.moltrax.personalnoteapp.domain.util.toPickerMillis
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.ZoneId
import java.util.Calendar
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskDetailScreen(
    nav: NavController,
    taskId: String,
    vm: TaskDetailViewModel = hiltViewModel(),
    settingsVm: SettingsViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val reminderMinutes by settingsVm.reminderMinutes.collectAsStateWithLifecycle()
    val systemAlerts by settingsVm.systemAlertsEnabled.collectAsStateWithLifecycle()

    // Due-date label depends on the composition locale; recreated when the language changes.
    val locale = LocalConfiguration.current.locales[0]
    val deadlineFmt = remember(locale) { SimpleDateFormat("d MMM yyyy, HH:mm", locale) }

    val context = LocalContext.current
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var pendingDate by rememberSaveable { mutableStateOf<String?>(null) }
    var deadlineError by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(taskId) { vm.load(taskId) }

    // Leaving the editor (system back, top-bar back, app backgrounded) stores pending edits
    // instead of silently dropping them when Save was never tapped.
    BackHandler { vm.saveIfNeeded { nav.popBackStack() } }
    val lifecycle = LocalLifecycleOwner.current
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) vm.autoSaveNow()
        }
        lifecycle.lifecycle.addObserver(observer)
        onDispose { lifecycle.lifecycle.removeObserver(observer) }
    }

    if (confirmDelete) DhConfirmDialog(
        title = stringResource(R.string.task_delete_title),
        message = stringResource(R.string.task_delete_message, state.title),
        confirmLabel = stringResource(R.string.action_delete),
        dismissLabel = stringResource(R.string.action_cancel),
        onConfirm = { vm.delete { nav.popBackStack() } },
        onDismiss = { confirmDelete = false },
    )

    Scaffold(
        topBar = {
            DhTopBar(
                title = stringResource(if (state.isNew) R.string.task_new else R.string.task_edit),
                onBack = { vm.saveIfNeeded { nav.popBackStack() } },
                backContentDescription = stringResource(R.string.action_back),
                actions = {
                    if (!state.isNew) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.action_delete))
                        }
                        IconButton(onClick = { nav.navigate(FocusTimer(state.id)) }) {
                            Icon(Icons.Default.Timer, contentDescription = stringResource(R.string.cd_focus))
                        }
                    }
                    Button(
                        onClick = { vm.save { nav.popBackStack() } },
                        enabled = state.title.isNotBlank() && !state.isSaving,
                    ) { Text(stringResource(if (state.isSaving) R.string.action_saving else R.string.action_save)) }
                },
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding)
                .imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            // Large borderless title field first (frictionless capture/editing).
            TextField(
                value = state.title,
                onValueChange = { vm.update { copy(title = it) } },
                modifier = Modifier.fillMaxWidth(),
                textStyle = MaterialTheme.typography.headlineSmall,
                placeholder = { Text(stringResource(R.string.task_title_hint)) },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
            )

            // Schedule: ONE tappable due row (value opens date then time picker),
            // then reminder (read-only default from Settings) as grouped rows.
            val timeFmt = remember(locale) { SimpleDateFormat("HH:mm", locale) }
            val deadlineText = state.dueDate?.let { due ->
                val cal = Calendar.getInstance().apply { timeInMillis = due }
                val time = timeFmt.format(Date(due))
                fun sameDay(a: Calendar, b: Calendar) =
                    a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
                        a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
                when {
                    sameDay(cal, Calendar.getInstance()) -> context.getString(R.string.task_due_today, time)
                    sameDay(cal, Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }) ->
                        context.getString(R.string.task_due_tomorrow, time)
                    else -> deadlineFmt.format(Date(due))
                }
            } ?: stringResource(R.string.task_deadline_unset)
            val currentReminder = planReminder(state.dueDate, System.currentTimeMillis(), reminderMinutes)
            val reminderText = if (!systemAlerts) {
                stringResource(R.string.task_reminder_default_off)
            } else if (currentReminder == null) {
                stringResource(R.string.task_reminder_no_upcoming)
            } else if (currentReminder.minutesLeftAtFire == 0) {
                stringResource(R.string.task_reminder_at_deadline)
            } else if (reminderMinutes < 60) {
                context.resources.getQuantityString(R.plurals.reminder_minutes_before, reminderMinutes, reminderMinutes)
            } else if (reminderMinutes % 60 == 0) {
                val h = reminderMinutes / 60
                context.resources.getQuantityString(R.plurals.reminder_hours_before, h, h)
            } else {
                context.getString(R.string.reminder_hours_minutes_before, reminderMinutes / 60, reminderMinutes % 60)
            }
            val repeatSummary = when {
                !state.isRecurring -> stringResource(R.string.task_none)
                state.recurrenceType == RecurrenceType.DAILY -> stringResource(R.string.recurrence_daily)
                state.recurrenceType == RecurrenceType.WEEKLY -> stringResource(R.string.recurrence_weekly)
                state.recurrenceType == RecurrenceType.MONTHLY -> stringResource(R.string.recurrence_monthly)
                else -> state.intervalDays?.let { stringResource(R.string.recurrence_interval_value, it) }
                    ?: stringResource(R.string.recurrence_interval)
            }
            DhSection(title = stringResource(R.string.task_section_schedule)) {
                DhSettingsRow(
                    title = stringResource(R.string.task_deadline),
                    supporting = deadlineText,
                    leading = { DhTonalIcon(Icons.Default.Schedule, contentDescription = null) },
                    trailing = {
                        if (state.dueDate != null) {
                            IconButton(
                                onClick = { vm.update { copy(dueDate = null) }; deadlineError = null },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.task_remove_deadline))
                            }
                        }
                    },
                    onClick = { deadlineError = null; showDatePicker = true },
                )
                DhDivider()
                DhSettingsRow(
                    title = stringResource(R.string.task_reminder_title),
                    supporting = if (state.dueDate == null) stringResource(R.string.task_deadline_unset) else reminderText,
                    leading = { DhTonalIcon(Icons.Default.Notifications, contentDescription = null) },
                )
                DhDivider()
                DhSettingsRow(
                    title = stringResource(R.string.task_recurring),
                    supporting = repeatSummary,
                    leading = { DhTonalIcon(Icons.Default.Repeat, contentDescription = null) },
                    trailing = {
                        DhSwitch(
                            checked = state.isRecurring,
                            onCheckedChange = { vm.update { copy(isRecurring = it) } },
                        )
                    },
                    onClick = { vm.update { copy(isRecurring = !state.isRecurring) } },
                )
                if (state.isRecurring) {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                RecurrenceType.DAILY to stringResource(R.string.recurrence_daily),
                                RecurrenceType.WEEKLY to stringResource(R.string.recurrence_weekly),
                                RecurrenceType.MONTHLY to stringResource(R.string.recurrence_monthly),
                                RecurrenceType.INTERVAL to stringResource(R.string.recurrence_interval),
                            ).forEach { (type, label) ->
                                DhFilterChip(
                                    selected = state.recurrenceType == type,
                                    onClick = { vm.update { copy(recurrenceType = type) } },
                                    label = label,
                                )
                            }
                        }
                        when (state.recurrenceType) {
                            RecurrenceType.WEEKLY -> {
                                Text(
                                    stringResource(R.string.task_which_days),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (state.weeklyError) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    // ISO: 1=Monday .. 7=Sunday
                                    listOf(
                                        1 to R.string.weekday_mon, 2 to R.string.weekday_tue, 3 to R.string.weekday_wed,
                                        4 to R.string.weekday_thu, 5 to R.string.weekday_fri, 6 to R.string.weekday_sat,
                                        7 to R.string.weekday_sun,
                                    ).forEach { (iso, labelRes) ->
                                        DhFilterChip(
                                            selected = iso in state.recurrenceDaysOfWeek,
                                            onClick = { vm.toggleRecurrenceDay(iso) },
                                            label = stringResource(labelRes),
                                        )
                                    }
                                }
                                if (state.weeklyError) {
                                    Text(
                                        stringResource(R.string.task_select_day_error),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                } else {
                                    Text(
                                        stringResource(R.string.task_no_days_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            RecurrenceType.INTERVAL -> {
                                OutlinedTextField(
                                    value = state.intervalDays?.toString() ?: "",
                                    onValueChange = { vm.update { copy(intervalDays = it.toIntOrNull()) } },
                                    label = { Text(stringResource(R.string.task_every_n_days)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    isError = state.intervalError,
                                    supportingText = if (state.intervalError) {
                                        { Text(stringResource(R.string.task_interval_error), color = MaterialTheme.colorScheme.error) }
                                    } else null,
                                )
                            }
                            else -> Unit
                        }
                        Text(
                            stringResource(R.string.task_recurring_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            deadlineError?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            // Tags — chip row of existing categories + an "Add category" chip.
            // The name field and the "keep when empty" switch appear only while adding.
            DhSection(title = stringResource(R.string.task_category)) {
                var addingCategory by rememberSaveable { mutableStateOf(false) }
                var newCategory by rememberSaveable { mutableStateOf("") }
                var newCategoryPermanent by rememberSaveable { mutableStateOf(false) }
                FlowRow(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DhFilterChip(
                        selected = state.categories.isEmpty(),
                        onClick = { vm.clearCategories() },
                        label = stringResource(R.string.task_none),
                    )
                    categories.forEach { cat ->
                        DhFilterChip(
                            selected = state.categories.any { it.equals(cat.name, ignoreCase = true) },
                            onClick = { vm.toggleCategory(cat.name) },
                            label = cat.name,
                            leadingIcon = if (cat.isPermanent) {
                                {
                                    Icon(
                                        Icons.Default.PushPin,
                                        contentDescription = stringResource(R.string.task_permanent),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            } else null,
                        )
                    }
                    DhFilterChip(
                        selected = false,
                        onClick = { addingCategory = true },
                        label = stringResource(R.string.task_add_category),
                        leadingIcon = {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                }
                if (addingCategory) {
                    DhAddItemField(
                        value = newCategory,
                        onValueChange = { newCategory = it },
                        label = stringResource(R.string.task_new_category),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                        addDescription = stringResource(R.string.task_add_category),
                        onAdd = {
                            vm.createCategory(newCategory, newCategoryPermanent)
                            newCategory = ""
                            newCategoryPermanent = false
                            addingCategory = false
                        },
                    )
                    DhSettingsRow(
                        title = stringResource(R.string.task_keep_when_empty),
                        trailing = {
                            DhSwitch(
                                checked = newCategoryPermanent,
                                onCheckedChange = { newCategoryPermanent = it },
                            )
                        },
                        onClick = { newCategoryPermanent = !newCategoryPermanent },
                    )
                }
            }

            // Notes in their own quiet group.
            DhSection(title = stringResource(R.string.task_notes_field)) {
                OutlinedTextField(
                    value = state.notes,
                    onValueChange = { vm.update { copy(notes = it) } },
                    label = { Text(stringResource(R.string.task_notes_hint)) },
                    modifier = Modifier.fillMaxWidth().padding(12.dp).heightIn(min = 120.dp),
                    maxLines = 5,
                    shape = MaterialTheme.shapes.small,
                )
            }

            // Subtasks (checklist) with an add row at the bottom.
            DhSection(title = stringResource(R.string.task_subtasks)) {
                SubtaskSection(
                    subtasks = state.subtasks,
                    onAdd = vm::addSubtask,
                    onToggle = vm::toggleSubtask,
                    onEdit = vm::renameSubtask,
                    onRemove = vm::removeSubtask,
                )
            }

            // Priority and focus-duration editors are intentionally hidden; manual sortOrder
            // is the explicit prioritization mechanism.
        }

        val zone = ZoneId.systemDefault()
        if (showDatePicker) {
            val today = LocalDate.now(zone)
            val existing = state.dueDate?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
            val earliest = today.toPickerMillis()
            val dateState = rememberDatePickerState(
                initialSelectedDateMillis = (existing?.takeUnless { it.isBefore(today) } ?: today).toPickerMillis(),
                selectableDates = object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= earliest
                    override fun isSelectableYear(year: Int) = year >= today.year
                },
            )
            DatePickerDialog(
                onDismissRequest = { showDatePicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        pendingDate = dateState.selectedDateMillis?.let { pickerDate(it).toString() }
                        showDatePicker = false
                    }) { Text(stringResource(R.string.action_ok)) }
                },
                dismissButton = {
                    TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.action_dismiss)) }
                },
            ) { DatePicker(state = dateState) }
        }

        pendingDate?.let { selected ->
            val date = LocalDate.parse(selected)
            val now = ZonedDateTime.now(zone)
            val base = state.dueDate?.let { Instant.ofEpochMilli(it).atZone(zone) }
                ?.takeIf { date != now.toLocalDate() || it.toLocalTime() > now.toLocalTime() }
                ?: now.plusMinutes(1)
            val time = rememberTimePickerState(base.hour, base.minute, is24Hour = true)
            fun close() { pendingDate = null; deadlineError = null }
            AlertDialog(
                onDismissRequest = ::close,
                confirmButton = {
                    TextButton(onClick = {
                        val candidate = deadlineMillis(date, time.hour, time.minute, zone)
                        if (candidate > System.currentTimeMillis()) {
                            vm.update { copy(dueDate = candidate) }
                            close()
                        } else {
                            deadlineError = context.getString(R.string.task_past_date_error)
                        }
                    }) { Text(stringResource(R.string.action_ok)) }
                },
                dismissButton = {
                    TextButton(onClick = ::close) { Text(stringResource(R.string.action_dismiss)) }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TimePicker(state = time)
                        deadlineError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    }
                },
            )
        }
    }
}

/** The saved completion flag drives both progress and visibility, including during undo. */
@Composable
private fun SubtaskSection(
    subtasks: List<SubTask>,
    onAdd: (String) -> Unit,
    onToggle: (String) -> Unit,
    onEdit: (String, String) -> Unit,
    onRemove: (String) -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        var pendingRemoveId by rememberSaveable { mutableStateOf<String?>(null) }
        var showDone by rememberSaveable { mutableStateOf(false) }
        var editingId by rememberSaveable { mutableStateOf<String?>(null) }
        var editText by rememberSaveable { mutableStateOf("") }

        fun commitEdit() {
            val id = editingId ?: return
            if (editText.isNotBlank()) onEdit(id, editText)
            editingId = null
        }

        fun startEdit(sub: SubTask) {
            if (editingId != null && editingId != sub.id) commitEdit()
            editingId = sub.id
            editText = sub.title
        }

        val done = subtasks.count { it.isDone }
        if (subtasks.isNotEmpty()) {
            val progress by animateFloatAsState(
                targetValue = done.toFloat() / subtasks.size,
                animationSpec = tween(DhMotion.enter, easing = DhMotion.ease),
                label = "Checklist progress",
            )
            val progressLabel = stringResource(R.string.task_checklist_progress, done, subtasks.size)
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "$done/${subtasks.size}",
                    modifier = Modifier.padding(end = 8.dp).semantics { contentDescription = progressLabel },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (done > 0) {
                    TextButton(
                        onClick = {
                            if (showDone && subtasks.any { it.id == editingId && it.isDone }) commitEdit()
                            showDone = !showDone
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(1f, fill = false).heightIn(min = 48.dp),
                    ) {
                        Text(
                            stringResource(
                                if (showDone) R.string.task_hide_completed_subtasks
                                else R.string.task_show_completed_subtasks,
                                done,
                            ),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
            )
        }
        subtasks.forEach { sub ->
            key(sub.id) {
                AnimatedVisibility(
                    visible = showDone || !sub.isDone,
                    enter = fadeIn(tween(DhMotion.row)) + expandVertically(
                        tween(DhMotion.row, easing = DhMotion.ease), expandFrom = Alignment.Top,
                    ),
                    exit = fadeOut(tween(DhMotion.exit, delayMillis = DhMotion.press)) + shrinkVertically(
                        tween(DhMotion.exit, delayMillis = DhMotion.press, easing = DhMotion.ease),
                        shrinkTowards = Alignment.Top,
                    ),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (editingId == sub.id) {
                            val focusRequester = remember { FocusRequester() }
                            LaunchedEffect(Unit) { focusRequester.requestFocus() }
                            OutlinedTextField(
                                value = editText,
                                onValueChange = { editText = it },
                                modifier = Modifier.weight(1f).focusRequester(focusRequester),
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { commitEdit() }),
                            )
                            IconButton(
                                onClick = { commitEdit() },
                                enabled = editText.isNotBlank(),
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(Icons.Default.Check, contentDescription = stringResource(R.string.action_save),
                                    modifier = Modifier.size(18.dp))
                            }
                        } else {
                            DhCheck(
                                checked = sub.isDone,
                                onCheckedChange = {
                                    if (sub.isDone && done == 1) showDone = false
                                    onToggle(sub.id)
                                },
                                contentDescription = sub.title,
                            )
                            Text(
                                sub.title,
                                modifier = Modifier.weight(1f)
                                    .clickable(onClickLabel = stringResource(R.string.task_edit_subtask)) { startEdit(sub) }
                                    .heightIn(min = 48.dp).wrapContentHeight(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (sub.isDone) MaterialTheme.colorScheme.onSurfaceVariant
                                        else MaterialTheme.colorScheme.onSurface,
                                textDecoration = if (sub.isDone) TextDecoration.LineThrough else TextDecoration.None,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            IconButton(onClick = { pendingRemoveId = sub.id }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.task_remove_subtask, sub.title),
                                    modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        subtasks.firstOrNull { it.id == pendingRemoveId }?.let { pending ->
            DhConfirmDialog(
                title = stringResource(R.string.task_subtask_delete_title),
                message = stringResource(R.string.task_subtask_delete_confirm, pending.title),
                confirmLabel = stringResource(R.string.action_delete),
                onConfirm = {
                    pendingRemoveId = null
                    if (pending.isDone && done == 1) showDone = false
                    onRemove(pending.id)
                },
                onDismiss = { pendingRemoveId = null },
                dismissLabel = stringResource(R.string.action_cancel),
            )
        }
        var newSub by rememberSaveable { mutableStateOf("") }
        DhAddItemField(
            value = newSub,
            onValueChange = { newSub = it },
            label = stringResource(R.string.task_new_subtask),
            modifier = Modifier.fillMaxWidth(),
            addDescription = stringResource(R.string.task_add_subtask),
            onAdd = { onAdd(newSub); newSub = "" },
        )
    }
}
