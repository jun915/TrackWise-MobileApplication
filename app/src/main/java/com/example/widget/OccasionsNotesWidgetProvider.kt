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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class OccasionsNotesWidgetProvider : AppWidgetProvider() {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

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
        if (intent.action == AppWidgetManager.ACTION_APPWIDGET_UPDATE) {
            val pendingResult = goAsync()
            scope.launch {
                try {
                    val manager = AppWidgetManager.getInstance(context)
                    val ids = intent.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS)
                        ?: manager.getAppWidgetIds(ComponentName(context, OccasionsNotesWidgetProvider::class.java))
                    for (id in ids) {
                        renderWidget(context, manager, id)
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    private suspend fun renderWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
        try {
            val dao = TrackWiseDatabase.getDatabase(context).trackWiseDao()
            val userId = TrackWiseWidgetKit.resolveActiveUserId(context, dao)
            val palette = TrackWiseWidgetKit.resolveTheme(context)

            val views = RemoteViews(context.packageName, R.layout.widget_occasions_notes_layout)
            views.setInt(R.id.widget_occ_notes_root, "setBackgroundResource", palette.cardBgRes)
            views.setInt(R.id.tile_occasions, "setBackgroundResource", palette.tileBgRes)
            views.setInt(R.id.tile_quick_notes, "setBackgroundResource", palette.tileBgRes)
            views.setTextColor(R.id.txt_occ_header, palette.textPrimary)
            views.setTextColor(R.id.lbl_occasions_section, palette.textMuted)
            views.setTextColor(R.id.lbl_notes_section, palette.textMuted)
            views.setTextColor(R.id.txt_occ_0, palette.textPrimary)
            views.setTextColor(R.id.txt_occ_1, palette.textPrimary)
            views.setTextColor(R.id.txt_note_title_0, palette.textPrimary)
            views.setTextColor(R.id.txt_note_title_1, palette.textPrimary)
            views.setTextColor(R.id.txt_note_preview_0, palette.textSecondary)
            views.setTextColor(R.id.txt_note_preview_1, palette.textSecondary)

            TrackWiseWidgetKit.applySafeTextSizes(
                context, views,
                R.id.txt_occ_header to 13f,
                R.id.btn_add_occasion to 10f,
                R.id.btn_add_note to 10f,
                R.id.lbl_occasions_section to 9f,
                R.id.badge_occ_0 to 9f,
                R.id.txt_occ_0 to 11f,
                R.id.badge_occ_1 to 9f,
                R.id.txt_occ_1 to 11f,
                R.id.lbl_notes_section to 9f,
                R.id.txt_note_title_0 to 11f,
                R.id.txt_note_preview_0 to 10f,
                R.id.txt_note_title_1 to 11f,
                R.id.txt_note_preview_1 to 10f
            )

            views.setImageViewBitmap(
                R.id.img_occ_badge,
                TrackWiseWidgetGraphics.drawHeaderBadge("occasions", TrackWiseWidgetKit.adjustAlpha(palette.amber, 0.2f), palette.amber)
            )

            // Upcoming Occasions
            val birthdays = dao.getBirthdaysForUser(userId).ifEmpty { dao.getAllBirthdays() }
            val upcoming = birthdays
                .map { it to TrackWiseUtils.getDaysUntil(it) }
                .filter { it.second in 0..365 }
                .sortedBy { it.second }
                .take(2)

            if (upcoming.isNotEmpty()) {
                val (b0, d0) = upcoming[0]
                views.setTextViewText(R.id.badge_occ_0, formatDayPill(d0))
                views.setInt(R.id.badge_occ_0, "setBackgroundResource", if (d0 <= 2) R.drawable.widget_pill_amber else palette.accentPillRes)
                views.setTextViewText(R.id.txt_occ_0, "${b0.name} • ${b0.category}")

                if (upcoming.size >= 2) {
                    val (b1, d1) = upcoming[1]
                    views.setViewVisibility(R.id.row_occ_1, View.VISIBLE)
                    views.setTextViewText(R.id.badge_occ_1, formatDayPill(d1))
                    views.setInt(R.id.badge_occ_1, "setBackgroundResource", if (d1 <= 2) R.drawable.widget_pill_amber else palette.accentPillRes)
                    views.setTextViewText(R.id.txt_occ_1, "${b1.name} • ${b1.category}")
                } else {
                    views.setViewVisibility(R.id.row_occ_1, View.GONE)
                }
            } else {
                views.setTextViewText(R.id.badge_occ_0, "ADD")
                views.setInt(R.id.badge_occ_0, "setBackgroundResource", palette.pillBgRes)
                views.setTextColor(R.id.badge_occ_0, palette.textSecondary)
                views.setTextViewText(R.id.txt_occ_0, "No upcoming birthdays or events")
                views.setViewVisibility(R.id.row_occ_1, View.GONE)
            }

            // Pinned & Recent Notes
            val notes = dao.getAllNotesForUserFlow(userId).first()
                .sortedWith(compareByDescending<com.example.data.NoteEntity> { it.isPinned }.thenByDescending { it.updatedAt })
                .take(2)

            if (notes.isNotEmpty()) {
                val n0 = notes[0]
                val prefix0 = if (n0.isPinned) "[Pinned] " else ""
                views.setTextViewText(R.id.txt_note_title_0, "$prefix0${n0.title.ifBlank { "Untitled note" }}")
                views.setTextViewText(
                    R.id.txt_note_preview_0,
                    n0.content.replace("\n", " ").trim().ifBlank { "Tap to view or edit note" }
                )

                if (notes.size >= 2) {
                    val n1 = notes[1]
                    val prefix1 = if (n1.isPinned) "[Pinned] " else ""
                    views.setViewVisibility(R.id.row_note_1, View.VISIBLE)
                    views.setTextViewText(R.id.txt_note_title_1, "$prefix1${n1.title.ifBlank { "Untitled note" }}")
                    views.setTextViewText(
                        R.id.txt_note_preview_1,
                        n1.content.replace("\n", " ").trim().ifBlank { "Tap to view or edit note" }
                    )
                } else {
                    views.setViewVisibility(R.id.row_note_1, View.GONE)
                }
            } else {
                views.setTextViewText(R.id.txt_note_title_0, "No notes yet")
                views.setTextViewText(R.id.txt_note_preview_0, "Tap + Note to capture ideas quickly")
                views.setViewVisibility(R.id.row_note_1, View.GONE)
            }

            // Buttons & Deep Links
            views.setInt(R.id.btn_add_occasion, "setBackgroundResource", palette.pillBgRes)
            views.setTextColor(R.id.btn_add_occasion, palette.textPrimary)
            views.setInt(R.id.btn_add_note, "setBackgroundResource", palette.accentPillRes)
            views.setTextColor(R.id.btn_add_note, Color.WHITE)

            views.setOnClickPendingIntent(
                R.id.tile_occasions,
                TrackWiseWidgetKit.createDeepLinkPendingIntent(context, 7101, "occasions")
            )
            views.setOnClickPendingIntent(
                R.id.tile_quick_notes,
                TrackWiseWidgetKit.createDeepLinkPendingIntent(context, 7102, "notes")
            )
            views.setOnClickPendingIntent(
                R.id.btn_add_occasion,
                TrackWiseWidgetKit.createDeepLinkPendingIntent(
                    context, 7103, "occasions", quickAction = TrackWiseWidgetKit.QUICK_ADD_OCCASION
                )
            )
            views.setOnClickPendingIntent(
                R.id.btn_add_note,
                TrackWiseWidgetKit.createDeepLinkPendingIntent(
                    context, 7104, "notes", quickAction = TrackWiseWidgetKit.QUICK_ADD_NOTE
                )
            )

            appWidgetManager.updateAppWidget(appWidgetId, views)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun formatDayPill(days: Int): String = when (days) {
        0 -> "TODAY"
        1 -> "1 DAY"
        else -> "${days}D"
    }
}
