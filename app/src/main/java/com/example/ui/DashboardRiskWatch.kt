package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

enum class RiskSeverity(val rank: Int, val label: String) {
    CRITICAL(3, "Critical"),
    HIGH(2, "High"),
    WATCH(1, "Watch")
}

sealed interface RiskQuickFixAction {
    data class CompleteTask(val task: TaskEntity) : RiskQuickFixAction
    data class CheckInHabit(val habit: HabitEntity) : RiskQuickFixAction
    data class TakeMedicine(val medicine: TabletReminderEntity) : RiskQuickFixAction
    data object AddWaterGlass : RiskQuickFixAction
    data class ShieldBadHabit(val badHabitId: String) : RiskQuickFixAction
    data class NavigateTo(val route: String) : RiskQuickFixAction
}

data class RiskWatchItem(
    val sectionKey: String,
    val sectionLabel: String,
    val sectionIcon: ImageVector,
    val customIconKey: String? = null,
    val accentColor: Color,
    val severity: RiskSeverity,
    val title: String,
    val metricBadge: String,
    val detailText: String,
    val quickFixLabel: String,
    val quickFixIcon: ImageVector,
    val quickFixAction: RiskQuickFixAction,
    val targetRoute: String
)

private fun daysBetweenYmd(olderYmd: String, newerYmd: String): Int {
    return try {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val d1 = sdf.parse(olderYmd.take(10)) ?: return 0
        val d2 = sdf.parse(newerYmd.take(10)) ?: return 0
        ((d2.time - d1.time) / (24L * 60L * 60L * 1000L)).toInt()
    } catch (_: Exception) {
        0
    }
}

private fun priorityWeight(priority: String): Int = when (priority.lowercase(Locale.ROOT)) {
    "high", "urgent" -> 3
    "medium" -> 2
    else -> 1
}

