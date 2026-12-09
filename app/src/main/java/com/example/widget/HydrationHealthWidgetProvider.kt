package com.example.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import com.example.R
import com.example.data.TrackWiseDatabase
import com.example.receiver.ReminderReceiver
import com.example.utils.TrackWiseUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Locale

class HydrationHealthWidgetProvider : AppWidgetProvider() {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    companion object {
        const val ACTION_WATER_DELTA = "com.example.widget.ACTION_HYDRATION_WATER_DELTA"
        const val ACTION_TAKE_MED = "com.example.widget.ACTION_HYDRATION_TAKE_MED"
        const val EXTRA_DELTA = "extra_delta"
        const val EXTRA_MED_ID = "extra_med_id"
    }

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
            ACTION_WATER_DELTA -> {
                val delta = intent.getIntExtra(EXTRA_DELTA, 1)
                val pendingResult = goAsync()
                scope.launch {
                    try {
                        TrackWiseWidgetKit.adjustWaterToday(context, delta)
                        TrackWiseWidgetUpdater.refreshAllWidgets(context)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            ACTION_TAKE_MED -> {
                val medId = intent.getStringExtra(EXTRA_MED_ID) ?: return
                val pendingResult = goAsync()
                scope.launch {
                    try {
                        TrackWiseWidgetKit.markMedicineTakenToday(context, medId)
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
                            ?: manager.getAppWidgetIds(ComponentName(context, HydrationHealthWidgetProvider::class.java))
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

            val views = RemoteViews(context.packageName, R.layout.widget_hydration_health_layout)
            views.setInt(R.id.widget_hydration_root, "setBackgroundResource", palette.cardBgRes)
            views.setInt(R.id.tile_water_quick, "setBackgroundResource", palette.tileBgRes)
            views.setInt(R.id.tile_medicine_quick, "setBackgroundResource", palette.tileBgRes)
            views.setTextColor(R.id.txt_hydration_header, palette.textPrimary)
            views.setTextColor(R.id.txt_health_vitals_pill, palette.textSecondary)
            views.setTextColor(R.id.txt_med_label, palette.textMuted)
            views.setTextColor(R.id.txt_med_name, palette.textPrimary)
            views.setTextColor(R.id.txt_med_details, palette.textSecondary)

            TrackWiseWidgetKit.applySafeTextSizes(
                context, views,
                R.id.txt_hydration_header to 13f,
                R.id.txt_health_vitals_pill to 10f,
                R.id.btn_water_minus to 14f,
                R.id.btn_water_plus to 11f,
                R.id.txt_med_label to 9f,
                R.id.txt_med_name to 12f,
                R.id.txt_med_details to 10f,
                R.id.btn_med_take to 11f
            )

            views.setImageViewBitmap(
                R.id.img_hydration_badge,
                TrackWiseWidgetGraphics.drawHeaderBadge("hydration", TrackWiseWidgetKit.adjustAlpha(palette.sky, 0.2f), palette.sky)
            )

            // Water data
            val waterLog = dao.getWaterLogForDate(userId, today)
            val glasses = waterLog?.glasses ?: 0
            val goal = waterLog?.goal?.coerceAtLeast(1) ?: (dao.getUserById(userId)?.waterGoalGlasses?.coerceAtLeast(1) ?: 8)
            views.setImageViewBitmap(
                R.id.img_water_ring,
                TrackWiseWidgetGraphics.drawProgressRing(
                    progress = glasses.toFloat() / goal.toFloat(),
                    centerText = "$glasses/$goal",
                    subText = "glasses",
                    ringColor = palette.sky,
                    trackColor = palette.ringTrack,
                    textColor = palette.textPrimary,
                    subTextColor = palette.textSecondary,
                    sizePx = 180,
                    strokePx = 16f
                )
            )

            views.setInt(R.id.btn_water_minus, "setBackgroundResource", palette.pillBgRes)
            views.setTextColor(R.id.btn_water_minus, palette.textPrimary)
            views.setOnClickPendingIntent(
                R.id.btn_water_minus,
                TrackWiseWidgetKit.createBroadcastPendingIntent(
                    context,
                    HydrationHealthWidgetProvider::class.java,
                    ACTION_WATER_DELTA,
                    5100 + appWidgetId * 4 + 1
                ) { putExtra(EXTRA_DELTA, -1) }
            )
            views.setOnClickPendingIntent(
                R.id.btn_water_plus,
                TrackWiseWidgetKit.createBroadcastPendingIntent(
                    context,
                    HydrationHealthWidgetProvider::class.java,
                    ACTION_WATER_DELTA,
                    5100 + appWidgetId * 4 + 2
                ) { putExtra(EXTRA_DELTA, 1) }
            )

            // Sleep & Exercise quick caption
            val sleepHrs = dao.getSleepLogsForUser(userId).filter { it.date == today }.sumOf { it.hoursSlept }
            val moveMins = dao.getExerciseLogsForUser(userId).filter { it.date == today }.sumOf { it.durationMinutes }
            views.setTextViewText(
                R.id.txt_health_vitals_pill,
                "Sleep ${String.format(Locale.US, "%.1f", sleepHrs)}h • Move ${moveMins}m"
            )

            // Next Medicine Dose
            val allMeds = dao.getTabletRemindersForUserFlow(userId).first()
            val pendingMeds = allMeds
                .filter { !it.completedDatesJson.contains(today) }
                .sortedBy { ReminderReceiver.parseTo24HourTime(it.timeOfDay) ?: "23:59" }

            val nextMed = pendingMeds.firstOrNull()
            if (nextMed != null) {
                views.setTextViewText(R.id.txt_med_label, "NEXT DOSE (${pendingMeds.size} LEFT)")
                views.setTextViewText(R.id.txt_med_name, nextMed.tabletName)
                views.setTextViewText(R.id.txt_med_details, "${nextMed.dosage} • ${nextMed.timeOfDay}")
                views.setInt(R.id.btn_med_take, "setBackgroundResource", R.drawable.widget_accent_forest)
                views.setTextViewText(R.id.btn_med_take, "Mark Taken")
                views.setTextColor(R.id.btn_med_take, Color.WHITE)
                views.setOnClickPendingIntent(
                    R.id.btn_med_take,
                    TrackWiseWidgetKit.createBroadcastPendingIntent(
                        context,
                        HydrationHealthWidgetProvider::class.java,
                        ACTION_TAKE_MED,
                        5200 + appWidgetId * 4 + 3
                    ) { putExtra(EXTRA_MED_ID, nextMed.id) }
                )
            } else {
                views.setTextViewText(R.id.txt_med_label, "MEDICINES")
                views.setTextViewText(
                    R.id.txt_med_name,
                    if (allMeds.isEmpty()) "No meds added" else "All doses taken"
                )
                views.setTextViewText(
                    R.id.txt_med_details,
                    if (allMeds.isEmpty()) "Tap to add reminders" else "${allMeds.size}/${allMeds.size} completed today"
                )
                views.setInt(R.id.btn_med_take, "setBackgroundResource", palette.pillBgRes)
                views.setTextViewText(R.id.btn_med_take, "Open Health")
                views.setTextColor(R.id.btn_med_take, palette.textPrimary)
                views.setOnClickPendingIntent(
                    R.id.btn_med_take,
                    TrackWiseWidgetKit.createDeepLinkPendingIntent(context, 5250, "health")
                )
            }

            views.setOnClickPendingIntent(
                R.id.widget_hydration_root,
                TrackWiseWidgetKit.createDeepLinkPendingIntent(context, 5301, "health")
            )
            views.setOnClickPendingIntent(
                R.id.tile_medicine_quick,
                TrackWiseWidgetKit.createDeepLinkPendingIntent(context, 5302, "health")
            )

            appWidgetManager.updateAppWidget(appWidgetId, views)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
