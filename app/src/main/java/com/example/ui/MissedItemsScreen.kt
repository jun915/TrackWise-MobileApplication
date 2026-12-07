package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.HabitEntity
import com.example.data.TabletReminderEntity
import com.example.data.TaskEntity
import com.example.data.WishItemEntity
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.BrandViolet
import com.example.utils.TrackWiseUtils
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MissedItemsScreen(
    viewModel: TrackWiseViewModel,
    onBack: () -> Unit
) {
    val habits by viewModel.allHabits.collectAsState()
    val tasks by viewModel.allTasks.collectAsState()
    val wishlist by viewModel.allWishlist.collectAsState()
    val tablets by viewModel.tabletReminders.collectAsState()

    var selectedTab by remember { mutableStateOf(0) }
    val tabTitles = listOf("Habits 🔄", "Tasks 📋", "Wishlist 🌟", "Tablets 💊")

    // Generate past 10 days descending (excluding today)
    val past10Days = remember {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val list = mutableListOf<String>()
        val cal = Calendar.getInstance()
        for (i in 1..10) {
            cal.add(Calendar.DAY_OF_YEAR, -1)
            list.add(sdf.format(cal.time))
        }
        list
    }

    // Process habits
    val missedHabits = remember(habits, past10Days) {
        val list = mutableListOf<Pair<HabitEntity, String>>() // Pair of Habit and Date
        past10Days.forEach { date ->
            habits.forEach { habit ->
                val isScheduled = TrackWiseUtils.shouldShowHabitOnDate(habit, date)
                val completedDates = TrackWiseUtils.deserializeStringList(habit.daysCompletedJson)
                val isCompleted = TrackWiseUtils.isHabitCompletedOnDate(habit, completedDates, date)
                if (isScheduled && !isCompleted) {
                    list.add(Pair(habit, date))
                }
            }
        }
        list.groupBy { it.second } // Grouped by date descending
    }

    // Process tasks (deadlines in the past 10 days, not completed)
    val missedTasks = remember(tasks, past10Days) {
        tasks.filter { !it.completed && past10Days.contains(it.deadline) }
            .groupBy { it.deadline }
    }

    // Process wishlist (reminders in the past 10 days, not purchased)
    val missedWishlist = remember(wishlist, past10Days) {
        wishlist.filter { !it.purchased && !it.reminderDate.isNullOrBlank() && past10Days.contains(it.reminderDate) }
            .groupBy { it.reminderDate ?: "" }
    }

    // Process tablets (not taken in the past 10 days)
    val missedTablets = remember(tablets, past10Days) {
        val list = mutableListOf<Pair<TabletReminderEntity, String>>()
        past10Days.forEach { date ->
            tablets.forEach { tablet ->
                if (tablet.scheduleType != "As Needed") {
                    val completedDates = try {
                        val array = org.json.JSONArray(tablet.completedDatesJson)
                        val res = mutableListOf<String>()
                        for (i in 0 until array.length()) {
                            res.add(array.getString(i))
                        }
                        res
                    } catch (e: Exception) {
                        emptyList<String>()
                    }
                    if (!completedDates.contains(date)) {
                        list.add(Pair(tablet, date))
                    }
                }
            }
        }
        list.groupBy { it.second }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Missed & Undone Items",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                        Text(
                            text = "Catch up on items from the last 10 days",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("missed_back_button")
                    ) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Elegant scrolling TabRow
            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 16.dp,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = BrandViolet,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = BrandViolet
                    )
                }
            ) {
                tabTitles.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = {
                            Text(
                                text = title,
                                fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal,
                                color = if (selectedTab == index) BrandViolet else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                            )
                        },
                        modifier = Modifier.testTag("missed_tab_$index")
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                when (selectedTab) {
                    0 -> MissedHabitsList(
                        groupedHabits = missedHabits,
                        onComplete = { habit, date ->
                            viewModel.toggleHabitForPastDate(habit, date)
                        },
                        onIncrementGoal = { habit, date ->
                            viewModel.incrementHabitForPastDate(habit, date)
                        },
                        onDecrementGoal = { habit, date ->
                            viewModel.decrementHabitForPastDate(habit, date)
                        }
                    )
                    1 -> MissedTasksList(
                        groupedTasks = missedTasks,
                        onComplete = { task ->
                            viewModel.toggleTaskCompletion(task)
                        }
                    )
                    2 -> MissedWishlistList(
                        groupedWishlist = missedWishlist,
                        onComplete = { item ->
                            viewModel.toggleWishPurchased(item)
                        }
                    )
                    3 -> MissedTabletsList(
                        groupedTablets = missedTablets,
                        onComplete = { tablet, date ->
                            viewModel.toggleTabletTaken(tablet, date)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun MissedHabitsList(
    groupedHabits: Map<String, List<Pair<HabitEntity, String>>>,
    onComplete: (HabitEntity, String) -> Unit,
    onIncrementGoal: (HabitEntity, String) -> Unit,
    onDecrementGoal: (HabitEntity, String) -> Unit
) {
    if (groupedHabits.isEmpty()) {
        EmptyCatchUpState("No missed habits! You're fully consistent. ✨")
        return
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        groupedHabits.forEach { (date, pairs) ->
            item {
                DateHeader(date = date)
            }
            items(pairs, key = { (habit, itemDate) -> "${habit.id}_$itemDate" }) { (habit, itemDate) ->
                val hasGoal = habit.isMultipleTimesPerDay
                if (hasGoal) {
                    val completedDates = remember(habit.daysCompletedJson) {
                        TrackWiseUtils.deserializeStringList(habit.daysCompletedJson)
                    }
                    val completedCount = completedDates.count { it == itemDate }
                    MissedGoalHabitCard(
                        habit = habit,
                        completedCount = completedCount,
                        targetCount = habit.multipleTimesTarget.coerceAtLeast(1),
                        onIncrement = { onIncrementGoal(habit, itemDate) },
                        onDecrement = { onDecrementGoal(habit, itemDate) },
                        testTagPrefix = "missed_goal_habit_${habit.id}_$itemDate"
                    )
                } else {
                    MissedItemCard(
                        title = habit.name,
                        subtitle = "Category: ${habit.category.replaceFirstChar { it.uppercase() }}",
                        info = "Time: ${habit.reminderTime ?: "Not Set"}",
                        icon = Icons.Default.CheckCircle,
                        tint = BrandViolet,
                        onAction = { onComplete(habit, itemDate) },
                        testTag = "complete_missed_habit_${habit.id}_$itemDate"
                    )
                }
            }
        }
    }
}

@Composable
fun MissedGoalHabitCard(
    habit: HabitEntity,
    completedCount: Int,
    targetCount: Int,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    testTagPrefix: String
) {
    val progress = (completedCount.toFloat() / targetCount.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(BrandOrange.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        HabitIconView(
                            icon = habit.icon,
                            tint = BrandOrange,
                            size = 22.dp
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Text(
                            text = "${habit.name} ($completedCount/$targetCount)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Category: ${habit.category.replaceFirstChar { it.uppercase() }}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "🎯 Goal: $completedCount / $targetCount • Time: ${habit.reminderTime ?: "Not Set"}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = BrandOrange,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Goal step controls (- count +)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(BrandOrange.copy(alpha = 0.12f))
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    IconButton(
                        onClick = onDecrement,
                        enabled = completedCount > 0,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("${testTagPrefix}_dec")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = "Decrease goal progress",
                            tint = if (completedCount > 0) BrandOrange else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Text(
                        text = "$completedCount/$targetCount",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = BrandOrange
                    )

                    IconButton(
                        onClick = onIncrement,
                        enabled = completedCount < targetCount,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("${testTagPrefix}_inc")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Increase goal progress",
                            tint = if (completedCount < targetCount) BrandOrange else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = BrandOrange,
                trackColor = BrandOrange.copy(alpha = 0.15f)
            )
        }
    }
}

@Composable
fun MissedTasksList(
    groupedTasks: Map<String, List<TaskEntity>>,
    onComplete: (TaskEntity) -> Unit
) {
    if (groupedTasks.isEmpty()) {
        EmptyCatchUpState("No undone tasks with past deadlines! Great job. 🎉")
        return
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        groupedTasks.forEach { (date, tasks) ->
            item {
                DateHeader(date = date)
            }
            items(tasks) { task ->
                val priorityColor = when (task.priority.lowercase()) {
                    "high" -> Color(0xFFD32F2F)
                    "medium" -> Color(0xFFF57C00)
                    else -> Color(0xFF388E3C)
                }
                MissedItemCard(
                    title = task.title,
                    subtitle = "Priority: ${task.priority.replaceFirstChar { it.uppercase() }}",
                    info = "Goal Points: ${task.points} XP",
                    icon = Icons.Default.Done,
                    tint = priorityColor,
                    onAction = { onComplete(task) },
                    testTag = "complete_missed_task_${task.id}"
                )
            }
        }
    }
}

@Composable
fun MissedWishlistList(
    groupedWishlist: Map<String, List<WishItemEntity>>,
    onComplete: (WishItemEntity) -> Unit
) {
    if (groupedWishlist.isEmpty()) {
        EmptyCatchUpState("No missed wishlist reminders! All items are active. 🌟")
        return
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        groupedWishlist.forEach { (date, items) ->
            item {
                DateHeader(date = date)
            }
            items(items) { item ->
                MissedItemCard(
                    title = item.title,
                    subtitle = "Priority: ${item.priority.replaceFirstChar { it.uppercase() }}",
                    info = "Price: $${item.price}",
                    icon = Icons.Default.ShoppingCart,
                    tint = BrandViolet,
                    onAction = { onComplete(item) },
                    testTag = "complete_missed_wish_${item.id}"
                )
            }
        }
    }
}

@Composable
fun MissedTabletsList(
    groupedTablets: Map<String, List<Pair<TabletReminderEntity, String>>>,
    onComplete: (TabletReminderEntity, String) -> Unit
) {
    if (groupedTablets.isEmpty()) {
        EmptyCatchUpState("No missed tablets! Keeping up with health perfectly. 💊")
        return
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        groupedTablets.forEach { (date, pairs) ->
            item {
                DateHeader(date = date)
            }
            items(pairs) { (tablet, date) ->
                MissedItemCard(
                    title = tablet.tabletName,
                    subtitle = "Dosage: ${tablet.dosage}",
                    info = "Time: ${tablet.timeOfDay}",
                    icon = Icons.Default.MedicalServices,
                    tint = Color(0xFFE91E63),
                    onAction = { onComplete(tablet, date) },
                    testTag = "complete_missed_tablet_${tablet.id}_$date"
                )
            }
        }
    }
}

@Composable
fun DateHeader(date: String) {
    val formattedDate = remember(date) {
        try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val parsed = sdf.parse(date)
            if (parsed != null) {
                val today = Calendar.getInstance()
                val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
                val check = Calendar.getInstance().apply { time = parsed }

                when {
                    today.get(Calendar.YEAR) == check.get(Calendar.YEAR) &&
                            today.get(Calendar.DAY_OF_YEAR) == check.get(Calendar.DAY_OF_YEAR) -> "Today"
                    yesterday.get(Calendar.YEAR) == check.get(Calendar.YEAR) &&
                            yesterday.get(Calendar.DAY_OF_YEAR) == check.get(Calendar.DAY_OF_YEAR) -> "Yesterday"
                    else -> SimpleDateFormat("EEEE, d MMMM yyyy", Locale.US).format(parsed)
                }
            } else {
                date
            }
        } catch (e: Exception) {
            date
        }
    }

    Text(
        text = formattedDate,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(vertical = 4.dp)
    )
}

@Composable
fun MissedItemCard(
    title: String,
    subtitle: String,
    info: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onAction: () -> Unit,
    testTag: String
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(tint.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = info,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                }
            }

            Button(
                onClick = onAction,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = tint
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier
                    .testTag(testTag)
                    .padding(start = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = "Mark done",
                        modifier = Modifier.size(16.dp),
                        tint = Color.White
                    )
                    Text(
                        text = "Done",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyCatchUpState(message: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = BrandViolet.copy(alpha = 0.5f),
            modifier = Modifier.size(72.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = message,
            fontWeight = FontWeight.Medium,
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}