internal fun computeDashboardRiskWatchItems(
    allTasks: List<TaskEntity>,
    allHabits: List<HabitEntity>,
    waterLogs: List<WaterLogEntity>,
    tabletReminders: List<TabletReminderEntity>,
    allFinanceLogs: List<FinanceLogEntity>,
    allStockTrades: List<StockTradeEntity>,
    allBirthdays: List<BirthdayEntity>,
    badHabits: List<TrackWiseViewModel.BadHabitSpec>,
    todayStr: String,
    waterGoalDefault: Int,
    nowMs: Long = System.currentTimeMillis()
): List<RiskWatchItem> {
    val risks = mutableListOf<RiskWatchItem>()

    // 1. TASKS — Most overdue incomplete task (or high-priority task due today)
    val activeIncompleteTasks = allTasks.filter { !it.notes.contains("[ARCHIVED]") && !it.completed }
    val overdueTasks = activeIncompleteTasks.filter { it.deadline.isNotBlank() && it.deadline < todayStr }
    val riskyTask = if (overdueTasks.isNotEmpty()) {
        overdueTasks.maxWithOrNull(
            compareBy<TaskEntity> { daysBetweenYmd(it.deadline, todayStr) }
                .thenBy { priorityWeight(it.priority) }
        )
    } else {
        activeIncompleteTasks
            .filter { it.deadline == todayStr && priorityWeight(it.priority) >= 3 }
            .minByOrNull { it.dueTime ?: "99:99" }
    }

    if (riskyTask != null) {
        val daysLate = daysBetweenYmd(riskyTask.deadline, todayStr)
        val isOverdue = daysLate > 0
        val severity = when {
            daysLate >= 3 || (isOverdue && priorityWeight(riskyTask.priority) >= 3) -> RiskSeverity.CRITICAL
            isOverdue -> RiskSeverity.HIGH
            else -> RiskSeverity.WATCH
        }
        val metric = when {
            daysLate == 1 -> "1d overdue"
            daysLate > 1 -> "${daysLate}d overdue"
            else -> "Due today"
        }
        val projectTag = riskyTask.project.takeIf { it.isNotBlank() } ?: "Tasks"
        val detail = if (isOverdue) {
            "$projectTag • Due ${riskyTask.deadline}"
        } else {
            "$projectTag • High priority${riskyTask.dueTime?.takeIf { it.isNotBlank() }?.let { " at $it" } ?: ""}"
        }
        risks.add(
            RiskWatchItem(
                sectionKey = "tasks",
                sectionLabel = "TASKS",
                sectionIcon = AppSectionIcons.Tasks,
                accentColor = BrandIndigo,
                severity = severity,
                title = riskyTask.title.ifBlank { "Untitled Task" },
                metricBadge = metric,
                detailText = detail,
                quickFixLabel = "Complete",
                quickFixIcon = Icons.Rounded.CheckCircle,
                quickFixAction = RiskQuickFixAction.CompleteTask(riskyTask),
                targetRoute = "tasks"
            )
        )
    }

    // 2. HABITS — Most left-out / missed active habit not completed today
    val activeHabits = allHabits.filter { !it.notes.contains("[ARCHIVED]") }
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val recent14Dates = (0 until 14).map { offset ->
        Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -offset) }.let { sdf.format(it.time) }
    }
    data class HabitRiskCandidate(
        val habit: HabitEntity,
        val missedDays: Int,
        val scheduledDays: Int,
        val consecutiveMissed: Int,
        val dueToday: Boolean,
        val riskScore: Int
    )

    val habitCandidate = activeHabits
        .filter { !it.daysCompletedJson.contains(todayStr) }
        .mapNotNull { habit ->
            val dueToday = TrackWiseUtils.shouldShowHabitOnDate(habit, todayStr)
            var scheduled = 0
            var missed = 0
            var consecutive = 0
            var stillConsecutive = true
            for (d in recent14Dates) {
                if (habit.createdAt.isNotBlank() && d < habit.createdAt.take(10)) continue
                if (!TrackWiseUtils.shouldShowHabitOnDate(habit, d)) continue
                scheduled++
                if (habit.daysCompletedJson.contains(d)) {
                    stillConsecutive = false
                } else {
                    missed++
                    if (stillConsecutive) consecutive++
                }
            }
            val streakAtRisk = habit.streak >= 2 && dueToday
            if (missed == 0 && !streakAtRisk) return@mapNotNull null
            if (!dueToday && missed < 2) return@mapNotNull null
            val score = missed * 10 + consecutive * 6 + (if (streakAtRisk) 12 else 0) + (if (dueToday) 5 else 0)
            HabitRiskCandidate(habit, missed, max(scheduled, 1), consecutive, dueToday, score)
        }
        .maxByOrNull { it.riskScore }

    if (habitCandidate != null) {
        val h = habitCandidate.habit
        val severity = when {
            habitCandidate.missedDays >= 6 || habitCandidate.consecutiveMissed >= 4 -> RiskSeverity.CRITICAL
            habitCandidate.missedDays >= 3 || h.streak >= 5 -> RiskSeverity.HIGH
            else -> RiskSeverity.WATCH
        }
        val metric = when {
            habitCandidate.missedDays >= 2 -> "Missed ${habitCandidate.missedDays}/${habitCandidate.scheduledDays}d"
            h.streak >= 2 -> "${h.streak}d streak at risk"
            else -> "Not done today"
        }
        val detail = when {
            habitCandidate.consecutiveMissed >= 2 -> "${habitCandidate.consecutiveMissed} days in a row without check-in"
            h.streak >= 2 -> "Check in today to protect your ${h.streak}-day streak"
            else -> "${h.category.ifBlank { "Habit" }} • Pending today"
        }
        risks.add(
            RiskWatchItem(
                sectionKey = "habits",
                sectionLabel = "HABITS",
                sectionIcon = AppSectionIcons.Habits,
                customIconKey = h.icon.takeIf { it.isNotBlank() },
                accentColor = BrandViolet,
                severity = severity,
                title = h.name.ifBlank { "Daily Habit" },
                metricBadge = metric,
                detailText = detail,
                quickFixLabel = "Check In",
                quickFixIcon = Icons.Rounded.TaskAlt,
                quickFixAction = RiskQuickFixAction.CheckInHabit(h),
                targetRoute = "habits"
            )
        )
    }

    // 3. HEALTH — Missed/pending medicine dose first, otherwise low hydration (< 75% of goal)
    val pendingMeds = tabletReminders.filter { !it.completedDatesJson.contains(todayStr) }
    if (pendingMeds.isNotEmpty()) {
        val primaryMed = pendingMeds.minByOrNull { it.timeOfDay.ifBlank { "99:99" } } ?: pendingMeds.first()
        val severity = if (pendingMeds.size >= 2) RiskSeverity.CRITICAL else RiskSeverity.HIGH
        val metric = if (pendingMeds.size > 1) {
            "${pendingMeds.size} doses due"
        } else {
            primaryMed.timeOfDay.ifBlank { "Due today" }
        }
        val detail = buildString {
            append(primaryMed.dosage.ifBlank { "Scheduled dose" })
            if (primaryMed.scheduleType.isNotBlank()) append(" • ${primaryMed.scheduleType}")
            if (pendingMeds.size > 1) append(" (+${pendingMeds.size - 1} more)")
        }
        risks.add(
            RiskWatchItem(
                sectionKey = "health",
                sectionLabel = "HEALTH",
                sectionIcon = AppSectionIcons.Medicine,
                accentColor = BrandCyan,
                severity = severity,
                title = primaryMed.tabletName.ifBlank { "Medicine Dose" },
                metricBadge = metric,
                detailText = detail,
                quickFixLabel = "Mark Taken",
                quickFixIcon = Icons.Rounded.Medication,
                quickFixAction = RiskQuickFixAction.TakeMedicine(primaryMed),
                targetRoute = "health"
            )
        )
    } else {
        val todayWater = waterLogs.find { it.date == todayStr }
        val glasses = todayWater?.glasses ?: 0
        val goal = (todayWater?.goal ?: waterGoalDefault).coerceAtLeast(1)
        val threshold = ceil(goal * 0.75).toInt()
        if (glasses < threshold) {
            val remaining = (goal - glasses).coerceAtLeast(1)
            val rate = glasses.toFloat() / goal.toFloat()
            val severity = if (rate < 0.35f) RiskSeverity.HIGH else RiskSeverity.WATCH
            risks.add(
                RiskWatchItem(
                    sectionKey = "health",
                    sectionLabel = "HEALTH",
                    sectionIcon = AppSectionIcons.Hydration,
                    accentColor = BrandCyan,
                    severity = severity,
                    title = "Hydration Low",
                    metricBadge = "$glasses / $goal glasses",
                    detailText = "$remaining more ${if (remaining == 1) "glass" else "glasses"} to hit today's target",
                    quickFixLabel = "+1 Glass",
                    quickFixIcon = Icons.Rounded.WaterDrop,
                    quickFixAction = RiskQuickFixAction.AddWaterGlass,
                    targetRoute = "health"
                )
            )
        }
    }

    // 4. FINANCE — Monthly budget / spend pressure or dominant category concentration
    val monthPrefix = todayStr.take(7)
    val monthLogs = allFinanceLogs.filter { it.date.startsWith(monthPrefix) }
    val monthExpenses = monthLogs.filter { it.type.equals("expense", ignoreCase = true) }
    val monthExpenseTotal = monthExpenses.sumOf { it.amount }
    val monthIncomeTotal = monthLogs
        .filter { it.type.equals("income", ignoreCase = true) }
        .sumOf { it.amount }

    if (monthExpenseTotal > 0.0) {
        val byCategory = monthExpenses.groupBy { it.category.ifBlank { "General" } }
        val topCatEntry = byCategory.maxByOrNull { (_, logs) -> logs.sumOf { it.amount } }
        val topCatName = topCatEntry?.key?.substringBefore(" (")?.trim().orEmpty().ifBlank { "Expenses" }
        val topCatSpend = topCatEntry?.value?.sumOf { it.amount } ?: 0.0
        val topCatShare = if (monthExpenseTotal > 0.0) topCatSpend / monthExpenseTotal else 0.0

        val spendToIncome = if (monthIncomeTotal > 0.0) monthExpenseTotal / monthIncomeTotal else 0.0
        when {
            monthIncomeTotal > 0.0 && spendToIncome >= 0.85 -> {
                val pct = (spendToIncome * 100.0).roundToInt()
                val isDeficit = monthExpenseTotal > monthIncomeTotal
                risks.add(
                    RiskWatchItem(
                        sectionKey = "finance",
                        sectionLabel = "FINANCE",
                        sectionIcon = AppSectionIcons.Finance,
                        accentColor = BrandGreen,
                        severity = if (isDeficit) RiskSeverity.CRITICAL else RiskSeverity.HIGH,
                        title = if (isDeficit) "Monthly Overspend" else "Budget Running Tight",
                        metricBadge = "$pct% of income",
                        detailText = "Spent ${formatCompactRupee(monthExpenseTotal)} vs ${formatCompactRupee(monthIncomeTotal)} income",
                        quickFixLabel = "Review",
                        quickFixIcon = Icons.Rounded.AccountBalanceWallet,
                        quickFixAction = RiskQuickFixAction.NavigateTo("finance"),
                        targetRoute = "finance"
                    )
                )
            }
            monthIncomeTotal <= 0.0 -> {
                risks.add(
                    RiskWatchItem(
                        sectionKey = "finance",
                        sectionLabel = "FINANCE",
                        sectionIcon = AppSectionIcons.Finance,
                        accentColor = BrandGreen,
                        severity = RiskSeverity.WATCH,
                        title = "Top Spend: $topCatName",
                        metricBadge = "${formatCompactRupee(monthExpenseTotal)} spent",
                        detailText = "${formatCompactRupee(topCatSpend)} in $topCatName • No monthly income logged",
                        quickFixLabel = "Review",
                        quickFixIcon = Icons.Rounded.AccountBalanceWallet,
                        quickFixAction = RiskQuickFixAction.NavigateTo("finance"),
                        targetRoute = "finance"
                    )
                )
            }
            monthExpenses.size >= 2 && topCatShare >= 0.40 -> {
                val sharePct = (topCatShare * 100.0).roundToInt()
                risks.add(
                    RiskWatchItem(
                        sectionKey = "finance",
                        sectionLabel = "FINANCE",
                        sectionIcon = AppSectionIcons.Finance,
                        accentColor = BrandGreen,
                        severity = RiskSeverity.WATCH,
                        title = "High Spend: $topCatName",
                        metricBadge = "$sharePct% of spend",
                        detailText = "${formatCompactRupee(topCatSpend)} across ${topCatEntry?.value?.size ?: 1} entries this month",
                        quickFixLabel = "Review",
                        quickFixIcon = Icons.Rounded.AccountBalanceWallet,
                        quickFixAction = RiskQuickFixAction.NavigateTo("finance"),
                        targetRoute = "finance"
                    )
                )
            }
        }
    }

    // 5. STOCK MARKET — Biggest drawdown / negative P&L holding, else unsettled T+1/T+2 trade
    val tradeWithPnl = allStockTrades.map { trade ->
        val effectivePnl = trade.netRealizedPnL
            ?: if (trade.netProfit != 0.0) trade.netProfit else (trade.profit - trade.loss - trade.taxAmount)
        trade to effectivePnl
    }
    val worstLossTrade = tradeWithPnl
        .filter { (_, pnl) -> pnl < 0.0 }
        .minByOrNull { (_, pnl) -> pnl }

    if (worstLossTrade != null) {
        val (trade, pnl) = worstLossTrade
        val severity = if (pnl <= -5000.0 || !trade.isClosed) RiskSeverity.CRITICAL else RiskSeverity.HIGH
        val stateLabel = if (trade.isClosed) "Realized loss" else "Open drawdown"
        risks.add(
            RiskWatchItem(
                sectionKey = "stock_market",
                sectionLabel = "STOCKS",
                sectionIcon = AppSectionIcons.StockMarket,
                accentColor = BrandGreen,
                severity = severity,
                title = trade.stockName.ifBlank { "Stock Holding" },
                metricBadge = formatCompactRupee(pnl, includeSign = true),
                detailText = "${trade.quantity} qty • $stateLabel (${trade.exchange})",
                quickFixLabel = "Inspect",
                quickFixIcon = Icons.Rounded.ShowChart,
                quickFixAction = RiskQuickFixAction.NavigateTo("stock_market"),
                targetRoute = "stock_market"
            )
        )
    } else {
        val unsettledTrade = allStockTrades.firstOrNull {
            (!it.isClosed && it.dematSettlementTime > nowMs) ||
                (it.isClosed && !it.isFundsSettled && (it.fundsSettledTime ?: 0L) > nowMs)
        }
        if (unsettledTrade != null) {
            val isT1 = !unsettledTrade.isClosed && unsettledTrade.dematSettlementTime > nowMs
            risks.add(
                RiskWatchItem(
                    sectionKey = "stock_market",
                    sectionLabel = "STOCKS",
                    sectionIcon = AppSectionIcons.StockMarket,
                    accentColor = BrandGreen,
                    severity = RiskSeverity.WATCH,
                    title = unsettledTrade.stockName.ifBlank { "Pending Settlement" },
                    metricBadge = if (isT1) "T+1 Demat" else "T+2 Funds",
                    detailText = "${unsettledTrade.quantity} qty • ${if (isT1) "Awaiting demat credit" else "Funds clearing"}",
                    quickFixLabel = "Inspect",
                    quickFixIcon = Icons.Rounded.ShowChart,
                    quickFixAction = RiskQuickFixAction.NavigateTo("stock_market"),
                    targetRoute = "stock_market"
                )
            )
        }
    }

    // 6. OCCASIONS & HABIT BREAKER — Nearest urgent occasion (<= 3 days) vs fragile Habit Breaker
    val urgentOccasion = allBirthdays
        .map { it to TrackWiseUtils.getDaysUntil(it) }
        .filter { (_, days) -> days in 0..3 }
        .minWithOrNull(compareBy<Pair<BirthdayEntity, Int>> { it.second }.thenByDescending { it.first.isPinned })

    val occasionUrgency = urgentOccasion?.let { (_, days) ->
        when (days) {
            0 -> 100
            1 -> 85
            2 -> 70
            else -> 55
        }
    } ?: 0

    val fragileBreaker = badHabits
        .filter { it.slippedCount > 0 || it.avoidCount < 3 }
        .maxWithOrNull(
            compareBy<TrackWiseViewModel.BadHabitSpec> { it.slippedCount }
                .thenByDescending { it.avoidCount }
                .thenBy { priorityWeight(it.priority) }
        )

    val breakerUrgency = fragileBreaker?.let { b ->
        when {
            b.slippedCount > 0 && b.slippedCount >= b.avoidCount -> 90
            b.slippedCount > 0 -> 75
            else -> 60
        }
    } ?: 0

    if (occasionUrgency > 0 && occasionUrgency >= breakerUrgency && urgentOccasion != null) {
        val (bday, days) = urgentOccasion
        val cleanCat = bday.category.split("|").firstOrNull()?.trim()?.takeIf { it.isNotBlank() } ?: "Occasion"
        val severity = when (days) {
            0 -> RiskSeverity.CRITICAL
            1 -> RiskSeverity.HIGH
            else -> RiskSeverity.WATCH
        }
        val metric = when (days) {
            0 -> "TODAY"
            1 -> "Tomorrow"
            else -> "In ${days}d"
        }
        val detail = if (!bday.giftIdea.isNullOrBlank()) {
            "$cleanCat • Note: ${bday.giftIdea}"
        } else {
            "$cleanCat • Tap to review countdown"
        }
        risks.add(
            RiskWatchItem(
                sectionKey = "occasions",
                sectionLabel = "OCCASIONS",
                sectionIcon = AppSectionIcons.Countdown,
                customIconKey = resolveOccasionIconKey(bday),
                accentColor = BrandOrange,
                severity = severity,
                title = bday.name.ifBlank { "Upcoming Occasion" },
                metricBadge = metric,
                detailText = detail,
                quickFixLabel = "View",
                quickFixIcon = Icons.Rounded.Event,
                quickFixAction = RiskQuickFixAction.NavigateTo("occasions"),
                targetRoute = "occasions"
            )
        )
    } else if (breakerUrgency > 0 && fragileBreaker != null) {
        val severity = when {
            fragileBreaker.slippedCount > fragileBreaker.avoidCount && fragileBreaker.slippedCount >= 2 -> RiskSeverity.CRITICAL
            fragileBreaker.slippedCount > 0 -> RiskSeverity.HIGH
            else -> RiskSeverity.WATCH
        }
        val metric = if (fragileBreaker.slippedCount > 0) {
            "${fragileBreaker.slippedCount} ${if (fragileBreaker.slippedCount == 1) "slip" else "slips"}"
        } else {
            "${fragileBreaker.avoidCount} defended"
        }
        val detail = if (fragileBreaker.slippedCount > 0) {
            "${fragileBreaker.avoidCount} urges resisted • Log a defense win"
        } else {
            "Early defense streak • Stay shielded today"
        }
        risks.add(
            RiskWatchItem(
                sectionKey = "habit_breaker",
                sectionLabel = "DEFENSE",
                sectionIcon = AppSectionIcons.HabitBreaker,
                accentColor = BrandRose,
                severity = severity,
                title = fragileBreaker.name.ifBlank { "Habit Breaker" },
                metricBadge = metric,
                detailText = detail,
                quickFixLabel = "Shield",
                quickFixIcon = Icons.Rounded.Shield,
                quickFixAction = RiskQuickFixAction.ShieldBadHabit(fragileBreaker.id),
                targetRoute = "habit_breaker"
            )
        )
    }

    return risks.sortedByDescending { it.severity.rank }
}

