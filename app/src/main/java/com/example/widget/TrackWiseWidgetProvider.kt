package com.example.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.widget.RemoteViews
import com.example.R
import com.example.data.TrackWiseDatabase
import com.example.receiver.ReminderReceiver
import com.example.utils.TrackWiseUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TrackWiseWidgetProvider : AppWidgetProvider() {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    companion object {
        const val ACTION_OVERVIEW_REFRESH = "com.example.widget.ACTION_OVERVIEW_REFRESH"
        const val ACTION_OVERVIEW_ADD_WATER = "com.example.widget.ACTION_OVERVIEW_ADD_WATER"
        const val ACTION_WIDGET_AUTOREFRESH = "com.example.widget.ACTION_WIDGET_AUTOREFRESH"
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
            ACTION_OVERVIEW_ADD_WATER -> {
                val pendingResult = try { goAsync() } catch (_: Throwable) { null }
                scope.launch {
                    try {
                        TrackWiseWidgetKit.adjustWaterToday(context, 1)
                        TrackWiseWidgetUpdater.refreshAllWidgets(context)
                    } catch (t: Throwable) {
                        t.printStackTrace()
                    } finally {
                        try { pendingResult?.finish() } catch (_: Throwable) {}
                    }
                }
            }
            ACTION_OVERVIEW_REFRESH,
            ACTION_WIDGET_AUTOREFRESH -> {
                val pendingResult = try { goAsync() } catch (_: Throwable) { null }
                scope.launch {
                    try {
                        val manager = AppWidgetManager.getInstance(context)
                        val ids = intent.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS)
                            ?: manager.getAppWidgetIds(ComponentName(context, TrackWiseWidgetProvider::class.java))
                        for (id in ids) {
                            renderWidget(context, manager, id)
                        }
                        if (action == ACTION_WIDGET_AUTOREFRESH) {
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
            TrackWiseWidgetProvider::class.java,
            ACTION_WIDGET_AUTOREFRESH,
            202608
        )
        val triggerTime = System.currentTimeMillis() + 900_000L
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC, triggerTime, pendingIntent)
            } else {
                alarmManager.set(AlarmManager.RTC, triggerTime, pendingIntent)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun cancelNextUpdate(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = TrackWiseWidgetKit.createBroadcastPendingIntent(
            context,
            TrackWiseWidgetProvider::class.java,
            ACTION_WIDGET_AUTOREFRESH,
            202608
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
            val todayStr = TrackWiseUtils.getTodayString()
            val now = Date()
            val currentMonthStr = SimpleDateFormat("yyyy-MM", Locale.US).format(now)

            val views = RemoteViews(context.packageName, R.layout.trackwise_widget_layout)

            // Apply theme-synced rounded card & tiles
            views.setInt(R.id.widget_root, "setBackgroundResource", palette.cardBgRes)
            views.setInt(R.id.tile_overview_tasks, "setBackgroundResource", palette.tileBgRes)
            views.setInt(R.id.tile_overview_habits, "setBackgroundResource", palette.tileBgRes)
            views.setInt(R.id.tile_overview_water, "setBackgroundResource", palette.tileBgRes)
            views.setInt(R.id.tile_overview_feed, "setBackgroundResource", palette.tileBgRes)
            views.setInt(R.id.widget_divider, "setBackgroundColor", palette.divider)

            views.setTextColor(R.id.widget_app_title, palette.textPrimary)
            views.setTextColor(R.id.widget_header_time_date, palette.textSecondary)
            views.setTextColor(R.id.lbl_ring_tasks, palette.textSecondary)
            views.setTextColor(R.id.lbl_ring_habits, palette.textSecondary)
            views.setTextColor(R.id.lbl_ring_water, palette.sky)
            views.setTextColor(R.id.txt_overview_priority_title, palette.textPrimary)
            views.setTextColor(R.id.txt_overview_priority_meta, palette.textSecondary)
            views.setTextColor(R.id.txt_overview_occasion_title, palette.textPrimary)
            views.setTextColor(R.id.widget_header_urdu_allah, palette.textSecondary)

            TrackWiseWidgetKit.applySafeTextSizes(
                context, views,
                R.id.widget_app_title to 14f,
                R.id.widget_header_time_date to 10f,
                R.id.widget_finance_balance to 11f,
                R.id.lbl_ring_tasks to 10f,
                R.id.lbl_ring_habits to 10f,
                R.id.lbl_ring_water to 10f,
                R.id.txt_overview_priority_tag to 9f,
                R.id.txt_overview_priority_title to 11f,
                R.id.txt_overview_priority_meta to 10f,
                R.id.txt_overview_occasion_badge to 9f,
                R.id.txt_overview_occasion_title to 11f,
                R.id.widget_header_urdu_allah to 10f,
                R.id.btn_quick_add_task to 11f,
                R.id.btn_quick_add_expense to 11f,
                R.id.btn_quick_add_habit to 11f,
                R.id.btn_quick_add_note to 11f
            )

            // Header badge & refresh icon
            views.setImageViewBitmap(
                R.id.img_overview_badge,
                TrackWiseWidgetGraphics.drawHeaderBadge("overview", palette.accentSoftBg, palette.accent)
            )
            views.setImageViewBitmap(
                R.id.img_overview_refresh,
                TrackWiseWidgetGraphics.drawHeaderBadge("refresh", palette.accentSoftBg, palette.textSecondary, 60)
            )

            // Header date & Hijri info
            val displayDate = SimpleDateFormat("EEE, MMM d", Locale.US).format(now)
            val hijriInfo = TrackWiseUtils.getHijriInfo(todayStr)
            views.setTextViewText(
                R.id.widget_header_time_date,
                "$displayDate • ${hijriInfo.day} ${hijriInfo.monthNameUr}"
            )
            val allahName = TrackWiseUtils.getAllahNameForDate(todayStr)
            val timeStr = SimpleDateFormat("hh:mm a", Locale.US).format(now)
            views.setTextViewText(
                R.id.widget_header_urdu_allah,
                "${allahName.transliteration} (${allahName.arabic}) • Synced $timeStr"
            )

            // Net Balance Pill
            val financeLogs = dao.getFinanceLogsForUser(userId).filter { it.date.startsWith(currentMonthStr) }
            val income = financeLogs.filter { it.type == "income" }.sumOf { it.amount }
            val expense = financeLogs.filter { it.type == "expense" }.sumOf { it.amount }
            val savings = financeLogs.filter { it.type == "savings" }.sumOf { it.amount }
            val netBalance = income - (expense + savings)
            views.setInt(R.id.widget_finance_balance, "setBackgroundResource", palette.pillBgRes)
            views.setTextViewText(
                R.id.widget_finance_balance,
                TrackWiseWidgetKit.formatCurrencyCompact(netBalance)
            )
            views.setTextColor(
                R.id.widget_finance_balance,
                if (netBalance >= 0) palette.emerald else palette.rose
            )

            // Tasks KPI Ring
            val allTasks = dao.getTasksForUser(userId)
            val activeMonthOrTodayTasks = allTasks.filter {
                it.deadline == todayStr || it.deadline.startsWith(currentMonthStr) || !it.completed
            }
            val doneTasks = activeMonthOrTodayTasks.count { it.completed }
            val totalTasks = activeMonthOrTodayTasks.size
            val taskProg = if (totalTasks > 0) doneTasks.toFloat() / totalTasks else 0f
            views.setImageViewBitmap(
                R.id.img_ring_tasks,
                TrackWiseWidgetGraphics.drawProgressRing(
                    progress = taskProg,
                    centerText = "$doneTasks/$totalTasks",
                    ringColor = palette.accent,
                    trackColor = palette.ringTrack,
                    textColor = palette.textPrimary,
                    subTextColor = palette.textSecondary,
                    sizePx = 156,
                    strokePx = 15f
                )
            )

            // Habits KPI Ring
            val todayHabits = dao.getHabitsForUser(userId).filter { TrackWiseUtils.shouldShowHabitOnDate(it, todayStr) }
            val doneHabits = todayHabits.count { it.daysCompletedJson.contains(todayStr) }
            val totalHabits = todayHabits.size
            val habitProg = if (totalHabits > 0) doneHabits.toFloat() / totalHabits else 0f
            views.setImageViewBitmap(
                R.id.img_ring_habits,
                TrackWiseWidgetGraphics.drawProgressRing(
                    progress = habitProg,
                    centerText = "$doneHabits/$totalHabits",
                    ringColor = palette.emerald,
                    trackColor = palette.ringTrack,
                    textColor = palette.textPrimary,
                    subTextColor = palette.textSecondary,
                    sizePx = 156,
                    strokePx = 15f
                )
            )

            // Water KPI Ring (One-tap +1 Glass)
            val waterLog = dao.getWaterLogForDate(userId, todayStr)
            val glasses = waterLog?.glasses ?: 0
            val goal = waterLog?.goal?.coerceAtLeast(1) ?: (dao.getUserById(userId)?.waterGoalGlasses?.coerceAtLeast(1) ?: 8)
            views.setImageViewBitmap(
                R.id.img_ring_water,
                TrackWiseWidgetGraphics.drawProgressRing(
                    progress = glasses.toFloat() / goal.toFloat(),
                    centerText = "$glasses/$goal",
                    ringColor = palette.sky,
                    trackColor = palette.ringTrack,
                    textColor = palette.textPrimary,
                    subTextColor = palette.textSecondary,
                    sizePx = 156,
                    strokePx = 15f
                )
            )

            // Priority Item (next pending task or pending habit)
            val nextPendingTask = allTasks
                .filter { !it.completed }
                .sortedWith(
                    compareBy<com.example.data.TaskEntity> { it.deadline.ifBlank { "9999-12-31" } }
                        .thenBy { ReminderReceiver.parseTo24HourTime(it.dueTime ?: it.reminderTime) ?: "23:59" }
                )
                .firstOrNull()
            val nextPendingHabit = todayHabits.firstOrNull { !it.daysCompletedJson.contains(todayStr) }

            views.setInt(R.id.txt_overview_priority_tag, "setBackgroundResource", palette.accentPillRes)
            if (nextPendingTask != null) {
                val days = if (nextPendingTask.deadline.isNotBlank()) {
                    TrackWiseUtils.getDaysBetweenDates(todayStr, nextPendingTask.deadline)
                } else 99
                val meta = when {
                    days < 0 -> "${-days}d overdue"
                    days == 0 -> nextPendingTask.dueTime?.takeIf { it.isNotBlank() } ?: "Today"
                    days == 1 -> "Tomorrow"
                    days < 30 -> "In ${days}d"
                    else -> nextPendingTask.priority.replaceFirstChar { it.uppercase() }
                }
                views.setTextViewText(R.id.txt_overview_priority_tag, "TASK")
                views.setTextViewText(R.id.txt_overview_priority_title, nextPendingTask.title)
                views.setTextViewText(R.id.txt_overview_priority_meta, meta)
                views.setTextColor(R.id.txt_overview_priority_meta, if (days <= 0) palette.rose else palette.textSecondary)
            } else if (nextPendingHabit != null) {
                views.setTextViewText(R.id.txt_overview_priority_tag, "HABIT")
                views.setTextViewText(R.id.txt_overview_priority_title, nextPendingHabit.name)
                views.setTextViewText(R.id.txt_overview_priority_meta, nextPendingHabit.reminderTime ?: "Today")
            } else {
                views.setTextViewText(R.id.txt_overview_priority_tag, "DONE")
                views.setTextViewText(R.id.txt_overview_priority_title, "All daily priorities completed")
                views.setTextViewText(R.id.txt_overview_priority_meta, "Great work")
            }

            // Next Occasion
            val birthdays = dao.getBirthdaysForUser(userId).ifEmpty { dao.getAllBirthdays() }
            val nextOccasion = birthdays
                .map { it to TrackWiseUtils.getDaysUntil(it) }
                .filter { it.second in 0..365 }
                .minByOrNull { it.second }
            if (nextOccasion != null) {
                val (bday, days) = nextOccasion
                val badge = when (days) {
                    0 -> "TODAY"
                    1 -> "1D"
                    else -> "${days}D"
                }
                views.setTextViewText(R.id.txt_overview_occasion_badge, badge)
                views.setTextViewText(R.id.txt_overview_occasion_title, "${bday.name} • ${bday.category}")
            } else {
                views.setTextViewText(R.id.txt_overview_occasion_badge, "EVENT")
                views.setTextViewText(R.id.txt_overview_occasion_title, "No upcoming occasions yet")
            }

            // Quick-Add Bar Styling
            views.setInt(R.id.btn_quick_add_task, "setBackgroundResource", palette.accentPillRes)
            views.setTextColor(R.id.btn_quick_add_task, Color.WHITE)
            listOf(R.id.btn_quick_add_expense, R.id.btn_quick_add_habit, R.id.btn_quick_add_note).forEach { id ->
                views.setInt(id, "setBackgroundResource", palette.pillBgRes)
                views.setTextColor(id, palette.textPrimary)
            }

            // Click Intents
            views.setOnClickPendingIntent(
                R.id.widget_root,
                TrackWiseWidgetKit.createDeepLinkPendingIntent(context, 1001, "dashboard")
            )
            views.setOnClickPendingIntent(
                R.id.widget_finance_balance,
                TrackWiseWidgetKit.createDeepLinkPendingIntent(context, 1002, "finance")
            )
            views.setOnClickPendingIntent(
                R.id.tile_overview_tasks,
                TrackWiseWidgetKit.createDeepLinkPendingIntent(context, 1003, "tasks")
            )
            views.setOnClickPendingIntent(
                R.id.tile_overview_habits,
                TrackWiseWidgetKit.createDeepLinkPendingIntent(context, 1004, "habits")
            )
            views.setOnClickPendingIntent(
                R.id.tile_overview_water,
                TrackWiseWidgetKit.createBroadcastPendingIntent(
                    context,
                    TrackWiseWidgetProvider::class.java,
                    ACTION_OVERVIEW_ADD_WATER,
                    1005 + appWidgetId
                )
            )
            views.setOnClickPendingIntent(
                R.id.row_overview_priority,
                TrackWiseWidgetKit.createDeepLinkPendingIntent(context, 1006, if (nextPendingTask != null) "tasks" else "habits")
            )
            views.setOnClickPendingIntent(
                R.id.row_overview_occasion,
                TrackWiseWidgetKit.createDeepLinkPendingIntent(context, 1007, "occasions")
            )
            views.setOnClickPendingIntent(
                R.id.widget_header_urdu_allah,
                TrackWiseWidgetKit.createDeepLinkPendingIntent(context, 1008, "hijri_calendar")
            )
            views.setOnClickPendingIntent(
                R.id.img_overview_refresh,
                TrackWiseWidgetKit.createBroadcastPendingIntent(
                    context,
                    TrackWiseWidgetProvider::class.java,
                    ACTION_OVERVIEW_REFRESH,
                    1009 + appWidgetId
                )
            )

            // Quick-Add direct form deep links
            views.setOnClickPendingIntent(
                R.id.btn_quick_add_task,
                TrackWiseWidgetKit.createDeepLinkPendingIntent(
                    context, 1010, "tasks", quickAction = TrackWiseWidgetKit.QUICK_ADD_TASK
                )
            )
            views.setOnClickPendingIntent(
                R.id.btn_quick_add_expense,
                TrackWiseWidgetKit.createDeepLinkPendingIntent(
                    context, 1011, "finance", quickAction = TrackWiseWidgetKit.QUICK_ADD_EXPENSE
                )
            )
            views.setOnClickPendingIntent(
                R.id.btn_quick_add_habit,
                TrackWiseWidgetKit.createDeepLinkPendingIntent(
                    context, 1012, "habits", quickAction = TrackWiseWidgetKit.QUICK_ADD_HABIT
                )
            )
            views.setOnClickPendingIntent(
                R.id.btn_quick_add_note,
                TrackWiseWidgetKit.createDeepLinkPendingIntent(
                    context, 1013, "notes", quickAction = TrackWiseWidgetKit.QUICK_ADD_NOTE
                )
            )

            appWidgetManager.updateAppWidget(appWidgetId, views)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
