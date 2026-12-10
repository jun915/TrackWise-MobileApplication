package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.receiver.ReminderReceiver
import com.example.ui.theme.*
import com.example.utils.TrackWiseUtils
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DashboardHealthMedicineBento(
    waterLogs: List<WaterLogEntity>,
    tabletReminders: List<TabletReminderEntity>,
    sleepLogs: List<SleepLogEntity>,
    exerciseLogs: List<ExerciseLogEntity>,
    todayStr: String,
    defaultWaterGoal: Int,
    onAdjustWater: (Int) -> Unit,
    onTakeMedicine: (TabletReminderEntity) -> Unit,
    onOpenHealth: () -> Unit
) {
    val todayWater = remember(waterLogs, todayStr) { waterLogs.find { it.date == todayStr } }
    val glasses = todayWater?.glasses ?: 0
    val goal = (todayWater?.goal ?: defaultWaterGoal).coerceAtLeast(1)
    val waterFrac by animateFloatAsState(
        targetValue = (glasses.toFloat() / goal.toFloat()).coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "water_bento_ring"
    )

    val sleepHrs = remember(sleepLogs, todayStr) { sleepLogs.filter { it.date == todayStr }.sumOf { it.hoursSlept } }
    val moveMins = remember(exerciseLogs, todayStr) { exerciseLogs.filter { it.date == todayStr }.sumOf { it.durationMinutes } }

    val pendingMeds = remember(tabletReminders, todayStr) {
        tabletReminders
            .filter { !it.completedDatesJson.contains(todayStr) }
            .sortedBy { ReminderReceiver.parseTo24HourTime(it.timeOfDay) ?: "23:59" }
    }
    val nextMed = pendingMeds.firstOrNull()
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    AdaptiveBentoRow(
        spacing = 10.dp,
        first = { mod ->
            // Left Bento Tile: Live Hydration + Sleep/Move Pulse
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = mod
                    .border(1.dp, BrandCyan.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onOpenHealth() }
                    .testTag("dashboard_hydration_tile")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SectionIconBadge(icon = AppSectionIcons.Hydration, tint = BrandCyan, size = 26.dp, isActive = true)
                        Text(
                            text = "HYDRATION",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = BrandCyan,
                            letterSpacing = 0.6.sp,
                            maxLines = 1
                        )
                    }

                    Box(
                        modifier = Modifier
                            .padding(vertical = 8.dp)
                            .size(76.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val sw = 8.dp.toPx()
                            val pad = sw / 2f
                            val sz = Size(size.width - sw, size.height - sw)
                            drawArc(trackColor, 0f, 360f, false, Offset(pad, pad), sz, style = Stroke(sw, cap = StrokeCap.Round))
                            drawArc(BrandCyan, -90f, waterFrac * 360f, false, Offset(pad, pad), sz, style = Stroke(sw, cap = StrokeCap.Round))
                        }
                        CompactChromeScope(maxFontScale = 1.20f) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            ) {
                                AutoFitText(
                                    text = "$glasses/$goal",
                                    maxFontSize = 15.sp,
                                    minFontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "glasses",
                                    fontSize = 9.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 40.dp, minHeight = 40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = glasses > 0) { onAdjustWater(-1) }
                                .testTag("dashboard_water_minus")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(8.dp)) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Remove water glass", modifier = Modifier.size(16.dp))
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = BrandCyan,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onAdjustWater(1) }
                                .testTag("dashboard_water_plus")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                AutoFitText(
                                    text = "+1 Glass",
                                    maxFontSize = 11.sp,
                                    minFontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    Text(
                        text = "Sleep ${String.format(Locale.US, "%.1f", sleepHrs)}h • Move ${moveMins}m",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        },
        second = { mod ->
            // Right Bento Tile: Medicine Schedule + One-Tap Take
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = mod
                    .border(1.dp, BrandGreen.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onOpenHealth() }
                    .testTag("dashboard_medicine_tile")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SectionIconBadge(icon = AppSectionIcons.Medicine, tint = BrandGreen, size = 26.dp, isActive = true)
                        Text(
                            text = "MEDICINE",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = BrandGreen,
                            letterSpacing = 0.6.sp
                        )
                    }
                    if (tabletReminders.isNotEmpty()) {
                        val taken = tabletReminders.size - pendingMeds.size
                        Text(
                            text = "$taken/${tabletReminders.size}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(
                    modifier = Modifier.padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (nextMed != null) {
                        Text(
                            text = nextMed.tabletName,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${nextMed.dosage} • ${nextMed.timeOfDay}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (pendingMeds.size > 1) {
                            Text(
                                text = "+${pendingMeds.size - 1} more due today",
                                fontSize = 10.sp,
                                color = BrandOrange,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        Icon(
                            imageVector = if (tabletReminders.isEmpty()) Icons.Rounded.Medication else Icons.Rounded.CheckCircle,
                            contentDescription = "Medicine status",
                            tint = BrandGreen,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = if (tabletReminders.isEmpty()) "No meds scheduled" else "All doses taken",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (tabletReminders.isEmpty()) "Add reminders in Health" else "100% adherence today",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (nextMed != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BrandGreen,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onTakeMedicine(nextMed) }
                            .testTag("dashboard_medicine_take_btn")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            AutoFitText("Mark Taken", maxFontSize = 11.sp, minFontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onOpenHealth() }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            AutoFitText(
                                text = "Open Health",
                                maxFontSize = 11.sp,
                                minFontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
        }
    )
}

@Composable
fun DashboardActionChecklistCard(
    tasks: List<TaskEntity>,
    habits: List<HabitEntity>,
    todayStr: String,
    onToggleTask: (TaskEntity) -> Unit,
    onPinTask: (TaskEntity) -> Unit,
    onPostponeTask: (TaskEntity) -> Unit,
    onToggleHabit: (HabitEntity) -> Unit,
    onHabitClick: (HabitEntity) -> Unit,
    onAddTask: () -> Unit,
    onAddHabit: () -> Unit,
    onOpenTasksTab: () -> Unit,
    onOpenHabitsTab: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(1) } // 1 = Habits (default), 0 = Tasks
    val dueHabits = remember(habits, todayStr) {
        habits.filter { TrackWiseUtils.shouldShowHabitOnDate(it, todayStr) }
            .sortedWith(compareBy<HabitEntity> { it.daysCompletedJson.contains(todayStr) }.thenByDescending { it.streak })
    }
    val pendingTasks = remember(tasks) {
        tasks.filter { !it.notes.contains("[ARCHIVED]") && !it.completed }
            .sortedWith(
                compareBy<TaskEntity> { !it.notes.contains("[PINNED]") }
                    .thenBy { it.deadline.ifBlank { "9999-12-31" } }
                    .thenBy { it.title }
            )
    }
    val pendingHabitsCount = dueHabits.count { !it.daysCompletedJson.contains(todayStr) }
    val primaryColor = MaterialTheme.colorScheme.primary

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f), RoundedCornerShape(22.dp))
            .testTag("dashboard_action_checklist_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        ChecklistTabPill(
                            label = "Habits ($pendingHabitsCount left)",
                            selected = selectedTab == 1,
                            activeColor = BrandGreen,
                            tag = "dashboard_checklist_habits",
                            onClick = { selectedTab = 1 }
                        )
                        ChecklistTabPill(
                            label = "Tasks (${pendingTasks.size})",
                            selected = selectedTab == 0,
                            activeColor = primaryColor,
                            tag = "dashboard_checklist_tasks",
                            onClick = { selectedTab = 0 }
                        )
                    }
                }

                TextButton(
                    onClick = { if (selectedTab == 0) onOpenTasksTab() else onOpenHabitsTab() },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("See all", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }

            AnimatedContent(targetState = selectedTab, label = "checklist_tab_anim") { tab ->
                if (tab == 0) {
                    if (pendingTasks.isEmpty()) {
                        CompactChecklistEmpty(
                            message = "No pending tasks — enjoy your clear runway!",
                            ctaLabel = "+ New Task",
                            tint = primaryColor,
                            onCta = onAddTask
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            pendingTasks.take(5).forEach { task ->
                                val isPinned = task.notes.contains("[PINNED]")
                                val priColor = when (task.priority.lowercase()) {
                                    "high" -> BrandRose
                                    "medium" -> BrandOrange
                                    else -> BrandCyan
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .border(2.dp, priColor, CircleShape)
                                                .clickable { onToggleTask(task) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (task.completed) {
                                                Icon(Icons.Rounded.Check, contentDescription = "Done", tint = priColor, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = task.title,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val dueText = buildString {
                                                if (task.deadline == todayStr) append("Today")
                                                else if (task.deadline.isNotBlank()) append(task.deadline)
                                                if (!task.dueTime.isNullOrBlank()) append(" • ${task.dueTime}")
                                                else if (!task.reminderTime.isNullOrBlank()) append(" • ${task.reminderTime}")
                                            }.ifBlank { task.project.ifBlank { "Task" } }
                                            Text(
                                                text = dueText,
                                                fontSize = 10.sp,
                                                color = if (task.deadline.isNotBlank() && task.deadline < todayStr) BrandRose else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                        IconButton(
                                            onClick = { onPinTask(task) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PushPin,
                                                contentDescription = if (isPinned) "Unpin task" else "Pin task",
                                                tint = if (isPinned) BrandOrange else MaterialTheme.colorScheme.outline,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onPostponeTask(task) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Schedule,
                                                contentDescription = "Postpone task",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (dueHabits.isEmpty()) {
                        CompactChecklistEmpty(
                            message = "No habits scheduled for today yet.",
                            ctaLabel = "+ Add Habit",
                            tint = BrandGreen,
                            onCta = onAddHabit
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            dueHabits.take(5).forEach { habit ->
                                val isDone = habit.daysCompletedJson.contains(todayStr)
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isDone) BrandGreen.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onHabitClick(habit) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(if (isDone) BrandGreen else Color.Transparent)
                                                .border(2.dp, if (isDone) BrandGreen else MaterialTheme.colorScheme.outline, CircleShape)
                                                .clickable { onToggleHabit(habit) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isDone) {
                                                Icon(Icons.Rounded.Check, contentDescription = "Habit done", tint = Color.White, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = habit.name,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                                                color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = habit.category + (if (!habit.reminderTime.isNullOrBlank()) " • ${habit.reminderTime}" else ""),
                                                fontSize = 10.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                        // Folded Habit Streak Pill (replaces separate Habit Streaks card)
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = if (habit.streak > 0) BrandOrange.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                                    contentDescription = "Streak",
                                                    tint = if (habit.streak > 0) BrandOrange else MaterialTheme.colorScheme.outline,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = "${habit.streak}d",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (habit.streak > 0) BrandOrange else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChecklistTabPill(
    label: String,
    selected: Boolean,
    activeColor: Color,
    tag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) activeColor else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CompactChecklistEmpty(
    message: String,
    ctaLabel: String,
    tint: Color,
    onCta: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = message,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = tint,
            modifier = Modifier
                .padding(start = 8.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onCta)
        ) {
            Text(
                text = ctaLabel,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
fun DashboardFocusTasbihBento(
    analyticsTelemetry: TrackWiseViewModel.AnalyticsTelemetry,
    tasbihZikars: List<TasbihZikarItem>,
    selectedZikarId: String?,
    todayStr: String,
    isMuslim: Boolean,
    onIncrementTasbih: (String) -> Unit,
    onSelectTasbih: (String) -> Unit,
    onOpenFocus: () -> Unit,
    onOpenTasbih: () -> Unit
) {
    val todayFocusMins = remember(analyticsTelemetry, todayStr) {
        analyticsTelemetry.focusSessions.filter { it.date == todayStr }.sumOf { it.minutes }
    }
    val todayFocusCount = remember(analyticsTelemetry, todayStr) {
        analyticsTelemetry.focusSessions.count { it.date == todayStr }
    }
    val primaryColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    AdaptiveBentoRow(
        spacing = 10.dp,
        first = { mod ->
            // Left Tile: Deep Focus Launcher
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = mod
                    .border(1.dp, BrandIndigo.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onOpenFocus() }
                    .testTag("dashboard_focus_tile")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SectionIconBadge(icon = AppSectionIcons.Focus, tint = BrandIndigo, size = 26.dp, isActive = true)
                        Text(
                            text = "DEEP FOCUS",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = BrandIndigo,
                            letterSpacing = 0.6.sp,
                            maxLines = 1
                        )
                    }

                    Column(modifier = Modifier.padding(vertical = 8.dp)) {
                        AutoFitText(
                            text = if (todayFocusMins >= 60) "${todayFocusMins / 60}h ${todayFocusMins % 60}m" else "${todayFocusMins}m",
                            maxFontSize = 24.sp,
                            minFontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (todayFocusCount == 1) "1 session today" else "$todayFocusCount sessions today",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Total: ${analyticsTelemetry.focusMinutesTotal}m logged",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = BrandIndigo,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BrandIndigo,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onOpenFocus() }
                            .testTag("dashboard_start_focus_btn")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            AutoFitText("Start Focus", maxFontSize = 11.sp, minFontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        },
        second = { mod ->
            // Right Tile: Interactive Tasbih (or Weekly Focus Goal for non-Muslim profiles)
            if (isMuslim && tasbihZikars.isNotEmpty()) {
                val activeIdx = remember(tasbihZikars, selectedZikarId) {
                    tasbihZikars.indexOfFirst { it.id == selectedZikarId }.takeIf { it >= 0 } ?: 0
                }
                val active = tasbihZikars[activeIdx]
                val target = active.targetCount.coerceAtLeast(1)
                val ringFrac by animateFloatAsState(
                    targetValue = (active.currentCount.toFloat() / target.toFloat()).coerceIn(0f, 1f),
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                    label = "tasbih_bento_ring"
                )

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = mod
                        .border(1.dp, primaryColor.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onOpenTasbih() }
                        .testTag("dashboard_tasbih_tile")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable {
                                        val prev = (activeIdx - 1 + tasbihZikars.size) % tasbihZikars.size
                                        onSelectTasbih(tasbihZikars[prev].id)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous Zikar", modifier = Modifier.size(16.dp))
                            }
                            Text(
                                text = active.displayTitle(),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 4.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable {
                                        val next = (activeIdx + 1) % tasbihZikars.size
                                        onSelectTasbih(tasbihZikars[next].id)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.ChevronRight, contentDescription = "Next Zikar", modifier = Modifier.size(16.dp))
                            }
                        }

                        Box(
                            modifier = Modifier
                                .padding(vertical = 6.dp)
                                .size(70.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val sw = 7.dp.toPx()
                                val pad = sw / 2f
                                val sz = Size(size.width - sw, size.height - sw)
                                drawArc(trackColor, 0f, 360f, false, Offset(pad, pad), sz, style = Stroke(sw, cap = StrokeCap.Round))
                                drawArc(
                                    if (active.currentCount >= target) BrandGreen else primaryColor,
                                    -90f,
                                    ringFrac * 360f,
                                    false,
                                    Offset(pad, pad),
                                    sz,
                                    style = Stroke(sw, cap = StrokeCap.Round)
                                )
                            }
                            CompactChromeScope(maxFontScale = 1.18f) {
                                AutoFitText(
                                    text = "${active.currentCount}/$target",
                                    maxFontSize = 12.sp,
                                    minFontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = primaryColor,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onIncrementTasbih(active.id) }
                                .testTag("dashboard_tasbih_tap_btn")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                AutoFitText("+1 Tap", maxFontSize = 11.sp, minFontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                }
            } else {
                val todayTaps = analyticsTelemetry.dailyTasbihTaps[todayStr] ?: 0
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = mod
                        .border(1.dp, primaryColor.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onOpenFocus() }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SectionIconBadge(icon = AppSectionIcons.Analytics, tint = primaryColor, size = 26.dp, isActive = true)
                            Text("MOMENTUM", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = primaryColor, maxLines = 1)
                        }
                        Column(modifier = Modifier.padding(vertical = 8.dp)) {
                            AutoFitText(
                                text = "${analyticsTelemetry.focusSessionsTotal}",
                                maxFontSize = 24.sp,
                                minFontSize = 15.sp,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "deep sessions logged",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (todayTaps > 0) {
                                Text("$todayTaps taps today", fontSize = 10.sp, color = primaryColor)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onOpenFocus() }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                AutoFitText("Open Timer", maxFontSize = 11.sp, minFontSize = 9.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }
        }
    )
}

@Composable
fun DashboardOccasionsNotesBento(
    birthdays: List<BirthdayEntity>,
    notes: List<NoteEntity>,
    onOpenOccasions: () -> Unit,
    onOpenNotes: () -> Unit
) {
    val upcoming30d = remember(birthdays) {
        birthdays
            .map { it to TrackWiseUtils.getDaysUntil(it) }
            .filter { it.second in 0..30 }
            .sortedBy { it.second }
            .take(3)
    }
    val topNotes = remember(notes) {
        notes.sortedWith(compareByDescending<NoteEntity> { it.isPinned }.thenByDescending { it.updatedAt }).take(2)
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f), RoundedCornerShape(22.dp))
            .testTag("dashboard_occasions_notes_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Occasions 30-day section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onOpenOccasions() },
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionIconBadge(icon = AppSectionIcons.Countdown, tint = BrandOrange, size = 26.dp, isActive = true)
                        Text(
                            text = "UPCOMING (NEXT 30 DAYS)",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = BrandOrange,
                            letterSpacing = 0.7.sp
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Open Occasions", tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(18.dp))
                }
                if (upcoming30d.isEmpty()) {
                    Text(
                        text = "No occasions in the next 30 days — tap to add birthdays or countdowns.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    upcoming30d.forEach { (bday, days) ->
                        val badgeColor = if (days <= 2) BrandRose else BrandOrange
                        val badgeLabel = when (days) {
                            0 -> "TODAY"
                            1 -> "1 DAY"
                            else -> "${days}d"
                        }
                        val iconTint = resolveOccasionAccentColor(bday, badgeColor)
                        val cleanCategory = bday.category.split("|").firstOrNull()?.trim()?.takeIf { it.isNotBlank() } ?: "Occasion"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(iconTint.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                HabitIconView(
                                    icon = resolveOccasionIconKey(bday),
                                    tint = iconTint,
                                    size = 15.dp
                                )
                            }
                            Surface(shape = RoundedCornerShape(8.dp), color = badgeColor) {
                                Text(
                                    text = badgeLabel,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                text = bday.name,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = cleanCategory,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

            // Pinned & Recent Notes section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onOpenNotes() },
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionIconBadge(icon = AppSectionIcons.Notes, tint = BrandPink, size = 26.dp, isActive = true)
                        Text(
                            text = "PINNED & RECENT NOTES",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = BrandPink,
                            letterSpacing = 0.7.sp
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Open Notes", tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(18.dp))
                }
                if (topNotes.isEmpty()) {
                    Text(
                        text = "No notes saved yet — capture quick ideas with + Note above.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    topNotes.forEach { note ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    if (note.isPinned) {
                                        Icon(Icons.Rounded.PushPin, contentDescription = "Pinned", tint = BrandOrange, modifier = Modifier.size(13.dp))
                                    }
                                    Text(
                                        text = note.title.ifBlank { "Untitled Note" },
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = note.content.replace("\n", " ").trim().ifBlank { "Tap to view or edit" },
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DashboardHabitBreakersCompactCard(
    badHabits: List<TrackWiseViewModel.BadHabitSpec>,
    onOpenHabitBreaker: () -> Unit
) {
    if (badHabits.isEmpty()) return
    val topBreakers = remember(badHabits) { badHabits.sortedByDescending { it.avoidCount }.take(3) }
    val totalDefended = remember(badHabits) { badHabits.sumOf { it.avoidCount } }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BrandRose.copy(alpha = 0.22f), RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .clickable { onOpenHabitBreaker() }
            .testTag("dashboard_habit_breakers_compact")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionIconBadge(icon = AppSectionIcons.HabitBreaker, tint = BrandRose, size = 28.dp, isActive = true)
                    Text(
                        text = "HABIT BREAKER DEFENSE",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = BrandRose,
                        letterSpacing = 0.7.sp
                    )
                }
                Text(
                    text = "$totalDefended urges resisted",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = BrandGreen
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                topBreakers.forEach { b ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                            Text(
                                text = b.name,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${b.avoidCount} saved • ${b.logs.size} slips",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DashboardAchievementsBanner(
    allAchievements: List<AchievementItemSpec>,
    onOpenAchievementsSheet: () -> Unit
) {
    val unlocked = remember(allAchievements) { allAchievements.count { it.progress >= it.target } }
    val total = allAchievements.size.coerceAtLeast(1)
    val nextClosest = remember(allAchievements) {
        allAchievements
            .filter { it.progress < it.target && !it.isSecret }
            .maxByOrNull { it.progress.toFloat() / it.target.coerceAtLeast(1).toFloat() }
    }
    val progressFrac = unlocked.toFloat() / total.toFloat()

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BrandOrange.copy(alpha = 0.28f), RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .clickable { onOpenAchievementsSheet() }
            .testTag("dashboard_achievements_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionIconBadge(icon = AppSectionIcons.Social, tint = BrandOrange, size = 38.dp, isActive = true)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Achievements Hall",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$unlocked / ${allAchievements.size} Unlocked",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = BrandOrange
                    )
                }
                LinearProgressIndicator(
                    progress = { progressFrac.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = BrandOrange,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                if (nextClosest != null) {
                    val pct = (nextClosest.progress * 100 / nextClosest.target.coerceAtLeast(1)).coerceIn(0, 99)
                    Text(
                        text = "Closest next: ${nextClosest.title} ($pct%) • Tap to view all",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = "Open Achievements Hall", tint = MaterialTheme.colorScheme.outline)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardCustomizerSheet(
    hiddenCards: Set<String>,
    onToggleCard: (String) -> Unit,
    onResetDefaults: () -> Unit,
    onDismiss: () -> Unit
) {
    val catalog = remember { getDashboardCardCatalog() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val visibleCount = catalog.count { it.id !in hiddenCards }
    val essentialIds = remember {
        setOf(
            DashboardCardId.QUICK_CAPTURE,
            DashboardCardId.READINESS_HERO,
            DashboardCardId.RISK_WATCH,
            DashboardCardId.HEALTH_MEDICINE,
            DashboardCardId.ACTION_CHECKLIST
        )
    }
    val isAllShown = hiddenCards.isEmpty()
    val isFocusedPreset = remember(hiddenCards, catalog, essentialIds) {
        val visibleIds = catalog.map { it.id }.filterNot { it in hiddenCards }.toSet()
        visibleIds == essentialIds
    }
    val primary = MaterialTheme.colorScheme.primary

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.84f)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // --- Pinned Header ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Customize Dashboard",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = primary.copy(alpha = 0.13f)
                        ) {
                            Text(
                                text = "$visibleCount/${catalog.size}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "Choose which Bento cards appear on your home screen",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("dashboard_customizer_close")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close customizer",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // --- Quick Layout Presets Row ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = onResetDefaults,
                    shape = RoundedCornerShape(14.dp),
                    color = if (isAllShown) primary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(
                        width = if (isAllShown) 1.5.dp else 1.dp,
                        color = if (isAllShown) primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .testTag("dashboard_customizer_reset")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GridView,
                            contentDescription = null,
                            tint = if (isAllShown) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Show All",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isAllShown) primary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    onClick = {
                        catalog.forEach { card ->
                            val shouldBeHidden = card.id !in essentialIds
                            val isCurrentlyHidden = card.id in hiddenCards
                            if (shouldBeHidden != isCurrentlyHidden) {
                                onToggleCard(card.id)
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isFocusedPreset) BrandGreen.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(
                        width = if (isFocusedPreset) 1.5.dp else 1.dp,
                        color = if (isFocusedPreset) BrandGreen else MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .testTag("dashboard_customizer_focused_preset")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = if (isFocusedPreset) BrandGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Essential 5",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isFocusedPreset) BrandGreen else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))

            // --- Scrollable Bento Cards List ---
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                items(catalog, key = { it.id }) { card ->
                    val isVisible = !hiddenCards.contains(card.id)
                    Surface(
                        onClick = { onToggleCard(card.id) },
                        shape = RoundedCornerShape(18.dp),
                        color = if (isVisible) {
                            card.tint.copy(alpha = 0.08f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isVisible) {
                                card.tint.copy(alpha = 0.30f)
                            } else {
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 68.dp)
                            .testTag("card_row_${card.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SectionIconBadge(
                                icon = card.icon,
                                tint = card.tint,
                                size = 38.dp,
                                isActive = isVisible
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = card.title,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isVisible) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (isVisible) {
                                            card.tint.copy(alpha = 0.15f)
                                        } else {
                                            MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)
                                        }
                                    ) {
                                        Text(
                                            text = if (isVisible) "Shown" else "Hidden",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isVisible) card.tint else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            maxLines = 1
                                        )
                                    }
                                }
                                Text(
                                    text = card.subtitle,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (isVisible) 0.9f else 0.6f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Switch(
                                checked = isVisible,
                                onCheckedChange = { onToggleCard(card.id) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = card.tint,
                                    uncheckedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                ),
                                modifier = Modifier.testTag("toggle_card_${card.id}")
                            )
                        }
                    }
                }
            }

            // --- Pinned Done Footer ---
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .heightIn(min = 50.dp)
                    .testTag("dashboard_customizer_done")
            ) {
                Text(
                    text = "Done ($visibleCount Active)",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
            }
        }
    }
}
