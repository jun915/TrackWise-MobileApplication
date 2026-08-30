package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.*
import com.example.utils.TrackWiseUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class TrackWiseAnalyticsWidgetProvider : AppWidgetProvider() {

    private val job = SupervisorJob()
    private val scope = CoroutineScope(Dispatchers.IO + job)

    companion object {
        const val ACTION_CHANGE_ANALYTICS_TAB = "com.example.widget.ACTION_CHANGE_ANALYTICS_TAB"
        const val ACTION_CYCLE_HEALTH_DAY = "com.example.widget.ACTION_CYCLE_HEALTH_DAY"
        const val EXTRA_TAB_NAME = "extra_tab_name"
        const val PREFS_NAME = "trackwise_analytics_widget_prefs"

        fun getTabClickPendingIntent(context: Context, appWidgetId: Int, tabName: String): PendingIntent {
            val intent = Intent(context, TrackWiseAnalyticsWidgetProvider::class.java).apply {
                action = ACTION_CHANGE_ANALYTICS_TAB
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                putExtra(EXTRA_TAB_NAME, tabName)
            }
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            return PendingIntent.getBroadcast(
                context,
                (appWidgetId * 31) + tabName.hashCode(),
                intent,
                flags
            )
        }

        fun getCycleHealthDayPendingIntent(context: Context, appWidgetId: Int): PendingIntent {
            val intent = Intent(context, TrackWiseAnalyticsWidgetProvider::class.java).apply {
                action = ACTION_CYCLE_HEALTH_DAY
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            return PendingIntent.getBroadcast(
                context,
                (appWidgetId * 73) + 9991,
                intent,
                flags
            )
        }

        fun getActivityPendingIntent(context: Context, targetTab: String = "analytics"): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("target_tab", targetTab)
            }
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            return PendingIntent.getActivity(
                context,
                targetTab.hashCode() + 5000,
                intent,
                flags
            )
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
        scheduleNextUpdate(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_CHANGE_ANALYTICS_TAB) {
            val appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            val tabName = intent.getStringExtra(EXTRA_TAB_NAME) ?: "habits"
            if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                prefs.edit().putString("active_tab_$appWidgetId", tabName).apply()

                val appWidgetManager = AppWidgetManager.getInstance(context)
                updateWidget(context, appWidgetManager, appWidgetId)
            }
        } else if (intent.action == ACTION_CYCLE_HEALTH_DAY) {
            val appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val currentIdx = prefs.getInt("health_inspected_idx_$appWidgetId", 6)
                val nextIdx = (currentIdx + 1) % 7
                prefs.edit().putInt("health_inspected_idx_$appWidgetId", nextIdx).apply()

                val appWidgetManager = AppWidgetManager.getInstance(context)
                updateWidget(context, appWidgetManager, appWidgetId)
            }
        } else if (intent.action == AppWidgetManager.ACTION_APPWIDGET_UPDATE || intent.action == "com.example.widget.ACTION_ANALYTICS_WIDGET_AUTOREFRESH") {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val appWidgetIds = intent.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS)
                ?: appWidgetManager.getAppWidgetIds(ComponentName(context, TrackWiseAnalyticsWidgetProvider::class.java))
            for (id in appWidgetIds) {
                updateWidget(context, appWidgetManager, id)
            }
            scheduleNextUpdate(context)
        }
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        scheduleNextUpdate(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        cancelNextUpdate(context)
    }

    private fun scheduleNextUpdate(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
        val intent = Intent(context, TrackWiseAnalyticsWidgetProvider::class.java).apply {
            action = "com.example.widget.ACTION_ANALYTICS_WIDGET_AUTOREFRESH"
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pendingIntent = PendingIntent.getBroadcast(context, 202609, intent, flags)

        // 15 minutes from now (900_000 ms)
        val triggerTime = System.currentTimeMillis() + 900_000L

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(android.app.AlarmManager.RTC, triggerTime, pendingIntent)
            } else {
                alarmManager.set(android.app.AlarmManager.RTC, triggerTime, pendingIntent)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun cancelNextUpdate(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
        val intent = Intent(context, TrackWiseAnalyticsWidgetProvider::class.java).apply {
            action = "com.example.widget.ACTION_ANALYTICS_WIDGET_AUTOREFRESH"
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pendingIntent = PendingIntent.getBroadcast(context, 202609, intent, flags)
        try {
            alarmManager.cancel(pendingIntent)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun updateWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
        scope.launch {
            try {
                val db = TrackWiseDatabase.getDatabase(context)
                val dao = db.trackWiseDao()

                val sessionPrefs = context.getSharedPreferences("trackwise_session", Context.MODE_PRIVATE)
                val savedUserId = sessionPrefs.getString("saved_user_id", null)
                val userId = savedUserId ?: dao.getAllUsers().firstOrNull()?.id ?: "guest"

                val themeMode = sessionPrefs.getString("saved_theme_mode", "light") ?: "light"
                val isDark = when (themeMode) {
                    "dark" -> true
                    "light" -> false
                    "auto" -> {
                        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                        hour < 6 || hour >= 18
                    }
                    else -> {
                        val currentNightMode = context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
                        currentNightMode == android.content.res.Configuration.UI_MODE_NIGHT_YES
                    }
                }

                val widgetPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val activeTab = widgetPrefs.getString("active_tab_$appWidgetId", "stocks") ?: "stocks"

                val widgetBgRes = if (isDark) R.drawable.widget_background_dark else R.drawable.widget_background_light
                val textPrimaryColor = if (isDark) Color.parseColor("#F8FAFC") else Color.parseColor("#0F172A")
                val textSecondaryColor = if (isDark) Color.parseColor("#94A3B8") else Color.parseColor("#64748B")

                val views = RemoteViews(context.packageName, R.layout.trackwise_analytics_widget_layout)
                views.setInt(R.id.widget_analytics_root, "setBackgroundResource", widgetBgRes)
                views.setTextColor(R.id.txt_analytics_widget_title, textPrimaryColor)

                val displayTime = SimpleDateFormat("MMM d • hh:mm a", Locale.US).format(Date())
                views.setTextViewText(R.id.txt_analytics_timestamp, displayTime)
                views.setTextColor(R.id.txt_analytics_timestamp, textSecondaryColor)

                // Setup Tab buttons state and click listeners
                val tabs = listOf("stocks", "habits", "tasks", "finance", "health", "breakers")
                val tabViewIds = listOf(
                    R.id.tab_btn_stocks,
                    R.id.tab_btn_habits,
                    R.id.tab_btn_tasks,
                    R.id.tab_btn_finance,
                    R.id.tab_btn_health,
                    R.id.tab_btn_breakers
                )

                for (i in tabs.indices) {
                    val tabKey = tabs[i]
                    val tabViewId = tabViewIds[i]
                    val isSelected = tabKey.equals(activeTab, ignoreCase = true)

                    views.setInt(
                        tabViewId,
                        "setBackgroundResource",
                        if (isSelected) R.drawable.widget_tab_active else R.drawable.widget_tab_inactive
                    )
                    views.setTextColor(
                        tabViewId,
                        if (isSelected) Color.WHITE else textSecondaryColor
                    )
                    views.setOnClickPendingIntent(
                        tabViewId,
                        getTabClickPendingIntent(context, appWidgetId, tabKey)
                    )
                }

                // Global widget clicks open corresponding app section
                val targetScreen = when (activeTab) {
                    "stocks" -> "stock_market"
                    "habits" -> "habits"
                    "tasks" -> "tasks"
                    "finance" -> "finance"
                    "health" -> "health"
                    "breakers" -> "habit_breaker"
                    else -> "analytics"
                }
                views.setOnClickPendingIntent(R.id.widget_analytics_root, getActivityPendingIntent(context, targetScreen))
                views.setOnClickPendingIntent(R.id.img_analytics_chart, getActivityPendingIntent(context, targetScreen))
                views.setOnClickPendingIntent(R.id.txt_analytics_headline, getActivityPendingIntent(context, targetScreen))

                val todayStr = TrackWiseUtils.getTodayString()

                // Generate Dynamic Bitmap Chart and Analytics Stats based on Active Tab
                when (activeTab) {
                    "stocks" -> {
                        val stockTrades = dao.getStockTradesForUser(userId)
                        val totalProfit = stockTrades.sumOf { if (it.netProfit > 0) it.netProfit else 0.0 }
                        val totalLoss = stockTrades.sumOf { if (it.netProfit < 0) -it.netProfit else 0.0 }
                        val netProfit = totalProfit - totalLoss

                        // Headline/Subtexts
                        views.setTextViewText(R.id.txt_analytics_headline, "📈 Stocks Net P&L: ₹${netProfit.toInt()}")
                        views.setTextColor(R.id.txt_analytics_headline, if (netProfit >= 0) Color.parseColor("#10B981") else Color.parseColor("#F43F5E"))
                        views.setTextViewText(R.id.txt_analytics_subtext, "Profit: ₹${totalProfit.toInt()} • Loss: ₹${totalLoss.toInt()}")
                        views.setTextColor(R.id.txt_analytics_subtext, textSecondaryColor)

                        // Footers
                        views.setTextViewText(R.id.txt_analytics_footer_left, "💼 Active Positions: ${stockTrades.map { it.stockName }.distinct().size}")
                        views.setTextViewText(R.id.txt_analytics_footer_right, "Total: ${stockTrades.size} trade(s)")

                        // Build top 4 stock items for the bar chart
                        val stockMap = stockTrades.groupBy { it.stockName }
                        val stockPnLList = stockMap.map { (stock, trades) ->
                            stock to trades.sumOf { it.netProfit }
                        }.sortedByDescending { Math.abs(it.second) }.take(4)

                        val labels = mutableListOf<String>()
                        val values = mutableListOf<Float>()
                        val colors = mutableListOf<Int>()

                        if (stockPnLList.isNotEmpty()) {
                            stockPnLList.forEach { (stock, pnl) ->
                                labels.add(stock)
                                values.add(Math.abs(pnl).toFloat())
                                colors.add(if (pnl >= 0) Color.parseColor("#10B981") else Color.parseColor("#F43F5E"))
                            }
                        } else {
                            labels.addAll(listOf("RELIANCE", "TCS", "INFY", "HDFC"))
                            values.addAll(listOf(0f, 0f, 0f, 0f))
                            colors.addAll(listOf(Color.parseColor("#10B981"), Color.parseColor("#10B981"), Color.parseColor("#10B981"), Color.parseColor("#10B981")))
                        }

                        val maxVal = values.maxOrNull()?.coerceAtLeast(100f) ?: 100f
                        val chartBitmap = drawMultiBarChart(
                            labels = labels,
                            values = values,
                            maxValue = maxVal,
                            colors = colors,
                            isDark = isDark,
                            currencyPrefix = "₹"
                        )
                        views.setImageViewBitmap(R.id.img_analytics_chart, chartBitmap)
                    }

                    "habits" -> {
                        val allHabits = dao.getHabitsForUser(userId)
                        val last7Days = (6 downTo 0).map { offset ->
                            val c = Calendar.getInstance()
                            c.add(Calendar.DAY_OF_YEAR, -offset)
                            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.time)
                        }
                        val dayLabels = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

                        val dailyStats = last7Days.map { dateStr ->
                            val c = Calendar.getInstance().apply {
                                time = TrackWiseUtils.parseDate(dateStr)
                            }
                            val dayLabel = dayLabels[(c.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)]
                            val dueHabits = allHabits.filter { TrackWiseUtils.shouldShowHabitOnDate(it, dateStr) }
                            val completedCount = dueHabits.count { it.daysCompletedJson.contains(dateStr) }
                            val totalCount = dueHabits.size.coerceAtLeast(1)
                            val pct = (completedCount.toFloat() / totalCount * 100).toInt()
                            Triple(dayLabel, pct, dateStr == todayStr)
                        }

                        val overallPct = if (dailyStats.isNotEmpty()) dailyStats.map { it.second }.average().toInt() else 0
                        val todayCompleted = allHabits.filter { TrackWiseUtils.shouldShowHabitOnDate(it, todayStr) }.count { it.daysCompletedJson.contains(todayStr) }
                        val todayTotal = allHabits.filter { TrackWiseUtils.shouldShowHabitOnDate(it, todayStr) }.size

                        views.setTextViewText(R.id.txt_analytics_headline, "💪 7-Day Habit Consistency: $overallPct%")
                        views.setTextColor(R.id.txt_analytics_headline, Color.parseColor("#7C3AED"))
                        views.setTextViewText(R.id.txt_analytics_subtext, "Today: $todayCompleted/$todayTotal Completed")
                        views.setTextColor(R.id.txt_analytics_subtext, Color.parseColor("#0EA5E9"))

                        views.setTextViewText(R.id.txt_analytics_footer_left, "🔥 Weekly Momentum: ${if (overallPct >= 75) "Optimal 🚀" else "Building 🌱"}")
                        views.setTextViewText(R.id.txt_analytics_footer_right, "${allHabits.size} Active Habit(s)")

                        val chartBitmap = drawBarChart(
                            labels = dailyStats.map { it.first },
                            values = dailyStats.map { it.second.toFloat() },
                            maxValue = 100f,
                            barColor = Color.parseColor("#7C3AED"),
                            highlightIndex = dailyStats.indexOfFirst { it.third },
                            highlightColor = Color.parseColor("#0EA5E9"),
                            isDark = isDark,
                            suffix = "%"
                        )
                        views.setImageViewBitmap(R.id.img_analytics_chart, chartBitmap)
                    }

                    "tasks" -> {
                        val allTasks = dao.getTasksForUser(userId)
                        val completedTasks = allTasks.filter { it.completed }
                        val pendingTasks = allTasks.filter { !it.completed }

                        val highPri = allTasks.count { it.priority.equals("high", ignoreCase = true) }
                        val medPri = allTasks.count { it.priority.equals("medium", ignoreCase = true) }
                        val lowPri = allTasks.count { it.priority.equals("low", ignoreCase = true) }

                        val compRate = if (allTasks.isNotEmpty()) (completedTasks.size.toFloat() / allTasks.size * 100).toInt() else 0

                        views.setTextViewText(R.id.txt_analytics_headline, "📝 Task Completion Velocity: $compRate%")
                        views.setTextColor(R.id.txt_analytics_headline, Color.parseColor("#0EA5E9"))
                        views.setTextViewText(R.id.txt_analytics_subtext, "${pendingTasks.size} Pending • ${completedTasks.size} Done")
                        views.setTextColor(R.id.txt_analytics_subtext, Color.parseColor("#10B981"))

                        views.setTextViewText(R.id.txt_analytics_footer_left, "⚡ High Priority: $highPri | Med: $medPri | Low: $lowPri")
                        views.setTextViewText(R.id.txt_analytics_footer_right, "Total: ${allTasks.size} Tasks")

                        val chartBitmap = drawBarChart(
                            labels = listOf("High", "Med", "Low", "Done", "Pending"),
                            values = listOf(highPri.toFloat(), medPri.toFloat(), lowPri.toFloat(), completedTasks.size.toFloat(), pendingTasks.size.toFloat()),
                            maxValue = (allTasks.size.toFloat()).coerceAtLeast(5f),
                            barColor = Color.parseColor("#0EA5E9"),
                            highlightIndex = 3,
                            highlightColor = Color.parseColor("#10B981"),
                            isDark = isDark,
                            suffix = ""
                        )
                        views.setImageViewBitmap(R.id.img_analytics_chart, chartBitmap)
                    }

                    "finance" -> {
                        val currentMonthStr = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
                        val logs = dao.getFinanceLogsForUser(userId)
                        val monthLogs = logs.filter { it.date.startsWith(currentMonthStr) }

                        val income = monthLogs.filter { it.type == "income" }.sumOf { it.amount }
                        val expense = monthLogs.filter { it.type == "expense" }.sumOf { it.amount }
                        val savings = monthLogs.filter { it.type == "savings" }.sumOf { it.amount }
                        val netBalance = income - (expense + savings)
                        val savingsRate = if (income > 0) ((savings + netBalance.coerceAtLeast(0.0)) / income * 100).toInt().coerceIn(0, 100) else 0

                        views.setTextViewText(R.id.txt_analytics_headline, "💰 Net Balance: ₹${netBalance.toInt()} (${savingsRate}% Saved)")
                        views.setTextColor(R.id.txt_analytics_headline, if (netBalance >= 0) Color.parseColor("#10B981") else Color.parseColor("#F43F5E"))
                        views.setTextViewText(R.id.txt_analytics_subtext, "Income: ₹${income.toInt()} • Exp: ₹${expense.toInt()}")
                        views.setTextColor(R.id.txt_analytics_subtext, textSecondaryColor)

                        views.setTextViewText(R.id.txt_analytics_footer_left, "💳 Savings Reserve: ₹${savings.toInt()}")
                        views.setTextViewText(R.id.txt_analytics_footer_right, "${monthLogs.size} Transactions this month")

                        val maxFinVal = maxOf(income, expense, savings, 1000.0).toFloat()
                        val chartBitmap = drawMultiBarChart(
                            labels = listOf("Income", "Expense", "Savings", "Net"),
                            values = listOf(income.toFloat(), expense.toFloat(), savings.toFloat(), netBalance.coerceAtLeast(0.0).toFloat()),
                            maxValue = maxFinVal,
                            colors = listOf(
                                Color.parseColor("#10B981"),
                                Color.parseColor("#F43F5E"),
                                Color.parseColor("#7C3AED"),
                                Color.parseColor("#0EA5E9")
                            ),
                            isDark = isDark,
                            currencyPrefix = "₹"
                        )
                        views.setImageViewBitmap(R.id.img_analytics_chart, chartBitmap)
                    }

                    "health" -> {
                        val last7Days = (6 downTo 0).map { offset ->
                            val c = Calendar.getInstance()
                            c.add(Calendar.DAY_OF_YEAR, -offset)
                            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.time)
                        }
                        val dayLabels = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

                        val sleepLogs = dao.getSleepLogsForUser(userId)
                        val waterLogs = dao.getWaterLogsForUser(userId)
                        val exerciseLogs = dao.getExerciseLogsForUser(userId)
                        val weightLogs = dao.getWeightEntriesForUser(userId)
                        val vitals = dao.getVitalReadingsForUser(userId)

                        val daysData = last7Days.map { dateStr ->
                            val c = Calendar.getInstance().apply {
                                time = TrackWiseUtils.parseDate(dateStr)
                            }
                            val dayLabel = dayLabels[(c.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)]
                            val dateFormatted = SimpleDateFormat("EEE, MMM d", Locale.US).format(c.time)
                            
                            val weightEntry = weightLogs.filter { it.date == dateStr }.maxByOrNull { it.time ?: "" }
                                ?: weightLogs.filter { it.date <= dateStr }.maxByOrNull { it.date }
                            val weight = weightEntry?.weightKg

                            val waterSum = waterLogs.filter { it.date == dateStr }.sumOf { it.glasses }.toDouble()
                            val water = if (waterSum > 0.0) waterSum else null

                            val exerciseSum = exerciseLogs.filter { it.date == dateStr }.sumOf { it.durationMinutes }.toDouble()
                            val exercise = if (exerciseSum > 0.0) exerciseSum else null

                            val sleepSum = sleepLogs.filter { it.date == dateStr }.sumOf { it.hoursSlept }
                            val sleep = if (sleepSum > 0.0) sleepSum else null

                            val sugarReadings = vitals.filter { it.date.take(10) == dateStr && (it.type == "blood_sugar" || it.type.lowercase().contains("sugar")) }
                            val sugar = if (sugarReadings.isNotEmpty()) {
                                sugarReadings.mapNotNull { it.value.toDoubleOrNull() }.average().takeIf { !it.isNaN() }
                            } else null

                            val bpReadings = vitals.filter { it.date.take(10) == dateStr && (it.type == "blood_pressure" || it.type.lowercase().contains("pressure") || it.type.lowercase().contains("bp")) }
                            val systolicBp = if (bpReadings.isNotEmpty()) {
                                bpReadings.mapNotNull { r -> r.value.split("/").firstOrNull()?.trim()?.toDoubleOrNull() ?: r.value.toDoubleOrNull() }.average().takeIf { !it.isNaN() }
                            } else null

                            val waistReadings = vitals.filter { it.date.take(10) == dateStr && it.type.lowercase().contains("waist") }
                            val waist = if (waistReadings.isNotEmpty()) {
                                waistReadings.mapNotNull { it.value.toDoubleOrNull() }.average().takeIf { !it.isNaN() }
                            } else null

                            UnifiedDayDataWidget(
                                dateStr = dateStr,
                                label = dayLabel,
                                dateFormatted = dateFormatted,
                                weight = weight,
                                water = water,
                                exercise = exercise,
                                sleep = sleep,
                                sugar = sugar,
                                systolicBp = systolicBp,
                                waist = waist,
                                isToday = (dateStr == todayStr)
                            )
                        }

                        val inspectedIdx = widgetPrefs.getInt("health_inspected_idx_$appWidgetId", 6).coerceIn(0, (daysData.size - 1).coerceAtLeast(0))
                        val inspectedDay = daysData.getOrNull(inspectedIdx) ?: daysData.last()

                        views.setTextViewText(R.id.txt_analytics_headline, "❤️ ${inspectedDay.dateFormatted} • Health Matrix")
                        views.setTextColor(R.id.txt_analytics_headline, Color.parseColor("#F43F5E"))

                        views.setTextViewText(R.id.txt_analytics_subtext, "Tap graph to cycle day's tooltip 👆")
                        views.setTextColor(R.id.txt_analytics_subtext, textSecondaryColor)

                        val fWater = inspectedDay.water?.toInt() ?: 0
                        val fWeight = String.format(Locale.US, "%.1f", inspectedDay.weight ?: 70.0)
                        val fSleep = String.format(Locale.US, "%.1f", inspectedDay.sleep ?: 0.0)
                        val fEx = inspectedDay.exercise?.toInt() ?: 0
                        views.setTextViewText(R.id.txt_analytics_footer_left, "💧${fWater}gl  ⚖️${fWeight}kg  😴${fSleep}h  🏃${fEx}m")

                        val fSugar = if (inspectedDay.sugar != null && inspectedDay.sugar > 0.0) "${inspectedDay.sugar.toInt()}" else "--"
                        val fBp = if (inspectedDay.systolicBp != null && inspectedDay.systolicBp > 0.0) "${inspectedDay.systolicBp.toInt()}" else "--"
                        val fWaist = if (inspectedDay.waist != null && inspectedDay.waist > 0.0) String.format(Locale.US, "%.1f", inspectedDay.waist) else "--"
                        views.setTextViewText(R.id.txt_analytics_footer_right, "🩸$fSugar  🩺$fBp  📏$fWaist")

                        // Tapping chart cycles day tooltip; tapping root/headers opens app
                        views.setOnClickPendingIntent(R.id.img_analytics_chart, getCycleHealthDayPendingIntent(context, appWidgetId))

                        val chartBitmap = drawHealthLineGraph(daysData, inspectedIdx, isDark)
                        views.setImageViewBitmap(R.id.img_analytics_chart, chartBitmap)
                    }

                    "breakers" -> {
                        // Preserved Resources & Relapse Prevention Analysis
                        val badHabitsPrefs = context.getSharedPreferences("trackwise_bad_habits", Context.MODE_PRIVATE)
                        val rawHabitsJson = badHabitsPrefs.getString("bad_habits_$userId", null)
                        val habitsCount = if (!rawHabitsJson.isNullOrBlank()) {
                            try { org.json.JSONArray(rawHabitsJson).length() } catch (e: Exception) { 3 }
                        } else 3

                        views.setTextViewText(R.id.txt_analytics_headline, "🛡️ Preserved Resources & Defense")
                        views.setTextColor(R.id.txt_analytics_headline, Color.parseColor("#F43F5E"))
                        views.setTextViewText(R.id.txt_analytics_subtext, "Urge Self-Control Active")
                        views.setTextColor(R.id.txt_analytics_subtext, Color.parseColor("#10B981"))

                        views.setTextViewText(R.id.txt_analytics_footer_left, "💰 Wealth, ⏰ Time, 🛡️ Health, 😊 Mood")
                        views.setTextViewText(R.id.txt_analytics_footer_right, "$habitsCount Habit Breakers")

                        val chartBitmap = drawMultiBarChart(
                            labels = listOf("Money", "Time", "Health", "Mood"),
                            values = listOf(85f, 70f, 90f, 75f),
                            maxValue = 100f,
                            colors = listOf(
                                Color.parseColor("#10B981"),
                                Color.parseColor("#6366F1"),
                                Color.parseColor("#EC4899"),
                                Color.parseColor("#F97316")
                            ),
                            isDark = isDark,
                            currencyPrefix = ""
                        )
                        views.setImageViewBitmap(R.id.img_analytics_chart, chartBitmap)
                    }
                }

                appWidgetManager.updateAppWidget(appWidgetId, views)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    // Chart Drawing Helpers for crisp RemoteViews Bitmaps
    private fun drawBarChart(
        labels: List<String>,
        values: List<Float>,
        maxValue: Float,
        barColor: Int,
        highlightIndex: Int,
        highlightColor: Int,
        isDark: Boolean,
        suffix: String
    ): Bitmap {
        val width = 600
        val height = 220
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 24f
            color = if (isDark) Color.parseColor("#94A3B8") else Color.parseColor("#64748B")
            textAlign = Paint.Align.CENTER
        }

        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 20f
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }

        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) Color.parseColor("#334155") else Color.parseColor("#E2E8F0")
            strokeWidth = 2f
        }

        // Draw baseline
        val baselineY = height - 44f
        canvas.drawLine(30f, baselineY, width - 30f, baselineY, gridPaint)

        val count = labels.size
        if (count == 0) return bitmap

        val availableWidth = width - 60f
        val slotWidth = availableWidth / count
        val barWidth = (slotWidth * 0.55f).coerceAtLeast(16f)

        for (i in 0 until count) {
            val cx = 30f + (i * slotWidth) + (slotWidth / 2f)
            val v = values.getOrNull(i) ?: 0f
            val fraction = (v / maxValue).coerceIn(0.05f, 1f)
            val barHeight = fraction * (baselineY - 45f)
            val topY = baselineY - barHeight

            val isHighlighted = i == highlightIndex
            paint.color = if (isHighlighted) highlightColor else barColor
            val rect = RectF(cx - barWidth / 2f, topY, cx + barWidth / 2f, baselineY)
            canvas.drawRoundRect(rect, 8f, 8f, paint)

            // Draw Value on top
            valPaint.color = if (isHighlighted) highlightColor else (if (isDark) Color.parseColor("#F8FAFC") else Color.parseColor("#0F172A"))
            val valText = if (suffix == "%") "${v.toInt()}%" else if (suffix == "h") (if (v % 1.0f == 0f) "${v.toInt()}h" else String.format(Locale.US, "%.1fh", v)) else if (suffix == "ml") "${v.toInt()}" else "${v.toInt()}"
            canvas.drawText(valText, cx, (topY - 8f).coerceAtLeast(24f), valPaint)

            // Draw Label at bottom
            canvas.drawText(labels[i], cx, height - 12f, textPaint)
        }

        return bitmap
    }

    private fun drawMultiBarChart(
        labels: List<String>,
        values: List<Float>,
        maxValue: Float,
        colors: List<Int>,
        isDark: Boolean,
        currencyPrefix: String
    ): Bitmap {
        val width = 600
        val height = 220
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 24f
            color = if (isDark) Color.parseColor("#94A3B8") else Color.parseColor("#64748B")
            textAlign = Paint.Align.CENTER
        }

        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 20f
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }

        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) Color.parseColor("#334155") else Color.parseColor("#E2E8F0")
            strokeWidth = 2f
        }

        val baselineY = height - 44f
        canvas.drawLine(30f, baselineY, width - 30f, baselineY, gridPaint)

        val count = labels.size
        if (count == 0) return bitmap

        val availableWidth = width - 60f
        val slotWidth = availableWidth / count
        val barWidth = (slotWidth * 0.58f).coerceAtLeast(18f)

        for (i in 0 until count) {
            val cx = 30f + (i * slotWidth) + (slotWidth / 2f)
            val v = values.getOrNull(i) ?: 0f
            val fraction = (v / maxValue).coerceIn(0.08f, 1f)
            val barHeight = fraction * (baselineY - 45f)
            val topY = baselineY - barHeight

            val color = colors.getOrElse(i) { Color.parseColor("#7C3AED") }
            paint.color = color
            val rect = RectF(cx - barWidth / 2f, topY, cx + barWidth / 2f, baselineY)
            canvas.drawRoundRect(rect, 8f, 8f, paint)

            // Draw Value
            valPaint.color = color
            val valText = if (currencyPrefix.isNotEmpty()) "$currencyPrefix${v.toInt()}" else "${v.toInt()}%"
            canvas.drawText(valText, cx, (topY - 8f).coerceAtLeast(24f), valPaint)

            // Draw Label
            canvas.drawText(labels[i], cx, height - 12f, textPaint)
        }

        return bitmap
    }

    private fun drawHealthLineGraph(
        daysData: List<UnifiedDayDataWidget>,
        inspectedIndex: Int,
        isDark: Boolean
    ): Bitmap {
        val width = 680
        val height = 280
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val count = daysData.size
        if (count == 0) return bitmap

        val inspectedIdx = inspectedIndex.coerceIn(0, count - 1)
        val inspectedDay = daysData[inspectedIdx]

        // Layout plotting boundaries
        val topY = 94f // Leaves ample space for floating tooltip card
        val bottomY = height - 40f // Leaves space for bottom day labels
        val graphHeight = bottomY - topY
        val startX = 40f
        val endX = width - 40f
        val availableWidth = endX - startX
        val slotWidth = availableWidth / (count - 1).coerceAtLeast(1)

        // 1. Draw subtle horizontal grid lines (0%, 25%, 50%, 75%, 100%)
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) Color.parseColor("#334155") else Color.parseColor("#E2E8F0")
            strokeWidth = 1.5f
        }
        for (i in 0..4) {
            val y = topY + (i * graphHeight / 4f)
            canvas.drawLine(startX, y, endX, y, gridPaint)
        }

        // Helper to adjust color alpha
        fun adjustAlpha(color: Int, factor: Float): Int {
            val alpha = Math.round(Color.alpha(color) * factor).coerceIn(0, 255)
            return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
        }

        // Define 7 Core Series (Identical to UnifiedHealthAnalyticsCard)
        data class MetricSeriesConfig(
            val name: String,
            val emoji: String,
            val unit: String,
            val colorHex: String,
            val values: List<Double?>,
            val target: Double
        )

        val allSeries = listOf(
            MetricSeriesConfig("Water", "💧", "gl", "#0284C7", daysData.map { it.water }, 8.0),
            MetricSeriesConfig("Weight", "⚖️", "kg", "#6366F1", daysData.map { it.weight }, 70.0),
            MetricSeriesConfig("Sleep", "😴", "h", "#F59E0B", daysData.map { it.sleep }, 8.0),
            MetricSeriesConfig("Exercise", "🏃", "m", "#10B981", daysData.map { it.exercise }, 45.0),
            MetricSeriesConfig("Sugar", "🩸", "mg", "#E11D48", daysData.map { it.sugar }, 100.0),
            MetricSeriesConfig("BP", "🩺", "mmHg", "#8B5CF6", daysData.map { it.systolicBp }, 120.0),
            MetricSeriesConfig("Waist", "📏", "in", "#EC4899", daysData.map { it.waist }, 32.0)
        )

        // Filter to series that have at least one active value
        val activeSeries = allSeries.filter { s -> s.values.any { it != null && it > 0.0 } }

        // 2. Draw each active series with smooth cubic bezier, area gradient, and glowing points
        activeSeries.forEach { series ->
            val colorInt = Color.parseColor(series.colorHex)
            val validVals = series.values.filterNotNull().filter { it > 0.0 }
            val minVal = if (validVals.isNotEmpty()) validVals.minOrNull() ?: 0.0 else 0.0
            val maxVal = if (validVals.isNotEmpty()) validVals.maxOrNull() ?: series.target else series.target
            val effectiveMin = if (minVal == maxVal) (minVal * 0.8).coerceAtLeast(0.0) else minVal
            val effectiveMax = if (minVal == maxVal) (maxVal * 1.2).coerceAtLeast(1.0) else maxVal
            val range = Math.max(0.0001, effectiveMax - effectiveMin)

            val points = mutableListOf<android.graphics.PointF?>()
            for (i in 0 until count) {
                val v = series.values[i]
                if (v != null && v > 0.0) {
                    val normY = ((v - effectiveMin) / range).toFloat().coerceIn(0f, 1f)
                    val x = startX + i * slotWidth
                    val y = bottomY - normY * graphHeight
                    points.add(android.graphics.PointF(x, y))
                } else {
                    points.add(null)
                }
            }

            // Draw Cubic Bézier Path & Area Wash
            val nonNullPoints = points.filterNotNull()
            if (nonNullPoints.size >= 2) {
                val strokePath = android.graphics.Path()
                val fillPath = android.graphics.Path()
                var isFirst = true
                var prevPoint: android.graphics.PointF? = null
                var firstPoint: android.graphics.PointF? = null
                var lastPoint: android.graphics.PointF? = null

                for (i in 0 until points.size) {
                    val pt = points[i]
                    if (pt != null) {
                        if (isFirst) {
                            strokePath.moveTo(pt.x, pt.y)
                            fillPath.moveTo(pt.x, bottomY)
                            fillPath.lineTo(pt.x, pt.y)
                            firstPoint = pt
                            isFirst = false
                        } else {
                            val prev = prevPoint ?: pt
                            val midX = (prev.x + pt.x) / 2f
                            strokePath.cubicTo(midX, prev.y, midX, pt.y, pt.x, pt.y)
                            fillPath.cubicTo(midX, prev.y, midX, pt.y, pt.x, pt.y)
                        }
                        prevPoint = pt
                        lastPoint = pt
                    }
                }

                if (firstPoint != null && lastPoint != null) {
                    fillPath.lineTo(lastPoint.x, bottomY)
                    fillPath.close()

                    // Area Wash Gradient
                    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.FILL
                        shader = android.graphics.LinearGradient(
                            0f, topY, 0f, bottomY,
                            adjustAlpha(colorInt, 0.16f),
                            adjustAlpha(colorInt, 0.01f),
                            android.graphics.Shader.TileMode.CLAMP
                        )
                    }
                    canvas.drawPath(fillPath, fillPaint)
                }

                // Stroke line
                val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = colorInt
                    strokeWidth = 3.5f
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                canvas.drawPath(strokePath, linePaint)
            }

            // Glowing Dots
            for (i in 0 until count) {
                val pt = points[i]
                if (pt != null) {
                    val isInspected = (i == inspectedIdx)
                    val haloRadius = if (isInspected) 8.5f else 5.5f
                    val dotRadius = if (isInspected) 5f else 3.5f
                    val coreRadius = if (isInspected) 2f else 1.2f

                    val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = adjustAlpha(colorInt, if (isInspected) 0.40f else 0.22f)
                        style = Paint.Style.FILL
                    }
                    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = colorInt
                        style = Paint.Style.FILL
                    }
                    val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.WHITE
                        style = Paint.Style.FILL
                    }

                    canvas.drawCircle(pt.x, pt.y, haloRadius, haloPaint)
                    canvas.drawCircle(pt.x, pt.y, dotRadius, dotPaint)
                    canvas.drawCircle(pt.x, pt.y, coreRadius, corePaint)
                }
            }
        }

        // 3. Scrubber Vertical Line at Inspected Index
        val scrubberX = startX + inspectedIdx * slotWidth
        val scrubberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) Color.parseColor("#38BDF8") else Color.parseColor("#0284C7")
            strokeWidth = 2.5f
            pathEffect = android.graphics.DashPathEffect(floatArrayOf(6f, 6f), 0f)
        }
        canvas.drawLine(scrubberX, topY - 6f, scrubberX, bottomY + 2f, scrubberPaint)

        // 4. Floating Tooltip Overlay Card (Identical to UnifiedHealthAnalyticsCard)
        val tooltipWidth = 560f
        val tooltipHeight = 72f
        val tooltipLeft = ((width - tooltipWidth) / 2f).coerceAtLeast(16f)
        val tooltipRight = tooltipLeft + tooltipWidth
        val tooltipTop = 8f
        val tooltipBottom = tooltipTop + tooltipHeight

        val tooltipBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) Color.parseColor("#0F172A") else Color.parseColor("#1E293B")
            style = Paint.Style.FILL
        }
        val tooltipBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) Color.parseColor("#334155") else Color.parseColor("#475569")
            strokeWidth = 1.5f
            style = Paint.Style.STROKE
        }

        val tooltipRect = RectF(tooltipLeft, tooltipTop, tooltipRight, tooltipBottom)
        canvas.drawRoundRect(tooltipRect, 14f, 14f, tooltipBgPaint)
        canvas.drawRoundRect(tooltipRect, 14f, 14f, tooltipBorderPaint)

        // Tooltip Title Header
        val tooltipTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 16f
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        val headerStr = "🗓 ${inspectedDay.dateFormatted}${if (inspectedDay.isToday) " • Today" else ""}"
        canvas.drawText(headerStr, (tooltipLeft + tooltipRight) / 2f, tooltipTop + 20f, tooltipTitlePaint)

        // Tooltip Content Badges (2 clean rows)
        val metricTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 13.5f
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }

        val line1Parts = mutableListOf<String>()
        val waterVal = inspectedDay.water?.toInt() ?: 0
        line1Parts.add("💧 ${waterVal}gl")
        val weightVal = String.format(Locale.US, "%.1f", inspectedDay.weight ?: 70.0)
        line1Parts.add("⚖️ ${weightVal}kg")
        val sleepVal = String.format(Locale.US, "%.1f", inspectedDay.sleep ?: 0.0)
        line1Parts.add("😴 ${sleepVal}h")
        val exVal = inspectedDay.exercise?.toInt() ?: 0
        line1Parts.add("🏃 ${exVal}m")

        val line2Parts = mutableListOf<String>()
        val sugarVal = if (inspectedDay.sugar != null && inspectedDay.sugar > 0.0) "${inspectedDay.sugar.toInt()}mg" else "--"
        line2Parts.add("🩸 $sugarVal")
        val bpVal = if (inspectedDay.systolicBp != null && inspectedDay.systolicBp > 0.0) "${inspectedDay.systolicBp.toInt()}mmHg" else "--"
        line2Parts.add("🩺 $bpVal")
        val waistVal = if (inspectedDay.waist != null && inspectedDay.waist > 0.0) "${String.format(Locale.US, "%.1f", inspectedDay.waist)}in" else "--"
        line2Parts.add("📏 $waistVal")

        metricTextPaint.color = Color.parseColor("#E2E8F0")
        canvas.drawText(line1Parts.joinToString("   "), (tooltipLeft + tooltipRight) / 2f, tooltipTop + 42f, metricTextPaint)
        metricTextPaint.color = Color.parseColor("#94A3B8")
        canvas.drawText(line2Parts.joinToString("     "), (tooltipLeft + tooltipRight) / 2f, tooltipTop + 62f, metricTextPaint)

        // 5. Day labels at the bottom with inspected indicator pill
        for (i in 0 until count) {
            val cx = startX + i * slotWidth
            val isInspected = (i == inspectedIdx)
            val isToday = daysData[i].isToday

            if (isInspected) {
                val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isDark) Color.parseColor("#334155") else Color.parseColor("#E2E8F0")
                }
                canvas.drawRoundRect(RectF(cx - 22f, height - 26f, cx + 22f, height - 4f), 6f, 6f, pillPaint)
            }

            val dayLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = if (isInspected) 16f else 14.5f
                isFakeBoldText = isInspected || isToday
                textAlign = Paint.Align.CENTER
                color = when {
                    isInspected -> if (isDark) Color.parseColor("#38BDF8") else Color.parseColor("#0284C7")
                    isToday -> if (isDark) Color.parseColor("#F43F5E") else Color.parseColor("#BE123C")
                    else -> if (isDark) Color.parseColor("#94A3B8") else Color.parseColor("#64748B")
                }
            }
            canvas.drawText(daysData[i].label, cx, height - 10f, dayLabelPaint)
        }

        return bitmap
    }
}

data class UnifiedDayDataWidget(
    val dateStr: String,
    val label: String,
    val dateFormatted: String,
    val weight: Double?,
    val water: Double?,
    val exercise: Double?,
    val sleep: Double?,
    val sugar: Double?,
    val systolicBp: Double?,
    val waist: Double?,
    val isToday: Boolean
)
