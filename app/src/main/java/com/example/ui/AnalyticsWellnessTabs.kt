package com.example.ui

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import com.example.data.*
import com.example.ui.theme.*
import java.util.Calendar
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

// ═════════════════════════════════════════════════════════════════════════════
// 4. TASKS ANALYTICS TAB
// ═════════════════════════════════════════════════════════════════════════════

fun LazyListScope.tasksAnalyticsItems(
    range: AnalyticsTimeRange,
    tasks: List<TaskEntity>
) {
    val todayMs = AnalyticsHelpers.startOfTodayMillis()
    val completedInRange = tasks.filter { it.completed && AnalyticsHelpers.isInRange(it.completedAt ?: it.deadline, range) }
    val completedPrev = tasks.filter { it.completed && AnalyticsHelpers.isInPreviousRange(it.completedAt ?: it.deadline, range) }
    val overdueTasks = tasks.filter {
        !it.completed && (AnalyticsHelpers.parseDateMillis(it.deadline)?.let { d -> d < todayMs } == true)
    }

    // 1. KPI Strip
    item(key = "tasks_kpis") {
        val rate = if (tasks.isEmpty()) 0 else ((tasks.count { it.completed }.toDouble() / tasks.size) * 100.0).roundToInt()
        val (doneDelta, donePos) = AnalyticsHelpers.formatDelta(completedInRange.size.toDouble(), completedPrev.size.toDouble())
        val xpCur = completedInRange.sumOf { it.points }
        val xpPrev = completedPrev.sumOf { it.points }
        val (xpDelta, xpPos) = AnalyticsHelpers.formatDelta(xpCur.toDouble(), xpPrev.toDouble())

        AnalyticsKpiGrid(
            items = listOf(
                AnalyticsKpiItem("Completion Rate", "$rate%", "${tasks.count { it.completed }}/${tasks.size} total", if (rate >= 65) true else null, BrandIndigo, AppSectionIcons.Tasks),
                AnalyticsKpiItem("Completed", "${completedInRange.size}", doneDelta, donePos, BrandGreen, Icons.Rounded.TaskAlt),
                AnalyticsKpiItem("Overdue", "${overdueTasks.size}", if (overdueTasks.isEmpty()) "All on track" else "Needs attention", overdueTasks.isEmpty(), BrandRose, AppSectionIcons.MissedItems),
                AnalyticsKpiItem("Earned XP", "$xpCur", xpDelta, xpPos, BrandAmber, Icons.Rounded.Bolt)
            )
        )
    }

    // 2. Task Completion Trend Area Chart
    item(key = "tasks_trend") {
        var selectedIdx by remember { mutableStateOf<Int?>(null) }
        val dailyMap = remember(completedInRange) {
            completedInRange.mapNotNull { t ->
                AnalyticsHelpers.parseDateMillis(t.completedAt ?: t.deadline)?.let { AnalyticsHelpers.toDateKey(it) }
            }.groupingBy { it }.eachCount().mapValues { it.value.toFloat() }
        }
        val points = remember(dailyMap, range) { AnalyticsHelpers.aggregateDailyMapToBuckets(dailyMap, range) }
        val peak = points.maxByOrNull { it.value }

        AnalyticsChartCard(
            title = "Task Completion Velocity",
            subtitle = "Tasks finished across ${range.fullLabel}",
            icon = AppSectionIcons.Tasks,
            accent = BrandIndigo,
            selectedCallout = selectedIdx?.let { points.getOrNull(it)?.let { p -> "${p.fullLabel}: ${p.value.roundToInt()} completed" } },
            onClearCallout = { selectedIdx = null },
            insightText = if (peak != null && peak.value > 0f) {
                "Peak productivity hit ${peak.value.roundToInt()} completed task(s) during ${peak.fullLabel}."
            } else "Check off tasks to build your completion velocity chart."
        ) {
            if (points.all { it.value <= 0f }) {
                AnalyticsEmptyChartState(AppSectionIcons.Tasks, BrandIndigo, "No completions in range", "Complete tasks or switch to a wider time range to see your velocity curve.")
            } else {
                InteractiveAreaLineChart(
                    points = points,
                    lineColor = BrandIndigo,
                    selectedIndex = selectedIdx,
                    onSelectIndex = { selectedIdx = it }
                )
            }
        }
    }

    // 3. Priority Breakdown Donut
    item(key = "tasks_priority_donut") {
        var selectedSlice by remember { mutableStateOf<Int?>(null) }
        val high = tasks.filter { it.priority.equals("high", ignoreCase = true) }
        val med = tasks.filter { it.priority.equals("medium", ignoreCase = true) }
        val low = tasks.filter { !it.priority.equals("high", ignoreCase = true) && !it.priority.equals("medium", ignoreCase = true) }
        val slices = listOf(
            DonutSliceItem("High Priority", high.size.toFloat(), "${high.size} (${high.count { it.completed }} done)", BrandRose),
            DonutSliceItem("Medium Priority", med.size.toFloat(), "${med.size} (${med.count { it.completed }} done)", BrandAmber),
            DonutSliceItem("Low Priority", low.size.toFloat(), "${low.size} (${low.count { it.completed }} done)", BrandCyan)
        ).filter { it.value > 0f }
        val openHigh = high.count { !it.completed }

        AnalyticsChartCard(
            title = "Priority Distribution",
            subtitle = "Workload balance by urgency level",
            icon = Icons.Rounded.Flag,
            accent = BrandRose,
            selectedCallout = selectedSlice?.let { slices.getOrNull(it)?.let { s -> "${s.label}: ${s.formattedValue}" } },
            onClearCallout = { selectedSlice = null },
            insightText = when {
                tasks.isEmpty() -> "Add tasks with High, Medium, or Low priority to balance your workload."
                openHigh > 0 -> "You have $openHigh open High-Priority task${if (openHigh == 1) "" else "s"}—clearing those first yields the highest impact."
                else -> "Zero pending High-Priority tasks—your most urgent work is completely under control."
            }
        ) {
            if (slices.isEmpty()) {
                AnalyticsEmptyChartState(Icons.Rounded.Flag, BrandRose, "No tasks created", "Create tasks in your Workspace to inspect priority distribution.")
            } else {
                InteractiveDonutChart(
                    slices = slices,
                    centerTitle = "All Tasks",
                    centerValue = "${tasks.size}",
                    selectedIndex = selectedSlice,
                    onSelectIndex = { selectedSlice = it }
                )
            }
        }
    }

    // 4. Folder Progress Stacked Horizontal Bars
    item(key = "tasks_folder_progress") {
        var selectedIdx by remember { mutableStateOf<Int?>(null) }
        val outlineColor = MaterialTheme.colorScheme.outline
        val items = remember(tasks, outlineColor) {
            tasks.groupBy { it.project.ifBlank { "General" } }
                .entries.sortedByDescending { it.value.size }
                .take(7)
                .mapIndexed { idx, (folder, list) ->
                    val done = list.count { it.completed }
                    val rem = list.size - done
                    val pct = if (list.isEmpty()) 0 else ((done.toFloat() / list.size) * 100f).roundToInt()
                    HorizontalBarItem(
                        label = folder,
                        value = done.toFloat(),
                        secondaryValue = rem.toFloat(),
                        secondaryColor = outlineColor,
                        maxValueOverride = list.size.toFloat(),
                        formattedValue = "$pct% ($done/${list.size})",
                        subtitle = if (rem == 0) "All tasks completed" else "$rem remaining",
                        color = AnalyticsChartPalette.colorAt(idx)
                    )
                }
        }
        val bestFolder = items.maxByOrNull { it.value / max(1f, it.maxValueOverride ?: 1f) }

        AnalyticsChartCard(
            title = "Folder Completion Progress",
            subtitle = "Done vs remaining tasks per project folder",
            icon = AppSectionIcons.Folders,
            accent = BrandViolet,
            selectedCallout = selectedIdx?.let { items.getOrNull(it)?.let { i -> "${i.label}: ${i.formattedValue} — ${i.subtitle}" } },
            onClearCallout = { selectedIdx = null },
            insightText = if (bestFolder != null) {
                "${bestFolder.label} leads folder completion at ${bestFolder.formattedValue}."
            } else "Assign tasks to folders to track project completion visually."
        ) {
            if (items.isEmpty()) {
                AnalyticsEmptyChartState(AppSectionIcons.Folders, BrandViolet, "No folders yet", "Add tasks to projects/folders to compare completion rates.")
            } else {
                InteractiveHorizontalBarChart(items = items, selectedIndex = selectedIdx, onSelectIndex = { selectedIdx = it })
            }
        }
    }

    // 5. Overdue Aging Buckets Bar Chart
    item(key = "tasks_overdue_aging") {
        var selectedIdx by remember { mutableStateOf<Int?>(null) }
        val buckets = remember(overdueTasks, todayMs) {
            var b1 = 0; var b2 = 0; var b3 = 0; var b4 = 0
            overdueTasks.forEach { t ->
                val ms = AnalyticsHelpers.parseDateMillis(t.deadline) ?: return@forEach
                val days = ((todayMs - ms) / 86_400_000L).toInt()
                when {
                    days <= 3 -> b1++
                    days <= 7 -> b2++
                    days <= 14 -> b3++
                    else -> b4++
                }
            }
            listOf(
                ChartSeriesPoint("1-3d", b1.toFloat(), "1–3 Days Overdue", "$b1 tasks", BrandAmber),
                ChartSeriesPoint("4-7d", b2.toFloat(), "4–7 Days Overdue", "$b2 tasks", BrandOrange),
                ChartSeriesPoint("8-14d", b3.toFloat(), "8–14 Days Overdue", "$b3 tasks", BrandPink),
                ChartSeriesPoint("15d+", b4.toFloat(), "15+ Days Overdue", "$b4 tasks", BrandRose)
            )
        }

        AnalyticsChartCard(
            title = "Overdue Aging Buckets",
            subtitle = "How long overdue tasks have been waiting",
            icon = AppSectionIcons.MissedItems,
            accent = BrandRose,
            selectedCallout = selectedIdx?.let { buckets.getOrNull(it)?.let { b -> "${b.fullLabel}: ${b.detail}" } },
            onClearCallout = { selectedIdx = null },
            insightText = if (overdueTasks.isEmpty()) {
                "Zero overdue tasks! Every deadline is either met or comfortably ahead."
            } else {
                "Clearing the ${buckets[0].value.roundToInt()} recently overdue task(s) (1–3d) is the quickest win."
            }
        ) {
            if (overdueTasks.isEmpty()) {
                AnalyticsEmptyChartState(Icons.Rounded.CheckCircle, BrandGreen, "Zero overdue tasks", "You are completely caught up on all deadlines.")
            } else {
                InteractiveVerticalBarChart(points = buckets, defaultBarColor = BrandRose, selectedIndex = selectedIdx, onSelectIndex = { selectedIdx = it })
            }
        }
    }

    // 6. XP Contribution by Project
    item(key = "tasks_xp_projects") {
        var selectedIdx by remember { mutableStateOf<Int?>(null) }
        val items = remember(tasks) {
            tasks.filter { it.completed }
                .groupBy { it.project.ifBlank { "General" } }
                .mapValues { it.value.sumOf { t -> t.points } }
                .entries.filter { it.value > 0 }
                .sortedByDescending { it.value }
                .take(6)
                .mapIndexed { idx, (proj, xp) ->
                    HorizontalBarItem(proj, xp.toFloat(), "$xp XP", AnalyticsChartPalette.colorAt(idx + 3))
                }
        }

        AnalyticsChartCard(
            title = "XP Contribution by Project",
            subtitle = "Where your task achievement points come from",
            icon = Icons.Rounded.Bolt,
            accent = BrandAmber,
            selectedCallout = selectedIdx?.let { items.getOrNull(it)?.let { i -> "${i.label}: ${i.formattedValue} earned" } },
            onClearCallout = { selectedIdx = null },
            insightText = if (items.isNotEmpty()) {
                "${items.first().label} generated the most points (${items.first().formattedValue})."
            } else "Complete tasks to accumulate XP across your projects."
        ) {
            if (items.isEmpty()) {
                AnalyticsEmptyChartState(Icons.Rounded.Bolt, BrandAmber, "No XP earned yet", "Finish tasks to build your project XP leaderboard.")
            } else {
                InteractiveHorizontalBarChart(items = items, selectedIndex = selectedIdx, onSelectIndex = { selectedIdx = it })
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// 5. HABITS ANALYTICS TAB
// ═════════════════════════════════════════════════════════════════════════════

fun LazyListScope.habitsAnalyticsItems(
    range: AnalyticsTimeRange,
    habits: List<HabitEntity>
) {
    val allCheckIns = habits.flatMap { AnalyticsHelpers.parseJsonStringList(it.daysCompletedJson) }
    val curCheckIns = allCheckIns.count { AnalyticsHelpers.isInRange(it, range) }
    val prevCheckIns = allCheckIns.count { AnalyticsHelpers.isInPreviousRange(it, range) }

    // 1. KPI Strip
    item(key = "habits_kpis") {
        val (ciDelta, ciPos) = AnalyticsHelpers.formatDelta(curCheckIns.toDouble(), prevCheckIns.toDouble())
        val daysWindow = range.days ?: 30
        val expected = max(1, habits.size * daysWindow)
        val avgRate = if (habits.isEmpty()) 0 else minOf(100, ((curCheckIns.toDouble() / expected) * 100.0).roundToInt())
        val bestStreak = habits.maxOfOrNull { max(it.streak, it.maxStreak) } ?: 0

        AnalyticsKpiGrid(
            items = listOf(
                AnalyticsKpiItem("Consistency", "$avgRate%", "Across ${range.shortLabel}", if (avgRate >= 60) true else null, BrandCyan, AppSectionIcons.Habits),
                AnalyticsKpiItem("Check-ins", "$curCheckIns", ciDelta, ciPos, BrandGreen, Icons.Rounded.DoneAll),
                AnalyticsKpiItem("Best Streak", "${bestStreak}d", "${habits.count { it.streak > 0 }} active now", if (bestStreak >= 7) true else null, BrandOrange, Icons.Rounded.LocalFireDepartment),
                AnalyticsKpiItem("Active Habits", "${habits.size}", "${habits.map { it.category }.distinct().size} categories", null, BrandViolet, Icons.Rounded.Category)
            )
        )
    }

    // 2. Habit Consistency Heatmap
    item(key = "habits_heatmap") {
        var selectedCell by remember { mutableStateOf<Int?>(null) }
        val cells = remember(habits) {
            val counts = mutableMapOf<String, Int>()
            habits.forEach { h ->
                AnalyticsHelpers.parseJsonStringList(h.daysCompletedJson).forEach { d ->
                    counts[d] = (counts[d] ?: 0) + 1
                }
            }
            AnalyticsHelpers.buildHeatmapCells(counts, weeks = 10, unitSingular = "habit done", unitPlural = "habits done")
        }
        val activeDays = cells.count { it.count > 0 }

        AnalyticsChartCard(
            title = "Habit Consistency Heatmap",
            subtitle = "Daily check-in density over the last 70 days",
            icon = AppSectionIcons.Habits,
            accent = BrandCyan,
            badgeText = "$activeDays/70d",
            selectedCallout = selectedCell?.let { cells.getOrNull(it)?.detail },
            onClearCallout = { selectedCell = null },
            insightText = if (activeDays > 0) {
                "You checked in on $activeDays of the last 70 days (${((activeDays / 70f) * 100f).roundToInt()}% active-day rate)."
            } else "Log your daily habits to paint a consistent streak heatmap."
        ) {
            InteractiveActivityHeatmap(cells = cells, baseColor = BrandCyan, selectedIndex = selectedCell, onSelectIndex = { selectedCell = it })
        }
    }

    // 3. Completion Trend Area Chart
    item(key = "habits_trend") {
        var selectedIdx by remember { mutableStateOf<Int?>(null) }
        val dailyMap = remember(habits) {
            val m = mutableMapOf<String, Float>()
            habits.forEach { h ->
                AnalyticsHelpers.parseJsonStringList(h.daysCompletedJson).forEach { d ->
                    m[d] = (m[d] ?: 0f) + 1f
                }
            }
            m
        }
        val points = remember(dailyMap, range) { AnalyticsHelpers.aggregateDailyMapToBuckets(dailyMap, range) }
        val peak = points.maxByOrNull { it.value }

        AnalyticsChartCard(
            title = "Check-In Momentum",
            subtitle = "Habit completions across ${range.fullLabel}",
            icon = Icons.Rounded.Timeline,
            accent = BrandGreen,
            selectedCallout = selectedIdx?.let { points.getOrNull(it)?.let { p -> "${p.fullLabel}: ${p.value.roundToInt()} check-ins" } },
            onClearCallout = { selectedIdx = null },
            insightText = if (peak != null && peak.value > 0f) {
                "Strongest stretch was ${peak.fullLabel} with ${peak.value.roundToInt()} total habit check-ins."
            } else "Complete habits regularly to see your momentum curve climb."
        ) {
            if (points.all { it.value <= 0f }) {
                AnalyticsEmptyChartState(Icons.Rounded.Timeline, BrandGreen, "No check-ins yet", "Mark habits complete to watch your consistency trend grow.")
            } else {
                InteractiveAreaLineChart(points = points, lineColor = BrandGreen, selectedIndex = selectedIdx, onSelectIndex = { selectedIdx = it })
            }
        }
    }

    // 4. Top Streaks Ranking
    item(key = "habits_streaks") {
        var selectedIdx by remember { mutableStateOf<Int?>(null) }
        val items = remember(habits) {
            habits.sortedByDescending { max(it.streak, it.maxStreak) }.take(7).mapIndexed { idx, h ->
                val best = max(h.streak, h.maxStreak)
                HorizontalBarItem(
                    label = h.name,
                    value = h.streak.toFloat(),
                    secondaryValue = max(0, best - h.streak).toFloat(),
                    secondaryColor = BrandOrange,
                    formattedValue = "${h.streak}d (Best ${best}d)",
                    subtitle = h.category.ifBlank { "General" },
                    color = AnalyticsChartPalette.colorAt(idx)
                )
            }
        }

        AnalyticsChartCard(
            title = "Top Habit Streaks",
            subtitle = "Current streak vs personal best record",
            icon = Icons.Rounded.LocalFireDepartment,
            accent = BrandOrange,
            selectedCallout = selectedIdx?.let { items.getOrNull(it)?.let { i -> "${i.label}: ${i.formattedValue}" } },
            onClearCallout = { selectedIdx = null },
            insightText = if (items.isNotEmpty()) {
                "${items.first().label} leads your streak board at ${items.first().formattedValue}."
            } else "Add habits to start building multi-day streaks."
        ) {
            if (items.isEmpty()) {
                AnalyticsEmptyChartState(Icons.Rounded.LocalFireDepartment, BrandOrange, "No habits tracked", "Create habits in Workspace to track streak rankings.")
            } else {
                InteractiveHorizontalBarChart(items = items, selectedIndex = selectedIdx, onSelectIndex = { selectedIdx = it })
            }
        }
    }

    // 5. Category Donut + Milestone Radial Gauges
    item(key = "habits_categories_milestones") {
        var selectedSlice by remember { mutableStateOf<Int?>(null) }
        val slices = remember(habits) {
            habits.groupBy { it.category.ifBlank { "General" } }
                .entries.sortedByDescending { it.value.size }
                .mapIndexed { idx, (cat, list) ->
                    DonutSliceItem(cat, list.size.toFloat(), "${list.size} habits", AnalyticsChartPalette.colorAt(idx))
                }
        }

        AnalyticsChartCard(
            title = "Habit Category Mix",
            subtitle = "How your routines are distributed across life areas",
            icon = Icons.Rounded.DonutLarge,
            accent = BrandViolet,
            selectedCallout = selectedSlice?.let { slices.getOrNull(it)?.let { s -> "${s.label}: ${s.formattedValue}" } },
            onClearCallout = { selectedSlice = null },
            insightText = if (slices.isNotEmpty()) {
                "${slices.first().label} is your biggest focus area with ${slices.first().formattedValue}."
            } else "Organize habits by category to see where your daily energy goes."
        ) {
            if (slices.isEmpty()) {
                AnalyticsEmptyChartState(Icons.Rounded.DonutLarge, BrandViolet, "No habits yet", "Add habits to see category distribution.")
            } else {
                InteractiveDonutChart(slices = slices, centerTitle = "Habits", centerValue = "${habits.size}", selectedIndex = selectedSlice, onSelectIndex = { selectedSlice = it })
            }
        }
    }

    item(key = "habits_milestone_rings") {
        var selectedGauge by remember { mutableStateOf<Int?>(null) }
        val total = max(1, habits.size)
        val milestones = listOf(7 to BrandCyan, 21 to BrandViolet, 30 to BrandOrange, 100 to BrandGreen)
        val gauges = milestones.map { (target, col) ->
            val reached = habits.count { max(it.streak, it.maxStreak) >= target }
            RadialGaugeItem(
                label = "${target}d Club",
                progress = if (habits.isEmpty()) 0f else reached.toFloat() / total.toFloat(),
                centerText = "$reached/$total",
                subtitle = "${((reached.toFloat() / total) * 100f).roundToInt()}%",
                color = col,
                detail = "$reached of ${habits.size} habit(s) reached a $target-day streak"
            )
        }

        AnalyticsChartCard(
            title = "Streak Milestone Rings",
            subtitle = "Share of habits reaching 7, 21, 30, and 100 days",
            icon = Icons.Rounded.MilitaryTech,
            accent = BrandAmber,
            selectedCallout = selectedGauge?.let { gauges.getOrNull(it)?.detail },
            onClearCallout = { selectedGauge = null },
            insightText = "Reaching 21 consecutive days turns a deliberate effort into a lasting automatic routine."
        ) {
            InteractiveRadialGaugeRow(gauges = gauges, selectedIndex = selectedGauge, onSelectIndex = { selectedGauge = it })
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// 6. HABIT BREAKER ANALYTICS TAB
// ═════════════════════════════════════════════════════════════════════════════

fun LazyListScope.habitBreakerAnalyticsItems(
    range: AnalyticsTimeRange,
    badHabits: List<TrackWiseViewModel.BadHabitSpec>
) {
    val totalAvoided = badHabits.sumOf { it.avoidedCount }
    val totalSlips = badHabits.sumOf { it.slippedCount }
    val avoidanceRate = if (totalAvoided + totalSlips == 0) 0 else ((totalAvoided.toDouble() / (totalAvoided + totalSlips)) * 100.0).roundToInt()
    val moneySaved = badHabits.filter { it.costType.equals("Money", ignoreCase = true) }
        .sumOf { (it.costValue.toDoubleOrNull() ?: 0.0) * it.avoidedCount }
    val minsSaved = badHabits.filter { it.costType.equals("Time", ignoreCase = true) }
        .sumOf { (it.costValue.toDoubleOrNull() ?: 0.0) * it.avoidedCount }.roundToInt()

    // 1. KPI Strip
    item(key = "breaker_kpis") {
        AnalyticsKpiGrid(
            items = listOf(
                AnalyticsKpiItem("Avoidance Rate", "$avoidanceRate%", "$totalAvoided resisted", if (avoidanceRate >= 70) true else null, BrandGreen, AppSectionIcons.HabitBreaker),
                AnalyticsKpiItem("Slip-Ups", "$totalSlips", "${badHabits.size} tracked", totalSlips == 0, BrandRose, Icons.Rounded.WarningAmber),
                AnalyticsKpiItem("Money Saved", AnalyticsHelpers.formatMoney(moneySaved), "Reclaimed cash", if (moneySaved > 0) true else null, BrandCyan, AppSectionIcons.Finance),
                AnalyticsKpiItem("Time Reclaimed", AnalyticsHelpers.formatMinutes(minsSaved), "Saved focus", if (minsSaved > 0) true else null, BrandViolet, Icons.Rounded.Schedule)
            )
        )
    }

    // 2. Resisted vs Slipped Grouped Bars per Bad Habit
    item(key = "breaker_resisted_vs_slips") {
        var selectedIdx by remember { mutableStateOf<Int?>(null) }
        val entries = remember(badHabits) {
            badHabits.take(6).map { h ->
                GroupedBarEntry(
                    label = h.name.take(7),
                    fullLabel = h.name,
                    values = listOf(h.avoidedCount.toFloat(), h.slippedCount.toFloat()),
                    detail = "Resisted ${h.avoidedCount} • Slipped ${h.slippedCount}"
                )
            }
        }

        AnalyticsChartCard(
            title = "Resisted Urges vs Slip-Ups",
            subtitle = "Self-control balance across each tracked habit",
            icon = AppSectionIcons.HabitBreaker,
            accent = BrandRose,
            selectedCallout = selectedIdx?.let { entries.getOrNull(it)?.let { e -> "${e.fullLabel}: ${e.detail}" } },
            onClearCallout = { selectedIdx = null },
            insightText = when {
                badHabits.isEmpty() -> "Add habits to break in Habit Breaker to monitor urges resisted vs slip-ups."
                totalAvoided >= totalSlips -> "You resisted $totalAvoided urge(s) vs $totalSlips slip-up(s)—a $avoidanceRate% victory rate."
                else -> "Slip-ups currently outnumber logged urge wins—tap 'Resisted' whenever you overcome a craving."
            }
        ) {
            if (entries.isEmpty()) {
                AnalyticsEmptyChartState(AppSectionIcons.HabitBreaker, BrandRose, "No Habit Breaker items", "Track a habit you want to quit to unlock urge analytics.")
            } else {
                InteractiveGroupedBarChart(
                    entries = entries,
                    seriesNames = listOf("Resisted", "Slip-ups"),
                    seriesColors = listOf(BrandGreen, BrandRose),
                    selectedIndex = selectedIdx,
                    onSelectIndex = { selectedIdx = it }
                )
            }
        }
    }

    // 3. Time-of-Day Urge Vulnerability Curve
    item(key = "breaker_vulnerability") {
        var selectedIdx by remember { mutableStateOf<Int?>(null) }
        val points = remember(badHabits, range) {
            var morning = 0; var afternoon = 0; var evening = 0; var night = 0
            val hourRegex = Regex("""(\d{1,2}):(\d{2})""")
            badHabits.flatMap { it.logs }.forEach { log ->
                val match = hourRegex.find(log)
                val rawHour = match?.groupValues?.get(1)?.toIntOrNull()
                val isPm = log.contains("PM", ignoreCase = true)
                val isAm = log.contains("AM", ignoreCase = true)
                val hour24 = when {
                    rawHour == null -> 18
                    isPm && rawHour < 12 -> rawHour + 12
                    isAm && rawHour == 12 -> 0
                    else -> rawHour
                }
                when (hour24) {
                    in 5..11 -> morning++
                    in 12..16 -> afternoon++
                    in 17..21 -> evening++
                    else -> night++
                }
            }
            listOf(
                ChartSeriesPoint("Morning", morning.toFloat(), "Morning (5am–12pm)", "$morning slip(s)"),
                ChartSeriesPoint("Afternoon", afternoon.toFloat(), "Afternoon (12pm–5pm)", "$afternoon slip(s)"),
                ChartSeriesPoint("Evening", evening.toFloat(), "Evening (5pm–10pm)", "$evening slip(s)"),
                ChartSeriesPoint("Night", night.toFloat(), "Late Night (10pm–5am)", "$night slip(s)")
            )
        }
        val peak = points.maxByOrNull { it.value }

        AnalyticsChartCard(
            title = "Urge Vulnerability by Time of Day",
            subtitle = "When slip-ups occur most frequently",
            icon = Icons.Rounded.AccessTimeFilled,
            accent = BrandOrange,
            selectedCallout = selectedIdx?.let { points.getOrNull(it)?.let { p -> "${p.fullLabel}: ${p.detail}" } },
            onClearCallout = { selectedIdx = null },
            insightText = if (peak != null && peak.value > 0f) {
                "${peak.label} is your highest-risk window (${peak.detail}). Setting a reminder right before ${peak.label} helps break the trigger."
            } else "Zero slip-ups logged—no vulnerability windows detected."
        ) {
            if (points.all { it.value <= 0f }) {
                AnalyticsEmptyChartState(Icons.Rounded.VerifiedUser, BrandGreen, "Clean slate", "No slip-up timestamps logged yet—keep staying strong!")
            } else {
                InteractiveAreaLineChart(points = points, lineColor = BrandOrange, selectedIndex = selectedIdx, onSelectIndex = { selectedIdx = it })
            }
        }
    }

    // 4. Habit-by-Habit Resilience Ranking
    item(key = "breaker_resilience") {
        var selectedIdx by remember { mutableStateOf<Int?>(null) }
        val items = remember(badHabits) {
            badHabits.map { h ->
                val tot = h.avoidedCount + h.slippedCount
                val rate = if (tot == 0) 100f else (h.avoidedCount.toFloat() / tot) * 100f
                val savedLabel = when {
                    h.costType.equals("Money", ignoreCase = true) && (h.costValue.toDoubleOrNull() ?: 0.0) > 0 ->
                        "Saved ${AnalyticsHelpers.formatMoney((h.costValue.toDoubleOrNull() ?: 0.0) * h.avoidedCount)}"
                    h.costType.equals("Time", ignoreCase = true) && (h.costValue.toDoubleOrNull() ?: 0.0) > 0 ->
                        "Saved ${AnalyticsHelpers.formatMinutes(((h.costValue.toDoubleOrNull() ?: 0.0) * h.avoidedCount).roundToInt())}"
                    else -> "${h.avoidedCount} resisted · ${h.slippedCount} slipped"
                }
                HorizontalBarItem(
                    label = h.name,
                    value = rate,
                    maxValueOverride = 100f,
                    formattedValue = "${rate.roundToInt()}%",
                    subtitle = savedLabel,
                    color = if (rate >= 70f) BrandGreen else if (rate >= 40f) BrandAmber else BrandRose
                )
            }.sortedByDescending { it.value }
        }

        AnalyticsChartCard(
            title = "Resilience Scorecard",
            subtitle = "Success rate & savings per tracked habit",
            icon = Icons.Rounded.Shield,
            accent = BrandGreen,
            selectedCallout = selectedIdx?.let { items.getOrNull(it)?.let { i -> "${i.label}: ${i.formattedValue} (${i.subtitle})" } },
            onClearCallout = { selectedIdx = null },
            insightText = if (items.isNotEmpty()) {
                "Strongest control on ${items.first().label} (${items.first().formattedValue})."
            } else "Your resilience score per habit will appear here once added."
        ) {
            if (items.isEmpty()) {
                AnalyticsEmptyChartState(Icons.Rounded.Shield, BrandGreen, "No habits to score", "Add a habit in Habit Breaker to track your resilience score.")
            } else {
                InteractiveHorizontalBarChart(items = items, selectedIndex = selectedIdx, onSelectIndex = { selectedIdx = it })
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// 7. HEALTH & WELLNESS ANALYTICS TAB
// ═════════════════════════════════════════════════════════════════════════════

fun LazyListScope.healthAnalyticsItems(
    range: AnalyticsTimeRange,
    weightLogs: List<WeightEntryEntity>,
    waterLogs: List<WaterLogEntity>,
    sleepLogs: List<SleepLogEntity>,
    exerciseLogs: List<ExerciseLogEntity>,
    vitals: List<VitalReadingEntity>,
    healthIssues: List<HealthIssueLogEntity>,
    tabletReminders: List<TabletReminderEntity>,
    periodCycles: List<PeriodCycleEntity>,
    isFemale: Boolean
) {
    val waterCur = waterLogs.filter { AnalyticsHelpers.isInRange(it.date, range) }
    val sleepCur = sleepLogs.filter { AnalyticsHelpers.isInRange(it.date, range) }
    val exerciseCur = exerciseLogs.filter { it.completed && AnalyticsHelpers.isInRange(it.date, range) }
    val exercisePrev = exerciseLogs.filter { it.completed && AnalyticsHelpers.isInPreviousRange(it.date, range) }

    // 1. KPI Strip
    item(key = "health_kpis") {
        val avgSleep = if (sleepCur.isEmpty()) 0.0 else sleepCur.map { it.hoursSlept }.average()
        val avgWaterPct = if (waterCur.isEmpty()) 0 else (waterCur.map { (it.glasses.toDouble() / max(1, it.goal)).coerceAtMost(1.5) }.average() * 100.0).roundToInt()
        val (exDelta, exPos) = AnalyticsHelpers.formatDelta(exerciseCur.size.toDouble(), exercisePrev.size.toDouble())
        val medAdherence = remember(tabletReminders, range) {
            if (tabletReminders.isEmpty()) 0 else {
                val days = minOf(range.days ?: 30, 30)
                val taken = tabletReminders.sumOf { r ->
                    AnalyticsHelpers.parseJsonStringList(r.completedDatesJson).count { AnalyticsHelpers.isInRange(it, range) }
                }
                minOf(100, ((taken.toDouble() / max(1, tabletReminders.size * days)) * 100.0).roundToInt())
            }
        }

        AnalyticsKpiGrid(
            items = listOf(
                AnalyticsKpiItem("Avg Sleep", if (avgSleep > 0) String.format(Locale.US, "%.1fh", avgSleep) else "--", if (avgSleep in 7.0..9.0) "Optimal zone" else if (avgSleep > 0) "Target 7–8h" else "Log sleep", if (avgSleep in 7.0..9.0) true else null, BrandIndigo, AppSectionIcons.HealthSleep),
                AnalyticsKpiItem("Hydration", "$avgWaterPct%", "${waterCur.size} days logged", if (avgWaterPct >= 80) true else null, BrandCyan, AppSectionIcons.Hydration),
                AnalyticsKpiItem("Workouts", "${exerciseCur.size}", exDelta ?: "${exerciseCur.sumOf { it.durationMinutes }}m total", exPos, BrandOrange, AppSectionIcons.HealthExercise),
                AnalyticsKpiItem("Med Adherence", if (tabletReminders.isEmpty()) "--" else "$medAdherence%", "${tabletReminders.size} meds", if (medAdherence >= 80) true else null, Color(0xFFE11D48), AppSectionIcons.Medicine)
            )
        )
    }

    // 2. Weight Trajectory Smooth Area/Line Chart
    item(key = "health_weight") {
        var selectedIdx by remember { mutableStateOf<Int?>(null) }
        val scoped = remember(weightLogs, range) {
            weightLogs.filter { AnalyticsHelpers.isInRange(it.date, range) }.sortedBy { it.date }
        }
        val points = remember(scoped) {
            scoped.takeLast(14).map { w ->
                val ms = AnalyticsHelpers.parseDateMillis(w.date)
                val lbl = ms?.let { AnalyticsHelpers.toMonthDayLabel(it) } ?: w.date.takeLast(5)
                ChartSeriesPoint(lbl, w.weightKg.toFloat(), lbl, String.format(Locale.US, "%.1f kg", w.weightKg))
            }
        }
        val avgWeight = if (scoped.isEmpty()) null else scoped.map { it.weightKg }.average().toFloat()
        val change = if (scoped.size >= 2) scoped.last().weightKg - scoped.first().weightKg else null

        AnalyticsChartCard(
            title = "Weight Trajectory",
            subtitle = "Logged weight trend with period average line",
            icon = AppSectionIcons.HealthWeight,
            accent = BrandViolet,
            selectedCallout = selectedIdx?.let { points.getOrNull(it)?.let { p -> "${p.fullLabel}: ${p.detail}" } },
            onClearCallout = { selectedIdx = null },
            insightText = when {
                points.isEmpty() -> "Log weight readings in Health to visualize your trajectory over time."
                change != null -> {
                    val sign = if (change > 0) "+" else ""
                    "Weight moved ${sign}${String.format(Locale.US, "%.1f", change)} kg across ${scoped.size} entries (avg ${String.format(Locale.US, "%.1f", avgWeight ?: 0f)} kg)."
                }
                else -> "Latest weight logged: ${points.last().detail}. Add more check-ins to reveal your trend."
            }
        ) {
            if (points.isEmpty()) {
                AnalyticsEmptyChartState(AppSectionIcons.HealthWeight, BrandViolet, "No weight logs", "Record a weigh-in in Health to start tracking progress.")
            } else {
                InteractiveAreaLineChart(
                    points = points,
                    lineColor = BrandViolet,
                    selectedIndex = selectedIdx,
                    onSelectIndex = { selectedIdx = it },
                    referenceLine = avgWeight,
                    valueFormatter = { String.format(Locale.US, "%.1f", it) }
                )
            }
        }
    }

    // 3. Daily Hydration vs Goal Bar Chart
    item(key = "health_hydration") {
        var selectedIdx by remember { mutableStateOf<Int?>(null) }
        val dailyMap = remember(waterCur) { waterCur.associate { it.date to it.glasses.toFloat() } }
        val goal = waterCur.lastOrNull()?.goal?.toFloat() ?: 8f
        val points = remember(dailyMap, range) {
            AnalyticsHelpers.aggregateDailyMapToBuckets(dailyMap, range, averageMode = true).map { pt ->
                pt.copy(
                    detail = "${String.format(Locale.US, "%.1f", pt.value)} glasses (goal ${goal.roundToInt()})",
                    color = if (pt.value >= goal) BrandCyan else BrandCyan.copy(alpha = 0.65f)
                )
            }
        }
        val metDays = waterCur.count { it.glasses >= max(1, it.goal) }

        AnalyticsChartCard(
            title = "Hydration vs Daily Goal",
            subtitle = "Average glasses consumed with target goal line",
            icon = AppSectionIcons.Hydration,
            accent = BrandCyan,
            badgeText = "Goal ${goal.roundToInt()}",
            selectedCallout = selectedIdx?.let { points.getOrNull(it)?.let { p -> "${p.fullLabel}: ${p.detail}" } },
            onClearCallout = { selectedIdx = null },
            insightText = if (waterCur.isNotEmpty()) {
                "You met your daily water target on $metDays of ${waterCur.size} logged day(s)."
            } else "Log daily water glasses in Health or Dashboard to track hydration consistency."
        ) {
            if (waterCur.isEmpty()) {
                AnalyticsEmptyChartState(AppSectionIcons.Hydration, BrandCyan, "No hydration logs", "Tap glasses in Dashboard or Health to track hydration.")
            } else {
                InteractiveVerticalBarChart(
                    points = points,
                    defaultBarColor = BrandCyan,
                    goalLineValue = goal,
                    selectedIndex = selectedIdx,
                    onSelectIndex = { selectedIdx = it }
                )
            }
        }
    }

    // 4. Sleep Duration & Healthy Band Area Chart
    item(key = "health_sleep") {
        var selectedIdx by remember { mutableStateOf<Int?>(null) }
        val dailyMap = remember(sleepCur) { sleepCur.associate { it.date to it.hoursSlept.toFloat() } }
        val points = remember(dailyMap, range) {
            AnalyticsHelpers.aggregateDailyMapToBuckets(dailyMap, range, averageMode = true).map { pt ->
                pt.copy(detail = String.format(Locale.US, "%.1f hrs slept", pt.value))
            }
        }
        val avgHrs = if (sleepCur.isEmpty()) 0.0 else sleepCur.map { it.hoursSlept }.average()

        AnalyticsChartCard(
            title = "Sleep Duration & Rhythm",
            subtitle = "Shaded green band marks the 7–8.5h optimal zone",
            icon = AppSectionIcons.HealthSleep,
            accent = BrandIndigo,
            selectedCallout = selectedIdx?.let { points.getOrNull(it)?.let { p -> "${p.fullLabel}: ${p.detail}" } },
            onClearCallout = { selectedIdx = null },
            insightText = when {
                sleepCur.isEmpty() -> "Log sleep sessions in Health to monitor nightly rest and recovery."
                avgHrs in 7.0..8.5 -> "Great recovery! Your ${String.format(Locale.US, "%.1fh", avgHrs)} average sits right inside the optimal 7–8.5h band."
                avgHrs < 7.0 -> "Average sleep is ${String.format(Locale.US, "%.1fh", avgHrs)}—aiming 30–45 minutes earlier can boost daytime focus."
                else -> "You're averaging ${String.format(Locale.US, "%.1fh", avgHrs)} of rest across ${sleepCur.size} night(s)."
            }
        ) {
            if (sleepCur.isEmpty()) {
                AnalyticsEmptyChartState(AppSectionIcons.HealthSleep, BrandIndigo, "No sleep logs yet", "Record bedtime and wake time in Health -> Sleep.")
            } else {
                InteractiveAreaLineChart(
                    points = points,
                    lineColor = BrandIndigo,
                    selectedIndex = selectedIdx,
                    onSelectIndex = { selectedIdx = it },
                    referenceBand = 7f..8.5f,
                    valueFormatter = { "${it.roundToInt()}h" }
                )
            }
        }
    }

    // 5. Exercise Minutes & Workout Type Toggle
    item(key = "health_exercise") {
        var mode by remember { mutableStateOf(0) } // 0 = Minutes Trend, 1 = By Workout Type
        var selectedIdx by remember { mutableStateOf<Int?>(null) }
        val dailyMins = remember(exerciseCur) {
            exerciseCur.groupBy { it.date }.mapValues { it.value.sumOf { e -> max(10, e.durationMinutes) }.toFloat() }
        }
        val trendPts = remember(dailyMins, range) {
            AnalyticsHelpers.aggregateDailyMapToBuckets(dailyMins, range).map { it.copy(detail = "${it.value.roundToInt()} mins active") }
        }
        val typeSlices = remember(exerciseCur) {
            exerciseCur.groupBy { it.exerciseType.ifBlank { "Workout" } }
                .entries.sortedByDescending { it.value.size }
                .mapIndexed { idx, (type, list) ->
                    DonutSliceItem(type, list.size.toFloat(), "${list.size} sessions", AnalyticsChartPalette.colorAt(idx))
                }
        }
        val totalMins = exerciseCur.sumOf { it.durationMinutes }

        AnalyticsChartCard(
            title = "Workout Activity",
            subtitle = if (mode == 0) "Active minutes over ${range.fullLabel}" else "Breakdown by exercise type",
            icon = AppSectionIcons.HealthExercise,
            accent = BrandOrange,
            headerAction = {
                AnalyticsSegmentedToggle(
                    options = listOf("Trend", "Types"),
                    selectedIndex = mode,
                    onSelect = { mode = it; selectedIdx = null },
                    accent = BrandOrange
                )
            },
            selectedCallout = selectedIdx?.let { idx ->
                if (mode == 0) trendPts.getOrNull(idx)?.let { "${it.fullLabel}: ${it.detail}" }
                else typeSlices.getOrNull(idx)?.let { "${it.label}: ${it.formattedValue}" }
            },
            onClearCallout = { selectedIdx = null },
            insightText = if (exerciseCur.isNotEmpty()) {
                "Logged ${exerciseCur.size} workout(s) totaling ${AnalyticsHelpers.formatMinutes(totalMins)}; favorite activity: ${typeSlices.firstOrNull()?.label ?: "General"}."
            } else "Complete workouts in Health -> Exercise to track active minutes and training mix."
        ) {
            if (exerciseCur.isEmpty()) {
                AnalyticsEmptyChartState(AppSectionIcons.HealthExercise, BrandOrange, "No workouts logged", "Log a run, gym session, or yoga workout in Health.")
            } else if (mode == 0) {
                InteractiveVerticalBarChart(points = trendPts, defaultBarColor = BrandOrange, selectedIndex = selectedIdx, onSelectIndex = { selectedIdx = it }, valueFormatter = { "${it.roundToInt()}m" })
            } else {
                InteractiveDonutChart(slices = typeSlices, centerTitle = "Workouts", centerValue = "${exerciseCur.size}", selectedIndex = selectedIdx, onSelectIndex = { selectedIdx = it })
            }
        }
    }

    // 6. Vitals Multi-Line Chart (BP Systolic/Diastolic vs Blood Sugar Toggle)
    item(key = "health_vitals") {
        var mode by remember { mutableStateOf(0) } // 0 = Blood Pressure, 1 = Blood Sugar
        var selectedIdx by remember { mutableStateOf<Int?>(null) }
        val bpLogs = remember(vitals, range) {
            vitals.filter { it.type == "blood_pressure" && AnalyticsHelpers.isInRange(it.date, range) }.sortedBy { it.date }.takeLast(12)
        }
        val sugarLogs = remember(vitals, range) {
            vitals.filter { it.type == "blood_sugar" && AnalyticsHelpers.isInRange(it.date, range) }.sortedBy { it.date }.takeLast(12)
        }

        val bpLabels = bpLogs.map { AnalyticsHelpers.parseDateMillis(it.date)?.let { ms -> AnalyticsHelpers.toMonthDayLabel(ms) } ?: it.date.takeLast(5) }
        val sysVals = bpLogs.map { it.value.split("/").getOrNull(0)?.trim()?.toFloatOrNull() ?: 120f }
        val diaVals = bpLogs.map { it.value.split("/").getOrNull(1)?.trim()?.toFloatOrNull() ?: 80f }

        val sugarPoints = sugarLogs.map { s ->
            val v = s.value.filter { it.isDigit() || it == '.' }.toFloatOrNull() ?: 0f
            val lbl = AnalyticsHelpers.parseDateMillis(s.date)?.let { AnalyticsHelpers.toMonthDayLabel(it) } ?: s.date.takeLast(5)
            ChartSeriesPoint(lbl, v, lbl, "${v.roundToInt()} mg/dL (${s.context ?: "reading"})")
        }

        AnalyticsChartCard(
            title = "Vitals History",
            subtitle = if (mode == 0) "Blood pressure systolic & diastolic trends" else "Blood glucose readings (mg/dL)",
            icon = AppSectionIcons.HealthVitals,
            accent = Color(0xFFE11D48),
            headerAction = {
                AnalyticsSegmentedToggle(
                    options = listOf("BP", "Sugar"),
                    selectedIndex = mode,
                    onSelect = { mode = it; selectedIdx = null },
                    accent = Color(0xFFE11D48)
                )
            },
            selectedCallout = selectedIdx?.let { idx ->
                if (mode == 0 && idx in bpLabels.indices) "${bpLabels[idx]}: ${sysVals[idx].roundToInt()}/${diaVals[idx].roundToInt()} mmHg"
                else if (mode == 1) sugarPoints.getOrNull(idx)?.let { "${it.fullLabel}: ${it.detail}" }
                else null
            },
            onClearCallout = { selectedIdx = null },
            insightText = if (mode == 0) {
                if (bpLogs.isEmpty()) "Log Blood Pressure readings in Health -> Vitals to plot systolic & diastolic curves."
                else "Latest BP reading: ${bpLogs.last().value} mmHg across ${bpLogs.size} reading(s)."
            } else {
                if (sugarPoints.isEmpty()) "Log Blood Sugar readings in Health -> Vitals to monitor glucose trends."
                else "Average glucose in range: ${sugarPoints.map { it.value }.average().roundToInt()} mg/dL."
            }
        ) {
            if (mode == 0) {
                if (bpLogs.isEmpty()) {
                    AnalyticsEmptyChartState(AppSectionIcons.HealthVitals, Color(0xFFE11D48), "No BP readings", "Add blood pressure readings in Health -> Vitals.")
                } else {
                    InteractiveMultiLineChart(
                        labels = bpLabels,
                        series = listOf(
                            MultiSeriesLine("Systolic", BrandRose, sysVals),
                            MultiSeriesLine("Diastolic", BrandViolet, diaVals)
                        ),
                        selectedIndex = selectedIdx,
                        onSelectIndex = { selectedIdx = it }
                    )
                }
            } else {
                if (sugarPoints.isEmpty()) {
                    AnalyticsEmptyChartState(AppSectionIcons.HealthVitals, BrandAmber, "No blood sugar logs", "Add glucose readings in Health -> Vitals.")
                } else {
                    InteractiveAreaLineChart(points = sugarPoints, lineColor = BrandAmber, selectedIndex = selectedIdx, onSelectIndex = { selectedIdx = it })
                }
            }
        }
    }

    // 7. Symptoms Severity Breakdown + Medicine Adherence
    item(key = "health_symptoms_meds") {
        var selectedIdx by remember { mutableStateOf<Int?>(null) }
        val scopedIssues = remember(healthIssues, range) { healthIssues.filter { AnalyticsHelpers.isInRange(it.date, range) } }
        val mild = scopedIssues.count { it.severity.equals("mild", true) }
        val mod = scopedIssues.count { it.severity.equals("moderate", true) }
        val sev = scopedIssues.count { it.severity.equals("severe", true) }
        val bars = listOf(
            ChartSeriesPoint("Mild", mild.toFloat(), "Mild Symptoms", "$mild logged", BrandCyan),
            ChartSeriesPoint("Moderate", mod.toFloat(), "Moderate Symptoms", "$mod logged", BrandAmber),
            ChartSeriesPoint("Severe", sev.toFloat(), "Severe Symptoms", "$sev logged", BrandRose)
        )

        AnalyticsChartCard(
            title = "Symptom Burden & Recovery",
            subtitle = "Logged symptoms by severity in ${range.fullLabel}",
            icon = AppSectionIcons.HealthSymptoms,
            accent = BrandPink,
            selectedCallout = selectedIdx?.let { bars.getOrNull(it)?.let { b -> "${b.fullLabel}: ${b.detail}" } },
            onClearCallout = { selectedIdx = null },
            insightText = if (scopedIssues.isEmpty()) {
                "No health symptoms logged during ${range.fullLabel}."
            } else {
                val resolved = scopedIssues.count { it.resolved }
                "$resolved of ${scopedIssues.size} logged symptom(s) have already been marked resolved."
            }
        ) {
            if (scopedIssues.isEmpty()) {
                AnalyticsEmptyChartState(AppSectionIcons.HealthSymptoms, BrandGreen, "Feeling well!", "No symptoms logged in this time range.")
            } else {
                InteractiveVerticalBarChart(points = bars, defaultBarColor = BrandPink, selectedIndex = selectedIdx, onSelectIndex = { selectedIdx = it })
            }
        }
    }

    // 8. Conditional Female Cycle Analytics
    if (isFemale && periodCycles.isNotEmpty()) {
        item(key = "health_cycle_analytics") {
            var selectedIdx by remember { mutableStateOf<Int?>(null) }
            val points = periodCycles.sortedBy { it.startDate }.takeLast(8).map { c ->
                val lbl = AnalyticsHelpers.parseDateMillis(c.startDate)?.let { AnalyticsHelpers.toMonthDayLabel(it) } ?: c.startDate.takeLast(5)
                ChartSeriesPoint(lbl, c.cycleLengthDays.toFloat(), lbl, "Cycle ${c.cycleLengthDays}d • Period ${c.durationDays}d", BrandPink)
            }
            val avgCycle = periodCycles.map { it.cycleLengthDays }.average().roundToInt()

            AnalyticsChartCard(
                title = "Cycle Length Consistency",
                subtitle = "Historical cycle lengths across logged periods",
                icon = AppSectionIcons.HealthCycle,
                accent = BrandPink,
                badgeText = "Avg ${avgCycle}d",
                selectedCallout = selectedIdx?.let { points.getOrNull(it)?.let { p -> "${p.fullLabel}: ${p.detail}" } },
                onClearCallout = { selectedIdx = null },
                insightText = "Your average cycle length is $avgCycle days across ${periodCycles.size} recorded cycle(s)."
            ) {
                InteractiveVerticalBarChart(points = points, defaultBarColor = BrandPink, goalLineValue = avgCycle.toFloat(), selectedIndex = selectedIdx, onSelectIndex = { selectedIdx = it }, valueFormatter = { "${it.roundToInt()}d" })
            }
        }
    }
}
