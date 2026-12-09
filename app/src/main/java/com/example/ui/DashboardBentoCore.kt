package com.example.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.theme.*
import com.example.utils.TrackWiseUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

object DashboardCardId {
    const val QUICK_CAPTURE = "quick_capture"
    const val READINESS_HERO = "readiness_hero"
    const val RISK_WATCH = "risk_watch"
    const val ATTENTION_NOW = "attention_now"
    const val MONEY_MARKETS = "money_markets"
    const val HEALTH_MEDICINE = "health_medicine"
    const val ACTION_CHECKLIST = "action_checklist"
    const val FOCUS_TASBIH = "focus_tasbih"
    const val OCCASIONS_NOTES = "occasions_notes"
    const val HABIT_BREAKERS = "habit_breakers"
    const val ACHIEVEMENTS_BANNER = "achievements_banner"
}

data class DashboardCardMeta(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tint: Color
)

fun getDashboardCardCatalog(): List<DashboardCardMeta> = listOf(
    DashboardCardMeta(DashboardCardId.QUICK_CAPTURE, "Quick Capture Bar", "One-tap + Task, Spend, Habit, Note", Icons.Rounded.AddCircle, BrandViolet),
    DashboardCardMeta(DashboardCardId.READINESS_HERO, "Readiness Hero", "Daily score ring, Level & XP, streak", AppSectionIcons.Dashboard, BrandViolet),
    DashboardCardMeta(DashboardCardId.RISK_WATCH, "Risk Watch", "Top risk item per section with quick fixes", Icons.Rounded.ReportProblem, BrandRose),
    DashboardCardMeta(DashboardCardId.ATTENTION_NOW, "Attention Now", "Overdue tasks, due meds & T+1/T+2 alerts", AppSectionIcons.MissedItems, BrandRose),
    DashboardCardMeta(DashboardCardId.MONEY_MARKETS, "Money & Markets", "Cash flow & Stock P&L with timeframes", AppSectionIcons.Finance, BrandGreen),
    DashboardCardMeta(DashboardCardId.HEALTH_MEDICINE, "Hydration & Medicine", "Water ring, medicine take & sleep pulse", AppSectionIcons.Hydration, BrandCyan),
    DashboardCardMeta(DashboardCardId.ACTION_CHECKLIST, "Tasks & Habits Checklist", "Inline check-offs with habit streak pills", AppSectionIcons.Tasks, BrandIndigo),
    DashboardCardMeta(DashboardCardId.FOCUS_TASBIH, "Focus & Tasbih Pulse", "Deep-work stats & live Tasbih tapper", AppSectionIcons.Focus, BrandViolet),
    DashboardCardMeta(DashboardCardId.OCCASIONS_NOTES, "Occasions & Pinned Notes", "30-day countdowns & pinned notes", AppSectionIcons.Countdown, BrandOrange),
    DashboardCardMeta(DashboardCardId.HABIT_BREAKERS, "Habit Breakers Defense", "Active clean streaks & self-control", AppSectionIcons.HabitBreaker, BrandRose),
    DashboardCardMeta(DashboardCardId.ACHIEVEMENTS_BANNER, "Achievements Banner", "Progress summary with full badge sheet", AppSectionIcons.Social, BrandOrange)
)

enum class DashboardTimeframe(val label: String) {
    TODAY("Today"),
    WEEK_7D("7D"),
    MONTH_30D("Month")
}

internal fun formatCompactRupee(amount: Double, includeSign: Boolean = false): String {
    val sign = when {
        amount < 0 -> "-"
        includeSign && amount > 0 -> "+"
        else -> ""
    }
    val a = abs(amount)
    return when {
        a >= 10_000_000.0 -> String.format(Locale.US, "%s₹%.1fCr", sign, a / 10_000_000.0)
        a >= 100_000.0 -> String.format(Locale.US, "%s₹%.1fL", sign, a / 100_000.0)
        a >= 10_000.0 -> String.format(Locale.US, "%s₹%.1fk", sign, a / 1_000.0)
        else -> String.format(Locale.US, "%s₹%,d", sign, a.roundToInt())
    }
}

