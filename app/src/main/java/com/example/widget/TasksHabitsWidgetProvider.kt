package com.example.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import com.example.R
import com.example.data.TrackWiseDatabase
import com.example.utils.TrackWiseUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TasksHabitsWidgetProvider : AppWidgetProvider() {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    companion object {
        const val ACTION_SWITCH_MODE = "com.example.widget.ACTION_CHECKLIST_SWITCH_MODE"
        const val ACTION_TOGGLE_ITEM = "com.example.widget.ACTION_CHECKLIST_TOGGLE_ITEM"
        const val EXTRA_MODE = "extra_mode"
        const val EXTRA_ITEM_TYPE = "extra_item_type"
        const val EXTRA_ITEM_ID = "extra_item_id"
    }

    private data class ChecklistEntry(
        val id: String,
        val type: String, // "task" or "habit"
        val title: String,
        val meta: String,
        val completed: Boolean
    )

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        scope.launch {
            try {
                for (id in appWidgetIds) {
                    renderWidget(context, appWidgetManager, id)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        when (action) {
            ACTION_SWITCH_MODE -> {
                val appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                val mode = intent.getStringExtra(EXTRA_MODE) ?: "all"
                if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    val pendingResult = goAsync()
                    scope.launch {
                        try {
                            context.getSharedPreferences(TrackWiseWidgetKit.WIDGET_STATE_PREFS, Context.MODE_PRIVATE)
                                .edit().putString("checklist_mode_$appWidgetId", mode).apply()
                            renderWidget(context, AppWidgetManager.getInstance(context), appWidgetId)
                        } finally {
                            pendingResult.finish()
                        }
                    }
                }
            }
            ACTION_TOGGLE_ITEM -> {
                val itemType = intent.getStringExtra(EXTRA_ITEM_TYPE) ?: return
                val itemId = intent.getStringExtra(EXTRA_ITEM_ID) ?: return
                val pendingResult = goAsync()
                scope.launch {
                    try {
                        if (itemType == "task") {
                            TrackWiseWidgetKit.toggleTaskCompleted(context, itemId)
                        } else if (itemType == "habit") {
                            TrackWiseWidgetKit.toggleHabitCompletedToday(context, itemId)
                        }
                        TrackWiseWidgetUpdater.refreshAllWidgets(context)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            AppWidgetManager.ACTION_APPWIDGET_UPDATE -> {
                val pendingResult = goAsync()
                scope.launch {
                    try {
                        val manager = AppWidgetManager.getInstance(context)
                        val ids = intent.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS)
                            ?: manager.getAppWidgetIds(ComponentName(context, TasksHabitsWidgetProvider::class.java))
                        for (id in ids) {
                            renderWidget(context, manager, id)
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    private suspend fun renderWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
        try {
            val dao = TrackWiseDatabase.getDatabase(context).trackWiseDao()
            val userId = TrackWiseWidgetKit.resolveActiveUserId(context, dao)
            val palette = TrackWiseWidgetKit.resolveTheme(context)
            val today = TrackWiseUtils.getTodayString()
            val prefs = context.getSharedPreferences(TrackWiseWidgetKit.WIDGET_STATE_PREFS, Context.MODE_PRIVATE)
            val mode = prefs.getString("checklist_mode_$appWidgetId", "all") ?: "all"

            val views = RemoteViews(context.packageName, R.layout.widget_tasks_habits_layout)
            views.setInt(R.id.widget_checklist_root, "setBackgroundResource", palette.cardBgRes)
            views.setTextColor(R.id.txt_checklist_title, palette.textPrimary)
            views.setTextColor(R.id.txt_checklist_subtitle, palette.textSecondary)
            views.setInt(R.id.txt_checklist_counter, "setBackgroundResource", palette.pillBgRes)
            views.setTextColor(R.id.txt_checklist_counter, palette.accent)

            TrackWiseWidgetKit.applySafeTextSizes(
                context, views,
                R.id.txt_checklist_title to 14f,
                R.id.txt_checklist_subtitle to 10f,
                R.id.txt_checklist_counter to 11f,
                R.id.tab_checklist_all to 10f,
                R.id.tab_checklist_tasks to 10f,
                R.id.tab_checklist_habits to 10f,
                R.id.txt_checklist_empty to 12f,
                R.id.txt_check_title_0 to 11f,
                R.id.txt_check_meta_0 to 9f,
                R.id.txt_check_title_1 to 11f,
                R.id.txt_check_meta_1 to 9f,
                R.id.txt_check_title_2 to 11f,
                R.id.txt_check_meta_2 to 9f,
                R.id.txt_check_title_3 to 11f,
                R.id.txt_check_meta_3 to 9f,
                R.id.btn_checklist_add_task to 11f,
                R.id.btn_checklist_add_habit to 11f
            )
            views.setImageViewBitmap(
                R.id.img_checklist_badge,
                TrackWiseWidgetGraphics.drawHeaderBadge("checklist", palette.accentSoftBg, palette.accent)
            )

            // Mode switcher pills
            val tabs = listOf(
                "all" to R.id.tab_checklist_all,
                "tasks" to R.id.tab_checklist_tasks,
                "habits" to R.id.tab_checklist_habits
            )
            tabs.forEachIndexed { idx, (key, viewId) ->
                val selected = key == mode
                views.setInt(viewId, "setBackgroundResource", if (selected) palette.accentPillRes else palette.pillBgRes)
                views.setTextColor(viewId, if (selected) Color.WHITE else palette.textSecondary)
                views.setOnClickPendingIntent(
                    viewId,
                    TrackWiseWidgetKit.createBroadcastPendingIntent(
                        context,
                        TasksHabitsWidgetProvider::class.java,
                        ACTION_SWITCH_MODE,
                        4100 + appWidgetId * 10 + idx
                    ) {
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                        putExtra(EXTRA_MODE, key)
                    }
                )
            }

            // Build items
            val taskItems = dao.getTasksForUser(userId)
                .filter { !it.completed || it.deadline == today || (it.completedAt?.startsWith(today) == true) }
                .sortedWith(compareBy<com.example.data.TaskEntity> { it.completed }.thenBy { it.deadline.ifBlank { "9999-12-31" } })
                .map { t ->
                    val meta = when {
                        t.completed -> "DONE"
                        t.deadline == today -> t.dueTime?.takeIf { it.isNotBlank() } ?: "TODAY"
                        t.priority.equals("high", ignoreCase = true) -> "HIGH"
                        else -> "TASK"
                    }
                    ChecklistEntry(t.id, "task", t.title, meta, t.completed)
                }

            val habitItems = dao.getHabitsForUser(userId)
                .filter { TrackWiseUtils.shouldShowHabitOnDate(it, today) }
                .sortedBy { it.daysCompletedJson.contains(today) }
                .map { h ->
                    val done = h.daysCompletedJson.contains(today)
                    val meta = if (h.streak > 0) "${h.streak}d" else "HABIT"
                    ChecklistEntry(h.id, "habit", h.name, meta, done)
                }

            val combined = when (mode) {
                "tasks" -> taskItems
                "habits" -> habitItems
                else -> (taskItems.filter { !it.completed }.take(2) + habitItems.filter { !it.completed }.take(2) +
                    taskItems.filter { it.completed } + habitItems.filter { it.completed }).distinctBy { "${it.type}_${it.id}" }
            }

            val doneCount = combined.count { it.completed }
            views.setTextViewText(R.id.txt_checklist_counter, "$doneCount/${combined.size}")

            val rowIds = listOf(R.id.row_check_0, R.id.row_check_1, R.id.row_check_2, R.id.row_check_3)
            val imgIds = listOf(R.id.img_check_0, R.id.img_check_1, R.id.img_check_2, R.id.img_check_3)
            val titleIds = listOf(R.id.txt_check_title_0, R.id.txt_check_title_1, R.id.txt_check_title_2, R.id.txt_check_title_3)
            val metaIds = listOf(R.id.txt_check_meta_0, R.id.txt_check_meta_1, R.id.txt_check_meta_2, R.id.txt_check_meta_3)

            if (combined.isEmpty()) {
                views.setViewVisibility(R.id.txt_checklist_empty, View.VISIBLE)
                views.setInt(R.id.txt_checklist_empty, "setBackgroundResource", palette.tileBgRes)
                views.setTextColor(R.id.txt_checklist_empty, palette.textSecondary)
                rowIds.forEach { views.setViewVisibility(it, View.GONE) }
            } else {
                views.setViewVisibility(R.id.txt_checklist_empty, View.GONE)
                val visible = combined.take(4)
                for (i in 0 until 4) {
                    if (i < visible.size) {
                        val entry = visible[i]
                        views.setViewVisibility(rowIds[i], View.VISIBLE)
                        views.setInt(rowIds[i], "setBackgroundResource", palette.tileBgRes)
                        val checkColor = if (entry.type == "habit") palette.emerald else palette.accent
                        views.setImageViewBitmap(
                            imgIds[i],
                            TrackWiseWidgetGraphics.drawCheckbox(
                                checked = entry.completed,
                                accentColor = checkColor,
                                borderColor = palette.textMuted
                            )
                        )
                        views.setTextViewText(titleIds[i], entry.title)
                        views.setTextColor(titleIds[i], if (entry.completed) palette.textMuted else palette.textPrimary)
                        views.setTextViewText(metaIds[i], entry.meta)
                        views.setTextColor(
                            metaIds[i],
                            when {
                                entry.completed -> palette.emerald
                                entry.meta == "HIGH" -> palette.rose
                                entry.type == "habit" -> palette.emerald
                                else -> palette.accent
                            }
                        )
                        views.setOnClickPendingIntent(
                            rowIds[i],
                            TrackWiseWidgetKit.createBroadcastPendingIntent(
                                context,
                                TasksHabitsWidgetProvider::class.java,
                                ACTION_TOGGLE_ITEM,
                                4200 + appWidgetId * 10 + i
                            ) {
                                putExtra(EXTRA_ITEM_TYPE, entry.type)
                                putExtra(EXTRA_ITEM_ID, entry.id)
                            }
                        )
                    } else {
                        views.setViewVisibility(rowIds[i], View.GONE)
                    }
                }
            }

            // Bottom quick-add buttons
            views.setInt(R.id.btn_checklist_add_task, "setBackgroundResource", palette.accentPillRes)
            views.setTextColor(R.id.btn_checklist_add_task, Color.WHITE)
            views.setInt(R.id.btn_checklist_add_habit, "setBackgroundResource", palette.pillBgRes)
            views.setTextColor(R.id.btn_checklist_add_habit, palette.textPrimary)

            views.setOnClickPendingIntent(
                R.id.widget_checklist_root,
                TrackWiseWidgetKit.createDeepLinkPendingIntent(context, 4301, if (mode == "habits") "habits" else "tasks")
            )
            views.setOnClickPendingIntent(
                R.id.btn_checklist_add_task,
                TrackWiseWidgetKit.createDeepLinkPendingIntent(context, 4302, "tasks", quickAction = TrackWiseWidgetKit.QUICK_ADD_TASK)
            )
            views.setOnClickPendingIntent(
                R.id.btn_checklist_add_habit,
                TrackWiseWidgetKit.createDeepLinkPendingIntent(context, 4303, "habits", quickAction = TrackWiseWidgetKit.QUICK_ADD_HABIT)
            )

            appWidgetManager.updateAppWidget(appWidgetId, views)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
