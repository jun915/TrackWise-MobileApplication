package com.example.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import com.example.R
import com.example.data.TasbihZikarStore
import com.example.data.TrackWiseDatabase
import com.example.utils.TrackWiseUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TasbihFocusWidgetProvider : AppWidgetProvider() {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    companion object {
        const val ACTION_TASBIH_TAP = "com.example.widget.ACTION_TASBIH_TAP"
        const val ACTION_TASBIH_PREV = "com.example.widget.ACTION_TASBIH_PREV"
        const val ACTION_TASBIH_NEXT = "com.example.widget.ACTION_TASBIH_NEXT"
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
            ACTION_TASBIH_TAP -> {
                val pendingResult = goAsync()
                scope.launch {
                    try {
                        TrackWiseWidgetKit.incrementActiveTasbih(context)
                        TrackWiseWidgetUpdater.refreshAllWidgets(context)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            ACTION_TASBIH_PREV -> {
                val pendingResult = goAsync()
                scope.launch {
                    try {
                        TrackWiseWidgetKit.cycleSelectedTasbih(context, -1)
                        TrackWiseWidgetUpdater.refreshAllWidgets(context)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            ACTION_TASBIH_NEXT -> {
                val pendingResult = goAsync()
                scope.launch {
                    try {
                        TrackWiseWidgetKit.cycleSelectedTasbih(context, 1)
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
                            ?: manager.getAppWidgetIds(ComponentName(context, TasbihFocusWidgetProvider::class.java))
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

            val views = RemoteViews(context.packageName, R.layout.widget_tasbih_focus_layout)
            views.setInt(R.id.widget_tasbih_root, "setBackgroundResource", palette.cardBgRes)
            views.setInt(R.id.tile_tasbih_counter, "setBackgroundResource", palette.tileBgRes)
            views.setInt(R.id.tile_focus_launcher, "setBackgroundResource", palette.tileBgRes)
            views.setTextColor(R.id.txt_tasbih_header, palette.textPrimary)
            views.setTextColor(R.id.txt_tasbih_today_total, palette.textSecondary)
            views.setTextColor(R.id.txt_zikar_name, palette.textPrimary)
            views.setTextColor(R.id.lbl_focus_section, palette.textMuted)
            views.setTextColor(R.id.txt_focus_minutes, palette.accent)
            views.setTextColor(R.id.txt_focus_sessions, palette.textSecondary)

            TrackWiseWidgetKit.applySafeTextSizes(
                context, views,
                R.id.txt_tasbih_header to 13f,
                R.id.txt_tasbih_today_total to 10f,
                R.id.btn_tasbih_prev to 11f,
                R.id.txt_zikar_name to 11f,
                R.id.btn_tasbih_next to 11f,
                R.id.btn_tasbih_tap to 11f,
                R.id.lbl_focus_section to 9f,
                R.id.txt_focus_minutes to 21f,
                R.id.txt_focus_sessions to 10f,
                R.id.btn_start_focus to 11f
            )

            views.setImageViewBitmap(
                R.id.img_tasbih_badge,
                TrackWiseWidgetGraphics.drawHeaderBadge("tasbih", palette.accentSoftBg, palette.accent)
            )

            // Active Tasbih item
            val zikars = TasbihZikarStore.loadZikars(context, today)
            val selectedId = TasbihZikarStore.loadSelectedZikarId(context)
            val active = zikars.find { it.id == selectedId } ?: zikars.firstOrNull()
            val count = active?.currentCount ?: 0
            val target = (active?.targetCount ?: 33).coerceAtLeast(1)
            val todayTaps = TrackWiseWidgetKit.readTodayTasbihTaps(context, userId)

            views.setTextViewText(R.id.txt_tasbih_today_total, "$todayTaps taps today")
            views.setTextViewText(R.id.txt_zikar_name, active?.displayTitle() ?: "SubhanAllah")
            views.setImageViewBitmap(
                R.id.img_tasbih_ring,
                TrackWiseWidgetGraphics.drawProgressRing(
                    progress = count.toFloat() / target.toFloat(),
                    centerText = "$count",
                    subText = "/$target",
                    ringColor = if (count >= target) palette.emerald else palette.accent,
                    trackColor = palette.ringTrack,
                    textColor = palette.textPrimary,
                    subTextColor = palette.textSecondary,
                    sizePx = 156,
                    strokePx = 15f
                )
            )

            views.setInt(R.id.btn_tasbih_prev, "setBackgroundResource", palette.pillBgRes)
            views.setTextColor(R.id.btn_tasbih_prev, palette.textPrimary)
            views.setInt(R.id.btn_tasbih_next, "setBackgroundResource", palette.pillBgRes)
            views.setTextColor(R.id.btn_tasbih_next, palette.textPrimary)
            views.setInt(R.id.btn_tasbih_tap, "setBackgroundResource", palette.accentPillRes)
            views.setTextColor(R.id.btn_tasbih_tap, Color.WHITE)

            // Focus stats
            val (focusMins, focusSessions) = TrackWiseWidgetKit.readTodayFocusStats(context, userId)
            val focusText = if (focusMins >= 60) "${focusMins / 60}h ${focusMins % 60}m" else "${focusMins}m"
            views.setTextViewText(R.id.txt_focus_minutes, focusText)
            views.setTextViewText(
                R.id.txt_focus_sessions,
                if (focusSessions == 1) "1 session today" else "$focusSessions sessions today"
            )
            views.setInt(R.id.btn_start_focus, "setBackgroundResource", palette.pillBgRes)
            views.setTextColor(R.id.btn_start_focus, palette.textPrimary)

            // Interactive broadcasts
            val tapPi = TrackWiseWidgetKit.createBroadcastPendingIntent(
                context, TasbihFocusWidgetProvider::class.java, ACTION_TASBIH_TAP, 8100 + appWidgetId * 4 + 1
            )
            views.setOnClickPendingIntent(R.id.btn_tasbih_tap, tapPi)
            views.setOnClickPendingIntent(R.id.img_tasbih_ring, tapPi)

            views.setOnClickPendingIntent(
                R.id.btn_tasbih_prev,
                TrackWiseWidgetKit.createBroadcastPendingIntent(
                    context, TasbihFocusWidgetProvider::class.java, ACTION_TASBIH_PREV, 8100 + appWidgetId * 4 + 2
                )
            )
            views.setOnClickPendingIntent(
                R.id.btn_tasbih_next,
                TrackWiseWidgetKit.createBroadcastPendingIntent(
                    context, TasbihFocusWidgetProvider::class.java, ACTION_TASBIH_NEXT, 8100 + appWidgetId * 4 + 3
                )
            )

            // Deep links
            views.setOnClickPendingIntent(
                R.id.txt_zikar_name,
                TrackWiseWidgetKit.createDeepLinkPendingIntent(
                    context,
                    8201,
                    "focus",
                    targetSubTab = 4,
                    targetUtilityTab = 2,
                    quickAction = TrackWiseWidgetKit.QUICK_OPEN_TASBIH,
                    zikarId = active?.id
                )
            )
            val focusIntent = TrackWiseWidgetKit.createDeepLinkPendingIntent(
                context,
                8202,
                "focus",
                targetSubTab = 4,
                targetUtilityTab = 0,
                quickAction = TrackWiseWidgetKit.QUICK_OPEN_FOCUS
            )
            views.setOnClickPendingIntent(R.id.tile_focus_launcher, focusIntent)
            views.setOnClickPendingIntent(R.id.btn_start_focus, focusIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
