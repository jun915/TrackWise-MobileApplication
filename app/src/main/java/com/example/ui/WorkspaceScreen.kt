@file:OptIn(ExperimentalFoundationApi::class)

package com.example.ui

import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.animation.core.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BirthdayEntity
import com.example.data.GroceryItemEntity
import com.example.data.HabitEntity
import com.example.data.TaskEntity
import com.example.data.WishItemEntity
import com.example.ui.theme.*
import com.example.utils.TrackWiseUtils
import java.text.SimpleDateFormat
import java.util.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.automirrored.filled.Send
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle

import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.interaction.MutableInteractionSource

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun WorkspaceScreen(
    viewModel: TrackWiseViewModel,
    modifier: Modifier = Modifier
) {
    val activeSubTab by viewModel.workspaceSubTab.collectAsState()
    val subTabs = listOf("Tasks", "Habit", "Wishlist", "Countdown", "Focus", "Grocery List")
    val focusManager = LocalFocusManager.current
    var subtaskTargetTask by remember { mutableStateOf<TaskEntity?>(null) }
    val coroutineScope = rememberCoroutineScope()

    Box(modifier = modifier.fillMaxSize()) {
        val page = activeSubTab
        key(page) {
            var visible by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                visible = true
            }
            val alpha by animateFloatAsState(
                targetValue = if (visible) 1f else 0f,
                animationSpec = tween(durationMillis = 300, easing = LinearOutSlowInEasing)
            )
            val scale by animateFloatAsState(
                targetValue = if (visible) 1f else 0.96f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            val translationY by animateFloatAsState(
                targetValue = if (visible) 0f else 24f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        this.alpha = alpha
                        this.scaleX = scale
                        this.scaleY = scale
                        this.translationY = translationY
                    }
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            focusManager.clearFocus()
                        }
                        .padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    when (page) {
                        0 -> { // Tasks Sub-Tab
                            item { TaskSection(viewModel = viewModel, onAddSubtaskClick = { subtaskTargetTask = it }) }
                        }
                        1 -> { // Habit Sub-Tab
                            item {
                                HabitSection(
                                    viewModel = viewModel,
                                    onHabitClick = { viewModel.setActiveDetailHabit(it) }
                                )
                            }
                        }
                        2 -> { // Wishlist Sub-Tab
                            item { WishlistSection(viewModel = viewModel) }
                        }
                        3 -> { // Birthdays Sub-Tab
                            item { BirthdaySection(viewModel = viewModel) }
                        }
                        4 -> { // Alarms & Clocks Sub-Tab
                            item { AlarmTimerSection(viewModel = viewModel) }
                        }
                        5 -> { // Grocery List Sub-Tab
                            item { GrocerySection(viewModel = viewModel) }
                        }
                    }
                }
            }
        }

        // Subtask custom overlay bottom sheet in the main window context for perfect keyboard tracking
        if (subtaskTargetTask != null) {
            val parentTask = subtaskTargetTask!!
            var newSubtaskTitle by remember { mutableStateOf("") }
            var newSubtaskDueDate by remember { mutableStateOf(parentTask.deadline) }
            var newSubtaskDueTime by remember { mutableStateOf(parentTask.dueTime ?: "") }
            var showSubtaskDatePicker by remember { mutableStateOf(false) }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.4f))
                    .safeBottomActionBarPadding(extraBottom = APP_SAFE_BOTTOM_GAP, liftWithKeyboard = true)
                    .clickable { subtaskTargetTask = null },
                contentAlignment = Alignment.BottomCenter
            ) {
                Card(
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            focusManager.clearFocus()
                        }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Drag Handle
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f), CircleShape)
                                .align(Alignment.CenterHorizontally)
                        )

                        // Header info
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Add Subtask to: ${parentTask.title}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = BrandCyan
                            )
                            IconButton(
                                onClick = { subtaskTargetTask = null },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Dismiss",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        // Focus management
                        val focusRequester = remember { FocusRequester() }
                        LaunchedEffect(Unit) {
                            focusRequester.requestFocus()
                        }

                        // Subtask Title input
                        BasicTextField(
                            value = newSubtaskTitle,
                            onValueChange = { newSubtaskTitle = it },
                            textStyle = TextStyle(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(BrandCyan),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester),
                            decorationBox = { innerTextField ->
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    if (newSubtaskTitle.isEmpty()) {
                                        Text(
                                            text = "What subtask would you like to do?",
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                        )
                                    }
                                    innerTextField()
                                }
                            }
                        )

                        val todayStr = remember { TrackWiseUtils.getTodayString() }
                        val subtaskDateText = if (newSubtaskDueDate.isEmpty()) "Today" else {
                            if (newSubtaskDueDate == todayStr) "Today" else newSubtaskDueDate
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                // Date Pill
                                Surface(
                                    onClick = { showSubtaskDatePicker = true },
                                    shape = RoundedCornerShape(12.dp),
                                    color = BrandCyan.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, BrandCyan.copy(alpha = 0.3f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CalendarToday,
                                            contentDescription = "Select Subtask Date",
                                            tint = BrandCyan,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = subtaskDateText,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = BrandCyan
                                        )
                                    }
                                }
                            }

                            // Circular Send/Add button on right
                            Button(
                                onClick = {
                                    if (newSubtaskTitle.isNotBlank()) {
                                        viewModel.addSubTask(
                                            task = parentTask,
                                            subTitle = newSubtaskTitle,
                                            dueDate = if (newSubtaskDueDate.isBlank()) null else newSubtaskDueDate,
                                            dueTime = null
                                        )
                                        subtaskTargetTask = null
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = BrandCyan),
                                enabled = newSubtaskTitle.isNotBlank(),
                                shape = CircleShape,
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Save Subtask",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            CustomDatePickerSheet(
                visible = showSubtaskDatePicker,
                currentDate = if (newSubtaskDueDate.isEmpty()) parentTask.deadline else newSubtaskDueDate,
                currentTime = if (newSubtaskDueTime.isEmpty()) null else newSubtaskDueTime,
                currentReminder = "On the day",
                currentRepeat = "none",
                onDismiss = { showSubtaskDatePicker = false },
                onConfirm = { date, time, _, _, _, _ ->
                    newSubtaskDueDate = date
                    newSubtaskDueTime = time ?: ""
                    showSubtaskDatePicker = false
                },
                maxDateStr = parentTask.deadline
            )
        }


    }
}

// ==================== 1. TASKS SECTION ====================
@Composable
fun TaskSection(
    viewModel: TrackWiseViewModel,
    onAddSubtaskClick: (TaskEntity) -> Unit
) {
    val focusManager = LocalFocusManager.current
    val tasks by viewModel.allTasks.collectAsState()
    val selectedFolder by viewModel.selectedTaskFolder.collectAsState()
    val selectedTag by viewModel.selectedTaskTag.collectAsState()
    
    var showForm by remember { mutableStateOf(false) }
    
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var project by remember { mutableStateOf("Work") }
    var priority by remember { mutableStateOf("medium") }
    var deadline by remember { mutableStateOf(TrackWiseUtils.getTodayString()) }
    var reminderTime by remember { mutableStateOf("08:00") }
    var remindMe by remember { mutableStateOf(false) }
    var reminderDate by remember { mutableStateOf(TrackWiseUtils.getTodayString()) }
    var dueTime by remember { mutableStateOf("") }
 
    var showErrors by remember { mutableStateOf(false) }
    val titleError = if (title.isBlank()) "Task Title is required" else null
    val deadlineError = if (deadline.isNotBlank() && !deadline.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) "Use YYYY-MM-DD format" else null
    val reminderError = if (reminderTime.isNotBlank() && !reminderTime.matches(Regex("\\d{2}:\\d{2}"))) "Use HH:MM format (24h)" else null

    val projects = listOf("Personal", "Work")
    val priorities = listOf("low", "medium", "high")

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (showForm) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("CREATE NEW TASK", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BrandViolet)

                    CompactOutlinedTextField(
                        value = title,
                        onValueChange = { 
                            title = it 
                            if (it.isNotBlank()) showErrors = false
                        },
                        label = "Task Title *",
                        isError = showErrors && titleError != null,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BrandViolet, focusedLabelColor = BrandViolet),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (showErrors && titleError != null) {
                        Text(titleError, color = MaterialTheme.colorScheme.error, fontSize = 11.sp, modifier = Modifier.padding(start = 4.dp))
                    }

                    CompactOutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = "Description",
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BrandViolet, focusedLabelColor = BrandViolet),
                        modifier = Modifier.fillMaxWidth()
                    )

                    CompactOutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = "Notes (e.g. key details, urls, logs)",
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BrandViolet, focusedLabelColor = BrandViolet),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Project Workspace (Simple Row selection, centered text)
                    Column {
                        Text("Project Workspace", fontSize = 12.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            projects.forEach { proj ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = if (project == proj) BrandViolet else MaterialTheme.colorScheme.surfaceVariant),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { project = proj }
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = proj,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(vertical = 8.dp),
                                            color = if (project == proj) Color.White else MaterialTheme.colorScheme.onBackground
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                        // Priority selection
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text("Priority", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                priorities.forEach { prio ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (priority == prio) BrandViolet else MaterialTheme.colorScheme.surfaceVariant)
                                            .clickable { priority = prio }
                                            .padding(vertical = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(prio.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (priority == prio) Color.White else MaterialTheme.colorScheme.onBackground)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DatePickerField(
                            dateStr = deadline,
                            label = "Deadline Date",
                            onDateSelected = {
                                deadline = it
                                showErrors = false
                            },
                            tintColor = BrandViolet,
                            modifier = Modifier.weight(1f)
                        )
                        TimePickerField(
                            timeStr = dueTime,
                            label = "Due Time (Optional)",
                            onTimeSelected = { dueTime = it },
                            modifier = Modifier.weight(1f),
                            tintColor = BrandViolet
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(
                            checked = remindMe,
                            onCheckedChange = { remindMe = it },
                            colors = CheckboxDefaults.colors(checkedColor = BrandViolet)
                        )
                        Text("Remind Me", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                    }

                    if (remindMe) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            DatePickerField(
                                dateStr = reminderDate,
                                label = "Reminder Date",
                                onDateSelected = { reminderDate = it },
                                modifier = Modifier.weight(1f),
                                tintColor = BrandViolet
                            )
                            TimePickerField(
                                timeStr = reminderTime,
                                label = "Reminder Time",
                                onTimeSelected = { reminderTime = it },
                                modifier = Modifier.weight(1f),
                                tintColor = BrandViolet
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (titleError == null && deadlineError == null) {
                                viewModel.addTask(
                                    title = title,
                                    description = description,
                                    project = project,
                                    priority = priority,
                                    points = 0,
                                    deadline = deadline,
                                    reminderTime = if (remindMe) reminderTime else null,
                                    notes = notes,
                                    dueTime = if (dueTime.isBlank()) null else dueTime,
                                    reminderDate = if (remindMe) reminderDate else null
                                )
                                // Add notification/log reminder setting if checked
                                if (remindMe) {
                                    viewModel.addNotification(
                                        title = "Reminder Configured",
                                        message = "You will be reminded for \"$title\" on $reminderDate at $reminderTime."
                                    )
                                }
                                // Reset
                                title = ""
                                description = ""
                                notes = ""
                                dueTime = ""
                                remindMe = false
                                reminderDate = TrackWiseUtils.getTodayString()
                                reminderTime = "08:00"
                                showForm = false
                                showErrors = false
                            } else {
                                showErrors = true
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BrandViolet),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Add Task", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Tasks Grid/List
        var taskFilterTab by remember { mutableStateOf("this_month") } // "this_month", "my_day", or "all"
        val todayStr = TrackWiseUtils.getTodayString()
        val currentMonthPrefix = if (todayStr.length >= 7) todayStr.substring(0, 7) else ""
        val dismissedTaskIdsToday by viewModel.dismissedTaskIdsToday.collectAsState()
        val pinnedTaskIds by viewModel.pinnedTaskIds.collectAsState()

        val thisMonthTasksCount = remember(tasks, currentMonthPrefix) {
            tasks.count { task ->
                !task.notes.contains("[ARCHIVED]") &&
                task.deadline.isNotBlank() &&
                task.deadline.startsWith(currentMonthPrefix)
            }
        }
        val allTasksCount = remember(tasks) {
            tasks.count { !it.notes.contains("[ARCHIVED]") }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = taskFilterTab == "this_month",
                onClick = { taskFilterTab = "this_month" },
                label = { Text("This Month ($thisMonthTasksCount)", fontWeight = FontWeight.Bold) },
                leadingIcon = {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = BrandViolet,
                    selectedLabelColor = Color.White,
                    selectedLeadingIconColor = Color.White
                ),
                shape = RoundedCornerShape(20.dp)
            )
            FilterChip(
                selected = taskFilterTab == "all",
                onClick = { taskFilterTab = "all" },
                label = { Text("All Tasks ($allTasksCount)", fontWeight = FontWeight.Bold) },
                leadingIcon = {
                    Icon(Icons.Default.List, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = BrandViolet,
                    selectedLabelColor = Color.White,
                    selectedLeadingIconColor = Color.White
                ),
                shape = RoundedCornerShape(20.dp)
            )
        }

        val filteredTasks = remember(tasks, selectedFolder, selectedTag, dismissedTaskIdsToday, pinnedTaskIds, taskFilterTab, todayStr, currentMonthPrefix) {
            tasks.filter { task ->
                if (dismissedTaskIdsToday.contains(task.id)) return@filter false
                if (task.notes.contains("[ARCHIVED]")) return@filter false

                if (taskFilterTab == "this_month") {
                    val isForThisMonth = task.deadline.isNotBlank() && task.deadline.startsWith(currentMonthPrefix)
                    if (!isForThisMonth) return@filter false
                }

                if (selectedFolder != null) {
                    task.project.equals(selectedFolder, ignoreCase = true)
                } else if (selectedTag != null) {
                    val tagLower = selectedTag!!.lowercase()
                    task.title.lowercase().contains(tagLower) ||
                    task.description.lowercase().contains(tagLower) ||
                    task.notes.lowercase().contains(tagLower)
                } else {
                    true
                }
            }.sortedWith(
                compareBy<TaskEntity> { !pinnedTaskIds.contains(it.id) && !it.notes.contains("[PINNED]") }
                    .thenBy { TrackWiseUtils.getPinTimestamp(it.notes) }
                    .thenBy { it.title }
            )
        }

        if (selectedFolder != null || selectedTag != null) {
            Surface(
                color = BrandViolet.copy(alpha = 0.1f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (selectedFolder != null) Icons.Default.Folder else Icons.Default.LocalOffer,
                            contentDescription = "Active Filter",
                            tint = BrandViolet,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Showing tasks in ${selectedFolder ?: selectedTag}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = BrandViolet
                        )
                    }
                    IconButton(
                        onClick = {
                            viewModel.setSelectedTaskFolder(null)
                            viewModel.setSelectedTaskTag(null)
                        },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Clear Filter", tint = BrandViolet, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }

        if (filteredTasks.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (selectedFolder != null || selectedTag != null) "No tasks match this filter." else "No tasks added yet. Create one to get started!",
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )
                Button(
                    onClick = { viewModel.openAddTaskSheet() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.background(Brush.linearGradient(colors = listOf(BrandViolet, BrandCyan)), RoundedCornerShape(12.dp))
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Task", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        } else {
            val groupedTaskEntries = remember(filteredTasks, selectedFolder) {
                if (selectedFolder != null) {
                    listOf(selectedFolder!! to filteredTasks.sortedWith(
                        compareBy<TaskEntity> { if (it.completed) 1 else 0 }
                            .thenBy { "${it.deadline.ifBlank { "9999-12-31" }} ${com.example.receiver.ReminderReceiver.parseTo24HourTime(it.reminderTime ?: it.dueTime) ?: "23:59"}" }
                    ))
                } else {
                    filteredTasks.groupBy { task ->
                        task.project.ifBlank { "Inbox" }
                    }.entries.sortedByDescending { it.value.size }.map { entry ->
                        entry.key to entry.value.sortedWith(
                            compareBy<TaskEntity> { if (it.completed) 1 else 0 }
                                .thenBy { "${it.deadline.ifBlank { "9999-12-31" }} ${com.example.receiver.ReminderReceiver.parseTo24HourTime(it.reminderTime ?: it.dueTime) ?: "23:59"}" }
                        )
                    }
                }
            }

            var itemIdx = 0
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                groupedTaskEntries.forEach { (folderName, folderTasks) ->
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (selectedFolder == null && (groupedTaskEntries.size > 1 || folderName != "Inbox")) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                            ) {
                                Icon(
                                    Icons.Default.Folder,
                                    contentDescription = null,
                                    tint = BrandViolet,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = folderName,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f)
                                )
                                Text(
                                    text = "(${folderTasks.size})",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.45f)
                                )
                            }
                        }
                        folderTasks.forEach { task ->
                            val index = itemIdx++
                            StaggeredItem(index = index) {
                                SwipeableTaskItem(
                                    task = task,
                                    onToggleTask = { viewModel.toggleTaskCompletion(task) },
                                    onDeleteTask = { viewModel.deleteTask(task.id) },
                                    onArchiveTask = { viewModel.updateTask(task.copy(notes = task.notes + "[ARCHIVED]")) },
                                    onPinTask = {
                                        val isPinned = task.notes.contains("[PINNED]")
                                        val newNotes = if (isPinned) {
                                            task.notes.replace(Regex("\\[PINNED.*?\\]"), "").trim()
                                        } else {
                                            (task.notes + " [PINNED:${System.currentTimeMillis()}]").trim()
                                        }
                                        viewModel.updateTask(task.copy(notes = newNotes))
                                    },
                                    onPostponeTask = {
                                        try {
                                            val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                                            val curDate = sdf.parse(task.deadline)
                                            val cal = java.util.Calendar.getInstance().apply {
                                                time = curDate
                                                add(java.util.Calendar.DAY_OF_YEAR, 1)
                                            }
                                            val newDeadline = sdf.format(cal.time)
                                            viewModel.updateTask(task.copy(deadline = newDeadline))
                                        } catch (e: Exception) {
                                            e.printStackTrace()
                                        }
                                    },
                                    onDismissForToday = { viewModel.dismissTaskForToday(task.id) }
                                ) {
                                    TaskCard(task = task, viewModel = viewModel, onAddSubtaskClick = onAddSubtaskClick)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}




@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun TaskCard(
    task: TaskEntity,
    viewModel: TrackWiseViewModel,
    onAddSubtaskClick: (TaskEntity) -> Unit
) {
    val focusManager = LocalFocusManager.current
    val subtasks = TrackWiseUtils.deserializeSubTasks(task.subtasksJson)

    var showInlineAddSubtask by remember { mutableStateOf(false) }
    var newSubtaskTitle by remember { mutableStateOf("") }
    var newSubtaskDueDate by remember { mutableStateOf(task.deadline) }
    var newSubtaskDueTime by remember { mutableStateOf(task.dueTime ?: "") }

    var showLongPressMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val pinnedTaskIds by viewModel.pinnedTaskIds.collectAsState()
    val isPinned = pinnedTaskIds.contains(task.id) || task.notes.contains("[PINNED]")

    var xpTrigger by remember { mutableStateOf(0) }
    var xpAmount by remember { mutableStateOf(0) }
    val wishlistItems by viewModel.allWishlist.collectAsState()
    val wishlistCount = wishlistItems.size

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Confirm Delete", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to delete this task (${task.title})? This action cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    viewModel.deleteTask(task.id)
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    val priorityColor = when (task.priority) {
        "high" -> BrandRose
        "medium" -> BrandOrange
        "low" -> Color(0xFF1E40AF)
        else -> MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f)
    }

    val tileTextColor = if (task.completed) MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onBackground
    val isDark = MaterialTheme.colorScheme.onBackground.red > 0.5f
    val adaptiveBrandViolet = if (isDark) Color(0xFFA78BFA) else BrandViolet
    val gradientBrush = if (task.completed) {
        Brush.linearGradient(colors = listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surfaceVariant))
    } else {
        when (task.priority.lowercase()) {
            "high" -> if (isDark) {
                Brush.linearGradient(colors = listOf(Color(0xFF4C0519), Color(0xFF881337)))
            } else {
                Brush.linearGradient(colors = listOf(Color(0xFFFFF1F2), Color(0xFFFFD1D3)))
            }
            "medium" -> if (isDark) {
                Brush.linearGradient(colors = listOf(Color(0xFF431407), Color(0xFF7C2D12)))
            } else {
                Brush.linearGradient(colors = listOf(Color(0xFFFFF7ED), Color(0xFFFFEDD5)))
            }
            "low" -> if (isDark) {
                Brush.linearGradient(colors = listOf(Color(0xFF172554), Color(0xFF1E3A8A)))
            } else {
                Brush.linearGradient(colors = listOf(Color(0xFFEFF6FF), Color(0xFFDBEAFE)))
            }
            else -> if (isDark) {
                Brush.linearGradient(colors = listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surface))
            } else {
                Brush.linearGradient(colors = listOf(Color.White, Color(0xFFF9FAFB)))
            }
        }
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .background(gradientBrush, RoundedCornerShape(16.dp))
                .border(
                    width = if (isPinned) 1.5.dp else 1.dp,
                    color = if (isPinned) BrandAmber.copy(alpha = 0.85f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(16.dp)
                )
                .combinedClickable(
                    onClick = { viewModel.openEditTaskSheet(task) },
                    onLongClick = { showLongPressMenu = true }
                )
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                // Task Checkbox (Radio button with 6-dot burst animation)
                Box(contentAlignment = Alignment.Center) {
                    com.example.utils.CompletionBurstWrapper(
                        onClick = {
                            val nextCompleted = !task.completed
                            val todayStr = com.example.utils.TrackWiseUtils.getTodayString()
                            xpAmount = com.example.utils.TrackWiseUtils.calculateDynamicTaskXp(task, nextCompleted, todayStr, wishlistCount)
                            xpTrigger++
                            viewModel.toggleTaskCompletion(task)
                        },
                        dotColor = priorityColor,
                        dotCount = 6,
                        initialRadiusDp = 10.dp,
                        burstRadiusMaxDp = 24.dp,
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .border(
                                    1.5.dp,
                                    if (task.completed) priorityColor.copy(alpha = 0.5f) else priorityColor,
                                    CircleShape
                                )
                                .background(
                                    if (task.completed) priorityColor.copy(alpha = 0.2f) else Color.Transparent,
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (task.completed) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = priorityColor,
                                    modifier = Modifier.size(10.dp)
                                )
                            }
                        }
                    }

                    com.example.utils.FloatingXpEffect(trigger = xpTrigger, xpAmount = xpAmount)
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    // Task Title Row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = task.title,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                            color = tileTextColor,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (task.repeatType != "none") {
                            Icon(
                                imageVector = Icons.Default.Autorenew,
                                contentDescription = "Repeat configured",
                                tint = BrandGreen,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    
                    // Task Description
                    if (task.description.isNotBlank()) {
                        Text(
                            text = task.description,
                            fontSize = 12.sp,
                            color = tileTextColor.copy(alpha = 0.7f)
                        )
                    }
                    
                    // Task Notes
                    val cleanNotes = task.notes.replace(Regex("\\[PINNED.*?\\]"), "").replace("[ARCHIVED]", "").trim()
                    if (cleanNotes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "📝 $cleanNotes",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (task.completed) tileTextColor.copy(alpha = 0.5f) else adaptiveBrandViolet
                        )
                    }

                    // Tag Pills row (aligned to description from left)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Category/Project Pill
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Folder,
                                contentDescription = "Project",
                                tint = if (task.completed) tileTextColor.copy(alpha = 0.5f) else adaptiveBrandViolet,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = task.project,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (task.completed) tileTextColor.copy(alpha = 0.5f) else adaptiveBrandViolet
                            )
                        }

                        // Priority flag (show only color-coded flag icon, no text label)
                        Icon(
                            imageVector = Icons.Default.Flag,
                            contentDescription = "Priority: ${task.priority}",
                            tint = if (task.completed) tileTextColor.copy(alpha = 0.5f) else priorityColor,
                            modifier = Modifier.size(13.dp)
                        )

                        // Deadline Date with Clock Icon (if reminder is configured)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (task.reminderTime != null) Icons.Default.Alarm else Icons.Default.CalendarToday,
                                contentDescription = "Deadline",
                                tint = if (task.completed) tileTextColor.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = task.deadline,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (task.completed) tileTextColor.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                            )
                        }

                        // Reminder Time with Alarm Icon
                        if (task.reminderTime != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccessTime,
                                    contentDescription = "Reminder",
                                    tint = if (task.completed) tileTextColor.copy(alpha = 0.5f) else BrandOrange,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = task.reminderTime,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (task.completed) tileTextColor.copy(alpha = 0.5f) else BrandOrange
                                )
                            }
                        }

                        // Repeat Type with Repeat Icon
                        if (task.repeatType != "none") {
                            val repeatLabel = when (task.repeatType) {
                                "daily" -> "Daily"
                                "weekdays" -> "Weekdays"
                                "weekly" -> "Weekly"
                                "monthly" -> "Monthly"
                                "yearly" -> "Yearly"
                                else -> task.repeatType
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Autorenew,
                                    contentDescription = "Repeat",
                                    tint = if (task.completed) tileTextColor.copy(alpha = 0.5f) else BrandGreen,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = repeatLabel,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (task.completed) tileTextColor.copy(alpha = 0.5f) else BrandGreen
                                )
                            }
                        }
                    }

                    // Subtasks section (aligned to description from left)
                    if (subtasks.isNotEmpty()) {
                        Divider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)
                        )
                        Text(
                            text = "Subtasks",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (task.completed) tileTextColor.copy(alpha = 0.5f) else adaptiveBrandViolet
                        )

                        Column(
                            modifier = Modifier.padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            subtasks.forEach { sub ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .border(
                                                1.5.dp,
                                                if (sub.completed) BrandGreen else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
                                                CircleShape
                                            )
                                            .background(
                                                if (sub.completed) BrandGreen.copy(alpha = 0.2f) else Color.Transparent,
                                                CircleShape
                                            )
                                            .clickable { viewModel.toggleSubTask(task, sub.id) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (sub.completed) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = BrandGreen,
                                                modifier = Modifier.size(10.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(10.dp))
                                    
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = sub.title,
                                            fontSize = 12.sp,
                                            textDecoration = if (sub.completed) TextDecoration.LineThrough else TextDecoration.None,
                                            color = if (sub.completed) tileTextColor.copy(alpha = 0.5f) else tileTextColor
                                        )
                                        if (!sub.dueDate.isNullOrBlank() || !sub.dueTime.isNullOrBlank()) {
                                            val datePart = if (!sub.dueDate.isNullOrBlank()) "📅 ${sub.dueDate}" else ""
                                            val timePart = if (!sub.dueTime.isNullOrBlank()) "⏰ ${sub.dueTime}" else ""
                                            val spacer = if (datePart.isNotEmpty() && timePart.isNotEmpty()) " " else ""
                                            Text(
                                                text = "$datePart$spacer$timePart",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (task.completed) tileTextColor.copy(alpha = 0.5f) else adaptiveBrandViolet.copy(alpha = 0.8f)
                                            )
                                        }
                                    }
                                    
                                    IconButton(
                                        onClick = { viewModel.deleteSubTask(task, sub.id) },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = null,
                                            tint = if (task.completed) tileTextColor.copy(alpha = 0.5f) else BrandRose,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // +subtask link trigger (aligned to description from left)
                    TextButton(
                        onClick = { onAddSubtaskClick(task) },
                        modifier = Modifier.padding(top = 4.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = if (task.completed) tileTextColor.copy(alpha = 0.5f) else adaptiveBrandViolet
                        )
                        Text(
                            text = "Add Subtask",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (task.completed) tileTextColor.copy(alpha = 0.5f) else adaptiveBrandViolet,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                }

                // Days Left: just icon and number (right top corner of the card)
                val diffDays = remember(task.deadline) {
                    if (task.deadline.isBlank()) null else {
                        try {
                            val todayStr = com.example.utils.TrackWiseUtils.getTodayString()
                            val dDate = com.example.utils.TrackWiseUtils.parseDate(task.deadline)
                            val tDate = com.example.utils.TrackWiseUtils.parseDate(todayStr)
                            val diffMs = dDate.time - tDate.time
                            java.lang.Math.round(diffMs.toDouble() / (1000.0 * 60 * 60 * 24)).toInt()
                        } catch(e: Exception) {
                            0
                        }
                    }
                }
                diffDays?.let { days ->
                    val isOverdue = days < 0
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.padding(top = 4.dp, start = 8.dp)
                    ) {
                        Icon(
                            imageVector = if (isOverdue) Icons.Default.Warning else Icons.Default.Schedule,
                            contentDescription = null,
                            tint = if (isOverdue) MaterialTheme.colorScheme.error else BrandCyan,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "$days",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isOverdue) MaterialTheme.colorScheme.error else BrandCyan
                        )
                    }
                }
            }
        }
        if (isPinned) {
            Icon(
                imageVector = Icons.Default.PushPin,
                contentDescription = "Pinned",
                tint = BrandAmber,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 8.dp, end = 8.dp)
                    .rotate(-35f)
                    .size(13.dp)
            )
        }
        }
    }

        DropdownMenu(
            expanded = showLongPressMenu,
            onDismissRequest = { showLongPressMenu = false }
        ) {
            val pinnedTaskIds by viewModel.pinnedTaskIds.collectAsState()
            val isPinned = pinnedTaskIds.contains(task.id) || task.notes.contains("[PINNED]")

            DropdownMenuItem(
                text = { Text(if (isPinned) "Unpin Task" else "Pin to Top") },
                leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null, tint = BrandAmber) },
                onClick = {
                    showLongPressMenu = false
                    val isPinnedNotes = task.notes.contains("[PINNED]")
                    val newNotes = if (isPinnedNotes) {
                        task.notes.replace(Regex("\\[PINNED.*?\\]"), "").trim()
                    } else {
                        (task.notes + " [PINNED:${System.currentTimeMillis()}]").trim()
                    }
                    viewModel.updateTask(task.copy(notes = newNotes))
                    viewModel.togglePinTask(task.id)
                }
            )
            DropdownMenuItem(
                text = { Text("Edit Task") },
                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                onClick = {
                    showLongPressMenu = false
                    viewModel.openEditTaskSheet(task)
                }
            )
            DropdownMenuItem(
                text = { Text(if (task.completed) "Mark Incomplete" else "Mark Complete") },
                leadingIcon = { Icon(if (task.completed) Icons.Default.Close else Icons.Default.Check, contentDescription = null, tint = BrandGreen) },
                onClick = {
                    showLongPressMenu = false
                    viewModel.toggleTaskCompletion(task)
                }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f))
            DropdownMenuItem(
                text = { Text("Delete Task", color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                onClick = {
                    showLongPressMenu = false
                    showDeleteConfirm = true
                }
            )
        }
    }
}

