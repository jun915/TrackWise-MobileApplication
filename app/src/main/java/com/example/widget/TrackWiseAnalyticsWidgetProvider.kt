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
                        val last5Days = (4 downTo 0).map { offset ->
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

                        val daysData = last5Days.map { dateStr ->
                            val c = Calendar.getInstance().apply {
                                time = TrackWiseUtils.parseDate(dateStr)
                            }
                            val dayLabel = dayLabels[(c.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)]
                            
                            val weightEntry = weightLogs.filter { it.date == dateStr }.maxByOrNull { it.time ?: "" }
                                ?: weightLogs.filter { it.date <= dateStr }.maxByOrNull { it.date }
                            val weight = weightEntry?.weightKg ?: 70.0

                            val water = waterLogs.filter { it.date == dateStr }.sumOf { it.glasses }
                            val exercise = exerciseLogs.filter { it.date == dateStr }.sumOf { it.durationMinutes }
                            val sleep = sleepLogs.filter { it.date == dateStr }.sumOf { it.hoursSlept }

                            val sugarReadings = vitals.filter { it.date == dateStr && it.type == "blood_sugar" }
                            val sugar = if (sugarReadings.isNotEmpty()) {
                                sugarReadings.mapNotNull { it.value.toDoubleOrNull() }.average()
                            } else {
                                0.0
                            }

                            UnifiedDayDataWidget(dayLabel, weight, water, exercise.toDouble(), sleep, sugar, dateStr == todayStr)
                        }

                        views.setTextViewText(R.id.txt_analytics_headline, "❤️ Unified Health Analytics")
                        views.setTextColor(R.id.txt_analytics_headline, Color.parseColor("#F43F5E"))

                        views.setTextViewText(R.id.txt_analytics_subtext, "5-Day Correlation: Wt • Wtr • Ex • Slp • Sgr")
                        views.setTextColor(R.id.txt_analytics_subtext, textSecondaryColor)

                        views.setTextViewText(R.id.txt_analytics_footer_left, "🔴 Wt  🔵 Wtr  🟠 Ex  🟣 Slp  🟢 Sgr")
                        views.setTextViewText(R.id.txt_analytics_footer_right, "Multi-Line Correlation Graph")

                        val chartBitmap = drawHealthLineGraph(daysData, isDark)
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
        isDark: Boolean
    ): Bitmap {
        val width = 600
        val height = 220
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) Color.parseColor("#334155") else Color.parseColor("#E2E8F0")
            strokeWidth = 2f
        }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 22f
            color = if (isDark) Color.parseColor("#94A3B8") else Color.parseColor("#64748B")
            textAlign = Paint.Align.CENTER
        }

        val baselineY = height - 44f
        // Draw baseline and grid lines
        canvas.drawLine(30f, baselineY, width - 30f, baselineY, gridPaint)
        for (i in 1..3) {
            val y = baselineY - (i * (baselineY - 45f) / 4f)
            canvas.drawLine(30f, y, width - 30f, y, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDark) Color.parseColor("#1E293B") else Color.parseColor("#F1F5F9")
                strokeWidth = 1.5f
            })
        }

        val count = daysData.size
        if (count == 0) return bitmap

        val availableWidth = width - 60f
        val slotWidth = availableWidth / (count - 1).coerceAtLeast(1)

        val maxWeight = daysData.maxOf { it.weight }.coerceAtLeast(1.0)
        val maxWater = daysData.maxOf { it.water.toDouble() }.coerceAtLeast(1.0)
        val maxExercise = daysData.maxOf { it.exercise }.coerceAtLeast(1.0)
        val maxSleep = daysData.maxOf { it.sleep }.coerceAtLeast(1.0)
        val maxSugar = daysData.maxOf { it.sugar }.coerceAtLeast(1.0)

        // Helper to draw a single line
        fun drawMetricLine(
            values: List<Double>,
            maxVal: Double,
            colorCode: String
        ) {
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor(colorCode)
                strokeWidth = 4f
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
            }
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor(colorCode)
                style = Paint.Style.FILL
            }
            val dotInnerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.FILL
            }

            val points = values.mapIndexed { idx, v ->
                val x = 30f + idx * slotWidth
                val fraction = (v / maxVal).coerceIn(0.0, 1.0)
                val y = baselineY - fraction * (baselineY - 45f)
                android.graphics.PointF(x, y.toFloat())
            }

            // Draw line connections
            for (i in 0 until points.size - 1) {
                val p1 = points[i]
                val p2 = points[i + 1]
                canvas.drawLine(p1.x, p1.y, p2.x, p2.y, linePaint)
            }

            // Draw dots
            for (i in points.indices) {
                val p = points[i]
                val isHighlighted = daysData[i].isToday
                val radius = if (isHighlighted) 7f else 5f
                canvas.drawCircle(p.x, p.y, radius, dotPaint)
                canvas.drawCircle(p.x, p.y, radius - 2.5f, dotInnerPaint)
            }
        }

        // Draw the 5 metrics
        drawMetricLine(daysData.map { it.weight }, maxWeight, "#F43F5E") // Weight (Rose)
        drawMetricLine(daysData.map { it.water.toDouble() }, maxWater, "#06B6D4") // Water (Cyan)
        drawMetricLine(daysData.map { it.exercise }, maxExercise, "#F97316") // Exercise (Orange)
        drawMetricLine(daysData.map { it.sleep }, maxSleep, "#8B5CF6") // Sleep (Violet)
        
        val hasSugar = daysData.any { it.sugar > 0.0 }
        if (hasSugar) {
            drawMetricLine(daysData.map { it.sugar }, maxSugar, "#10B981") // Sugar (Green)
        }

        // Draw day labels at the bottom
        for (i in 0 until count) {
            val cx = 30f + i * slotWidth
            val isHighlighted = daysData[i].isToday
            textPaint.color = if (isHighlighted) (if (isDark) Color.parseColor("#F43F5E") else Color.parseColor("#BE123C")) else (if (isDark) Color.parseColor("#94A3B8") else Color.parseColor("#64748B"))
            textPaint.isFakeBoldText = isHighlighted
            canvas.drawText(daysData[i].label, cx, height - 12f, textPaint)
        }

        return bitmap
    }
}

data class UnifiedDayDataWidget(
    val label: String,
    val weight: Double,
    val water: Int,
    val exercise: Double,
    val sleep: Double,
    val sugar: Double,
    val isToday: Boolean
)