internal fun isDateInTimeframe(dateStr: String, timeframe: DashboardTimeframe, todayStr: String): Boolean {
    if (dateStr.length < 10) return false
    val clean = dateStr.take(10)
    return when (timeframe) {
        DashboardTimeframe.TODAY -> clean == todayStr
        DashboardTimeframe.WEEK_7D -> {
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -6) }
            val start = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
            clean in start..todayStr
        }
        DashboardTimeframe.MONTH_30D -> clean.startsWith(todayStr.take(7))
    }
}

@Composable
internal fun DashboardTimeframeSelector(
    selected: DashboardTimeframe,
    onSelect: (DashboardTimeframe) -> Unit,
    modifier: Modifier = Modifier
) {
    CompactChromeScope(maxFontScale = 1.18f) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            modifier = modifier
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DashboardTimeframe.entries.forEach { tf ->
                    val isSelected = tf == selected
                    val bg by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                        label = "tf_bg"
                    )
                    val fg by animateColorAsState(
                        targetValue = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        label = "tf_fg"
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(bg)
                            .clickable { onSelect(tf) }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tf.label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = fg,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DashboardGreetingHeader(
    userName: String,
    religion: String?,
    todayStr: String,
    hiddenCount: Int,
    onOpenCustomize: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenHijri: () -> Unit
) {
    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }
    val dateFormatter = remember { SimpleDateFormat("EEE, dd MMM • hh:mm a", Locale.US) }
    var liveDate by remember { mutableStateOf(dateFormatter.format(Date())) }
    LaunchedEffect(Unit) {
        while (true) {
            liveDate = dateFormatter.format(Date())
            kotlinx.coroutines.delay(30_000L)
        }
    }

    val isMuslim = remember(religion) {
        val r = religion?.lowercase(Locale.ROOT) ?: ""
        r.contains("muslim") || r.contains("islam")
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$greeting, $userName",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier
                        .padding(top = 3.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpenCalendar() },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = "Current date and time",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = liveDate,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Customize Dashboard button (48dp touch target)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                        RoundedCornerShape(14.dp)
                    )
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onOpenCustomize() }
                    .testTag("dashboard_customize_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Customize dashboard cards",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (hiddenCount > 0) "Cards (-$hiddenCount)" else "Customize",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Compact single-line cultural pill (replaces 3 redundant text lines)
        if (isMuslim) {
            val allahNameObj = remember(todayStr) { TrackWiseUtils.getAllahNameForDate(todayStr) }
            val hijriInfo = remember(todayStr) { TrackWiseUtils.getHijriInfo(todayStr) }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = BrandOrange.copy(alpha = 0.10f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, BrandOrange.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onOpenHijri() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Daily Name of Allah",
                            tint = BrandOrange,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${allahNameObj.ar} • ${allahNameObj.en} (${allahNameObj.meaning})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${hijriInfo.day} ${hijriInfo.monthNameUr}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = BrandOrange,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
        } else if (religion?.lowercase(Locale.ROOT)?.contains("hindu") == true) {
            val hinduInfo = remember(todayStr) { TrackWiseUtils.getHinduCalendarInfo(todayStr) }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = BrandOrange.copy(alpha = 0.10f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, BrandOrange.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onOpenCalendar() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Hindu Calendar",
                            tint = BrandOrange,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "VS ${hinduInfo.vsYear}, ${hinduInfo.vsMonth} • ${hinduInfo.tithi}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${hinduInfo.paksha} Paksha",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = BrandOrange,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun DashboardQuickCaptureBar(
    onAddTask: () -> Unit,
    onAddExpense: () -> Unit,
    onAddHabit: () -> Unit,
    onAddNote: () -> Unit
) {
    val isLargeFont = LocalIsLargeFont.current
    if (isLargeFont) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickCapturePill("+ Task", AppSectionIcons.Tasks, MaterialTheme.colorScheme.primary, "quick_capture_task", onAddTask)
            QuickCapturePill("+ Spend", AppSectionIcons.Finance, BrandGreen, "quick_capture_expense", onAddExpense)
            QuickCapturePill("+ Habit", AppSectionIcons.Habits, BrandPink, "quick_capture_habit", onAddHabit)
            QuickCapturePill("+ Note", AppSectionIcons.Notes, BrandOrange, "quick_capture_note", onAddNote)
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickCapturePill("+ Task", AppSectionIcons.Tasks, MaterialTheme.colorScheme.primary, "quick_capture_task", onAddTask, Modifier.weight(1f))
            QuickCapturePill("+ Spend", AppSectionIcons.Finance, BrandGreen, "quick_capture_expense", onAddExpense, Modifier.weight(1f))
            QuickCapturePill("+ Habit", AppSectionIcons.Habits, BrandPink, "quick_capture_habit", onAddHabit, Modifier.weight(1f))
            QuickCapturePill("+ Note", AppSectionIcons.Notes, BrandOrange, "quick_capture_note", onAddNote, Modifier.weight(1f))
        }
    }
}

@Composable
private fun QuickCapturePill(
    label: String,
    icon: ImageVector,
    tint: Color,
    testTagName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .heightIn(min = 48.dp)
            .border(1.dp, tint.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTagName)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun DashboardReadinessHeroCard(
    allTasks: List<TaskEntity>,
    allHabits: List<HabitEntity>,
    waterLogs: List<WaterLogEntity>,
    streakHistory: List<StreakHistoryEntity>,
    todayScore: Int,
    todayStr: String,
    waterGoalDefault: Int,
    timeframe: DashboardTimeframe,
    onTimeframeChange: (DashboardTimeframe) -> Unit,
    onOpenAnalytics: () -> Unit
) {
    // Unified XP, Level & Streak (replaces separate XP Card + 4 Stat Tiles + Daily Scores)
    val totalXP = remember(streakHistory, todayScore) { streakHistory.sumOf { it.score } + todayScore }
    val userLevel = (totalXP / 1000) + 1
    val levelXP = totalXP % 1000
    val levelTitle = remember(userLevel) { getLevelTitle(userLevel) }
    val bestStreak = remember(allHabits) { allHabits.maxOfOrNull { it.streak } ?: 0 }

    // Timeframe-aware readiness computation
    val metrics = remember(allTasks, allHabits, waterLogs, timeframe, todayStr, waterGoalDefault) {
        val activeTasks = allTasks.filter { !it.notes.contains("[ARCHIVED]") }
        val scopedTasks = when (timeframe) {
            DashboardTimeframe.TODAY -> activeTasks.filter { TrackWiseUtils.shouldShowTaskOnDate(it, todayStr) || it.deadline == todayStr }
            DashboardTimeframe.WEEK_7D -> activeTasks.filter {
                isDateInTimeframe(it.deadline, timeframe, todayStr) ||
                    (it.completedAt != null && isDateInTimeframe(it.completedAt, timeframe, todayStr))
            }
            DashboardTimeframe.MONTH_30D -> activeTasks.filter {
                it.deadline.startsWith(todayStr.take(7)) ||
                    (it.completedAt?.startsWith(todayStr.take(7)) == true)
            }
        }
        val tasksDone = scopedTasks.count { it.completed }
        val tasksTotal = scopedTasks.size
        val taskRate = if (tasksTotal > 0) tasksDone.toFloat() / tasksTotal else 1f

        val daysCount = when (timeframe) {
            DashboardTimeframe.TODAY -> 1
            DashboardTimeframe.WEEK_7D -> 7
            DashboardTimeframe.MONTH_30D -> Calendar.getInstance().get(Calendar.DAY_OF_MONTH).coerceIn(1, 31)
        }
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        var habitDueSum = 0
        var habitDoneSum = 0
        for (offset in 0 until daysCount) {
            val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -offset) }
            val d = fmt.format(c.time)
            val due = allHabits.filter { TrackWiseUtils.shouldShowHabitOnDate(it, d) }
            habitDueSum += due.size
            habitDoneSum += due.count { it.daysCompletedJson.contains(d) }
        }
        val habitRate = if (habitDueSum > 0) habitDoneSum.toFloat() / habitDueSum else 1f

        val scopedWater = waterLogs.filter { isDateInTimeframe(it.date, timeframe, todayStr) }
        val todayWater = waterLogs.find { it.date == todayStr }
        val waterGlasses = if (timeframe == DashboardTimeframe.TODAY) (todayWater?.glasses ?: 0) else scopedWater.sumOf { it.glasses }
        val waterTarget = if (timeframe == DashboardTimeframe.TODAY) {
            (todayWater?.goal ?: waterGoalDefault).coerceAtLeast(1)
        } else {
            (daysCount * waterGoalDefault).coerceAtLeast(1)
        }
        val waterRate = (waterGlasses.toFloat() / waterTarget.toFloat()).coerceIn(0f, 1f)

        val components = buildList {
            if (tasksTotal > 0) add(taskRate)
            if (habitDueSum > 0) add(habitRate)
            add(waterRate)
        }
        val combinedScore = if (components.isNotEmpty()) (components.average().toFloat()).coerceIn(0f, 1f) else 0f
        ReadinessSnapshot(
            score = combinedScore,
            tasksDone = tasksDone,
            tasksTotal = tasksTotal,
            habitsDone = habitDoneSum,
            habitsTotal = habitDueSum,
            waterGlasses = waterGlasses,
            waterTarget = waterTarget
        )
    }

    val animatedProgress by animateFloatAsState(
        targetValue = metrics.score,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "readiness_ring"
    )
    val primaryColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, primaryColor.copy(alpha = 0.28f), RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp))
            .clickable { onOpenAnalytics() }
            .testTag("dashboard_readiness_hero")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            primaryColor.copy(alpha = 0.12f),
                            MaterialTheme.colorScheme.surface,
                            BrandCyan.copy(alpha = 0.06f)
                        )
                    )
                )
                .padding(16.dp)
        ) {
            val isLargeFont = LocalIsLargeFont.current
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (isLargeFont) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SectionIconBadge(icon = AppSectionIcons.Dashboard, tint = primaryColor, size = 32.dp, isActive = true)
                            Column {
                                Text(
                                    text = "DAILY READINESS",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = primaryColor,
                                    letterSpacing = 0.8.sp
                                )
                                Text(
                                    text = "Lvl $userLevel • $levelTitle",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        DashboardTimeframeSelector(
                            selected = timeframe,
                            onSelect = onTimeframeChange
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SectionIconBadge(icon = AppSectionIcons.Dashboard, tint = primaryColor, size = 32.dp, isActive = true)
                            Column {
                                Text(
                                    text = "DAILY READINESS",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = primaryColor,
                                    letterSpacing = 0.8.sp,
                                    maxLines = 1
                                )
                                Text(
                                    text = "Lvl $userLevel • $levelTitle",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        DashboardTimeframeSelector(
                            selected = timeframe,
                            onSelect = onTimeframeChange
                        )
                    }
                }

                val ringContent: @Composable () -> Unit = {
                    Box(
                        modifier = Modifier.size(96.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = 10.dp.toPx()
                            val pad = stroke / 2f
                            val arcSize = Size(size.width - stroke, size.height - stroke)
                            drawArc(
                                color = trackColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(pad, pad),
                                size = arcSize,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                            drawArc(
                                brush = Brush.sweepGradient(listOf(primaryColor, BrandCyan, BrandGreen, primaryColor)),
                                startAngle = -90f,
                                sweepAngle = animatedProgress * 360f,
                                useCenter = false,
                                topLeft = Offset(pad, pad),
                                size = arcSize,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                        }
                        CompactChromeScope(maxFontScale = 1.22f) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            ) {
                                AutoFitText(
                                    text = "${(metrics.score * 100).roundToInt()}%",
                                    maxFontSize = 21.sp,
                                    minFontSize = 13.sp,
                                    fontWeight = FontWeight.Black,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = timeframe.label,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                val statsContent: @Composable (Modifier) -> Unit = { statsMod ->
                    Column(
                        modifier = statsMod,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HeroMiniStatPill(
                                label = "Tasks",
                                value = "${metrics.tasksDone}/${metrics.tasksTotal}",
                                tint = primaryColor,
                                modifier = Modifier.weight(1f)
                            )
                            HeroMiniStatPill(
                                label = "Habits",
                                value = "${metrics.habitsDone}/${metrics.habitsTotal}",
                                tint = BrandGreen,
                                modifier = Modifier.weight(1f)
                            )
                            HeroMiniStatPill(
                                label = "Streak",
                                value = "${bestStreak}d",
                                tint = BrandOrange,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Compact XP Progress bar integrated cleanly
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$totalXP XP total",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${1000 - levelXP} XP to Lvl ${userLevel + 1}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (levelXP / 1000f).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = primaryColor,
                                trackColor = trackColor
                            )
                        }
                    }
                }

                if (isLargeFont) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ringContent()
                        statsContent(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        ringContent()
                        statsContent(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private data class ReadinessSnapshot(
    val score: Float,
    val tasksDone: Int,
    val tasksTotal: Int,
    val habitsDone: Int,
    val habitsTotal: Int,
    val waterGlasses: Int,
    val waterTarget: Int
)

@Composable
private fun HeroMiniStatPill(
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = tint.copy(alpha = 0.10f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AutoFitText(
                text = value,
                maxFontSize = 13.sp,
                minFontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                color = tint
            )
            AutoFitText(
                text = label,
                maxFontSize = 10.sp,
                minFontSize = 8.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun DashboardAttentionNowCard(
    allTasks: List<TaskEntity>,
    tabletReminders: List<TabletReminderEntity>,
    stockTrades: List<StockTradeEntity>,
    reminderWishlist: List<WishItemEntity>,
    todayStr: String,
    onCompleteTask: (TaskEntity) -> Unit,
    onPostponeTask: (TaskEntity) -> Unit,
    onTakeMedicine: (TabletReminderEntity) -> Unit,
    onMarkWishBought: (WishItemEntity) -> Unit,
    onNavigate: (String) -> Unit
) {
    val overdueTasks = remember(allTasks, todayStr) {
        allTasks.filter {
            !it.notes.contains("[ARCHIVED]") && !it.completed && it.deadline.isNotBlank() && it.deadline < todayStr
        }.sortedBy { it.deadline }
    }
    val pendingMeds = remember(tabletReminders, todayStr) {
        tabletReminders.filter { !it.completedDatesJson.contains(todayStr) }
    }
    val nowMs = remember { System.currentTimeMillis() }
    val pendingT1 = remember(stockTrades, nowMs) {
        stockTrades.count { !it.isClosed && it.dematSettlementTime > nowMs }
    }
    val pendingT2 = remember(stockTrades, nowMs) {
        stockTrades.count { it.isClosed && !it.isFundsSettled && (it.fundsSettledTime ?: 0L) > nowMs }
    }

    val totalUrgent = overdueTasks.size + pendingMeds.size + (if (pendingT1 + pendingT2 > 0) 1 else 0) + reminderWishlist.take(1).size

    if (totalUrgent == 0) {
        // Calm all-clear pill
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = BrandGreen.copy(alpha = 0.10f),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BrandGreen.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                .testTag("dashboard_attention_clear")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Verified,
                    contentDescription = "All clear",
                    tint = BrandGreen,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "All clear — no overdue tasks, pending meds, or settlement alerts",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        return
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BrandRose.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
            .testTag("dashboard_attention_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SectionIconBadge(icon = AppSectionIcons.MissedItems, tint = BrandRose, size = 30.dp, isActive = true)
                    Text(
                        text = "ATTENTION NOW",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = BrandRose,
                        letterSpacing = 0.8.sp
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = BrandRose.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "$totalUrgent action${if (totalUrgent == 1) "" else "s"}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = BrandRose,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }

            // Overdue Tasks (up to 2)
            overdueTasks.take(2).forEach { task ->
                val daysLate = abs(TrackWiseUtils.getDaysBetweenDates(todayStr, task.deadline))
                AttentionActionRow(
                    tag = "${daysLate}d LATE",
                    tagColor = BrandRose,
                    title = task.title,
                    subtitle = "Due ${task.deadline}",
                    primaryActionLabel = "Done",
                    secondaryActionLabel = "Move",
                    onPrimaryAction = { onCompleteTask(task) },
                    onSecondaryAction = { onPostponeTask(task) },
                    onRowClick = { onNavigate("tasks") }
                )
            }

            // Pending Medicine (top 1)
            pendingMeds.firstOrNull()?.let { med ->
                AttentionActionRow(
                    tag = "MED",
                    tagColor = BrandCyan,
                    title = "${med.tabletName} (${med.dosage})",
                    subtitle = "Scheduled ${med.timeOfDay}",
                    primaryActionLabel = "Take",
                    onPrimaryAction = { onTakeMedicine(med) },
                    onRowClick = { onNavigate("health") }
                )
            }

            // Pending T+1 / T+2 Stock Settlement
            if (pendingT1 > 0 || pendingT2 > 0) {
                val summary = buildList {
                    if (pendingT1 > 0) add("$pendingT1 T+1 Demat")
                    if (pendingT2 > 0) add("$pendingT2 T+2 Funds")
                }.joinToString(" • ")
                AttentionActionRow(
                    tag = "STOCKS",
                    tagColor = BrandOrange,
                    title = "Pending Market Settlements",
                    subtitle = summary,
                    primaryActionLabel = "View",
                    onPrimaryAction = { onNavigate("stock_market") },
                    onRowClick = { onNavigate("stock_market") }
                )
            }

            // Top Wishlist Reminder
            reminderWishlist.firstOrNull()?.let { wish ->
                AttentionActionRow(
                    tag = "WISH",
                    tagColor = BrandPink,
                    title = wish.title,
                    subtitle = "₹${wish.price.roundToInt()} • ${wish.reminderDate ?: "Reminder active"}",
                    primaryActionLabel = "Bought",
                    onPrimaryAction = { onMarkWishBought(wish) },
                    onRowClick = { onNavigate("wishlist") }
                )
            }
        }
    }
}

@Composable
private fun AttentionActionRow(
    tag: String,
    tagColor: Color,
    title: String,
    subtitle: String,
    primaryActionLabel: String,
    secondaryActionLabel: String? = null,
    onPrimaryAction: () -> Unit,
    onSecondaryAction: (() -> Unit)? = null,
    onRowClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.50f),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onRowClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = tagColor.copy(alpha = 0.16f)
            ) {
                Text(
                    text = tag,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = tagColor,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (secondaryActionLabel != null && onSecondaryAction != null) {
                TextButton(
                    onClick = onSecondaryAction,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.heightIn(min = 32.dp)
                ) {
                    Text(secondaryActionLabel, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = tagColor,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onPrimaryAction)
            ) {
                Text(
                    text = primaryActionLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
fun DashboardMoneyMarketsCard(
    financeLogs: List<FinanceLogEntity>,
    stockTrades: List<StockTradeEntity>,
    todayStr: String,
    timeframe: DashboardTimeframe,
    onTimeframeChange: (DashboardTimeframe) -> Unit,
    onOpenFinance: () -> Unit,
    onOpenStocks: () -> Unit
) {
    val finStats = remember(financeLogs, timeframe, todayStr) {
        val scoped = financeLogs.filter { isDateInTimeframe(it.date, timeframe, todayStr) }
        val income = scoped.filter { it.type == "income" }.sumOf { it.amount }
        val expense = scoped.filter { it.type == "expense" }.sumOf { it.amount }
        val savings = scoped.filter { it.type == "savings" }.sumOf { it.amount }
        val net = income - (expense + savings)
        val saveRate = if (income > 0) (((savings + net.coerceAtLeast(0.0)) / income) * 100).roundToInt().coerceIn(0, 100) else 0
        Triple(Triple(income, expense, savings), net, saveRate)
    }
    val (income, expense, savings) = finStats.first
    val netBalance = finStats.second
    val saveRate = finStats.third

    val stockStats = remember(stockTrades, timeframe, todayStr) {
        val scoped = stockTrades.filter {
            val d = it.sellDate?.takeIf { s -> s.isNotBlank() } ?: it.date
            isDateInTimeframe(d, timeframe, todayStr)
        }
        val pnl = scoped.sumOf { it.netRealizedPnL ?: it.netProfit }
        val wins = scoped.count { (it.netRealizedPnL ?: it.netProfit) > 0.0 }
        val winRate = if (scoped.isNotEmpty()) (wins * 100 / scoped.size) else 0
        val openCount = stockTrades.count { !it.isClosed }
        Triple(pnl, scoped.size to winRate, openCount)
    }
    val stockPnL = stockStats.first
    val (tradeCount, winRate) = stockStats.second
    val openHoldings = stockStats.third

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f), RoundedCornerShape(22.dp))
            .testTag("dashboard_money_markets_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val isLargeFont = LocalIsLargeFont.current
            if (isLargeFont) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SectionIconBadge(icon = AppSectionIcons.Finance, tint = BrandGreen, size = 30.dp, isActive = true)
                        Text(
                            text = "MONEY & MARKETS",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = BrandGreen,
                            letterSpacing = 0.8.sp
                        )
                    }
                    DashboardTimeframeSelector(selected = timeframe, onSelect = onTimeframeChange)
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SectionIconBadge(icon = AppSectionIcons.Finance, tint = BrandGreen, size = 30.dp, isActive = true)
                        Text(
                            text = "MONEY & MARKETS",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = BrandGreen,
                            letterSpacing = 0.8.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    DashboardTimeframeSelector(selected = timeframe, onSelect = onTimeframeChange)
                }
            }

            AdaptiveBentoRow(
                spacing = 10.dp,
                first = { mod ->
                    // Cash Flow Bento Half
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                        modifier = mod
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onOpenFinance() }
                            .testTag("dashboard_cashflow_tile")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "CASH FLOW",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Text(
                                    text = "$saveRate% saved",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandGreen,
                                    maxLines = 1
                                )
                            }
                            AutoFitText(
                                text = formatCompactRupee(netBalance),
                                maxFontSize = 20.sp,
                                minFontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                color = if (netBalance >= 0) BrandGreen else BrandRose
                            )
                            // Visual Cash Flow Distribution Bar
                            val totalFlow = (income + expense + savings).coerceAtLeast(1.0)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                            ) {
                                if (income > 0) Box(Modifier.weight((income / totalFlow).toFloat().coerceAtLeast(0.05f)).fillMaxHeight().background(BrandGreen))
                                if (expense > 0) Box(Modifier.weight((expense / totalFlow).toFloat().coerceAtLeast(0.05f)).fillMaxHeight().background(BrandRose))
                                if (savings > 0) Box(Modifier.weight((savings / totalFlow).toFloat().coerceAtLeast(0.05f)).fillMaxHeight().background(BrandViolet))
                            }
                            Text(
                                text = "In ${formatCompactRupee(income)} • Out ${formatCompactRupee(expense)}",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                second = { mod ->
                    // Stock Market Bento Half
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                        modifier = mod
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onOpenStocks() }
                            .testTag("dashboard_stocks_tile")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "STOCK P&L",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Icon(
                                    imageVector = AppSectionIcons.StockMarket,
                                    contentDescription = "Stock Market",
                                    tint = BrandCyan,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            AutoFitText(
                                text = formatCompactRupee(stockPnL, includeSign = true),
                                maxFontSize = 20.sp,
                                minFontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                color = if (stockPnL >= 0) BrandGreen else BrandRose
                            )
                            Text(
                                text = "$openHoldings open holdings",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (tradeCount > 0) "$tradeCount trades • $winRate% win" else "No trades in ${timeframe.label}",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            )
        }
    }
}