// ==================== 2. HABITS SECTION ====================
@Composable
fun HabitSection(
    viewModel: TrackWiseViewModel,
    onHabitClick: (HabitEntity) -> Unit
) {
    val focusManager = LocalFocusManager.current
    val habits by viewModel.allHabits.collectAsState()
    val badHabits by viewModel.badHabits.collectAsState()
    val pinnedHabitIds by viewModel.pinnedHabitIds.collectAsState()
    var showForm by remember { mutableStateOf(false) }
    var habitModeTab by remember { mutableStateOf(0) } // 0 = Good Habits, 1 = Bad Habits (Break)
    var badHabitNameInput by remember { mutableStateOf("") }

    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Wellness") }

    var isMultipleTimes by remember { mutableStateOf(false) }
    var multipleTimesTargetInput by remember { mutableStateOf("1") }
    var isTimeBound by remember { mutableStateOf(false) }
    var timeBoundDurationInput by remember { mutableStateOf("") }

    var repeatType by remember { mutableStateOf("daily") }
    var customRepeatValue by remember { mutableStateOf("1") }
    var customRepeatUnit by remember { mutableStateOf("days") }
    var customRepeatDaysOfWeek by remember { mutableStateOf(emptySet<String>()) }
    var habitStartDate by remember { mutableStateOf(TrackWiseUtils.getTodayString()) }
    var habitEndDate by remember { mutableStateOf("") }
    var habitUntilIStop by remember { mutableStateOf(true) }
    var remindMe by remember { mutableStateOf(false) }
    var reminderDate by remember { mutableStateOf(TrackWiseUtils.getTodayString()) }
    var reminderTime by remember { mutableStateOf("08:00") }
    var dueTime by remember { mutableStateOf("") }
 
    var showErrors by remember { mutableStateOf(false) }
    val nameError = if (name.isBlank()) "Habit Name is required" else null
    val targetError = if (isMultipleTimes && (multipleTimesTargetInput.toIntOrNull() ?: 0) <= 0) "Target count must be at least 1" else null
    val durationError = if (isTimeBound && timeBoundDurationInput.isBlank()) "Duration is required for time-bound habits" else null
    val habitStartDateError = if (repeatType != "none" && habitStartDate.isNotBlank() && !habitStartDate.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) "Use YYYY-MM-DD format" else null
    val habitEndDateError = if (repeatType != "none" && !habitUntilIStop && habitEndDate.isNotBlank() && !habitEndDate.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) "Use YYYY-MM-DD format" else null

    val categories = listOf("Wellness", "Fitness", "Learning", "Productivity")

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // --- GOOD HABITS SECTION ---
        if (showForm) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("LAUNCH HABIT RUNWAY", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BrandOrange)

                    CompactOutlinedTextField(
                        value = name,
                        onValueChange = { 
                            name = it
                            if (it.isNotBlank()) showErrors = false
                        },
                        label = "Habit Name *",
                        isError = showErrors && nameError != null,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BrandOrange, focusedLabelColor = BrandOrange),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (showErrors && nameError != null) {
                        Text(nameError, color = MaterialTheme.colorScheme.error, fontSize = 11.sp, modifier = Modifier.padding(start = 4.dp))
                    }

                    TimePickerField(
                        timeStr = dueTime,
                        label = "Due Time",
                        onTimeSelected = { dueTime = it },
                        modifier = Modifier.fillMaxWidth(),
                        tintColor = BrandOrange
                    )

                    Column {
                        Text("Category", fontSize = 12.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            categories.forEach { cat ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = if (category == cat) BrandOrange else MaterialTheme.colorScheme.surfaceVariant),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { category = cat }
                                ) {
                                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        Text(cat, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp), color = if (category == cat) Color.White else MaterialTheme.colorScheme.onBackground)
                                    }
                                }
                            }
                        }
                    }

                    Text("Habit Type Constraint ⚙️", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BrandOrange)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isMultipleTimes) BrandOrange.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { 
                                    isMultipleTimes = !isMultipleTimes
                                    if (isMultipleTimes) isTimeBound = false
                                },
                            border = BorderStroke(1.dp, if (isMultipleTimes) BrandOrange else Color.Transparent),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text("Multiple Times", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (isMultipleTimes) BrandOrange else MaterialTheme.colorScheme.onSurface)
                                Text("Per Day", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }

                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isTimeBound) BrandOrange.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { 
                                    isTimeBound = !isTimeBound
                                    if (isTimeBound) isMultipleTimes = false
                                },
                            border = BorderStroke(1.dp, if (isTimeBound) BrandOrange else Color.Transparent),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text("Time Bound", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (isTimeBound) BrandOrange else MaterialTheme.colorScheme.onSurface)
                                Text("e.g. 30 mins", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    if (isMultipleTimes) {
                        CompactOutlinedTextField(
                            value = multipleTimesTargetInput,
                            onValueChange = { 
                                multipleTimesTargetInput = it 
                                showErrors = false
                            },
                            label = "Target Count Per Day",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = showErrors && targetError != null,
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BrandOrange, focusedLabelColor = BrandOrange),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (showErrors && targetError != null) {
                            Text(targetError, color = MaterialTheme.colorScheme.error, fontSize = 11.sp, modifier = Modifier.padding(start = 4.dp))
                        }
                    }

                    if (isTimeBound) {
                        CompactOutlinedTextField(
                            value = timeBoundDurationInput,
                            onValueChange = { 
                                timeBoundDurationInput = it 
                                showErrors = false
                            },
                            label = "Duration / Time Constraint (e.g. 30 mins)",
                            isError = showErrors && durationError != null,
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BrandOrange, focusedLabelColor = BrandOrange),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (showErrors && durationError != null) {
                            Text(durationError, color = MaterialTheme.colorScheme.error, fontSize = 11.sp, modifier = Modifier.padding(start = 4.dp))
                        }
                    }

                    RecurrenceSelector(
                        repeatType = repeatType,
                        onRepeatTypeChange = { repeatType = it },
                        customRepeatValue = customRepeatValue,
                        onCustomRepeatValueChange = { customRepeatValue = it },
                        customRepeatUnit = customRepeatUnit,
                        onCustomRepeatUnitChange = { customRepeatUnit = it },
                        customRepeatDaysOfWeek = customRepeatDaysOfWeek,
                        onCustomRepeatDaysOfWeekChange = { customRepeatDaysOfWeek = it },
                        startDate = habitStartDate,
                        onStartDateChange = { habitStartDate = it; showErrors = false },
                        endDate = habitEndDate,
                        onEndDateChange = { habitEndDate = it; showErrors = false },
                        untilIStop = habitUntilIStop,
                        onUntilIStopChange = { habitUntilIStop = it; showErrors = false },
                        themeColor = BrandOrange,
                        startDateError = if (showErrors) habitStartDateError else null,
                        endDateError = if (showErrors) habitEndDateError else null
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(
                            checked = remindMe,
                            onCheckedChange = { remindMe = it },
                            colors = CheckboxDefaults.colors(checkedColor = BrandOrange)
                        )
                        Text("Remind Me", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                    }

                    if (remindMe) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            DatePickerField(
                                dateStr = reminderDate,
                                label = "Reminder Date",
                                onDateSelected = { reminderDate = it },
                                modifier = Modifier.weight(1f),
                                tintColor = BrandOrange
                            )
                            TimePickerField(
                                timeStr = reminderTime,
                                label = "Reminder Time",
                                onTimeSelected = { reminderTime = it },
                                modifier = Modifier.weight(1f),
                                tintColor = BrandOrange
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (nameError == null && targetError == null && durationError == null && habitStartDateError == null && habitEndDateError == null) {
                                viewModel.addHabit(
                                    name = name,
                                    category = category,
                                    isMultipleTimesPerDay = isMultipleTimes,
                                    multipleTimesTarget = if (isMultipleTimes) (multipleTimesTargetInput.toIntOrNull() ?: 1) else 1,
                                    isTimeBound = isTimeBound,
                                    timeBoundDuration = if (isTimeBound) timeBoundDurationInput else null,
                                    repeatType = repeatType,
                                    customRepeatValue = customRepeatValue.toIntOrNull() ?: 1,
                                    customRepeatUnit = customRepeatUnit,
                                    customRepeatDaysOfWeek = if (repeatType == "custom" && customRepeatUnit == "weeks") customRepeatDaysOfWeek.joinToString(",") else null,
                                    startDate = if (repeatType == "none") null else habitStartDate,
                                    endDate = if (repeatType == "none" || habitUntilIStop) null else habitEndDate,
                                    remindMe = remindMe,
                                    reminderDate = if (remindMe) reminderDate else null,
                                    reminderTime = if (remindMe) reminderTime else null,
                                    dueTime = if (dueTime.isBlank()) null else dueTime
                                )
                                // Reset
                                name = ""
                                dueTime = ""
                                isMultipleTimes = false
                                multipleTimesTargetInput = "1"
                                isTimeBound = false
                                timeBoundDurationInput = ""
                                repeatType = "none"
                                customRepeatValue = "1"
                                customRepeatUnit = "days"
                                customRepeatDaysOfWeek = emptySet()
                                habitStartDate = TrackWiseUtils.getTodayString()
                                habitEndDate = ""
                                habitUntilIStop = true
                                remindMe = false
                                reminderDate = TrackWiseUtils.getTodayString()
                                reminderTime = "08:00"
                                showForm = false
                                showErrors = false
                            } else {
                                showErrors = true
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BrandOrange),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Create Habit", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        val selectedFolder by viewModel.selectedTaskFolder.collectAsState()
        val dismissedHabitKeys by viewModel.dismissedHabitKeys.collectAsState()
        var habitFilterTab by remember { mutableStateOf("my_day") } // "my_day" or "all"
        val todayStr = TrackWiseUtils.getTodayString()

        val myDayHabitsCount = remember(habits, todayStr) {
            habits.count { habit ->
                TrackWiseUtils.shouldShowHabitOnDate(habit, todayStr) ||
                    TrackWiseUtils.isHabitPausedOnDate(habit, todayStr)
            }
        }
        val allHabitsCount = habits.size

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = habitFilterTab == "my_day",
                onClick = { habitFilterTab = "my_day" },
                label = { Text("My Day ($myDayHabitsCount)", fontWeight = FontWeight.Bold) },
                leadingIcon = {
                    Icon(Icons.Default.Today, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = BrandOrange,
                    selectedLabelColor = Color.White,
                    selectedLeadingIconColor = Color.White
                ),
                shape = RoundedCornerShape(20.dp)
            )
            FilterChip(
                selected = habitFilterTab == "all",
                onClick = { habitFilterTab = "all" },
                label = { Text("All Habits ($allHabitsCount)", fontWeight = FontWeight.Bold) },
                leadingIcon = {
                    Icon(Icons.Default.List, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = BrandOrange,
                    selectedLabelColor = Color.White,
                    selectedLeadingIconColor = Color.White
                ),
                shape = RoundedCornerShape(20.dp)
            )
        }

        val filteredHabits = remember(habits, selectedFolder, dismissedHabitKeys, habitFilterTab, todayStr) {
            val list = habits.filter { habit ->
                if (selectedFolder != null) {
                    if (!habit.section.split(",").map { it.trim().lowercase() }.contains(selectedFolder!!.lowercase())) return@filter false
                }
                if (viewModel.isHabitDismissedForCurrentPeriod(habit.id, habit.frequency)) return@filter false

                if (habitFilterTab == "my_day") {
                    val isDueToday = TrackWiseUtils.shouldShowHabitOnDate(habit, todayStr)
                    val isPausedToday = TrackWiseUtils.isHabitPausedOnDate(habit, todayStr)
                    if (!isDueToday && !isPausedToday) return@filter false
                }
                true
            }
            list.sortedWith(
                compareBy<HabitEntity> { TrackWiseUtils.isHabitPausedOnDate(it, todayStr) }
                    .thenBy { !it.notes.contains("[PINNED]") }
                    .thenBy { TrackWiseUtils.getPinTimestamp(it.notes) }
                    .thenBy { it.name }
            )
        }

        if (selectedFolder != null) {
            Surface(
                color = BrandOrange.copy(alpha = 0.1f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Folder,
                            contentDescription = "Active Filter",
                            tint = BrandOrange,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Showing habits in $selectedFolder",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = BrandOrange
                        )
                    }
                    IconButton(
                        onClick = {
                            viewModel.setSelectedTaskFolder(null)
                        },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Clear Filter", tint = BrandOrange, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }

        // Display filtered habits in Workspace so they are always visible, manageable, editable, and deletable
        if (filteredHabits.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (selectedFolder == null) "No habit runways configured yet. Create one above or click below!" else "No habits assigned to folder \"$selectedFolder\" yet.",
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )
                Button(
                    onClick = { viewModel.openHabitCreationSheet() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Habit", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        } else {
            val groupedHabitEntries = remember(filteredHabits, selectedFolder, pinnedHabitIds) {
                if (selectedFolder != null) {
                    listOf(selectedFolder!! to filteredHabits.sortedWith(
                        compareBy<HabitEntity> { habit ->
                            val isPinned = pinnedHabitIds.contains(habit.id) || habit.notes.contains("[PINNED]")
                            !isPinned
                        }.thenBy { habit ->
                            com.example.receiver.ReminderReceiver.parseTo24HourTime(habit.reminderTime) ?: "23:59"
                        }
                    ))
                } else {
                    filteredHabits.groupBy { habit ->
                        habit.section.split(",").firstOrNull { it.isNotBlank() } ?: "Inbox"
                    }.entries.sortedByDescending { it.value.size }.map { entry ->
                        entry.key to entry.value.sortedWith(
                            compareBy<HabitEntity> { habit ->
                                val isPinned = pinnedHabitIds.contains(habit.id) || habit.notes.contains("[PINNED]")
                                !isPinned
                            }.thenBy { habit ->
                                com.example.receiver.ReminderReceiver.parseTo24HourTime(habit.reminderTime) ?: "23:59"
                            }
                        )
                    }
                }
            }

            var itemIdx = 0
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                groupedHabitEntries.forEach { (folderName, folderHabits) ->
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (selectedFolder == null && (groupedHabitEntries.size > 1 || folderName != "Inbox")) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                            ) {
                                Icon(
                                    Icons.Default.Folder,
                                    contentDescription = null,
                                    tint = BrandOrange,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = folderName,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f)
                                )
                                Text(
                                    text = "(${folderHabits.size})",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.45f)
                                )
                            }
                        }
                        folderHabits.forEach { habit ->
                            val index = itemIdx++
                            StaggeredItem(index = index) {
                                HabitCard(
                                    habit = habit,
                                    viewModel = viewModel,
                                    onHabitClick = { onHabitClick(habit) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun HabitCard(
    habit: HabitEntity,
    viewModel: TrackWiseViewModel,
    onHabitClick: (HabitEntity) -> Unit = {}
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val completedDays = TrackWiseUtils.deserializeStringList(habit.daysCompletedJson)
    val today = TrackWiseUtils.getTodayString()
    val completedCountToday = completedDays.count { it == today }
    val isCompletedToday = if (habit.isMultipleTimesPerDay) {
        completedCountToday >= habit.multipleTimesTarget
    } else {
        completedCountToday >= 1
    }
    val pauseInfo = remember(habit.notes, today) {
        TrackWiseUtils.getActiveOrUpcomingPauseInfo(habit, today)
    }
    val isPausedToday = pauseInfo != null && !pauseInfo.isFutureStart

    var showLongPressMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showPauseDialog by remember { mutableStateOf(false) }
    val pinnedHabitIds by viewModel.pinnedHabitIds.collectAsState()
    val isPinned = pinnedHabitIds.contains(habit.id) || habit.notes.contains("[PINNED]")

    var xpTrigger by remember { mutableStateOf(0) }
    var xpAmount by remember { mutableStateOf(0) }
    val wishlistItems by viewModel.allWishlist.collectAsState()
    val wishlistCount = wishlistItems.size

    if (showPauseDialog) {
        PauseHabitDialog(
            habit = habit,
            isCompletedToday = isCompletedToday,
            onDismiss = { showPauseDialog = false },
            onConfirmPause = { startDate, durationDays ->
                viewModel.pauseHabit(habit, startDate, durationDays)
                val resumeDate = TrackWiseUtils.addDaysToDate(startDate, durationDays)
                android.widget.Toast.makeText(
                    context,
                    "Paused for $durationDays ${if (durationDays == 1) "day" else "days"} • Resumes ${TrackWiseUtils.formatShortDisplayDate(resumeDate)}",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
                showPauseDialog = false
            },
            onResumeNow = if (pauseInfo != null) {
                {
                    viewModel.resumeHabit(habit)
                    android.widget.Toast.makeText(context, "Habit resumed!", android.widget.Toast.LENGTH_SHORT).show()
                    showPauseDialog = false
                }
            } else null
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Confirm Delete", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to delete this habit (${habit.name})? This action cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    viewModel.deleteHabit(habit.id)
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    var showEditDialog by remember { mutableStateOf(false) }
    if (showEditDialog) {
        var editName by remember { mutableStateOf(habit.name) }
        var editCategory by remember { mutableStateOf(habit.category) }
        var editNotes by remember { mutableStateOf(TrackWiseUtils.getCleanHabitNotes(habit.notes)) }
        var editMultipleTimes by remember { mutableStateOf(habit.isMultipleTimesPerDay) }
        var editMultipleTimesTarget by remember { mutableStateOf(habit.multipleTimesTarget.toString()) }
        var editTimeBound by remember { mutableStateOf(habit.isTimeBound) }
        var editTimeBoundDuration by remember { mutableStateOf(habit.timeBoundDuration ?: "") }
        var editRemindMe by remember { mutableStateOf(habit.remindMe) }
        var editReminderDate by remember { mutableStateOf(habit.reminderDate ?: TrackWiseUtils.getTodayString()) }
        var editReminderTimes by remember(habit) {
            mutableStateOf(
                if (habit.remindMe && !habit.reminderTime.isNullOrBlank()) {
                    habit.reminderTime!!.split(", ").filter { it.isNotBlank() }.toMutableList()
                } else mutableListOf<String>()
            )
        }
        var editDueTime by remember { mutableStateOf(habit.dueTime ?: "") }
        var editBackgroundImage by remember { mutableStateOf(habit.backgroundImage) }

        var editRepeatType by remember { mutableStateOf(habit.repeatType) }
        var editCustomRepeatValue by remember { mutableStateOf(habit.customRepeatValue.toString()) }
        var editCustomRepeatUnit by remember { mutableStateOf(habit.customRepeatUnit) }
        var editCustomRepeatDaysOfWeek by remember {
            mutableStateOf(
                if (habit.customRepeatDaysOfWeek.isNullOrBlank()) emptySet<String>()
                else habit.customRepeatDaysOfWeek.split(",").toSet()
            )
        }
        var editHabitStartDate by remember { mutableStateOf(habit.startDate ?: TrackWiseUtils.getTodayString()) }
        var editHabitEndDate by remember { mutableStateOf(habit.endDate ?: "") }
        var editHabitUntilIStop by remember { mutableStateOf(habit.endDate.isNullOrBlank()) }

        val scrollState = rememberScrollState()
        LaunchedEffect(scrollState.isScrollInProgress) {
            if (scrollState.isScrollInProgress) {
                focusManager.clearFocus()
            }
        }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Habit ⚙️", fontWeight = FontWeight.Bold, color = BrandOrange) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .verticalScroll(scrollState)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            focusManager.clearFocus()
                        }
                ) {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("Habit Name *") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    TimePickerField(
                        timeStr = editDueTime,
                        label = "Due Time",
                        onTimeSelected = { editDueTime = it },
                        modifier = Modifier.fillMaxWidth(),
                        tintColor = BrandOrange
                    )

                    Column {
                        Text("Category", fontSize = 12.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Wellness", "Fitness", "Learning", "Productivity").forEach { cat ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = if (editCategory == cat) BrandOrange else MaterialTheme.colorScheme.surfaceVariant),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { editCategory = cat }
                                ) {
                                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        Text(cat, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp), color = if (editCategory == cat) Color.White else MaterialTheme.colorScheme.onBackground)
                                    }
                                }
                            }
                        }
                    }

                    Column {
                        Text("Background Illustration Style", fontSize = 12.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val bgOptions = listOf(
                                "window" to "🌅 Window",
                                "fitness" to "🏃 Track",
                                "mindfulness" to "🌸 Lotus",
                                "study" to "📚 Desk",
                                "finance" to "💰 Wealth",
                                "nature" to "🌲 Peak",
                                "creativity" to "🎨 Art",
                                "rest" to "🌙 Night",
                                "nutrition" to "🍎 Health"
                            )
                            bgOptions.forEach { (id, label) ->
                                val isSel = editBackgroundImage == id
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = if (isSel) BrandOrange else MaterialTheme.colorScheme.surfaceVariant),
                                    modifier = Modifier
                                        .clickable { editBackgroundImage = id }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = label,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            color = if (isSel) Color.White else MaterialTheme.colorScheme.onBackground
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = editNotes,
                        onValueChange = { editNotes = it },
                        label = { Text("Notes") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (editMultipleTimes) BrandOrange.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { 
                                    editMultipleTimes = !editMultipleTimes
                                    if (editMultipleTimes) editTimeBound = false
                                },
                            border = BorderStroke(1.dp, if (editMultipleTimes) BrandOrange else Color.Transparent),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text("Multiple Times", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (editMultipleTimes) BrandOrange else MaterialTheme.colorScheme.onSurface)
                                Text("Per Day", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }

                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (editTimeBound) BrandOrange.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { 
                                    editTimeBound = !editTimeBound
                                    if (editTimeBound) editMultipleTimes = false
                                },
                            border = BorderStroke(1.dp, if (editTimeBound) BrandOrange else Color.Transparent),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text("Time Bound", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (editTimeBound) BrandOrange else MaterialTheme.colorScheme.onSurface)
                                Text("e.g. 30 mins", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    if (editMultipleTimes) {
                        OutlinedTextField(
                            value = editMultipleTimesTarget,
                            onValueChange = { editMultipleTimesTarget = it },
                            label = { Text("Daily Target Times") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (editTimeBound) {
                        OutlinedTextField(
                            value = editTimeBoundDuration,
                            onValueChange = { editTimeBoundDuration = it },
                            label = { Text("Duration (e.g. 30 mins)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    RecurrenceSelector(
                        repeatType = editRepeatType,
                        onRepeatTypeChange = { editRepeatType = it },
                        customRepeatValue = editCustomRepeatValue,
                        onCustomRepeatValueChange = { editCustomRepeatValue = it },
                        customRepeatUnit = editCustomRepeatUnit,
                        onCustomRepeatUnitChange = { editCustomRepeatUnit = it },
                        customRepeatDaysOfWeek = editCustomRepeatDaysOfWeek,
                        onCustomRepeatDaysOfWeekChange = { editCustomRepeatDaysOfWeek = it },
                        startDate = editHabitStartDate,
                        onStartDateChange = { editHabitStartDate = it },
                        endDate = editHabitEndDate,
                        onEndDateChange = { editHabitEndDate = it },
                        untilIStop = editHabitUntilIStop,
                        onUntilIStopChange = { editHabitUntilIStop = it },
                        themeColor = BrandOrange,
                        startDateError = null,
                        endDateError = null
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(
                            checked = editRemindMe,
                            onCheckedChange = { editRemindMe = it },
                            colors = CheckboxDefaults.colors(checkedColor = BrandOrange)
                        )
                        Text("Remind Me", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                    }

                    if (editRemindMe) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                DatePickerField(
                                    dateStr = editReminderDate,
                                    label = "Reminder Date",
                                    onDateSelected = { editReminderDate = it },
                                    modifier = Modifier.weight(1f),
                                    tintColor = BrandOrange
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "Reminder Times",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                editReminderTimes.forEach { time ->
                                    AssistChip(
                                        onClick = {},
                                        label = { Text(time, fontSize = 11.sp, maxLines = 1) },
                                        trailingIcon = {
                                            IconButton(
                                                onClick = {
                                                    editReminderTimes = editReminderTimes.toMutableList().apply { remove(time) }
                                                },
                                                modifier = Modifier.size(16.dp)
                                            ) {
                                                Icon(Icons.Default.Close, contentDescription = "Remove", modifier = Modifier.size(12.dp))
                                            }
                                        }
                                    )
                                }
                            }
                            
                            var tempTimeToAdd by remember { mutableStateOf("") }
                            TimePickerField(
                                timeStr = if (tempTimeToAdd.isBlank()) null else tempTimeToAdd,
                                label = "+ Add Reminder Time",
                                onTimeSelected = { newTime ->
                                    if (newTime.isNotBlank() && !editReminderTimes.contains(newTime)) {
                                        editReminderTimes = editReminderTimes.toMutableList().apply { add(newTime) }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                tintColor = BrandOrange
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (editName.isNotBlank()) {
                            val updatedHabit = habit.copy(
                                name = editName,
                                category = editCategory,
                                notes = TrackWiseUtils.preserveHabitSystemTags(habit.notes, editNotes),
                                isMultipleTimesPerDay = editMultipleTimes,
                                multipleTimesTarget = editMultipleTimesTarget.toIntOrNull() ?: 1,
                                isTimeBound = editTimeBound,
                                timeBoundDuration = if (editTimeBound) editTimeBoundDuration.ifBlank { null } else null,
                                repeatType = editRepeatType,
                                customRepeatValue = editCustomRepeatValue.toIntOrNull() ?: 1,
                                customRepeatUnit = editCustomRepeatUnit,
                                customRepeatDaysOfWeek = if (editCustomRepeatDaysOfWeek.isEmpty()) null else editCustomRepeatDaysOfWeek.joinToString(","),
                                startDate = editHabitStartDate,
                                endDate = if (editHabitUntilIStop) null else editHabitEndDate.ifBlank { null },
                                remindMe = editRemindMe && editReminderTimes.isNotEmpty(),
                                reminderDate = if (editRemindMe) editReminderDate else null,
                                reminderTime = if (editRemindMe && editReminderTimes.isNotEmpty()) editReminderTimes.joinToString(", ") else null,
                                dueTime = if (editDueTime.isBlank()) null else editDueTime,
                                backgroundImage = editBackgroundImage
                            )
                            viewModel.updateHabit(updatedHabit)
                            showEditDialog = false
                        }
                    }
                ) {
                    Text("Save Changes", color = BrandOrange, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                }
            }
        )
    }

    val isDark = MaterialTheme.colorScheme.onBackground.red > 0.5f
    val gradientBrush = when {
        isPausedToday && isDark -> Brush.linearGradient(colors = listOf(Color(0xFF1F2438), Color(0xFF141827)))
        isPausedToday -> Brush.linearGradient(colors = listOf(Color(0xFFF6F4FF), Color(0xFFF3F4F8)))
        isDark -> Brush.linearGradient(colors = listOf(Color(0xFF1E293B), Color(0xFF0F172A)))
        else -> Brush.linearGradient(colors = listOf(Color.White, Color(0xFFF8FAFC)))
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .background(gradientBrush, RoundedCornerShape(16.dp))
                .border(
                    width = if (isPausedToday || isPinned) 1.5.dp else 1.dp,
                    color = when {
                        isPausedToday -> BrandViolet.copy(alpha = 0.45f)
                        isPinned -> BrandAmber.copy(alpha = 0.85f)
                        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)
                    },
                    shape = RoundedCornerShape(16.dp)
                )
                .combinedClickable(
                    onClick = { onHabitClick(habit) },
                    onLongClick = { showLongPressMenu = true }
                )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isPausedToday) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(BrandViolet.copy(alpha = 0.14f))
                                        .clickable { showPauseDialog = true }
                                        .testTag("habit_paused_icon_${habit.id}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PauseCircle,
                                        contentDescription = "Habit paused",
                                        tint = BrandViolet,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            } else if (habit.isMultipleTimesPerDay) {
                                IconButton(
                                    onClick = {
                                        if (completedCountToday > 0) {
                                            xpAmount = com.example.utils.TrackWiseUtils.calculateDynamicHabitXp(habit, false, wishlistCount)
                                            xpTrigger++
                                            viewModel.decrementHabitToday(habit)
                                        }
                                    },
                                    enabled = completedCountToday > 0,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Remove,
                                        contentDescription = "Decrease",
                                        tint = if (completedCountToday > 0) BrandOrange else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.3f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clickable {
                                            if (completedCountToday < habit.multipleTimesTarget) {
                                                xpAmount = com.example.utils.TrackWiseUtils.calculateDynamicHabitXp(habit, true, wishlistCount)
                                                xpTrigger++
                                                viewModel.incrementHabitToday(habit)
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isCompletedToday) {
                                        Icon(Icons.Default.Check, contentDescription = "Done", tint = BrandOrange, modifier = Modifier.size(24.dp))
                                    } else {
                                        HabitIconView(icon = habit.icon, tint = BrandOrange, size = 24.dp)
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        if (completedCountToday < habit.multipleTimesTarget) {
                                            xpAmount = com.example.utils.TrackWiseUtils.calculateDynamicHabitXp(habit, true, wishlistCount)
                                            xpTrigger++
                                            viewModel.incrementHabitToday(habit)
                                        }
                                    },
                                    enabled = completedCountToday < habit.multipleTimesTarget,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Increase",
                                        tint = if (completedCountToday < habit.multipleTimesTarget) BrandOrange else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.3f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else {
                                com.example.utils.CompletionBurstWrapper(
                                    onClick = {
                                        val nextCompleted = !isCompletedToday
                                        xpAmount = com.example.utils.TrackWiseUtils.calculateDynamicHabitXp(habit, nextCompleted, wishlistCount)
                                        xpTrigger++
                                        viewModel.toggleHabitToday(habit)
                                    },
                                    dotColor = BrandOrange,
                                    dotCount = 6,
                                    initialRadiusDp = 14.dp,
                                    burstRadiusMaxDp = 30.dp
                                ) {
                                    Box(
                                        modifier = Modifier.size(32.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isCompletedToday) {
                                            Icon(Icons.Default.Check, contentDescription = "Done", tint = BrandOrange, modifier = Modifier.size(24.dp))
                                        } else {
                                            HabitIconView(icon = habit.icon, tint = BrandOrange, size = 24.dp)
                                        }
                                    }
                                }
                            }
                        }

                        com.example.utils.FloatingXpEffect(trigger = xpTrigger, xpAmount = xpAmount)
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (habit.isMultipleTimesPerDay) "${habit.name} ($completedCountToday/${habit.multipleTimesTarget})" else habit.name,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            textDecoration = if (isCompletedToday) TextDecoration.LineThrough else TextDecoration.None,
                            color = if (isCompletedToday) MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onBackground
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Text(
                                text = habit.category,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                            )
                            if (habit.isTimeBound && !habit.timeBoundDuration.isNullOrBlank()) {
                                Text(
                                    text = "• ⏰ ${habit.timeBoundDuration}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BrandOrange
                                )
                            }
                            if (habit.isMultipleTimesPerDay) {
                                Text(
                                    text = "• 🎯 Target: ${habit.multipleTimesTarget}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BrandOrange
                                )
                            }
                            if (habit.repeatType != "none") {
                                Text(
                                    text = "• 🔁",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BrandGreen
                                )
                            }
                        }
                    }

                    // Streaks & Quick Actions Menu
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (isPausedToday) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = "Streak protected",
                                tint = BrandViolet,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.LocalFireDepartment,
                            contentDescription = null,
                            tint = if (isPausedToday) BrandOrange.copy(alpha = 0.75f) else BrandOrange,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${habit.streak}d",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isPausedToday) BrandOrange.copy(alpha = 0.8f) else BrandOrange
                        )
                        IconButton(
                            onClick = { showLongPressMenu = true },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("habit_card_menu_${habit.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Habit options",
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Inline Paused Badge & One-Tap Resume Row
                if (pauseInfo != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(BrandViolet.copy(alpha = 0.10f))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { showPauseDialog = true }
                        ) {
                            Icon(
                                imageVector = Icons.Default.PauseCircleOutline,
                                contentDescription = null,
                                tint = BrandViolet,
                                modifier = Modifier.size(16.dp)
                            )
                            Column {
                                val badgeTitle = if (pauseInfo.isFutureStart) {
                                    "Pauses ${TrackWiseUtils.formatShortDisplayDate(pauseInfo.startDate)} • ${pauseInfo.totalDays}d"
                                } else {
                                    val daysLabel = if (pauseInfo.remainingDays == 1) "1 day left" else "${pauseInfo.remainingDays} days left"
                                    "Paused • $daysLabel"
                                }
                                Text(
                                    text = badgeTitle,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandViolet
                                )
                                Text(
                                    text = "Resumes ${TrackWiseUtils.formatShortDisplayDate(pauseInfo.resumeDate)} • Reminders muted",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                                )
                            }
                        }

                        FilledTonalButton(
                            onClick = {
                                viewModel.resumeHabit(habit)
                                android.widget.Toast.makeText(context, "Habit resumed!", android.widget.Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = BrandGreen.copy(alpha = 0.16f),
                                contentColor = BrandGreen
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 36.dp)
                                .testTag("resume_habit_button_${habit.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Resume habit",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Resume", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        if (isPinned) {
            Icon(
                imageVector = Icons.Default.PushPin,
                contentDescription = "Pinned",
                tint = BrandAmber,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 8.dp, end = 8.dp)
                    .rotate(-35f)
                    .size(13.dp)
            )
        }

        DropdownMenu(
            expanded = showLongPressMenu,
            onDismissRequest = { showLongPressMenu = false }
        ) {
            DropdownMenuItem(
                text = { Text("Edit Details") },
                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                onClick = {
                    showLongPressMenu = false
                    viewModel.setHabitToEdit(habit)
                }
            )
            DropdownMenuItem(
                text = { Text(if (pauseInfo != null) "Edit Pause" else "Pause Habit") },
                leadingIcon = { Icon(Icons.Default.PauseCircleOutline, contentDescription = null, tint = BrandViolet) },
                onClick = {
                    showLongPressMenu = false
                    showPauseDialog = true
                }
            )
            if (pauseInfo != null) {
                DropdownMenuItem(
                    text = { Text("Resume Habit", color = BrandGreen, fontWeight = FontWeight.SemiBold) },
                    leadingIcon = { Icon(Icons.Default.PlayArrow, contentDescription = null, tint = BrandGreen) },
                    onClick = {
                        showLongPressMenu = false
                        viewModel.resumeHabit(habit)
                        android.widget.Toast.makeText(context, "Habit resumed!", android.widget.Toast.LENGTH_SHORT).show()
                    }
                )
            }
            DropdownMenuItem(
                text = { Text(if (isPinned) "Unpin from Top" else "Pin to Top") },
                leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null, tint = BrandAmber) },
                onClick = {
                    viewModel.togglePinHabit(habit.id)
                    val newNotes = if (habit.notes.contains("[PINNED]")) {
                        habit.notes.replace(Regex("\\[PINNED.*?\\]"), "").trim()
                    } else {
                        (habit.notes + " [PINNED:${System.currentTimeMillis()}]").trim()
                    }
                    viewModel.updateHabit(habit.copy(notes = newNotes))
                    showLongPressMenu = false
                }
            )
            DropdownMenuItem(
                text = { Text("Delete Habit", color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                onClick = {
                    showLongPressMenu = false
                    showDeleteConfirm = true
                }
            )
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun SwipeableHabitCard(
    habit: com.example.data.HabitEntity,
    onToggleCompleted: (Boolean) -> Unit,
    onDismissForToday: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val dismissState = androidx.compose.material3.rememberSwipeToDismissBoxState(
        positionalThreshold = { distance -> distance * 0.7f },
        confirmValueChange = { value ->
            when (value) {
                androidx.compose.material3.SwipeToDismissBoxValue.StartToEnd -> {
                    onToggleCompleted(true)
                    false
                }
                androidx.compose.material3.SwipeToDismissBoxValue.EndToStart -> {
                    if (onDismissForToday != null) {
                        onDismissForToday()
                    } else {
                        onToggleCompleted(false)
                    }
                    false
                }
                androidx.compose.material3.SwipeToDismissBoxValue.Settled -> false
            }
        }
    )

    androidx.compose.material3.SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            val direction = dismissState.dismissDirection
            val color = when (direction) {
                androidx.compose.material3.SwipeToDismissBoxValue.StartToEnd -> BrandGreen
                androidx.compose.material3.SwipeToDismissBoxValue.EndToStart -> BrandRose
                else -> androidx.compose.ui.graphics.Color.Transparent
            }
            val icon = when (direction) {
                androidx.compose.material3.SwipeToDismissBoxValue.StartToEnd -> Icons.Default.CheckCircle
                androidx.compose.material3.SwipeToDismissBoxValue.EndToStart -> Icons.Default.VisibilityOff
                else -> Icons.Default.Block
            }
            val text = when (direction) {
                androidx.compose.material3.SwipeToDismissBoxValue.StartToEnd -> "✨ Done for Today!"
                androidx.compose.material3.SwipeToDismissBoxValue.EndToStart -> "👋 Dismissed for Today"
                else -> ""
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(color)
                    .padding(horizontal = 20.dp),
                contentAlignment = if (direction == androidx.compose.material3.SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (direction == androidx.compose.material3.SwipeToDismissBoxValue.StartToEnd) {
                        Icon(imageVector = icon, contentDescription = null, tint = androidx.compose.ui.graphics.Color.White)
                        Text(text = text, color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    } else if (direction == androidx.compose.material3.SwipeToDismissBoxValue.EndToStart) {
                        Text(text = text, color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Icon(imageVector = icon, contentDescription = null, tint = androidx.compose.ui.graphics.Color.White)
                    }
                }
            }
        }
    ) {
        content()
    }
}

// ==================== 3. WISHLIST SECTION ====================
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WishlistSection(viewModel: TrackWiseViewModel) {
    val focusManager = LocalFocusManager.current
    val items by viewModel.allWishlist.collectAsState()
    val pinnedWishlistIds by viewModel.pinnedWishlistIds.collectAsState()
    var showForm by remember { mutableStateOf(false) }
    var editingWishItem by remember { mutableStateOf<com.example.data.WishItemEntity?>(null) }

    var showLongPressMenuForWish by remember { mutableStateOf<com.example.data.WishItemEntity?>(null) }
    var showDeleteConfirmForWish by remember { mutableStateOf<com.example.data.WishItemEntity?>(null) }

    if (showDeleteConfirmForWish != null) {
        val wish = showDeleteConfirmForWish!!
        AlertDialog(
            onDismissRequest = { showDeleteConfirmForWish = null },
            title = { Text("Delete Wishlist Item?") },
            text = { Text("Are you sure you want to delete '${wish.title}' from your wishlist?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteWishItem(wish.id)
                        showDeleteConfirmForWish = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmForWish = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    var title by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var link by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf("medium") }
    var remindMe by remember { mutableStateOf(false) }
    var reminderDate by remember { mutableStateOf(TrackWiseUtils.getTodayString()) }
    var reminderTime by remember { mutableStateOf("08:00") }

    var showErrors by remember { mutableStateOf(false) }
    val titleError = if (title.isBlank()) "Item Title is required" else null
    val priceError = if (price.isNotBlank() && (price.toDoubleOrNull() ?: -1.0) < 0.0) "Enter a valid positive price" else null
    val linkError = if (link.isNotBlank() && !link.startsWith("http://") && !link.startsWith("https://")) "Must start with http:// or https://" else null

    if (editingWishItem != null) {
        val wish = editingWishItem!!
        var editTitle by remember(wish) { mutableStateOf(wish.title) }
        var editPrice by remember(wish) { mutableStateOf(wish.price.toString()) }
        var editLink by remember(wish) { mutableStateOf(wish.link ?: "") }
        var editPriority by remember(wish) { mutableStateOf(wish.priority) }
        var editRemindMe by remember(wish) { mutableStateOf(wish.remindMe) }
        var editReminderDate by remember(wish) { mutableStateOf(wish.reminderDate ?: TrackWiseUtils.getTodayString()) }
        var editReminderTime by remember(wish) { mutableStateOf(wish.reminderTime ?: "08:00") }

        val scrollState = rememberScrollState()
        LaunchedEffect(scrollState.isScrollInProgress) {
            if (scrollState.isScrollInProgress) {
                focusManager.clearFocus()
            }
        }

        AlertDialog(
            onDismissRequest = { editingWishItem = null },
            title = { Text("Edit Wishlist Item 🎁", fontWeight = FontWeight.Bold, color = BrandPink) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .verticalScroll(scrollState)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            focusManager.clearFocus()
                        }
                ) {
                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        label = { Text("Title *") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editPrice,
                        onValueChange = { editPrice = it },
                        label = { Text("Price (INR)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editLink,
                        onValueChange = { editLink = it },
                        label = { Text("Link") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Priority Level", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("low", "medium", "high").forEach { p ->
                                val selected = editPriority == p
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) BrandPink else MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable { editPriority = p }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = p.replaceFirstChar { it.uppercase() },
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(
                            checked = editRemindMe,
                            onCheckedChange = { editRemindMe = it },
                            colors = CheckboxDefaults.colors(checkedColor = BrandPink)
                        )
                        Text("Remind Me", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                    }

                    if (editRemindMe) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            DatePickerField(
                                dateStr = editReminderDate,
                                label = "Reminder Date",
                                onDateSelected = { editReminderDate = it },
                                modifier = Modifier.weight(1f),
                                tintColor = BrandPink
                            )
                            TimePickerField(
                                timeStr = editReminderTime,
                                label = "Reminder Time",
                                onTimeSelected = { editReminderTime = it },
                                modifier = Modifier.weight(1f),
                                tintColor = BrandPink
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (editTitle.isNotBlank()) {
                            val updatedItem = wish.copy(
                                title = editTitle,
                                price = editPrice.toDoubleOrNull() ?: 0.0,
                                link = editLink.ifBlank { null },
                                priority = editPriority,
                                remindMe = editRemindMe,
                                reminderDate = if (editRemindMe) editReminderDate else null,
                                reminderTime = if (editRemindMe) editReminderTime else null
                            )
                            viewModel.updateWishItem(updatedItem)
                            editingWishItem = null
                        }
                    }
                ) {
                    Text("Save Changes", color = BrandPink, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingWishItem = null }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                }
            }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Toggle add wishlist item form
        Button(
            onClick = { 
                showForm = !showForm
                if (showForm) showErrors = false
            },
            colors = ButtonDefaults.buttonColors(containerColor = BrandPink),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(if (showForm) Icons.Default.Close else Icons.Default.Add, contentDescription = null, tint = Color.White)
            Text(if (showForm) "Close Form" else "Add New Item", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp))
        }

        if (showForm) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("ADD WISHLIST ASPIRATION", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BrandPink)

                    CompactTextField(
                        value = title,
                        onValueChange = { 
                            title = it 
                            if (it.isNotBlank()) showErrors = false
                        },
                        label = "Item Title *",
                        placeholder = "e.g. Mechanical Keyboard",
                        isError = showErrors && titleError != null,
                        errorText = titleError,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CompactTextField(
                            value = price,
                            onValueChange = { 
                                price = it 
                                showErrors = false
                            },
                            label = "Price (₹)",
                            placeholder = "e.g. 1500",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = showErrors && priceError != null,
                            errorText = priceError,
                            modifier = Modifier.weight(1f)
                        )

                        CompactTextField(
                            value = link,
                            onValueChange = { 
                                link = it 
                                showErrors = false
                            },
                            label = "Product URL Link",
                            placeholder = "https://...",
                            isError = showErrors && linkError != null,
                            errorText = linkError,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Priority Selection
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("low", "medium", "high").forEach { prio ->
                            val selected = priority == prio
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) BrandPink else MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable { priority = prio }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = prio.replaceFirstChar { it.uppercase() },
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(
                            checked = remindMe,
                            onCheckedChange = { remindMe = it },
                            colors = CheckboxDefaults.colors(checkedColor = BrandPink)
                        )
                        Text("Remind Me", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                    }

                    if (remindMe) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            DatePickerField(
                                dateStr = reminderDate,
                                label = "Reminder Date",
                                onDateSelected = { reminderDate = it },
                                modifier = Modifier.weight(1f),
                                tintColor = BrandPink
                            )
                            TimePickerField(
                                timeStr = reminderTime,
                                label = "Reminder Time",
                                onTimeSelected = { reminderTime = it },
                                modifier = Modifier.weight(1f),
                                tintColor = BrandPink
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (titleError == null && priceError == null && linkError == null) {
                                viewModel.addWishItem(
                                    title = title,
                                    price = price.toDoubleOrNull() ?: 0.0,
                                    link = if (link.isBlank()) null else link,
                                    priority = priority,
                                    remindMe = remindMe,
                                    reminderDate = if (remindMe) reminderDate else null,
                                    reminderTime = if (remindMe) reminderTime else null
                                )
                                title = ""
                                price = ""
                                link = ""
                                remindMe = false
                                reminderDate = TrackWiseUtils.getTodayString()
                                reminderTime = "08:00"
                                showForm = false
                                showErrors = false
                            } else {
                                showErrors = true
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BrandPink),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Add to Wishlist", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (items.isEmpty()) {
            Column(
                modifier = Modifier.padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "No wishlist items added yet. Record your dream items!",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )
                Button(
                    onClick = { showForm = true },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandPink),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Wishlist Item", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        } else {
            val sortedItems = remember(items, pinnedWishlistIds) {
                items.sortedWith(
                    compareBy<WishItemEntity> { !pinnedWishlistIds.contains(it.id) }
                        .thenBy { if (pinnedWishlistIds.contains(it.id)) pinnedWishlistIds.indexOf(it.id) else Int.MAX_VALUE }
                )
            }
            sortedItems.forEachIndexed { index, item ->
                val isPinned = pinnedWishlistIds.contains(item.id)
                Box(modifier = Modifier.fillMaxWidth()) {
                    StaggeredItem(index = index) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = if (isPinned) 1.5.dp else 1.dp,
                                color = if (isPinned) BrandAmber.copy(alpha = 0.85f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .combinedClickable(
                                onClick = { editingWishItem = item },
                                onLongClick = { showLongPressMenuForWish = item }
                            )
                    ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .border(
                                        2.dp,
                                        if (item.purchased) BrandGreen else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
                                        CircleShape
                                    )
                                    .background(
                                        if (item.purchased) BrandGreen.copy(alpha = 0.2f) else Color.Transparent,
                                        CircleShape
                                    )
                                    .clickable { viewModel.toggleWishPurchased(item) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (item.purchased) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = BrandGreen, modifier = Modifier.size(16.dp))
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = item.title,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    textDecoration = if (item.purchased) TextDecoration.LineThrough else TextDecoration.None,
                                    color = if (item.purchased) MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "₹${item.price} · ${item.priority.uppercase()} Priority",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                                )
                            }
                        }

                        if (isPinned) {
                            Icon(
                                imageVector = Icons.Default.PushPin,
                                contentDescription = "Pinned",
                                tint = BrandAmber,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 8.dp, end = 8.dp)
                                    .rotate(-35f)
                                    .size(13.dp)
                            )
                        }
                    }
                    }
                }

            DropdownMenu(
                expanded = showLongPressMenuForWish?.id == item.id,
                onDismissRequest = { showLongPressMenuForWish = null }
            ) {
                DropdownMenuItem(
                    text = { Text("Edit Details") },
                    onClick = {
                        showLongPressMenuForWish = null
                        editingWishItem = item
                    },
                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) }
                )
                DropdownMenuItem(
                    text = { Text(if (isPinned) "Unpin from Top" else "Pin to Top") },
                    onClick = {
                        viewModel.togglePinWishlist(item.id)
                        showLongPressMenuForWish = null
                    },
                    leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null) }
                )
                DropdownMenuItem(
                    text = { Text("Delete Wishlist Item", color = MaterialTheme.colorScheme.error) },
                    onClick = {
                        showDeleteConfirmForWish = item
                        showLongPressMenuForWish = null
                    },
                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) }
                )
            }
        }
    }
        }
    }
}

// ==================== 4. BIRTHDAYS SECTION ====================
private fun daysUntilBirthday(storedDate: String): Int {
    val parts = storedDate.split("-")
    val (month, day) = if (parts.size == 3) {
        Pair(parts[1].toIntOrNull() ?: 1, parts[2].toIntOrNull() ?: 1)
    } else if (parts.size == 2) {
        Pair(parts[0].toIntOrNull() ?: 1, parts[1].toIntOrNull() ?: 1)
    } else {
        return 999
    }

    val today = Calendar.getInstance()
    today.set(Calendar.HOUR_OF_DAY, 0)
    today.set(Calendar.MINUTE, 0)
    today.set(Calendar.SECOND, 0)
    today.set(Calendar.MILLISECOND, 0)

    val bdayThisYear = Calendar.getInstance()
    bdayThisYear.set(Calendar.YEAR, today.get(Calendar.YEAR))
    bdayThisYear.set(Calendar.MONTH, month - 1)
    bdayThisYear.set(Calendar.DAY_OF_MONTH, day)
    bdayThisYear.set(Calendar.HOUR_OF_DAY, 0)
    bdayThisYear.set(Calendar.MINUTE, 0)
    bdayThisYear.set(Calendar.SECOND, 0)
    bdayThisYear.set(Calendar.MILLISECOND, 0)

    if (bdayThisYear.timeInMillis == today.timeInMillis) {
        return 0
    }

    if (bdayThisYear.before(today)) {
        val bdayNextYear = Calendar.getInstance()
        bdayNextYear.set(Calendar.YEAR, today.get(Calendar.YEAR) + 1)
        bdayNextYear.set(Calendar.MONTH, month - 1)
        bdayNextYear.set(Calendar.DAY_OF_MONTH, day)
        bdayNextYear.set(Calendar.HOUR_OF_DAY, 0)
        bdayNextYear.set(Calendar.MINUTE, 0)
        bdayNextYear.set(Calendar.SECOND, 0)
        bdayNextYear.set(Calendar.MILLISECOND, 0)
        
        val diffMs = bdayNextYear.timeInMillis - today.timeInMillis
        return (diffMs / (1000 * 60 * 60 * 24)).toInt()
    } else {
        val diffMs = bdayThisYear.timeInMillis - today.timeInMillis
        return (diffMs / (1000 * 60 * 60 * 24)).toInt()
    }
}

private fun calculateAge(birthDateStr: String, isUrdu: Boolean = false): Int? {
    val parts = birthDateStr.split("-")
    if (parts.size != 3) return null
    val birthYear = parts[0].toIntOrNull() ?: return null
    if (isUrdu) {
        val currentHijri = com.example.utils.TrackWiseUtils.getHijriInfo(
            java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        )
        val age = currentHijri.year - birthYear
        return if (age >= 0) age else 0
    }
    val birthMonth = parts[1].toIntOrNull() ?: return null
    val birthDay = parts[2].toIntOrNull() ?: return null

    val today = Calendar.getInstance()
    val currentYear = today.get(Calendar.YEAR)
    val currentMonth = today.get(Calendar.MONTH) + 1
    val currentDay = today.get(Calendar.DAY_OF_MONTH)

    var age = currentYear - birthYear
    if (currentMonth < birthMonth || (currentMonth == birthMonth && currentDay < birthDay)) {
        age--
    }
    return if (age >= 0) age else 0
}

private fun formatBirthdayDate(storedDate: String, isUrdu: Boolean = false): String {
    if (isUrdu) {
        return com.example.utils.TrackWiseUtils.formatUrduDateString(storedDate, storedDate.split("-").size == 2)
    }
    val parts = storedDate.split("-")
    if (parts.size == 3) {
        val year = parts[0]
        val month = parts[1].toIntOrNull() ?: 1
        val day = parts[2].toIntOrNull() ?: 1
        val monthName = getShortMonthName(month)
        return "$day $monthName $year"
    } else if (parts.size == 2) {
        val month = parts[0].toIntOrNull() ?: 1
        val day = parts[1].toIntOrNull() ?: 1
        val monthName = getShortMonthName(month)
        return "$day $monthName"
    }
    return storedDate
}

private fun getShortMonthName(month: Int): String {
    return when (month) {
        1 -> "Jan"
        2 -> "Feb"
        3 -> "Mar"
        4 -> "Apr"
        5 -> "May"
        6 -> "Jun"
        7 -> "Jul"
        8 -> "Aug"
        9 -> "Sep"
        10 -> "Oct"
        11 -> "Nov"
        12 -> "Dec"
        else -> ""
    }
}

private fun parseInputDate(input: String, hasYear: Boolean): String? {
    val cleaned = input.trim().replace('/', '-').replace('.', '-')
    val parts = cleaned.split("-")
    if (hasYear) {
        if (parts.size == 3) {
            val day = parts[0].toIntOrNull() ?: return null
            val month = parts[1].toIntOrNull() ?: return null
            val year = parts[2].toIntOrNull() ?: return null
            if (day in 1..31 && month in 1..12 && year > 1900 && year < 2100) {
                val formattedDay = day.toString().padStart(2, '0')
                val formattedMonth = month.toString().padStart(2, '0')
                return "$year-$formattedMonth-$formattedDay"
            }
        }
    } else {
        if (parts.size == 2) {
            val day = parts[0].toIntOrNull() ?: return null
            val month = parts[1].toIntOrNull() ?: return null
            if (day in 1..31 && month in 1..12) {
                val formattedDay = day.toString().padStart(2, '0')
                val formattedMonth = month.toString().padStart(2, '0')
                return "$formattedMonth-$formattedDay"
            }
        }
    }
    return null
}

private fun parseFontStyle(fontName: String?): androidx.compose.ui.text.font.FontFamily {
    return when (fontName) {
        "Sans Serif" -> androidx.compose.ui.text.font.FontFamily.SansSerif
        "Serif" -> androidx.compose.ui.text.font.FontFamily.Serif
        "Monospace" -> androidx.compose.ui.text.font.FontFamily.Monospace
        "Cursive" -> androidx.compose.ui.text.font.FontFamily.Cursive
        else -> androidx.compose.ui.text.font.FontFamily.Default
    }
}

private fun calculateOccasionDays(bday: com.example.data.BirthdayEntity): Int {
    return com.example.utils.TrackWiseUtils.getDaysUntil(bday)
}

@Composable
private fun DialogTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = BrandCyan,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
                Text(
                    text = value,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private fun getDynamicRepeatLabel(choice: String, dateStr: String?): String {
    val cleanChoice = when {
        choice.startsWith("Weekly") -> "Weekly"
        choice.startsWith("Monthly") -> "Monthly"
        choice.startsWith("Yearly") -> "Yearly"
        else -> choice
    }
    val cal = Calendar.getInstance()
    if (!dateStr.isNullOrBlank()) {
        val parts = dateStr.split("-")
        try {
            if (parts.size == 3) {
                val y = parts[0].toInt()
                val m = parts[1].toInt() - 1
                val d = parts[2].toInt()
                cal.set(y, m, d)
            } else if (parts.size == 2) {
                val m = parts[0].toInt() - 1
                val d = parts[1].toInt()
                cal.set(Calendar.getInstance().get(Calendar.YEAR), m, d)
            }
        } catch (e: Exception) {
            // use current system date
        }
    }

    return when (cleanChoice) {
        "Weekly" -> {
            val dayOfWeek = SimpleDateFormat("EEE", Locale.US).format(cal.time)
            "Weekly($dayOfWeek)"
        }
        "Monthly" -> {
            val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
            "Monthly(The $dayOfMonth day)"
        }
        "Yearly" -> {
            val monthAndDay = SimpleDateFormat("MMM dd", Locale.US).format(cal.time)
            "Yearly (on $monthAndDay)"
        }
        else -> cleanChoice
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BirthdaySection(viewModel: TrackWiseViewModel) {
    val focusManager = LocalFocusManager.current
    val birthdays by viewModel.allBirthdays.collectAsState()
    val context = LocalContext.current

    var showAddOccasionDialog by remember { mutableStateOf(false) }
    var addOccasionType by remember { mutableStateOf("Birthday") }
    var editingBirthday by remember { mutableStateOf<com.example.data.BirthdayEntity?>(null) }
    var detailedBirthday by remember { mutableStateOf<com.example.data.BirthdayEntity?>(null) }
    var showLongPressMenuForBday by remember { mutableStateOf<com.example.data.BirthdayEntity?>(null) }
    var showDeleteConfirmForBday by remember { mutableStateOf<com.example.data.BirthdayEntity?>(null) }
    var showGlobalFontDialog by remember { mutableStateOf(false) }
    var globalFontStyle by remember { mutableStateOf("Default") }

    if (showDeleteConfirmForBday != null) {
        val bday = showDeleteConfirmForBday!!
        AlertDialog(
            onDismissRequest = { showDeleteConfirmForBday = null },
            title = { Text("Delete Occasion?") },
            text = { Text("Are you sure you want to delete '${bday.name}'?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteBirthday(bday.id)
                        if (detailedBirthday?.id == bday.id) {
                            detailedBirthday = null
                        }
                        showDeleteConfirmForBday = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmForBday = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    val triggeredCategory by viewModel.triggerAddOccasion.collectAsState()
    LaunchedEffect(triggeredCategory) {
        triggeredCategory?.let { category ->
            addOccasionType = category
            showAddOccasionDialog = true
            viewModel.clearTriggerAddOccasion()
        }
    }

    val allPresets = remember {
        com.example.ui.theme.BackgroundPresets.textures +
        com.example.ui.theme.BackgroundPresets.abstractImages +
        com.example.ui.theme.BackgroundPresets.cityscapes +
        com.example.ui.theme.BackgroundPresets.landscapes
    }

    if (showAddOccasionDialog || editingBirthday != null) {
        ModernAddOccasionDialog(
            onDismissRequest = {
                showAddOccasionDialog = false
                editingBirthday = null
            },
            onSaveOccasion = { entity ->
                if (editingBirthday != null) {
                    viewModel.updateBirthday(entity)
                } else {
                    viewModel.addBirthday(
                        name = entity.name,
                        date = entity.date,
                        giftIdea = entity.giftIdea,
                        category = entity.category,
                        remindMe = entity.remindMe,
                        reminderDate = entity.reminderDate,
                        reminderTime = entity.reminderTime ?: "09:00",
                        customBgImage = entity.customBgImage,
                        customTextColor = entity.customTextColor,
                        customFontStyle = entity.customFontStyle,
                        reminderOptions = entity.reminderOptions,
                        repeatPattern = entity.repeatPattern,
                        countingMode = entity.countingMode
                    )
                }
                showAddOccasionDialog = false
                editingBirthday = null
            },
            initialCategory = addOccasionType,
            editingBirthday = editingBirthday
        )
    }

    if (false) {
        val bday = editingBirthday
        val isEdit = bday != null

        var nameText by remember(showAddOccasionDialog, bday) {
            mutableStateOf(bday?.name ?: "")
        }
        var dateText by remember(showAddOccasionDialog, bday) {
            mutableStateOf(bday?.date)
        }
        var isYearSelected by remember(showAddOccasionDialog, bday) {
            mutableStateOf(bday?.date?.split("-")?.size == 3)
        }
        var categoryType by remember(showAddOccasionDialog, bday) {
            mutableStateOf(bday?.category?.split("|")?.getOrNull(0) ?: addOccasionType)
        }
        var categoryRelation by remember(showAddOccasionDialog, bday) {
            mutableStateOf(bday?.category?.split("|")?.getOrNull(1) ?: "Others")
        }
        var selectedReminders by remember(showAddOccasionDialog, bday) {
            mutableStateOf(
                bday?.reminderOptions?.split(",")?.toSet()
                    ?: if (bday?.remindMe == true) setOf("On the day (9AM)") else setOf("None")
            )
        }
        var customReminderDateText by remember(showAddOccasionDialog, bday) {
            mutableStateOf(bday?.reminderDate)
        }
        var repeatOption by remember(showAddOccasionDialog, bday) {
            mutableStateOf(bday?.repeatPattern ?: "None")
        }

        // Dynamically update repeat option when dateText changes
        LaunchedEffect(dateText) {
            if (!dateText.isNullOrBlank()) {
                if (repeatOption.startsWith("Weekly")) {
                    repeatOption = getDynamicRepeatLabel("Weekly", dateText)
                } else if (repeatOption.startsWith("Monthly")) {
                    repeatOption = getDynamicRepeatLabel("Monthly", dateText)
                } else if (repeatOption.startsWith("Yearly")) {
                    repeatOption = getDynamicRepeatLabel("Yearly", dateText)
                }
            }
        }

        var countingMode by remember(showAddOccasionDialog, bday) {
            mutableStateOf(bday?.countingMode ?: "Count Down")
        }
        var customBgImage by remember(showAddOccasionDialog, bday) {
            mutableStateOf(bday?.customBgImage)
        }
        var customFontStyle by remember(showAddOccasionDialog, bday) {
            mutableStateOf(bday?.customFontStyle ?: "Default")
        }
        var noteText by remember(showAddOccasionDialog, bday) {
            mutableStateOf(bday?.giftIdea ?: "")
        }
        var showDialogErrors by remember { mutableStateOf(false) }

        // --- Popups/Dialogs inside showAddOccasionDialog ---

        // 1. Reminder intervals multi-select popup
        var showRemindersPopup by remember { mutableStateOf(false) }
        if (showRemindersPopup) {
            val reminderChoices = listOf(
                "None",
                "On the day (9AM)",
                "1 day early (9AM)",
                "2 days early (9AM)",
                "3 days early (9AM)",
                "1 week early",
                "Custom"
            )
            AlertDialog(
                onDismissRequest = { showRemindersPopup = false },
                title = { Text("Select Reminder Intervals", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        reminderChoices.forEach { choice ->
                            val isChecked = if (choice == "Custom") {
                                selectedReminders.any { it.startsWith("Custom") }
                            } else {
                                selectedReminders.contains(choice)
                            }
                            val isDarkTheme = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
                            val themeId = if (isDarkTheme) android.R.style.Theme_DeviceDefault_Dialog_Alert else android.R.style.Theme_DeviceDefault_Light_Dialog_Alert

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val newSet = selectedReminders.toMutableSet()
                                        if (choice == "None") {
                                            newSet.clear()
                                            newSet.add("None")
                                            customReminderDateText = null
                                        } else {
                                            newSet.remove("None")
                                            if (isChecked) {
                                                if (choice == "Custom") {
                                                    val customItem = newSet.find { it.startsWith("Custom") }
                                                    if (customItem != null) newSet.remove(customItem)
                                                    customReminderDateText = null
                                                } else {
                                                    newSet.remove(choice)
                                                }
                                            } else {
                                                if (choice == "Custom") {
                                                    val calendar = Calendar.getInstance()
                                                    val datePickerDialog = android.app.DatePickerDialog(
                                                        context,
                                                        themeId,
                                                        { _, year, month, dayOfMonth ->
                                                            val monthStr = String.format("%02d", month + 1)
                                                            val dayStr = String.format("%02d", dayOfMonth)
                                                            val pickedDate = "$year-$monthStr-$dayStr"
                                                            customReminderDateText = pickedDate
                                                            val oldCustom = newSet.find { it.startsWith("Custom") }
                                                            if (oldCustom != null) newSet.remove(oldCustom)
                                                            newSet.add("Custom ($pickedDate)")
                                                            selectedReminders = newSet
                                                        },
                                                        calendar.get(Calendar.YEAR),
                                                        calendar.get(Calendar.MONTH),
                                                        calendar.get(Calendar.DAY_OF_MONTH)
                                                    )
                                                    datePickerDialog.show()
                                                } else {
                                                    newSet.add(choice)
                                                }
                                            }
                                            if (newSet.isEmpty()) {
                                                newSet.add("None")
                                            }
                                        }
                                        selectedReminders = newSet
                                    }
                                    .padding(vertical = 4.dp)
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        val newSet = selectedReminders.toMutableSet()
                                        if (choice == "None") {
                                            newSet.clear()
                                            newSet.add("None")
                                            customReminderDateText = null
                                        } else {
                                            newSet.remove("None")
                                            if (checked == true) {
                                                if (choice == "Custom") {
                                                    val calendar = Calendar.getInstance()
                                                    val datePickerDialog = android.app.DatePickerDialog(
                                                        context,
                                                        themeId,
                                                        { _, year, month, dayOfMonth ->
                                                            val monthStr = String.format("%02d", month + 1)
                                                            val dayStr = String.format("%02d", dayOfMonth)
                                                            val pickedDate = "$year-$monthStr-$dayStr"
                                                            customReminderDateText = pickedDate
                                                            val oldCustom = newSet.find { it.startsWith("Custom") }
                                                            if (oldCustom != null) newSet.remove(oldCustom)
                                                            newSet.add("Custom ($pickedDate)")
                                                            selectedReminders = newSet
                                                        },
                                                        calendar.get(Calendar.YEAR),
                                                        calendar.get(Calendar.MONTH),
                                                        calendar.get(Calendar.DAY_OF_MONTH)
                                                    )
                                                    datePickerDialog.show()
                                                } else {
                                                    newSet.add(choice)
                                                }
                                            } else {
                                                if (choice == "Custom") {
                                                    val customItem = newSet.find { it.startsWith("Custom") }
                                                    if (customItem != null) newSet.remove(customItem)
                                                    customReminderDateText = null
                                                } else {
                                                    newSet.remove(choice)
                                                }
                                            }
                                            if (newSet.isEmpty()) {
                                                newSet.add("None")
                                            }
                                        }
                                        selectedReminders = newSet
                                    }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                val labelText = if (choice == "Custom" && customReminderDateText != null) {
                                    "$customReminderDateText"
                                } else {
                                    choice
                                }
                                Text(labelText, fontSize = 14.sp)
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = { showRemindersPopup = false }, colors = ButtonDefaults.buttonColors(containerColor = BrandCyan)) {
                        Text("OK", color = Color.White)
                    }
                }
            )
        }

        // 2. Repeat Setting popup
        var showRepeatPopup by remember { mutableStateOf(false) }
        if (showRepeatPopup) {
            val repeatChoices = listOf(
                "None",
                "Daily",
                "Weekly",
                "Monthly",
                "Yearly",
                "Custom"
            )
            AlertDialog(
                onDismissRequest = { showRepeatPopup = false },
                title = { Text("Select Repeat Pattern", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeatChoices.forEach { choice ->
                            val dynamicLabel = getDynamicRepeatLabel(choice, dateText)
                            val isSelected = repeatOption == dynamicLabel || (choice == "None" && repeatOption == "None") || (choice == "Daily" && repeatOption == "Daily") || (choice == "Custom" && repeatOption == "Custom")
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        repeatOption = dynamicLabel
                                        showRepeatPopup = false
                                    }
                                    .padding(vertical = 4.dp)
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = {
                                        repeatOption = dynamicLabel
                                        showRepeatPopup = false
                                    }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(dynamicLabel, fontSize = 14.sp)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showRepeatPopup = false }) {
                        Text("Cancel")
                    }
                }
            )
        }

        // 3. Occasion Type popup
        var showTypePopup by remember { mutableStateOf(false) }
        if (showTypePopup) {
            val typeChoices = listOf("Birthday", "Marriage Anniversary", "Death Anniversary", "Countdown", "Holiday")
            AlertDialog(
                onDismissRequest = { showTypePopup = false },
                title = { Text("Select Occasion Type", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        typeChoices.forEach { choice ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        categoryType = choice
                                        showTypePopup = false
                                    }
                                    .padding(vertical = 4.dp)
                            ) {
                                RadioButton(
                                    selected = categoryType == choice,
                                    onClick = {
                                        categoryType = choice
                                        showTypePopup = false
                                    }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(choice, fontSize = 14.sp)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showTypePopup = false }) {
                        Text("Cancel")
                    }
                }
            )
        }

        // 4. Counting Mode popup
        var showCountingModePopup by remember { mutableStateOf(false) }
        if (showCountingModePopup) {
            AlertDialog(
                onDismissRequest = { showCountingModePopup = false },
                title = { Text("Select Counting Mode", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Choose to count down to the event, or count up since the event occurred:")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            Button(
                                onClick = {
                                    countingMode = "Count Down"
                                    showCountingModePopup = false
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (countingMode == "Count Down") BrandCyan else MaterialTheme.colorScheme.surfaceVariant
                                )
                            ) {
                                Text("Count Down", color = if (countingMode == "Count Down") Color.White else MaterialTheme.colorScheme.onSurface)
                            }
                            Button(
                                onClick = {
                                    countingMode = "Count Up"
                                    showCountingModePopup = false
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (countingMode == "Count Up") BrandCyan else MaterialTheme.colorScheme.surfaceVariant
                                )
                            ) {
                                Text("Count Up", color = if (countingMode == "Count Up") Color.White else MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showCountingModePopup = false }) {
                        Text("Close")
                    }
                }
            )
        }

        // 5. Background Image preset grid popup & local image launcher
        var showBgImagePopup by remember { mutableStateOf(false) }
        val localImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                customBgImage = uri.toString()
                showBgImagePopup = false
            }
        }

        if (showBgImagePopup) {
            AlertDialog(
                onDismissRequest = { showBgImagePopup = false },
                title = { Text("Select Background Image", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text("Choose a preset or upload your local image to fit full screen:", fontSize = 13.sp)

                        OutlinedButton(
                            onClick = { localImagePicker.launch("image/*") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Upload Image", fontWeight = FontWeight.Bold)
                        }

                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                        ) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(75.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .border(
                                            width = if (customBgImage.isNullOrEmpty()) 2.dp else 1.dp,
                                            color = if (customBgImage.isNullOrEmpty()) BrandCyan else Color.Transparent,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable {
                                            customBgImage = null
                                            showBgImagePopup = false
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("None", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            items(allPresets) { imageUrl ->
                                val isSelected = customBgImage == imageUrl
                                val optimizedThumb = com.example.ui.theme.BackgroundPresets.getOptimizedUnsplashUrl(imageUrl, isThumb = true)
                                AsyncImage(
                                    model = optimizedThumb,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(75.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(
                                            width = if (isSelected) 3.dp else 0.dp,
                                            color = if (isSelected) BrandCyan else Color.Transparent,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable {
                                            customBgImage = imageUrl
                                            showBgImagePopup = false
                                        }
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = { showBgImagePopup = false }, colors = ButtonDefaults.buttonColors(containerColor = BrandCyan)) {
                        Text("Done", color = Color.White)
                    }
                }
            )
        }

        // 6. Font Style popup
        var showFontStylePopup by remember { mutableStateOf(false) }
        if (showFontStylePopup) {
            val fontChoices = listOf("Default", "Sans Serif", "Serif", "Monospace", "Cursive")
            AlertDialog(
                onDismissRequest = { showFontStylePopup = false },
                title = { Text("Select Font Style", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        fontChoices.forEach { font ->
                            val isSelected = customFontStyle == font
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        customFontStyle = font
                                        showFontStylePopup = false
                                    }
                                    .padding(vertical = 4.dp)
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = {
                                        customFontStyle = font
                                        showFontStylePopup = false
                                    }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = font,
                                    fontFamily = parseFontStyle(font),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showFontStylePopup = false }) {
                        Text("Cancel")
                    }
                }
            )
        }

        AlertDialog(
            onDismissRequest = {
                showAddOccasionDialog = false
                editingBirthday = null
            },
            title = {
                Text(
                    text = if (isEdit) "EDIT OCCASION" else "ADD OCCASION",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = BrandCyan
                )
            },
            text = {
                val scrollState = rememberScrollState()
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                ) {
                    CompactOutlinedTextField(
                        value = nameText,
                        onValueChange = { nameText = it },
                        label = "Name of Occasion / Person *",
                        isError = showDialogErrors && nameText.isBlank(),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BrandCyan, focusedLabelColor = BrandCyan),
                        modifier = Modifier.fillMaxWidth()
                    )

                    CompactOutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = "Note / Gift Idea",
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BrandCyan, focusedLabelColor = BrandCyan),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "CHOOSE DATE FORMAT",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(false to "MM-DD", true to "YYYY-MM-DD").forEach { (hasYearOption, labelText) ->
                                val isSel = isYearSelected == hasYearOption
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isSel) BrandCyan else Color.Transparent)
                                        .clickable {
                                            isYearSelected = hasYearOption
                                            dateText = null
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = labelText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("EVENT DATE *", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val isDarkTheme = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
                        val themeId = if (isDarkTheme) android.R.style.Theme_DeviceDefault_Dialog_Alert else android.R.style.Theme_DeviceDefault_Light_Dialog_Alert
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .clickable {
                                    val calendar = Calendar.getInstance()
                                    val datePickerDialog = android.app.DatePickerDialog(
                                        context,
                                        themeId,
                                        { _, year, month, dayOfMonth ->
                                            val monthStr = String.format("%02d", month + 1)
                                            val dayStr = String.format("%02d", dayOfMonth)
                                            dateText = if (isYearSelected) "$year-$monthStr-$dayStr" else "$monthStr-$dayStr"
                                        },
                                        calendar.get(Calendar.YEAR),
                                        calendar.get(Calendar.MONTH),
                                        calendar.get(Calendar.DAY_OF_MONTH)
                                    )
                                    if (categoryType == "Birthday" || categoryType == "Marriage Anniversary" || categoryType == "Death Anniversary") {
                                        datePickerDialog.datePicker.maxDate = System.currentTimeMillis()
                                    }
                                    datePickerDialog.show()
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Icon(Icons.Default.DateRange, contentDescription = null, tint = BrandCyan)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (dateText.isNullOrEmpty()) "Select Date *" else formatBirthdayDate(dateText!!),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (dateText.isNullOrEmpty() && showDialogErrors) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("RELATIONSHIP", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("Friend", "Family", "Relative", "Others").forEach { rel ->
                                val isSel = categoryRelation == rel
                                val color = when (rel) {
                                    "Friend" -> BrandCyan
                                    "Family" -> BrandPink
                                    "Relative" -> BrandViolet
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSel) color.copy(alpha = 0.15f) else Color.Transparent)
                                        .border(1.dp, if (isSel) color else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                                        .clickable { categoryRelation = rel }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = rel,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isSel) color else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "ADDITIONAL DETAILS & CUSTOMIZATION",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )

                    // 1. Reminder Settings Tile
                    DialogTile(
                        icon = Icons.Default.Notifications,
                        title = "REMINDER INTERVALS",
                        value = if (selectedReminders.isEmpty() || selectedReminders == setOf("None")) "None" else selectedReminders.map {
                            if (it.startsWith("Custom")) "$customReminderDateText" else it
                        }.joinToString(", "),
                        onClick = { showRemindersPopup = true }
                    )

                    // 2. Repeat Pattern Tile
                    DialogTile(
                        icon = Icons.Default.Repeat,
                        title = "REPEAT PATTERN",
                        value = repeatOption,
                        onClick = { showRepeatPopup = true }
                    )

                    // 3. Select Type Tile
                    DialogTile(
                        icon = Icons.Default.Category,
                        title = "OCCASION TYPE",
                        value = categoryType,
                        onClick = { showTypePopup = true }
                    )

                    // 4. Counting Mode Tile
                    DialogTile(
                        icon = Icons.Default.HourglassTop,
                        title = "COUNTING MODE",
                        value = countingMode,
                        onClick = { showCountingModePopup = true }
                    )

                    // 5. Select Background Image Tile
                    DialogTile(
                        icon = Icons.Default.Image,
                        title = "BACKGROUND PRESET",
                        value = if (customBgImage.isNullOrEmpty()) "None" else "Selected Preset",
                        onClick = { showBgImagePopup = true }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (nameText.isNotBlank() && dateText != null) {
                            if (isEdit) {
                                viewModel.updateBirthday(
                                    bday!!.copy(
                                        name = nameText.trim(),
                                        date = dateText!!,
                                        giftIdea = if (noteText.isBlank()) null else noteText.trim(),
                                        category = "$categoryType|$categoryRelation",
                                        remindMe = !selectedReminders.contains("None") && selectedReminders.isNotEmpty(),
                                        reminderOptions = selectedReminders.joinToString(","),
                                        reminderDate = customReminderDateText,
                                        repeatPattern = repeatOption,
                                        countingMode = countingMode,
                                        customBgImage = customBgImage,
                                        customFontStyle = customFontStyle
                                    )
                                )
                            } else {
                                viewModel.addBirthday(
                                    name = nameText.trim(),
                                    date = dateText!!,
                                    giftIdea = if (noteText.isBlank()) null else noteText.trim(),
                                    category = "$categoryType|$categoryRelation",
                                    remindMe = !selectedReminders.contains("None") && selectedReminders.isNotEmpty(),
                                    reminderDate = customReminderDateText,
                                    reminderTime = "09:00",
                                    customBgImage = customBgImage,
                                    customTextColor = null,
                                    customFontStyle = customFontStyle,
                                    reminderOptions = selectedReminders.joinToString(","),
                                    repeatPattern = repeatOption,
                                    countingMode = countingMode
                                )
                            }
                            showAddOccasionDialog = false
                            editingBirthday = null
                        } else {
                            showDialogErrors = true
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandCyan),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (isEdit) "Save" else "Add", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showAddOccasionDialog = false
                        editingBirthday = null
                    }
                ) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
            if (birthdays.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "No occasions registered. Store dates to track countdowns!",
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                    )
                    Button(
                        onClick = { viewModel.triggerAddOccasion("Birthday") },
                        colors = ButtonDefaults.buttonColors(containerColor = BrandAmber),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Occasion", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            } else {
                val pinnedBirthdayIds by viewModel.pinnedBirthdayIds.collectAsState()
                val sortedBirthdays = birthdays.sortedWith(
                    compareBy<com.example.data.BirthdayEntity> { !pinnedBirthdayIds.contains(it.id) && !it.isPinned }
                        .thenBy { if (pinnedBirthdayIds.contains(it.id)) pinnedBirthdayIds.indexOf(it.id) else Int.MAX_VALUE }
                        .thenBy { calculateOccasionDays(it) }
                )

                sortedBirthdays.forEachIndexed { index, bday ->
                    StaggeredItem(index = index) {
                        val catParts = bday.category.split("|")
                        val bdayType = catParts.getOrNull(0) ?: ""
                        val isUrdu = catParts.getOrNull(2) == "Urdu"
                        val daysLeft = calculateOccasionDays(bday)
                        val age = calculateAge(bday.date, isUrdu)
                        val catColor = when (bdayType) {
                            "Marriage Anniversary" -> MaterialTheme.colorScheme.tertiary
                            "Death Anniversary" -> MaterialTheme.colorScheme.primary
                            "Countdown" -> MaterialTheme.colorScheme.secondary
                            "Holiday" -> BrandAmber
                            else -> MaterialTheme.colorScheme.secondary
                        }
                        val occasionIcon = when (bdayType) {
                            "Marriage Anniversary" -> Icons.Default.Favorite
                            "Death Anniversary" -> Icons.Default.LocalFlorist
                            "Countdown" -> Icons.Default.HourglassEmpty
                            "Holiday" -> Icons.Default.Star
                            else -> Icons.Default.Cake
                        }

                        Box(modifier = Modifier.fillMaxWidth()) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        width = if (daysLeft == 0) 2.dp else if (bday.isPinned) 1.5.dp else 1.dp,
                                        color = if (daysLeft == 0) BrandAmber else if (bday.isPinned) BrandAmber.copy(alpha = 0.85f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.15f),
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    .combinedClickable(
                                        onClick = { detailedBirthday = bday },
                                        onLongClick = { showLongPressMenuForBday = bday }
                                    )
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(occasionIcon, contentDescription = null, tint = catColor, modifier = Modifier.size(24.dp))
                                    
                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column(
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = bday.name,
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onBackground,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        val formattedDateString = formatBirthdayDate(bday.date, isUrdu)
                                        val subtitleText = buildString {
                                            append(formattedDateString)
                                            if (age != null && bdayType != "Countdown") {
                                                if (bdayType == "Death Anniversary") append(" · $age yrs passed")
                                                else if (bdayType == "Marriage Anniversary") append(" · Year $age")
                                                else append(" · Age: $age")
                                            }
                                        }
                                        Text(
                                            text = subtitleText,
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                val displayDaysText = when {
                                    daysLeft == 0 -> {
                                        if (bdayType == "Death Anniversary") "TODAY 🕯"
                                        else if (bdayType == "Marriage Anniversary") "TODAY 💖"
                                        else if (bdayType == "Holiday") "TODAY 🎄"
                                        else if (bdayType == "Countdown") "TODAY 🚀"
                                        else "TODAY 🎂"
                                    }
                                    bday.countingMode == "Count Up" && daysLeft == 1 -> "Yesterday (1 day ago)"
                                    daysLeft == 1 -> "Tomorrow"
                                    bday.countingMode == "Count Up" -> "$daysLeft Days ago"
                                    bday.countingMode == "Count Down" -> "$daysLeft Days left"
                                    else -> "In $daysLeft days"
                                }
                                val boxBg = when {
                                    daysLeft == 0 -> BrandAmber.copy(alpha = 0.12f)
                                    daysLeft <= 7 -> BrandRose.copy(alpha = 0.12f)
                                    else -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
                                }
                                val boxText = when {
                                    daysLeft == 0 -> BrandAmber
                                    daysLeft <= 7 -> BrandRose
                                    else -> MaterialTheme.colorScheme.onSecondaryContainer
                                }

                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    if (daysLeft == 0) {
                                        val emoji = when (bdayType) {
                                            "Death Anniversary" -> "🕯"
                                            "Marriage Anniversary" -> "💖"
                                            "Holiday" -> "🎄"
                                            "Countdown" -> "🚀"
                                            else -> "🎂"
                                        }
                                        Text(
                                            text = "$emoji TODAY",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Black,
                                            color = boxText
                                        )
                                    } else {
                                        Text(
                                            text = "$daysLeft",
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.Black,
                                            color = boxText,
                                            lineHeight = 24.sp
                                        )
                                        val label = when {
                                            bday.countingMode == "Count Up" && daysLeft == 1 -> "YESTERDAY"
                                            bday.countingMode == "Count Up" -> "DAYS AGO"
                                            daysLeft == 1 -> "TOMORROW"
                                            else -> "DAYS LEFT"
                                        }
                                        Text(
                                            text = label,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = boxText.copy(alpha = 0.85f),
                                            letterSpacing = 0.5.sp
                                        )
                                    }
                                }
                            }
                            if (bday.isPinned) {
                                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopEnd) {
                                    Icon(
                                        imageVector = Icons.Default.PushPin,
                                        contentDescription = "Pinned",
                                        tint = BrandAmber,
                                        modifier = Modifier
                                            .padding(top = 8.dp, end = 8.dp)
                                            .rotate(-35f)
                                            .size(13.dp)
                                    )
                                }
                            }
                        }

                        DropdownMenu(
                            expanded = showLongPressMenuForBday?.id == bday.id,
                            onDismissRequest = { showLongPressMenuForBday = null }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Edit Details") },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                onClick = {
                                    val currentBday = bday
                                    showLongPressMenuForBday = null
                                    editingBirthday = currentBday
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (bday.isPinned) "Unpin from Top" else "Pin to Top") },
                                leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null, tint = BrandAmber) },
                                onClick = {
                                    viewModel.togglePinBirthday(bday.id)
                                    showLongPressMenuForBday = null
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete Occasion", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    showDeleteConfirmForBday = bday
                                    showLongPressMenuForBday = null
                                }
                            )
                        }
                    }
                }
            }
            }
        }
    }

    if (detailedBirthday != null) {
        val bday = detailedBirthday!!
        val activeBday = birthdays.find { it.id == bday.id } ?: bday
        val catParts = activeBday.category.split("|")
        val bdayType = catParts.getOrNull(0) ?: ""
        val isUrdu = catParts.getOrNull(2) == "Urdu"
        val daysLeft = calculateOccasionDays(activeBday)
        val formattedDate = formatBirthdayDate(activeBday.date, isUrdu)
        val age = calculateAge(activeBday.date, isUrdu)

        // States for Editing Note / Appearance
        var showNoteDialog by remember { mutableStateOf(false) }
        var currentNoteText by remember(activeBday) { mutableStateOf(activeBday.giftIdea ?: "") }
        var showAppearanceDialog by remember { mutableStateOf(false) }
        
        // UI Theme color
        val themeColor = MaterialTheme.colorScheme.primary

        // Custom background image and text color
        val textColor = if (!activeBday.customBgImage.isNullOrEmpty()) Color.White else MaterialTheme.colorScheme.onBackground
        val adaptiveTextColor = textColor

        val presetImages = remember {
            com.example.ui.theme.BackgroundPresets.textures +
            com.example.ui.theme.BackgroundPresets.abstractImages +
            com.example.ui.theme.BackgroundPresets.cityscapes +
            com.example.ui.theme.BackgroundPresets.landscapes
        }

        val colorOptions = listOf(
            Pair("White", "#FFFFFF"),
            Pair("Black", "#000000"),
            Pair("Gold", "#FFD700"),
            Pair("Sky Blue", "#0EA5E9"),
            Pair("Mint Green", "#10B981"),
            Pair("Coral Red", "#EF4444"),
            Pair("Amethyst", "#7C3AED"),
            Pair("Soft Rose", "#EC4899"),
            Pair("Vivid Amber", "#F59E0B")
        )

            Dialog(
            onDismissRequest = { detailedBirthday = null },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            ConfigureEdgeToEdgeDialogWindow()
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                val wallpaperToUse = remember(activeBday.customBgImage, bdayType) {
                    val custom = activeBday.customBgImage
                    when {
                        !custom.isNullOrEmpty() && (custom.startsWith("http://") || custom.startsWith("https://") || custom.startsWith("content://") || custom.startsWith("file://")) -> custom
                        custom == "ocean" -> "https://images.unsplash.com/photo-1507525428034-b723cf961d3e?w=800"
                        custom == "sunset" -> "https://images.unsplash.com/photo-1518531933037-91b2f5f229cc?w=800"
                        custom == "velvet" -> "https://images.unsplash.com/photo-1550684848-fac1c5b4e853?w=800"
                        custom == "solid_pink" -> "https://images.unsplash.com/photo-1557683316-973673baf926?w=800"
                        bdayType.equals("countdown", ignoreCase = true) || activeBday.category.contains("countdown", ignoreCase = true) -> "https://images.unsplash.com/photo-1509042239860-f550ce710b93?w=800"
                        bdayType.equals("birthday", ignoreCase = true) -> "https://images.unsplash.com/photo-1513151233558-d860c5398176?w=800"
                        bdayType.equals("marriage anniversary", ignoreCase = true) || bdayType.equals("anniversary", ignoreCase = true) -> "https://images.unsplash.com/photo-1518531933037-91b2f5f229cc?w=800"
                        bdayType.equals("holiday", ignoreCase = true) -> "https://images.unsplash.com/photo-1512389142860-9c449e58a543?w=800"
                        else -> "https://images.unsplash.com/photo-1509042239860-f550ce710b93?w=800"
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    // Background wallpaper
                    if (wallpaperToUse.isNotBlank()) {
                        val optimizedBg = com.example.ui.theme.BackgroundPresets.getOptimizedUnsplashUrl(wallpaperToUse, width = 1080, quality = 75)
                        AsyncImage(
                            model = optimizedBg,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        // Scrim overlay
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.55f))
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Top Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { detailedBirthday = null }) {
                                Icon(
                                    imageVector = Icons.Default.ArrowBack,
                                    contentDescription = "Back",
                                    tint = adaptiveTextColor
                                )
                            }

                            // 3 Dots Options Menu
                            var showMenu by remember { mutableStateOf(false) }
                            Box {
                                IconButton(onClick = { showMenu = true }) {
                                    Icon(
                                        imageVector = Icons.Default.MoreVert,
                                        contentDescription = "Options",
                                        tint = adaptiveTextColor
                                    )
                                }
                                DropdownMenu(
                                    expanded = showMenu,
                                    onDismissRequest = { showMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Edit") },
                                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                        onClick = {
                                            showMenu = false
                                            editingBirthday = activeBday
                                            detailedBirthday = null
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Delete") },
                                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = BrandRose) },
                                        onClick = {
                                            showMenu = false
                                            showDeleteConfirmForBday = activeBday
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (activeBday.isPinned) "Unpin from Top" else "Pin to Top") },
                                        leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null, tint = BrandAmber) },
                                        onClick = {
                                            showMenu = false
                                            val updated = activeBday.copy(isPinned = !activeBday.isPinned)
                                            viewModel.updateBirthday(updated)
                                        }
                                    )
                                }
                            }
                        }

                        // Center Content (Name, Big Days, Date)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val activeFont = parseFontStyle(activeBday.customFontStyle)
                            val adaptiveTextColor = if (!activeBday.customTextColor.isNullOrEmpty()) {
                                try { Color(android.graphics.Color.parseColor(activeBday.customTextColor)) } catch(e: Exception) { Color.White }
                            } else {
                                Color.White
                            }

                            // Occasion Name
                            Text(
                                text = activeBday.name,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = activeFont,
                                color = adaptiveTextColor,
                                lineHeight = 34.sp,
                                textAlign = TextAlign.Center
                            )
                            
                            Spacer(modifier = Modifier.height(16.dp))

                            // Big Days Number
                            val daysLabel = if (daysLeft == 0) {
                                if (bdayType == "Death Anniversary") "TODAY 🕯️"
                                else if (bdayType == "Marriage Anniversary") "TODAY! 💖"
                                else if (bdayType == "Holiday") "TODAY! 🎄"
                                else "TODAY! 🎂"
                            } else if (activeBday.countingMode == "Count Up") {
                                if (daysLeft == 1) "Yesterday (1 day ago)"
                                else "$daysLeft Days ago"
                            } else if (daysLeft == 1) {
                                "Tomorrow"
                            } else {
                                "In $daysLeft Days"
                            }
                            Text(
                                text = daysLabel,
                                fontSize = 44.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = activeFont,
                                color = if (!activeBday.customBgImage.isNullOrEmpty()) textColor else themeColor,
                                textAlign = TextAlign.Center
                            )

                            val monthsLeft = daysLeft / 30
                            val remDays = daysLeft % 30
                            val detailedCountdownLabel = if (activeBday.countingMode != "Count Up" && daysLeft > 0) {
                                if (monthsLeft > 0) {
                                    "$monthsLeft ${if (monthsLeft == 1) "month" else "months"} and $remDays ${if (remDays == 1) "day" else "days"} left"
                                } else {
                                    "$daysLeft ${if (daysLeft == 1) "day" else "days"} left"
                                }
                            } else null

                            detailedCountdownLabel?.let {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = it,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = activeFont,
                                    color = if (!activeBday.customBgImage.isNullOrEmpty()) textColor.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
                                    textAlign = TextAlign.Center
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Date
                            Text(
                                text = buildString {
                                    append("Date: $formattedDate")
                                    if (age != null && bdayType != "Countdown") {
                                        if (bdayType == "Death Anniversary") {
                                            append(" · Years passed: $age")
                                        } else if (bdayType == "Marriage Anniversary") {
                                            append(" · Years: $age")
                                        } else {
                                            append(" · Age: $age")
                                        }
                                    }
                                },
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = activeFont,
                                color = if (!activeBday.customBgImage.isNullOrEmpty()) textColor.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                                textAlign = TextAlign.Center
                            )

                            // Note if present
                            if (!activeBday.giftIdea.isNullOrEmpty()) {
                                Spacer(modifier = Modifier.height(24.dp))
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (!activeBday.customBgImage.isNullOrEmpty()) Color.White.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Note,
                                            contentDescription = null,
                                            tint = if (!activeBday.customBgImage.isNullOrEmpty()) textColor else themeColor
                                        )
                                        Text(
                                            text = activeBday.giftIdea ?: "",
                                            fontSize = 14.sp,
                                            fontFamily = activeFont,
                                            color = if (!activeBday.customBgImage.isNullOrEmpty()) textColor else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        // Bottom Bar with Note, Font Style, and Appearance icon
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .safeBottomActionBarPadding(extraBottom = 96.dp, liftWithKeyboard = false),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val iconColor = if (!activeBday.customBgImage.isNullOrEmpty()) textColor else MaterialTheme.colorScheme.onSurface
                            val buttonBg = if (!activeBday.customBgImage.isNullOrEmpty()) Color.White.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant

                            // Note Icon Button
                            IconButton(
                                onClick = { showNoteDialog = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(
                                        color = buttonBg,
                                        shape = CircleShape
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.NoteAdd,
                                    contentDescription = "Add Note",
                                    tint = iconColor
                                )
                            }

                            // Appearance Icon Button
                            IconButton(
                                onClick = { showAppearanceDialog = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(
                                        color = buttonBg,
                                        shape = CircleShape
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Palette,
                                    contentDescription = "Appearance Settings",
                                    tint = iconColor
                                )
                            }
                        }
                    }
                }
            }
        }

        // dialog to edit note
        if (showNoteDialog) {
            AlertDialog(
                onDismissRequest = { showNoteDialog = false },
                title = { Text("Occasion Note") },
                text = {
                    OutlinedTextField(
                        value = currentNoteText,
                        onValueChange = { currentNoteText = it },
                        label = { Text("Add note or gift idea") },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 4
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showNoteDialog = false
                            val updated = activeBday.copy(giftIdea = currentNoteText)
                            viewModel.updateBirthday(updated)
                        }
                    ) {
                        Text("Save")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showNoteDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }

        // Dialog/BottomSheet to edit appearance
        val detailImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                val updated = activeBday.copy(customBgImage = uri.toString())
                viewModel.updateBirthday(updated)
            }
        }

        if (showAppearanceDialog) {
            AlertDialog(
                onDismissRequest = { showAppearanceDialog = false },
                title = { Text("Customize Appearance", fontWeight = FontWeight.Bold) },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Background Image", fontSize = 14.sp, fontWeight = FontWeight.Bold)

                        OutlinedButton(
                            onClick = { detailImagePicker.launch("image/*") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Upload Image", fontWeight = FontWeight.Bold)
                        }

                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                        ) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(70.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .border(
                                            width = if (activeBday.customBgImage.isNullOrEmpty()) 2.dp else 1.dp,
                                            color = if (activeBday.customBgImage.isNullOrEmpty()) themeColor else Color.Transparent,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable {
                                            val updated = activeBday.copy(customBgImage = null)
                                            viewModel.updateBirthday(updated)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("None", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            items(BackgroundPresets.allPresets) { imageUrl ->
                                val isSelected = activeBday.customBgImage == imageUrl
                                val optimizedThumb = BackgroundPresets.getOptimizedUnsplashUrl(imageUrl, isThumb = true)
                                AsyncImage(
                                    model = optimizedThumb,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(70.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(
                                            width = if (isSelected) 3.dp else 0.dp,
                                            color = if (isSelected) themeColor else Color.Transparent,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable {
                                            val updated = activeBday.copy(customBgImage = imageUrl)
                                            viewModel.updateBirthday(updated)
                                        }
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { showAppearanceDialog = false },
                        colors = ButtonDefaults.buttonColors(containerColor = themeColor)
                    ) {
                        Text("Done", color = Color.White)
                    }
                }
            )
        }
    }
}

private fun parseHexColor(hex: String?, default: Color): Color {
    if (hex.isNullOrEmpty()) return default
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (e: Exception) {
        default
    }
}

@Composable
fun CompactTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String = "",
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    singleLine: Boolean = true,
    isError: Boolean = false,
    errorText: String? = null
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
        )
        Spacer(modifier = Modifier.height(4.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            keyboardOptions = keyboardOptions,
            singleLine = singleLine,
            textStyle = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onBackground
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .background(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(12.dp)
                )
                .border(
                    width = 1.dp,
                    color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(12.dp)
                ),
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (value.isEmpty() && placeholder.isNotEmpty()) {
                            Text(
                                text = placeholder,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
                                maxLines = if (singleLine) 1 else 3
                            )
                        }
                        innerTextField()
                    }
                }
            }
        )
        if (isError && !errorText.isNullOrEmpty()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = errorText,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 4.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GrocerySection(viewModel: TrackWiseViewModel) {
    val focusManager = LocalFocusManager.current
    val groceryItems by viewModel.allGroceryItems.collectAsState()
    val pinnedGroceryIds by viewModel.pinnedGroceryIds.collectAsState()
    var editingGroceryItem by remember { mutableStateOf<com.example.data.GroceryItemEntity?>(null) }

    var showLongPressMenuForGrocery by remember { mutableStateOf<com.example.data.GroceryItemEntity?>(null) }
    var showDeleteConfirmForGrocery by remember { mutableStateOf<com.example.data.GroceryItemEntity?>(null) }

    if (showDeleteConfirmForGrocery != null) {
        val item = showDeleteConfirmForGrocery!!
        AlertDialog(
            onDismissRequest = { showDeleteConfirmForGrocery = null },
            title = { Text("Delete Item?") },
            text = { Text("Are you sure you want to delete '${item.name}' from your grocery list?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteGroceryItem(item.id)
                        showDeleteConfirmForGrocery = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmForGrocery = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (editingGroceryItem != null) {
        val gItem = editingGroceryItem!!
        var editName by remember(gItem) { mutableStateOf(gItem.name) }
        var editQuantity by remember(gItem) { mutableStateOf(gItem.quantity) }
        var editCategory by remember(gItem) { mutableStateOf(gItem.category) }
        var editPriceInput by remember(gItem) { mutableStateOf(gItem.price?.toString() ?: "") }
        var editNumericQuantity by remember(gItem) { mutableStateOf(gItem.numericQuantity?.toString() ?: "") }

        val scrollState = rememberScrollState()
        LaunchedEffect(scrollState.isScrollInProgress) {
            if (scrollState.isScrollInProgress) {
                focusManager.clearFocus()
            }
        }

        AlertDialog(
            onDismissRequest = { editingGroceryItem = null },
            title = { Text("Edit Grocery Item 🛒", fontWeight = FontWeight.Bold, color = BrandViolet) },
            text = {
                Column(
                    modifier = Modifier
                        .verticalScroll(scrollState)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            focusManager.clearFocus()
                        },
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("Item Name *") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editQuantity,
                        onValueChange = { editQuantity = it },
                        label = { Text("Quantity Description") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editPriceInput,
                        onValueChange = { editPriceInput = it },
                        label = { Text("Price (INR)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editNumericQuantity,
                        onValueChange = { editNumericQuantity = it },
                        label = { Text("Numeric Quantity") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (editName.isNotBlank()) {
                            val updatedItem = gItem.copy(
                                name = editName,
                                quantity = editQuantity,
                                category = editCategory,
                                price = editPriceInput.toDoubleOrNull(),
                                numericQuantity = editNumericQuantity.toDoubleOrNull()
                            )
                            viewModel.updateGroceryItem(updatedItem)
                            editingGroceryItem = null
                        }
                    }
                ) {
                    Text("Save Changes", color = BrandViolet, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingGroceryItem = null }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                }
            }
        )
    }

    var showForm by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Produce") }
    var filterState by remember { mutableStateOf("All") } // "All", "Pending", "Completed"

    // Pricing Options
    var enablePricing by remember { mutableStateOf(false) }
    var priceInput by remember { mutableStateOf("") }
    var priceUnit by remember { mutableStateOf("single item") }
    var numericQuantityInput by remember { mutableStateOf("") }

    var showErrors by remember { mutableStateOf(false) }
    val nameError = if (name.isBlank()) "Item Name is required" else null
    val priceError = if (enablePricing && (priceInput.toDoubleOrNull() ?: -1.0) <= 0.0) "Enter a valid positive price" else null
    val qtyError = if (enablePricing && numericQuantityInput.isNotBlank() && (numericQuantityInput.toDoubleOrNull() ?: -1.0) <= 0.0) "Enter a valid positive quantity" else null

    val categories = listOf("Produce", "Dairy", "Bakery", "Pantry", "Meat & Seafood", "Beverages", "Other")

    // Calculations
    val totalCost = groceryItems.filter { it.price != null }.sumOf {
        val p = it.price ?: 0.0
        val q = it.numericQuantity ?: 1.0
        p * q
    }

    val completedCost = groceryItems.filter { it.completed && it.price != null }.sumOf {
        val p = it.price ?: 0.0
        val q = it.numericQuantity ?: 1.0
        p * q
    }

    val pendingCost = groceryItems.filter { !it.completed && it.price != null }.sumOf {
        val p = it.price ?: 0.0
        val q = it.numericQuantity ?: 1.0
        p * q
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // --- Header Actions Bar ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Grocery List 🛒",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (groceryItems.any { it.completed }) {
                    TextButton(
                        onClick = { viewModel.clearCompletedGroceries() },
                        colors = ButtonDefaults.textButtonColors(contentColor = BrandRose),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Icon(Icons.Default.ClearAll, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text("clear bought", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Button(
                    onClick = { showForm = !showForm },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (showForm) MaterialTheme.colorScheme.surfaceVariant else BrandViolet,
                        contentColor = if (showForm) MaterialTheme.colorScheme.onSurfaceVariant else Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.defaultMinSize(minWidth = 1.dp).height(34.dp)
                ) {
                    Icon(
                        imageVector = if (showForm) Icons.Default.Close else Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (showForm) "Close" else "Add Item", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // --- Add Item Form ---
        if (showForm) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Add New Grocery Item",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    CompactTextField(
                        value = name,
                        onValueChange = { 
                            name = it 
                            if (it.isNotBlank()) showErrors = false
                        },
                        label = "Item Name *",
                        placeholder = "e.g., Organic Bananas 🍌",
                        isError = showErrors && nameError != null,
                        errorText = nameError
                    )

                    CompactTextField(
                        value = quantity,
                        onValueChange = { quantity = it },
                        label = "Quantity / Notes",
                        placeholder = "e.g., 1 dozen, 2 litres, 500g"
                    )

                    // Pricing Toggle Option
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { 
                                enablePricing = !enablePricing 
                                showErrors = false
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = enablePricing,
                            onCheckedChange = { 
                                enablePricing = it 
                                showErrors = false
                            },
                            colors = CheckboxDefaults.colors(checkedColor = BrandViolet)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Add Price & Cost Tracking (Optional)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    AnimatedVisibility(visible = enablePricing) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CompactTextField(
                                    value = priceInput,
                                    onValueChange = { 
                                        priceInput = it 
                                        showErrors = false
                                    },
                                    label = "Price (₹) *",
                                    placeholder = "e.g., 250.00",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    isError = showErrors && priceError != null,
                                    errorText = priceError,
                                    modifier = Modifier.weight(1f)
                                )

                                CompactTextField(
                                    value = numericQuantityInput,
                                    onValueChange = { 
                                        numericQuantityInput = it 
                                        showErrors = false
                                    },
                                    label = "Quantity Value",
                                    placeholder = "e.g., 3, 1.5 (Defaults to 1)",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    isError = showErrors && qtyError != null,
                                    errorText = qtyError,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Select Price Unit",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf("single item", "single kg", "single gram", "single set").forEach { unit ->
                                        val isSel = priceUnit == unit
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (isSel) BrandViolet.copy(alpha = 0.15f) else Color.Transparent)
                                                .border(
                                                    1.dp,
                                                    if (isSel) BrandViolet else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                                                    RoundedCornerShape(8.dp)
                                                )
                                                .clickable { priceUnit = unit }
                                                .padding(vertical = 6.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = when(unit) {
                                                    "single item" -> "Item"
                                                    "single kg" -> "kg"
                                                    "single gram" -> "gram"
                                                    "single set" -> "Set"
                                                    else -> unit
                                                },
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSel) BrandViolet else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Category Selection
                    Column {
                        Text(
                            text = "Category",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        
                        var expanded by remember { mutableStateOf(false) }
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.15f),
                                        RoundedCornerShape(8.dp)
                                    )
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = category,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Icon(
                                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = "Dropdown Indicator",
                                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clickable { expanded = !expanded }
                            )
                            
                            DropdownMenu(
                                expanded = expanded,
                                onDismissRequest = { expanded = false },
                                modifier = Modifier
                                    .fillMaxWidth(0.85f)
                                    .background(MaterialTheme.colorScheme.surface)
                             ) {
                                categories.forEach { cat ->
                                    DropdownMenuItem(
                                        text = { Text(cat, fontSize = 13.sp) },
                                        onClick = {
                                            category = cat
                                            expanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            if (nameError == null && priceError == null && qtyError == null) {
                                val parsedPrice = if (enablePricing) priceInput.toDoubleOrNull() else null
                                val parsedNumericQty = if (enablePricing) numericQuantityInput.toDoubleOrNull() ?: 1.0 else null
                                viewModel.addGroceryItem(
                                    name = name.trim(),
                                    quantity = if (quantity.isBlank()) "1" else quantity.trim(),
                                    category = category,
                                    price = parsedPrice,
                                    priceUnit = if (enablePricing) priceUnit else null,
                                    numericQuantity = parsedNumericQty
                                )
                                // Reset form fields
                                name = ""
                                quantity = ""
                                priceInput = ""
                                numericQuantityInput = ""
                                enablePricing = false
                                showForm = false
                                showErrors = false
                            } else {
                                showErrors = true
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BrandGreen),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        Text("Add to Checklist", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
        }

        // --- Filter Chips ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("All", "Pending", "Bought").forEach { tab ->
                val isSelected = filterState == tab
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (isSelected) BrandViolet.copy(alpha = 0.15f) else Color.Transparent)
                        .border(
                            1.dp,
                            if (isSelected) BrandViolet else MaterialTheme.colorScheme.outline.copy(alpha = 0.15f),
                            RoundedCornerShape(20.dp)
                        )
                        .clickable { filterState = tab }
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = tab,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) BrandViolet else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                    )
                }
            }
        }

        // --- Items List ---
        val filteredList = when (filterState) {
            "Pending" -> groceryItems.filter { !it.completed }
            "Bought" -> groceryItems.filter { it.completed }
            else -> groceryItems
        }

        val sortedGroceryList = remember(filteredList, pinnedGroceryIds) {
            filteredList.sortedWith(
                compareBy<GroceryItemEntity> { !pinnedGroceryIds.contains(it.id) }
                    .thenBy { if (pinnedGroceryIds.contains(it.id)) pinnedGroceryIds.indexOf(it.id) else Int.MAX_VALUE }
            )
        }

        if (sortedGroceryList.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.ShoppingCart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.2f),
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "No items found",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                    )
                    Text(
                        text = if (filterState == "All") "Your grocery checklist is empty. Tap 'Add Item' to start planning your shopping!" else "No items in this category.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
                        modifier = Modifier.padding(horizontal = 16.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                sortedGroceryList.forEach { item ->
                    val isPinned = pinnedGroceryIds.contains(item.id)
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (item.completed) {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            ),
                            border = BorderStroke(
                                if (isPinned) 1.5.dp else 1.dp,
                                if (isPinned) BrandAmber.copy(alpha = 0.85f) else if (item.completed) Color.Transparent else MaterialTheme.colorScheme.outline.copy(alpha = 0.1f)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = { editingGroceryItem = item },
                                    onLongClick = { showLongPressMenuForGrocery = item }
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    // Checkbox Circle Button
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .clickable { viewModel.toggleGroceryItem(item) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (item.completed) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                            contentDescription = "Toggle completion",
                                            tint = if (item.completed) BrandGreen else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.3f),
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = item.name,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            textDecoration = if (item.completed) TextDecoration.LineThrough else null,
                                            color = if (item.completed) {
                                                MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f)
                                            } else {
                                                MaterialTheme.colorScheme.onBackground
                                            }
                                        )

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(top = 2.dp)
                                        ) {
                                            // Quantity tag
                                            Text(
                                                text = "Qty: ${item.quantity}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                                            )

                                            // Pricing info tag
                                            if (item.price != null && item.price > 0) {
                                                val qtyVal = item.numericQuantity ?: 1.0
                                                val subTotal = item.price * qtyVal
                                                val displayUnit = when (item.priceUnit) {
                                                    "single item" -> "item"
                                                    "single kg" -> "kg"
                                                    "single gram" -> "g"
                                                    "single set" -> "set"
                                                    else -> item.priceUnit ?: "item"
                                                }
                                                Text(
                                                    text = String.format("· ₹%.2f/%s", item.price, displayUnit),
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = BrandViolet
                                                )
                                                Text(
                                                    text = String.format("(Total: ₹%.2f)", subTotal),
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                                                )
                                            }

                                            // Category bubble
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = item.category,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (isPinned) {
                            Icon(
                                imageVector = Icons.Default.PushPin,
                                contentDescription = "Pinned",
                                tint = BrandAmber,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 8.dp, end = 8.dp)
                                    .rotate(-35f)
                                    .size(13.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showLongPressMenuForGrocery?.id == item.id,
                            onDismissRequest = { showLongPressMenuForGrocery = null }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Edit Details") },
                                onClick = {
                                    showLongPressMenuForGrocery = null
                                    editingGroceryItem = item
                                },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) }
                            )
                            DropdownMenuItem(
                                text = { Text(if (isPinned) "Unpin from Top" else "Pin to Top") },
                                onClick = {
                                    viewModel.togglePinGrocery(item.id)
                                    showLongPressMenuForGrocery = null
                                },
                                leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null) }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete Item", color = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    showDeleteConfirmForGrocery = item
                                    showLongPressMenuForGrocery = null
                                },
                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) }
                            )
                        }
                    }
                }
            }
        }

        // --- Pricing Cost Summary Card ---
        if (totalCost > 0.0) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Cost Summary & Total 💰",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Total Estimated Cost:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(String.format("₹%.2f", totalCost), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Bought Items Cost:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(String.format("₹%.2f", completedCost), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BrandGreen)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Remaining to Buy:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(String.format("₹%.2f", pendingCost), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BrandRose)
                    }
                }
            }
        }
    }
}

@Composable
fun RecurrenceSelector(
    repeatType: String,
    onRepeatTypeChange: (String) -> Unit,
    customRepeatValue: String,
    onCustomRepeatValueChange: (String) -> Unit,
    customRepeatUnit: String,
    onCustomRepeatUnitChange: (String) -> Unit,
    customRepeatDaysOfWeek: Set<String>,
    onCustomRepeatDaysOfWeekChange: (Set<String>) -> Unit,
    startDate: String,
    onStartDateChange: (String) -> Unit,
    endDate: String,
    onEndDateChange: (String) -> Unit,
    untilIStop: Boolean,
    onUntilIStopChange: (Boolean) -> Unit,
    themeColor: Color = BrandViolet,
    startDateError: String? = null,
    endDateError: String? = null,
    showDateRange: Boolean = true
) {
    var repeatDropdownExpanded by remember { mutableStateOf(false) }
    var unitDropdownExpanded by remember { mutableStateOf(false) }

    val repeatOptions = listOf(
        "none" to "No Repeat",
        "daily" to "Daily",
        "weekly" to "Weekly",
        "monthly" to "Monthly",
        "yearly" to "Yearly",
        "custom" to "Custom..."
    )

    val currentLabel = repeatOptions.find { it.first == repeatType }?.second ?: "No Repeat"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Repeat Options 🔁",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = themeColor
        )

        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { repeatDropdownExpanded = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = themeColor),
                border = BorderStroke(1.dp, themeColor.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(currentLabel, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Icon(
                        imageVector = if (repeatDropdownExpanded) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            DropdownMenu(
                expanded = repeatDropdownExpanded,
                onDismissRequest = { repeatDropdownExpanded = false },
                modifier = Modifier
                    .widthIn(min = 200.dp, max = 300.dp)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, themeColor.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
            ) {
                repeatOptions.forEach { (optionType, label) ->
                    DropdownMenuItem(
                        text = { Text(label, fontSize = 13.sp) },
                        onClick = {
                            onRepeatTypeChange(optionType)
                            repeatDropdownExpanded = false
                        }
                    )
                }
            }
        }

        if (repeatType == "custom") {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Custom Recurrence Details", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = themeColor)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = customRepeatValue,
                            onValueChange = { onCustomRepeatValueChange(it) },
                            label = { Text("Repeat every", fontSize = 11.sp) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp)
                        )

                        Box(modifier = Modifier.weight(1.2f)) {
                            OutlinedButton(
                                onClick = { unitDropdownExpanded = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(customRepeatUnit.replaceFirstChar { it.uppercase() }, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = unitDropdownExpanded,
                                onDismissRequest = { unitDropdownExpanded = false },
                                modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                            ) {
                                listOf("days", "weeks", "months", "years").forEach { unit ->
                                    DropdownMenuItem(
                                        text = { Text(unit.replaceFirstChar { it.uppercase() }, fontSize = 13.sp) },
                                        onClick = {
                                            onCustomRepeatUnitChange(unit)
                                            unitDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (customRepeatUnit == "weeks") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Select Days of Week:",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            val daysOfWeekList = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                daysOfWeekList.forEach { day ->
                                    val isSelected = customRepeatDaysOfWeek.contains(day)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(
                                                if (isSelected) themeColor else MaterialTheme.colorScheme.surfaceVariant
                                            )
                                            .clickable {
                                                val nextSet = customRepeatDaysOfWeek.toMutableSet()
                                                if (isSelected) {
                                                    nextSet.remove(day)
                                                } else {
                                                    nextSet.add(day)
                                                }
                                                onCustomRepeatDaysOfWeekChange(nextSet)
                                            }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = day,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (repeatType != "none" && showDateRange) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Active Range (Start & End Dates) 📅",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = themeColor
            )
            Spacer(modifier = Modifier.height(4.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Start Date Input
                CompactTextField(
                    value = startDate,
                    onValueChange = { onStartDateChange(it) },
                    label = "Start Date (YYYY-MM-DD)",
                    placeholder = "e.g. 2026-07-05",
                    isError = startDateError != null,
                    errorText = startDateError,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // End Date Choice
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(themeColor.copy(alpha = 0.08f))
                    .clickable { 
                        onUntilIStopChange(!untilIStop)
                        if (!untilIStop) {
                            onEndDateChange("")
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        tint = themeColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Until I Stop (Endless Repeat)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Checkbox(
                    checked = untilIStop,
                    onCheckedChange = { 
                        onUntilIStopChange(it)
                        if (it) {
                            onEndDateChange("")
                        }
                    },
                    colors = CheckboxDefaults.colors(checkedColor = themeColor)
                )
            }

            if (!untilIStop) {
                Spacer(modifier = Modifier.height(8.dp))
                CompactTextField(
                    value = endDate,
                    onValueChange = { onEndDateChange(it) },
                    label = "End Date (YYYY-MM-DD)",
                    placeholder = "e.g. 2026-08-30",
                    isError = endDateError != null,
                    errorText = endDateError,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun DatePickerField(
    dateStr: String,
    label: String,
    onDateSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    tintColor: Color = MaterialTheme.colorScheme.primary
) {
    val context = LocalContext.current
    val parsedDate = remember(dateStr) {
        try {
            if (dateStr.length == 5) { // MM-DD or DD/MM
                val parts = dateStr.split("/", "-")
                val cal = Calendar.getInstance()
                cal.set(Calendar.MONTH, (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1)
                cal.set(Calendar.DAY_OF_MONTH, parts.getOrNull(0)?.toIntOrNull() ?: 1)
                cal.time
            } else {
                TrackWiseUtils.parseDate(dateStr)
            }
        } catch (e: Exception) {
            Date()
        }
    }
    val calendar = remember(parsedDate) {
        Calendar.getInstance().apply { time = parsedDate }
    }

    val isDarkTheme = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val themeId = if (isDarkTheme) android.R.style.Theme_DeviceDefault_Dialog_Alert else android.R.style.Theme_DeviceDefault_Light_Dialog_Alert

    val datePickerDialog = remember(calendar, themeId) {
        android.app.DatePickerDialog(
            context,
            themeId,
            { _, selectedYear, selectedMonth, selectedDay ->
                val selectedCal = Calendar.getInstance().apply {
                    set(Calendar.YEAR, selectedYear)
                    set(Calendar.MONTH, selectedMonth)
                    set(Calendar.DAY_OF_MONTH, selectedDay)
                }
                onDateSelected(TrackWiseUtils.formatDate(selectedCal.time, "yyyy-MM-dd"))
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        )
    }

    Column(modifier = modifier) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
        )
        Surface(
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clickable { datePickerDialog.show() }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarToday,
                        contentDescription = null,
                        tint = tintColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = dateStr,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Edit Date",
                    tint = tintColor.copy(alpha = 0.7f),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

private fun parseTimeHourMinuteWs(timeStr: String?): Pair<Int, Int> {
    if (timeStr.isNullOrBlank()) return Pair(12, 0)
    return try {
        val uppercase = timeStr.trim().uppercase(Locale.US)
        val isPm = uppercase.contains("PM")
        val isAm = uppercase.contains("AM")
        val clean = uppercase.replace("AM", "").replace("PM", "").trim()
        val parts = clean.split(":")
        var h = parts.getOrNull(0)?.toIntOrNull() ?: 12
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        if (isPm && h < 12) h += 12
        if (isAm && h == 12) h = 0
        Pair(h, m)
    } catch (e: Exception) {
        Pair(12, 0)
    }
}

@Composable
fun TimePickerField(
    timeStr: String?, // HH:MM or 12h or null/blank
    label: String,
    onTimeSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    tintColor: Color = MaterialTheme.colorScheme.primary
) {
    val context = LocalContext.current
    val displayValue = if (timeStr.isNullOrBlank()) "Not Set" else timeStr
    val (hour, minute) = remember(timeStr) { parseTimeHourMinuteWs(timeStr) }

    val isDarkTheme = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val themeId = if (isDarkTheme) android.R.style.Theme_DeviceDefault_Dialog_Alert else android.R.style.Theme_DeviceDefault_Light_Dialog_Alert

    val timePickerDialog = remember(hour, minute, themeId) {
        android.app.TimePickerDialog(
            context,
            themeId,
            { _, selectedHour, selectedMinute ->
                val h12 = if (selectedHour % 12 == 0) 12 else selectedHour % 12
                val amPm = if (selectedHour >= 12) "PM" else "AM"
                val formattedTime = String.format(Locale.US, "%02d:%02d %s", h12, selectedMinute, amPm)
                onTimeSelected(formattedTime)
            },
            hour,
            minute,
            false // 12 hour view
        )
    }

    Column(modifier = modifier) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
        )
        Surface(
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clickable { timePickerDialog.show() }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = tintColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = displayValue,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Edit Time",
                    tint = tintColor.copy(alpha = 0.7f),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
fun CompactOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    isError: Boolean = false,
    trailingIcon: @Composable (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    colors: TextFieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f),
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
    )
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 11.sp) },
        singleLine = singleLine,
        isError = isError,
        trailingIcon = trailingIcon,
        keyboardOptions = keyboardOptions,
        colors = colors,
        textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.height(48.dp)
    )
}

