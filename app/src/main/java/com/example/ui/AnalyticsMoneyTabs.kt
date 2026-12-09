package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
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
import com.example.data.*
import com.example.ui.theme.*
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

// ═════════════════════════════════════════════════════════════════════════════
// 1. OVERVIEW HUB TAB (CROSS-SECTION INTELLIGENCE + JUMP TO ANY SECTION)
// ═════════════════════════════════════════════════════════════════════════════

fun LazyListScope.overviewAnalyticsItems(
    range: AnalyticsTimeRange,
    tasks: List<TaskEntity>,
    habits: List<HabitEntity>,
    badHabits: List<TrackWiseViewModel.BadHabitSpec>,
    financeLogs: List<FinanceLogEntity>,
    netWorthItems: List<NetWorthItemEntity>,
    stockTrades: List<StockTradeEntity>,
    waterLogs: List<WaterLogEntity>,
    sleepLogs: List<SleepLogEntity>,
    exerciseLogs: List<ExerciseLogEntity>,
    notes: List<NoteEntity>,
    birthdays: List<BirthdayEntity>,
    wishlist: List<WishItemEntity>,
    groceries: List<GroceryItemEntity>,
    tasbihZikars: List<TasbihZikarItem>,
    telemetry: TrackWiseViewModel.AnalyticsTelemetry,
    onJumpToTab: (AnalyticsSectionTab) -> Unit
) {
    // 1. Cross-section KPI Strip
    item(key = "overview_kpis") {
        val tasksDoneCur = remember(tasks, range) {
            tasks.count { it.completed && (AnalyticsHelpers.isInRange(it.completedAt ?: it.deadline, range) || range == AnalyticsTimeRange.ALL) }
        }
        val tasksDonePrev = remember(tasks, range) {
            tasks.count { it.completed && AnalyticsHelpers.isInPreviousRange(it.completedAt ?: it.deadline, range) }
        }
        val (taskDelta, taskPos) = AnalyticsHelpers.formatDelta(tasksDoneCur.toDouble(), tasksDonePrev.toDouble())

        val finCur = remember(financeLogs, range) { financeLogs.filter { AnalyticsHelpers.isInRange(it.date, range) } }
        val finPrev = remember(financeLogs, range) { financeLogs.filter { AnalyticsHelpers.isInPreviousRange(it.date, range) } }
        val netCur = finCur.filter { it.type == "income" }.sumOf { it.amount } - finCur.filter { it.type == "expense" }.sumOf { it.amount }
        val netPrev = finPrev.filter { it.type == "income" }.sumOf { it.amount } - finPrev.filter { it.type == "expense" }.sumOf { it.amount }
        val (netDelta, netPos) = AnalyticsHelpers.formatDelta(netCur, netPrev)

        val activeStreaks = habits.count { it.streak > 0 }
        val bestStreak = habits.maxOfOrNull { it.streak } ?: 0

        // Composite Life Score (0..100) from active tracked pillars
        val taskRate = if (tasks.isEmpty()) 0f else (tasks.count { it.completed }.toFloat() / tasks.size) * 100f
        val habitRate = if (habits.isEmpty()) 0f else minOf(100f, habits.map { it.streak }.average().toFloat() * 12f)
        val healthRate = remember(waterLogs, sleepLogs, exerciseLogs, range) {
            val w = waterLogs.filter { AnalyticsHelpers.isInRange(it.date, range) }
            val wScore = if (w.isEmpty()) 0f else (w.map { (it.glasses.toFloat() / max(1, it.goal)).coerceAtMost(1f) }.average().toFloat() * 100f)
            val s = sleepLogs.filter { AnalyticsHelpers.isInRange(it.date, range) }
            val sScore = if (s.isEmpty()) 0f else (s.map { (it.hoursSlept / 8.0).coerceAtMost(1.0) }.average().toFloat() * 100f)
            val active = listOf(wScore, sScore).filter { it > 0f }
            if (active.isEmpty()) 0f else active.average().toFloat()
        }
        val financeScore = remember(finCur) {
            val inc = finCur.filter { it.type == "income" }.sumOf { it.amount }
            val exp = finCur.filter { it.type == "expense" }.sumOf { it.amount }
            if (inc <= 0.0) if (finCur.isEmpty()) 0f else 50f
            else (((inc - exp) / inc) * 100.0).coerceIn(10.0, 100.0).toFloat()
        }
        val focusScore = minOf(100f, (telemetry.focusMinutesTotal / 300f) * 100f)
        val scores = listOf(taskRate, habitRate, healthRate, financeScore, focusScore).filter { it > 0f }
        val overallScore = if (scores.isEmpty()) 0 else scores.average().roundToInt()

        AnalyticsKpiGrid(
            items = listOf(
                AnalyticsKpiItem(
                    label = "Life Score",
                    value = "$overallScore / 100",
                    deltaText = "${scores.size} active pillars",
                    deltaPositive = if (overallScore >= 60) true else null,
                    accent = BrandViolet,
                    icon = AppSectionIcons.Analytics
                ),
                AnalyticsKpiItem(
                    label = "Net Cash Flow",
                    value = AnalyticsHelpers.formatMoney(netCur),
                    deltaText = netDelta ?: range.shortLabel,
                    deltaPositive = netPos,
                    accent = if (netCur >= 0) BrandGreen else BrandRose,
                    icon = AppSectionIcons.Finance
                ),
                AnalyticsKpiItem(
                    label = "Tasks Done",
                    value = "$tasksDoneCur",
                    deltaText = taskDelta ?: "${tasks.size} total",
                    deltaPositive = taskPos,
                    accent = BrandIndigo,
                    icon = AppSectionIcons.Tasks
                ),
                AnalyticsKpiItem(
                    label = "Active Streaks",
                    value = "$activeStreaks",
                    deltaText = if (bestStreak > 0) "Best ${bestStreak}d" else "Start a streak",
                    deltaPositive = if (bestStreak >= 3) true else null,
                    accent = BrandCyan,
                    icon = AppSectionIcons.Habits
                )
            )
        )
    }

    // 2. Life Balance Radar Chart
    item(key = "overview_radar") {
        val axes = remember(tasks, habits, financeLogs, waterLogs, sleepLogs, exerciseLogs, telemetry, badHabits, range) {
            val taskScore = if (tasks.isEmpty()) 15f else (tasks.count { it.completed }.toFloat() / tasks.size) * 100f
            val habitScore = if (habits.isEmpty()) 15f else minOf(100f, (habits.count { it.streak > 0 }.toFloat() / habits.size) * 70f + minOf(30f, (habits.maxOfOrNull { it.streak } ?: 0) * 3f))
            val finCur = financeLogs.filter { AnalyticsHelpers.isInRange(it.date, range) }
            val inc = finCur.filter { it.type == "income" }.sumOf { it.amount }
            val exp = finCur.filter { it.type == "expense" }.sumOf { it.amount }
            val finScore = when {
                finCur.isEmpty() -> 15f
                inc <= 0.0 -> 40f
                else -> (((inc - exp) / inc) * 100.0).coerceIn(15.0, 100.0).toFloat()
            }
            val wCur = waterLogs.filter { AnalyticsHelpers.isInRange(it.date, range) }
            val sCur = sleepLogs.filter { AnalyticsHelpers.isInRange(it.date, range) }
            val eCur = exerciseLogs.filter { AnalyticsHelpers.isInRange(it.date, range) && it.completed }
            val healthScore = if (wCur.isEmpty() && sCur.isEmpty() && eCur.isEmpty()) 15f else {
                val wPart = if (wCur.isEmpty()) 0f else wCur.map { (it.glasses.toFloat() / max(1, it.goal)).coerceAtMost(1f) }.average().toFloat() * 40f
                val sPart = if (sCur.isEmpty()) 0f else sCur.map { (it.hoursSlept / 8.0).coerceAtMost(1.0) }.average().toFloat() * 35f
                val ePart = minOf(25f, eCur.size * 5f)
                (wPart + sPart + ePart).coerceIn(15f, 100f)
            }
            val focusScore = if (telemetry.focusMinutesTotal == 0) 15f else minOf(100f, 20f + telemetry.focusMinutesTotal * 0.4f)
            val disciplineScore = if (badHabits.isEmpty()) 15f else {
                val avoided = badHabits.sumOf { it.avoidedCount }
                val slipped = badHabits.sumOf { it.slippedCount }
                if (avoided + slipped == 0) 50f else ((avoided.toFloat() / (avoided + slipped)) * 100f).coerceIn(15f, 100f)
            }
            listOf(
                RadarAxisItem("Finance", finScore, BrandGreen, AnalyticsSectionTab.FINANCE, "Finance health ${finScore.roundToInt()}/100"),
                RadarAxisItem("Tasks", taskScore, BrandIndigo, AnalyticsSectionTab.TASKS, "${tasks.count { it.completed }}/${tasks.size} tasks completed"),
                RadarAxisItem("Habits", habitScore, BrandCyan, AnalyticsSectionTab.HABITS, "${habits.count { it.streak > 0 }} active streaks"),
                RadarAxisItem("Health", healthScore, Color(0xFFE11D48), AnalyticsSectionTab.HEALTH, "${wCur.size} water · ${sCur.size} sleep · ${eCur.size} workouts"),
                RadarAxisItem("Focus", focusScore, BrandViolet, AnalyticsSectionTab.FOCUS, "${AnalyticsHelpers.formatMinutes(telemetry.focusMinutesTotal)} deep work"),
                RadarAxisItem("Breaker", disciplineScore, BrandRose, AnalyticsSectionTab.HABIT_BREAKER, "Discipline index ${disciplineScore.roundToInt()}/100")
            )
        }
        var selectedAxis by remember { mutableStateOf<Int?>(null) }
        val strongest = axes.maxByOrNull { it.score }
        val weakest = axes.minByOrNull { it.score }

        AnalyticsChartCard(
            title = "Life Balance Radar",
            subtitle = "Six-pillar snapshot across your daily life",
            icon = AppSectionIcons.Analytics,
            accent = BrandViolet,
            badgeText = range.shortLabel,
            selectedCallout = selectedAxis?.let { idx ->
                val a = axes[idx]
                "${a.label}: ${a.score.roundToInt()}/100 — ${a.summaryText}"
            },
            onClearCallout = { selectedAxis = null },
            insightText = if (strongest != null && weakest != null) {
                "${strongest.label} leads your balance (${strongest.score.roundToInt()}/100), while ${weakest.label} (${weakest.score.roundToInt()}/100) offers the biggest room to grow."
            } else "Log activity across sections to build your personalized radar."
        ) {
            InteractiveLifeRadarChart(
                axes = axes,
                selectedIndex = selectedAxis,
                onSelectIndex = { selectedAxis = it }
            )
        }
    }

    // 3. Unified Cross-Section Activity Heatmap
    item(key = "overview_heatmap") {
        val cells = remember(tasks, habits, financeLogs, waterLogs, exerciseLogs, notes, telemetry) {
            val counts = mutableMapOf<String, Int>()
            fun bump(dateStr: String?, amount: Int = 1) {
                val ms = AnalyticsHelpers.parseDateMillis(dateStr) ?: return
                val k = AnalyticsHelpers.toDateKey(ms)
                counts[k] = (counts[k] ?: 0) + amount
            }
            tasks.filter { it.completed }.forEach { bump(it.completedAt ?: it.deadline) }
            habits.forEach { h -> AnalyticsHelpers.parseJsonStringList(h.daysCompletedJson).forEach { bump(it) } }
            financeLogs.forEach { bump(it.date) }
            waterLogs.filter { it.glasses > 0 }.forEach { bump(it.date) }
            exerciseLogs.filter { it.completed }.forEach { bump(it.date) }
            notes.forEach { bump(it.updatedAt.ifBlank { it.createdAt }) }
            telemetry.focusSessions.forEach { bump(it.date) }
            telemetry.dailyTasbihTaps.forEach { (d, _) -> bump(d) }
            AnalyticsHelpers.buildHeatmapCells(counts, weeks = 10, unitSingular = "logged action", unitPlural = "logged actions")
        }
        var selectedCell by remember { mutableStateOf<Int?>(null) }
        val activeDays = cells.count { it.count > 0 }
        val peakDay = cells.maxByOrNull { it.count }

        AnalyticsChartCard(
            title = "Unified Activity Heatmap",
            subtitle = "Last 70 days across all TrackWise sections",
            icon = AppSectionIcons.Calendar,
            accent = BrandViolet,
            badgeText = "$activeDays/70d",
            selectedCallout = selectedCell?.let { cells.getOrNull(it)?.detail },
            onClearCallout = { selectedCell = null },
            insightText = if (activeDays > 0 && peakDay != null && peakDay.count > 0) {
                "You stayed active on $activeDays of the last 70 days, peaking on ${peakDay.displayLabel} with ${peakDay.count} logged actions."
            } else "Complete a task, habit, workout, or expense log to light up your 70-day activity grid."
        ) {
            InteractiveActivityHeatmap(
                cells = cells,
                baseColor = BrandViolet,
                selectedIndex = selectedCell,
                onSelectIndex = { selectedCell = it }
            )
        }
    }

    // 4. Section Momentum Grouped Bar Chart (Current vs Previous Period)
    item(key = "overview_momentum") {
        val entries = remember(tasks, habits, financeLogs, exerciseLogs, notes, range) {
            fun countPeriod(dates: List<String?>): Pair<Float, Float> {
                val cur = dates.count { AnalyticsHelpers.isInRange(it, range) }.toFloat()
                val prev = dates.count { AnalyticsHelpers.isInPreviousRange(it, range) }.toFloat()
                return cur to prev
            }
            val (tC, tP) = countPeriod(tasks.filter { it.completed }.map { it.completedAt ?: it.deadline })
            val (hC, hP) = countPeriod(habits.flatMap { AnalyticsHelpers.parseJsonStringList(it.daysCompletedJson) })
            val (fC, fP) = countPeriod(financeLogs.map { it.date })
            val (eC, eP) = countPeriod(exerciseLogs.filter { it.completed }.map { it.date })
            val (nC, nP) = countPeriod(notes.map { it.updatedAt.ifBlank { it.createdAt } })
            listOf(
                GroupedBarEntry("Tasks", "Completed Tasks", listOf(tC, tP), "Current: ${tC.roundToInt()} • Prev: ${tP.roundToInt()}"),
                GroupedBarEntry("Habits", "Habit Check-ins", listOf(hC, hP), "Current: ${hC.roundToInt()} • Prev: ${hP.roundToInt()}"),
                GroupedBarEntry("Finance", "Finance Logs", listOf(fC, fP), "Current: ${fC.roundToInt()} • Prev: ${fP.roundToInt()}"),
                GroupedBarEntry("Health", "Workouts", listOf(eC, eP), "Current: ${eC.roundToInt()} • Prev: ${eP.roundToInt()}"),
                GroupedBarEntry("Notes", "Notes Touched", listOf(nC, nP), "Current: ${nC.roundToInt()} • Prev: ${nP.roundToInt()}")
            )
        }
        var selectedIdx by remember { mutableStateOf<Int?>(null) }
        val totalCur = entries.sumOf { it.values[0].toDouble() }.roundToInt()
        val totalPrev = entries.sumOf { it.values[1].toDouble() }.roundToInt()

        AnalyticsChartCard(
            title = "Section Momentum",
            subtitle = "Current ${range.shortLabel} vs previous period activity",
            icon = Icons.Rounded.TrendingUp,
            accent = BrandCyan,
            selectedCallout = selectedIdx?.let { entries.getOrNull(it)?.let { e -> "${e.fullLabel} — ${e.detail}" } },
            onClearCallout = { selectedIdx = null },
            insightText = when {
                range == AnalyticsTimeRange.ALL -> "Switch to 7D, 30D, 3M, or 1Y to compare current momentum directly against the previous window."
                totalCur >= totalPrev && totalCur > 0 -> "Total activity is up ($totalCur vs $totalPrev in the previous window). Keep your momentum rolling."
                totalPrev > 0 -> "Activity dipped slightly ($totalCur vs $totalPrev previously)—tap any section below to pinpoint where to refocus."
                else -> "Start logging in Tasks, Habits, Finance, Health, or Notes to track period-over-period growth."
            }
        ) {
            InteractiveGroupedBarChart(
                entries = entries,
                seriesNames = listOf("Current ${range.shortLabel}", "Previous"),
                seriesColors = listOf(BrandCyan, BrandViolet.copy(alpha = 0.55f)),
                selectedIndex = selectedIdx,
                onSelectIndex = { selectedIdx = it }
            )
        }
    }

    // 5. Quick-Jump Section Snapshot Grid
    item(key = "overview_jump_grid") {
        val jumpCards = remember(
            financeLogs, stockTrades, tasks, habits, badHabits, waterLogs,
            telemetry, notes, birthdays, wishlist, groceries, tasbihZikars, netWorthItems
        ) {
            val closedPnL = stockTrades.filter { it.isClosed }.sumOf { it.netRealizedPnL ?: it.netProfit }
            val netWorth = netWorthItems.filter { it.type == "asset" }.sumOf { it.amount } -
                netWorthItems.filter { it.type != "asset" }.sumOf { it.amount }
            listOf(
                Triple(AnalyticsSectionTab.FINANCE, AnalyticsHelpers.formatMoney(netWorth), "${financeLogs.size} logs"),
                Triple(AnalyticsSectionTab.STOCKS, AnalyticsHelpers.formatMoney(closedPnL), "${stockTrades.size} trades"),
                Triple(AnalyticsSectionTab.TASKS, "${tasks.count { it.completed }}/${tasks.size}", "completed"),
                Triple(AnalyticsSectionTab.HABITS, "${habits.count { it.streak > 0 }}/${habits.size}", "streaking"),
                Triple(AnalyticsSectionTab.HABIT_BREAKER, "${badHabits.sumOf { it.avoidedCount }}", "urges resisted"),
                Triple(AnalyticsSectionTab.HEALTH, "${waterLogs.size + sleepLogs.size + exerciseLogs.size}", "health entries"),
                Triple(AnalyticsSectionTab.FOCUS, AnalyticsHelpers.formatMinutes(telemetry.focusMinutesTotal), "${telemetry.focusSessionsTotal} sessions"),
                Triple(AnalyticsSectionTab.NOTES, "${notes.size}", "saved notes"),
                Triple(AnalyticsSectionTab.OCCASIONS, "${birthdays.size}", "countdowns"),
                Triple(AnalyticsSectionTab.WISHLIST, "${wishlist.count { it.purchased }}/${wishlist.size}", "purchased"),
                Triple(AnalyticsSectionTab.GROCERIES, "${groceries.count { it.completed }}/${groceries.size}", "checked"),
                Triple(AnalyticsSectionTab.TASBIH, "${telemetry.tasbihLifetimeTaps}", "total taps")
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "EXPLORE BY SECTION",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            jumpCards.chunked(2).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    row.forEach { (tab, metric, sub) ->
                        Surface(
                            onClick = { onJumpToTab(tab) },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            border = BorderStroke(1.dp, tab.accent.copy(alpha = 0.2f)),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("overview_jump_${tab.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                SectionIconBadge(icon = tab.icon, tint = tab.accent, size = 34.dp, isActive = true)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tab.label, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(metric, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = tab.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(sub, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                }
                            }
                        }
                    }
                    if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// 2. FINANCE & NET WORTH ANALYTICS TAB
// ═════════════════════════════════════════════════════════════════════════════

fun LazyListScope.financeAnalyticsItems(
    range: AnalyticsTimeRange,
    financeLogs: List<FinanceLogEntity>,
    netWorthItems: List<NetWorthItemEntity>,
    auditExactMonth: Boolean,
    onToggleAuditExactMonth: (Boolean) -> Unit,
    selectedMonth: Int,
    onSelectMonth: (Int) -> Unit,
    selectedYear: Int,
    onSelectYear: (Int) -> Unit
) {
    val monthNames = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )
    val yearMonthPrefix = String.format(Locale.US, "%04d-%02d", selectedYear, selectedMonth)
    val filteredLogs = if (auditExactMonth) {
        financeLogs.filter { it.date.startsWith(yearMonthPrefix) }
    } else {
        financeLogs.filter { AnalyticsHelpers.isInRange(it.date, range) }
    }
    val prevLogs = if (auditExactMonth) {
        val prevCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, selectedYear)
            set(Calendar.MONTH, selectedMonth - 1)
            add(Calendar.MONTH, -1)
        }
        val prevPrefix = String.format(Locale.US, "%04d-%02d", prevCal.get(Calendar.YEAR), prevCal.get(Calendar.MONTH) + 1)
        financeLogs.filter { it.date.startsWith(prevPrefix) }
    } else {
        financeLogs.filter { AnalyticsHelpers.isInPreviousRange(it.date, range) }
    }

    // Optional Calendar Month Audit Strip
    item(key = "finance_period_audit") {
        var showMonthSheet by remember { mutableStateOf(false) }
        var showYearMenu by remember { mutableStateOf(false) }
        val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }
        val yearsList = remember(currentYear) { (currentYear - 2..currentYear + 2).toList() }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                AnalyticsSegmentedToggle(
                    options = listOf("Range (${range.shortLabel})", "Exact Month"),
                    selectedIndex = if (auditExactMonth) 1 else 0,
                    onSelect = { onToggleAuditExactMonth(it == 1) },
                    accent = BrandGreen
                )
                if (auditExactMonth) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box {
                            Surface(
                                onClick = { showMonthSheet = true },
                                shape = RoundedCornerShape(10.dp),
                                color = BrandViolet.copy(alpha = 0.13f),
                                border = BorderStroke(1.dp, BrandViolet.copy(alpha = 0.3f))
                            ) {
                                Text(
                                    text = monthNames.getOrElse(selectedMonth - 1) { "Jan" }.take(3),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandViolet,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                            AppThemedSelectorSheet(
                                visible = showMonthSheet,
                                title = "Audit Month",
                                subtitle = "Filter finance charts to a specific calendar month",
                                headerIcon = AppSectionIcons.Calendar,
                                headerIconTint = BrandViolet,
                                options = monthNames.mapIndexed { i, m ->
                                    AppDropdownOption(
                                        value = i + 1,
                                        label = m,
                                        badgeText = String.format(Locale.US, "%02d", i + 1),
                                        badgeColor = BrandViolet,
                                        icon = AppSectionIcons.Calendar,
                                        iconTint = BrandViolet
                                    )
                                },
                                selectedValue = selectedMonth,
                                onSelect = onSelectMonth,
                                onDismiss = { showMonthSheet = false },
                                showSearch = true,
                                searchPlaceholder = "Search month..."
                            )
                        }
                        Box {
                            Surface(
                                onClick = { showYearMenu = true },
                                shape = RoundedCornerShape(10.dp),
                                color = BrandGreen.copy(alpha = 0.13f),
                                border = BorderStroke(1.dp, BrandGreen.copy(alpha = 0.3f))
                            ) {
                                Text(
                                    text = "$selectedYear",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandGreen,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                            AppThemedOptionsMenu(
                                expanded = showYearMenu,
                                onDismissRequest = { showYearMenu = false },
                                options = yearsList.map { y ->
                                    AppDropdownOption(y, "$y", icon = AppSectionIcons.Finance, iconTint = BrandGreen)
                                },
                                selectedValue = selectedYear,
                                onSelect = onSelectYear,
                                minWidth = 148.dp
                            )
                        }
                    }
                }
            }
        }
    }

    // 1. Top KPI Strip
    item(key = "finance_kpis") {
        val incCur = filteredLogs.filter { it.type == "income" }.sumOf { it.amount }
        val expCur = filteredLogs.filter { it.type == "expense" }.sumOf { it.amount }
        val savCur = filteredLogs.filter { it.type == "savings" }.sumOf { it.amount }
        val netSaved = max(savCur, incCur - expCur)
        val savingsRate = if (incCur > 0) ((netSaved / incCur) * 100.0).coerceIn(-100.0, 100.0) else 0.0

        val incPrev = prevLogs.filter { it.type == "income" }.sumOf { it.amount }
        val expPrev = prevLogs.filter { it.type == "expense" }.sumOf { it.amount }
        val savPrev = prevLogs.filter { it.type == "savings" }.sumOf { it.amount }

        val (incDelta, incPos) = AnalyticsHelpers.formatDelta(incCur, incPrev, higherIsBetter = true)
        val (expDelta, expPos) = AnalyticsHelpers.formatDelta(expCur, expPrev, higherIsBetter = false)
        val (savDelta, savPos) = AnalyticsHelpers.formatDelta(savCur, savPrev, higherIsBetter = true)

        AnalyticsKpiGrid(
            items = listOf(
                AnalyticsKpiItem("Income", AnalyticsHelpers.formatMoney(incCur), incDelta, incPos, BrandGreen, Icons.Rounded.ArrowDownward),
                AnalyticsKpiItem("Expenses", AnalyticsHelpers.formatMoney(expCur), expDelta, expPos, BrandRose, Icons.Rounded.ArrowUpward),
                AnalyticsKpiItem("Saved", AnalyticsHelpers.formatMoney(savCur), savDelta, savPos, BrandCyan, AppSectionIcons.NetWorth),
                AnalyticsKpiItem(
                    "Savings Rate",
                    "${savingsRate.roundToInt()}%",
                    if (savingsRate >= 20) "Healthy buffer" else if (incCur > 0) "Target 20%+" else "Log income",
                    if (savingsRate >= 20) true else if (incCur > 0) false else null,
                    BrandViolet,
                    AppSectionIcons.Finance
                )
            )
        )
    }

    // 2. Cash Flow Trend (Grouped Income vs Expense OR Net Area toggle)
    item(key = "finance_cashflow_chart") {
        var mode by remember { mutableStateOf(0) } // 0 = Grouped In/Out, 1 = Net Curve
        var selectedIdx by remember { mutableStateOf<Int?>(null) }

        val incDaily = remember(filteredLogs) {
            filteredLogs.filter { it.type == "income" }.groupBy { it.date }.mapValues { it.value.sumOf { l -> l.amount }.toFloat() }
        }
        val expDaily = remember(filteredLogs) {
            filteredLogs.filter { it.type == "expense" }.groupBy { it.date }.mapValues { it.value.sumOf { l -> l.amount }.toFloat() }
        }
        val effectiveRange = if (auditExactMonth) AnalyticsTimeRange.D30 else range
        val incBuckets = remember(incDaily, effectiveRange) { AnalyticsHelpers.aggregateDailyMapToBuckets(incDaily, effectiveRange) }
        val expBuckets = remember(expDaily, effectiveRange) { AnalyticsHelpers.aggregateDailyMapToBuckets(expDaily, effectiveRange) }
        val grouped = remember(incBuckets, expBuckets) {
            incBuckets.indices.map { i ->
                val inc = incBuckets[i].value
                val exp = expBuckets.getOrElse(i) { ChartSeriesPoint("", 0f) }.value
                GroupedBarEntry(
                    label = incBuckets[i].label,
                    fullLabel = incBuckets[i].fullLabel,
                    values = listOf(inc, exp),
                    detail = "In ${AnalyticsHelpers.formatMoney(inc.toDouble())} • Out ${AnalyticsHelpers.formatMoney(exp.toDouble())}"
                )
            }
        }
        val netCurve = remember(incBuckets, expBuckets) {
            incBuckets.indices.map { i ->
                val net = incBuckets[i].value - expBuckets.getOrElse(i) { ChartSeriesPoint("", 0f) }.value
                ChartSeriesPoint(
                    label = incBuckets[i].label,
                    value = net,
                    fullLabel = incBuckets[i].fullLabel,
                    detail = "Net ${AnalyticsHelpers.formatMoney(net.toDouble())}"
                )
            }
        }
        val hasData = filteredLogs.any { it.type == "income" || it.type == "expense" }
        val totalInc = filteredLogs.filter { it.type == "income" }.sumOf { it.amount }
        val totalExp = filteredLogs.filter { it.type == "expense" }.sumOf { it.amount }

        AnalyticsChartCard(
            title = "Cash Flow Trend",
            subtitle = "Income vs expenses across ${if (auditExactMonth) monthNames[selectedMonth - 1] else range.fullLabel}",
            icon = AppSectionIcons.Finance,
            accent = BrandGreen,
            headerAction = {
                AnalyticsSegmentedToggle(
                    options = listOf("Bars", "Net"),
                    selectedIndex = mode,
                    onSelect = { mode = it; selectedIdx = null },
                    accent = BrandGreen
                )
            },
            selectedCallout = selectedIdx?.let { idx ->
                if (mode == 0) grouped.getOrNull(idx)?.let { "${it.fullLabel}: ${it.detail}" }
                else netCurve.getOrNull(idx)?.let { "${it.fullLabel}: ${it.detail}" }
            },
            onClearCallout = { selectedIdx = null },
            insightText = when {
                !hasData -> "Log your income and expenses in Finance to visualize cash flow trends."
                totalInc >= totalExp -> "You stayed cash-flow positive by ${AnalyticsHelpers.formatMoneyFull(totalInc - totalExp)} in this period."
                else -> "Expenses exceeded income by ${AnalyticsHelpers.formatMoneyFull(totalExp - totalInc)}—check the category breakdown below."
            }
        ) {
            if (!hasData) {
                AnalyticsEmptyChartState(AppSectionIcons.Finance, BrandGreen, "No cash flow entries", "Add income or expense logs in Finance for this period.")
            } else if (mode == 0) {
                InteractiveGroupedBarChart(
                    entries = grouped,
                    seriesNames = listOf("Income", "Expense"),
                    seriesColors = listOf(BrandGreen, BrandRose),
                    selectedIndex = selectedIdx,
                    onSelectIndex = { selectedIdx = it },
                    valueFormatter = { AnalyticsHelpers.formatMoney(it.toDouble()) }
                )
            } else {
                InteractiveAreaLineChart(
                    points = netCurve,
                    lineColor = if (totalInc >= totalExp) BrandGreen else BrandRose,
                    selectedIndex = selectedIdx,
                    onSelectIndex = { selectedIdx = it },
                    allowNegative = true,
                    referenceLine = 0f,
                    valueFormatter = { AnalyticsHelpers.formatMoney(it.toDouble()) }
                )
            }
        }
    }

    // 3. Expense Category Donut Chart
    item(key = "finance_expense_donut") {
        var selectedSlice by remember { mutableStateOf<Int?>(null) }
        val expenses = remember(filteredLogs) { filteredLogs.filter { it.type == "expense" } }
        val totalExp = expenses.sumOf { it.amount }
        val slices = remember(expenses) {
            expenses.groupBy { it.category.ifBlank { "General" } }
                .mapValues { it.value.sumOf { l -> l.amount } }
                .entries.sortedByDescending { it.value }
                .mapIndexed { idx, e ->
                    DonutSliceItem(
                        label = e.key,
                        value = e.value.toFloat(),
                        formattedValue = AnalyticsHelpers.formatMoney(e.value),
                        color = AnalyticsChartPalette.colorAt(idx)
                    )
                }
        }
        val top = slices.firstOrNull()
        val topPct = if (top != null && totalExp > 0) ((top.value / totalExp) * 100.0).roundToInt() else 0

        AnalyticsChartCard(
            title = "Expense Breakdown",
            subtitle = "Spending share by category",
            icon = Icons.Rounded.PieChart,
            accent = BrandRose,
            selectedCallout = selectedSlice?.let { idx ->
                slices.getOrNull(idx)?.let { s ->
                    val pct = if (totalExp > 0) ((s.value / totalExp) * 100.0).roundToInt() else 0
                    "${s.label}: ${AnalyticsHelpers.formatMoneyFull(s.value.toDouble())} ($pct% of spending)"
                }
            },
            onClearCallout = { selectedSlice = null },
            insightText = if (top != null) {
                "${top.label} is your largest expense category at $topPct% (${AnalyticsHelpers.formatMoneyFull(top.value.toDouble())})."
            } else "No expense logs recorded for this period."
        ) {
            if (slices.isEmpty()) {
                AnalyticsEmptyChartState(Icons.Rounded.PieChart, BrandRose, "No expenses logged", "Record expenses in Finance to see your category donut.")
            } else {
                InteractiveDonutChart(
                    slices = slices,
                    centerTitle = "Total Spend",
                    centerValue = AnalyticsHelpers.formatMoney(totalExp),
                    selectedIndex = selectedSlice,
                    onSelectIndex = { selectedSlice = it }
                )
            }
        }
    }

    // 4. Savings & Investment Allocation Donut
    item(key = "finance_savings_donut") {
        var selectedSlice by remember { mutableStateOf<Int?>(null) }
        val savings = remember(filteredLogs) { filteredLogs.filter { it.type == "savings" } }
        val totalSav = savings.sumOf { it.amount }
        val slices = remember(savings) {
            savings.groupBy { it.category.ifBlank { "Savings" } }
                .mapValues { it.value.sumOf { l -> l.amount } }
                .entries.sortedByDescending { it.value }
                .mapIndexed { idx, e ->
                    DonutSliceItem(
                        label = e.key,
                        value = e.value.toFloat(),
                        formattedValue = AnalyticsHelpers.formatMoney(e.value),
                        color = AnalyticsChartPalette.colorAt(idx + 2)
                    )
                }
        }
        val top = slices.firstOrNull()

        AnalyticsChartCard(
            title = "Savings & Investments",
            subtitle = "Where your saved capital is allocated",
            icon = AppSectionIcons.NetWorth,
            accent = BrandCyan,
            selectedCallout = selectedSlice?.let { idx ->
                slices.getOrNull(idx)?.let { "${it.label}: ${AnalyticsHelpers.formatMoneyFull(it.value.toDouble())}" }
            },
            onClearCallout = { selectedSlice = null },
            insightText = if (top != null) {
                "Most of your savings went into ${top.label} (${AnalyticsHelpers.formatMoneyFull(top.value.toDouble())}) across ${slices.size} bucket(s)."
            } else "Log a savings or investment entry to track wealth allocation."
        ) {
            if (slices.isEmpty()) {
                AnalyticsEmptyChartState(AppSectionIcons.NetWorth, BrandCyan, "No savings logged", "Add Savings entries in Finance to visualize your investment mix.")
            } else {
                InteractiveDonutChart(
                    slices = slices,
                    centerTitle = "Total Saved",
                    centerValue = AnalyticsHelpers.formatMoney(totalSav),
                    selectedIndex = selectedSlice,
                    onSelectIndex = { selectedSlice = it }
                )
            }
        }
    }

    // 5. Weekly Spending Rhythm (Mon-Sun peak spend days)
    item(key = "finance_weekday_rhythm") {
        var selectedDay by remember { mutableStateOf<Int?>(null) }
        val dayLabels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val dayPoints = remember(filteredLogs) {
            val sums = FloatArray(7)
            filteredLogs.filter { it.type == "expense" }.forEach { log ->
                val ms = AnalyticsHelpers.parseDateMillis(log.date) ?: return@forEach
                val dow = Calendar.getInstance().apply { timeInMillis = ms }.get(Calendar.DAY_OF_WEEK)
                val idx = when (dow) {
                    Calendar.MONDAY -> 0
                    Calendar.TUESDAY -> 1
                    Calendar.WEDNESDAY -> 2
                    Calendar.THURSDAY -> 3
                    Calendar.FRIDAY -> 4
                    Calendar.SATURDAY -> 5
                    else -> 6
                }
                sums[idx] += log.amount.toFloat()
            }
            val maxIdx = sums.indices.maxByOrNull { sums[it] } ?: -1
            dayLabels.mapIndexed { idx, lbl ->
                ChartSeriesPoint(
                    label = lbl,
                    value = sums[idx],
                    fullLabel = lbl,
                    detail = AnalyticsHelpers.formatMoneyFull(sums[idx].toDouble()),
                    color = if (idx == maxIdx && sums[idx] > 0f) BrandRose else BrandOrange
                )
            }
        }
        val peak = dayPoints.maxByOrNull { it.value }

        AnalyticsChartCard(
            title = "Weekly Spending Rhythm",
            subtitle = "Which days of the week you spend the most",
            icon = Icons.Rounded.BarChart,
            accent = BrandOrange,
            selectedCallout = selectedDay?.let { dayPoints.getOrNull(it)?.let { p -> "${p.fullLabel}: ${p.detail} total spent" } },
            onClearCallout = { selectedDay = null },
            insightText = if (peak != null && peak.value > 0f) {
                "${peak.fullLabel} is your peak spending day (${peak.detail} total). Planning ahead before ${peak.fullLabel} can trim impulse spend."
            } else "Log expenses across different days to reveal your weekly spending pattern."
        ) {
            if (dayPoints.all { it.value <= 0f }) {
                AnalyticsEmptyChartState(Icons.Rounded.BarChart, BrandOrange, "No weekday pattern yet", "Add expenses to see which days of the week cost the most.")
            } else {
                InteractiveVerticalBarChart(
                    points = dayPoints,
                    defaultBarColor = BrandOrange,
                    selectedIndex = selectedDay,
                    onSelectIndex = { selectedDay = it },
                    valueFormatter = { AnalyticsHelpers.formatMoney(it.toDouble()) }
                )
            }
        }
    }

    // 6. Net Worth Composition Donut
    item(key = "finance_networth") {
        var selectedSlice by remember { mutableStateOf<Int?>(null) }
        val assets = netWorthItems.filter { it.type == "asset" }.sumOf { it.amount }
        val liabilities = netWorthItems.filter { it.type != "asset" }.sumOf { it.amount }
        val netWorth = assets - liabilities
        val slices = remember(netWorthItems) {
            netWorthItems.sortedByDescending { it.amount }.take(8).mapIndexed { idx, item ->
                DonutSliceItem(
                    label = item.name,
                    value = item.amount.toFloat(),
                    formattedValue = AnalyticsHelpers.formatMoney(item.amount),
                    color = if (item.type == "asset") AnalyticsChartPalette.colorAt(idx) else BrandRose
                )
            }
        }

        AnalyticsChartCard(
            title = "Net Worth Composition",
            subtitle = "Assets ${AnalyticsHelpers.formatMoney(assets)} vs Liabilities ${AnalyticsHelpers.formatMoney(liabilities)}",
            icon = AppSectionIcons.NetWorth,
            accent = BrandViolet,
            selectedCallout = selectedSlice?.let { idx ->
                slices.getOrNull(idx)?.let { "${it.label}: ${AnalyticsHelpers.formatMoneyFull(it.value.toDouble())}" }
            },
            onClearCallout = { selectedSlice = null },
            insightText = when {
                netWorthItems.isEmpty() -> "Add assets and liabilities in Net Worth to see your complete balance sheet."
                liabilities == 0.0 -> "Debt-free portfolio! 100% of your ${AnalyticsHelpers.formatMoneyFull(assets)} is net assets."
                else -> "Net worth stands at ${AnalyticsHelpers.formatMoneyFull(netWorth)} with a ${((liabilities / max(1.0, assets)) * 100.0).roundToInt()}% debt-to-asset ratio."
            }
        ) {
            if (slices.isEmpty()) {
                AnalyticsEmptyChartState(AppSectionIcons.NetWorth, BrandViolet, "No Net Worth items", "Add bank accounts, investments, or loans in Finance -> Net Worth.")
            } else {
                InteractiveDonutChart(
                    slices = slices,
                    centerTitle = "Net Worth",
                    centerValue = AnalyticsHelpers.formatMoney(netWorth),
                    selectedIndex = selectedSlice,
                    onSelectIndex = { selectedSlice = it }
                )
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// 3. STOCK MARKET ANALYTICS TAB
// ═════════════════════════════════════════════════════════════════════════════

fun LazyListScope.stocksAnalyticsItems(
    range: AnalyticsTimeRange,
    stockTrades: List<StockTradeEntity>
) {
    val scopedTrades = stockTrades.filter { AnalyticsHelpers.isInRange(it.sellDate ?: it.date, range) }
    val prevTrades = stockTrades.filter { AnalyticsHelpers.isInPreviousRange(it.sellDate ?: it.date, range) }
    val closedTrades = scopedTrades.filter { it.isClosed }
    val openTrades = stockTrades.filter { !it.isClosed }

    // 1. Top KPI Strip
    item(key = "stocks_kpis") {
        val netPnL = closedTrades.sumOf { it.netRealizedPnL ?: it.netProfit }
        val prevPnL = prevTrades.filter { it.isClosed }.sumOf { it.netRealizedPnL ?: it.netProfit }
        val (pnlDelta, pnlPos) = AnalyticsHelpers.formatDelta(netPnL, prevPnL)
        val wins = closedTrades.count { (it.netRealizedPnL ?: it.netProfit) >= 0.0 }
        val winRate = if (closedTrades.isEmpty()) 0 else ((wins.toDouble() / closedTrades.size) * 100.0).roundToInt()
        val totalFees = closedTrades.sumOf { it.deductions ?: it.taxAmount }
        val activeExposure = openTrades.sumOf { it.buyPrice * it.quantity }

        AnalyticsKpiGrid(
            items = listOf(
                AnalyticsKpiItem("Net Realized P&L", AnalyticsHelpers.formatMoney(netPnL), pnlDelta, pnlPos, if (netPnL >= 0) BrandGreen else BrandRose, AppSectionIcons.StockMarket),
                AnalyticsKpiItem("Win Rate", "$winRate%", "$wins W / ${closedTrades.size - wins} L", if (winRate >= 50) true else if (closedTrades.isNotEmpty()) false else null, BrandCyan, Icons.Rounded.EmojiEvents),
                AnalyticsKpiItem("Fees & Taxes", AnalyticsHelpers.formatMoney(totalFees), "${closedTrades.size} closed", null, BrandAmber, Icons.Rounded.ReceiptLong),
                AnalyticsKpiItem("Open Exposure", AnalyticsHelpers.formatMoney(activeExposure), "${openTrades.size} open pos.", null, BrandViolet, Icons.Rounded.AccountBalanceWallet)
            )
        )
    }

    // 2. Cumulative Equity Curve Area Chart
    item(key = "stocks_equity_curve") {
        var selectedIdx by remember { mutableStateOf<Int?>(null) }
        val curvePoints = remember(closedTrades) {
            var running = 0.0
            closedTrades.sortedBy { it.sellDate ?: it.date }.mapIndexed { idx, t ->
                val pnl = t.netRealizedPnL ?: t.netProfit
                running += pnl
                ChartSeriesPoint(
                    label = "#${idx + 1}",
                    value = running.toFloat(),
                    fullLabel = "${t.stockName} (${t.sellDate ?: t.date})",
                    detail = "Trade ${AnalyticsHelpers.formatMoneyFull(pnl)} • Equity ${AnalyticsHelpers.formatMoneyFull(running)}"
                )
            }
        }
        val finalEquity = curvePoints.lastOrNull()?.value ?: 0f

        AnalyticsChartCard(
            title = "Cumulative Equity Curve",
            subtitle = "Realized P&L trajectory across closed trades",
            icon = AppSectionIcons.StockMarket,
            accent = if (finalEquity >= 0f) BrandGreen else BrandRose,
            selectedCallout = selectedIdx?.let { curvePoints.getOrNull(it)?.let { p -> "${p.fullLabel} — ${p.detail}" } },
            onClearCallout = { selectedIdx = null },
            insightText = when {
                curvePoints.isEmpty() -> "Close your first trade in Stock Market to plot your realized equity curve."
                finalEquity >= 0f -> "Your realized equity climbed to ${AnalyticsHelpers.formatMoneyFull(finalEquity.toDouble())} across ${curvePoints.size} closed trade(s)."
                else -> "Cumulative realized P&L is ${AnalyticsHelpers.formatMoneyFull(finalEquity.toDouble())}—review stop-loss sizing and losing tickers below."
            }
        ) {
            if (curvePoints.isEmpty()) {
                AnalyticsEmptyChartState(AppSectionIcons.StockMarket, BrandCyan, "No closed trades yet", "Log buy and sell orders in Stock Market to track your equity curve.")
            } else {
                InteractiveAreaLineChart(
                    points = curvePoints,
                    lineColor = if (finalEquity >= 0f) BrandGreen else BrandRose,
                    selectedIndex = selectedIdx,
                    onSelectIndex = { selectedIdx = it },
                    allowNegative = true,
                    referenceLine = 0f,
                    valueFormatter = { AnalyticsHelpers.formatMoney(it.toDouble()) }
                )
            }
        }
    }

    // 3. Capital Allocation Donut (By Stock vs By Tranche toggle)
    item(key = "stocks_allocation") {
        var mode by remember { mutableStateOf(0) } // 0 = By Stock, 1 = By Tranche
        var selectedSlice by remember { mutableStateOf<Int?>(null) }
        val slices = remember(scopedTrades, mode) {
            val grouped = if (mode == 0) {
                scopedTrades.groupBy { it.stockName.ifBlank { "Unknown" } }
            } else {
                scopedTrades.groupBy { it.trancheId.ifBlank { "Tranche 1" } }
            }
            grouped.mapValues { e -> e.value.sumOf { max(0.0, it.buyPrice * it.quantity) } }
                .entries.filter { it.value > 0.0 }
                .sortedByDescending { it.value }
                .take(8)
                .mapIndexed { idx, e ->
                    DonutSliceItem(
                        label = e.key,
                        value = e.value.toFloat(),
                        formattedValue = AnalyticsHelpers.formatMoney(e.value),
                        color = AnalyticsChartPalette.colorAt(idx)
                    )
                }
        }
        val totalCap = slices.sumOf { it.value.toDouble() }
        val top = slices.firstOrNull()

        AnalyticsChartCard(
            title = "Capital Allocation",
            subtitle = if (mode == 0) "Deployed capital by stock ticker" else "Capital deployed per tranche",
            icon = Icons.Rounded.DonutLarge,
            accent = BrandCyan,
            headerAction = {
                AnalyticsSegmentedToggle(
                    options = listOf("Stock", "Tranche"),
                    selectedIndex = mode,
                    onSelect = { mode = it; selectedSlice = null },
                    accent = BrandCyan
                )
            },
            selectedCallout = selectedSlice?.let { idx ->
                slices.getOrNull(idx)?.let { "${it.label}: ${AnalyticsHelpers.formatMoneyFull(it.value.toDouble())}" }
            },
            onClearCallout = { selectedSlice = null },
            insightText = if (top != null && totalCap > 0) {
                "${top.label} holds the largest capital share at ${((top.value / totalCap) * 100.0).roundToInt()}% (${top.formattedValue})."
            } else "Log stock purchases to view capital distribution across tickers and tranches."
        ) {
            if (slices.isEmpty()) {
                AnalyticsEmptyChartState(Icons.Rounded.DonutLarge, BrandCyan, "No invested capital data", "Add trades with buy price and quantity to inspect allocation.")
            } else {
                InteractiveDonutChart(
                    slices = slices,
                    centerTitle = "Deployed",
                    centerValue = AnalyticsHelpers.formatMoney(totalCap),
                    selectedIndex = selectedSlice,
                    onSelectIndex = { selectedSlice = it }
                )
            }
        }
    }

    // 4. Win vs Loss & Gross vs Fees Comparison
    item(key = "stocks_gross_vs_fees") {
        var selectedIdx by remember { mutableStateOf<Int?>(null) }
        val winning = closedTrades.filter { (it.netRealizedPnL ?: it.netProfit) >= 0.0 }
        val losing = closedTrades.filter { (it.netRealizedPnL ?: it.netProfit) < 0.0 }
        val grossWin = winning.sumOf { (it.netRealizedPnL ?: it.netProfit) + (it.deductions ?: it.taxAmount) }
        val grossLoss = abs(losing.sumOf { it.netRealizedPnL ?: it.netProfit })
        val totalFees = closedTrades.sumOf { it.deductions ?: it.taxAmount }
        val netAbs = abs(closedTrades.sumOf { it.netRealizedPnL ?: it.netProfit })
        val netSigned = closedTrades.sumOf { it.netRealizedPnL ?: it.netProfit }

        val bars = listOf(
            ChartSeriesPoint("Wins", grossWin.toFloat(), "Winning Trades (${winning.size})", AnalyticsHelpers.formatMoneyFull(grossWin), BrandGreen),
            ChartSeriesPoint("Losses", grossLoss.toFloat(), "Losing Trades (${losing.size})", "-${AnalyticsHelpers.formatMoneyFull(grossLoss)}", BrandRose),
            ChartSeriesPoint("Fees", totalFees.toFloat(), "Brokerage & Taxes", AnalyticsHelpers.formatMoneyFull(totalFees), BrandAmber),
            ChartSeriesPoint("Net P&L", netAbs.toFloat(), "Final Net P&L", AnalyticsHelpers.formatMoneyFull(netSigned), if (netSigned >= 0) BrandCyan else BrandRose)
        )
        val profitFactor = if (grossLoss > 0) grossWin / grossLoss else if (grossWin > 0) 9.9 else 0.0

        AnalyticsChartCard(
            title = "Wins, Losses & Fee Drag",
            subtitle = "Comparing gross winners, losers, and brokerage costs",
            icon = Icons.Rounded.Balance,
            accent = BrandAmber,
            badgeText = if (closedTrades.isNotEmpty()) String.format(Locale.US, "PF %.2f", profitFactor) else null,
            selectedCallout = selectedIdx?.let { bars.getOrNull(it)?.let { b -> "${b.fullLabel}: ${b.detail}" } },
            onClearCallout = { selectedIdx = null },
            insightText = if (closedTrades.isEmpty()) {
                "Complete trades to compare winning gains against losses and brokerage charges."
            } else {
                val feeShare = if (grossWin > 0) ((totalFees / grossWin) * 100.0).roundToInt() else 0
                "Profit factor is ${String.format(Locale.US, "%.2f", profitFactor)}; brokerage & taxes absorbed ~$feeShare% of gross winning gains."
            }
        ) {
            if (closedTrades.isEmpty()) {
                AnalyticsEmptyChartState(Icons.Rounded.Balance, BrandAmber, "No closed trade metrics", "Sell an open holding to evaluate win/loss balance and fee impact.")
            } else {
                InteractiveVerticalBarChart(
                    points = bars,
                    defaultBarColor = BrandCyan,
                    selectedIndex = selectedIdx,
                    onSelectIndex = { selectedIdx = it },
                    valueFormatter = { AnalyticsHelpers.formatMoney(it.toDouble()) }
                )
            }
        }
    }

    // 5. Top & Bottom Performing Stocks Horizontal Bars
    item(key = "stocks_top_bottom") {
        var selectedIdx by remember { mutableStateOf<Int?>(null) }
        val stockPerf = remember(closedTrades) {
            closedTrades.groupBy { it.stockName }
                .map { (name, list) ->
                    val pnl = list.sumOf { it.netRealizedPnL ?: it.netProfit }
                    Triple(name, pnl, list.size)
                }
                .sortedByDescending { it.second }
                .take(8)
        }
        val items = stockPerf.map { (name, pnl, cnt) ->
            HorizontalBarItem(
                label = name,
                value = abs(pnl).toFloat(),
                formattedValue = AnalyticsHelpers.formatMoneyFull(pnl),
                color = if (pnl >= 0) BrandGreen else BrandRose,
                subtitle = "$cnt closed trade${if (cnt == 1) "" else "s"}"
            )
        }
        val best = stockPerf.firstOrNull()

        AnalyticsChartCard(
            title = "Stock Performance Ranking",
            subtitle = "Net realized P&L per ticker",
            icon = Icons.Rounded.Leaderboard,
            accent = BrandGreen,
            selectedCallout = selectedIdx?.let { items.getOrNull(it)?.let { i -> "${i.label}: ${i.formattedValue} (${i.subtitle})" } },
            onClearCallout = { selectedIdx = null },
            insightText = if (best != null) {
                "${best.first} is your top contributor with ${AnalyticsHelpers.formatMoneyFull(best.second)} net realized P&L across ${best.third} trade(s)."
            } else "Closed positions will rank automatically from strongest to weakest ticker."
        ) {
            if (items.isEmpty()) {
                AnalyticsEmptyChartState(Icons.Rounded.Leaderboard, BrandGreen, "No ticker rankings yet", "Close trades to see which stocks generate the highest returns.")
            } else {
                InteractiveHorizontalBarChart(
                    items = items,
                    selectedIndex = selectedIdx,
                    onSelectIndex = { selectedIdx = it }
                )
            }
        }
    }
}
