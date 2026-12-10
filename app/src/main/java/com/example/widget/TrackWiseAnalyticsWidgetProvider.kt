package com.example.widget

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.widget.RemoteViews
import com.example.R
import com.example.data.TrackWiseDatabase
import com.example.utils.TrackWiseUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class TrackWiseAnalyticsWidgetProvider : AppWidgetProvider() {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    companion object {
        const val ACTION_CHANGE_ANALYTICS_TAB = "com.example.widget.ACTION_CHANGE_ANALYTICS_TAB"
        const val ACTION_CYCLE_HEALTH_DAY = "com.example.widget.ACTION_CYCLE_HEALTH_DAY"
        const val ACTION_REFRESH_ANALYTICS = "com.example.widget.ACTION_REFRESH_ANALYTICS"
        const val ACTION_ANALYTICS_WIDGET_AUTOREFRESH = "com.example.widget.ACTION_ANALYTICS_WIDGET_AUTOREFRESH"
        const val EXTRA_TAB_NAME = "extra_tab_name"
        const val PREFS_NAME = "trackwise_analytics_widget_prefs"
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        val pendingResult = try { goAsync() } catch (_: Throwable) { null }
        scope.launch {
            try {
                for (id in appWidgetIds) {
                    renderWidget(context, appWidgetManager, id)
                }
                scheduleNextUpdate(context)
            } catch (t: Throwable) {
                t.printStackTrace()
            } finally {
                try { pendingResult?.finish() } catch (_: Throwable) {}
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        when (action) {
            ACTION_CHANGE_ANALYTICS_TAB -> {
                val appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                val tabName = intent.getStringExtra(EXTRA_TAB_NAME) ?: "finance"
                if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    val pendingResult = try { goAsync() } catch (_: Throwable) { null }
                    scope.launch {
                        try {
                            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                                .edit().putString("active_tab_$appWidgetId", tabName).apply()
                            renderWidget(context, AppWidgetManager.getInstance(context), appWidgetId)
                        } catch (t: Throwable) {
                            t.printStackTrace()
                        } finally {
                            try { pendingResult?.finish() } catch (_: Throwable) {}
                        }
                    }
                }
            }
            ACTION_CYCLE_HEALTH_DAY -> {
                val appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    val pendingResult = try { goAsync() } catch (_: Throwable) { null }
                    scope.launch {
                        try {
                            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                            val nextIdx = (prefs.getInt("health_inspected_idx_$appWidgetId", 6) + 1) % 7
                            prefs.edit().putInt("health_inspected_idx_$appWidgetId", nextIdx).apply()
                            renderWidget(context, AppWidgetManager.getInstance(context), appWidgetId)
                        } catch (t: Throwable) {
                            t.printStackTrace()
                        } finally {
                            try { pendingResult?.finish() } catch (_: Throwable) {}
                        }
                    }
                }
            }
            ACTION_REFRESH_ANALYTICS,
            ACTION_ANALYTICS_WIDGET_AUTOREFRESH -> {
                val pendingResult = try { goAsync() } catch (_: Throwable) { null }
                scope.launch {
                    try {
                        val manager = AppWidgetManager.getInstance(context)
                        val ids = intent.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS)
                            ?: manager.getAppWidgetIds(ComponentName(context, TrackWiseAnalyticsWidgetProvider::class.java))
                        for (id in ids) {
                            renderWidget(context, manager, id)
                        }
                        if (action == ACTION_ANALYTICS_WIDGET_AUTOREFRESH) {
                            scheduleNextUpdate(context)
                        }
                    } catch (t: Throwable) {
                        t.printStackTrace()
                    } finally {
                        try { pendingResult?.finish() } catch (_: Throwable) {}
                    }
                }
            }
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
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = TrackWiseWidgetKit.createBroadcastPendingIntent(
            context,
            TrackWiseAnalyticsWidgetProvider::class.java,
            ACTION_ANALYTICS_WIDGET_AUTOREFRESH,
            202609
        )
        try {
            val triggerTime = System.currentTimeMillis() + 900_000L
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC, triggerTime, pendingIntent)
            } else {
                alarmManager.set(AlarmManager.RTC, triggerTime, pendingIntent)
            }
        } catch (_: Exception) {
        }
    }

    private fun cancelNextUpdate(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = TrackWiseWidgetKit.createBroadcastPendingIntent(
            context,
            TrackWiseAnalyticsWidgetProvider::class.java,
            ACTION_ANALYTICS_WIDGET_AUTOREFRESH,
            202609
        )
        try {
            alarmManager.cancel(pendingIntent)
        } catch (_: Exception) {
        }
    }

    private suspend fun renderWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
        try {
            val db = TrackWiseDatabase.getDatabase(context)
            val dao = db.trackWiseDao()
            val userId = TrackWiseWidgetKit.resolveActiveUserId(context, dao)
            val palette = TrackWiseWidgetKit.resolveTheme(context)
            val widgetPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val rawTab = widgetPrefs.getString("active_tab_$appWidgetId", "finance") ?: "finance"
            val activeTab = if (rawTab == "breakers") "focus" else rawTab

            val views = RemoteViews(context.packageName, R.layout.trackwise_analytics_widget_layout)
            views.setInt(R.id.widget_analytics_root, "setBackgroundResource", palette.cardBgRes)
            views.setInt(R.id.tile_analytics_chart, "setBackgroundResource", palette.tileBgRes)
            views.setTextColor(R.id.txt_analytics_widget_title, palette.textPrimary)
            views.setTextColor(R.id.txt_analytics_timestamp, palette.textSecondary)
            views.setTextColor(R.id.txt_analytics_footer_left, palette.textSecondary)
            views.setTextColor(R.id.txt_analytics_footer_right, palette.accent)

            TrackWiseWidgetKit.applySafeTextSizes(
                context, views,
                R.id.txt_analytics_widget_title to 14f,
                R.id.txt_analytics_timestamp to 10f,
                R.id.tab_btn_finance to 10f,
                R.id.tab_btn_stocks to 10f,
                R.id.tab_btn_tasks to 10f,
                R.id.tab_btn_habits to 10f,
                R.id.tab_btn_health to 10f,
                R.id.tab_btn_focus to 10f,
                R.id.txt_analytics_headline to 13f,
                R.id.txt_analytics_subtext to 10f,
                R.id.txt_analytics_footer_left to 10f,
                R.id.txt_analytics_footer_right to 10f
            )

            views.setImageViewBitmap(
                R.id.img_analytics_badge,
                TrackWiseWidgetGraphics.drawHeaderBadge("analytics", palette.accentSoftBg, palette.accent)
            )
            views.setImageViewBitmap(
                R.id.img_analytics_refresh,
                TrackWiseWidgetGraphics.drawHeaderBadge("refresh", palette.accentSoftBg, palette.textSecondary, 60)
            )
            views.setOnClickPendingIntent(
                R.id.img_analytics_refresh,
                TrackWiseWidgetKit.createBroadcastPendingIntent(
                    context,
                    TrackWiseAnalyticsWidgetProvider::class.java,
                    ACTION_REFRESH_ANALYTICS,
                    3100 + appWidgetId
                )
            )

            val displayTime = SimpleDateFormat("MMM d • hh:mm a", Locale.US).format(Date())
            views.setTextViewText(R.id.txt_analytics_timestamp, "Updated $displayTime")

            val tabs = listOf(
                "finance" to R.id.tab_btn_finance,
                "stocks" to R.id.tab_btn_stocks,
                "tasks" to R.id.tab_btn_tasks,
                "habits" to R.id.tab_btn_habits,
                "health" to R.id.tab_btn_health,
                "focus" to R.id.tab_btn_focus
            )
            tabs.forEachIndexed { idx, (key, viewId) ->
                val selected = key.equals(activeTab, ignoreCase = true)
                views.setInt(viewId, "setBackgroundResource", if (selected) palette.accentPillRes else palette.pillBgRes)
                views.setTextColor(viewId, if (selected) Color.WHITE else palette.textSecondary)
                views.setOnClickPendingIntent(
                    viewId,
                    TrackWiseWidgetKit.createBroadcastPendingIntent(
                        context,
                        TrackWiseAnalyticsWidgetProvider::class.java,
                        ACTION_CHANGE_ANALYTICS_TAB,
                        3200 + appWidgetId * 16 + idx
                    ) {
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                        putExtra(EXTRA_TAB_NAME, key)
                    }
                )
            }

            val openAnalyticsIntent = TrackWiseWidgetKit.createDeepLinkPendingIntent(
                context, 3300 + activeTab.hashCode(), "analytics"
            )
            views.setOnClickPendingIntent(R.id.widget_analytics_root, openAnalyticsIntent)
            views.setOnClickPendingIntent(R.id.img_analytics_chart, openAnalyticsIntent)
            views.setOnClickPendingIntent(R.id.txt_analytics_footer_right, openAnalyticsIntent)

            val todayStr = TrackWiseUtils.getTodayString()

            when (activeTab) {
                "finance" -> {
                    val currentMonthStr = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
                    val logs = dao.getFinanceLogsForUser(userId).filter { it.date.startsWith(currentMonthStr) }
                    val income = logs.filter { it.type == "income" }.sumOf { it.amount }
                    val expense = logs.filter { it.type == "expense" }.sumOf { it.amount }
                    val savings = logs.filter { it.type == "savings" }.sumOf { it.amount }
                    val net = income - (expense + savings)
                    val rate = if (income > 0) ((savings + net.coerceAtLeast(0.0)) / income * 100).toInt().coerceIn(0, 100) else 0

                    views.setTextViewText(R.id.txt_analytics_headline, "Net: ${TrackWiseWidgetKit.formatCurrencyCompact(net)}")
                    views.setTextColor(R.id.txt_analytics_headline, if (net >= 0) palette.emerald else palette.rose)
                    views.setTextViewText(R.id.txt_analytics_subtext, "$rate% saved")
                    views.setTextColor(R.id.txt_analytics_subtext, palette.accent)
                    views.setTextViewText(
                        R.id.txt_analytics_footer_left,
                        "In ${TrackWiseWidgetKit.formatCurrencyCompact(income)} • Out ${TrackWiseWidgetKit.formatCurrencyCompact(expense)}"
                    )
                    views.setTextViewText(R.id.txt_analytics_footer_right, "${logs.size} logs")

                    val maxVal = maxOf(income, expense, savings, net.coerceAtLeast(0.0), 1000.0).toFloat()
                    val bmp = TrackWiseWidgetGraphics.drawModernBarChart(
                        labels = listOf("Income", "Expense", "Savings", "Net"),
                        values = listOf(income.toFloat(), expense.toFloat(), savings.toFloat(), net.coerceAtLeast(0.0).toFloat()),
                        maxValue = maxVal,
                        barColors = listOf(palette.emerald, palette.rose, palette.violet, palette.sky),
                        isDark = palette.isDark,
                        valueFormatter = { TrackWiseWidgetKit.formatCurrencyCompact(it.toDouble()) }
                    )
                    views.setImageViewBitmap(R.id.img_analytics_chart, bmp)
                }

                "stocks" -> {
                    val trades = dao.getStockTradesForUser(userId)
                    val totalPnL = trades.sumOf { it.netRealizedPnL ?: it.netProfit }
                    val openCount = trades.count { !it.isClosed }
                    val stockMap = trades.groupBy { it.stockName }
                    val topStocks = stockMap.map { (name, list) ->
                        name to list.sumOf { it.netRealizedPnL ?: it.netProfit }
                    }.sortedByDescending { abs(it.second) }.take(4)

                    views.setTextViewText(
                        R.id.txt_analytics_headline,
                        "Stock P&L: ${TrackWiseWidgetKit.formatCurrencyCompact(totalPnL, includeSign = true)}"
                    )
                    views.setTextColor(R.id.txt_analytics_headline, if (totalPnL >= 0) palette.emerald else palette.rose)
                    views.setTextViewText(R.id.txt_analytics_subtext, "$openCount open")
                    views.setTextColor(R.id.txt_analytics_subtext, palette.textSecondary)
                    views.setTextViewText(R.id.txt_analytics_footer_left, "${stockMap.size} symbols • ${trades.size} trades")
                    views.setTextViewText(R.id.txt_analytics_footer_right, "Portfolio")

                    val labels = if (topStocks.isNotEmpty()) topStocks.map { it.first } else listOf("NIFTY", "TCS", "INFY", "HDFC")
                    val values = if (topStocks.isNotEmpty()) topStocks.map { abs(it.second).toFloat() } else listOf(0f, 0f, 0f, 0f)
                    val colors = if (topStocks.isNotEmpty()) {
                        topStocks.map { if (it.second >= 0) palette.emerald else palette.rose }
                    } else {
                        listOf(palette.emerald, palette.emerald, palette.emerald, palette.emerald)
                    }
                    val bmp = TrackWiseWidgetGraphics.drawModernBarChart(
                        labels = labels,
                        values = values,
                        maxValue = values.maxOrNull()?.coerceAtLeast(100f) ?: 100f,
                        barColors = colors,
                        isDark = palette.isDark,
                        valueFormatter = { TrackWiseWidgetKit.formatCurrencyCompact(it.toDouble()) }
                    )
                    views.setImageViewBitmap(R.id.img_analytics_chart, bmp)
                }

                "tasks" -> {
                    val tasks = dao.getTasksForUser(userId)
                    val done = tasks.count { it.completed }
                    val pending = tasks.size - done
                    val high = tasks.count { it.priority.equals("high", ignoreCase = true) && !it.completed }
                    val med = tasks.count { it.priority.equals("medium", ignoreCase = true) && !it.completed }
                    val low = tasks.count { it.priority.equals("low", ignoreCase = true) && !it.completed }
                    val pct = if (tasks.isNotEmpty()) (done * 100 / tasks.size) else 0

                    views.setTextViewText(R.id.txt_analytics_headline, "Task Velocity: $pct%")
                    views.setTextColor(R.id.txt_analytics_headline, palette.accent)
                    views.setTextViewText(R.id.txt_analytics_subtext, "$done done • $pending left")
                    views.setTextColor(R.id.txt_analytics_subtext, palette.emerald)
                    views.setTextViewText(R.id.txt_analytics_footer_left, "Open High: $high • Med: $med • Low: $low")
                    views.setTextViewText(R.id.txt_analytics_footer_right, "${tasks.size} total")

                    val bmp = TrackWiseWidgetGraphics.drawModernBarChart(
                        labels = listOf("High", "Med", "Low", "Done", "Open"),
                        values = listOf(high.toFloat(), med.toFloat(), low.toFloat(), done.toFloat(), pending.toFloat()),
                        maxValue = tasks.size.toFloat().coerceAtLeast(4f),
                        barColors = listOf(palette.rose, palette.amber, palette.sky, palette.emerald, palette.accent),
                        isDark = palette.isDark,
                        valueFormatter = { it.toInt().toString() }
                    )
                    views.setImageViewBitmap(R.id.img_analytics_chart, bmp)
                }

                "habits" -> {
                    val allHabits = dao.getHabitsForUser(userId)
                    val dayLabels = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
                    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                    val series = (6 downTo 0).map { offset ->
                        val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -offset) }
                        val d = fmt.format(c.time)
                        val lbl = dayLabels[(c.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)]
                        val due = allHabits.filter { TrackWiseUtils.shouldShowHabitOnDate(it, d) }
                        val done = due.count { it.daysCompletedJson.contains(d) }
                        val pct = if (due.isNotEmpty()) (done * 100f / due.size) else 0f
                        lbl to pct
                    }
                    val avg = series.map { it.second }.average().toInt()
                    val bestStreak = allHabits.maxOfOrNull { it.streak } ?: 0

                    views.setTextViewText(R.id.txt_analytics_headline, "7-Day Habit Rate: $avg%")
                    views.setTextColor(R.id.txt_analytics_headline, palette.emerald)
                    views.setTextViewText(R.id.txt_analytics_subtext, "Best streak ${bestStreak}d")
                    views.setTextColor(R.id.txt_analytics_subtext, palette.accent)
                    views.setTextViewText(R.id.txt_analytics_footer_left, "${allHabits.size} tracked habits")
                    views.setTextViewText(R.id.txt_analytics_footer_right, "7D trend")

                    val bmp = TrackWiseWidgetGraphics.drawAreaSparkline(
                        labels = series.map { it.first },
                        values = series.map { it.second },
                        lineColor = palette.emerald,
                        isDark = palette.isDark,
                        valueFormatter = { "${it.toInt()}%" }
                    )
                    views.setImageViewBitmap(R.id.img_analytics_chart, bmp)
                }

                "health" -> {
                    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                    val dayLabels = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
                    val sleepLogs = dao.getSleepLogsForUser(userId)
                    val waterLogs = dao.getWaterLogsForUser(userId)
                    val exerciseLogs = dao.getExerciseLogsForUser(userId)

                    val days = (6 downTo 0).map { offset ->
                        val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -offset) }
                        val d = fmt.format(c.time)
                        val lbl = dayLabels[(c.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)]
                        val dateTitle = SimpleDateFormat("EEE, MMM d", Locale.US).format(c.time)
                        val water = waterLogs.filter { it.date == d }.sumOf { it.glasses }
                        val sleep = sleepLogs.filter { it.date == d }.sumOf { it.hoursSlept }
                        val exercise = exerciseLogs.filter { it.date == d }.sumOf { it.durationMinutes }
                        HealthDayPoint(lbl, dateTitle, water, sleep, exercise)
                    }
                    val idx = widgetPrefs.getInt("health_inspected_idx_$appWidgetId", 6).coerceIn(0, days.lastIndex)
                    val picked = days[idx]

                    views.setTextViewText(R.id.txt_analytics_headline, "${picked.dateTitle} Health")
                    views.setTextColor(R.id.txt_analytics_headline, palette.sky)
                    views.setTextViewText(R.id.txt_analytics_subtext, "Tap chart to cycle")
                    views.setTextColor(R.id.txt_analytics_subtext, palette.textSecondary)
                    views.setTextViewText(
                        R.id.txt_analytics_footer_left,
                        "Water ${picked.water}gl • Sleep ${String.format(Locale.US, "%.1f", picked.sleep)}h • Move ${picked.exercise}m"
                    )
                    views.setTextViewText(R.id.txt_analytics_footer_right, "Health")

                    views.setOnClickPendingIntent(
                        R.id.img_analytics_chart,
                        TrackWiseWidgetKit.createBroadcastPendingIntent(
                            context,
                            TrackWiseAnalyticsWidgetProvider::class.java,
                            ACTION_CYCLE_HEALTH_DAY,
                            3400 + appWidgetId
                        ) {
                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                        }
                    )

                    val bmp = drawHealthTrendBitmap(days, idx, palette)
                    views.setImageViewBitmap(R.id.img_analytics_chart, bmp)
                }

                "focus" -> {
                    val focus7d = TrackWiseWidgetKit.readLast7DaysFocusMinutes(context, userId)
                    val totalFocusMins = focus7d.sumOf { it.second }
                    val todayFocus = focus7d.lastOrNull()?.second ?: 0
                    val todayTasbih = TrackWiseWidgetKit.readTodayTasbihTaps(context, userId)

                    views.setTextViewText(R.id.txt_analytics_headline, "7-Day Focus: ${totalFocusMins}m")
                    views.setTextColor(R.id.txt_analytics_headline, palette.violet)
                    views.setTextViewText(R.id.txt_analytics_subtext, "Today ${todayFocus}m")
                    views.setTextColor(R.id.txt_analytics_subtext, palette.accent)
                    views.setTextViewText(R.id.txt_analytics_footer_left, "Tasbih today: $todayTasbih taps")
                    views.setTextViewText(R.id.txt_analytics_footer_right, "Deep Work")

                    val bmp = TrackWiseWidgetGraphics.drawAreaSparkline(
                        labels = focus7d.map { it.first },
                        values = focus7d.map { it.second.toFloat() },
                        lineColor = palette.violet,
                        isDark = palette.isDark,
                        valueFormatter = { "${it.toInt()}m" }
                    )
                    views.setImageViewBitmap(R.id.img_analytics_chart, bmp)
                }
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private data class HealthDayPoint(
        val label: String,
        val dateTitle: String,
        val water: Int,
        val sleep: Double,
        val exercise: Int
    )

    private fun drawHealthTrendBitmap(
        days: List<HealthDayPoint>,
        inspectedIdx: Int,
        palette: WidgetThemePalette
    ): Bitmap {
        val width = 680
        val height = 250
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if (days.isEmpty()) return bitmap

        val topY = 40f
        val bottomY = height - 46f
        val chartH = bottomY - topY
        val startX = 48f
        val endX = width - 48f
        val stepX = (endX - startX) / (days.size - 1).coerceAtLeast(1)

        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.divider
            strokeWidth = 2f
        }
        for (i in 0..2) {
            val y = topY + i * (chartH / 2f)
            canvas.drawLine(24f, y, width - 24f, y, gridPaint)
        }

        fun drawSeries(values: List<Float>, maxRef: Float, color: Int) {
            val pts = values.mapIndexed { i, v ->
                val x = startX + i * stepX
                val y = bottomY - (v / maxRef).coerceIn(0f, 1f) * (chartH - 12f)
                PointF(x, y)
            }
            if (pts.size >= 2) {
                val p = Path().apply { moveTo(pts[0].x, pts[0].y) }
                for (i in 1 until pts.size) {
                    val midX = (pts[i - 1].x + pts[i].x) / 2f
                    p.cubicTo(midX, pts[i - 1].y, midX, pts[i].y, pts[i].x, pts[i].y)
                }
                val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = color
                    style = Paint.Style.STROKE
                    strokeWidth = 5f
                    strokeCap = Paint.Cap.ROUND
                }
                canvas.drawPath(p, lp)
            }
            val dp = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL }
            pts.forEachIndexed { i, pt ->
                canvas.drawCircle(pt.x, pt.y, if (i == inspectedIdx) 8.5f else 5f, dp)
            }
        }

        drawSeries(days.map { it.water.toFloat() }, 10f, palette.sky)
        drawSeries(days.map { it.sleep.toFloat() }, 10f, palette.amber)
        drawSeries(days.map { it.exercise.toFloat() }, 60f, palette.emerald)

        // Vertical scrubber line
        val sx = startX + inspectedIdx * stepX
        val scrubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accent
            strokeWidth = 2.5f
            pathEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f)
        }
        canvas.drawLine(sx, topY - 4f, sx, bottomY + 4f, scrubPaint)

        // Legend pills top-left
        val legendPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        legendPaint.color = palette.sky
        canvas.drawText("Water", 34f, 24f, legendPaint)
        legendPaint.color = palette.amber
        canvas.drawText("Sleep", 124f, 24f, legendPaint)
        legendPaint.color = palette.emerald
        canvas.drawText("Move", 214f, 24f, legendPaint)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 22f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        days.forEachIndexed { i, d ->
            labelPaint.color = if (i == inspectedIdx) palette.accent else palette.textSecondary
            canvas.drawText(d.label, startX + i * stepX, height - 12f, labelPaint)
        }
        return bitmap
    }
}