@Composable
fun DashboardRiskWatchSection(
    allTasks: List<TaskEntity>,
    allHabits: List<HabitEntity>,
    waterLogs: List<WaterLogEntity>,
    tabletReminders: List<TabletReminderEntity>,
    allFinanceLogs: List<FinanceLogEntity>,
    allStockTrades: List<StockTradeEntity>,
    allBirthdays: List<BirthdayEntity>,
    badHabits: List<TrackWiseViewModel.BadHabitSpec>,
    todayStr: String,
    waterGoalDefault: Int,
    onCompleteTask: (TaskEntity) -> Unit,
    onCheckInHabit: (HabitEntity) -> Unit,
    onTakeMedicine: (TabletReminderEntity) -> Unit,
    onAddWater: () -> Unit,
    onShieldBadHabit: (String) -> Unit,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isLargeFont = LocalIsLargeFont.current
    val nowMs = remember(allStockTrades.size, todayStr) { System.currentTimeMillis() }

    val riskItems = remember(
        allTasks,
        allHabits,
        waterLogs,
        tabletReminders,
        allFinanceLogs,
        allStockTrades,
        allBirthdays,
        badHabits,
        todayStr,
        waterGoalDefault,
        nowMs
    ) {
        computeDashboardRiskWatchItems(
            allTasks = allTasks,
            allHabits = allHabits,
            waterLogs = waterLogs,
            tabletReminders = tabletReminders,
            allFinanceLogs = allFinanceLogs,
            allStockTrades = allStockTrades,
            allBirthdays = allBirthdays,
            badHabits = badHabits,
            todayStr = todayStr,
            waterGoalDefault = waterGoalDefault,
            nowMs = nowMs
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_risk_watch_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Section Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f, fill = false)
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (riskItems.isEmpty()) BrandGreen.copy(alpha = 0.14f)
                            else BrandRose.copy(alpha = 0.14f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (riskItems.isEmpty()) Icons.Rounded.VerifiedUser else Icons.Rounded.ReportProblem,
                        contentDescription = if (riskItems.isEmpty()) "All clear" else "Risk watch alerts",
                        tint = if (riskItems.isEmpty()) BrandGreen else BrandRose,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = "RISK WATCH",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    letterSpacing = 0.8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (riskItems.isEmpty()) BrandGreen.copy(alpha = 0.14f) else BrandRose.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = if (riskItems.isEmpty()) "All Clear" else "${riskItems.size} at risk",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (riskItems.isEmpty()) BrandGreen else BrandRose,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        maxLines = 1
                    )
                }
            }
            if (!isLargeFont && riskItems.isNotEmpty()) {
                Text(
                    text = "1 per section",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }

        if (riskItems.isEmpty()) {
            // Slim Emerald All Clear Banner
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, BrandGreen.copy(alpha = 0.30f), RoundedCornerShape(18.dp))
                    .testTag("dashboard_risk_watch_all_clear")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    BrandGreen.copy(alpha = 0.12f),
                                    MaterialTheme.colorScheme.surface
                                )
                            )
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(BrandGreen.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "All sections clear",
                            tint = BrandGreen,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "All Clear",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "No overdue tasks, missed habits, or section alerts right now.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        } else {
            val cardWidth = if (isLargeFont) 288.dp else 242.dp
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(horizontal = 1.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_risk_watch_row")
            ) {
                items(items = riskItems, key = { it.sectionKey }) { item ->
                    RiskWatchCard(
                        item = item,
                        cardWidth = cardWidth,
                        onOpenSection = { onNavigate(item.targetRoute) },
                        onQuickFix = {
                            when (val action = item.quickFixAction) {
                                is RiskQuickFixAction.CompleteTask -> onCompleteTask(action.task)
                                is RiskQuickFixAction.CheckInHabit -> onCheckInHabit(action.habit)
                                is RiskQuickFixAction.TakeMedicine -> onTakeMedicine(action.medicine)
                                RiskQuickFixAction.AddWaterGlass -> onAddWater()
                                is RiskQuickFixAction.ShieldBadHabit -> onShieldBadHabit(action.badHabitId)
                                is RiskQuickFixAction.NavigateTo -> onNavigate(action.route)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun RiskWatchCard(
    item: RiskWatchItem,
    cardWidth: androidx.compose.ui.unit.Dp,
    onOpenSection: () -> Unit,
    onQuickFix: () -> Unit
) {
    val severityColor = when (item.severity) {
        RiskSeverity.CRITICAL -> BrandRose
        RiskSeverity.HIGH -> BrandOrange
        RiskSeverity.WATCH -> BrandAmber
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .width(cardWidth)
            .border(1.dp, severityColor.copy(alpha = 0.34f), RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenSection)
            .testTag("risk_watch_card_${item.sectionKey}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            severityColor.copy(alpha = 0.10f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Row: Section Badge + Metric Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(item.accentColor.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!item.customIconKey.isNullOrBlank()) {
                            HabitIconView(
                                icon = item.customIconKey,
                                tint = item.accentColor,
                                size = 16.dp
                            )
                        } else {
                            Icon(
                                imageVector = item.sectionIcon,
                                contentDescription = item.sectionLabel,
                                tint = item.accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = item.sectionLabel,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = item.accentColor,
                        letterSpacing = 0.6.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = severityColor.copy(alpha = 0.16f)
                ) {
                    AutoFitText(
                        text = item.metricBadge,
                        maxFontSize = 10.sp,
                        minFontSize = 8.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = severityColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Middle: Item Title + Concise Risk Context
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = item.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.detailText,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 15.sp
                )
            }

            // Bottom Row: One-Tap Quick-Fix Button + Open Section Chevron
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onQuickFix,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = severityColor.copy(alpha = 0.16f),
                        contentColor = severityColor
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("risk_watch_action_${item.sectionKey}")
                ) {
                    Icon(
                        imageVector = item.quickFixIcon,
                        contentDescription = item.quickFixLabel,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = item.quickFixLabel,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenSection)
                        .testTag("risk_watch_open_${item.sectionKey}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowForward,
                            contentDescription = "Open ${item.sectionLabel}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
